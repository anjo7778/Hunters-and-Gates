"""Run adversarial controls against a disposable copy of actual solo evidence."""
import argparse
import json
import re
import shutil
import tempfile
from pathlib import Path

from verify_monarch_solo_trial import audit, load, field, rows, fact


def controls(source):
    accepted = audit(source)
    results = []
    with tempfile.TemporaryDirectory(prefix="hg-solo-audit-") as scratch:
        copy = Path(scratch) / "campaign"
        copy.mkdir()
        for name in ("launch.json", "gradle.log"):
            shutil.copyfile(source / name, copy / name)
        for name in ("native", "actual-native-save"):
            shutil.copytree(source / name, copy / name)
        original_log = (copy / "gradle.log").read_text(encoding="utf-8")
        authority = field(load(source / "actual-native-save/huntersgates_world_powers.dat"), "authority_v1", 10)
        used_casts = {fact(f)["native_cast"] for attempt in rows(authority, "attempts") for f in rows(attempt, "facts")}
        payment = next(line for line in original_log.splitlines() if "HG_SOLO_NATIVE_PAYMENT" in line
                       and re.search(r"event=(\S+)", line).group(1) in used_casts)
        spawn = next(line for line in original_log.splitlines() if "HG_MONARCH_SOLO_ORIGINAL_SPAWN" in line)
        mutations = {
            "missing_native_debit": original_log.replace(payment, ""),
            "zero_native_debit": original_log.replace(payment, re.sub(r"paid=\d+", "paid=0", payment)),
            "foreign_body": original_log.replace(payment, re.sub(r"body=\S+", "body=00000000-0000-0000-0000-000000000001", payment)),
            "foreign_realm": original_log.replace(payment, payment.replace("world=huntersgates:monarch_trials", "world=minecraft:overworld")),
            "weakened_native_guard": original_log.replace(spawn, spawn.replace("level=100", "level=1")),
            "substituted_native_guard": original_log.replace(spawn, spawn.replace("minecraft:vindicator", "minecraft:husk")),
            "missing_original_guard": original_log.replace(spawn, ""),
        }
        for name, log in mutations.items():
            if log == original_log:
                raise ValueError("Control did not change its intended evidence: " + name)
            (copy / "gradle.log").write_text(log, encoding="utf-8")
            try:
                audit(copy)
            except (ValueError, KeyError) as error:
                results.append(dict(control=name, rejected=True, reason=str(error)))
            else:
                raise ValueError("Invalid evidence accepted: " + name)
        (copy / "gradle.log").write_text(original_log, encoding="utf-8")
        report = copy / "native/gametest-results.xml"
        import xml.etree.ElementTree as ET
        tree = ET.parse(report)
        ET.SubElement(tree.find(".//testcase"), "failure", message="control")
        tree.write(report, encoding="utf-8")
        try:
            audit(copy)
        except ValueError as error:
            results.append(dict(control="failed_native_case", rejected=True, reason=str(error)))
        else:
            raise ValueError("Failed native result accepted")
    return dict(status="pass", original_source=accepted["source_commit"], controls=results,
                scope="derived_negative_controls_on_disposable_copies_of_actual_evidence")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run", type=Path)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    text = json.dumps(controls(args.run.resolve()), indent=2) + "\n"
    if args.output:
        args.output.write_text(text, encoding="utf-8")
    print(text, end="")
