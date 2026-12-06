"""Verify HunterLife-only native regression and exact top-level runtime proof."""
import argparse
import hashlib
import json
from pathlib import Path
import re

from family_evidence import catalog_at, catalog_hash_at, verify_gameplay
from verify_slr_addon_trial import bounded, check_runtime_log, compare_native

ROOT = Path(__file__).resolve().parents[1]


def verify(source):
    if not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required")
    lock = json.loads((ROOT / "addon/hunterlife-dependency-trial.audit.json").read_text(encoding="utf-8"))
    selected = [lock["hunter"], *lock["dependencies"]]
    digest = hashlib.sha256(":".join(item["sha256"] for item in selected).encode()).hexdigest()[:24]
    baseline = ROOT / "addon/build/gametest-world"
    trial = ROOT / "addon/build" / ("slr-addon-gametest-hunterlife-" + digest)
    for directory in (baseline, trial):
        verify_gameplay(catalog_at(ROOT), json.loads(bounded(directory / "family-evidence.json")),
                        source, catalog_hash_at(ROOT))
    passed = compare_native(bounded(baseline / "gametest-results.xml"), bounded(trial / "gametest-results.xml"))
    check_runtime_log(bounded(trial / "logs/latest.log").decode("utf-8"), selected, ("native-server",))
    return {"schema": 1, "scope": "isolated-hunterlife-native-regression-only",
            "source_commit": source, "native_passed": passed,
            "verified_top_level": [item["modIds"] for item in selected],
            "hunterlife_relationship_gameplay_passed": False, "rendered_passed": False,
            "approvedForActivation": False}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    args = parser.parse_args()
    print(json.dumps(verify(args.source), indent=2))
