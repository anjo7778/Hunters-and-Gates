"""Compare four independently created original-era worlds at the same source and seeds.

Each input must first pass the complete rendered/native verifier. The comparison
then requires identical ordinary civilian plans and real differences in the
frozen Hunter institutions, starting resources and observed Life age cohorts.
"""
from pathlib import Path
import argparse
from datetime import datetime, timezone
import json
import os
import re

from verify_era_smoke import ERAS, require, verify


def compare(artifacts, source):
    require(source == "local" or re.fullmatch(r"[0-9a-f]{40}", source) is not None,
            "An exact source commit is required for the four independent worlds.")
    reports = {}
    for era in ERAS:
        path = Path(artifacts) / ("huntersgates-original-era-" + era + "-" + source)
        reports[era] = verify(path, source, era)
    first = reports[ERAS[0]]
    plans = first["ready_native"]["modern_plans"]
    config = first["ready_native"]["country_config"]
    require(all(r["ready_native"]["modern_plans"] == plans and r["ready_native"]["country_config"] == config
                for r in reports.values()), "Changing Hunter starting era changed same-seed civilian city, road or transit plans.")
    require(len({r["world_folder"] for r in reports.values()}) == 4,
            "The four era receipts do not identify independent actual save folders.")
    require(len({r["fresh_load"]["settings_sha256"] for r in reports.values()}) == 4,
            "Four-era runs reused one frozen starting configuration.")
    require([reports[era]["initial_native"]["guilds"] for era in ERAS] == [0, 80, 200, 200],
            "The real native founding guild presence does not match the pinned catalog and frozen eras.")
    age_max = [reports[era]["ready_native"]["age_max"] for era in ERAS]
    require(all(left < right for left, right in zip(age_max, age_max[1:])),
            "Actual starting Life age cohorts do not differ across the four selected eras.")
    for field in ("native_guild_treasury", "native_guild_levels", "native_guild_reputation"):
        values = [reports[era]["initial_native"][field] for era in ERAS]
        require(values[0] == 0 and all(left < right for left, right in zip(values, values[1:])),
                "Actual native starting institution resources do not mature across the four eras: " + field)
    selected = {}
    for era, report in reports.items():
        selected[era] = {
            "world_folder": report["world_folder"],
            "settings_sha256": report["fresh_load"]["settings_sha256"],
            "actual_native_identity_sha256": report["initial_native"]["identity_sha256"],
            "actual_guilds": report["initial_native"]["guilds"],
            "actual_guild_levels": report["initial_native"]["native_guild_levels"],
            "actual_guild_treasury": report["initial_native"]["native_guild_treasury"],
            "actual_guild_reputation": report["initial_native"]["native_guild_reputation"],
            "actual_founder_age_range": [report["ready_native"]["age_min"], report["ready_native"]["age_max"]],
            "actual_native_institutions": report["native_institutions"],
            "actual_linked_backstory": report["ready_native"]["linked_backstory"],
        }
    return {
        "schema": 1, "status": "passed", "source_commit": source,
        "recorded_at": datetime.now(timezone.utc).isoformat(),
        "world_seed": 24, "society_seed": 718, "country_config": config,
        "identical_civilian_plans": plans, "actual_worlds": selected,
        "scope": "Four independently UI-created worlds; complete native/rendered evidence verified before comparison. Identical civilian plans, different actual Hunter starting institutions/resources and Life cohorts. No claim of simulated past player victories or physical historical disaster damage.",
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--artifacts", type=Path, required=True)
    parser.add_argument("--expected-source", default=os.environ.get("GITHUB_SHA", "local"))
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    try:
        result = compare(args.artifacts, args.expected_source)
    except (OSError, ValueError, KeyError, TypeError) as error:
        result = {"schema": 1, "status": "failed", "source_commit": args.expected_source,
                  "recorded_at": datetime.now(timezone.utc).isoformat(), "error": str(error)}
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, indent=2) + "\n")
        raise
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + "\n")
    print("Accepted four real starting-era contexts with unchanged civilian plans at " + args.expected_source)


if __name__ == "__main__":
    main()
