"""Inspect one fixed failed client artifact, full report and original frame bytes; never native qualification."""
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
OUT = Path("client-eye-original-inspection").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-client-eye-original-inspection"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 256 << 20, 32 << 20, 1 << 30, 2048
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    ".github/workflows/powers.yml": "f66285dab3a0d8aa2d68dff32a2492df31d11fdb",
    ".github/workflows/client.yml": "4008ed238e8c46c01826d52243b318f09c5c1ed2",
    "tools/verify_client_smoke.py": "bed659d55236c1bc7afaf86a434a92ac7ca7a156",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedClientSmoke.java": "164ce79c57eb9e94587b02b5ca4f3699e1a3c391",
    "addon/src/clientTest/java/com/huntersandgates/families/sans/clienttest/SansEyeClientProbe.java": "27ee88c359c17b696304139044d57633a568b1cd"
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
    "source_commit": "d285f20293a1d60d08a8604749ab5467f4c59d6c",
    "source_tree": "86a2c743b6e956c8dd612bd84610eecc2d14b7ae",
    "event_head": "0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b",
    "base_commit": "86bfb6838065cc5703cf5fb989d1bc70b76e7c15",
    "pull_request": 206,
    "source_event": "pull_request",
    "source_branch": "integration/phase6-native-closeout-20261204",
    "source_workflow": ".github/workflows/powers.yml",
    "run_id": 47420134157,
    "run_attempt": 1,
    "run_terminal_required": False,
    "job_id": 145346175787,
    "job_name": "client-smoke / rendered-client",
    "job_conclusion": "failure",
    "artifact_id": 15890779731,
    "artifact_name": "huntersgates-rendered-client-d285f20293a1d60d08a8604749ab5467f4c59d6c",
    "artifact_bytes": 95000148,
    "artifact_sha256": "a3ed2d1b7a955a78aa355e4c9742e5fb1f1d01ff7e20951c03420f15f1934be9",
    "helper_branch": "diagnostic/phase6-0dba-client-eye-inspection-20261204",
    "helper_parent": "0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"
}

def validate_spec():
    require(type(SPEC.get("schema")) is int and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(all(SPEC.get(key) == value and type(SPEC.get(key)) is type(value) for key, value in FIXED.items()),
            "Fixed original client specification differs")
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

REPORT_LIMIT = 32 << 20
PNG_LIMIT = 2 << 20
REQUESTED_CAPTURE = "probe_sans_twin_blasters_eye_combat_only_on"
SELECTED = (
    ("result.json", "original-result.json.gz", REPORT_LIMIT, "original_report", None, True),
    ("failure-frame.png", "original-failure-frame.png", PNG_LIMIT, "unbound_failure_frame", None, False),
    ("probe_sans_twin_blasters_eye_progressive_transcendent.png", "original-eye-progressive-transcendent.png", PNG_LIMIT,
     "earlier_passed_capture", "/screenshots/probe_sans_twin_blasters_eye_progressive_transcendent", False),
    ("probe_sans_twin_blasters_eye_cast_only_active.png", "original-eye-cast-only-active.png", PNG_LIMIT,
     "earlier_passed_capture", "/screenshots/probe_sans_twin_blasters_eye_cast_only_active", False),
)

def png_header(raw):
    signature = raw[:8] == b"\x89PNG\r\n\x1a\n"
    ihdr = signature and len(raw) >= 33 and raw[8:16] == b"\0\0\0\rIHDR"
    return {"png_signature_matches": signature,
            "png_ihdr_dimensions": {"width": int.from_bytes(raw[16:20], "big"),
                                    "height": int.from_bytes(raw[20:24], "big")} if ihdr else None}

def capture_binding(original, name, raw, pointer):
    """Only original successful capture records; no alias or synthetic failure-frame hash."""
    parsed = type(original) is dict
    shots = original.get("screenshots") if parsed else None
    stem = name[:-4]
    normal_present = type(shots) is dict and stem in shots
    record = shots.get(stem) if type(shots) is dict else None
    present = type(record) is dict
    png = png_header(raw)
    dimensions = png["png_ihdr_dimensions"]
    filename_matches = present and record.get("filename") == name
    digest_matches = present and record.get("sha256") == identity(raw)["sha256"]
    dimensions_match = present and dimensions is not None and type(record.get("width")) is int and type(record.get("height")) is int and (
        record["width"] == dimensions["width"] and record["height"] == dimensions["height"])
    return {"report_parsed": parsed, "report_pointer": pointer, "record_present": present,
            "record": {key: record.get(key) for key in ("filename", "width", "height", "sampled_colors", "world_frame", "sha256", "viewpoint")} if present else None,
            "normal_screenshot_entry_present": normal_present,
            "filename_matches": filename_matches, "sha256_matches": digest_matches, **png,
            "dimensions_match_png_ihdr": dimensions_match,
            "record_matches_original_png": filename_matches and digest_matches and dimensions_match,
            "scope": "Earlier original comparison capture only. It does not establish the timed-out capture or a visual/gameplay pass."}

def failure_frame_binding(raw):
    return {"role": "original_failure_frame_attempt", "member_identity": identity(raw), **png_header(raw),
            "report_hash_assigned_by_source": False, "successful_screenshot_binding": False,
            "producer_source": "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedClientSmoke.java",
            "producer_blob": CANONICAL_SOURCES["addon/src/clientTest/java/com/huntersandgates/test/client/RenderedClientSmoke.java"],
            "producer_method": "fail(Throwable)", "capture_before_generic_cleanup_in_source": True,
            "actual_frame_timestamp_or_named_probe_binding": "not_recorded",
            "scope": "Original fail() attempts this file before cleanup, without a report hash or screenshots insertion. Only archive/member byte identity binds this frame to this original job; no exact readiness-frame timestamp or visual acceptance is inferred."}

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
    require([p["sha"] for p in original_commit["parents"]] == [SPEC["base_commit"], SPEC["event_head"]],
            "Original test-merge ordered parents differ")
    require(event_head["sha"] == SPEC["event_head"] and event_head["tree"]["sha"] == SPEC["source_tree"],
            "Original head and tested merge trees differ")
    require(helper["sha"] == os.environ["GITHUB_SHA"] and [p["sha"] for p in helper["parents"]] == [SPEC["helper_parent"]],
            "Inspector is not an exact single-parent child of the original event head")
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    job = api("/actions/jobs/" + str(SPEC["job_id"]))
    artifact = api("/actions/artifacts/" + str(SPEC["artifact_id"]))
    # Only the fixed original client job must be terminal. Other jobs in its shared powers run may still be queued/running.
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
    require(artifact["id"] == SPEC["artifact_id"] and artifact["name"] == SPEC["artifact_name"]
            and artifact["size_in_bytes"] == SPEC["artifact_bytes"] and artifact["digest"] == "sha256:" + SPEC["artifact_sha256"]
            and not artifact["expired"] and artifact["workflow_run"]["id"] == SPEC["run_id"]
            and artifact["workflow_run"]["head_sha"] == SPEC["event_head"]
            and artifact["workflow_run"]["head_branch"] == SPEC["source_branch"], "Original artifact metadata differs")
    for name, value in (("original-run-api.json", run), ("original-job-api.json", job),
                        ("original-artifact-api.json", artifact), ("original-merge-api.json", original_commit),
                        ("original-head-api.json", event_head), ("inspection-commit-api.json", helper)):
        write_json(name, value)
    zip_identity = download_original(OUT / "original.zip")  # Exactly one attempt; no retry loop.
    destination = WORK / "original-members"
    members = inspect_zip(OUT / "original.zip", destination)
    by_name = {row["name"]: row for row in members}
    report_path = destination / "result.json"
    original = None
    result_summary = {"present": "result.json" in by_name and not by_name["result.json"]["directory"]}
    if result_summary["present"]:
        result_summary["original_report_identity"] = {key: by_name["result.json"][key] for key in ("bytes", "sha256", "git_blob")}
        try:
            original = decode(read_bounded(report_path, REPORT_LIMIT).decode("utf-8"))
            require(type(original) is dict, "Original result is not an object")
            result_summary.update({key: original.get(key) for key in ("schema", "status", "source_commit", "recorded_at", "error", "verification_scope")})
            result_summary["source_matches"] = original.get("source_commit") == SPEC["source_commit"]
            result_summary["full_client_scope_matches"] = original.get("verification_scope") == "full"
            result_summary["failure_status_matches"] = original.get("status") == "failed"
            result_summary["eye_acceptance_diagnostic_present"] = "eye_acceptance_diagnostic" in original
            result_summary["eye_render_diagnostic_present"] = "eye_render_diagnostic" in original
        except (ValueError, TypeError, UnicodeError):
            original = None
            result_summary["summary_unavailable"] = "Invalid original UTF-8 JSON or explicit32MiB report bound exceeded; complete original remains in retained ZIP."
    shots = original.get("screenshots") if type(original) is dict else None
    requested_member = by_name.get(REQUESTED_CAPTURE + ".png")
    result_summary["requested_capture"] = {"name": REQUESTED_CAPTURE,
        "original_regular_png_member_present": requested_member is not None and not requested_member["directory"],
        "report_parsed": original is not None,
        "normal_screenshot_entry_present": type(shots) is dict and REQUESTED_CAPTURE in shots,
        "scope": "Presence facts only; no screenshot is fabricated from a readiness timeout."}
    items, selected = [], []
    for original_name, output_name, limit, role, pointer, compress in SELECTED:
        row = {"name": original_name, "output": output_name, "role": role, "report_pointer": pointer, "limit": limit}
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
        payload = gzip.compress(raw, compresslevel=9, mtime=0) if compress else raw
        require(not compress or gzip.decompress(payload) == raw, "Report compression is not lossless")
        (OUT / output_name).write_bytes(payload)
        row.update({"payload": identity(payload), "payload_format": "gzip" if compress else "raw",
                    "retained_in_inspection_artifact": True})
        if compress and len(payload) > PORTABLE_TOTAL:
            row.update({"status": "portable_omitted", "reason": "compressed_export_bound", "compressed_limit": PORTABLE_TOTAL})
            selected.append(row)
            continue
        row.update({"status": "retained_in_inspection_artifact", "portable_completion_requires_end_marker": True})
        if pointer is not None:
            row["capture_binding"] = capture_binding(original, original_name, raw, pointer)
        if role == "unbound_failure_frame":
            row["failure_frame_binding"] = failure_frame_binding(raw)
        selected.append(row)
        items.append((output_name, payload, raw, "gzip" if compress else "raw"))
    check_originals(destination, members)
    require(identity(read_bounded(OUT / "original.zip", MAX_ZIP)) == zip_identity, "Original ZIP changed during inspection")
    require(source_proof() == source_rows, "Original source changed during inspection")
    summary = {"schema": 1, "kind": "original_failed_client_eye_custody_only",
               "inspection_complete": True, "native_acceptance_granted": False,
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "event_head": SPEC["event_head"], "base_commit": SPEC["base_commit"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_run_snapshot": {"status": run["status"], "conclusion": run["conclusion"],
                                         "terminal_required": False, "scope": "Run-level state is recorded only; the exact client job is terminal and failed."},
               "original_job_conclusion": job["conclusion"], "original_steps": job.get("steps", []),
               "original_zip": zip_identity, "original_zip_retained_in_inspection_artifact": "original.zip",
               "members": members, "all_member_crcs_checked": True,
               "canonical_collector_report_sources": source_rows, "original_result_summary": result_summary,
               "all_original_member_hashes_unchanged_after_inspection": True,
               "original_zip_hash_unchanged_after_inspection": True, "source_checkout_clean_before_and_after": True,
               "selected_original_exports": selected, "portable_aggregate_payload_limit": PORTABLE_TOTAL,
               "archive_limits": {"zip": MAX_ZIP, "member": MAX_MEMBER, "expanded": MAX_TOTAL, "members": MAX_MEMBERS},
               "archive_limit_provenance": "Exact reviewed final21 specification3bdfbdcd399e3b264ca42b366390713df4040270 client evidence profile.",
               "strict_replay": {"status": "not_requested", "executed": False,
                                  "scope": "No verifier, collector, native task or original job-log request is executed by this custody reader."},
               "scope": ["The original timed-out fixture and failed strict result remain failed.",
                         "No JVM, Gradle, native rerun, fixture collection, verifier replay, original job-log request, release or ref write.",
                         "All archive members retain original bytes and CRC/hash custody. The complete bounded raw result is losslessly compressed; no JSON fields are sampled or reserialized in that original payload.",
                         "Failure-frame has no source-assigned report hash or successful screenshots membership. Its exact original member identity is retained without inventing either.",
                         "Optional earlier captures use only their exact original screenshots filename/hash records; absence or mismatch remains explicit.",
                         "PNG signature/IHDR metadata is recorded; no pixel test, PNG-chunk CRC check or manual visual acceptance is claimed.",
                         "Diagnostic readiness/window fields retain their original observation times. The later live_cue from terminal report cleanup is not relabeled as the earlier refused frame.",
                         "Complete original ZIP remains under the always-upload90-day path even if portable outputs are omitted or a later inspection error occurs.",
                         "Current0dba cannot qualify and its full21 reader is permanently retired. Future qualification requires a later corrected source and fresh original IDs."]}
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
