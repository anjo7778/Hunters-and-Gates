"""Derive observations from one retained local execution; never an acceptance receipt."""
from pathlib import Path
import argparse
import gzip
import hashlib
import json
import re
import sys
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument("stage")
args = parser.parse_args()
workspace = Path(__file__).resolve().parent
repository = workspace / "monarch-development"
folder = workspace / "validation-brood-20261208" / args.stage
launch = json.loads((folder / "launch.json").read_text())
assert "exit_code" in launch, "Refuse an unfinished execution"
output = folder / "diagnostic-summary.json"
assert not output.exists(), "Keep original derived observations immutable"
sys.path.insert(0, str(repository / "tools"))
from verify_monarch_authority_expedition import read_nbt, field, rows, uid, fact

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

result = {
    "schema": 1,
    "scope": "derived_local_diagnostic_observations_not_acceptance",
    "source_commit": launch["source_commit"],
    "source_tree": launch["source_tree"],
    "dirty_source": launch["dirty_source"],
    "source_commit_after": launch.get("source_commit_after"),
    "dirty_source_after": launch.get("dirty_source_after"),
    "exit_code": launch["exit_code"],
    "ci_receipt": False,
    "launch_sha256": digest(folder / "launch.json"),
    "gradle_log_sha256": digest(folder / "gradle.log"),
}
retention = json.loads((folder / "retention.json").read_text())
mismatches = []
for name, expected in retention["files"].items():
    path = folder / "originals" / name
    if path.stat().st_size != expected["bytes"] or digest(path) != expected["sha256"]:
        mismatches.append(name)
assert not mismatches, mismatches
result["verified_retained_file_count"] = len(retention["files"])

xml = folder / "originals/gametest-results.xml"
if xml.exists():
    root = ET.parse(xml).getroot()
    cases = list(root.iter("testcase"))
    result["xml"] = {
        "sha256": digest(xml), "executed_cases": len(cases),
        "failures": len(list(root.iter("failure"))),
        "errors": len(list(root.iter("error"))),
        "skips": len(list(root.iter("skipped"))),
        "cases": [{"name": case.get("name"), "classname": case.get("classname"),
                   "failures": [failure.get("message") for failure in case.iter("failure")]}
                  for case in cases],
    }

observations = {}
payments = []
log = folder / "originals/logs/latest.log"
if log.exists():
    for line in log.read_text().splitlines():
        match = re.search(r"(HG_MONARCH_NPC_[A-Z_]+) (\{.*\})$", line)
        if match:
            observations.setdefault(match[1], []).append(json.loads(match[2]))
        marker = "HG_MONARCH_NPC_PLANNER_PAYMENT "
        if marker in line:
            payment = dict(part.split("=", 1) for part in line.split(marker, 1)[1].split())
            for key in ("paid_fatigue", "native_tick", "world_tick"):
                payment[key] = int(payment[key])
            payments.append(payment)
result["observed_planner_payments"] = payments
result["observations"] = observations

nbt = folder / "originals/world/data/huntersgates_world_powers.dat"
if nbt.exists():
    native = field(field(read_nbt(nbt.read_bytes()), "data", 10), "authority_v1", 10)
    result["native_nbt_sha256"] = digest(nbt)
    result["authority_schema"] = field(native, "schema", 3)
    result["attempts"] = [
        {"id": uid(attempt, "id"), "holder": field(attempt, "holder", 8),
         "monarch": field(attempt, "monarch", 8), "stage": field(attempt, "stage", 8),
         "status": field(attempt, "status", 8), "started_at": field(attempt, "started_at", 4),
         "ended_at": field(attempt, "ended_at", 4),
         "facts": [fact(value) for value in rows(attempt, "facts")],
         "qualifying_events": [uid(value, "event") for value in rows(attempt, "qualifying")]}
        for attempt in rows(native, "attempts")
    ]
    result["progress"] = [
        {"holder": field(value, "holder", 8), "monarch": field(value, "monarch", 8),
         **{key: uid(value, key) if key in value else None for key in ("attunement", "partial", "complete")}}
        for value in rows(native, "progress")
    ]

manifest_path = folder / "originals/monarch-npc-trial-prefix-source.json"
if manifest_path.exists():
    manifest = json.loads(manifest_path.read_text())
    result["fresh_world_run"] = manifest["fresh_world_run"]
    result["runtime_profile"] = manifest["runtime_profile"]
    result["source_file_count"] = len(manifest["source_files"])
    result["compiled_file_count"] = len(manifest["compiled_files"])
    previous = repository / "docs/verification/monarch-authority-20261208/plague-infection-protocol/runs/native-plague-infection-routes/originals/monarch-npc-trial-prefix-source.json.gz"
    baseline = json.loads(gzip.decompress(previous.read_bytes()))
    comparison = {
        group: [key for key in sorted(set(baseline[group]) | set(manifest[group]))
                if baseline[group].get(key) != manifest[group].get(key)]
        for group in ("source_files", "compiled_files")
    }
    comparison["production_source_and_classes_unchanged"] = (
        not any(key.startswith("addon/src/main/") for key in comparison["source_files"])
        and not any(key.startswith("addon/build/classes/java/main/") for key in comparison["compiled_files"])
    )
    result["manifest_comparison_to_54d63174"] = comparison

output.write_text(json.dumps(result, indent=2) + "\n")
print(json.dumps({"output": str(output), "sha256": digest(output),
                  "verified_retained_files": result["verified_retained_file_count"],
                  "exit_code": result["exit_code"],
                  "cases": result.get("xml", {}).get("executed_cases"),
                  "failures": result.get("xml", {}).get("failures"),
                  "observation_counts": {key: len(value) for key, value in observations.items()},
                  "payments": payments}))
