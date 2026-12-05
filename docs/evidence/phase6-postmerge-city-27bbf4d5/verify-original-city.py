#!/usr/bin/env python3
"""Read-only validation of the fixed original CITY27 diagnostic artifact."""
from collections import Counter
from pathlib import Path
import hashlib
import json
import math
import xml.etree.ElementTree as ET
import zipfile
import zlib

ROOT = Path(__file__).resolve().parent
SOURCE = "27bbf4d52f3482081e20ab9ba9ec24e554003828"
EXPECTED_ZIP_SHA256 = "277a0cca3dabb9876f77c43f5dd0d977d5fa9fd3afbb37867f7a4fb3166ab1f8"
EXPECTED_MEMBERS = {"native.xml", "terrain-calibration.json", "retention.json", "native-stdout-tail.scrubbed.log", "fuel-checkpoint-context.scrubbed.log"}


def check(condition, message):
    if not condition:
        raise ValueError(message)


def identity(data):
    return {"size_bytes": len(data), "sha256": hashlib.sha256(data).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()}


archive_bytes = (ROOT / "original.zip").read_bytes()
check(len(archive_bytes) == 51408 and identity(archive_bytes)["sha256"] == EXPECTED_ZIP_SHA256, "ZIP byte identity")
with zipfile.ZipFile(ROOT / "original.zip") as archive:
    infos = archive.infolist()
    check(len(infos) == 5 and {i.filename for i in infos} == EXPECTED_MEMBERS, "Exact original members")
    originals = {}
    for info in infos:
        data = archive.read(info)
        check(len(data) == info.file_size and zlib.crc32(data) & 0xffffffff == info.CRC, "Original member CRC")
        check(data == (ROOT / "originals" / info.filename).read_bytes(), "Extracted bytes differ")
        originals[info.filename] = data

xml = originals["native.xml"]
check(b"<!DOCTYPE" not in xml and b"<!ENTITY" not in xml, "Unexpected XML entity declaration")
root = ET.fromstring(xml)
check(root.tag == "testsuite", "Original XML root")
cases = list(root.iter("testcase"))
check(len(cases) == 1052, "Expected 1052 original testcase records")
pairs = Counter((c.get("classname"), c.get("name")) for c in cases)
check(all(a and b for a, b in pairs), "Missing testcase identity")
check(len(pairs) == 1043, "Expected original unique-pair count")
for case in cases:
    check(not any(case.find(t) is not None for t in ("failure", "error", "skipped")), "Nonpassing testcase")
    check(case.get("status", "passed") in ("passed", "run", "success"), "Unexpected testcase status")
    if case.get("time") is not None:
        elapsed = float(case.get("time"))
        check(math.isfinite(elapsed) and elapsed >= 0, "Invalid testcase time")
for suite in root.iter("testsuite"):
    for field in ("failures", "errors", "skipped", "disabled"):
        check(field not in suite.attrib or int(suite.get(field)) == 0, "Nonzero suite counter")
    check("tests" not in suite.attrib or int(suite.get("tests")) == len(list(suite.iter("testcase"))), "Suite count mismatch")
fuel_pair = ("huntersgates:empty", "nativeworkshopconsumesoneownedcrystalandrecoversfuelwitness")
check(pairs[fuel_pair] == 1, "Exact fuel testcase must occur once")

retention = json.loads(originals["retention.json"])
check(retention["profile"] == "city" and retention["source_commit"] == SOURCE
      and retention["checkout_head"] == SOURCE and retention["tracked_status"] == "", "Original clean source receipt")
for name in ("native.xml", "terrain-calibration.json"):
    saved = retention["original_files"][name]
    check(saved["status"] == "original_bytes" and saved["bytes"] == len(originals[name])
          and saved["sha256"] == identity(originals[name])["sha256"], "Original-file retention hash")
for name, field in (("native-stdout-tail.scrubbed.log", "scrubbed_tail"), ("fuel-checkpoint-context.scrubbed.log", "scrubbed_context")):
    saved = retention["stdout"][field]
    check(saved["bytes"] == len(originals[name]) and saved["sha256"] == identity(originals[name])["sha256"], "Scrubbed-byte retention hash")
context = originals["fuel-checkpoint-context.scrubbed.log"].decode("utf-8")
marker = "HG_NATIVE_FUEL_PRE_ADVANCE\n"
check(context.count(marker) == 1 and "HG_NATIVE_FUEL_PRE_ADVANCE_UNAVAILABLE" not in context, "Expected one complete bounded marker")
after = context.split(marker, 1)[1]
snapshot, end = json.JSONDecoder().raw_decode(after)
check(len(after[:end].encode()) <= 4096, "Fuel snapshot bound")
expected = {"schema": 1, "kind": "pre_original_fuel_advance", "game_tick": 115056, "test_tick": 25,
            "server_tick": 115056, "native_mana_already_observed": 320, "receipt_present": True,
            "phase": "INSERTED", "receipt_started_game_tick": 115031, "lot_id": "[UUID]",
            "lot_present": True, "lot_status": "WORKSHOP_FUEL", "count_is_int": True, "count": 2}
check(snapshot == expected and all(type(snapshot[k]) is type(v) for k, v in expected.items()), "Actual original checkpoint fields")
report = {"schema": 1, "status": "PASS", "kind": "independent_original_city_artifact_review", "source": SOURCE,
          "run_id": 47253572949, "job_id": 144775144069, "artifact_id": 15805081699,
          "archive": identity(archive_bytes), "all_five_members_read_and_crc_verified": True,
          "xml_records": len(cases), "unique_testcase_pairs": len(pairs), "bad_or_skipped_records": 0,
          "duplicate_pairs": [{"classname": a, "name": b, "occurrences": n} for (a, b), n in pairs.items() if n > 1],
          "suite_declarations": root.attrib, "fuel_case_exactly_once": True, "original_fuel_snapshot": snapshot,
          "observed_conditional_branch": "INSERTED_manual_settlement", "already_settled_branch_observed": False,
          "source_fixture_blob": "5c09bf57d660875c0d702573c232d19e635ede5b",
          "original_retention_caveats": {k: retention["stdout"][k] for k in ("matched_markers", "retained_blocks", "omitted_long_context_lines", "context_capacity_dropped_lines", "scan_limit_reached")},
          "limits": ["Native CITY diagnostic only; no rendered client acceptance.",
                     "The snapshot precedes manual advancement. Later held-count/reload/release/no-reburn results are proven by the passing original testcase and exact source assertions, not a fabricated later snapshot.",
                     "UUIDs in the original collected context are scrubbed. Preserve the original collector omissions; this is not complete raw stdout.",
                     "The earlier failed release had no phase record, so this run does not establish its original failure cause or demonstrate the SETTLED skip branch."]}
(ROOT / "review.json").write_text(json.dumps(report, indent=2) + "\n")
print(json.dumps(report, indent=2))
