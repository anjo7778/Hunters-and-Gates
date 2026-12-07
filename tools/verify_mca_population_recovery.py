"""Require original native queue admission evidence, never full gameplay acceptance."""
import argparse
import json
from pathlib import Path
import re
import subprocess

from verify_slr_addon_trial import bounded, native_cases, check_runtime_log
from inspect_mca_population_recovery import SHA256

ROOT = Path(__file__).resolve().parents[1]
CASE = "canonicalownersrejectautomaticmcaqueuewithoutdisablingordinaryadmission"
MARKER = "HG_MCA_POPULATION_QUEUE city=refused food=refused ordinary=admitted forged=admitted scope=queue-only"


def verify(source):
    if not re.fullmatch(r"[a-f0-9]{40}", source) or subprocess.check_output(
            ["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip() != source:
        raise ValueError("Exact source checkout required")
    build = ROOT / "addon/build"
    runs = list(build.glob("slr-addon-gametest-hunterlife-mca-*-population-recovery"))
    if len(runs) != 1:
        raise ValueError("Expected unique isolated MCA queue runtime")
    trial = runs[0]
    for directory in (build / "gametest-world", trial):
        cases = native_cases(bounded(directory / "gametest-results.xml"))
        if len(cases) != 1 or list(cases.values()) != [{"passed": 1, "skipped": 0}] or not all(
                k[1].lower().endswith(CASE) for k in cases):
            raise ValueError("Focused case did not execute exactly once successfully")
    log = bounded(trial / "logs/latest.log").decode("utf-8")
    lock = json.loads(bounded(ROOT / "addon/hunterlife-dependency-trial.audit.json"))
    items = [x for x in lock["dependencies"] if x["role"] == "minecraft-comes-alive-reborn"]
    if len(items) != 1 or items[0]["sha256"] != SHA256:
        raise ValueError("Unexpected original provider pin")
    check_runtime_log(log, items, ("native-server",))
    if log.count(MARKER) != 1:
        raise ValueError("Missing or duplicate native queue witness")
    config = json.loads(bounded(trial / "config/mca.json"))
    if config.get("launchIntoDestiny") is not False or config.get("overwriteOriginalVillagers") is not True:
        raise ValueError("Population isolation must retain ordinary automatic conversion")
    return {"source_commit": source, "scope": "focused-native-queue-admission-only",
            "native_queue_admission_passed": True, "full_regression_passed": False,
            "physical_conversion_and_reopen_passed": False, "approved_for_activation": False}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True)
    print(json.dumps(verify(parser.parse_args().source), indent=2))
