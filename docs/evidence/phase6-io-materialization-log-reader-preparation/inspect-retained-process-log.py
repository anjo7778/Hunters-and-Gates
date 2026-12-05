"""Inspect one fixed retained source-materialization artifact; no dependency/native rerun or Actions-log request."""
import base64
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
OUT = Path("io-materialization-log-originals").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-io-materialization-log-originals"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    ".github/workflows/phase6-pinned-io-source-inspection.yml": "a596eb034f39539fa8ae9c26e6a443110c35714b"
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
    "source_commit": "546d67750c45dfd7a026a24b5f53415f664241dd",
    "source_tree": "8feed3122ac09ef566a34458511a23327f9847cf",
    "source_parent": "d285f20293a1d60d08a8604749ab5467f4c59d6c",
    "source_role": "push_head",
    "source_event": "push",
    "source_branch": "diagnostic/phase6-pinned-io-source-inspection-20261205",
    "source_workflow": ".github/workflows/phase6-pinned-io-source-inspection.yml",
    "source_workflow_git_blob": "a596eb034f39539fa8ae9c26e6a443110c35714b",
    "run_id": 47454429227,
    "run_attempt": 1,
    "run_conclusion": "failure",
    "job_id": 145464166538,
    "job_name": "inspect-pinned-io-sources",
    "job_conclusion": "failure",
    "artifact_id": 15904527193,
    "artifact_name": "phase6-pinned-io-source-47454429227",
    "artifact_bytes": 5964,
    "artifact_sha256": "59795307ae707fe6e0505ff7a3e243b7d3356a5905d8a529d8d9d929be34c0ad",
    "helper_branch": "diagnostic/phase6-io-materialization-log-inspection-20261205",
    "helper_parent": "546d67750c45dfd7a026a24b5f53415f664241dd",
    "tested_source_commit": "d285f20293a1d60d08a8604749ab5467f4c59d6c",
    "expected_receipt": {
        "path": "inspection.json",
        "bytes": 17593,
        "sha256": "963292c62c9d9941a0df677f656fd122aeb974421ec16bc9e60485cdfb2a9fa1",
        "git_blob": "5165dfd510d34b938633a1a782b7fc492aadf83c"
    },
    "expected_process_log": {
        "path": "dependency-source-materialization.log",
        "bytes": 3033,
        "sha256": "1e392a98994d1e92cfa017eae5be4adb07dbc4f6daca49eb80a153ea7d136525",
        "git_blob": "878fd233eed5fe53cca383ae2f0288a1d921d7f0"
    },
    "metadata_binding": "50037aa95fa73e89bab5a1faa888006f3c350140",
    "original_actions_log": {
        "git_blob": "9eeb665d488ff8dda539011fcac3c4a81c322b65",
        "bytes": 140697,
        "sha256": "b9a634f66e3910e9c56284a2d68c90e812f3ed4af46d7153fccde6a242504c37",
        "custody": "a0d53074c8de8c437a21e729404f48a1a1750872",
        "scope": "Already consumed and saved by root. This inspector never requests the Actions log; the selected3033-byte subprocess log is a distinct original artifact member."
    },
    "event_head": "546d67750c45dfd7a026a24b5f53415f664241dd"
}

def validate_spec():
    require(type(SPEC.get("schema")) is int and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(all(SPEC.get(key) == value and type(SPEC.get(key)) is type(value) for key, value in FIXED.items()),
            "Fixed source-materialization custody specification differs")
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

def saved_receipt():
    pin = SPEC["expected_receipt"]
    blob = api("/git/blobs/" + pin["git_blob"])
    require(blob.get("sha") == pin["git_blob"] and blob.get("size") == pin["bytes"]
            and blob.get("encoding") == "base64" and type(blob.get("content")) is str,
            "Saved immutable source receipt metadata differs")
    encoded = "".join(blob["content"].splitlines())
    require(len(encoded) == 4 * ((pin["bytes"] + 2) // 3), "Saved receipt base64 length differs")
    raw = base64.b64decode(encoded, validate=True)
    require(base64.b64encode(raw).decode("ascii") == encoded
            and identity(raw) == {key: pin[key] for key in ("bytes", "sha256", "git_blob")},
            "Saved immutable source receipt bytes differ")
    return raw

def main():
    validate_spec()
    source_rows = source_proof()
    original_commit = api("/git/commits/" + SPEC["source_commit"])
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require(SPEC["source_role"] == "push_head"
            and original_commit["sha"] == SPEC["source_commit"]
            and original_commit["tree"]["sha"] == SPEC["source_tree"]
            and [p["sha"] for p in original_commit["parents"]] == [SPEC["source_parent"]],
            "Original source-only helper identity or sole parent differs")
    require(helper["sha"] == os.environ["GITHUB_SHA"]
            and [p["sha"] for p in helper["parents"]] == [SPEC["helper_parent"]],
            "Custody helper is not the exact single-parent child of the source-only helper")
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    job = api("/actions/jobs/" + str(SPEC["job_id"]))
    artifact = api("/actions/artifacts/" + str(SPEC["artifact_id"]))
    require(run["id"] == SPEC["run_id"] and run["head_sha"] == SPEC["source_commit"] and run["event"] == SPEC["source_event"]
            and run["run_attempt"] == SPEC["run_attempt"] and run["head_branch"] == SPEC["source_branch"]
            and run["path"] == SPEC["source_workflow"] and run["status"] == "completed"
            and run["conclusion"] == SPEC["run_conclusion"], "Original source-only run identity or failure differs")
    require(job["id"] == SPEC["job_id"] and job["run_id"] == SPEC["run_id"] and job["name"] == SPEC["job_name"]
            and job["status"] == "completed" and job["conclusion"] == SPEC["job_conclusion"]
            and job["head_sha"] == SPEC["source_commit"] and job["run_attempt"] == SPEC["run_attempt"],
            "Original source-only job identity or failure differs")
    require(artifact["id"] == SPEC["artifact_id"] and artifact["name"] == SPEC["artifact_name"]
            and artifact["size_in_bytes"] == SPEC["artifact_bytes"] and artifact["digest"] == "sha256:" + SPEC["artifact_sha256"]
            and not artifact["expired"] and artifact["workflow_run"]["id"] == SPEC["run_id"]
            and artifact["workflow_run"]["head_sha"] == SPEC["source_commit"]
            and artifact["workflow_run"]["head_branch"] == SPEC["source_branch"], "Retained artifact metadata differs")
    prior = saved_receipt()
    for name, value in (("original-run-api.json", run), ("original-job-api.json", job),
                        ("original-artifact-api.json", artifact), ("original-source-api.json", original_commit),
                        ("inspection-commit-api.json", helper)):
        write_json(name, value)
    zip_identity = download_original(OUT / "original.zip")  # One new artifact acquisition; no retry.
    destination = WORK / "original-members"
    members = inspect_zip(OUT / "original.zip", destination)
    by_name = {row["name"]: row for row in members}
    for pin in (SPEC["expected_receipt"], SPEC["expected_process_log"]):
        row = by_name.get(pin["path"])
        require(row is not None and not row["directory"]
                and all(row[key] == pin[key] for key in ("bytes", "sha256", "git_blob")),
                "Required complete original member differs or is missing")
    receipt = read_bounded(destination / SPEC["expected_receipt"]["path"], SPEC["expected_receipt"]["bytes"])
    require(receipt == prior, "Original receipt is not byte-identical to the previously saved complete receipt")
    original = decode(receipt.decode("utf-8", "strict"))
    require(type(original) is dict, "Original source receipt is not an object")
    materialization = original.get("materialization")
    require(type(original) is dict and original.get("schema") == 1
            and original.get("kind") == "pinned_native_io_java_source_inspection"
            and original.get("status") == "inspection_error" and original.get("source_binding_verified") is True
            and original.get("source_commit") == SPEC["tested_source_commit"]
            and original.get("helper_commit") == SPEC["source_commit"]
            and original.get("run_id") == str(SPEC["run_id"])
            and original.get("run_attempt") == str(SPEC["run_attempt"])
            and original.get("job") == SPEC["job_name"]
            and type(materialization) is dict and materialization.get("return_code") == 1
            and materialization.get("process_stopped") is True and materialization.get("reader_stopped") is True,
            "Exact failed source receipt context differs")
    expected_log = SPEC["expected_process_log"]
    require(materialization.get("log") == {**{key: expected_log[key] for key in ("bytes", "sha256", "git_blob")},
                                           "retained_path": expected_log["path"]},
            "Original receipt does not bind the selected dependency-process log")
    selected, items = [], []
    for pin, output, role in (
            (SPEC["expected_receipt"], "original-source-inspection.json", "original_source_recovery_receipt"),
            (SPEC["expected_process_log"], "dependency-source-materialization.log", "original_dependency_process_log")):
        raw = read_bounded(destination / pin["path"], pin["bytes"])
        require(identity(raw) == {key: pin[key] for key in ("bytes", "sha256", "git_blob")},
                "Selected original member changed")
        (OUT / output).write_bytes(raw)
        selected.append({"name": pin["path"], "output": output, "role": role,
                         "original": identity(raw), "payload": identity(raw), "payload_format": "raw",
                         "status": "retained_in_inspection_artifact",
                         "retained_in_original_zip": True, "retained_in_inspection_artifact": True,
                         "portable_completion_requires_end_marker": True})
        items.append((output, raw, raw, "raw"))
    check_originals(destination, members)
    require(identity(read_bounded(OUT / "original.zip", MAX_ZIP)) == zip_identity, "Original ZIP changed during inspection")
    require(source_proof() == source_rows, "Source helper checkout changed during inspection")
    summary = {"schema": 1, "kind": "original_failed_dependency_log_custody_only",
               "inspection_complete": True, "native_acceptance_granted": False,
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "source_parent": SPEC["source_parent"], "source_role": SPEC["source_role"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_run_conclusion": run["conclusion"], "original_job_conclusion": job["conclusion"],
               "original_steps": job.get("steps", []), "original_zip": zip_identity,
               "original_zip_retained_in_inspection_artifact": "original.zip",
               "members": members, "all_member_crcs_checked": True,
               "canonical_source_helper_workflow": source_rows,
               "original_receipt_byte_identical_to_saved_git_blob": True,
               "saved_receipt": identity(prior), "selected_original_exports": selected,
               "all_original_member_hashes_unchanged_after_inspection": True,
               "original_zip_hash_unchanged_after_inspection": True, "source_checkout_clean_before_and_after": True,
               "portable_aggregate_payload_limit": PORTABLE_TOTAL,
               "archive_limits": {"zip": MAX_ZIP, "member": MAX_MEMBER, "expanded": MAX_TOTAL, "members": MAX_MEMBERS},
               "dependency_or_native_rerun": False, "actions_log_request": False,
               "scope": ["One never-acquired retained artifact, not an original Actions-log retry.",
                         "Complete5964-byte ZIP and all member CRC/hash custody precede selected output.",
                         "The original inspection receipt must equal its already-saved Git copy byte for byte.",
                         "The3033-byte dependency subprocess log is a distinct original artifact member, transported intact as raw bytes.",
                         "No dependency pipeline, JVM, GameTest, native gameplay, verifier, collector, source mutation or ref action.",
                         "Original source materialization failure remains failure; no cause is inferred before reading its complete subprocess log."]}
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
