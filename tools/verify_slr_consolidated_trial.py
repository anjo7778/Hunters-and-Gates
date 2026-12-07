"""Exact-source isolated matrix verifier. Regression evidence, not activation."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess

from family_evidence import catalog_at, catalog_hash_at, verify_gameplay
from verify_slr_addon_trial import (
    ROOT, bounded, check_client, check_runtime_log, compare_native,
    native_cases, reviewed_candidates,
)
from verify_client_smoke import verify as verify_rendered
from verify_slr_system_route_recovery import verify_order

PROFILES = ("baseline", "auras", "hunterlife", "both")
REVIVE_CASE = "restoredcrimequeryreadsexistingnativebleedingwithoutmutation"
MCA_CASE = "canonicalownersrejectautomaticmcaqueuewithoutdisablingordinaryadmission"
REVIVE_MARKER = "HG_REVIVE_QUERY existing_attachment=unchanged untouched=unchanged disabled=honored recovered=observed"
MCA_MARKER = "HG_MCA_POPULATION_QUEUE city=refused food=refused ordinary=admitted forged=admitted scope=queue-only"


def items_for(profile, addon, hunter):
    if profile not in PROFILES:
        raise ValueError("Unknown profile")
    # Gradle uses auras, hunter, then the reviewed nine providers, in that exact order.
    result = []
    if profile in ("auras", "both"):
        result.extend(reviewed_candidates(addon, "auras"))
    if profile in ("hunterlife", "both"):
        original, = reviewed_candidates(addon, "hunterlife")
        if hunter.get("schema") != 1 or hunter.get("scope") != "isolated-hunterlife-dependency-trial-only" or (
                hunter.get("approvedForActivation") is not False or len(hunter.get("dependencies", [])) != 9):
            raise ValueError("Invalid exact provider trial lock")
        expected = hunter["hunter"]
        if any(original[k] != expected[k] for k in ("projectID", "fileID", "filename", "size", "sha256", "modIds")):
            raise ValueError("HunterLife audit pins differ")
        result.extend([expected, *hunter["dependencies"]])
    ids = [x for item in result for x in item["modIds"]]
    if (len(set(ids)) != len(ids) or len({item["sha256"] for item in result}) != len(result)
            or len({item["filename"].casefold() for item in result}) != len(result)):
        raise ValueError("Duplicate top-level native provider")
    return result


def directories(profile, items):
    if profile == "baseline":
        return "gametest-world", "client-test-world"
    key = profile + "-" + hashlib.sha256(":".join(x["sha256"] for x in items).encode()).hexdigest()[:24]
    suffix = "-population-recovery" if profile in ("hunterlife", "both") else ""
    return "slr-addon-gametest-" + key + suffix, "slr-addon-client-" + key + suffix


def require_source(source):
    if not re.fullmatch(r"[a-f0-9]{40}", source) or subprocess.check_output(
            ["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip() != source:
        raise ValueError("Exact checked-out source required")


def verify_policy(run):
    config = json.loads(bounded(run / "config/mca.json"))
    if config.get("launchIntoDestiny") is not False or config.get("overwriteOriginalVillagers") is not True:
        raise ValueError("MCA policy must retain ordinary automatic conversion")


def native(source, profile, items):
    build = ROOT / "addon/build"
    baseline = build / "gametest-world"
    run = build / directories(profile, items)[0]
    for folder in {baseline, run}:
        verify_gameplay(catalog_at(ROOT), json.loads(bounded(folder / "family-evidence.json")),
                        source, catalog_hash_at(ROOT))
    original = bounded(baseline / "gametest-results.xml")
    candidate = bounded(run / "gametest-results.xml")
    passed = compare_native(original, candidate)
    cases = native_cases(candidate)
    for expected in (REVIVE_CASE, MCA_CASE):
        found = [v for k,v in cases.items() if k[1].lower().endswith(expected)]
        if found != [{"passed": 1, "skipped": 0}]:
            raise ValueError("Missing reconstructed native component control: " + expected)
    log = bounded(run / "logs/latest.log").decode("utf-8")
    check_runtime_log(log, items, ("native-server",))
    if profile in ("hunterlife", "both"):
        verify_policy(run)
        for marker in (REVIVE_MARKER, MCA_MARKER):
            if log.count(marker) != 1:
                raise ValueError("Missing native component execution witness: " + marker)
    return passed


def rendered(source, profile, items):
    run = ROOT / "addon/build" / directories(profile, items)[1]
    evidence = run / "client-evidence"
    result = json.loads(bounded(evidence / "result.json"))
    verify_rendered(evidence, expected=source)
    verify_order(result.get("native_system_route_order", {}))
    if items:
        check_client(result, items, source)
        check_runtime_log(bounded(run / "logs/latest.log").decode("utf-8"), items,
                          ("client-title", "client-reconnected", "client-completed"))
    if profile in ("hunterlife", "both"):
        verify_policy(run)
    if profile in ("auras", "both"):
        proof = result.get("slr_aura_key_state", {})
        if proof.get("scope") != "native-key-and-client-visibility-only" or not all(
                proof.get(x) is True for x in ("active_observed", "inactive_observed", "progression_unchanged")) or not (
                proof.get("native_key") == "key.sololeveling.ability_4" and proof.get("palette")
                and {"slr_auras_on","slr_auras_off"}.issubset(result.get("screenshots", {}))):
            raise ValueError("Missing actual Auras native-key and capture evidence")
    return True


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--profile", choices=PROFILES, required=True)
    parser.add_argument("--source", required=True)
    parser.add_argument("--stage", choices=("native","rendered"), required=True)
    args = parser.parse_args()
    require_source(args.source)
    addon = json.loads(bounded(ROOT / "addon/slr-addon-trial.audit.json"))
    hunter = json.loads(bounded(ROOT / "addon/hunterlife-dependency-trial.audit.json"))
    selected = items_for(args.profile, addon, hunter)
    outcome = (native if args.stage == "native" else rendered)(args.source,args.profile,selected)
    print(json.dumps(dict(scope="consolidated-isolated-regression-only", source_commit=args.source,
                          profile=args.profile, stage=args.stage, outcome=outcome,
                          provider_ids=sorted(x for item in selected for x in item["modIds"]),
                          hunterlife_complete_gameplay_passed=False, custom_monarch_aura_passed=False,
                          approved_for_activation=False), indent=2))
