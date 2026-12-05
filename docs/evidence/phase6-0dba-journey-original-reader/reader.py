"""Inspect one fixed original modern-journey artifact; never native qualification."""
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
OUT = Path("rail-original-inspection").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-rail-original-inspection"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    "tools/verify_modern_journeys.py": "1f477cf9b994b527462edb7785f4c31883420d8d",
    "tools/verify_modern_smoke.py": "ae496a0200738c546a8c8483b4f865632c81ba1b",
    "tools/verify_client_smoke.py": "bed659d55236c1bc7afaf86a434a92ac7ca7a156",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java": "5f88e379828f77953f1d3787cb11d54bd2a48624",
    "addon/src/clientTest/java/com/huntersandgates/test/client/CityFixtureWatchdog.java": "9f45488951617244f11d0ed01b9bdb815af89581",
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

def validate_spec():
    require(type(SPEC.get("schema")) is int and SPEC.get("schema") == 1 and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(SPEC.get("repository") == REPO, "Wrong repository")
    for key in ("source_commit", "source_tree", "event_head", "base_commit"):
        require(type(SPEC.get(key)) is str and re.fullmatch(r"[0-9a-f]{40}", SPEC[key]), "Missing source identity")
    for key in ("pull_request", "run_id", "run_attempt", "job_id", "artifact_id", "artifact_bytes"):
        require(type(SPEC.get(key)) is int and SPEC[key] > 0, "Missing exact terminal ID or size")
    require(SPEC["artifact_bytes"] <= MAX_ZIP, "Original ZIP exceeds inspection bound")
    require(type(SPEC.get("artifact_sha256")) is str and re.fullmatch(r"[0-9a-f]{64}", SPEC["artifact_sha256"]), "Missing original ZIP digest")
    require(SPEC.get("artifact_name") == "huntersgates-modern-journeys-" + SPEC["source_commit"], "Wrong original artifact name")
    require(SPEC.get("job_name") == "modern-smoke / rendered-journeys", "Wrong original reusable job")
    require(SPEC.get("job_conclusion") == "failure" and SPEC.get("run_conclusion") == "failure", "Original failures not frozen")
    require(SPEC.get("source_event") == "pull_request" and SPEC.get("pull_request") == 206, "Wrong original event")
    require(SPEC.get("source_branch") == "integration/phase6-native-closeout-20261204", "Wrong original event-head branch")
    require(SPEC.get("source_workflow") == ".github/workflows/powers.yml", "Wrong actual original root workflow")
    require(SPEC.get("expected_seed") == 24 and SPEC.get("expected_country_size") == 1024, "Wrong original fixture")
    require(SPEC.get("helper_branch") == "diagnostic/phase6-0dba-journey-originals-20261204", "Wrong inspection branch")
    require(os.environ.get("GITHUB_EVENT_NAME") == "push" and os.environ.get("GITHUB_REF") == "refs/heads/" + SPEC["helper_branch"], "Wrong inspection event or ref")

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

def report_sections(original, report_identity):
    """Complete original values reserialized for analysis; the raw report remains the byte authority."""
    keys = ("runtime_cost", "memory", "native_waits")
    return {"schema": 1, "kind": "derived_complete_original_report_sections",
            "source": SPEC["source_commit"], "original_member": "result.json",
            "original_identity": report_identity,
            "scope": "Whole values from the bounded original JSON object, without sampling or filtering. This derivative is not an original byte range or a native/strict verdict.",
            "sections": {key: {"json_pointer": "/" + key, "present": key in original,
                              "value": original.get(key)} for key in keys}}

def collector_excerpts(raw):
    """Bounded exact original line bytes; not an invented runtime or causal observation."""
    markers = (b"HG_MODERN_TERMINAL_", b"HG_RAIL_", b"HG_NATIVE_",
               b"HUNTERS_GATES_CITY_WATCHDOG_FAILED", b"Modern verification:",
               b"Exception", b"Caused by:", b"/ERROR]", b"Can't keep up!")
    first, tail = [], []
    first_bytes = tail_bytes = offset = matches = long_lines = evictions = 0
    for number, line in enumerate(raw.splitlines(keepends=True), 1):
        start = offset
        offset += len(line)
        if not any(marker in line for marker in markers):
            continue
        matches += 1
        if len(line) > 8192:
            long_lines += 1
            continue
        try:
            text = line.decode("utf-8")
        except UnicodeDecodeError:
            long_lines += 1
            continue
        row = {"line": number, "byte_start": start, "byte_end_exclusive": offset,
               "original_line_identity": identity(line), "text": text}
        if len(first) < 8 and first_bytes + len(line) <= 16 << 10:
            first.append(row)
            first_bytes += len(line)
        else:
            tail.append(row)
            tail_bytes += len(line)
            while len(tail) > 40 or tail_bytes > 48 << 10:
                removed = tail.pop(0)
                tail_bytes -= removed["original_line_identity"]["bytes"]
                evictions += 1
    return {"schema": 1, "kind": "derived_bounded_original_collector_excerpts",
            "source": SPEC["source_commit"], "original_member": "diagnostic-latest.log.txt",
            "original_identity": identity(raw), "matching_lines": matches,
            "omitted_long_or_non_utf8_lines": long_lines, "evicted_tail_lines": evictions,
            "limits": {"scan_bytes": 8 << 20, "single_line_bytes": 8192, "first_lines": 8,
                       "first_bytes": 16 << 10, "last_lines": 40, "last_bytes": 48 << 10},
            "scope": "Exact UTF-8 original lines with byte offsets and hashes; unselected context remains in the lossless collector gzip.",
            "first": first, "last": tail}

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
    require(original_commit["sha"] == SPEC["source_commit"] and original_commit["tree"]["sha"] == SPEC["source_tree"], "Original API merge tree differs")
    require([p["sha"] for p in original_commit["parents"]] == [SPEC["base_commit"], SPEC["event_head"]], "Original test-merge ordered parents differ")
    require(event_head["sha"] == SPEC["event_head"] and event_head["tree"]["sha"] == SPEC["source_tree"], "Original head and tested merge trees differ")
    require([p["sha"] for p in helper["parents"]] == [SPEC["source_commit"]], "Inspector is not an exact single-parent child of tested merge source")
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    job = api("/actions/jobs/" + str(SPEC["job_id"]))
    artifact = api("/actions/artifacts/" + str(SPEC["artifact_id"]))
    require(run["status"] == "completed" and run["conclusion"] == SPEC["run_conclusion"]
            and run["head_sha"] == SPEC["event_head"] and run["event"] == SPEC["source_event"]
            and run["run_attempt"] == SPEC["run_attempt"] and run["head_branch"] == SPEC["source_branch"]
            and run["path"] == SPEC["source_workflow"], "Original run identity or terminal state differs")
    require(any(p.get("number") == SPEC["pull_request"] and p.get("head", {}).get("sha") == SPEC["event_head"]
                and p.get("base", {}).get("sha") == SPEC["base_commit"] for p in run.get("pull_requests", [])),
            "Original run pull-request source binding differs")
    require(job["run_id"] == SPEC["run_id"] and job["name"] == SPEC["job_name"] and job["status"] == "completed"
            and job["conclusion"] == SPEC["job_conclusion"] and job["head_sha"] == SPEC["event_head"]
            and job["run_attempt"] == SPEC["run_attempt"], "Original job identity, source, attempt or conclusion differs")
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
    result_summary = {"present": report_path.is_file()}
    original, report_identity = None, None
    if report_path.is_file():
        try:
            raw = read_bounded(report_path, MAX_MEMBER)
            original = decode(raw)
            require(type(original) is dict, "Original result is not an object")
            report_identity = identity(raw)
            result_summary.update({key: original.get(key) for key in ("schema", "status", "source_commit", "recorded_at", "current_step", "error", "watchdog")})
            result_summary["source_matches"] = original.get("source_commit") == SPEC["source_commit"]
            result_summary["original_report_identity"] = report_identity
        except (ValueError, TypeError):
            original = None
            result_summary["summary_unavailable"] = "Invalid original result or explicit 16-MiB member inspection bound exceeded; complete original remains in retained ZIP."
    summary = {"schema": 1, "kind": "original_modern_journey_custody_and_observation_only",
               "inspection_complete": True, "native_acceptance_granted": False,
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "event_head": SPEC["event_head"], "base_commit": SPEC["base_commit"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_job_conclusion": job["conclusion"], "original_steps": job.get("steps", []),
               "original_zip": zip_identity, "original_zip_retained_in_inspection_artifact": "original.zip",
               "members": members, "all_member_crcs_checked": True,
               "canonical_collector_report_sources": source_rows, "original_result_summary": result_summary,
               "strict_replay": {"status": "not_requested", "executed": False, "scope": "No verifier, collector, native task or original job-log request is executed by this custody reader."},
               "scope": ["Original runtime failure and skipped strict step remain unchanged.",
                         "No JVM, Gradle, native rerun, fixture collection, verifier replay, original job-log request, release or ref write.",
                         "PNG bodies are CRC/hash checked as archive members only; no pixel decoding or manual visual acceptance.",
                         "Complete original ZIP is retained under the always-upload 90-day custody path. ZIP and PNG bodies are not portable log frames.",
                         "Watchdog bytes are original. The complete report is transported as lossless gzip with distinct original and payload identities. Runtime-cost, memory and native-wait sections are explicitly derived complete-value copies.",
                         "An inspection result cannot identify an unrecorded stall cause or qualify the source."]}
    items, selected = [], []
    for original_name, output_name, limit, compress in (
        ("diagnostic-watchdog-modern-smoke.txt", "original-watchdog.txt", 128 << 10, False),
        ("result.json", "original-result.json.gz", MAX_MEMBER, True),
        ("diagnostic-latest.log.txt", "original-collector.log.txt.gz", 8 << 20, True),
    ):
        path = destination / original_name
        member = by_name.get(original_name)
        if not path.is_file():
            selected.append({"name": original_name, "status": "missing"})
            continue
        original_id = {key: member[key] for key in ("bytes", "sha256", "git_blob")}
        if path.stat().st_size > limit:
            selected.append({"name": original_name, "status": "portable_omitted", "reason": "individual_export_bound",
                             "original": original_id, "limit": limit, "retained_in_original_zip": True})
            continue
        raw = read_bounded(path, limit)
        require(identity(raw) == original_id, "Selected member differs from original manifest")
        payload = gzip.compress(raw, compresslevel=9, mtime=0) if compress else raw
        require(not compress or gzip.decompress(payload) == raw, "Selected original compression is not lossless")
        (OUT / output_name).write_bytes(payload)
        if compress and len(payload) > PORTABLE_TOTAL:
            selected.append({"name": original_name, "output": output_name, "status": "portable_omitted",
                             "reason": "compressed_export_bound", "original": original_id, "limit": limit,
                             "payload": identity(payload), "payload_format": "gzip", "compressed_limit": PORTABLE_TOTAL,
                             "retained_in_inspection_artifact": True, "retained_in_original_zip": True})
            continue
        items.append((output_name, payload, raw, "gzip" if compress else "raw"))
        selected.append({"name": original_name, "output": output_name, "original": original_id,
                         "payload": identity(payload), "payload_format": "gzip" if compress else "raw",
                         "status": "retained_in_inspection_artifact", "portable_completion_requires_end_marker": True})
        if original_name == "diagnostic-latest.log.txt":
            excerpt = write_json("collector-excerpts.derived.json", collector_excerpts(raw))
            require(len(excerpt) <= 256 << 10, "Collector excerpt JSON exceeds bound")
            items.insert(len(items) - 1, ("collector-excerpts.derived.json", excerpt, excerpt, "raw"))
    if original is not None:
        sections_raw = (json.dumps(report_sections(original, report_identity), indent=2, allow_nan=False) + "\n").encode()
        if len(sections_raw) <= 1 << 20:
            (OUT / "report-sections.derived.json").write_bytes(sections_raw)
            items.insert(min(2, len(items)), ("report-sections.derived.json", sections_raw, sections_raw, "raw"))
            summary["report_sections"] = {"status": "complete_values_retained", "output": "report-sections.derived.json",
                                         "identity": identity(sections_raw), "keys": ["runtime_cost", "memory", "native_waits"]}
        else:
            summary["report_sections"] = {"status": "omitted", "reason": "individual_1MiB_derived_bound",
                                         "bytes": len(sections_raw), "all_original_values_remain_in_result_json": True}
    else:
        summary["report_sections"] = {"status": "unavailable", "reason": "original_report_not_parsed"}
    check_originals(destination, members)
    require(identity(read_bounded(OUT / "original.zip", MAX_ZIP)) == zip_identity, "Original ZIP changed during inspection")
    require(source_proof() == source_rows, "Original source changed during inspection")
    summary["all_original_member_hashes_unchanged_after_inspection"] = True
    summary["original_zip_hash_unchanged_after_inspection"] = True
    summary["source_checkout_clean_before_and_after"] = True
    summary["selected_original_exports"] = selected
    summary["portable_aggregate_payload_limit"] = PORTABLE_TOTAL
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
