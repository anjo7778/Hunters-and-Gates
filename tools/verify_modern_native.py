"""Require fresh, nonempty native XML for both original modern transport profiles.

Minecraft can catch a startup exception and exit zero. Gradle success alone
therefore cannot prove that either native profile executed. This supplements
the unchanged native assertions and separate rendered/restart evidence gates.
"""
from __future__ import annotations

import argparse
from collections import Counter, defaultdict
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
PROFILES = {"full": "gametest-world", "without-society": "gametest-without-society"}
OUTPUT = Path("addon/build/modern-native-evidence")
MAX_REPORT_BYTES = 16 * 1024 * 1024
# Both original modern profiles register these holders; Society absence excludes
# only NativeSociety holders, not elemental mastery. NeoForge's XML exposes the
# template and lower-case method name, but omits the distinct Java holder name.
# Derive their public-name multiplicities from the checked-out sources, never
# from the report being verified or a hard-coded duplicate count.
MULTIPLICITY_HOLDERS = tuple(
    Path("addon/src/gameTest/java/com/huntersandgates/families") / family / "gametest" / (family.title() + "MasteryGameTests.java")
    for family in ("nature", "water", "weather", "lightning", "plasma", "wind", "light", "darkness", "lava", "fire", "ice")
)


def require(value: bool, message: str) -> None:
    if not value:
        raise ValueError(message)


def report_path(root: Path, profile: str) -> Path:
    return root / "addon/build" / PROFILES[profile] / "gametest-results.xml"


def marker_path(root: Path, profile: str) -> Path:
    return root / OUTPUT / (profile + "-native-start.json")


def begin_profile(root: Path, profile: str, identity: dict) -> dict:
    """Remove only the disposable report; preserve the world and every other file."""
    path = report_path(root, profile)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.unlink(missing_ok=True)  # Failure to remove stale evidence must stop the launch.
    marker = marker_path(root, profile)
    marker.parent.mkdir(parents=True, exist_ok=True)
    require(not marker.is_symlink(), "Native launch marker must not be a symlink")
    record = {"schema": 1, "profile": profile, **identity, "prepared_at_ns": time.time_ns()}
    marker.write_text(json.dumps(record, indent=2) + "\n", encoding="utf-8")
    return record


def bounded_bytes(path: Path, limit: int) -> bytes:
    require(path.is_file() and not path.is_symlink(), "Missing or linked native evidence: " + str(path))
    require(0 < path.stat().st_size <= limit, "Empty or oversized native evidence: " + str(path))
    with path.open("rb") as stream:
        data = stream.read(limit + 1)
    require(0 < len(data) <= limit, "Native evidence changed size while being read")
    return data


def source_case_inventory(root: Path) -> dict:
    """Resolve explicit native holders whose separate cases share XML identities."""
    cases = defaultdict(list)
    holders, authored = set(), set()
    sources = {}
    for relative in MULTIPLICITY_HOLDERS:
        raw = bounded_bytes(root / relative, 256 * 1024)
        source = raw.decode("utf-8")
        package = re.search(r"(?m)^package\s+([\w.]+)\s*;", source)
        holder = re.search(r"\bpublic\s+final\s+class\s+(\w+)\s*\{", source)
        namespace = re.search(r'@GameTestHolder\s*\(\s*"([a-z0-9_.-]+)"\s*\)', source)
        require(package is not None and holder is not None and namespace is not None
                and re.search(r"@PrefixGameTestTemplate\s*\(\s*false\s*\)", source) is not None,
                "Unsupported native multiplicity holder: " + str(relative))
        qualified = package.group(1) + "." + holder.group(1)
        require(qualified not in holders, "Duplicate authored native holder: " + qualified)
        holders.add(qualified)
        methods = list(re.finditer(r"@GameTest\s*\(([^)]*)\)\s*public\s+static\s+void\s+(\w+)\s*\(", source))
        require(bool(methods) and len(methods) == len(re.findall(r"@GameTest\s*\(", source)),
                "Unresolved native test method in multiplicity holder: " + qualified)
        for method in methods:
            template = re.search(r'\btemplate\s*=\s*"([a-z0-9_./:-]+)"', method.group(1))
            require(template is not None, "Native multiplicity holder needs a literal template")
            full_name = qualified + "." + method.group(2).lower()
            require(full_name not in authored, "Duplicate authored native test: " + full_name)
            authored.add(full_name)
            public_template = template.group(1)
            if ":" not in public_template:
                public_template = namespace.group(1) + ":" + public_template
            cases[(public_template, method.group(2).lower())].append(full_name)
        sources[relative.as_posix()] = hashlib.sha256(raw).hexdigest()
    return {"cases": dict(cases), "sources": sources}


def verify_profile(root: Path, profile: str, identity: dict, inventory: dict) -> dict:
    marker = json.loads(bounded_bytes(marker_path(root, profile), 16 * 1024))
    require(isinstance(marker, dict) and type(marker.get("schema")) is int and marker["schema"] == 1
            and marker.get("profile") == profile,
            "Wrong native launch marker schema or profile")
    require(all(type(marker.get(key)) is type(value) and marker[key] == value
                for key, value in identity.items()), "Native launch belongs to another source, run or attempt")
    prepared = marker.get("prepared_at_ns")
    require(type(prepared) is int and 0 < prepared <= time.time_ns(), "Invalid native launch time")
    path = report_path(root, profile)
    raw = bounded_bytes(path, MAX_REPORT_BYTES)
    require(path.stat().st_mtime_ns >= prepared, "Stale native XML predates this profile launch")
    require(b"<!DOCTYPE" not in raw and b"<!ENTITY" not in raw, "Native XML cannot declare entities")
    document = ET.fromstring(raw)
    require(document.tag in {"testsuite", "testsuites"}, "Unexpected native XML root")
    suites = list(document.iter("testsuite"))
    cases = list(document.iter("testcase"))
    require(bool(suites) and bool(cases), "Native profile did not execute any test cases: " + profile)
    require(not any(list(document.iter(tag)) for tag in ("failure", "error", "skipped")),
            "Native report contains a failure, error or skipped case")
    for suite in [document, *suites]:
        for field in ("failures", "errors", "skipped", "disabled"):
            require(int(suite.get(field, "0")) == 0, "Native suite reports " + field)
        if suite.get("tests") is not None:
            require(int(suite.get("tests")) == len(list(suite.iter("testcase"))),
                    "Native suite count disagrees with its actual test cases")
    identities = []
    for case in cases:
        name, namespace = case.get("name", ""), case.get("classname", "")
        require(bool(name) and namespace.startswith("huntersgates:"),
                "Native report contains a missing identity or another mod's test")
        require(case.get("status", "run") in {"run", "pass", "passed"},
                "Native test case did not execute")
        identities.append((namespace, name))
    for public_identity, count in Counter(identities).items():
        expected = len(inventory["cases"].get(public_identity, ())) or 1
        require(count <= expected, "Native case count exceeds its distinct authored holders: " + str(public_identity))
        if expected > 1:
            require(count == expected,
                    "Native repeated case is missing a distinct authored holder: " + str(public_identity))
    return {"status": "pass", "tests": len(cases), "failed": 0, "skipped": 0,
            "xml_sha256": hashlib.sha256(raw).hexdigest(), "prepared_at_ns": prepared}


def verify_reports(root: Path, identity: dict) -> dict:
    inventory = source_case_inventory(root)
    return {"schema": 1, "scope": "modern-native-report-completeness", "status": "pass",
            **identity, "multiplicity_source_files": inventory["sources"],
            "public_case_multiplicities": [
                {"classname": public[0], "name": public[1], "authored_tests": sorted(authored)}
                for public, authored in sorted(inventory["cases"].items()) if len(authored) > 1],
            "profiles": {profile: verify_profile(root, profile, identity, inventory) for profile in PROFILES}}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("prepare", "verify"))
    parser.add_argument("--profile", choices=tuple(PROFILES))
    parser.add_argument("--source", required=True)
    args = parser.parse_args()
    require(re.fullmatch(r"[0-9a-f]{40}", args.source) is not None, "An exact source SHA is required")
    actual = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    require(actual == args.source, "Native evidence checkout differs from the requested source")
    identity = {"source_commit": args.source, "run_id": os.environ.get("GITHUB_RUN_ID", "local"),
                "attempt": os.environ.get("GITHUB_RUN_ATTEMPT", "1")}
    if args.command == "prepare":
        require(args.profile is not None, "Native preparation requires an explicit profile")
        print(json.dumps(begin_profile(ROOT, args.profile, identity), indent=2))
        return 0
    require(args.profile is None, "Acceptance must verify both original native profiles")
    result = {"schema": 1, "scope": "modern-native-report-completeness", "status": "fail", **identity}
    try:
        result = verify_reports(ROOT, identity)
    except (OSError, ValueError, TypeError, ET.ParseError) as error:
        result["error"] = str(error)
    output = ROOT / OUTPUT / "native-report-results.json"
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))
    return 0 if result["status"] == "pass" else 1


if __name__ == "__main__":
    raise SystemExit(main())
