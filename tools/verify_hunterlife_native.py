"""Verify HunterLife-only native regression and exact top-level runtime proof."""
import argparse
import hashlib
import json
from pathlib import Path
import re

from family_evidence import catalog_at, catalog_hash_at, verify_gameplay
from verify_slr_addon_trial import bounded, check_runtime_log, compare_native

ROOT = Path(__file__).resolve().parents[1]


DIAGNOSTIC_PROFILES = {
    "hunterlife-providers": [
        "mca-crime",
        "restaurants-and-taverns",
        "playerrevive",
        "creativecore",
        "minecraft-comes-alive-reborn",
        "brewin-and-chewin",
        "refurbished-furniture",
        "framework",
        "staged-food"
    ],
    "hunterlife-revive": [
        "playerrevive",
        "creativecore"
    ],
    "hunterlife-mca": [
        "minecraft-comes-alive-reborn"
    ],
    "hunterlife-crime": [
        "mca-crime",
        "playerrevive",
        "creativecore",
        "minecraft-comes-alive-reborn"
    ]
}


def select(lock, profile):
    if profile == "hunterlife":
        return [lock["hunter"], *lock["dependencies"]]
    roles = DIAGNOSTIC_PROFILES[profile]
    selected = [item for item in lock["dependencies"] if item["role"] in roles]
    if (len(selected) != len(roles) or {item["role"] for item in selected} != set(roles)
            or any("hunterbond" in item["modIds"] for item in selected)):
        raise ValueError("Incomplete or invalid provider diagnostic profile")
    return selected


def verify(source, profile="hunterlife"):
    if not re.fullmatch(r"[a-f0-9]{40}", source):
        raise ValueError("Exact source commit required")
    lock = json.loads((ROOT / "addon/hunterlife-dependency-trial.audit.json").read_text(encoding="utf-8"))
    selected = select(lock, profile)
    digest = hashlib.sha256(":".join(item["sha256"] for item in selected).encode()).hexdigest()[:24]
    baseline = ROOT / "addon/build/gametest-world"
    trial = ROOT / "addon/build" / ("slr-addon-gametest-" + profile + "-" + digest)
    for directory in (baseline, trial):
        verify_gameplay(catalog_at(ROOT), json.loads(bounded(directory / "family-evidence.json")),
                        source, catalog_hash_at(ROOT))
    passed = compare_native(bounded(baseline / "gametest-results.xml"), bounded(trial / "gametest-results.xml"))
    check_runtime_log(bounded(trial / "logs/latest.log").decode("utf-8"), selected, ("native-server",))
    return {"schema": 1, "scope": "isolated-hunterlife-native-regression-only",
            "source_commit": source, "profile": profile, "native_passed": passed,
            "verified_top_level": [item["modIds"] for item in selected],
            "hunterlife_relationship_gameplay_passed": False, "rendered_passed": False,
            "approvedForActivation": False}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    parser.add_argument("--profile", choices=["hunterlife", *DIAGNOSTIC_PROFILES], default="hunterlife")
    args = parser.parse_args()
    print(json.dumps(verify(args.source, args.profile), indent=2))
