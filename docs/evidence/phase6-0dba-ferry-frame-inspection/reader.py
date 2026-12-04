"""Inspect one fixed failed ferry artifact and original frame bytes; never native qualification."""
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
OUT = Path("ferry-original-inspection").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-ferry-original-inspection"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    ".github/workflows/powers.yml": "f66285dab3a0d8aa2d68dff32a2492df31d11fdb",
    ".github/workflows/modern-world.yml": "84b0c23d80a6663a253d389ebda7ca4f2ba0026d",
    "tools/verify_modern_ferry.py": "a75ed2c14028cc387798c2728211822ee15dbff2",
    "tools/verify_modern_smoke.py": "ae496a0200738c546a8c8483b4f865632c81ba1b",
    "tools/verify_client_smoke.py": "bed659d55236c1bc7afaf86a434a92ac7ca7a156",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java": "5f88e379828f77953f1d3787cb11d54bd2a48624",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java": "11acf67e99fc799ce3a67b1ddc10859eefd2dac5",
    "addon/src/clientTest/java/com/huntersandgates/test/client/CityFramebufferDetail.java": "146cb14e51966dfe467262ddb5ec0d3722a20c76"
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
    "job_id": 145346175476,
    "job_name": "modern-smoke / rendered-coastal-ferry",
    "job_conclusion": "failure",
    "artifact_id": 15891426291,
    "artifact_name": "huntersgates-modern-coastal-ferry-d285f20293a1d60d08a8604749ab5467f4c59d6c",
    "artifact_bytes": 191173,
    "artifact_sha256": "371c0ce4604fdd6c5f4c2355922d30473e6df8e74a8ebc93743d0d4d4a6b1431",
    "expected_seed": 70,
    "expected_country_size": 4096,
    "helper_branch": "diagnostic/phase6-0dba-ferry-frame-inspection-20261204",
    "helper_parent": "0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"
}

def validate_spec():
    require(type(SPEC.get("schema")) is int and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(all(SPEC.get(key) == value and type(SPEC.get(key)) is type(value) for key, value in FIXED.items()),
            "Fixed original ferry specification differs")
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

PNG_LIMIT = 2 << 20
SELECTED = (
    ("result.json", "original-result.json", 2_000_000, "original_report", None),
    ("coastal_ferry_leg1_boarded.png", "original-coastal_ferry_leg1_boarded.png", PNG_LIMIT, "failed_frame", "/capture_diagnostic"),
    ("creation.png", "original-creation.png", PNG_LIMIT, "earlier_passed_capture", "/screenshots/creation"),
    ("coastal_ferry_ticket.png", "original-coastal_ferry_ticket.png", PNG_LIMIT, "earlier_passed_capture", "/screenshots/coastal_ferry_ticket"),
)

def capture_binding(original, name, raw, pointer):
    """Only exact held report fields; no PNG decode, new pixel test or acceptance."""
    parsed = type(original) is dict
    shots = original.get("screenshots") if parsed else None
    stem = name[:-4]
    normal_present = type(shots) is dict and stem in shots
    record = (original.get("capture_diagnostic") if parsed else None) if pointer == "/capture_diagnostic" else (
        shots.get(stem) if type(shots) is dict else None)
    present = type(record) is dict
    signature = raw[:8] == b"\x89PNG\r\n\x1a\n"
    ihdr = signature and len(raw) >= 33 and raw[8:16] == b"\0\0\0\rIHDR"
    width = int.from_bytes(raw[16:20], "big") if ihdr else None
    height = int.from_bytes(raw[20:24], "big") if ihdr else None
    filename_matches = present and record.get("filename") == name
    digest_matches = present and record.get("sha256") == identity(raw)["sha256"]
    dimensions_match = present and ihdr and type(record.get("width")) is int and type(record.get("height")) is int and (
        record["width"] == width and record["height"] == height)
    return {"report_parsed": parsed, "report_pointer": pointer, "record_present": present,
            "record": {key: record.get(key) for key in ("filename", "width", "height", "sampled_colors", "world_frame", "sha256", "view")} if present else None,
            "normal_screenshot_entry_present": normal_present,
            "filename_matches": filename_matches, "sha256_matches": digest_matches,
            "png_signature_matches": signature, "png_ihdr_dimensions": {"width": width, "height": height} if ihdr else None,
            "dimensions_match_png_ihdr": dimensions_match,
            "record_matches_original_png": filename_matches and digest_matches and dimensions_match,
            "scope": "Raw selected member remains an original even if its report binding is absent or inconsistent. A failed capture is never promoted into screenshots; no manual visual or gameplay acceptance is granted."}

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
    # Only the fixed original ferry job must be terminal. Other jobs in its shared powers run may still be queued/running.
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
            original = decode(read_bounded(report_path, 2_000_000).decode("utf-8"))
            require(type(original) is dict, "Original result is not an object")
            result_summary.update({key: original.get(key) for key in ("schema", "status", "source_commit", "recorded_at", "current_step", "error", "fixture")})
            result_summary["source_matches"] = original.get("source_commit") == SPEC["source_commit"]
            result_summary["fixture_matches"] = original.get("fixture") == "coastal_ferry"
            result_summary["failure_status_matches"] = original.get("status") == "failed"
        except (ValueError, TypeError, UnicodeError):
            original = None
            result_summary["summary_unavailable"] = "Invalid original UTF-8 JSON or explicit 2,000,000-byte inspection bound exceeded; complete original remains in retained ZIP."
    items, selected = [], []
    for original_name, output_name, limit, role, pointer in SELECTED:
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
        (OUT / output_name).write_bytes(raw)
        row.update({"status": "retained_in_inspection_artifact", "payload": identity(raw), "payload_format": "raw",
                    "portable_completion_requires_end_marker": True})
        if pointer is not None:
            row["capture_binding"] = capture_binding(original, original_name, raw, pointer)
        selected.append(row)
        items.append((output_name, raw, raw, "raw"))
    check_originals(destination, members)
    require(identity(read_bounded(OUT / "original.zip", MAX_ZIP)) == zip_identity, "Original ZIP changed during inspection")
    require(source_proof() == source_rows, "Original source changed during inspection")
    summary = {"schema": 1, "kind": "original_failed_ferry_frame_custody_only",
               "inspection_complete": True, "native_acceptance_granted": False,
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "event_head": SPEC["event_head"], "base_commit": SPEC["base_commit"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_run_snapshot": {"status": run["status"], "conclusion": run["conclusion"],
                                         "terminal_required": False, "scope": "Run-level state is recorded only; the exact ferry job is terminal and failed."},
               "original_job_conclusion": job["conclusion"], "original_steps": job.get("steps", []),
               "original_zip": zip_identity, "original_zip_retained_in_inspection_artifact": "original.zip",
               "members": members, "all_member_crcs_checked": True,
               "canonical_collector_report_sources": source_rows, "original_result_summary": result_summary,
               "all_original_member_hashes_unchanged_after_inspection": True,
               "original_zip_hash_unchanged_after_inspection": True, "source_checkout_clean_before_and_after": True,
               "selected_original_exports": selected, "portable_aggregate_payload_limit": PORTABLE_TOTAL,
               "strict_replay": {"status": "not_requested", "executed": False,
                                  "scope": "No verifier, collector, native task or original job-log request is executed by this custody reader."},
               "scope": ["The original failed result and failed strict step remain unchanged.",
                         "No JVM, Gradle, native rerun, fixture collection, verifier replay, original job-log request, release or ref write.",
                         "All archive members retain original bytes and CRC/hash custody. Three fixed PNG originals are transported as binary, never UTF-8 text.",
                         "PNG signature/IHDR and exact report record hashes are recorded; no pixel test, PNG-chunk CRC check, image reconstruction or visual acceptance is claimed.",
                         "The failed PNG is bound separately to capture_diagnostic; missing or inconsistent report binding is explicit and cannot turn a failed image into a passed screenshot.",
                         "There is no platform capture in this original source sequence; the earlier comparison images are creation and coastal_ferry_ticket.",
                         "Complete original ZIP remains under the always-upload 90-day path even if portable outputs are omitted or a later inspection error occurs.",
                         "Once this original ferry ZIP is consumed, the full21 reader must not download it again for this source. Future final qualification binds a later corrected source."]}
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
