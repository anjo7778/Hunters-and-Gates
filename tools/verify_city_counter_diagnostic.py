"""Strict component-only city counter report verifier; never a release qualification."""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import os
from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET

JVM = {
    "com.huntersandgates.city.ui.CityServiceDirectoryTest": {
        "everyFacilityKindHasOneCategory",
        "savedRegistrationDoesNotOverrideConstructionReadiness",
        "registeredFacilitiesFirstThenNearestWithStableTieBreak",
        "purchaseButtonsNeverExceedStockOrExistingSixteenItemLimit",
    },
}
NATIVE_GEOMETRY = {
    "allfouroriginalentrancesadmitonlytheboundedgroundfloorapproach",
    "localpathsrejectwrongfloorandexteriordetoursafterentry",
    "stablerolecandidatesstayonseparatesidesandremainbounded",
    "exactcompleteloadedpathrequired",
    "originalauthoredfacilitieshavebothrolepositionswithoutclearingfurniture",
}
NATIVE_SOCIETY = {
    "playergroceriesusenativeinventorystockandoncedailypaidmedicalcare",
    "indoorcountersuseoriginalfacilityandconservebulkretailandcare",
    "originalcounterrolesadmitonlypresentassignedemployees",
}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def report(path: Path, expected: set[str], classname: str, jvm: bool) -> dict:
    require(path.is_file() and not path.is_symlink(), f"Missing original report: {path}")
    require(path.stat().st_size <= 16 * 1024 * 1024, f"Oversized report: {path}")
    raw = path.read_bytes()
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(),
            "Unexpected XML declarations")
    root = ET.fromstring(raw)
    cases = list(root.iter("testcase"))
    names = [case.get("name", "").removesuffix("()") if jvm else case.get("name", "") for case in cases]
    require(Counter(names) == Counter(expected), f"Wrong/missing/duplicate cases in {path}: {names}")
    require(not any(list(root.iter(tag)) for tag in ("failure", "error", "skipped")),
            f"Nonpassing case in {path}")
    for case in cases:
        require(case.get("classname") == classname, f"Wrong native or JVM class in {path}")
        require(case.get("status", "run") in {"run", "pass", "passed"}, f"Unexpected case status in {path}")
    return {"path": str(path), "sha256": hashlib.sha256(raw).hexdigest(), "cases": sorted(names)}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--profile", choices=("present", "absent"), required=True)
    parser.add_argument("--jvm-only", action="store_true")
    args = parser.parse_args()
    sha = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    tree = subprocess.check_output(["git", "rev-parse", "HEAD^{tree}"], text=True).strip()
    output = Path("counter-diagnostics")
    require(sha == os.environ["GITHUB_SHA"] == (output / "source.txt").read_text().strip(),
            "Checkpoint source does not match the executing job")
    require(tree == (output / "tree.txt").read_text().strip(), "Checkpoint tree does not match the executing job")
    reports = [report(Path("addon/build/test-results/test") / f"TEST-{cls}.xml", names, cls, True)
               for cls, names in JVM.items()]
    if not args.jvm_only:
        world = "gametest-world" if args.profile == "present" else "gametest-without-society"
        expected = NATIVE_GEOMETRY | NATIVE_SOCIETY if args.profile == "present" else NATIVE_GEOMETRY
        reports.append(report(Path("addon/build") / world / "gametest-results.xml", expected, "huntersgates:empty", False))
    data = {"schema": 1, "scope": "city_counter_diagnostic_only", "status": "passed",
            "source_commit": sha, "source_tree": tree, "society": args.profile,
            "jvm_only": args.jvm_only, "reports": reports}
    filename = "jvm-component.json" if args.jvm_only else "native-component.json"
    (output / filename).write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(data, indent=2))


if __name__ == "__main__":
    main()
