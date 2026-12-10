"""Require the original five native staff cases and inspected provider archives."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
from xml.etree import ElementTree as ET

import wukong_provider as provider


ROOT = Path(__file__).resolve().parents[1]
RUNTIME = ROOT / "wukong-port-compile/build/gametest-world"
LIBRARIES = ROOT / "wukong-port-compile/build/libs"
EXPECTED = {name.lower() for name in (
    "exactStaffRegistryHasNoPlayableSpells",
    "originalStaffAnimationClipsLoadOnDedicatedServer",
    "nativeStanceRequestsPreserveFocusAndRejectInvalidInput",
    "originalNativePacketGuardAllowsOnlyMatchingPhysicalInput",
    "stanceHandoffUsesTheActuallyTickedNativeDecayKey",
)}


def verify(source: str, runtime: Path = RUNTIME, libraries: Path = LIBRARIES) -> dict:
    """Apply the unchanged gate from wukong-staff-port.yml."""
    report = Path(runtime) / "gametest-results.xml"
    if not report.is_file() or report.stat().st_size > 1024 * 1024:
        raise ValueError("Missing or oversized native staff report")
    cases = list(ET.parse(report).getroot().iter("testcase"))
    if (len(cases) != len(EXPECTED)
            or {case.get("name") for case in cases} != EXPECTED
            or any(not case.get("classname", "").startswith("wukong:")
                   or case.get("status", "run") not in {"run", "pass", "passed"}
                   or any(case.find(tag) is not None for tag in ("failure", "error", "skipped"))
                   for case in cases)):
        raise ValueError("Every exact native staff GameTest must pass once without skips")
    if not re.fullmatch("[0-9a-f]{40}", source):
        raise ValueError("Missing exact native staff source identity")
    folder = Path(libraries)
    runtime_bytes = (folder / provider.FILENAME).read_bytes()
    sources = (folder / provider.SOURCES_FILENAME).read_bytes()
    evidence = {
        "schema": 1,
        "status": "pass",
        "source_commit": source,
        "tests": sorted(EXPECTED),
        "passed": len(cases),
        "report_sha256": hashlib.sha256(report.read_bytes()).hexdigest(),
        "runtime": provider.inspect_provider(runtime_bytes),
        "sources": provider.inspect_sources(sources, runtime_bytes),
    }
    report.with_name("native-results.json").write_text(
        json.dumps(evidence, indent=2) + "\n", encoding="utf-8")
    return evidence


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, help="Exact source commit SHA")
    parser.add_argument("--runtime", type=Path, default=RUNTIME,
                        help="Directory containing the original native GameTest XML")
    parser.add_argument("--libraries", type=Path, default=LIBRARIES,
                        help="Directory containing the original runtime and source archives")
    args = parser.parse_args()
    print(json.dumps(verify(args.source, args.runtime, args.libraries), indent=2))


if __name__ == "__main__":
    main()
