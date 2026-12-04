#!/usr/bin/env python3
"""Read-only verification of the exact current-source modern-native originals."""
import collections
import hashlib
import json
import os
from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parent
REPO = "/workspace/scratch/b14867117a1a/hunters-and-gates"
HEAD = "60b78010071ae6f75c6512a1f1bd585a65ec01c9"
EXECUTED = "d5e3c1599f2d6d5d3c1c8e340e06a776617d5acc"
TREE = "c9b2092aae05b4c22f5d0caa22320a3fa021fbbb"
BASE = "86bfb6838065cc5703cf5fb989d1bc70b76e7c15"
RUN = 47300429954
JOB = 144930310317
ARTIFACT = 15826330665


def identity(data):
    return {"bytes": len(data), "sha256": hashlib.sha256(data).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()}


def git(*args):
    return subprocess.check_output(["git", "-C", REPO, *args],
                                   env={**os.environ, "GIT_NO_LAZY_FETCH": "1"})


def commit(sha):
    raw = git("cat-file", "commit", sha)
    assert hashlib.sha1(b"commit " + str(len(raw)).encode() + b"\0" + raw).hexdigest() == sha
    headers = raw.split(b"\n\n", 1)[0].decode().splitlines()
    return {"sha": sha, "tree": next(x[5:] for x in headers if x.startswith("tree ")),
            "parents": [x[7:] for x in headers if x.startswith("parent ")]}


def xml_summary(name, expected):
    raw = (ROOT / "originals" / name).read_bytes()
    root = ET.fromstring(raw)
    rows = list(root.iter("testcase"))
    counts = {tag: len(list(root.iter(tag))) for tag in ("failure", "error", "skipped")}
    disabled = [r.attrib for r in rows if r.get("status", "").lower() in ("disabled", "skipped", "notrun")
                or r.get("disabled", "").lower() in ("true", "1")]
    assert len(rows) == expected and not any(counts.values()) and not disabled
    suites = [x.attrib for x in root.iter() if x.tag in ("testsuite", "testsuites")]
    for suite in suites:
        for key in ("failures", "errors", "skipped", "disabled"):
            if key in suite:
                assert int(suite[key]) == 0, (name, key, suite[key])
    pairs = collections.Counter((r.get("classname"), r.get("name")) for r in rows)
    focused_names = {
        "huntersgates:native_landmark_waits_and_finishes_with_its_original_ticket",
        "nativetournamentreturnmovesonlyaftersectiontraversal",
        "remotecuesrespectactualgasterninetysixblockrendererboundary",
        "remotecuescarryactualpaidgeometrytonativeaudienceandexpire",
        "huntersgates:family_player_spirit_arsenal", "huntersgates:family_npc_spirit_arsenal",
        "nativeroadsiderecoverypreservesonecargobearingvehicleacrosspaymentclosurereloadandcollection",
        "hiddennativesectionskeepcivilianidentitywithoutallocationorchunkcopy",
        "sanctuarydimensiondefinitionplotidentityandreturncheckpointarebounded",
        "actualnativesanctuaryentryprotectsresidenceandreturnstooriginallocation",
    }
    focused = [dict(r.attrib) for r in rows if r.get("name") in focused_names]
    assert all(pairs[(r["classname"], r["name"])] == 1 for r in focused)
    return {**identity(raw), "testcase_records": len(rows), "unique_classname_name_pairs": len(pairs),
            "bad_nodes": counts, "disabled_rows": len(disabled), "suite_attributes": suites,
            "duplicate_identity_rows": sum(n - 1 for n in pairs.values()),
            "focused_successful_records": focused,
            "time_scope": "Original XML time strings; not native tick durations or causal scheduling observations."}


def main():
    api = json.loads((ROOT / "artifact-api.json").read_text())
    job = json.loads((ROOT / "terminal-job-api.json").read_text())
    assert api["id"] == ARTIFACT and api["workflow_run"]["id"] == RUN
    assert api["workflow_run"]["head_sha"] == HEAD and not api["expired"]
    assert job["id"] == JOB and job["run_id"] == RUN and job["head_sha"] == HEAD
    assert job["status"] == "completed" and job["conclusion"] == "success" and job["run_attempt"] == 1
    assert all(s["conclusion"] == "success" for s in job["steps"])
    raw_zip = (ROOT / "original.zip").read_bytes()
    archive_id = identity(raw_zip)
    assert archive_id["bytes"] == api["size_in_bytes"] == 50236
    assert "sha256:" + archive_id["sha256"] == api["digest"]
    members = []
    with zipfile.ZipFile(ROOT / "original.zip") as archive:
        infos = archive.infolist()
        assert len(infos) == 9 and len({x.filename for x in infos}) == 9
        for info in infos:
            assert not info.is_dir() and not info.flag_bits & 1
            assert "/" not in info.filename and "\\" not in info.filename
            assert info.file_size <= 256 * 1024
            data = archive.read(info)  # zipfile checks each original CRC while reading.
            assert data == (ROOT / "originals" / info.filename).read_bytes()
            members.append({"path": info.filename, "crc32": f"{info.CRC:08x}", **identity(data)})
    declared_source = json.loads((ROOT / "originals/source.json").read_text())
    assert declared_source["source_commit"] == EXECUTED
    head, executed = commit(HEAD), commit(EXECUTED)
    assert head["tree"] == executed["tree"] == TREE
    assert executed["parents"] == [BASE, HEAD]
    assert head["parents"] == ["2be1a446c9cba652d411e6a87cf6c07633cb7bcd"]
    mapping = json.loads(Path("/dev/shm/phase6-next-final-source-draft19.json").read_text())
    source_records = []
    for entry in mapping["source_tree_elements"]:
        data = git("show", EXECUTED + ":" + entry["path"])
        ident = identity(data)
        assert ident["git_blob"] == entry["sha"]
        assert git("show", HEAD + ":" + entry["path"]) == data
        source_records.append({"path": entry["path"], **ident})
    assert len(source_records) == 19
    workflow_path = ".github/workflows/modern-world.yml"
    workflow = git("show", EXECUTED + ":" + workflow_path)
    assert git("show", HEAD + ":" + workflow_path) == workflow
    workflow_text = workflow.decode()
    native_job = workflow_text.split("  native-modern:\n", 1)[1].split("\n  rendered-journeys:", 1)[0]
    native_job = ("  native-modern:\n" + native_job).encode()
    (ROOT / "canonical-native-modern-job.yml").write_bytes(native_job)
    xml = {name: xml_summary(name, count) for name, count in
           (("full-native.xml", 1111), ("without-society.xml", 681))}
    funds = []
    for line in (ROOT / "originals/full-weapon-funds-observations.log").read_text().splitlines():
        assert "HG_NATIVE_WEAPON_FUNDS " in line and "HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE " not in line
        funds.append(json.loads(line.split("HG_NATIVE_WEAPON_FUNDS ", 1)[1]))
    assert [r["sample"] for r in funds] == list(range(1, 22))
    assert all(r["snapshot_limit"] == 32 for r in funds)
    last = funds[-1]
    assert last["stage"] == "after_native_claim" and last["detail"]["claim_ok"] is True
    assert last["money"]["seller_native_gold"] == "20.0" and last["money"]["seller_native_gold_hex"] == "0x1.4p4"
    assert last["money"]["canonical_profile_gold"] == 980
    for kind in ("selected_payables", "live_payables"):
        assert last["money"][kind]["matching_count"] == 0 and last["money"][kind]["total_amount"] == "0"
        assert last["money"][kind]["rows"] == [] and not last["money"][kind]["truncated"]
    retention = json.loads((ROOT / "originals/weapon-funds-retention.json").read_text())
    for profile, value in retention["profiles"].items():
        assert value["oversized_matches_dropped"] == value["capacity_matches_dropped"] == 0
        assert not value["partial_line_dropped"] and not value["scan_limit_reached"]
    assert retention["profiles"]["full"]["retained_lines"] == len(funds) == 21
    assert retention["profiles"]["without-society"]["retained_lines"] == 0
    receipt = {
        "schema": 1, "kind": "independent_current_source_modern_native_original_review",
        "repository": "anjo7778/Hunters-and-Gates", "pr": 206,
        "head": head, "executed_test_merge": executed, "run_id": RUN, "job_id": JOB,
        "original_job_conclusion": "success", "artifact_id": ARTIFACT, "archive": archive_id,
        "original_members": members, "all_original_member_crcs_verified": True,
        "expanded_bytes": sum(x["bytes"] for x in members), "source_declaration": declared_source,
        "independent_source_objects": source_records,
        "workflow": {"path": workflow_path, **identity(workflow), "native_job": identity(native_job)},
        "original_xml": xml, "original_successful_steps": job["steps"],
        "funds": {"parsed_complete_records": len(funds), "retention": retention,
                  "final_stage": last["stage"], "final_detail": last["detail"], "final_money": last["money"],
                  "native_observation_elapsed_ticks": last["native_observation_elapsed_ticks"],
                  "live_state_is_selected": last["live_state_is_selected"],
                  "live_state_is_fixture": last["live_state_is_fixture"]},
        "limits": [
            "Current original hosted native result, not a retrospective substitute or a rendered journey result.",
            "XML counts are records, not unique testcase identities; the original duplicate identities are retained.",
            "Original artifact declares the tested commit but does not include a per-file source manifest or compiled classes. Independent Git object checks do not re-inspect hosted compiled bytes.",
            "The full hosted log was requested once and returned Transport closed. Its tool response is preserved; no repeat request was made.",
            "Passing former failure cases establishes this source-specific execution only; it does not establish earlier failure causes or prove a diagnostic observation branch executed.",
            "No local JVM, Gradle, Minecraft, native execution, retry, source change, or ref mutation was used for this review."
        ]
    }
    (ROOT / "independent-review.json").write_text(json.dumps(receipt, indent=2) + "\n")
    print(json.dumps({"archive": archive_id, "members": len(members), "xml_counts":
                     {k: (v["testcase_records"], v["unique_classname_name_pairs"]) for k, v in xml.items()},
                     "independent_source_objects": len(source_records), "funds_records": len(funds)}))


if __name__ == "__main__":
    main()
