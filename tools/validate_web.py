"""Validate the curriculum, execute Python examples and verify exercise fixtures."""

import csv
import json
import keyword
import re
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path
from xml.etree import ElementTree
from zipfile import ZipFile

WEB = Path(__file__).resolve().parents[1] / "web"
DATA = WEB / "data"
DEVICES = {"universal", "desktop_recommended", "external_environment_required"}


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


def indexed(items):
    result = {item["id"]: item for item in items}
    assert len(result) == len(items), "Duplicate IDs"
    return result


def check_python(code, expected, *, expected_error=None):
    result = subprocess.run(
        [sys.executable, "-I", "-c", code],
        capture_output=True, text=True, timeout=5,
    )
    if expected_error:
        assert result.returncode != 0, (code, result.stdout, expected_error)
        assert result.stderr.strip().splitlines()[-1].startswith(expected_error + ":")
    else:
        assert result.returncode == 0, (code, result.stderr)
        assert result.stdout.rstrip("\n") == expected, (code, result.stdout, expected)


def check_workbook(project):
    path = WEB / project["files"][0]["path"]
    namespace = {"s": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}
    with ZipFile(path) as workbook:
        assert workbook.testzip() is None
        assert not any("vbaProject" in name for name in workbook.namelist())
        book = ElementTree.fromstring(workbook.read("xl/workbook.xml"))
        assert book.find(".//s:sheet", namespace).get("name") == "Pedidos"
        sheet = ElementTree.fromstring(workbook.read("xl/worksheets/sheet1.xml"))
        cells = {cell.get("r"): cell for cell in sheet.findall(".//s:c", namespace)}
        pedido = cells["A2"].find("s:is/s:t", namespace).text
        quantity = int(cells["B2"].find("s:v", namespace).text)
        cents = int(cells["C2"].find("s:v", namespace).text)
    assert pedido == "000123" and (quantity, cents) == (3, 1290)
    for case, expected in zip(project["cases"], [quantity * cents, 0], strict=True):
        assert case["output"] == f"Pedidos!A2 = {pedido}\nPedidos!D2 = {expected}"


def check_sap_lots(project):
    def read_lot(file):
        with (WEB / file["path"]).open(encoding="utf-8", newline="") as source:
            rows = list(csv.DictReader(source, delimiter=";"))
        for row in rows:
            assert re.fullmatch(r"0[0-9]{5}", row["pedido"])
            assert row["centro"] == "N01" and row["status"] == "ABERTO"
            assert row["data_emissao"].startswith("2026-09-")
        return rows

    lot_a, lot_b, lot_conflict = map(read_lot, project["files"])
    def reconcile(rows):
        grouped = defaultdict(set)
        for row in rows:
            grouped[row["pedido"]].add((row["data_emissao"], row["centro"], row["status"], int(row["valor_centavos"])))
        accepted = {key: next(iter(records))[-1] for key, records in grouped.items() if len(records) == 1}
        conflicts = {key: sorted(record[-1] for record in records) for key, records in grouped.items() if len(records) > 1}
        return (len(rows), sum(int(row["valor_centavos"]) for row in rows), len(accepted),
                sum(accepted.values()), conflicts)

    raw_rows, raw_total, unique, total, conflicts = reconcile(lot_a + lot_b)
    assert not conflicts
    assert project["cases"][0]["output"] == (
        f"Bruto: {raw_rows} linhas, {raw_total} centavos\n"
        f"Consolidado: {unique} pedidos, {total} centavos\nConflitos: nenhum"
    )
    raw_rows, raw_total, unique, total, conflicts = reconcile(lot_a + lot_conflict)
    assert list(conflicts) == ["000124"]
    low, high = conflicts["000124"]
    assert project["cases"][1]["output"] == (
        f"Bruto: {raw_rows} linhas, {raw_total} centavos\n"
        f"Sem conflito: {unique} pedidos, {total} centavos\n"
        f"Pendente: 000124 ({low} no A, {high} no B)"
    )


def check_triage_workbook(project):
    namespace = {"s": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}
    with ZipFile(WEB / project["files"][0]["path"]) as workbook:
        assert workbook.testzip() is None
        assert not any("vbaProject" in name for name in workbook.namelist())
        book = ElementTree.fromstring(workbook.read("xl/workbook.xml"))
        assert book.find(".//s:sheet", namespace).get("name") == "Triagem"
        sheet = ElementTree.fromstring(workbook.read("xl/worksheets/sheet1.xml"))
        cells = {cell.get("r"): cell for cell in sheet.findall(".//s:c", namespace)}
        assert cells["A2"].find("s:is/s:t", namespace).text == "000087"
        assert float(cells["B2"].find("s:v", namespace).text) == 12.5
        for output in ("C2", "D2"):
            assert cells[output].find("s:v", namespace) is None
    assert [case["output"] for case in project["cases"]] == [
        "C2 = OK\nD2 = 12,50", "C2 = SEM VALOR\nD2 vazia",
        "C2 = OK\nD2 = 0", "C2 = ERRO DE CELULA\nD2 vazia"
    ]


def check_fiscal_queue(project):
    def read_file(file):
        with (WEB / file["path"]).open(encoding="utf-8", newline="") as source:
            return list(csv.DictReader(source, delimiter=";"))

    incoming, reference = map(read_file, project["files"])

    def route(row):
        if not row["alias"]:
            return "REVISAR", "ALIAS_AUSENTE"
        if row["situacao"] == "CANCELADA":
            return "REVISAR", "CANCELADA"
        if row["situacao"] != "AUTORIZADA":
            return "PENDENTE", "SITUACAO_EM_PROCESSAMENTO"
        if row["arquivo_disponivel"] != "SIM":
            return "PENDENTE", "ARQUIVO_INDISPONIVEL"
        return "PRONTO", "OK"

    ids = [row["pedido"] for row in incoming]
    assert len(ids) == len(set(ids)) and all(re.fullmatch(r"0[0-9]{5}", key) for key in ids)
    graded = [(row["pedido"], *route(row)) for row in incoming]
    expected = [(row["pedido"], row["classificacao"], row["motivo"]) for row in reference]
    assert graded == expected
    assert project["reference"]["code"] == "\n".join(";".join(row) for row in graded)
    counts = Counter(result for _, result, _ in graded)
    assert project["cases"][0]["output"] == (
        f"PRONTO: {counts['PRONTO']}\nPENDENTE: {counts['PENDENTE']}\n"
        f"REVISAR: {counts['REVISAR']}\nTotal: {len(set(ids))} pedidos distintos"
    )


def validate_project(project):
    assert project["device"] in DEVICES and project["environment"] and project["checklist"]
    for file in project["files"]:
        path = (WEB / file["path"]).resolve()
        assert path.is_relative_to(WEB) and path.is_file()
        if path.suffix == ".py":
            compile(path.read_text(encoding="utf-8"), str(path), "exec")
    if project["reference"]["language"] == "Python":
        for case in project["cases"]:
            code = project["reference"]["code"]
            for name, value in case["inputs"].items():
                code, replacements = re.subn(
                    rf"^{re.escape(name)} = .*$", lambda match: f"{name} = {value!r}",
                    code, flags=re.MULTILINE,
                )
                assert replacements == 1, (project["id"], name)
            check_python(code, case["output"], expected_error=case.get("error"))
    elif project["id"] == "macro-pedido-excel":
        assert project["reference"]["environment"]
        check_workbook(project)
    elif project["id"] == "conciliar-exportacoes-sap":
        check_sap_lots(project)
    elif project["id"] == "triagem-valores-excel":
        check_triage_workbook(project)
    elif project["id"] == "fila-fiscal-ficticia":
        check_fiscal_queue(project)


def validate_exercise(exercise):
    answer = exercise.get("answer")
    kind = exercise["type"]
    language = exercise.get("language", "Python")
    if "exhibit" in exercise:
        exhibit = exercise["exhibit"]
        assert exhibit["caption"] and len(exhibit["columns"]) >= 2 and exhibit["rows"]
        assert all(len(row) == len(exhibit["columns"]) and all(isinstance(cell, str) for cell in row)
                   for row in exhibit["rows"])
    assert exercise["hint"] and exercise["explanation"] and exercise["skill"]
    if kind == "choice":
        options = indexed(exercise["options"])
        assert len(options) >= 2 and answer in options
        assert all(option["feedback"] for option in options.values())
    elif kind == "order":
        items = indexed(exercise["items"])
        for solution in [answer, *exercise.get("alternatives", [])]:
            assert len(solution) == len(items) and set(solution) == items.keys()
            if language == "Python":
                check_python("\n".join(items[item]["text"] for item in solution), exercise["expectedOutput"])
    elif kind == "fill":
        if "tokens" in exercise:
            tokens = exercise["tokens"]
            assert len(tokens) >= 2 and len(set(tokens)) == len(tokens) and answer in tokens
        code = exercise["code"].replace("___", answer)
        assert code != exercise["code"] and "___" not in code
        if language == "Python":
            check_python(code, exercise["expectedOutput"])
    elif kind == "output":
        if language == "Python":
            check_python(exercise["code"], answer)
    elif kind == "fields":
        fields = indexed(exercise["fields"])
        assert len(fields) >= 2
        for field in fields.values():
            assert field["label"] and field["feedback"] and field["retry"]
            answers = field["answers"]
            assert isinstance(answers, list) and answers and all(isinstance(text, str) and text.strip() for text in answers)
    else:
        raise AssertionError(f"Unsupported exercise type: {kind}")


def validate_python_challenge(challenge):
    assert challenge["prompt"] and len(challenge["cases"]) == 3
    compile(challenge["starter"], "<editor>", "exec")
    for case in challenge["cases"]:
        assert case["label"] and isinstance(case["expected"], str)
        assert all(name.isidentifier() and not keyword.iskeyword(name) for name in case["inputs"])
        assert all(value is None or type(value) in (str, int, float, bool) for value in case["inputs"].values())
        inputs = "\n".join(f"{name} = {value!r}" for name, value in case["inputs"].items())
        check_python(inputs + "\n" + challenge["solution"], case["expected"])


def validate():
    tracks = indexed(read_json(DATA / "curriculum.json")["tracks"])
    modules = indexed([module for track in tracks.values() for module in track["modules"]])
    all_lessons, all_projects, python_challenges = [], [], []
    seen = set()
    for track in tracks.values():
        assert track["status"] in {"publicado", "planejado"}
        assert bool(track["modules"]) == (track["status"] == "publicado")
    for module_id, module in modules.items():
        source = (DATA / module["source"]).resolve()
        assert source.is_relative_to(DATA) and source.is_file(), module_id
        content = read_json(source)
        assert [item["id"] for item in content["lessons"]] == module["lessons"]
        assert [item["id"] for item in content["projects"]] == [module["project"]]
        for lesson in content["lessons"]:
            assert set(lesson["prerequisites"]) <= seen, lesson["id"]
            seen.add(lesson["id"])
            assert lesson["device"] in DEVICES and lesson["version"] >= 1
            assert lesson["objective"] and lesson["sections"] and lesson["review"]
            assert lesson["references"] and all(ref["url"].startswith("https://") for ref in lesson["references"])
            if "sequence" in lesson:
                sequence = lesson["sequence"]
                expected = {"inicio", "exemplo", "fechamento"}
                expected.update(f"conceito-{i + 1}" for i in range(len(lesson["sections"])))
                expected.update("pratica-" + exercise["id"] for exercise in lesson["exercises"])
                assert sequence[0] == "inicio" and sequence[-1] == "fechamento"
                assert len(sequence) == len(expected) and set(sequence) == expected
            example = lesson["example"]
            if example["language"] == "Python":
                check_python(example["code"], example["output"])
            else:
                assert example["environment"], lesson["id"]
            if "trace" in lesson:
                trace = lesson["trace"]
                assert [row["instruction"] for row in trace] == example["code"].splitlines()
                assert "\n".join(row["output"] for row in trace if row["output"] != "—") == example["output"]
        project = content["projects"][0]
        assert set(project["prerequisites"]) <= seen
        validate_project(project)
        all_lessons.extend(content["lessons"])
        all_projects.append(project)
        python_challenges.extend(content.get("pythonChallenges", []))

    indexed(all_lessons)
    indexed(all_projects)
    exercises = indexed([exercise for lesson in all_lessons for exercise in lesson["exercises"]])
    for exercise in exercises.values():
        validate_exercise(exercise)
    challenge_ids = indexed(python_challenges)
    assert not (challenge_ids.keys() & indexed(all_lessons).keys())
    for challenge in python_challenges:
        validate_python_challenge(challenge)
    print(f"{len(python_challenges)} desafios executáveis de Python conferidos.")
    print(f"{len(modules)} módulos, {len(all_lessons)} aulas, {len(exercises)} exercícios e {len(all_projects)} laboratórios verificados.")


if __name__ == "__main__":
    validate()
