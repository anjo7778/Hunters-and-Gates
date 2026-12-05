"""Inspect the fixed combined157af PR native-modern failure archive; preserve whole originals without qualification."""
import base64
import gzip
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import stat
import subprocess
import urllib.error
import urllib.parse
import urllib.request
import zipfile

REPO = "anjo7778/Hunters-and-Gates"
API = "https://api.github.com/repos/" + REPO
ROOT = Path("tested-source").resolve()
OUT = Path("combined157af-modern-original-inspection").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-combined157af-modern-original-inspection"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    ".github/workflows/modern-world.yml": "84b0c23d80a6663a253d389ebda7ca4f2ba0026d",
    ".github/workflows/powers.yml": "f66285dab3a0d8aa2d68dff32a2492df31d11fdb",
    "addon/build.gradle": "e4172ae4e3eb149f5d0996e7318ea86e73e56ac3",
    "tools/fetch_addon_dependencies.py": "33684b91aefb377c85268b5c0960a96a8ef04549",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeTransportLandmarkGameTests.java": "803a89f0ccf33341666dafa799b0b8ef805581c7",
    "addon/src/gameTest/java/com/huntersandgates/test/RoadFurnitureGameTests.java": "b2c5790fe3d7250d5582f113ce040fb7e1121d7e",
    "addon/src/gameTest/resources/META-INF/neoforge.mods.toml": "37c2d3769b1c4aaf84cbd14974fd9f57039f778b",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeAsyncReadinessObservation.java": "419f10b24c478b08056392b79614a76c10df41c4",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncReadinessPlugin.java": "3196bea1fd08c80e896fac3e9113c67c9b9a14e3",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncIoObservationMixin.java": "83fedfaf89216647143e41d13b3dd7f277d553a1",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncMailboxObservationMixin.java": "46aef4d5c887f1e9ee82d1b4e83dae22845f0cd7",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncEntityObservationMixin.java": "a44a90c6169682fe1cfcb3d2e52e393c18072497",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncEntityLoadObservationMixin.java": "a47148f4ed632f888073a31084cc15a34b665c95",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncTickingObservationMixin.java": "c0ff34ed6c38b6d8e0635a563d45695d4b2f6bd6",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncLandmarkObservationMixin.java": "6b65cbac8e56f25abab8e5cfc58b9a29f7fe786e",
    "addon/src/gameTest/resources/huntersgates.game_test.async_readiness.mixins.json": "1be6f9ab75ba10a2a7e3bf0b40971eccf9b70a56",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeLandmarkFailureObservation.java": "76945f869378d096109fae6f1a0b21c89fe42b10",
    "addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncOwnedDependencyObservationMixin.java": "394a8e826c907358a592bf35f45dbc555b2d4857"
}

class InspectionError(ValueError):
    pass

def require(condition, message):
    if not condition:
        raise InspectionError(message)

def unique(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON key")
        result[key] = value
    return result

def invalid_constant(_):
    raise InspectionError("Nonfinite JSON constant")

def decode(raw):
    return json.loads(raw, object_pairs_hook=unique, parse_constant=invalid_constant)

SPEC = decode(os.environ["TERMINAL_SPEC_JSON"])
OUT.mkdir(parents=True, exist_ok=True)
WORK.mkdir(parents=True, exist_ok=True)

def identity(raw):
    return {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(raw)).encode() + b"\0" + raw).hexdigest()}

def write_json(name, value):
    raw = (json.dumps(value, indent=2, allow_nan=False) + "\n").encode()
    (OUT / name).write_bytes(raw)
    return raw

def read_bounded(path, limit):
    require(path.is_file() and not path.is_symlink(), "Missing or linked inspection input")
    with path.open("rb") as stream:
        raw = stream.read(limit + 1)
    require(len(raw) <= limit, "Inspection input exceeds explicit byte bound")
    return raw

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, message, headers, newurl):
        return None

OPENER = urllib.request.build_opener(NoRedirect())

def api(path):
    require(path.startswith("/") and "://" not in path, "Invalid API-relative path")
    request = urllib.request.Request(API + path, headers={
        "Authorization": "Bearer " + TOKEN, "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "phase6-rail-original-reader"})
    with OPENER.open(request, timeout=60) as response:
        raw = response.read((4 << 20) + 1)
    require(len(raw) <= 4 << 20, "API JSON exceeds bound")
    return decode(raw)

FIXED = {
    "schema": 1,
    "repository": "anjo7778/Hunters-and-Gates",
    "source_commit": "e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f",
    "source_tree": "ca4794a21569a009b603cb62645822dd3f20840b",
    "event_head": "157af49f3f8073843c6bb5a89d70df3dc34ec2a5",
    "base_commit": "86bfb6838065cc5703cf5fb989d1bc70b76e7c15",
    "pull_request": 206,
    "source_event": "pull_request",
    "source_branch": "integration/phase6-native-closeout-20261204",
    "source_workflow": ".github/workflows/powers.yml",
    "run_id": 47501304718,
    "run_attempt": 1,
    "run_terminal_required": False,
    "job_id": 145615714937,
    "job_name": "modern-smoke / native-modern",
    "job_conclusion": "failure",
    "artifact_id": 15925531482,
    "artifact_name": "huntersgates-modern-native-e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f",
    "artifact_bytes": 37932,
    "artifact_sha256": "207a479c8c3c117e32de7510b2c1b76471b4640412e37647a3caf88235ffa7b6",
    "helper_branch": "diagnostic/phase6-combined157af-modern-originals-20261205",
    "helper_parent": "157af49f3f8073843c6bb5a89d70df3dc34ec2a5",
    "original_full_job_log": {
        "state": "retrieval_failed",
        "git_blob": None,
        "bytes": None,
        "sha256": None,
        "original_request_count": 1,
        "endpoint_consumed": True,
        "retry_allowed": False,
        "retrieval_receipt_blob": "5ca2c6a565d00d6f5a74ab603b602ee2a8af320e",
        "scope": "The native evidence owner's sole original full-job-log request returned Transport closed and is consumed. This inspector never requests that log or an alternate endpoint.",
        "consumed_receipt_blob": "99b8b1184ccda20bee92b61a6a51c137f4a532b5"
    },
    "source_parents": [
        "86bfb6838065cc5703cf5fb989d1bc70b76e7c15",
        "157af49f3f8073843c6bb5a89d70df3dc34ec2a5"
    ],
    "source_checkout_role": "pull_request_test_merge",
    "required_job_steps": [
        {
            "number": 6,
            "name": "Test physical roads, native engines, aircraft, ownership and civilian integration",
            "status": "completed",
            "conclusion": "failure"
        },
        {
            "number": 7,
            "name": "Reject stale transport test holders when switching to the city-only runtime",
            "status": "completed",
            "conclusion": "skipped"
        },
        {
            "number": 8,
            "name": "Verify optional Society absence with city and transport engines installed",
            "status": "completed",
            "conclusion": "skipped"
        },
        {
            "number": 9,
            "name": "Restore the full test profile without inheriting absence-run outputs",
            "status": "completed",
            "conclusion": "skipped"
        },
        {
            "number": 10,
            "name": "Preserve exact-source native acceptance records",
            "status": "completed",
            "conclusion": "success"
        },
        {
            "number": 11,
            "name": "Run actions/upload-artifact@b7c566a772e6b6bfb58ed0dc250532a479d7789f",
            "status": "completed",
            "conclusion": "success"
        }
    ],
    "terminal_metadata_blob": "440b6db779759dae1f9ab435ceebffe9bd2d9347",
    "artifact_metadata_blob": "7169269e1676b5e8b7acacc37fba04b1eabfd117"
}

def validate_spec():
    require(type(SPEC.get("schema")) is int and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(all(SPEC.get(key) == value and type(SPEC.get(key)) is type(value) for key, value in FIXED.items()),
            "Fixed current native-modern original specification differs")
    require(SPEC["artifact_bytes"] <= MAX_ZIP, "Original ZIP exceeds inspection bound")
    require(os.environ.get("GITHUB_EVENT_NAME") == "push" and os.environ.get("GITHUB_REF") == "refs/heads/" + SPEC["helper_branch"],
            "Wrong inspection event or ref")

def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT,
        env={**os.environ, "GIT_NO_LAZY_FETCH": "1"}, timeout=30).decode().strip()

def source_proof():
    require(git("rev-parse", "HEAD") == SPEC["source_commit"], "Checkout differs from tested source")
    require(git("rev-parse", "HEAD^{tree}") == SPEC["source_tree"], "Checkout tree differs")
    require(git("status", "--porcelain", "--untracked-files=all") == "", "Original checkout is not clean")
    rows = []
    for path, expected in CANONICAL_SOURCES.items():
        raw = read_bounded(ROOT / path, 1 << 20)
        found = identity(raw)
        require(found["git_blob"] == expected, "Canonical original collector/report source bytes changed")
        rows.append({"path": path, **found})
    return rows

def download_original(target):
    request = urllib.request.Request(API + "/actions/artifacts/" + str(SPEC["artifact_id"]) + "/zip",
        headers={"Authorization": "Bearer " + TOKEN, "Accept": "application/vnd.github+json",
                 "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "phase6-rail-original-reader"})
    try:
        response = OPENER.open(request, timeout=60)
    except urllib.error.HTTPError as error:
        require(error.code == 302, "Artifact API did not supply the expected redirect")
        location = error.headers.get("Location", "")
        parsed = urllib.parse.urlsplit(location)
        require(parsed.scheme == "https" and parsed.hostname and not parsed.username and not parsed.password
                and parsed.port in (None, 443), "Unsafe artifact redirect")
        require(parsed.hostname.endswith((".blob.core.windows.net", ".amazonaws.com", ".githubusercontent.com")),
                "Unexpected artifact storage host")
        # Fresh request: no token, cookies or Authorization header. Onward redirects remain disabled.
        response = OPENER.open(urllib.request.Request(location,
            headers={"User-Agent": "phase6-rail-original-reader"}), timeout=60)
    else:
        response.close()
        raise InspectionError("Artifact API unexpectedly returned a non-redirect response")
    count = 0
    sha256 = hashlib.sha256()
    blob = hashlib.sha1(b"blob " + str(SPEC["artifact_bytes"]).encode() + b"\0")
    with response, target.open("xb") as output:
        while True:
            part = response.read(min(1 << 20, SPEC["artifact_bytes"] + 1 - count))
            if not part:
                break
            count += len(part)
            require(count <= SPEC["artifact_bytes"], "Original ZIP exceeds exact API size")
            sha256.update(part)
            blob.update(part)
            output.write(part)
    require(count == SPEC["artifact_bytes"] and sha256.hexdigest() == SPEC["artifact_sha256"],
            "Original ZIP differs from fixed size or digest")
    return {"bytes": count, "sha256": sha256.hexdigest(), "git_blob": blob.hexdigest()}

def inspect_zip(path, destination):
    destination.mkdir()
    names, rows, total = set(), [], 0
    with zipfile.ZipFile(path) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= MAX_MEMBERS, "Original member count exceeds bound")
        for item in entries:
            name, relative = item.filename, PurePosixPath(item.filename)
            require(name and item.orig_filename == name and not relative.is_absolute() and ".." not in relative.parts
                    and "\\" not in name and ":" not in name and not any(ord(c) < 32 or ord(c) == 127 for c in name)
                    and relative.as_posix() == (name[:-1] if name.endswith("/") else name), "Unsafe ZIP member")
            require(name.casefold() not in names and not item.flag_bits & 1
                    and not stat.S_ISLNK(item.external_attr >> 16), "Duplicate, encrypted or linked ZIP member")
            require(item.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED), "Unsupported ZIP method")
            names.add(name.casefold())
            require(0 <= item.file_size <= MAX_MEMBER, "Original member exceeds bound")
            total += item.file_size
            require(total <= MAX_TOTAL, "Expanded archive exceeds bound")
            with archive.open(item) as stream:
                raw = stream.read(MAX_MEMBER + 1)  # Reading through EOF checks the original CRC.
            require(len(raw) == item.file_size, "Original member length differs")
            row = {"name": name, "directory": item.is_dir(), "crc32": f"{item.CRC:08x}", **identity(raw)}
            if item.is_dir():
                require(not raw and item.CRC == 0, "Nonempty ZIP directory")
                (destination / name).mkdir(parents=True, exist_ok=True)
            else:
                target = destination / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(raw)
            rows.append(row)
    return rows

def check_originals(destination, rows):
    for row in rows:
        if not row["directory"]:
            require(identity(read_bounded(destination / row["name"], MAX_MEMBER)) ==
                    {key: row[key] for key in ("bytes", "sha256", "git_blob")}, "Original member changed during inspection")

SELECTED = (
    ("full-native.xml", "original-full-native.xml.gz", 8388608, "original_full_profile_native_report", "utf8_xml"),
    ("source.json", "original-source.json.gz", 8388608, "original_collector_source_record", "utf8_json"),
    ("full-landmark-async-readiness.json", "original-full-landmark-async-readiness.json.gz", 32768, "original_full_profile_landmark_async_readiness", "utf8_json"),
    ("full-cold_signal-async-readiness.json", "original-full-cold_signal-async-readiness.json.gz", 32768, "original_full_profile_cold_signal_async_readiness", "utf8_json"),
    ("full-landmark-failure-observation.json", "original-full-landmark-failure-observation.json.gz", 131072, "original_full_profile_landmark_failure_observation", "utf8_json"),
    ("without-society.xml", "original-without-society.xml.gz", 8388608, "original_society_absence_native_report", "utf8_xml"),
    ("without-society-landmark-async-readiness.json", "original-without-society-landmark-async-readiness.json.gz", 32768, "original_absence_profile_landmark_async_readiness", "utf8_json"),
    ("without-society-cold_signal-async-readiness.json", "original-without-society-cold_signal-async-readiness.json.gz", 32768, "original_absence_profile_cold_signal_async_readiness", "utf8_json"),
    ("without-society-landmark-failure-observation.json", "original-without-society-landmark-failure-observation.json.gz", 131072, "original_absence_profile_landmark_failure_observation", "utf8_json"),
    ("full-terrain-cost.json", "original-full-terrain-cost.json.gz", 8388608, "original_full_profile_terrain_cost", "utf8_json"),
    ("full-coarse-survey-cost.json", "original-full-coarse-survey-cost.json.gz", 8388608, "original_full_profile_coarse_survey_cost", "utf8_json"),
    ("without-society-terrain-cost.json", "original-without-society-terrain-cost.json.gz", 8388608, "original_absence_profile_terrain_cost", "utf8_json"),
    ("without-society-coarse-survey-cost.json", "original-without-society-coarse-survey-cost.json.gz", 8388608, "original_absence_profile_coarse_survey_cost", "utf8_json"),
    ("full-weapon-funds-observations.log", "original-full-weapon-funds-observations.log.gz", 262144, "original_full_profile_bounded_funds_observations", "utf8_text"),
    ("without-society-weapon-funds-observations.log", "original-without-society-weapon-funds-observations.log.gz", 262144, "original_absence_profile_bounded_funds_observations", "utf8_text"),
    ("weapon-funds-retention.json", "original-weapon-funds-retention.json.gz", 1048576, "original_collector_retention_record", "utf8_json"),
)

def export_frames(items):
    consumed = 0
    for name, payload, original, encoding in items:
        header = {"schema": 1, "name": name, "source": SPEC["source_commit"], "run": SPEC["run_id"],
                  "job": SPEC["job_id"], "artifact": SPEC["artifact_id"], "payload": identity(payload),
                  "original": identity(original), "payload_format": encoding, "transport_encoding": "base64"}
        if consumed + len(payload) > PORTABLE_TOTAL:
            print("HG_RAIL_ORIGINAL_PORTABLE_OMITTED " + json.dumps({**header, "reason": "aggregate_4MiB_payload_budget"}, sort_keys=True))
            continue
        consumed += len(payload)
        print("HG_RAIL_ORIGINAL_BASE64_BEGIN " + json.dumps(header, sort_keys=True))
        encoded = base64.b64encode(payload).decode("ascii")
        for start in range(0, len(encoded), 1024):
            print(encoded[start:start + 1024])
        print("HG_RAIL_ORIGINAL_BASE64_END " + json.dumps(
            {"name": name, "bytes": len(payload), "sha256": header["payload"]["sha256"],
             "git_blob": header["payload"]["git_blob"], "artifact": SPEC["artifact_id"]}, sort_keys=True))

def main():
    validate_spec()
    source_rows = source_proof()
    original_commit = api("/git/commits/" + SPEC["source_commit"])
    event_head = api("/git/commits/" + SPEC["event_head"])
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require(original_commit["sha"] == SPEC["source_commit"] and original_commit["tree"]["sha"] == SPEC["source_tree"],
            "Original API merge tree differs")
    require(SPEC["source_checkout_role"] == "pull_request_test_merge"
            and SPEC["source_parents"] == [SPEC["base_commit"], SPEC["event_head"]]
            and [p["sha"] for p in original_commit["parents"]] == SPEC["source_parents"],
            "Original test-merge ordered parents differ")
    require(event_head["sha"] == SPEC["event_head"] and event_head["tree"]["sha"] == SPEC["source_tree"],
            "Original head and tested merge trees differ")
    require(helper["sha"] == os.environ["GITHUB_SHA"] and [p["sha"] for p in helper["parents"]] == [SPEC["helper_parent"]],
            "Inspector is not an exact single-parent child of the original event head")
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    job = api("/actions/jobs/" + str(SPEC["job_id"]))
    artifact = api("/actions/artifacts/" + str(SPEC["artifact_id"]))
    # Only the fixed failed native-modern job is authoritative; shared run state is recorded separately.
    require(run["id"] == SPEC["run_id"] and run["head_sha"] == SPEC["event_head"] and run["event"] == SPEC["source_event"]
            and run["run_attempt"] == SPEC["run_attempt"] and run["head_branch"] == SPEC["source_branch"]
            and run["path"] == SPEC["source_workflow"], "Original run identity differs")
    require(any(p.get("number") == SPEC["pull_request"] and p.get("head", {}).get("sha") == SPEC["event_head"]
                and p.get("base", {}).get("sha") == SPEC["base_commit"] for p in run.get("pull_requests", [])),
            "Original run pull-request source binding differs")
    require(job["id"] == SPEC["job_id"] and job["run_id"] == SPEC["run_id"] and job["name"] == SPEC["job_name"]
            and job["status"] == "completed" and job["conclusion"] == SPEC["job_conclusion"]
            and job["head_sha"] == SPEC["event_head"] and job["run_attempt"] == SPEC["run_attempt"],
            "Original job identity, source, attempt or conclusion differs")
    for required in SPEC["required_job_steps"]:
        matches = [step for step in job.get("steps", []) if step.get("number") == required["number"]]
        require(len(matches) == 1 and all(matches[0].get(key) == value for key, value in required.items()),
                "Original full-profile failure, skipped absence or retained collector step differs")
    require(artifact["id"] == SPEC["artifact_id"] and artifact["name"] == SPEC["artifact_name"]
            and artifact["size_in_bytes"] == SPEC["artifact_bytes"] and artifact["digest"] == "sha256:" + SPEC["artifact_sha256"]
            and not artifact["expired"] and artifact["workflow_run"]["id"] == SPEC["run_id"]
            and artifact["workflow_run"]["head_sha"] == SPEC["event_head"]
            and artifact["workflow_run"]["head_branch"] == SPEC["source_branch"], "Original artifact metadata differs")
    for name, value in (("original-run-api.json", run), ("original-job-api.json", job),
                        ("original-artifact-api.json", artifact), ("original-source-api.json", original_commit),
                        ("original-head-api.json", event_head), ("inspection-commit-api.json", helper)):
        write_json(name, value)
    zip_identity = download_original(OUT / "original.zip")  # Exactly one attempt; no retry loop.
    destination = WORK / "original-members"
    members = inspect_zip(OUT / "original.zip", destination)
    by_name = {row["name"]: row for row in members}
    items, selected = [], []
    for original_name, output_name, limit, role, content_kind in SELECTED:
        row = {"name": original_name, "output": output_name, "role": role,
               "content_kind": content_kind, "limit": limit}
        member = by_name.get(original_name)
        if member is None or member["directory"]:
            row.update({"status": "missing", "reason": "No exact regular member at the fixed original path"})
            selected.append(row)
            continue
        original_id = {key: member[key] for key in ("bytes", "sha256", "git_blob")}
        row["original"] = original_id
        row["retained_in_original_zip"] = True
        if member["bytes"] > limit:
            row.update({"status": "portable_omitted", "reason": "individual_export_bound"})
            selected.append(row)
            continue
        raw = read_bounded(destination / original_name, limit)
        require(identity(raw) == original_id, "Selected member differs from original manifest")
        payload = gzip.compress(raw, compresslevel=9, mtime=0)
        require(gzip.decompress(payload) == raw, "Selected original compression is not lossless")
        (OUT / output_name).write_bytes(payload)
        row.update({"payload": identity(payload), "payload_format": "gzip",
                    "retained_in_inspection_artifact": True})
        if len(payload) > PORTABLE_TOTAL:
            row.update({"status": "portable_omitted", "reason": "compressed_export_bound",
                        "compressed_limit": PORTABLE_TOTAL})
            selected.append(row)
            continue
        row.update({"status": "retained_in_inspection_artifact",
                    "portable_completion_requires_end_marker": True})
        selected.append(row)
        items.append((output_name, payload, raw, "gzip"))
    check_originals(destination, members)
    require(identity(read_bounded(OUT / "original.zip", MAX_ZIP)) == zip_identity,
            "Original ZIP changed during inspection")
    require(source_proof() == source_rows, "Original source changed during inspection")
    summary = {"schema": 1, "kind": "original_failed_combined157af_native_modern_custody_only",
               "inspection_complete": True, "native_acceptance_granted": False,
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "source_parents": SPEC["source_parents"], "source_checkout_role": SPEC["source_checkout_role"],
               "event_head": SPEC["event_head"], "base_commit": SPEC["base_commit"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_run_snapshot": {"status": run["status"], "conclusion": run["conclusion"],
                                         "terminal_required": False,
                                         "scope": "Shared powers-run state is recorded only; the exact native-modern job is terminal and failed."},
               "original_job_conclusion": job["conclusion"], "original_steps": job.get("steps", []),
               "original_zip": zip_identity, "original_zip_retained_in_inspection_artifact": "original.zip",
               "members": members, "all_member_crcs_checked": True,
               "canonical_collector_report_sources": source_rows,
               "all_original_member_hashes_unchanged_after_inspection": True,
               "original_zip_hash_unchanged_after_inspection": True, "source_checkout_clean_before_and_after": True,
               "selected_original_exports": selected, "portable_aggregate_payload_limit": PORTABLE_TOTAL,
               "unselected_regular_members": sorted(row["name"] for row in members
                                                    if not row["directory"] and row["name"] not in {entry[0] for entry in SELECTED}),
               "archive_limits": {"zip": MAX_ZIP, "member": MAX_MEMBER, "expanded": MAX_TOTAL, "members": MAX_MEMBERS},
               "archive_limit_provenance": "Exact reviewed final21 specification3bdfbdcd399e3b264ca42b366390713df4040270 native-modern evidence profile.",
               "strict_replay": {"status": "not_requested", "executed": False,
                                  "scope": "No verifier, collector, native task or original job-log request is executed by this custody reader."},
               "scope": ["The current combined157af canonical native-modern job failed at full-profile step 6; profile-isolation and Society-absence steps 7 through 9 were skipped. Step status alone establishes no failed case, individual member or native cause.","The original checkout is the ordered PR test merge [base86bfb,head157af], with a tree equal to the original event head. This helper must be a sole child of head157af; shared parent-run status is observational only.","No JVM, Gradle, native rerun, fixture collection, verifier replay, original job-log request, release or ref write.","All archive members retain original bytes and CRC/hash custody. Every selected original is losslessly gzip-compressed without JSON, XML or text normalization.","The sixteen fixed paths reuse the reviewed exact collector and directly writing helper selectors. Presence is governed only by the actual manifest; missing and unselected regular members remain explicit.","The canonical job does not enable the async-readiness opt-in. Optional async files are not assumed to exist; only an actual exact regular archive member may be exported. Async writer bounds remain 32768 bytes, and landmark-failure writer bounds remain 131072 bytes.","Content-kind labels identify intended original roles, not validation or replay of their contents. Complete XML is retained, not sampled testcase summaries.","The weapon-funds logs are original collector-bounded observations. Their retention report records original scan/line/cap losses; gzip cannot restore missing history.","The sole original full-job-log request failed Transport closed and is permanently consumed. No retry or alternate original log endpoint is attempted.","No earlier isolated Modern failure, pending-future cause, worker relationship or gameplay repair is transferred to this actual current episode.","Complete original ZIP remains under the always-upload 90-day path even when portable outputs are omitted or a later inspection error occurs.","The current failed job remains failed. Archive inspection never grants qualification; any later corrected source must face its own fresh canonical qualification."]}
    summary_raw = write_json("inspection.json", summary)
    require(len(summary_raw) <= 1 << 20, "Inspection receipt exceeds portable bound")
    items.insert(0, ("inspection.json", summary_raw, summary_raw, "raw"))
    print("HG_RAIL_INSPECTION_SCOPE " + json.dumps(
        {"native_acceptance_granted": False, "original_job": job["conclusion"], "strict_replay": "not_requested",
         "archive": zip_identity, "members": len(members)}, sort_keys=True))
    export_frames(items)

try:
    main()
except Exception as error:
    # No signed URL, token or arbitrary HTTP exception text is printed.
    failure = {"schema": 1, "inspection_complete": False, "native_acceptance_granted": False,
               "error_type": type(error).__name__}
    if isinstance(error, InspectionError):
        failure["reason"] = str(error)[:500]
    if isinstance(error, urllib.error.HTTPError):
        failure["http_status"] = error.code
    write_json("inspection-error.json", failure)
    print("HG_RAIL_INSPECTION_FAILED " + json.dumps(failure, sort_keys=True))
    raise SystemExit(1)
