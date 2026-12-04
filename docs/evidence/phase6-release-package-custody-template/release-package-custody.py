"""Read-only custody of one fixed original release candidate-package ZIP.
No native/JVM/replay/collection/job-log/public-asset request, publication or ref writes.
"""
import base64
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import stat
import sys
import urllib.error
import urllib.parse
import urllib.request

REPO = "anjo7778/Hunters-and-Gates"
API = "https://api.github.com/repos/" + REPO
OUT = Path("release-package-custody").resolve()
WORK = Path(os.environ.get("RUNNER_TEMP", "/tmp")) / "phase6-release-package-custody"
API_CACHE = {}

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

VERSION = re.compile(r"(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?")
PACKAGE_BOUNDS = {"zip_bytes_max": 128 << 20, "member_bytes_max": 32 << 20,
                  "expanded_bytes_max": 512 << 20, "members_max": 1024}
CANONICAL = {".github/workflows/powers.yml": "f66285dab3a0d8aa2d68dff32a2492df31d11fdb",
             "tools/publish_power_release.py": "593ef578c0d444dbd994600b6351d3a2efffde76"}
TERMINAL = {"success", "failure", "cancelled", "timed_out", "skipped", "neutral", "action_required"}
PORTABLE_FILE_MAX = 64 << 10
PORTABLE_TOTAL_MAX = 192 << 10

def validate_package_spec(spec):
    require(spec.get("schema") == 1 and spec.get("ready") is True, "Future release specification is not ready")
    require(spec["repository"] == REPO and spec["canonical_source"] == CANONICAL, "Wrong repository or canonical contract")
    require(os.environ.get("GITHUB_REPOSITORY") == REPO
            and os.environ.get("GITHUB_EVENT_NAME") == "push"
            and os.environ.get("GITHUB_REF") == "refs/heads/" + spec["helper_branch"],
            "Wrong inspection workflow context")
    require(spec["helper_branch"] == "diagnostic/phase6-release-package-custody-20261204", "Wrong helper branch")
    source = spec["source"]
    require(is_sha(source["commit"]) and is_sha(source["tree"]) and is_sha(source["version_blob"])
            and type(source["version"]) is str and VERSION.fullmatch(source["version"]), "Unfilled source identity")
    require(spec["release"]["tag"] == "huntersgates-v" + source["version"]
            and spec["release"]["branch"] == "release/" + spec["release"]["tag"], "Release branch/version mismatch")
    require(spec["run"]["workflow"] == ".github/workflows/powers.yml", "Wrong original workflow")
    require(spec["build_job"]["name"] == "build-and-test"
            and spec["publisher_job"]["name"] == "publish-prerelease", "Wrong original jobs")
    for field in (spec["run"]["id"], spec["run"]["attempt"], spec["build_job"]["id"],
                  spec["publisher_job"]["id"], spec["artifact"]["id"]):
        require(type(field) is int and field > 0, "Unfilled actual numeric identity")
    require(spec["build_job"]["id"] != spec["publisher_job"]["id"], "Build and publisher identities must differ")
    for record in (spec["run"], spec["build_job"], spec["publisher_job"]):
        require(record["conclusion"] in TERMINAL, "Actual terminal conclusion is required")
    artifact = spec["artifact"]
    require(artifact["bounds"] == PACKAGE_BOUNDS and type(artifact["bytes"]) is int
            and 0 < artifact["bytes"] <= PACKAGE_BOUNDS["zip_bytes_max"]
            and is_sha(artifact["sha256"], 64)
            and artifact["name"] == "huntersgates-" + source["commit"], "Unfilled or excessive artifact identity")
    addon = spec["expected_addon"]
    require(addon["filename"] == "huntersgates-" + source["version"] + ".jar"
            and type(addon["bytes"]) is int and 0 < addon["bytes"] <= PACKAGE_BOUNDS["member_bytes_max"]
            and is_sha(addon["sha256"], 64) and is_sha(addon["original_build_outputs_receipt_blob"]),
            "Pin original build-output identity before inspection")

def source_leaf(tree, path):
    current = tree
    parts = safe_relative(path).parts
    for index, part in enumerate(parts):
        data = cached_api("/git/trees/" + current)
        require(data.get("truncated") is False and type(data.get("tree")) is list
                and len(data["tree"]) <= 10000, "Incomplete source tree")
        matches = [item for item in data["tree"] if item.get("path") == part]
        require(len(matches) == 1, "Missing or duplicate source path")
        item = matches[0]
        if index < len(parts) - 1:
            require(item["type"] == "tree" and item["mode"] == "040000", "Source directory type mismatch")
            current = item["sha"]
        else:
            require(item["type"] == "blob" and item["mode"] == "100644" and is_sha(item["sha"]),
                    "Source file type mismatch")
            return item["sha"]

def source_text(blob, maximum):
    value = api("/git/blobs/" + blob, max(4096, maximum * 2))
    require(value.get("sha") == blob and value.get("encoding") == "base64"
            and type(value.get("size")) is int and 0 <= value["size"] <= maximum
            and type(value.get("content")) is str, "Invalid source blob")
    encoded = value["content"].replace("\n", "")
    raw = base64.b64decode(encoded, validate=True)
    require(len(raw) == value["size"] and identity(raw)["git_blob"] == blob, "Source blob bytes differ")
    return raw

def bind_original_package(spec):
    source = spec["source"]
    helper_sha = os.environ.get("GITHUB_SHA", "")
    require(is_sha(helper_sha), "Missing helper commit")
    helper = api("/git/commits/" + helper_sha)
    require(helper.get("sha") == helper_sha and [p["sha"] for p in helper["parents"]] == [source["commit"]],
            "Helper must have the exact release source as its sole parent")
    commit = api("/git/commits/" + source["commit"])
    require(commit.get("sha") == source["commit"] and commit["tree"]["sha"] == source["tree"],
            "Original source tree differs")
    for path, expected in CANONICAL.items():
        require(source_leaf(source["tree"], path) == expected, "Original canonical source changed: " + path)
    require(source_leaf(source["tree"], "addon/gradle.properties") == source["version_blob"],
            "Version source path differs")
    properties = source_text(source["version_blob"], 64 << 10).decode("utf-8")
    versions = re.findall(r"^mod_version=(\S+)\s*$", properties, re.M)
    require(versions == [source["version"]], "Original source version differs")
    run = api("/actions/runs/" + str(spec["run"]["id"]))
    require(run.get("id") == spec["run"]["id"] and run.get("run_attempt") == spec["run"]["attempt"]
            and run.get("event") == "push" and run.get("head_sha") == source["commit"]
            and run.get("head_branch") == spec["release"]["branch"]
            and run.get("path") == spec["run"]["workflow"]
            and run.get("status") == "completed" and run.get("conclusion") == spec["run"]["conclusion"],
            "Original terminal release run differs")
    jobs = api("/actions/runs/" + str(spec["run"]["id"]) + "/attempts/" +
               str(spec["run"]["attempt"]) + "/jobs?per_page=100")
    require(type(jobs.get("jobs")) is list and jobs.get("total_count") == len(jobs["jobs"])
            and 0 < len(jobs["jobs"]) <= 100, "Incomplete original job list")
    selected = {}
    for key in ("build_job", "publisher_job"):
        fixed = spec[key]
        matches = [job for job in jobs["jobs"] if job.get("id") == fixed["id"]]
        require(len(matches) == 1, "Original job identity absent")
        job = matches[0]
        require(job.get("run_id") == spec["run"]["id"] and job.get("run_attempt") == spec["run"]["attempt"]
                and job.get("head_sha") == source["commit"] and job.get("name") == fixed["name"]
                and job.get("status") == "completed" and job.get("conclusion") == fixed["conclusion"],
                "Original terminal job differs")
        selected[key] = job
    artifact = api("/actions/artifacts/" + str(spec["artifact"]["id"]))
    fixed = spec["artifact"]
    require(artifact.get("id") == fixed["id"] and artifact.get("name") == fixed["name"]
            and artifact.get("size_in_bytes") == fixed["bytes"]
            and artifact.get("digest") == "sha256:" + fixed["sha256"]
            and artifact.get("expired") is False
            and artifact["workflow_run"]["id"] == spec["run"]["id"]
            and artifact["workflow_run"]["head_sha"] == source["commit"], "Original package artifact differs")
    metadata = {"source": commit, "helper": helper, "run": run, "jobs": selected, "artifact": artifact}
    metadata_id = save_json(OUT / "original-api-bindings.json", metadata)
    return {"helper_commit": helper_sha, "source": source, "release": spec["release"],
            "run_id": spec["run"]["id"], "run_attempt": spec["run"]["attempt"],
            "build_job_id": spec["build_job"]["id"], "publisher_job_id": spec["publisher_job"]["id"],
            "original_conclusions": {k: spec[k]["conclusion"] for k in ("run", "build_job", "publisher_job")},
            "artifact_id": fixed["id"], "artifact_name": fixed["name"], "metadata": metadata_id,
            "canonical_source": CANONICAL, "version_source_blob": source["version_blob"]}

def package_file_checks(spec, original, rows, portable):
    addon = spec["expected_addon"]
    expected = {addon["filename"], "SHA256SUMS", "release.json"}
    require(len(rows) == 3 and {row["name"] for row in rows} == expected
            and not any(row["directory"] for row in rows), "Original package must contain exactly its three canonical files")
    manifest = {row["name"]: row for row in rows}
    for name, bound in (("release.json", 64 << 10), ("SHA256SUMS", 4 << 10)):
        raw = read_bounded(owned_path(original, name), bound)
        require(identity(raw) == {key: manifest[name][key] for key in ("bytes", "sha256", "git_blob")},
                "Selected original changed")
        target = OUT / "selected-originals" / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(raw)
        portable.append(("original/" + name, "original", target))
    record = decode(read_bounded(original / "release.json", 64 << 10))
    require(type(record) is dict and type(record.get("schema")) is int and record.get("schema") == 1
            and record.get("repository") == REPO and record.get("source_sha") == spec["source"]["commit"]
            and record.get("version") == spec["source"]["version"] and record.get("tag") == spec["release"]["tag"]
            and record.get("filename") == addon["filename"] and type(record.get("size")) is int
            and record.get("size") == addon["bytes"] and record.get("sha256") == addon["sha256"],
            "Original build receipt differs from frozen source/build outputs")
    jar = file_identity(original / addon["filename"], PACKAGE_BOUNDS["member_bytes_max"])
    require(jar["bytes"] == addon["bytes"] and jar["sha256"] == addon["sha256"],
            "Original JAR differs from frozen build outputs")
    require(read_bounded(original / "SHA256SUMS", 4 << 10) ==
            (addon["sha256"] + "  " + addon["filename"] + "\n").encode("ascii"), "Original checksum bytes differ")
    return {"exact_three_file_layout": True, "jar": jar,
            "release_json": {k: manifest["release.json"][k] for k in ("bytes", "sha256", "git_blob")},
            "checksums": {k: manifest["SHA256SUMS"][k] for k in ("bytes", "sha256", "git_blob")},
            "independent_build_outputs": addon,
            "scope": "Source/receipt/checksum/JAR byte correspondence only. No JAR class/provider/native replay or public-asset comparison."}

def emit_package_portable(spec, receipt, receipt_id, portable):
    total = 0
    emitted, omitted = [], []
    context = {"source_commit": spec.get("source", {}).get("commit"),
               "helper_commit": os.environ.get("GITHUB_SHA"),
               "original_run_id": spec.get("run", {}).get("id"),
               "original_run_attempt": spec.get("run", {}).get("attempt"),
               "original_artifact_id": spec.get("artifact", {}).get("id")}
    for name, kind, path in portable:
        size = path.stat().st_size
        if size > PORTABLE_FILE_MAX or total + size > PORTABLE_TOTAL_MAX:
            item = {"path": name, "kind": kind, "bytes": size, "reason": "portable_byte_bound", **context}
            print("HG_PHASE6_RELEASE_PACKAGE_OMITTED " + json.dumps(item, separators=(",", ":")))
            omitted.append(name)
            continue
        raw = read_bounded(path, PORTABLE_FILE_MAX)
        require(len(raw) == size, "Portable file changed while reading")
        encoded = base64.b64encode(raw).decode("ascii")
        chunks = [encoded[offset:offset + 768] for offset in range(0, len(encoded), 768)]
        record = {"path": name, "kind": kind, **identity(raw), "base64_bytes": len(encoded),
                  "chunk_count": len(chunks), **context}
        print("HG_PHASE6_RELEASE_PACKAGE_FILE " + json.dumps(record, separators=(",", ":")))
        for index, chunk in enumerate(chunks):
            print("HG_PHASE6_RELEASE_PACKAGE_BASE64 " + json.dumps(
                {"path": name, "index": index, "total": len(chunks), "data": chunk}, separators=(",", ":")))
        total += len(raw)
        emitted.append(name)
    print("HG_PHASE6_RELEASE_PACKAGE_COMPLETE " + json.dumps({
        "status": receipt["status"], **context, "receipt": receipt_id,
        "emitted_paths": emitted, "omitted_paths": omitted, "portable_original_bytes": total,
        "native_acceptance": False, "publication_acceptance": False, "activation_acceptance": False},
        separators=(",", ":")))

def inspect_release_package(spec):
    OUT.mkdir(parents=True, exist_ok=True)
    WORK.mkdir(parents=True, exist_ok=True)
    save_json(OUT / "fixed-spec.json", spec)
    original = WORK / "original-members"
    zip_path = OUT / "original.zip"
    rows, zip_id, portable = None, None, []
    receipt = {"schema": 1, "status": "inspection_failed", "inspection_complete": False,
               "source": spec.get("source"), "run": spec.get("run"),
               "artifact": spec.get("artifact"), "original_zip_relative_path": "original.zip",
               "download_attempts": 0, "original_zip_verified": False,
               "native_acceptance": False, "publication_acceptance": False, "activation_acceptance": False,
               "scope": "Fixed original release package custody only; no native/JVM/replay/log/public-asset request or write authority.",
               "runtime_execution": "No canonical package/publish/verify_bundle or other native verifier is invoked."}
    try:
        validate_package_spec(spec)
        receipt["binding"] = bind_original_package(spec)
        receipt["download_attempts"] = 1
        zip_id = download_original(spec["artifact"], zip_path)
        receipt.update(original_zip=zip_id, original_zip_verified=True)
        rows = inspect_zip(zip_path, original, PACKAGE_BOUNDS)
        receipt["members_manifest"] = save_json(OUT / "all-original-members.json", {
            "schema": 1, "original_zip": zip_id, "members": rows, "all_crc_checks_complete": True})
        receipt["member_count"] = len(rows)
        receipt["all_member_crcs_and_hashes_checked"] = True
        receipt["file_checks"] = package_file_checks(spec, original, rows, portable)
        receipt.update(status="inspection_complete", inspection_complete=True)
    except Exception as error:
        receipt["error"] = {"type": type(error).__name__, "message": str(error)[:2000]}
    finally:
        if rows is not None:
            try:
                check_originals(original, rows, PACKAGE_BOUNDS)
                receipt["all_original_members_unchanged_after_read"] = True
            except Exception as error:
                receipt.update(status="inspection_failed", inspection_complete=False,
                               post_read_error={"type": type(error).__name__, "message": str(error)[:2000]})
        if zip_path.exists():
            try:
                current = file_identity(zip_path, PACKAGE_BOUNDS["zip_bytes_max"])
                receipt["retained_zip_bytes"] = current
                if zip_id is not None:
                    require(current == zip_id, "Original ZIP changed after inspection")
                    receipt["original_zip_unchanged_after_read"] = True
                else:
                    receipt["retained_zip_scope"] = "Incomplete/unverified transfer bytes, not an accepted original ZIP"
            except Exception as error:
                receipt.update(status="inspection_failed", inspection_complete=False,
                               retained_zip_error={"type": type(error).__name__, "message": str(error)[:2000]})
        receipt_path = OUT / "custody-receipt.json"
        receipt_id = save_json(receipt_path, receipt)
        portable.append(("derived/custody-receipt.json", "derived", receipt_path))
        emit_package_portable(spec, receipt, receipt_id, portable)
    return receipt["inspection_complete"]

SPEC = decode(r'''{
  "schema": 1,
  "ready": false,
  "repository": "anjo7778/Hunters-and-Gates",
  "helper_branch": "diagnostic/phase6-release-package-custody-20261204",
  "source": {
    "commit": null,
    "tree": null,
    "version": null,
    "version_blob": null
  },
  "release": {
    "branch": null,
    "tag": null
  },
  "run": {
    "id": null,
    "attempt": null,
    "conclusion": null,
    "workflow": ".github/workflows/powers.yml"
  },
  "build_job": {
    "id": null,
    "name": "build-and-test",
    "conclusion": null
  },
  "publisher_job": {
    "id": null,
    "name": "publish-prerelease",
    "conclusion": null
  },
  "artifact": {
    "id": null,
    "name": null,
    "bytes": null,
    "sha256": null,
    "bounds": {
      "zip_bytes_max": 134217728,
      "member_bytes_max": 33554432,
      "expanded_bytes_max": 536870912,
      "members_max": 1024
    }
  },
  "expected_addon": {
    "filename": null,
    "bytes": null,
    "sha256": null,
    "original_build_outputs_receipt_blob": null
  },
  "canonical_source": {
    ".github/workflows/powers.yml": "f66285dab3a0d8aa2d68dff32a2492df31d11fdb",
    "tools/publish_power_release.py": "593ef578c0d444dbd994600b6351d3a2efffde76"
  },
  "scope": "One future release-push candidate-package original ZIP only. Custody/source/file cross-checks, not native replay, publication, activation, or public-JAR equality."
}
''')
if __name__ == "__main__":
    sys.exit(0 if inspect_release_package(SPEC) else 1)
