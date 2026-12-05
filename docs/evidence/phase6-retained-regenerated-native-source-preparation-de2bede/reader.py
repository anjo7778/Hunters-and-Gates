"""Recover fixed contemporary regenerated source members from one exact retained copy; no rerun or historical identity claim."""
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
OUT = Path("regenerated-native-source-originals").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-regenerated-native-source-originals"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    ".github/workflows/phase6-pinned-io-mismatch-inspection.yml": "7e0088ca3ba13c73b84fecb812314fd60ad28eb6",
    ".github/workflows/phase6-pinned-io-default-source.yml": "56e1f0e9087a50cc095be2a2b60fb6933491bf0c",
    "addon/build.gradle": "e4172ae4e3eb149f5d0996e7318ea86e73e56ac3",
    "addon/settings.gradle": "76ec4f65d627eb1c8282dca33231c1dd2af9da59",
    "addon/gradle.properties": "6976dfa0395136bdf427d82218bd52f2bd5a7397"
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
    "source_commit": "de2bede323f6090b90e2ad4f02c268751f98c4c7",
    "source_tree": "ad099a2e13072e83d6ca954115b0d6f146b97948",
    "source_parent": "0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b",
    "source_role": "push_head",
    "source_event": "push",
    "source_branch": "diagnostic/phase6-pinned-io-mismatch-inspection-20261205",
    "source_workflow": ".github/workflows/phase6-pinned-io-mismatch-inspection.yml",
    "source_workflow_git_blob": "7e0088ca3ba13c73b84fecb812314fd60ad28eb6",
    "run_id": 47469307909,
    "run_attempt": 1,
    "run_conclusion": "success",
    "job_id": 145513752878,
    "job_name": "inspect-retained-source-mismatch",
    "job_conclusion": "success",
    "artifact_id": 15911565129,
    "artifact_name": "phase6-original-io-source-mismatch-47469307909",
    "artifact_bytes": 17198684,
    "artifact_sha256": "5cde0638460e8dad10206cc34bd919c3d1a798e412f62745d9cfc13a95cea2f2",
    "helper_branch": "diagnostic/phase6-retained-regenerated-native-source-20261205",
    "helper_parent": "de2bede323f6090b90e2ad4f02c268751f98c4c7",
    "tested_source_commit": "d285f20293a1d60d08a8604749ab5467f4c59d6c",
    "expected_receipt": {
        "path": "inspection.json",
        "bytes": 84167,
        "sha256": "e42a97f672f94251a47dbce8ce386e856996cac4131c64193de2132e5d761c4e",
        "git_blob": "e023125164420058566ebd41366d42b4ca0fa85e"
    },
    "expected_inner_archive": {
        "path": "inputs/sourcesWithNeoForge.zip",
        "bytes": 9400903,
        "sha256": "7cb48653ca94f9d43eda6f8b3b56d0503815cd07b76a5405f91297fa73f7bfd3",
        "git_blob": "7a8e9ac90cd3ed7335307636c037d7558d681897"
    },
    "expected_manifest": {
        "path": "source-archive-member-manifest.json",
        "bytes": 5722764,
        "sha256": "c77416cba17d02f18fdf237d2b41f46142d10e77ec9959dcc45cf57643689593",
        "git_blob": "dfbea8e01ab274b703d11f66bc8b1e9ddfc5861c",
        "members": 7342,
        "expanded_bytes": 34038415
    },
    "expected_previous_outer_zip": {
        "path": "original.zip",
        "bytes": 8193620,
        "sha256": "3621b57c47eddbc939e0a8f06f2378289ff36efb215fb769910155b6d09a0846",
        "git_blob": "b5efbee985c15d16cf15608e718c98cfb351658e"
    },
    "metadata_binding": "bc84fd693c8bd6cd4eaab06430db9d379fd1d4f9",
    "original_actions_log": {
        "git_blob": "f91e48565d5d710b8c7ff3f09fff8863843148a2",
        "bytes": 1022078,
        "sha256": "a1fe575058bc147b8c90590999c810d9c67691bf66b869d3d87bf07b9db0c4db",
        "custody": "6dbd31e925a527b373ebaeb7ed360ec2693f5ea4",
        "scope": "Already consumed and saved by root. This inspector never requests any Actions log or reruns materialization."
    },
    "event_head": "de2bede323f6090b90e2ad4f02c268751f98c4c7",
    "previous_acquisition": {
        "artifact_id": 15908906435,
        "consumed_receipt": "aff4d9037fcc77f4e9b210a0a14aa7a77a114f2f",
        "reacquisition_forbidden": True,
        "source_commit": "0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b",
        "source_tree": "f670de1f88f900518b0d65a13be515740d223340",
        "source_parent": "d285f20293a1d60d08a8604749ab5467f4c59d6c",
        "inspection_kind": "retained_mismatching_source_archive_comparison"
    },
    "historical_archive": {
        "filename": "sourcesWithNeoForge.zip",
        "historical_cache_filename": "sourcesWithNeoForge_c27764b7a30f2bf728484099f782a0465b572a3f_output.zip",
        "bytes": 9400903,
        "sha256": "cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3"
    },
    "historical_archive_recovered": False,
    "historical_member_identity_claimed": False,
    "source_generation": {
        "neoforge": "21.1.259",
        "moddev": "2.0.149",
        "scope": "Current regenerated source bytes from the exact retained pinned pipeline archive; not historical member identity or installed runtime bytecode identity."
    },
    "requested_source_members": [
        "net/minecraft/world/entity/item/ItemEntity.java",
        "net/minecraft/world/entity/player/Player.java",
        "net/minecraft/world/entity/Entity.java",
        "net/minecraft/server/network/ServerGamePacketListenerImpl.java",
        "net/minecraft/Util.java",
        "net/minecraft/util/thread/ProcessorHandle.java",
        "net/minecraft/world/level/chunk/storage/ChunkStorage.java",
        "net/minecraft/world/level/chunk/storage/RegionFileStorage.java",
        "net/minecraft/world/level/chunk/storage/RegionFile.java",
        "net/minecraft/server/level/WorldGenRegion.java",
        "net/minecraft/world/level/levelgen/blending/Blender.java",
        "net/minecraft/world/level/Level.java"
    ],
    "limits": {
        "inner_archive": 16777216,
        "inner_member": 2097152,
        "inner_expanded": 268435456,
        "inner_members": 32768,
        "manifest": 8388608,
        "selected_source_total": 2097152,
        "source_path_chars": 512
    },
    "scope": "Read only the exact new retained artifact and its unchanged current regenerated source archive. Reconstruct and byte-compare the complete prior member manifest before exporting the 12 fixed complete members. Neither the historical cc2300 archive nor historical identity of these members is recovered or inferred."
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

def inspect_regenerated_archive(path, outer_members, retained_manifest_raw):
    rows, names, selected_bytes = [], set(), {}
    limits = SPEC["limits"]
    with zipfile.ZipFile(path) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= limits["inner_members"], "Inner source member count exceeds bound")
        require(all(0 <= item.file_size <= limits["inner_member"] for item in entries),
                "Inner member exceeds bound before reads")
        declared = sum(item.file_size for item in entries)
        require(0 <= declared <= limits["inner_expanded"]
                and sum(row["bytes"] for row in outer_members) + declared <= MAX_TOTAL,
                "Combined outer and inner expansion exceeds bound before inner reads")
        requested = set(SPEC["requested_source_members"])
        for item in entries:
            name, relative = item.filename, PurePosixPath(item.filename)
            mode = stat.S_IFMT(item.external_attr >> 16)
            require(name and len(name) <= limits["source_path_chars"] and item.orig_filename == name
                    and not relative.is_absolute() and ".." not in relative.parts
                    and "\\" not in name and ":" not in name
                    and not any(ord(c) < 32 or ord(c) == 127 for c in name)
                    and relative.as_posix() == (name[:-1] if name.endswith("/") else name),
                    "Unsafe inner source ZIP member")
            require(name.casefold() not in names and not item.flag_bits & 1
                    and mode in (0, stat.S_IFREG, stat.S_IFDIR)
                    and (item.is_dir() or mode != stat.S_IFDIR)
                    and (not item.is_dir() or mode != stat.S_IFREG),
                    "Duplicate, encrypted, linked or nonregular inner source member")
            require(item.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED)
                    and 0 <= item.file_size <= limits["inner_member"], "Inner source size or compression exceeds bounds")
            names.add(name.casefold())
            with archive.open(item) as stream:
                raw = stream.read(limits["inner_member"] + 1)  # Full EOF read validates CRC.
            require(len(raw) == item.file_size, "Inner source member length differs")
            if item.is_dir():
                require(not raw and item.CRC == 0, "Nonempty inner directory")
            facts = identity(raw)
            rows.append({"name": name, "directory": item.is_dir(), "crc32": f"{item.CRC:08x}", **facts,
                         "zip_metadata": {"date_time": list(item.date_time), "compressed_bytes": item.compress_size,
                         "compression": item.compress_type, "flags": item.flag_bits, "create_system": item.create_system,
                         "create_version": item.create_version, "extract_version": item.extract_version,
                         "internal_attr": item.internal_attr, "external_attr": item.external_attr,
                         "header_offset": item.header_offset, "extra_base64": base64.b64encode(item.extra).decode("ascii"),
                         "comment_base64": base64.b64encode(item.comment).decode("ascii")}})
            if name in requested and not item.is_dir():
                selected_bytes[name] = raw
        archive_comment = base64.b64encode(archive.comment).decode("ascii")
    by_name = {row["name"]: row for row in rows}
    selected, total = [], 0
    for name in SPEC["requested_source_members"]:
        actual = by_name.get(name)
        require(actual is not None and not actual["directory"] and name in selected_bytes,
                "Required current regenerated source member is missing or nonregular: " + name)
        raw = selected_bytes[name]
        total += len(raw)
        require(total <= limits["selected_source_total"], "Selected current source aggregate exceeds bound")
        selected.append((actual, raw))
    manifest = {"schema": 1, "kind": "complete_retained_mismatching_source_archive_member_manifest",
                "archive": SPEC["expected_inner_archive"], "historical_archive": SPEC["historical_archive"],
                "historical_archive_matched": False, "historical_archive_recovered": False,
                "archive_comment_base64": archive_comment, "members": rows,
                "all_member_crcs_checked": True, "all_member_complete_hashes_checked": True,
                "expanded_bytes": sum(row["bytes"] for row in rows),
                "metadata_scope": "Metadata belongs only to the retained actual archive; no old full directory exists for comparison."}
    manifest_raw = (json.dumps(manifest, indent=2, allow_nan=False) + "\n").encode()
    require(len(manifest_raw) <= limits["manifest"], "Complete inner manifest exceeds explicit bound")
    pin = SPEC["expected_manifest"]
    require(identity(manifest_raw) == {key: pin[key] for key in ("bytes", "sha256", "git_blob")}
            and manifest_raw == retained_manifest_raw
            and len(rows) == pin["members"] and manifest["expanded_bytes"] == pin["expanded_bytes"],
            "Complete rebuilt inner manifest differs from exact retained manifest")
    (OUT / "source-archive-member-manifest.json").write_bytes(manifest_raw)
    return manifest, manifest_raw, selected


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
            and run["conclusion"] == SPEC["run_conclusion"], "Original retained-copy run identity or conclusion differs")
    require(job["id"] == SPEC["job_id"] and job["run_id"] == SPEC["run_id"] and job["name"] == SPEC["job_name"]
            and job["status"] == "completed" and job["conclusion"] == SPEC["job_conclusion"]
            and job["head_sha"] == SPEC["source_commit"] and job["run_attempt"] == SPEC["run_attempt"],
            "Original retained-copy job identity or conclusion differs")
    require(artifact["id"] == SPEC["artifact_id"] and artifact["name"] == SPEC["artifact_name"]
            and artifact["size_in_bytes"] == SPEC["artifact_bytes"] and artifact["digest"] == "sha256:" + SPEC["artifact_sha256"]
            and not artifact["expired"] and artifact["workflow_run"]["id"] == SPEC["run_id"]
            and artifact["workflow_run"]["head_sha"] == SPEC["source_commit"]
            and artifact["workflow_run"]["head_branch"] == SPEC["source_branch"], "Retained artifact metadata differs")
    prior = saved_receipt()
    require(len(SPEC["requested_source_members"]) == 12
            and len(set(SPEC["requested_source_members"])) == 12,
            "Fixed contemporary source selection differs")
    for name, value in (("original-run-api.json", run), ("original-job-api.json", job),
                        ("original-artifact-api.json", artifact), ("original-source-api.json", original_commit),
                        ("inspection-commit-api.json", helper)):
        write_json(name, value)
    zip_identity = download_original(OUT / "original.zip")  # One new retained copy; never the spent underlying artifact.
    destination = WORK / "original-members"
    members = inspect_zip(OUT / "original.zip", destination)
    by_name = {row["name"]: row for row in members}
    for pin in (SPEC["expected_receipt"], SPEC["expected_inner_archive"],
                SPEC["expected_manifest"], SPEC["expected_previous_outer_zip"]):
        row = by_name.get(pin["path"])
        require(row is not None and not row["directory"]
                and all(row[key] == pin[key] for key in ("bytes", "sha256", "git_blob")),
                "Required complete retained member differs or is missing")
    receipt = read_bounded(destination / SPEC["expected_receipt"]["path"], SPEC["expected_receipt"]["bytes"])
    require(receipt == prior, "Prior inspection is not byte-identical to its saved complete Git copy")
    original = decode(receipt.decode("utf-8", "strict"))
    inner_pin = SPEC["expected_inner_archive"]
    inner_identity = {key: inner_pin[key] for key in ("bytes", "sha256", "git_blob")}
    manifest_pin = SPEC["expected_manifest"]
    manifest_identity = {key: manifest_pin[key] for key in ("bytes", "sha256", "git_blob")}
    previous_zip = SPEC["expected_previous_outer_zip"]
    previous_zip_identity = {key: previous_zip[key] for key in ("bytes", "sha256", "git_blob")}
    prior_source = SPEC["previous_acquisition"]
    require(type(original) is dict and original.get("schema") == 1
            and original.get("kind") == prior_source["inspection_kind"]
            and original.get("inspection_complete") is True and original.get("native_acceptance_granted") is False
            and original.get("historical_archive_recovered") is False
            and original.get("historical_archive_matched") is False
            and original.get("original_source_recovery_status") == "inspection_error"
            and original.get("source") == prior_source["source_commit"]
            and original.get("source_tree") == prior_source["source_tree"]
            and original.get("source_parent") == prior_source["source_parent"]
            and original.get("inspection_commit") == SPEC["source_commit"]
            and original.get("fixed_original_spec", {}).get("artifact_id") == prior_source["artifact_id"]
            and original.get("original_run_conclusion") == "failure"
            and original.get("original_job_conclusion") == "failure",
            "Prior complete mismatch comparison context differs")
    require(original.get("retained_inner_archive") == {**inner_identity, "path": inner_pin["path"]}
            and original.get("inner_manifest") == {**manifest_identity, "output": manifest_pin["path"],
                                                   "members": manifest_pin["members"],
                                                   "expanded_bytes": manifest_pin["expanded_bytes"]}
            and original.get("original_zip") == previous_zip_identity
            and original.get("historical_archive") == SPEC["historical_archive"]
            and inner_pin["sha256"] != SPEC["historical_archive"]["sha256"]
            and SPEC["historical_archive_recovered"] is False
            and SPEC["historical_member_identity_claimed"] is False
            and prior_source["reacquisition_forbidden"] is True,
            "Retained current archive was relabeled or its custody differs")
    for key in ("all_member_crcs_checked", "all_inner_member_crcs_checked",
                "all_inner_member_complete_hashes_checked", "inner_zip_hash_unchanged_after_inspection",
                "all_original_member_hashes_unchanged_after_inspection", "original_zip_hash_unchanged_after_inspection"):
        require(original.get(key) is True, "Prior custody assertion differs")
    retained_manifest_raw = read_bounded(destination / manifest_pin["path"], SPEC["limits"]["manifest"])
    require(identity(retained_manifest_raw) == manifest_identity, "Retained complete manifest identity differs")
    inner_raw = read_bounded(destination / inner_pin["path"], SPEC["limits"]["inner_archive"])
    require(identity(inner_raw) == inner_identity, "Retained inner source archive identity differs")
    retained_inner = OUT / inner_pin["path"]
    retained_inner.parent.mkdir(parents=True, exist_ok=True)
    retained_inner.write_bytes(inner_raw)  # Untouched current archive; never normalize or repackage.
    manifest, manifest_raw, selected_sources = inspect_regenerated_archive(retained_inner, members, retained_manifest_raw)
    selected, items = [], []
    receipt_output = "prior-mismatch-inspection.json"
    (OUT / receipt_output).write_bytes(receipt)
    selected.append({"name": SPEC["expected_receipt"]["path"], "output": receipt_output, "layer": "outer",
                     "role": "prior_complete_mismatch_comparison_receipt",
                     "original": identity(receipt), "payload": identity(receipt), "payload_format": "raw",
                     "status": "retained_in_inspection_artifact", "retained_in_original_zip": True,
                     "retained_in_inspection_artifact": True, "portable_completion_requires_end_marker": True})
    items.append((receipt_output, receipt, receipt, "raw"))
    for actual, raw in selected_sources:
        output = "regenerated-members/" + actual["name"]
        target = OUT / output
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(raw)
        selected.append({"name": actual["name"], "output": output, "layer": "inner",
                         "role": "current_regenerated_source_member",
                         "original": identity(raw), "payload": identity(raw), "payload_format": "raw",
                         "historical_member_identity_claimed": False, "historical_archive_recovered": False,
                         "text_state": "raw_bytes_not_decoded", "complete_retained_manifest_row": actual,
                         "status": "retained_in_inspection_artifact", "retained_in_original_zip": True,
                         "retained_in_inspection_artifact": True, "portable_completion_requires_end_marker": True})
        items.append((output, raw, raw, "raw"))
    # The byte-identical prior full manifest follows all required bounded source exports.
    selected.append({"name": manifest_pin["path"], "output": manifest_pin["path"], "layer": "outer",
                     "role": "complete_retained_inner_member_manifest", "original": identity(manifest_raw),
                     "payload": identity(manifest_raw), "payload_format": "raw",
                     "status": "retained_in_inspection_artifact", "retained_in_original_zip": True,
                     "retained_in_inspection_artifact": True, "portable_completion_requires_end_marker": True})
    items.append((manifest_pin["path"], manifest_raw, manifest_raw, "raw"))
    check_originals(destination, members)
    require(identity(read_bounded(OUT / "original.zip", MAX_ZIP)) == zip_identity, "Outer ZIP changed during inspection")
    require(identity(read_bounded(retained_inner, SPEC["limits"]["inner_archive"])) == inner_identity,
            "Retained inner ZIP changed during inspection")
    for row in selected:
        require(identity(read_bounded(OUT / row["output"], SPEC["limits"]["manifest"])) == row["original"],
                "Selected output changed during inspection")
    require(source_proof() == source_rows, "Source helper checkout changed during inspection")
    summary = {"schema": 1, "kind": "retained_current_regenerated_native_source_inspection",
               "inspection_complete": True, "native_acceptance_granted": False,
               "historical_archive_recovered": False, "historical_archive_matched": False,
               "historical_member_identity_claimed": False, "prior_archive_mismatch_preserved": True,
               "source_generation": SPEC["source_generation"],
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "source_parent": SPEC["source_parent"], "source_role": SPEC["source_role"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_run_conclusion": run["conclusion"], "original_job_conclusion": job["conclusion"],
               "original_steps": job.get("steps", []), "original_zip": zip_identity,
               "original_zip_retained_in_inspection_artifact": "original.zip", "members": members,
               "all_member_crcs_checked": True, "canonical_source_helper_workflow": source_rows,
               "original_receipt_byte_identical_to_saved_git_blob": True, "saved_receipt": identity(prior),
               "retained_inner_archive": {**inner_identity, "path": inner_pin["path"]},
               "retained_previous_outer_zip": {**previous_zip_identity, "member": previous_zip["path"],
                                               "current_reinspection_scope": "Whole member CRC/hash only; not recursively extracted."},
               "historical_archive": SPEC["historical_archive"],
               "selected_source_members": [actual for actual, _ in selected_sources],
               "selected_source_count": len(selected_sources),
               "selected_source_bytes": sum(len(raw) for _, raw in selected_sources),
               "inner_manifest": {"output": manifest_pin["path"], **identity(manifest_raw),
                                  "members": len(manifest["members"]), "expanded_bytes": manifest["expanded_bytes"]},
               "full_manifest_byte_identical_to_retained_copy": True,
               "all_inner_member_crcs_checked": True, "all_inner_member_complete_hashes_checked": True,
               "inner_zip_hash_unchanged_after_inspection": True,
               "selected_original_exports": selected, "all_original_member_hashes_unchanged_after_inspection": True,
               "original_zip_hash_unchanged_after_inspection": True, "source_checkout_clean_before_and_after": True,
               "portable_aggregate_payload_limit": PORTABLE_TOTAL,
               "archive_limits": {"zip": MAX_ZIP, "member": MAX_MEMBER, "expanded": MAX_TOTAL, "members": MAX_MEMBERS},
               "inner_archive_limits": SPEC["limits"], "dependency_or_native_rerun": False, "actions_log_request": False,
               "scope": ["One new retained-copy acquisition; the spent underlying artifact and original Actions logs are never requested.",
                         "Current outer ZIP and untouched inner ZIP remain retained; every member of these two layers is CRC/hash checked.",
                         "The complete inner member manifest is reconstructed and compared byte-for-byte with its exact prior retained copy.",
                         "The 12 fixed source exports are contemporary regenerated members of the exact pinned pipeline archive.",
                         "Historical identity of these selected members and the complete cc2300 archive are not recovered or inferred.",
                         "The prior historical comparison receipt remains unchanged; this inspection grants no installed-bytecode equivalence.",
                         "No dependency rerun, JVM/native execution, gameplay, acceptance, release or corrective-code claim is made."]}
    summary_raw = write_json("inspection.json", summary)
    require(len(summary_raw) <= 1 << 20, "Inspection receipt exceeds portable bound")
    require(len(summary_raw) + sum(len(raw) for name, raw, _, _ in items if name != manifest_pin["path"])
            <= PORTABLE_TOTAL, "Required receipt and current source exports exceed aggregate budget")
    items.insert(0, ("inspection.json", summary_raw, summary_raw, "raw"))
    print("HG_RAIL_INSPECTION_SCOPE " + json.dumps(
        {"native_acceptance_granted": False, "historical_archive_recovered": False,
         "original_job": job["conclusion"], "strict_replay": "not_requested",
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
