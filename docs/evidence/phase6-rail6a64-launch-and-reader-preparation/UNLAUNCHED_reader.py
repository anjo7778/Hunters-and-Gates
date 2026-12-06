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
import sys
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
VERIFIERS = {
    "tools/verify_modern_journeys.py": "1f477cf9b994b527462edb7785f4c31883420d8d",
    "tools/verify_modern_smoke.py": "ae496a0200738c546a8c8483b4f865632c81ba1b",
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
    for key in ("source_commit", "source_tree"):
        require(type(SPEC.get(key)) is str and re.fullmatch(r"[0-9a-f]{40}", SPEC[key]), "Missing source identity")
    for key in ("run_id", "run_attempt", "job_id", "artifact_id", "artifact_bytes"):
        require(type(SPEC.get(key)) is int and SPEC[key] > 0, "Missing exact terminal ID or size")
    require(SPEC["artifact_bytes"] <= MAX_ZIP, "Original ZIP exceeds inspection bound")
    require(type(SPEC.get("artifact_sha256")) is str and re.fullmatch(r"[0-9a-f]{64}", SPEC["artifact_sha256"]), "Missing original ZIP digest")
    require(SPEC.get("artifact_name") == "huntersgates-modern-journeys-" + SPEC["source_commit"], "Wrong original artifact name")
    require(SPEC.get("job_name") == "rendered-journeys", "Wrong original job")
    require(SPEC.get("job_conclusion") in ("success", "failure", "cancelled", "timed_out"), "Original conclusion not frozen")
    require(type(SPEC.get("source_branch")) is str and SPEC["source_branch"].startswith("diagnostic/"), "Missing diagnostic branch")
    require(type(SPEC.get("source_workflow")) is str and re.fullmatch(r"\.github/workflows/[a-z0-9_-]+\.yml", SPEC["source_workflow"]), "Missing original workflow")
    require(SPEC.get("expected_seed") == 24 and SPEC.get("expected_country_size") == 1024, "Wrong original fixture")

def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT,
        env={**os.environ, "GIT_NO_LAZY_FETCH": "1"}, timeout=30).decode().strip()

def source_proof():
    require(git("rev-parse", "HEAD") == SPEC["source_commit"], "Checkout differs from tested source")
    require(git("rev-parse", "HEAD^{tree}") == SPEC["source_tree"], "Checkout tree differs")
    require(git("status", "--porcelain", "--untracked-files=all") == "", "Original checkout is not clean")
    rows = []
    for path, expected in VERIFIERS.items():
        raw = read_bounded(ROOT / path, 1 << 20)
        found = identity(raw)
        require(found["git_blob"] == expected, "Canonical original verifier bytes changed")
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
                    and relative.as_posix() == name.rstrip("/"), "Unsafe ZIP member")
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
                    {key: row[key] for key in ("bytes", "sha256", "git_blob")}, "Original member changed during replay")

def replay(destination):
    stdout, stderr = OUT / "strict.stdout.txt", OUT / "strict.stderr.txt"
    command = [sys.executable, "-B", "tools/verify_modern_journeys.py", "--evidence", str(destination),
               "--expected-source", SPEC["source_commit"], "--expected-seed", "24", "--expected-country-size", "1024"]
    environment = {key: value for key, value in os.environ.items() if key != "GH_TOKEN"}
    environment["PYTHONDONTWRITEBYTECODE"] = "1"
    result = {"scope": "Unchanged original strict verifier only; no collection or native execution.", "command": command}
    with stdout.open("wb") as out, stderr.open("wb") as err:
        try:
            completed = subprocess.run(command, cwd=ROOT, env=environment, stdout=out, stderr=err, timeout=240)
            result.update(status="passed" if completed.returncode == 0 else "failed", returncode=completed.returncode)
        except subprocess.TimeoutExpired:
            result.update(status="failed", returncode=None, reason="Inspection verifier exceeded its separate 240-second processing bound")
    for name, path in (("stdout", stdout), ("stderr", stderr)):
        size = path.stat().st_size
        if size <= 256 << 10:
            raw = read_bounded(path, 256 << 10)
            result[name] = {**identity(raw), "text": raw.decode("utf-8", errors="replace")}
        else:
            result[name] = {"bytes": size, "text_omitted": "Original verifier stream retained in inspection artifact; exceeds 256KiB portable-text bound"}
    return result

def collector_excerpts(raw):
    """Bounded exact original line bytes; not an invented runtime or causal observation."""
    markers = (b"HG_MODERN_TERMINAL_", b"HG_RAIL_", b"HG_NATIVE_",
               b"HUNTERS_GATES_CITY_WATCHDOG_FAILED", b"Modern verification:",
               b"Exception", b"Caused by:", b"/ERROR]")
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
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require(original_commit["tree"]["sha"] == SPEC["source_tree"], "Original API tree differs")
    require([p["sha"] for p in helper["parents"]] == [SPEC["source_commit"]], "Inspector is not an exact single-parent child of tested source")
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    job = api("/actions/jobs/" + str(SPEC["job_id"]))
    artifact = api("/actions/artifacts/" + str(SPEC["artifact_id"]))
    require(run["status"] == "completed" and run["head_sha"] == SPEC["source_commit"] and run["event"] == "push"
            and run["run_attempt"] == SPEC["run_attempt"] and run["head_branch"] == SPEC["source_branch"]
            and run["path"] == SPEC["source_workflow"], "Original run identity or terminal state differs")
    require(job["run_id"] == SPEC["run_id"] and job["name"] == SPEC["job_name"] and job["status"] == "completed"
            and job["conclusion"] == SPEC["job_conclusion"], "Original job identity or conclusion differs")
    require("head_sha" not in job or job["head_sha"] == SPEC["source_commit"], "Original job source differs")
    require("run_attempt" not in job or job["run_attempt"] == SPEC["run_attempt"], "Original job attempt differs")
    require(artifact["id"] == SPEC["artifact_id"] and artifact["name"] == SPEC["artifact_name"]
            and artifact["size_in_bytes"] == SPEC["artifact_bytes"] and artifact["digest"] == "sha256:" + SPEC["artifact_sha256"]
            and not artifact["expired"] and artifact["workflow_run"]["id"] == SPEC["run_id"]
            and artifact["workflow_run"]["head_sha"] == SPEC["source_commit"], "Original artifact metadata differs")
    for name, value in (("original-run-api.json", run), ("original-job-api.json", job), ("original-artifact-api.json", artifact)):
        write_json(name, value)
    zip_identity = download_original(WORK / "original.zip")  # Exactly one attempt; no retry loop.
    destination = WORK / "original-members"
    members = inspect_zip(WORK / "original.zip", destination)
    verdict = replay(destination)
    check_originals(destination, members)
    require(source_proof() == source_rows, "Original source changed during replay")
    report_path = destination / "result.json"
    result_summary = {"present": report_path.is_file()}
    if report_path.is_file():
        try:
            raw = read_bounded(report_path, 2_000_000)
            original = decode(raw)
            require(type(original) is dict, "Original result is not an object")
            result_summary.update({key: original.get(key) for key in ("schema", "status", "source_commit", "current_step", "error", "watchdog")})
            result_summary["source_matches"] = original.get("source_commit") == SPEC["source_commit"]
            observations = original.get("native_journey_observations")
            result_summary["native_observation_keys"] = list(observations) if type(observations) is dict else None
        except (ValueError, TypeError):
            result_summary["summary_unavailable"] = "Original result is invalid or exceeds its unchanged strict bound; exact original remains retained."
    summary = {"schema": 1, "kind": "original_modern_journey_artifact_inspection_only",
               "inspection_complete": True, "native_acceptance_granted": False,
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_job_conclusion": job["conclusion"], "original_steps": job.get("steps", []),
               "original_zip": zip_identity, "members": members, "all_member_crcs_checked": True,
               "all_original_member_hashes_unchanged_after_replay": True,
               "source_checkout_clean_before_and_after": True, "canonical_verifiers": source_rows,
               "original_result_summary": result_summary, "unchanged_strict_replay": verdict,
               "scope": ["No JVM, Gradle, native rerun, fixture collection, full original job-log request, release or ref write.",
                         "PNG pixels were checked by the unchanged verifier only if it reached that stage; no manual visual acceptance.",
                         "Full ZIP and PNG bodies remain in the original artifact and are not duplicated into portable output.",
                         "Failed original runtime or replay remains failed; inspector completion cannot qualify the source."]}
    items, selected = [], []
    for original_name, output_name, limit, compress in (
        ("result.json", "original-result.json", 2_000_000, False),
        ("diagnostic-watchdog-modern-smoke.txt", "original-watchdog.txt", 128 << 10, False),
        ("diagnostic-latest.log.txt", "original-collector.log.txt.gz", 8 << 20, True),
    ):
        path = destination / original_name
        if not path.is_file():
            selected.append({"name": original_name, "status": "missing"})
            continue
        if path.stat().st_size > limit:
            selected.append({"name": original_name, "status": "portable_omitted", "reason": "individual_export_bound",
                             "bytes": path.stat().st_size, "limit": limit})
            continue
        raw = read_bounded(path, limit)
        payload = gzip.compress(raw, compresslevel=9, mtime=0) if compress else raw
        require(not compress or gzip.decompress(payload) == raw, "Collector compression is not lossless")
        (OUT / output_name).write_bytes(payload)
        items.append((output_name, payload, raw, "gzip" if compress else "raw"))
        selected.append({"name": original_name, "output": output_name, "original": identity(raw),
                         "payload": identity(payload), "payload_format": "gzip" if compress else "raw",
                         "status": "retained_in_inspection_artifact", "portable_completion_requires_end_marker": True})
        if compress:
            excerpt = write_json("collector-excerpts.derived.json", collector_excerpts(raw))
            require(len(excerpt) <= 256 << 10, "Collector excerpt JSON exceeds bound")
            items.insert(len(items) - 1, ("collector-excerpts.derived.json", excerpt, excerpt, "raw"))
    summary["selected_original_exports"] = selected
    summary["portable_aggregate_payload_limit"] = PORTABLE_TOTAL
    summary_raw = write_json("inspection.json", summary)
    require(len(summary_raw) <= 1 << 20, "Inspection receipt exceeds portable bound")
    items.insert(0, ("inspection.json", summary_raw, summary_raw, "raw"))
    print("HG_RAIL_INSPECTION_SCOPE " + json.dumps(
        {"native_acceptance_granted": False, "original_job": job["conclusion"], "unchanged_strict": verdict["status"],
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
