"""Recover three pinned failure records from a retained custody artifact; never retry the spent original endpoint."""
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
OUT = Path("saved-modern-failure-records").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-combined157af-modern-failure-records"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    ".github/workflows/modern-world.yml": "84b0c23d80a6663a253d389ebda7ca4f2ba0026d",
    ".github/workflows/powers.yml": "f66285dab3a0d8aa2d68dff32a2492df31d11fdb",
    "addon/build.gradle": "e4172ae4e3eb149f5d0996e7318ea86e73e56ac3",
    "tools/fetch_addon_dependencies.py": "33684b91aefb377c85268b5c0960a96a8ef04549",
    ".github/workflows/phase6-combined157af-modern-originals.yml": "05e1b1ad86a47bbf56d42d4b855af7d8f28e6574",
    "addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArmamentGameTests.java": "8d4b4545f9ce509e5ad00f8d2c0017070882920a",
    "addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArsenalMasteryPlaythrough.java": "d05eede9efab8818eb9575598444271dc5bc8de5",
    "addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArsenalCastFailureObservation.java": "79fbb873de8f9ac2d9eb601c8a9026edef743526",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeTransportRecoveryGameTests.java": "68c6db612ee2082bc1242583c0fa08c8d2f5f9d6",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCityLifeGameTests.java": "3fd349284d7d029f160065590dbb7ba5bca97f54",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeEntityReadinessFailureObservation.java": "367b3b8e0e3cad05ef0c0b2660b44ba247c30d44"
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
    "source_commit": "8ca363e3909e987d0d7e70c0f703fa570c597792",
    "source_tree": "539a6baac5b2741e1cd797aff92e45b96bd4bb5d",
    "event_head": "8ca363e3909e987d0d7e70c0f703fa570c597792",
    "base_commit": "157af49f3f8073843c6bb5a89d70df3dc34ec2a5",
    "source_parents": ["157af49f3f8073843c6bb5a89d70df3dc34ec2a5"],
    "source_checkout_role": "custody_reader_push_head",
    "source_event": "push",
    "source_branch": "diagnostic/phase6-combined157af-modern-originals-20261205",
    "source_workflow": ".github/workflows/phase6-combined157af-modern-originals.yml",
    "run_id": 47506750258,
    "run_attempt": 1,
    "run_terminal_required": True,
    "run_conclusion": "success",
    "job_id": 145632653573,
    "job_name": "inspect-original-failed-native-modern",
    "job_conclusion": "success",
    "artifact_id": 15926916846,
    "artifact_name": "phase6-original-native-modern-47506750258",
    "artifact_bytes": 82959,
    "artifact_sha256": "9cd24ec9050dd9220b8c5f967074084ed642b077ce40ccf885d4404fb3fd8f6a",
    "helper_branch": "diagnostic/phase6-combined157af-modern-failure-records-20261205",
    "helper_parent": "8ca363e3909e987d0d7e70c0f703fa570c597792",
    "forbidden_original_artifact_id": 15925531482,
    "retained_original_zip_identity": {
        "bytes": 37932,
        "sha256": "207a479c8c3c117e32de7510b2c1b76471b4640412e37647a3caf88235ffa7b6",
        "git_blob": "f2ddbcccef1064d9776c68f430f61ea97b789587"
    },
    "retained_first_inspection_identity": {
        "bytes": 27652,
        "sha256": "4d1d306aaf724851c718d8ec8a98f63e9a0649210fc6b0190722e6317c125ccd",
        "git_blob": "b18d8729855b853cd7c85818f4c15a29164caf85"
    },
    "retained_members": [{
        "name": "full-arsenal-cast-failure-observation.json",
        "identity": {
            "bytes": 3755,
            "sha256": "5bb42e504cb79a7042a487264aa4e6dc039de599c1c02a5c5839004bd3b63b60",
            "git_blob": "dd941236051b813c1c106c0f98ee844dc4c4e70e"
        }
    }, {
        "name": "full-residence--2963563_-60_10076705-readiness-failure.json",
        "identity": {
            "bytes": 28779,
            "sha256": "49d20b4c1de8dee281884f2bfef30156ca2a9a434f1954dcb0369a027d4f091a",
            "git_blob": "cc29a51aa190ad0be0c30616f6fce4edc610fb36"
        }
    }, {
        "name": "full-roadside-recovery--2963550_-60_10076667-readiness-failure.json",
        "identity": {
            "bytes": 33364,
            "sha256": "c35fd3d37691806ddc65f3e2fc8a2077876fa7bbc553ba22ee366437f3523d7f",
            "git_blob": "730f9c561857dc11711a7fa35a2f61cc4578cee9"
        }
    }],
    "first_inspection_spec": {
        "schema": 1,
        "ready": True,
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
        "source_parents": ["86bfb6838065cc5703cf5fb989d1bc70b76e7c15", "157af49f3f8073843c6bb5a89d70df3dc34ec2a5"],
        "source_checkout_role": "pull_request_test_merge",
        "required_job_steps": [{
            "number": 6,
            "name": "Test physical roads, native engines, aircraft, ownership and civilian integration",
            "status": "completed",
            "conclusion": "failure"
        }, {
            "number": 7,
            "name": "Reject stale transport test holders when switching to the city-only runtime",
            "status": "completed",
            "conclusion": "skipped"
        }, {
            "number": 8,
            "name": "Verify optional Society absence with city and transport engines installed",
            "status": "completed",
            "conclusion": "skipped"
        }, {
            "number": 9,
            "name": "Restore the full test profile without inheriting absence-run outputs",
            "status": "completed",
            "conclusion": "skipped"
        }, {
            "number": 10,
            "name": "Preserve exact-source native acceptance records",
            "status": "completed",
            "conclusion": "success"
        }, {
            "number": 11,
            "name": "Run actions/upload-artifact@b7c566a772e6b6bfb58ed0dc250532a479d7789f",
            "status": "completed",
            "conclusion": "success"
        }],
        "terminal_metadata_blob": "440b6db779759dae1f9ab435ceebffe9bd2d9347",
        "artifact_metadata_blob": "7169269e1676b5e8b7acacc37fba04b1eabfd117"
    },
    "first_recovery_proof": "40ce76f69aa6172e2df2b54894212d3a3dbb3501",
    "acquisition_scope": "Only the never-acquired retained-copy artifact15926916846 is requested. Original artifact15925531482 and all original/helper log endpoints are forbidden."
}

def validate_spec():
    require(type(SPEC.get("schema")) is int and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(all(SPEC.get(key) == value and type(SPEC.get(key)) is type(value) for key, value in FIXED.items()),
            "Fixed original native-modern absence specification differs")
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
    ("inspection.json", "original-first-inspection.json.gz", 1048576, "first_custody_inspection", "utf8_json", "outer", {
        "bytes": 27652,
        "sha256": "4d1d306aaf724851c718d8ec8a98f63e9a0649210fc6b0190722e6317c125ccd",
        "git_blob": "b18d8729855b853cd7c85818f4c15a29164caf85"
    }),
    ("original.zip", "original-native-modern.zip.gz", 33554432, "retained_original_native_archive", "binary_zip", "outer", {
        "bytes": 37932,
        "sha256": "207a479c8c3c117e32de7510b2c1b76471b4640412e37647a3caf88235ffa7b6",
        "git_blob": "f2ddbcccef1064d9776c68f430f61ea97b789587"
    }),
    ("full-arsenal-cast-failure-observation.json", "original-arsenal-cast-failure-observation.json.gz", 8388608, "original_full_arsenal_cast_failure_observation", "utf8_json", "inner", {
        "bytes": 3755,
        "sha256": "5bb42e504cb79a7042a487264aa4e6dc039de599c1c02a5c5839004bd3b63b60",
        "git_blob": "dd941236051b813c1c106c0f98ee844dc4c4e70e"
    }),
    ("full-residence--2963563_-60_10076705-readiness-failure.json", "original-residence-readiness-failure.json.gz", 8388608, "original_full_residence_readiness_failure_observation", "utf8_json", "inner", {
        "bytes": 28779,
        "sha256": "49d20b4c1de8dee281884f2bfef30156ca2a9a434f1954dcb0369a027d4f091a",
        "git_blob": "cc29a51aa190ad0be0c30616f6fce4edc610fb36"
    }),
    ("full-roadside-recovery--2963550_-60_10076667-readiness-failure.json", "original-roadside-recovery-readiness-failure.json.gz", 8388608, "original_full_roadside_recovery_readiness_failure_observation", "utf8_json", "inner", {
        "bytes": 33364,
        "sha256": "c35fd3d37691806ddc65f3e2fc8a2077876fa7bbc553ba22ee366437f3523d7f",
        "git_blob": "730f9c561857dc11711a7fa35a2f61cc4578cee9"
    }),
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
    require(SPEC["artifact_id"] == 15926916846 and SPEC["forbidden_original_artifact_id"] == 15925531482
            and SPEC["artifact_id"] != SPEC["forbidden_original_artifact_id"],
            "Only the fixed retained-copy artifact may be acquired")
    source_rows = source_proof()
    custody_commit = api("/git/commits/" + SPEC["source_commit"])
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require(SPEC["source_checkout_role"] == "custody_reader_push_head"
            and SPEC["source_commit"] == SPEC["event_head"]
            and custody_commit["sha"] == SPEC["source_commit"]
            and custody_commit["tree"]["sha"] == SPEC["source_tree"]
            and [p["sha"] for p in custody_commit["parents"]] == SPEC["source_parents"] == [SPEC["base_commit"]],
            "Retained-copy custody source or sole parent differs")
    require(helper["sha"] == os.environ["GITHUB_SHA"]
            and [p["sha"] for p in helper["parents"]] == [SPEC["helper_parent"]]
            and SPEC["helper_parent"] == SPEC["source_commit"],
            "New inspector is not a sole child of the exact custody reader")
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    job = api("/actions/jobs/" + str(SPEC["job_id"]))
    artifact = api("/actions/artifacts/" + str(SPEC["artifact_id"]))
    require(run["id"] == SPEC["run_id"] and run["head_sha"] == SPEC["event_head"]
            and run["event"] == SPEC["source_event"] and run["run_attempt"] == SPEC["run_attempt"]
            and run["head_branch"] == SPEC["source_branch"] and run["path"] == SPEC["source_workflow"]
            and SPEC["run_terminal_required"] is True and run["status"] == "completed"
            and run["conclusion"] == SPEC["run_conclusion"] == "success",
            "Custody-reader terminal push run identity differs")
    require(job["id"] == SPEC["job_id"] and job["run_id"] == SPEC["run_id"]
            and job["name"] == SPEC["job_name"] and job["head_sha"] == SPEC["event_head"]
            and job["run_attempt"] == SPEC["run_attempt"] and job["status"] == "completed"
            and job["conclusion"] == SPEC["job_conclusion"] == "success",
            "Custody-reader original job identity differs")
    require(artifact["id"] == SPEC["artifact_id"] and artifact["name"] == SPEC["artifact_name"]
            and artifact["size_in_bytes"] == SPEC["artifact_bytes"]
            and artifact["digest"] == "sha256:" + SPEC["artifact_sha256"] and not artifact["expired"]
            and artifact["workflow_run"]["id"] == SPEC["run_id"]
            and artifact["workflow_run"]["head_sha"] == SPEC["event_head"]
            and artifact["workflow_run"]["head_branch"] == SPEC["source_branch"],
            "Retained-copy artifact metadata differs")
    for name, value in (("custody-run-api.json", run), ("custody-job-api.json", job),
                        ("custody-artifact-api.json", artifact), ("custody-source-api.json", custody_commit),
                        ("inspection-commit-api.json", helper)):
        write_json(name, value)
    # The one download uses only the fixed OUTER custody artifact. No original artifact/log URL is requested.
    outer_zip = OUT / "custody-artifact.zip"
    outer_identity = download_original(outer_zip)
    outer_destination = WORK / "outer-members"
    outer_members = inspect_zip(outer_zip, outer_destination)
    outer_by_name = {row["name"]: row for row in outer_members}
    for name, expected in (("inspection.json", SPEC["retained_first_inspection_identity"]),
                           ("original.zip", SPEC["retained_original_zip_identity"])):
        member = outer_by_name.get(name)
        require(member is not None and not member["directory"]
                and {key: member[key] for key in ("bytes", "sha256", "git_blob")} == expected,
                "Required retained-copy member or complete identity differs")
        require(identity(read_bounded(outer_destination / name, MAX_MEMBER)) == expected,
                "Required retained-copy bytes differ")
    first_raw = read_bounded(outer_destination / "inspection.json", 1 << 20)
    first = decode(first_raw.decode("utf-8"))
    require(type(first) is dict and first.get("schema") == 1
            and first.get("kind") == "original_failed_combined157af_native_modern_custody_only"
            and first.get("inspection_complete") is True and first.get("native_acceptance_granted") is False
            and first.get("inspection_commit") == SPEC["source_commit"]
            and first.get("fixed_original_spec") == SPEC["first_inspection_spec"]
            and first.get("original_job_conclusion") == "failure"
            and first.get("original_zip") == SPEC["retained_original_zip_identity"]
            and first.get("original_zip_retained_in_inspection_artifact") == "original.zip",
            "First complete custody receipt does not bind the retained native original")
    for key in ("all_member_crcs_checked", "all_original_member_hashes_unchanged_after_inspection",
                "original_zip_hash_unchanged_after_inspection", "source_checkout_clean_before_and_after"):
        require(first.get(key) is True, "First custody receipt is incomplete")
    original_spec = SPEC["first_inspection_spec"]
    require(first.get("source") == original_spec["source_commit"]
            and first.get("source_tree") == original_spec["source_tree"]
            and first.get("source_parents") == original_spec["source_parents"]
            and first.get("source_checkout_role") == "pull_request_test_merge"
            and first.get("event_head") == original_spec["event_head"]
            and first.get("base_commit") == original_spec["base_commit"],
            "First custody receipt original source role differs")
    inner_zip = outer_destination / "original.zip"
    # Check the combined declared expansion budget BEFORE extracting the second, fixed layer.
    # This does not recursively open any other ZIP or execute archive contents.
    with zipfile.ZipFile(inner_zip) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= MAX_MEMBERS and all(0 <= item.file_size <= MAX_MEMBER for item in entries),
                "Retained original inner member bounds differ")
        require(sum(row["bytes"] for row in outer_members) + sum(item.file_size for item in entries) <= MAX_TOTAL,
                "Combined outer and inner expansion exceeds the unchanged bound")
    inner_destination = WORK / "inner-original-members"
    inner_members = inspect_zip(inner_zip, inner_destination)
    require(inner_members == first.get("members"), "Complete retained native member manifest differs from first custody")
    inner_by_name = {row["name"]: row for row in inner_members}
    for selection in SPEC["retained_members"]:
        member = inner_by_name.get(selection["name"])
        require(member is not None and not member["directory"]
                and {key: member[key] for key in ("bytes", "sha256", "git_blob")} == selection["identity"],
                "Pinned original failure member differs")
    items, selected = [], []
    for name, output, limit, role, content_kind, layer, expected in SELECTED:
        destination, members_by_name = (outer_destination, outer_by_name) if layer == "outer" else (inner_destination, inner_by_name)
        member = members_by_name.get(name)
        require(member is not None and not member["directory"]
                and {key: member[key] for key in ("bytes", "sha256", "git_blob")} == expected,
                "Required fixed selected original is missing or different")
        raw = read_bounded(destination / name, limit)
        require(identity(raw) == expected, "Selected original bytes differ from complete identity")
        payload = gzip.compress(raw, compresslevel=9, mtime=0)
        require(gzip.decompress(payload) == raw, "Selected original compression is not lossless")
        (OUT / output).write_bytes(payload)
        row = {"name": name, "output": output, "limit": limit, "role": role, "content_kind": content_kind,
               "layer": layer, "original": expected, "payload": identity(payload), "payload_format": "gzip",
               "retained_through_custody_chain": True, "retained_in_inspection_artifact": True}
        if len(payload) > PORTABLE_TOTAL:
            row.update({"status": "portable_omitted", "reason": "compressed_export_bound", "compressed_limit": PORTABLE_TOTAL})
        else:
            row.update({"status": "retained_in_inspection_artifact", "portable_completion_requires_end_marker": True})
            items.append((output, payload, raw, "gzip"))
        selected.append(row)
    check_originals(outer_destination, outer_members)
    check_originals(inner_destination, inner_members)
    require(identity(read_bounded(outer_zip, MAX_ZIP)) == outer_identity,
            "Retained-copy outer ZIP changed during inspection")
    require(identity(read_bounded(inner_zip, MAX_MEMBER)) == SPEC["retained_original_zip_identity"],
            "Retained original inner ZIP changed during inspection")
    require(source_proof() == source_rows, "Custody source changed during inspection")
    combined_expanded = sum(row["bytes"] for row in outer_members) + sum(row["bytes"] for row in inner_members)
    require(combined_expanded <= MAX_TOTAL, "Combined expansion changed")
    limits = {"zip": MAX_ZIP, "member": MAX_MEMBER, "expanded": MAX_TOTAL, "members": MAX_MEMBERS}
    summary = {
        "schema": 1, "kind": "saved_copy_combined157af_modern_failure_records_custody_only",
        "inspection_complete": True, "native_acceptance_granted": False,
        "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"], "event_head": SPEC["event_head"],
        "base_commit": SPEC["base_commit"], "source_parents": SPEC["source_parents"],
        "source_checkout_role": SPEC["source_checkout_role"], "inspection_commit": os.environ["GITHUB_SHA"],
        "fixed_saved_copy_spec": SPEC, "custody_job_conclusion": job["conclusion"],
        "custody_run_snapshot": {"status": run["status"], "conclusion": run["conclusion"], "terminal_required": True},
        "original_native_job_conclusion": "failure",
        "outer_custody_zip": outer_identity, "outer_custody_zip_retained_in_inspection_artifact": "custody-artifact.zip",
        "outer_members": outer_members, "inner_original_zip": SPEC["retained_original_zip_identity"],
        "inner_members": inner_members, "first_inspection_identity": identity(first_raw),
        "inner_manifest_matches_first_inspection": True, "all_outer_member_crcs_checked": True,
        "all_inner_member_crcs_checked": True, "all_outer_members_unchanged_after_inspection": True,
        "all_inner_members_unchanged_after_inspection": True, "outer_zip_hash_unchanged_after_inspection": True,
        "inner_zip_hash_unchanged_after_inspection": True, "source_checkout_clean_before_and_after": True,
        "canonical_custody_sources": source_rows, "selected_original_exports": selected,
        "portable_aggregate_payload_limit": PORTABLE_TOTAL,
        "archive_limits": {"outer": limits, "inner": limits, "combined_expanded": MAX_TOTAL},
        "combined_expanded_bytes": combined_expanded,
        "acquisition": {"requested_artifact_id": SPEC["artifact_id"], "artifact_download_call_sites": 1,
                        "forbidden_original_artifact_id": SPEC["forbidden_original_artifact_id"],
                        "original_artifact_request_permitted": False, "any_job_log_request_permitted": False},
        "strict_replay": {"status": "not_requested", "executed": False},
        "scope": [
            "One new retained-copy custody artifact is acquired; the spent native original endpoint and all log endpoints are never requested.",
            "Both ZIP layers are bounded and completely CRC/hash checked in separate directories; combined expansion is bounded before inner extraction.",
            "The entire first inspection receipt and retained original ZIP are bound to their pre-existing complete identities. The complete inner member manifest must equal that first receipt.",
            "The three actual full-profile failure snapshots are recovered as unchanged original bytes, not regenerated, summarized or rewritten.",
            "The first inspection, complete original native ZIP and all three fixed failure records are gzip transported losslessly; binary ZIP bytes are never decoded as text.",
            "The original native job remains failed. Custody-reader success is not native acceptance, a verifier replay, causal attribution or qualification.",
            "The complete outer custody ZIP is retained for 90 days, including on a later error; portable omissions remain explicit."
        ]
    }
    summary_raw = write_json("inspection.json", summary)
    require(len(summary_raw) <= 1 << 20, "Inspection receipt exceeds portable bound")
    items.insert(0, ("inspection.json", summary_raw, summary_raw, "raw"))
    print("HG_RAIL_INSPECTION_SCOPE " + json.dumps(
        {"native_acceptance_granted": False, "custody_job": job["conclusion"],
         "original_native_job": "failure", "strict_replay": "not_requested", "archive": outer_identity,
         "outer_members": len(outer_members), "inner_members": len(inner_members)}, sort_keys=True))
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
