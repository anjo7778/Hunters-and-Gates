"""Prepare and verify the deliberately bounded public-recognition CI lane."""
from __future__ import annotations

import argparse
from collections import Counter
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
EVIDENCE = Path("addon/build/recognition-evidence")
NATIVE_SOURCE = Path("addon/src/gameTest/java/com/huntersandgates/test")
UNIT_CLASSES = (
    "com.huntersandgates.society.recognition.PublicRecognitionRulesTest",
    "com.huntersandgates.society.life.PublicRecognitionStateTest",
    "com.huntersandgates.society.life.LifeStateTest",
    "com.huntersandgates.society.life.PlayerAcademyProgressTest",
    "com.huntersandgates.society.civic.CivicStateTest",
)
NATIVE_CLASSES = {
    "native": (
        "NativeSocietyRecognitionGameTests",
        "NativeSocietyLifeGameTests",
        "NativeSocietyCivicGameTests",
        "NativeSocietyServicesGameTests",
    ),
    "without_society": ("SocietyWireGameTests",),
}
REPORT_LIMIT = 4 * 1024 * 1024
JAVA_COMMENTS = re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*.*?\*/', re.S)
GAME_METHOD = re.compile(r"@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+([A-Za-z_$][\w$]*)\s*\(")


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def source_identity() -> dict:
    head = subprocess.run(
        ["git", "rev-parse", "HEAD"], cwd=ROOT, check=True,
        stdout=subprocess.PIPE, text=True,
    ).stdout.strip()
    expected = os.environ.get("GITHUB_SHA", "")
    require(bool(re.fullmatch(r"[0-9a-f]{40}", expected)) and head == expected,
            "Checkout HEAD must equal the exact GitHub event SHA")
    ref = os.environ.get("GITHUB_REF", "")
    require(ref == "refs/heads/planning/solo-leveling-world-expansions",
            "Recognition CI belongs to the dedicated expansion branch")
    return {
        "commit": head,
        "ref": ref,
        "repository": os.environ.get("GITHUB_REPOSITORY", ""),
        "run_id": os.environ.get("GITHUB_RUN_ID", ""),
        "run_attempt": os.environ.get("GITHUB_RUN_ATTEMPT", ""),
    }


def annotated_methods(path: Path) -> list[str]:
    source = path.read_text(encoding="utf-8")
    source = JAVA_COMMENTS.sub(
        lambda match: "" if match.group().startswith(("//", "/*")) else match.group(), source)
    require(bool(re.search(r"@PrefixGameTestTemplate\s*\(\s*false\s*\)", source)),
            "Selected GameTests must use unprefixed method names: " + path.name)
    methods = sorted(name.lower() for name in GAME_METHOD.findall(source))
    require(bool(methods) and len(methods) == len(re.findall(r"@GameTest\b", source))
            and len(methods) == len(set(methods)),
            "Missing, duplicate or unsupported GameTest annotations: " + path.name)
    require("@GameTestGenerator" not in source, "Generated tests need explicit selection: " + path.name)
    return methods


def selection() -> dict:
    result = {}
    for lane, classes in NATIVE_CLASSES.items():
        names = [name for cls in classes for name in annotated_methods(ROOT / NATIVE_SOURCE / (cls + ".java"))]
        require(len(names) == len(set(names)), "Selected native names must be globally distinct")
        result[lane] = sorted(names)
    for cls in UNIT_CLASSES:
        path = ROOT / "addon/src/test/java" / (cls.replace(".", "/") + ".java")
        require(path.is_file(), "Missing selected unit-test source: " + cls)
    return {"unit_classes": list(UNIT_CLASSES), "native_methods": result}


def write_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def prepare() -> None:
    selected = {"schema": 1, "source": source_identity(), **selection()}
    write_json(ROOT / EVIDENCE / "selection.json", selected)
    with open(os.environ["GITHUB_ENV"], "a", encoding="utf-8") as output:
        for lane, methods in selected["native_methods"].items():
            output.write("HG_RECOGNITION_" + lane.upper() + "_FILTER=" + ",".join(methods) + "\n")
    print("Prepared exact recognition test selection: " +
          ", ".join(f"{lane}={len(methods)}" for lane, methods in selected["native_methods"].items()))


def read_report(path: Path, copy_name: str) -> list[ET.Element]:
    require(path.is_file() and 0 < path.stat().st_size <= REPORT_LIMIT,
            "Missing, empty or oversized report: " + str(path.relative_to(ROOT)))
    shutil.copyfile(path, ROOT / EVIDENCE / copy_name)
    document = ET.parse(path).getroot()
    cases = list(document.iter("testcase"))
    require(bool(cases), "Report has no executed tests: " + path.name)
    require(not any(node.tag in {"failure", "error", "skipped"} for node in document.iter()),
            "Failed, errored or skipped tests: " + path.name)
    require(all(case.get("status", "run") in {"run", "pass", "passed"} for case in cases),
            "Nonpassing test status: " + path.name)
    for suite in document.iter("testsuite"):
        require(all(int(suite.get(key, "0")) == 0 for key in ("errors", "failures", "skipped")),
                "Nonpassing suite totals: " + path.name)
    return cases


def verify() -> int:
    folder = ROOT / EVIDENCE
    folder.mkdir(parents=True, exist_ok=True)
    summary = {
        "schema": 1,
        "status": "fail",
        "scope": "Selected recognition, life, civic, service-storage and optional-Society checks only",
        "source": {},
        "steps": {name: os.environ.get("HG_RECOGNITION_" + name.upper() + "_OUTCOME", "")
                  for name in ("unit", "native", "without_society")},
    }
    try:
        summary["source"] = source_identity()
        recorded = json.loads((folder / "selection.json").read_text(encoding="utf-8"))
        expected = {"schema": 1, "source": summary["source"], **selection()}
        require(recorded == expected, "Selection must match current source and this exact workflow attempt")
        unit_folder = ROOT / "addon/build/test-results/test"
        unit_paths = {unit_folder / ("TEST-" + cls + ".xml") for cls in UNIT_CLASSES}
        require(set(unit_folder.glob("TEST-*.xml")) == unit_paths,
                "Unit reports must contain exactly the five selected classes")
        units = {}
        for cls in UNIT_CLASSES:
            path = unit_folder / ("TEST-" + cls + ".xml")
            cases = read_report(path, "unit-" + cls + ".xml")
            require(all(case.get("classname") == cls for case in cases), "Unexpected unit-test class: " + cls)
            names = [case.get("name", "") for case in cases]
            require(all(names) and len(names) == len(set(names)), "Missing or duplicate unit-test names: " + cls)
            units[cls] = len(cases)
        summary["unit_tests"] = units
        native = {}
        for lane, world in (("native", "gametest-world"), ("without_society", "gametest-without-society")):
            path = ROOT / "addon/build" / world / "gametest-results.xml"
            cases = read_report(path, lane + ".xml")
            require(all(case.get("classname", "").startswith("huntersgates:") for case in cases),
                    "Unexpected native namespace: " + lane)
            names = [case.get("name", "") for case in cases]
            require(Counter(names) == Counter(expected["native_methods"][lane]),
                    "Native results must match every selected method exactly once: " + lane)
            native[lane] = {"passed": len(cases), "methods": sorted(names)}
        summary["native_tests"] = native
        require(all(outcome == "success" for outcome in summary["steps"].values()),
                "Every selected Gradle step must finish successfully")
        summary["status"] = "pass"
    except Exception as error:
        summary["error"] = str(error)[:2000]
    write_json(folder / "result.json", summary)
    print(json.dumps(summary, indent=2, sort_keys=True))
    return 0 if summary["status"] == "pass" else 1


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("prepare", "verify"))
    command = parser.parse_args().command
    if command == "prepare":
        prepare()
        return 0
    return verify()


if __name__ == "__main__":
    sys.exit(main())
