"""Validate published LearnUP content and run the supplied Python examples."""

import json
import re
import subprocess
import sys
from pathlib import Path

WEB = Path(__file__).resolve().parents[1] / "web"
CATALOG = json.loads((WEB / "data/curriculum.json").read_text(encoding="utf-8"))
DEVICES = {"universal", "desktop_recommended", "external_environment_required"}


def indexed(items):
    result = {item["id"]: item for item in items}
    assert len(result) == len(items), "Duplicate IDs"
    return result


def check_example(code, expected):
    result = subprocess.run(
        [sys.executable, "-I", "-c", code],
        check=True,
        capture_output=True,
        text=True,
        timeout=5,
    )
    assert result.stdout.rstrip("\n") == expected, (code, result.stdout, expected)


def validate():
    tracks = indexed(CATALOG["tracks"])
    lessons = indexed(CATALOG["lessons"])
    projects = indexed(CATALOG["projects"])
    modules = indexed([module for track in tracks.values() for module in track["modules"]])
    exercises = indexed([exercise for lesson in lessons.values() for exercise in lesson["exercises"]])
    assigned = [lesson_id for module in modules.values() for lesson_id in module["lessons"]]
    assert sorted(assigned) == sorted(lessons), "Lessons must belong to a single module"
    assert set(module["project"] for module in modules.values()) == projects.keys()
    for track in tracks.values():
        assert track["status"] in {"publicado", "planejado"}
        assert bool(track["modules"]) == (track["status"] == "publicado")

    for module in modules.values():
        seen = set()
        for lesson_id in module["lessons"]:
            lesson = lessons[lesson_id]
            assert set(lesson["prerequisites"]) <= seen, lesson_id
            seen.add(lesson_id)
            assert lesson["device"] in DEVICES and lesson["version"] >= 1
            assert lesson["objective"] and lesson["sections"] and lesson["review"]
            assert all(ref["url"].startswith("https://") for ref in lesson["references"])
            example = lesson["example"]
            check_example(example["code"], example["output"])
            if "trace" in lesson:
                trace = lesson["trace"]
                assert [row["instruction"] for row in trace] == example["code"].splitlines()
                assert "\n".join(row["output"] for row in trace if row["output"] != "—") == example["output"]

        project = projects[module["project"]]
        assert set(project["prerequisites"]) <= seen
        assert project["device"] in DEVICES
        starter = (WEB / project["starter"]).resolve()
        assert starter.is_relative_to(WEB) and starter.is_file()
        compile(starter.read_text(encoding="utf-8"), str(starter), "exec")
        for case in project["cases"]:
            code = project["reference"]["code"]
            for name, value in case["inputs"].items():
                code, replacements = re.subn(
                    rf"^{re.escape(name)} = .*$", lambda match: f"{name} = {value!r}",
                    code, flags=re.MULTILINE,
                )
                assert replacements == 1, (project["id"], name)
            check_example(code, case["output"])

    for exercise in exercises.values():
        answer = exercise["answer"]
        kind = exercise["type"]
        assert exercise["hint"] and exercise["explanation"] and exercise["skill"]
        if kind == "choice":
            opts = indexed(exercise["options"])
            assert len(opts) >= 2 and answer in opts.keys()
            assert all(option["feedback"] for option in opts.values())
        elif kind == "order":
            items = indexed(exercise["items"])
            assert len(answer) == len(items) and set(answer) == items.keys()
            check_example("\n".join(items[item]["text"] for item in answer), exercise["expectedOutput"])
        elif kind == "fill":
            completed = exercise["code"].replace("___", answer)
            assert completed != exercise["code"] and "___" not in completed
            check_example(completed, exercise["expectedOutput"])
        elif kind == "output":
            check_example(exercise["code"], answer)
        else:
            raise AssertionError(f"Unsupported exercise type: {kind}")

    print(f"{len(lessons)} aulas, {len(exercises)} exercícios e {len(projects)} projeto verificados.")


if __name__ == "__main__":
    validate()
