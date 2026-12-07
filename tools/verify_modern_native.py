"""Require fresh, nonempty native XML for both original modern transport profiles.

Minecraft can catch a startup exception and exit zero. Gradle success alone
therefore cannot prove that either native profile executed. This supplements
the unchanged native assertions and separate rendered/restart evidence gates.
"""
from __future__ import annotations

import argparse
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


def verify_profile(root: Path, profile: str, identity: dict) -> dict:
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
    require(len(set(identities)) == len(identities), "Duplicate native test case identities")
    return {"status": "pass", "tests": len(cases), "failed": 0, "skipped": 0,
            "xml_sha256": hashlib.sha256(raw).hexdigest(), "prepared_at_ns": prepared}


def verify_reports(root: Path, identity: dict) -> dict:
    return {"schema": 1, "scope": "modern-native-report-completeness", "status": "pass",
            **identity, "profiles": {profile: verify_profile(root, profile, identity) for profile in PROFILES}}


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
