"""Read-only recheck of the preserved charter passing-after diagnostic originals."""
from pathlib import Path
from collections import Counter
import datetime
import gzip
import hashlib
import json
import re
import xml.etree.ElementTree as ET
import zipfile

BASE = Path(__file__).resolve().parent
ORIGINAL = BASE / "original"
HEAD = "63ac5f0aec3bae3c3a68d2e2bada22cc23fcecfe"
TREE = "f5cb2f7e4ce2793ec8cc6390a871ed488cc01549"
RUN = 47214845260
JOB = 144641532203
CASE = "generatedprovisionednativeflightsreachcharterstockinbothdirections"
CONTROL = "savedexclusiveflightrejectsforeignpaidpassengersandwrongaircraft"
FILTER = "^(?:generatedProvisionedNativeFlightsReachCharterStockInBothDirections|savedExclusiveFlightRejectsForeignPaidPassengersAndWrongAircraft)$"
FINAL_ASSERTION = "Both generated PROVISIONED flights must reach actual charter stock inspection:"
DENIAL = "A charter requires a direct operating public flight to this airport."
STOCK_WAIT = "Wait for an empty aircraft at this airport with open doors for the selected destination."

def sha(raw):
    return hashlib.sha256(raw).hexdigest()

def read(name, root=BASE):
    return json.loads((root / name).read_text())

artifact = read("artifact.json")
archive = BASE / ("artifact-" + str(artifact["id"]) + ".zip")
raw_archive = archive.read_bytes()
assert len(raw_archive) == artifact["size_in_bytes"] == 42682
assert sha(raw_archive) == artifact["digest"].removeprefix("sha256:")
assert artifact["workflow_run"]["id"] == RUN
assert artifact["workflow_run"]["head_sha"] == HEAD
members = read("original-members.json")
with zipfile.ZipFile(archive) as bundle:
    assert bundle.testzip() is None
    names = [item.filename for item in bundle.infolist() if not item.is_dir()]
    assert len(names) == len(set(names)) == len(members) == 17
    assert set(names) == {item["path"] for item in members}
    for item in members:
        raw = bundle.read(item["path"])
        assert raw == (ORIGINAL / item["path"]).read_bytes()
        assert len(raw) == item["bytes"] and sha(raw) == item["sha256"]

originals = read("originals.json", ORIGINAL)
log_checks = []
for item in originals["logs"]:
    compressed = (ORIGINAL / item["archive"]).read_bytes()
    raw = gzip.decompress(compressed)
    assert len(compressed) == item["compressed_bytes"]
    assert sha(compressed) == item["compressed_sha256"]
    assert len(raw) == item["original_bytes"] and sha(raw) == item["original_sha256"]
    log_checks.append({"archive": item["archive"], "bytes": len(raw), "sha256": sha(raw)})
for item in originals["copies"]:
    raw = (ORIGINAL / item["file"]).read_bytes()
    assert len(raw) == item["bytes"] and sha(raw) == item["sha256"]

job_receipt = read("job-log-receipt.json")
job_raw = gzip.decompress((BASE / "job-original.log.gz").read_bytes())
assert len(job_raw) == job_receipt["original_decoded_bytes"]
assert sha(job_raw) == job_receipt["original_decoded_sha256"]
job_text = job_raw.decode("utf-8")
assert re.search(r"git log -1 --format=%H\n[^\n]*" + HEAD, job_text)

commit = read("remote-commit-original.json")
run = read("run-final.json")
assert commit["sha"] == HEAD and commit["tree"]["sha"] == TREE
assert run["id"] == RUN and run["head_sha"] == HEAD
assert run["head_commit"]["tree_id"] == TREE
assert run["head_branch"] == "diagnostic/phase7-native-transition-20261203"
assert run["path"] == ".github/workflows/phase7-native-charter-diagnostic.yml"
assert run["event"] == "push" and run["status"] == "completed" and run["conclusion"] == "success"
jobs = read("jobs-final.json")["jobs"]
assert len(jobs) == 1 and jobs[0]["id"] == JOB and jobs[0]["conclusion"] == "success"

source = read("source.json", ORIGINAL)
frozen = read("frozen-source-inputs.json")
assert source["source_commit"] == HEAD and source["source_tree"] == TREE
assert int(source["run_id"]) == RUN and int(source["run_attempt"]) == 1
expected_inputs = {item["path"]: item for item in frozen["files"]}
assert len(expected_inputs) == len(source["files"]) == 19
assert {item["path"] for item in source["files"]} == set(expected_inputs)
for item in source["files"]:
    expected = expected_inputs[item["path"]]
    assert item["bytes"] == expected["bytes"] and item["sha256"] == expected["sha256"]
expected_changed = {
    "addon/src/main/java/com/huntersandgates/transport/service/PrivateAirService.java",
    "addon/src/main/java/com/huntersandgates/transport/service/TransportState.java",
}
assert set(frozen["changed_source_inputs"]) == expected_changed
assert frozen["native_tests_workflow_build_runtime_and_bounds_unchanged"]
compare = read("before-after-compare-original.json")
assert compare["total_commits"] == 1
assert {item["filename"] for item in compare["files"]} == expected_changed
before_inputs = {item["path"]: item for item in read("frozen-source-inputs.json", BASE.parent / "hosted-before-1")["files"]}
assert {path for path in expected_inputs if expected_inputs[path]["sha256"] != before_inputs[path]["sha256"]} == expected_changed

selection = read("selection.json", ORIGINAL)
assert selection["filter"] == FILTER
assert selection["expected_case_count"] == 2 and selection["expected_registered_count"] == 773
assert selection["cases"] == [
    {"name": "generatedProvisionedNativeFlightsReachCharterStockInBothDirections", "batch": "huntersgates_native_charter_catalog", "timeout_ticks": 2000},
    {"name": "savedExclusiveFlightRejectsForeignPaidPassengersAndWrongAircraft", "batch": "defaultBatch", "timeout_ticks": 100},
]
assert selection["excluded_case_names"] == []
xml_raw = (ORIGINAL / "native.xml").read_bytes()
xml = ET.fromstring(xml_raw)
cases = []
for case in xml.iter("testcase"):
    issues = [{"kind": child.tag, "attributes": dict(child.attrib), "text": child.text}
              for child in case if child.tag in {"failure", "error", "skipped"}]
    cases.append({"classname": case.get("classname"), "name": case.get("name"), "issues": issues})
assert Counter((case["classname"], case["name"]) for case in cases) == Counter({("huntersgates:empty", CASE): 1, ("huntersgates:empty", CONTROL): 1})
assert all(case["issues"] == [] for case in cases)
assert next(case for case in cases if case["name"] == CONTROL)["issues"] == []
assert sum(len(list(xml.iter(tag))) for tag in ["error", "skipped"]) == 0
identity_hash = sha(json.dumps(sorted((case["classname"], case["name"]) for case in cases), separators=(",", ":"), ensure_ascii=True).encode())

native_raw = gzip.decompress((ORIGINAL / "native-latest.log.gz").read_bytes())
native_text = native_raw.decode("utf-8")
mods = []
in_mods = False
blocks = 0
for line in native_text.splitlines():
    if "Mod List:" in line:
        in_mods = True
        blocks += 1
        continue
    if not in_mods:
        continue
    match = re.search(r"\t\t(.+)\s+([^\s]+)\s+\(([a-z0-9_.-]+)\)\s*$", line)
    if match:
        mods.append({"id": match[3], "version": match[2], "display": match[1]})
    elif line.strip() and "Name Version (Mod Id)" not in line:
        in_mods = False
expected_mods = {item["id"]: item["version"] for item in read("expected-runtime-profile.json")["actual_mods"]}
assert blocks == 1 and len(mods) == len(expected_mods) == 20
assert {item["id"]: item["version"] for item in mods} == expected_mods == selection["expected_runtime_id_versions"]
witnesses = re.findall(r"HG_DIAGNOSTIC_ONLY: (\d+) of (\d+) native tests selected by (.*?); this is not a full acceptance run", native_text)
assert witnesses == [("2", "773", FILTER)]
assert re.findall(r"(\d+) GAME TESTS COMPLETE", native_text) == ["2"]
assert re.findall(r"All (\d+) required tests passed", native_text) == ["2"]
assert "required tests failed" not in native_text

command = read("command.json", ORIGINAL)
assert command["source_commit"] == HEAD and command["working_directory"] == "addon"
assert command["argv"] == ["./gradlew", "--no-daemon", "-I", "/home/runner/work/_temp/phase7-native-charter.gradle", "-PfullPackRuntime=true", "-PcityRuntime=true", "-PtransportRuntime=true", "-PgameTestFilter=" + FILTER, "runGameTestServer"]
launch = read("native-java-launch.json", ORIGINAL)
vm = (ORIGINAL / "gameTestServerRunVmArgs.txt").read_text()
program = (ORIGINAL / "gameTestServerRunProgramArgs.txt").read_text()
assert launch["mainClass"] == "net.neoforged.devlaunch.Main"
assert launch["selectedEnvironment"] == {} and launch["argumentProviders"] == []
assert len(launch["classpath"]) == 114
assert launch["args"] == ["@/home/runner/work/Hunters-and-Gates/Hunters-and-Gates/addon/build/moddev/gameTestServerRunProgramArgs.txt"]
assert "-Dhuntersgates.gameTestFilter=" + FILTER in vm
assert "--launchTarget\nforgeserverdev" in program
assert "--fml.mcVersion\n1.21.1" in program and "--fml.neoForgeVersion\n21.1.259" in program
actual_args = json.dumps(command) + json.dumps(launch) + vm + program
assert "timber" not in actual_args.lower()
assert not re.search(r"-Xm[xs]|-XX:ActiveProcessorCount|org.gradle.workers.max", actual_args)

exit_record = read("native-exit.json", ORIGINAL)
assert exit_record["source_commit"] == HEAD and exit_record["returncode"] == 0
hosted = read("result.json", ORIGINAL)
assert hosted["evidence_errors"] == [] and hosted["exact_selected_case_receipt"] is True
assert hosted["all_diagnostic_cases_passed"] is True and hosted["full_acceptance"] is False
assert hosted["actual_identity_sha256"] == identity_hash

pattern = re.compile(r"HG_NATIVE_CHARTER_CATALOG control=(\S+) origin=(\S+) destination=(\S+) offer=(.*?) native_millis=(\d+) world_tick=(\d+) unchanged=(true|false)$")
offers = []
for number, line in enumerate(native_text.splitlines(), 1):
    match = pattern.search(line)
    if match:
        offers.append({"native_log_line": number, "control": match[1], "origin": match[2], "destination": match[3], "offer": match[4], "native_millis": int(match[5]), "world_tick": int(match[6]), "unchanged": match[7] == "true"})
assert len(offers) == 16 and all(item["unchanged"] for item in offers)
assert len({item["control"] for item in offers}) == 16
assert {item["world_tick"] for item in offers} == {51}
assert {item["native_millis"] for item in offers} == {1796336094235}
generated = [item for item in offers if item["control"].startswith("generated_")]
assert len(generated) == 2
assert {item["control"] for item in generated} == {"generated_mtr/native_charter_catalog_regression/0", "generated_mtr/native_charter_catalog_regression/1"}
assert all("available=false" in item["offer"] and STOCK_WAIT in item["offer"] for item in generated)
for item in offers:
    assert job_text.count("HG_NATIVE_CHARTER_CATALOG control=" + item["control"] + " ") == 1
assert FINAL_ASSERTION not in native_text
before_offers = read("offer-witnesses.json", BASE.parent / "hosted-before-1")["observations"]
old_controls = {item["control"]: (item["origin"], item["destination"], item["offer"]) for item in before_offers if not item["control"].startswith("generated_")}
new_controls = {item["control"]: (item["origin"], item["destination"], item["offer"]) for item in offers if not item["control"].startswith("generated_")}
assert old_controls == new_controls and len(new_controls) == 14

receipt = {
    "schema": 1, "recorded_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(),
    "repository": "anjo7778/Hunters-and-Gates", "run_id": RUN, "job_id": JOB,
    "source_commit": HEAD, "source_tree": TREE, "frozen_local_source": frozen["local_frozen_source"],
    "source_inputs_verified": 19, "only_reviewed_two_production_inputs_changed": True, "test_workflow_runtime_and_bounds_unchanged": True,
    "artifact": {"id": artifact["id"], "bytes": len(raw_archive), "sha256": sha(raw_archive), "crc_valid": True, "members_verified": len(members)},
    "original_logs_verified": log_checks, "complete_job_log": job_receipt,
    "xml": {"bytes": len(xml_raw), "sha256": sha(xml_raw), "cases": 2, "passed": 2, "failed": 0, "errors": 0, "skipped": 0, "duplicate_identities": 0, "identity_sha256": identity_hash, "identities_and_issues": cases},
    "runtime": {"actual_mods": mods, "actual_mods_equal_required_modern_profile": True, "classpath_entries": 114, "exact_full_pack_city_transport_command": True, "official_vm_program_argfiles_verified": True, "timber_property_enabled": False, "resource_overrides_present": False, "per_test_timeouts": [2000, 100]},
    "outcome": {"hosted_job": "success", "native_process_exit": 0, "hosted_evidence_integrity_errors": [], "all_diagnostic_cases_passed": True, "both_generated_directions_reach_stock_wait": True, "all_14_negative_controls_match_before": True, "original_exclusive_flight_control": "passed"},
    "observations": {"offer_calls": 16, "negative_control_calls": 14, "generated_direction_calls": 2, "all_recorded_snapshots_unchanged": True, "world_tick": 51, "native_millis": 1796336094235, "generated_direction_results": generated},
    "interpretation": "The unchanged frozen test passes after actual native readiness and all physical endpoint, production-route and fleet prerequisites. Both generated PROVISIONED directions reach the precise empty-aircraft stock wait; all14 negative-control results remain equal to before and every offer snapshot is unchanged. The original saved-exclusive-flight isolation control also passes.",
    "limits": ["Diagnostic-only 2-of-773 selection; not full Phase7 acceptance.", "The original required CI failures remain failures.", "This proves the catalog/stock-stage admission correction, not paid charter boarding, flight or reopen.", "The passing sequence includes assertRetired immediately after cleanup and again two ordinary game ticks later. These assertions cover exact prior owners, native depot/siding/route removal, modified blocks and owned chunk tickets; no unbounded future cleanup claim is made.", "Only the reviewed production identity extraction and offer-filter reference changed. This bounded pass does not supply a missing charter purchase, paid flight or same-world reopen receipt for the failed required journey."],
    "full_phase7_acceptance": False, "source_mutation": False, "native_test_rerun": False,
    "verification_script_sha256": sha(Path(__file__).read_bytes()),
}
(BASE / "verification-receipt.json").write_text(json.dumps(receipt, indent=2) + "\n")
(BASE / "offer-witnesses.json").write_text(json.dumps({"schema": 1, "source_commit": HEAD, "native_log_sha256": sha(native_raw), "observations": offers}, indent=2) + "\n")
print(json.dumps({"status": "authenticated_passing_after", "cases": 2, "passing": 2, "failed": 0, "native_exit": 0, "source_inputs": 19, "runtime_mods": 20, "offer_witnesses": 16, "verification_receipt_sha256": sha((BASE / "verification-receipt.json").read_bytes())}))
