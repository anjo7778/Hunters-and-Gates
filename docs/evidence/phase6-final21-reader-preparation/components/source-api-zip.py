"""Read-only inspection of fixed original Phase6 source-qualification evidence.
No native/JVM work, collection, Actions log download, publication or ref writes.
"""
import base64
import gzip
import hashlib
import importlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import stat
import subprocess
import sys
import time
import traceback
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET

REPO = "anjo7778/Hunters-and-Gates"
API = "https://api.github.com/repos/" + REPO
OUT = Path("final21-original-inspection").resolve()
WORK = Path(os.environ.get("RUNNER_TEMP", "/tmp")) / "phase6-final21-original-inspection"
ROOTS = {"head": Path("tested-head").resolve(), "merge": Path("tested-merge").resolve()}
HARD = {"zip_bytes_max": 512 << 20, "member_bytes_max": 128 << 20,
        "expanded_bytes_max": 4 << 30, "members_max": 8192}
TOTAL_ZIP_MAX = 2 << 30
PORTABLE_MAX = 4 << 20
API_CACHE = {}
EXPORTS = []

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

def decode(raw):
    def invalid(_):
        raise InspectionError("Nonfinite JSON constant")
    return json.loads(raw, object_pairs_hook=unique, parse_constant=invalid)

def identity(raw):
    return {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(raw)).encode() + b"\0" + raw).hexdigest()}

def safe_relative(name):
    require(type(name) is str and 0 < len(name) <= 1024, "Invalid relative path")
    p = PurePosixPath(name)
    require(p.parts and not p.is_absolute() and ".." not in p.parts and "\\" not in name and ":" not in name
            and not any(ord(c) < 32 or ord(c) == 127 for c in name)
            and p.as_posix() == (name[:-1] if name.endswith("/") else name), "Unsafe relative path")
    return p

def owned_path(root, name):
    rel = safe_relative(name)
    path = root / rel
    require(path.resolve().is_relative_to(root.resolve()), "Path escaped its fixed root")
    for ancestor in (path, *path.parents):
        if ancestor == root.parent:
            break
        require(not ancestor.is_symlink(), "Linked input path")
    return path

def read_bounded(path, limit):
    require(path.is_file() and not path.is_symlink(), "Missing or linked inspection input")
    with path.open("rb") as stream:
        raw = stream.read(limit + 1)
    require(len(raw) <= limit, "Inspection input exceeds explicit byte bound")
    return raw

def file_identity(path, limit):
    require(path.is_file() and not path.is_symlink(), "Missing or linked original file")
    size = path.stat().st_size
    require(0 <= size <= limit, "Original file exceeds custody bound")
    sha = hashlib.sha256()
    blob = hashlib.sha1(b"blob " + str(size).encode() + b"\0")
    count = 0
    with path.open("rb") as stream:
        for part in iter(lambda: stream.read(1 << 20), b""):
            count += len(part)
            require(count <= size, "Original grew while hashing")
            sha.update(part)
            blob.update(part)
    require(count == size, "Original size changed while hashing")
    return {"bytes": count, "sha256": sha.hexdigest(), "git_blob": blob.hexdigest()}

def save_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = (json.dumps(value, indent=2, allow_nan=False) + "\n").encode()
    path.write_bytes(raw)
    return identity(raw)

def git(root, *args):
    return subprocess.check_output(["git", *args], cwd=root,
        env={**os.environ, "GIT_NO_LAZY_FETCH": "1"}, timeout=60).decode().strip()

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, message, headers, newurl):
        return None

OPENER = urllib.request.build_opener(NoRedirect())

def api(path, limit=4 << 20):
    require(path.startswith("/") and "://" not in path and "/logs" not in path, "Forbidden API path")
    request = urllib.request.Request(API + path, headers={
        "Authorization": "Bearer " + os.environ["GH_TOKEN"],
        "Accept": "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "phase6-fixed-final21-original-reader"})
    with OPENER.open(request, timeout=60) as response:
        raw = response.read(limit + 1)
    require(len(raw) <= limit, "API JSON exceeds bound")
    return decode(raw)

def cached_api(path):
    if path not in API_CACHE:
        API_CACHE[path] = api(path)
    return API_CACHE[path]

def is_sha(value, length=40):
    return type(value) is str and re.fullmatch("[0-9a-f]{" + str(length) + "}", value) is not None

def validate_spec(spec):
    require(type(spec.get("schema")) is int and spec["schema"] == 1 and spec.get("ready") is True,
            "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(spec.get("repository") == REPO and spec.get("pull_request") == 206, "Wrong fixed repository or PR")
    require(spec.get("require_merge_tree_equals_head") is True and is_sha(spec.get("case_inventory_review_blob")),
            "Missing reviewed final-source inventory boundary")
    require(spec.get("head_branch") == "integration/phase6-native-closeout-20261204"
            and spec.get("base_branch") == "main", "Wrong PR branch contract")
    for role in ("head", "merge", "base"):
        require(type(spec.get("source", {}).get(role)) is dict, "Missing actual source role")
        require(all(is_sha(spec["source"][role].get(k)) for k in ("commit", "tree")), "Missing actual source identity")
    require(spec.get("helper_branch") == "diagnostic/phase6-final21-evidence-reader-20261204",
            "Wrong isolated reader branch")
    require(os.environ.get("GITHUB_EVENT_NAME") == "push"
            and os.environ.get("GITHUB_REF") == "refs/heads/" + spec["helper_branch"], "Wrong helper event/ref")
    lanes = spec.get("lanes")
    require(type(lanes) is list and len(lanes) == 21 and {x.get("key") for x in lanes} == set(LANES),
            "Exactly21 distinct frozen leaves are required")
    seen_jobs, seen_artifacts = set(), set()
    total_zip = 0
    for lane in lanes:
        key = lane["key"]
        definition = LANES[key]
        for field in ("run_id", "run_attempt", "job_id"):
            require(type(lane.get(field)) is int and lane[field] > 0, "Missing actual lane ID")
        require(lane["job_id"] not in seen_jobs, "Duplicate original job")
        seen_jobs.add(lane["job_id"])
        require(lane.get("job_conclusion") in ("success", "failure", "cancelled", "timed_out", "skipped",
                                             "neutral", "action_required", "stale"), "Unfrozen terminal conclusion")
        require(type(lane.get("artifacts")) is list
                and len(lane["artifacts"]) == len(definition["artifact_names"]), "Wrong artifact slots")
        for index, artifact in enumerate(lane["artifacts"]):
            require(artifact.get("role") == ("evidence" if index == 0 else "candidate-package"), "Wrong artifact role")
            require(artifact.get("state") in ("present", "absent"), "Unfilled artifact state")
            bounds = artifact.get("bounds", {})
            require(set(bounds) == set(HARD), "Missing explicit archive custody bounds")
            for name, hard in HARD.items():
                require(type(bounds[name]) is int and 0 < bounds[name] <= hard, "Archive bound exceeds hard ceiling")
            if artifact["state"] == "present":
                require(type(artifact.get("id")) is int and artifact["id"] > 0
                        and artifact["id"] not in seen_artifacts, "Missing or repeated artifact ID")
                seen_artifacts.add(artifact["id"])
                require(type(artifact.get("bytes")) is int and 0 < artifact["bytes"] <= bounds["zip_bytes_max"],
                        "Original ZIP exceeds reviewed custody bound")
                require(is_sha(artifact.get("sha256"), 64), "Missing original artifact digest")
                total_zip += artifact["bytes"]
            else:
                require(lane["job_conclusion"] != "success", "Successful carrier cannot omit its required artifact")
            require(type(artifact.get("name")) is str and len(artifact["name"]) <= 200, "Missing exact artifact name")
        log = lane.get("original_log", {})
        require(log.get("state") in ("present", "not_requested", "retrieval_failed"), "Unfilled original-log custody")
        if not definition["artifact_names"]:
            require(log["state"] != "not_requested", "Log-only lane needs its sole retrieval outcome")
        if log["state"] == "present":
            require(is_sha(log.get("git_blob")) and is_sha(log.get("sha256"), 64)
                    and type(log.get("bytes")) is int and 0 < log["bytes"] <= 16 << 20
                    and is_sha(log.get("retrieval_receipt_blob")), "Missing preserved original-log identity")
        if log["state"] == "retrieval_failed":
            require(is_sha(log.get("retrieval_receipt_blob")), "Missing original log-failure receipt")
        require(lane.get("portable_png_members") == definition["png_candidates"], "Unreviewed PNG selection")
    require(total_zip <= TOTAL_ZIP_MAX, "Aggregate original ZIP budget exceeded")
    require(spec.get("limits") == LIMITS, "Inspector processing/export limits changed without source review")

def source_proof(spec):
    head, merge, base = (spec["source"][x] for x in ("head", "merge", "base"))
    commits = {role: api("/git/commits/" + value["commit"]) for role, value in spec["source"].items()}
    for role, commit in commits.items():
        require(commit.get("sha") == spec["source"][role]["commit"]
                and commit["tree"]["sha"] == spec["source"][role]["tree"], "Actual source API tree differs")
    require([x["sha"] for x in commits["merge"]["parents"]] == [base["commit"], head["commit"]],
            "Test merge ordered parents differ")
    require(merge["tree"] == head["tree"], "Actual tested merge and reviewed head trees differ")
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require([x["sha"] for x in helper["parents"]] == [head["commit"]], "Reader is not a sole child of frozen PR head")
    rows = {}
    for role, root in ROOTS.items():
        require(git(root, "rev-parse", "HEAD") == spec["source"][role]["commit"]
                and git(root, "rev-parse", "HEAD^{tree}") == spec["source"][role]["tree"], "Checkout source/tree differs")
        require(git(root, "status", "--porcelain", "--untracked-files=all") == "", "Original source checkout not clean")
        entries = []
        for path, expected in CANONICAL.items():
            raw = read_bounded(owned_path(root, path), 2 << 20)
            found = identity(raw)
            require(found["git_blob"] == expected and git(root, "rev-parse", "HEAD:" + path) == expected,
                    "Canonical original verifier/import/workflow bytes changed")
            entries.append({"path": path, **found})
        rows[role] = entries
    return {"immutable_commits": commits, "checkout_files": rows, "helper_parent": head["commit"],
            "base_checkout_performed": False, "base_scope": "Immutable Git identity only; original delivery logs retain actual two-checkout execution."}

def original_metadata(spec, lane):
    definition = LANES[lane["key"]]
    run = cached_api("/actions/runs/" + str(lane["run_id"]) + "/attempts/" + str(lane["run_attempt"]))
    job = api("/actions/jobs/" + str(lane["job_id"]))
    head = spec["source"]["head"]["commit"]
    require(run["id"] == lane["run_id"] and run["status"] == "completed" and run["event"] == "pull_request"
            and run["head_sha"] == head and run["head_branch"] == spec["head_branch"]
            and run["run_attempt"] == lane["run_attempt"] and run["path"] == definition["workflow"],
            "Original attempt/event/workflow/head identity differs")
    require(job["id"] == lane["job_id"] and job["run_id"] == lane["run_id"] and job["name"] == definition["job"]
            and job["status"] == "completed" and job["conclusion"] == lane["job_conclusion"],
            "Original job identity/conclusion differs")
    require("head_sha" not in job or job["head_sha"] == head, "Original job API head differs")
    require("run_attempt" not in job or job["run_attempt"] == lane["run_attempt"], "Original job attempt differs")
    for pr in run.get("pull_requests", []):
        require(pr.get("number") == spec["pull_request"], "Unexpected original PR event")
        if pr.get("head", {}).get("sha"):
            require(pr["head"]["sha"] == head, "Original PR event head differs")
        if pr.get("base", {}).get("sha"):
            require(pr["base"]["sha"] == spec["source"]["base"]["commit"], "Original PR event base differs")
    role = definition["role"]
    executed = spec["source"]["head" if role in ("head", "head_and_base") else "merge"]["commit"] if role != "no_checkout" else None
    return run, job, executed

def artifact_metadata(spec, lane, artifact, index, executed):
    name = LANES[lane["key"]]["artifact_names"][index].format(source=executed, run=lane["run_id"])
    require(artifact["name"] == name, "Artifact name does not match canonical lane and actual executed source")
    if artifact["state"] == "absent":
        all_items = api("/actions/runs/" + str(lane["run_id"]) + "/artifacts?per_page=100")
        require(all_items["total_count"] <= 100
                and not any(a["name"] == name and not a.get("expired") for a in all_items["artifacts"]),
                "Claimed absent artifact is available or listing incomplete")
        return None
    found = api("/actions/artifacts/" + str(artifact["id"]))
    require(found["id"] == artifact["id"] and found["name"] == name
            and found["size_in_bytes"] == artifact["bytes"]
            and found["digest"] == "sha256:" + artifact["sha256"] and not found["expired"]
            and found["workflow_run"]["id"] == lane["run_id"]
            and found["workflow_run"]["head_sha"] == spec["source"]["head"]["commit"],
            "Original artifact API identity differs")
    return found

def download_original(artifact, target):
    request = urllib.request.Request(API + "/actions/artifacts/" + str(artifact["id"]) + "/zip",
        headers={"Authorization": "Bearer " + os.environ["GH_TOKEN"], "Accept": "application/vnd.github+json",
                 "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "phase6-fixed-final21-original-reader"})
    try:
        response = OPENER.open(request, timeout=60)
    except urllib.error.HTTPError as error:
        require(error.code == 302, "Artifact API did not return the expected redirect")
        location = error.headers.get("Location", "")
        parsed = urllib.parse.urlsplit(location)
        require(parsed.scheme == "https" and parsed.hostname and not parsed.username and not parsed.password
                and parsed.port in (None, 443)
                and parsed.hostname.endswith((".blob.core.windows.net", ".amazonaws.com", ".githubusercontent.com")),
                "Unsafe artifact storage redirect")
        response = OPENER.open(urllib.request.Request(location,
            headers={"User-Agent": "phase6-fixed-final21-original-reader"}), timeout=60)
    else:
        response.close()
        raise InspectionError("Artifact API unexpectedly returned a non-redirect response")
    target.parent.mkdir(parents=True, exist_ok=True)
    count = 0
    with response, target.open("xb") as output:
        while True:
            part = response.read(min(1 << 20, artifact["bytes"] + 1 - count))
            if not part:
                break
            count += len(part)
            require(count <= artifact["bytes"], "Original ZIP exceeds exact API size")
            output.write(part)
    found = file_identity(target, artifact["bounds"]["zip_bytes_max"])
    require(count == artifact["bytes"] and found["sha256"] == artifact["sha256"], "Original ZIP size/digest differs")
    return found

def inspect_zip(path, destination, bounds):
    import zipfile
    destination.mkdir()
    names, rows, expanded = set(), [], 0
    with zipfile.ZipFile(path) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= bounds["members_max"], "Original ZIP member count exceeds custody bound")
        for item in entries:
            name = item.filename
            safe_relative(name)
            require(item.orig_filename == name, "Original ZIP name was normalized")
            key = name.rstrip("/").casefold()
            mode = stat.S_IFMT(item.external_attr >> 16)
            require(key not in names and not item.flag_bits & 1 and mode in (0, stat.S_IFREG, stat.S_IFDIR),
                    "Duplicate, encrypted or nonregular ZIP member")
            require(item.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED), "Unsupported ZIP method")
            names.add(key)
            require(0 <= item.file_size <= bounds["member_bytes_max"], "Original member exceeds custody bound")
            expanded += item.file_size
            require(expanded <= bounds["expanded_bytes_max"], "Expanded ZIP exceeds custody bound")
            target = owned_path(destination, name)
            if item.is_dir():
                with archive.open(item) as stream:
                    raw = stream.read(1)
                require(not raw and item.file_size == 0 and item.CRC == 0, "Nonempty ZIP directory")
                target.mkdir(parents=True, exist_ok=True)
                found = identity(b"")
            else:
                require(mode != stat.S_IFDIR, "ZIP directory type/name mismatch")
                target.parent.mkdir(parents=True, exist_ok=True)
                count = 0
                with archive.open(item) as stream, target.open("xb") as output:
                    for part in iter(lambda: stream.read(1 << 20), b""):
                        count += len(part)
                        require(count <= item.file_size, "Original member expanded beyond declared size")
                        output.write(part)
                require(count == item.file_size, "Original member length differs")
                found = file_identity(target, bounds["member_bytes_max"])
            rows.append({"name": name, "directory": item.is_dir(), "crc32": f"{item.CRC:08x}", **found})
    return rows

def check_originals(destination, rows, bounds):
    expected = {row["name"] for row in rows if not row["directory"]}
    found_names = {str(path.relative_to(destination)).replace(os.sep, "/") for path in destination.rglob("*") if path.is_file()}
    require(found_names == expected, "Replay added or removed original members")
    for row in rows:
        if not row["directory"]:
            require(file_identity(owned_path(destination, row["name"]), bounds["member_bytes_max"])
                    == {k: row[k] for k in ("bytes", "sha256", "git_blob")}, "Original member changed during replay")
