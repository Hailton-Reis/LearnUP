"""Validate the curriculum, execute Python examples and verify exercise fixtures."""

import csv
import json
import re
import subprocess
import sys
from collections import defaultdict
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


def validate_exercise(exercise):
    answer = exercise["answer"]
    kind = exercise["type"]
    language = exercise.get("language", "Python")
    assert exercise["hint"] and exercise["explanation"] and exercise["skill"]
    if kind == "choice":
        options = indexed(exercise["options"])
        assert len(options) >= 2 and answer in options
        assert all(option["feedback"] for option in options.values())
    elif kind == "order":
        items = indexed(exercise["items"])
        assert len(answer) == len(items) and set(answer) == items.keys()
        if language == "Python":
            check_python("\n".join(items[item]["text"] for item in answer), exercise["expectedOutput"])
    elif kind == "fill":
        code = exercise["code"].replace("___", answer)
        assert code != exercise["code"] and "___" not in code
        if language == "Python":
            check_python(code, exercise["expectedOutput"])
    elif kind == "output":
        if language == "Python":
            check_python(exercise["code"], answer)
    else:
        raise AssertionError(f"Unsupported exercise type: {kind}")


def validate():
    tracks = indexed(read_json(DATA / "curriculum.json")["tracks"])
    modules = indexed([module for track in tracks.values() for module in track["modules"]])
    all_lessons, all_projects = [], []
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

    indexed(all_lessons)
    indexed(all_projects)
    exercises = indexed([exercise for lesson in all_lessons for exercise in lesson["exercises"]])
    for exercise in exercises.values():
        validate_exercise(exercise)
    print(f"{len(modules)} módulos, {len(all_lessons)} aulas, {len(exercises)} exercícios e {len(all_projects)} laboratórios verificados.")


if __name__ == "__main__":
    validate()
