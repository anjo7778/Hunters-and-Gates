"""Run and verify the isolated story native diagnostics; never substitutes for the full suite."""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
from fnmatch import fnmatchcase
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

from compatibility import scrub

ROOT = Path(__file__).resolve().parents[1]
COMMENTS = re.compile(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*.*?\*/', re.S)
METHOD = re.compile(r"@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+([A-Za-z_$][\w$]*)\s*\(")
STORY_MINIMUM = 33
CAMPAIGN_MINIMUM = 7
# Explicit inclusion keeps this diagnostic focused. The minima prevent a lost
# annotation or deleted suite from being hidden by the other selected tests.
SOCIETY_SUITES = {
    "NativeEraFoundingPolicyGameTests.java": 3,
    "NativeSocietyEraFoundingGameTests.java": 4,
    "EraInstitutionNativeGameTests.java": 6,
    "NativeSocietyOriginalFoundingCoordinatorGameTests.java": 2,
    "NativeSocietyOriginalGuildGameTests.java": 2,
    "NativeSocietyOriginalGuildMemberGameTests.java": 2,
    "NativeSocietyOriginalIndependentGameTests.java": 1,
    "NativeSocietyOriginalPopulationGuardGameTests.java": 2,
    "NativeSocietyEliteFactoryGameTests.java": 1,
}


def without_society_exclusions(root=ROOT):
    """Read the narrow, flat Gradle source filter; reject unfamiliar syntax."""
    source = (Path(root) / "addon/build.gradle").read_text()
    source = COMMENTS.sub(lambda match: "" if match.group().startswith(("//", "/*")) else match.group(), source)
    blocks = re.findall(r"\bif\s*\(\s*withoutSociety\s*\)\s*\{([^{}]*)\}", source)
    if len(blocks) != 1:
        raise ValueError("Cannot identify the Gradle withoutSociety GameTest exclusion block")
    rule = re.compile(r"\s*java\.exclude\s+(['\"])([^'\"\n]+)\1\s*;?\s*")
    patterns = []
    for line in blocks[0].splitlines():
        if not line.strip():
            continue
        match = rule.fullmatch(line)
        if match is None:
            raise ValueError("Unsupported Gradle withoutSociety GameTest exclusion syntax")
        patterns.append(match.group(2))
    if not patterns:
        raise ValueError("Missing Gradle withoutSociety GameTest source exclusions")
    return tuple(patterns)


def methods(root=ROOT, *, without_society=False):
    root = Path(root)
    java_root = root / "addon/src/gameTest/java"
    directory = java_root / "com/huntersandgates/test"
    story_sources = sorted(directory.glob("Story*GameTests.java")) + [directory / "CampaignQuestGameTests.java"]
    society_sources = [directory / name for name in SOCIETY_SUITES]
    sources = story_sources + society_sources
    if without_society:
        patterns = without_society_exclusions(root)
        excluded = lambda path: any(fnmatchcase(path.relative_to(java_root).as_posix(), pattern) for pattern in patterns)
        leaked = [path.name for path in society_sources if not excluded(path)]
        if leaked:
            raise ValueError("Society-only suites remain compiled without their provider: " + ", ".join(leaked))
        sources = [path for path in sources if not excluded(path)]
    names, identities = [], {}
    story_count = 0
    for path in sources:
        raw = path.read_bytes()
        source = COMMENTS.sub(lambda match: "" if match.group().startswith(("//", "/*")) else match.group(), raw.decode())
        current = [name.lower() for name in METHOD.findall(source)]
        if not current or len(current) != len(re.findall(r"@GameTest\b", source)):
            raise ValueError("Unsupported or missing story GameTests in " + path.name)
        if path.name == "CampaignQuestGameTests.java" and len(current) < CAMPAIGN_MINIMUM:
            raise ValueError("Missing required physical campaign GameTests")
        if len(current) < SOCIETY_SUITES.get(path.name, 1):
            raise ValueError("Missing required era/founding GameTests in " + path.name)
        if path in story_sources:
            story_count += len(current)
        names.extend(current)
        identities[str(path.relative_to(root))] = hashlib.sha256(raw).hexdigest()
    if story_count < STORY_MINIMUM or len(set(names)) != len(names):
        raise ValueError("Missing or duplicate story native methods")
    expression = "^(?:huntersgates:)?(?:" + "|".join(sorted(names)) + ")$"
    if len(expression) > 4096:
        raise ValueError("Story selection exceeds the existing native diagnostic bound")
    return sorted(names), expression, identities


def verify_report(path, expected):
    path = Path(path)
    if not path.is_file() or path.is_symlink() or not 0 < path.stat().st_size <= 4 * 1024 * 1024:
        raise ValueError("Missing bounded native XML report")
    cases = list(ET.parse(path).getroot().iter("testcase"))
    names = [case.get("name", "").removeprefix("huntersgates:").lower() for case in cases]
    if sorted(names) != sorted(expected):
        raise ValueError("Native report has missing, duplicate or unexpected story cases")
    failed = [case.get("name") for case in cases
              if not case.get("classname", "").startswith("huntersgates:")
              or case.get("status", "run") not in {"run", "pass", "passed"}
              or any(case.find(tag) is not None for tag in ("failure", "error", "skipped"))]
    if failed:
        raise ValueError("Story native cases did not pass: " + ", ".join(failed))
    return len(cases)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--without-society", action="store_true")
    parser.add_argument("--verify-only", action="store_true")
    parser.add_argument("--filter-only", action="store_true")
    args = parser.parse_args(argv)
    expected, expression, identities = methods(ROOT, without_society=args.without_society)
    if args.filter_only:
        print(expression)
        return 0
    profile = "without-society" if args.without_society else "full"
    world = ROOT / "addon/build" / ("gametest-without-society" if args.without_society else "gametest-world")
    output = ROOT / "addon/build/story-native-evidence" / profile
    output.mkdir(parents=True, exist_ok=True)
    command = ["./gradlew", "--no-daemon", "-PfullPackRuntime=true", "-PgameTestFilter=" + expression]
    if args.without_society:
        command.append("-PwithoutSociety=true")
    command.append(":runGameTestServer")
    returned = 0 if args.verify_only else subprocess.run(command, cwd=ROOT / "addon", check=False).returncode
    report = {"schema": 1, "source_commit": os.environ.get("GITHUB_SHA", "local"), "profile": profile,
              "recorded_at": datetime.now(timezone.utc).isoformat(), "status": "failed",
              "scope": "focused story and era founding diagnostics; full native acceptance remains separately required",
              "expected": expected, "test_sources_sha256": identities, "process_exit_code": returned,
              "game_test_build_sha256": hashlib.sha256((ROOT / "addon/build.gradle").read_bytes()).hexdigest(),
              "existing_era_fixture": "persisted native existing-world contexts; fresh-world founding is separate"}
    xml = world / "gametest-results.xml"
    try:
        report["passed"] = verify_report(xml, expected)
        if returned != 0:
            raise ValueError("Native process did not exit successfully")
        report["status"] = "passed"
    except (OSError, ET.ParseError, ValueError) as error:
        report["error"] = str(error)
    for source in [xml, world / "logs/latest.log", *sorted((world / "crash-reports").glob("*.txt"))[-2:]]:
        if source.is_file() and 0 < source.stat().st_size <= 8 * 1024 * 1024:
            (output / source.name).write_text(scrub(source.read_text(errors="replace")))
    (output / "result.json").write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps({key: report[key] for key in ("status", "profile", "process_exit_code", "passed", "error") if key in report}))
    return 0 if report["status"] == "passed" else 1


if __name__ == "__main__":
    sys.exit(main())
