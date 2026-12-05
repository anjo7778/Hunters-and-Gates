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
    require(spec.get("helper_branch") == "diagnostic/phase6-combined157af-final21-originals-20261205",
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


CANONICAL = json.loads(r'''{
  "addon/src/main/resources/data/huntersgates/powers/catalog.json": "cd7df4fbc2b4b39a62b7309a6f7aa0e497811990",
  "asset-library/modern-infrastructure.json": "75c643b7df40b615f3bde767f6e37416012a708c",
  "tools/city_physical_evidence.py": "f51b52aa8844fe98021234ae5847cd07f6daae34",
  "tools/city_terrain_evidence.py": "d64307545e026ccadd3f8447386feb908b08dc5f",
  "tools/compatibility.py": "a0b8837c2bd983e88f77b5c51f0abb7febec9206",
  "tools/family_evidence.py": "66226773f280865247c120dda8bdcb38a4597a50",
  "tools/osteoforge_evidence.py": "20ba2196b6931670e65df645adf9232bb70dd273",
  "tools/packlib.py": "30975695503c6c91a8e39ff98be6fd88c225478c",
  "tools/road_topology_evidence.py": "2f3cc1d0162e079346355be223f3875e120194d2",
  "tools/sans_eye_evidence.py": "0b9aab9d68e4367d657715aa98258a7c897e14fc",
  "tools/sans_menu_evidence.py": "45bb3744269127f0517af377707b243361112851",
  "tools/sans_remote_evidence.py": "7ab6fa7310ebcc5f14c842a8d7d654b3fb87316d",
  "tools/verify_air_timetable.py": "40fb6021ba433f97c29dd382cd51f7abc89f46cd",
  "tools/verify_city_smoke.py": "e0b3715879bf326f377bde75b0dad79c2fba9f87",
  "tools/verify_city_terrain_audit.py": "92dce9695a6922b485e1f6c3bf85564d82776fcf",
  "tools/verify_client_smoke.py": "bed659d55236c1bc7afaf86a434a92ac7ca7a156",
  "tools/verify_history_client.py": "d61809042fc5c2762b2742131d8af5ed7139bae0",
  "tools/verify_interface_journeys.py": "3ea7655f6e79bea06bc51ce64d92a1b1768019ed",
  "tools/verify_modern_costs.py": "6b253f5566f5430c1e420af0ce7f981704d30422",
  "tools/verify_modern_ferry.py": "a75ed2c14028cc387798c2728211822ee15dbff2",
  "tools/verify_modern_journeys.py": "1f477cf9b994b527462edb7785f4c31883420d8d",
  "tools/verify_modern_smoke.py": "ae496a0200738c546a8c8483b4f865632c81ba1b",
  "tools/verify_native_clock_pause.py": "015540e7dde8d8e379bcd6eb1d9e65cbfa6e4696",
  "tools/verify_native_gui_text.py": "3e85d86a8438e99fbe24b75762243267533d0aa6",
  "tools/verify_native_timetable.py": "02bb9aacabbd13376e29f3aa3418ff8a1f14c20e",
  "tools/verify_phase2_appearance.py": "824b3582ca784a42cccb338f97566e90632f6764",
  "tools/verify_phase2_controls.py": "16989c92a47464b8a6b01f94e5165014bfe17f46",
  "tools/verify_phase2_render_budget.py": "b94e01141befd499fc5af465eb5d3e657381cdaf",
  "tools/verify_tournament_enrollment.py": "79c78915fdde6a7dd5eddc5b66deb1ccf3fdd631",
  ".github/workflows/currency-candidate.yml": "0aefaf8db0f41e0ff5be09a2e198a9527a5cbf77",
  ".github/workflows/history-rules.yml": "3d11f0bed71cdadfeb64dbbb4c446e576aa5c907",
  ".github/workflows/delivery-smoke.yml": "124576414498e24cf13942f2387e35ca65e62f61",
  ".github/workflows/compatibility.yml": "d60ee61124a1914326b87b836acc55a21f88d374",
  ".github/workflows/curios-dependency-audit.yml": "5149d17d35b7cc2dbe60950180ca49d788f6694d",
  ".github/workflows/city-client.yml": "0d11aae8b130c738f8f7e7be05b606ae4f5ff12a",
  ".github/workflows/modern-world.yml": "84b0c23d80a6663a253d389ebda7ca4f2ba0026d",
  ".github/workflows/powers.yml": "f66285dab3a0d8aa2d68dff32a2492df31d11fdb",
  ".github/workflows/phase6-workshop-preflight.yml": "b4e9bcbb5c2d70f9cb7c27092adfc56529ff8530",
  ".github/workflows/phase6-workshop-restart.yml": "25074473744e00f55d64fafc54136238db8408f6",
  "tools/compare_city_order_control.py": "bd8b7bef8eab57bb1d923ca72306aaaeeda138b9",
  "tools/compare_modern_generation_order.py": "d5244fb0b1ea982b767b2ea63f6dd5dd7b958419",
  ".github/workflows/client.yml": "4008ed238e8c46c01826d52243b318f09c5c1ed2",
  ".github/workflows/wukong-staff-port.yml": "7c92b9fe9ff7a92bdbb4b6db719410514a6b7606",
  "addon/shader-test.lock.json": "d84e38a310878e372e0ea4a1b5555ab507baf0b6",
  "tools/verify_god_acquisition.py": "405dbc355ed605e84317968eeff733f3a09c7e4b",
  "tools/verify_npc_aegis_acquisition.py": "fe7cf6a43dd9e29648e745dc4b0d015e19034b1c",
  "tools/verify_phase6_workshop_preflight.py": "fa833cdff410db72f37397105ffa53f116e2cdb9",
  "tools/verify_phase6_workshop_windows.py": "ff071835fe65d190c18e6490257e317d37f07ed7",
  "tools/verify_workshop_restart.py": "5580aff33a5d73cbf289020b4b8f8822c59c5d07",
  "tools/verify_wukong_staff_client.py": "97dcd7033cb3a204ab54d03a7cf81399a55648a1"
}''')
LANES = json.loads(r'''{
  "core": {
    "job": "build-and-test",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-test-results-{source}",
      "huntersgates-{source}"
    ],
    "png_candidates": []
  },
  "staff": {
    "job": "native-staff / native-staff-candidate",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "wukong-native-staff-diagnostics"
    ],
    "png_candidates": [
      "client-evidence/staff_idle.png",
      "client-evidence/staff_dodge.png",
      "client-evidence/staff_heavy_scaled.png"
    ]
  },
  "client": {
    "job": "client-smoke / rendered-client",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-rendered-client-{source}"
    ],
    "png_candidates": [
      "phone_identity.png",
      "sanctuary_vault_rejoined.png"
    ]
  },
  "city": {
    "job": "city-smoke / rendered-cities",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-rendered-cities-{source}"
    ],
    "png_candidates": [
      "cities_creation.png",
      "city_rejoined.png"
    ]
  },
  "journey": {
    "job": "modern-smoke / rendered-journeys",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-modern-journeys-{source}"
    ],
    "png_candidates": [
      "passenger_flight_leg1_arrival.png",
      "private_charter_leg1_arrival.png",
      "reopened_property.png"
    ]
  },
  "ferry": {
    "job": "modern-smoke / rendered-coastal-ferry",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-modern-coastal-ferry-{source}"
    ],
    "png_candidates": [
      "coastal_ferry_leg1_arrival.png",
      "return_ferry_leg1_arrival.png"
    ]
  },
  "city-order-3": {
    "job": "city-smoke / independent-city-orders (3)",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-city-order-3-{source}"
    ],
    "png_candidates": [
      "forward_creation.png",
      "reverse_creation.png"
    ]
  },
  "city-order-23": {
    "job": "city-smoke / independent-city-orders (23)",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-city-order-23-{source}"
    ],
    "png_candidates": [
      "forward_creation.png",
      "reverse_creation.png"
    ]
  },
  "modern-order-24": {
    "job": "modern-smoke / independent-modern-orders (24)",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-modern-order-24-{source}"
    ],
    "png_candidates": [
      "modern-order-24-forward/modern-evidence/creation.png",
      "modern-order-24-reverse/modern-evidence/creation.png"
    ]
  },
  "modern-order-29": {
    "job": "modern-smoke / independent-modern-orders (29)",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-modern-order-29-{source}"
    ],
    "png_candidates": [
      "modern-order-29-forward/modern-evidence/creation.png",
      "modern-order-29-reverse/modern-evidence/creation.png"
    ]
  },
  "city-disabled": {
    "job": "city-smoke / city-disabled-order-control",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-city-disabled-order-control-{source}"
    ],
    "png_candidates": []
  },
  "native-modern": {
    "job": "modern-smoke / native-modern",
    "workflow": ".github/workflows/powers.yml",
    "role": "merge",
    "artifact_names": [
      "huntersgates-modern-native-{source}"
    ],
    "png_candidates": []
  },
  "preflight-linux": {
    "job": "exact-workshop-preflight",
    "workflow": ".github/workflows/phase6-workshop-preflight.yml",
    "role": "head",
    "artifact_names": [
      "phase6-workshop-diagnostic-{source}"
    ],
    "png_candidates": []
  },
  "preflight-windows": {
    "job": "windows-workshop-qualification",
    "workflow": ".github/workflows/phase6-workshop-preflight.yml",
    "role": "head",
    "artifact_names": [
      "phase6-workshop-windows-{source}"
    ],
    "png_candidates": []
  },
  "restart-linux": {
    "job": "native-process-restart (ubuntu-latest, Linux)",
    "workflow": ".github/workflows/phase6-workshop-restart.yml",
    "role": "head",
    "artifact_names": [
      "phase6-workshop-restart-Linux-{source}"
    ],
    "png_candidates": []
  },
  "restart-windows": {
    "job": "native-process-restart (windows-latest, Windows)",
    "workflow": ".github/workflows/phase6-workshop-restart.yml",
    "role": "head",
    "artifact_names": [
      "phase6-workshop-restart-Windows-{source}"
    ],
    "png_candidates": []
  },
  "compatibility": {
    "job": "compatibility",
    "workflow": ".github/workflows/compatibility.yml",
    "role": "merge",
    "artifact_names": [
      "neoforge-1.21.1-results-{run}"
    ],
    "png_candidates": []
  },
  "currency": {
    "job": "currency-trial",
    "workflow": ".github/workflows/currency-candidate.yml",
    "role": "merge",
    "artifact_names": [],
    "png_candidates": []
  },
  "history": {
    "job": "history-rules",
    "workflow": ".github/workflows/history-rules.yml",
    "role": "merge",
    "artifact_names": [],
    "png_candidates": []
  },
  "delivery": {
    "job": "upgrade",
    "workflow": ".github/workflows/delivery-smoke.yml",
    "role": "head_and_base",
    "artifact_names": [],
    "png_candidates": []
  },
  "curios": {
    "job": "audit",
    "workflow": ".github/workflows/curios-dependency-audit.yml",
    "role": "no_checkout",
    "artifact_names": [],
    "png_candidates": []
  }
}''')
LIMITS = json.loads(r'''{
  "portable_payload_bytes": 4194304,
  "portable_png_total_bytes": 2097152,
  "portable_png_member_bytes": 4000000,
  "original_logs_max_bytes": 16777216,
  "selected_text_member_bytes": 33554432,
  "replay_seconds_per_lane": 300
}''')
ACQUISITION = json.loads(r'''{
  "god": {
    "artifact_prefix": "god-acquisition/",
    "directory_basename": "gametest-god-acquisition",
    "map": {
      "native.xml": "gametest-results.xml",
      "evidence.json": "god-acquisition-evidence.json",
      "fresh-world.marker": "fresh-world.marker",
      "source-manifest.json": "god-acquisition-source.json",
      "native-data/god-acquired-inventory.nbt": "god-acquired-inventory.nbt",
      "native-data/huntersgates_unique_aegis.dat": "world/data/huntersgates_unique_aegis.dat",
      "native-data/huntersgates_exceptional_crystals.dat": "world/data/huntersgates_exceptional_crystals.dat",
      "native-data/huntersgates_exceptional_treasure.dat": "world/data/huntersgates_exceptional_treasure.dat",
      "native-data/huntersgates_gate_deposits.dat": "world/data/huntersgates_gate_deposits.dat"
    }
  },
  "npc": {
    "artifact_prefix": "npc-aegis-acquisition/",
    "directory_basename": "gametest-npc-aegis-acquisition",
    "map": {
      "native.xml": "gametest-results.xml",
      "evidence.json": "npc-aegis-acquisition-evidence.json",
      "fresh-world.marker": "fresh-world.marker",
      "source-manifest.json": "npc-aegis-acquisition-source.json",
      "native-data/npc-aegis-acquired-inventory.nbt": "npc-aegis-acquired-inventory.nbt",
      "native-data/npc-aegis-funded-escrow.nbt": "npc-aegis-funded-escrow.nbt",
      "native-data/npc-aegis-restored-escrow.nbt": "npc-aegis-restored-escrow.nbt",
      "native-data/npc-aegis-restored-ledger.dat": "npc-aegis-restored-ledger.dat",
      "native-data/huntersgates_unique_aegis.dat": "world/data/huntersgates_unique_aegis.dat"
    }
  }
}''')


SOURCE_TREES = {}
SOURCE_HASHES = {}

def declared_source_binding(root, manifest_path, output):
    manifest = decode(read_bounded(manifest_path, 16 << 20))
    entries = manifest.get("source_files")
    require(type(entries) is dict and 0 < len(entries) <= 10000, "Missing bounded declared source map")
    root_key = str(root)
    if root_key not in SOURCE_TREES:
        raw = subprocess.check_output(["git", "ls-tree", "-r", "-z", "HEAD"], cwd=root,
            env={**os.environ, "GIT_NO_LAZY_FETCH": "1"}, timeout=60)
        tree = {}
        for item in raw.split(b"\0"):
            if not item:
                continue
            meta, name = item.split(b"\t", 1)
            mode, kind, sha = meta.decode("ascii").split(" ")
            tree[name.decode("utf-8")] = (mode, kind, sha)
        SOURCE_TREES[root_key] = tree
    rows = []
    for name, checksum in sorted(entries.items()):
        safe_relative(name)
        require(is_sha(checksum, 64), "Malformed declared source SHA256")
        item = SOURCE_TREES[root_key].get(name)
        require(item is not None and item[1] == "blob" and item[0] in ("100644", "100755"),
                "Declared source absent from exact tested Git tree")
        cache = (root_key, name)
        if cache not in SOURCE_HASHES:
            SOURCE_HASHES[cache] = file_identity(owned_path(root, name), 32 << 20)
        found = SOURCE_HASHES[cache]
        require(found["sha256"] == checksum and found["git_blob"] == item[2],
                "Declared source does not match actual tested bytes and Git object")
        rows.append({"path": name, "mode": item[0], **found})
    receipt = {"source": git(root, "rev-parse", "HEAD"), "source_tree": git(root, "rev-parse", "HEAD^{tree}"),
               "source_files": len(rows), "source_bytes": sum(r["bytes"] for r in rows),
               "inspection_source_entry_cap": 10000, "source_entry_cap_is_canonical": False,
               "manifest_identity": file_identity(manifest_path, 16 << 20), "files": rows,
               "compiled_class_bodies_reinspected": False, "native_jar_bodies_reinspected": False}
    receipt_id = save_json(output, receipt)
    return {"source_files": len(rows), "source_bytes": receipt["source_bytes"], "full_receipt": receipt_id,
            "receipt_name": output.name, "compiled_class_bodies_reinspected": False, "native_jar_bodies_reinspected": False}

def xml_facts(path):
    raw = read_bounded(path, 32 << 20)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Original XML declaration is refused")
    root = ET.fromstring(raw)
    cases = [x for x in root.iter() if x.tag.rsplit("}", 1)[-1] == "testcase"]
    bad, pair_counts, bad_count = [], {}, 0
    suite_nonzero = []
    for node in root.iter():
        tag = node.tag.rsplit("}", 1)[-1]
        if tag in ("testsuite", "testsuites"):
            for name in ("failures", "errors", "skipped", "disabled"):
                value = node.attrib.get(name)
                if value is not None:
                    require(re.fullmatch(r"\d+", value) is not None, "Malformed original suite counter")
                    if int(value):
                        suite_nonzero.append({"suite": node.get("name"), "counter": name, "value": int(value)})
    for case in cases:
        pair = (case.get("classname", ""), case.get("name", ""))
        pair_counts[pair] = pair_counts.get(pair, 0) + 1
        failures = [x for x in case if x.tag.rsplit("}", 1)[-1] in ("failure", "error", "skipped", "disabled")]
        if failures or case.get("status", "run") not in {"run", "pass", "passed"} or case.get("disabled") in ("true", "1"):
            bad_count += 1
            if len(bad) < 32:
                bad.append({"classname": pair[0], "name": pair[1], "time": case.get("time"),
                            "nodes": [{"kind": x.tag.rsplit("}", 1)[-1], "message": (x.get("message", "") + " " + (x.text or ""))[:2048]} for x in failures],
                            "status": case.get("status"), "disabled": case.get("disabled")})
    return {"identity": identity(raw), "records": len(cases), "unique_pairs": len(pair_counts),
            "bad_records": bad_count, "bad_examples": bad, "bad_examples_omitted": max(0, bad_count - len(bad)),
            "nonzero_suite_counters": suite_nonzero[:64], "nonzero_suite_counter_count": len(suite_nonzero)}

def xml_group(directory, patterns, expected, output):
    paths = sorted({p for pattern in patterns for p in directory.glob(pattern) if p.is_file()})
    facts = [{"name": str(p.relative_to(directory)), **xml_facts(p)} for p in paths]
    records = sum(x["records"] for x in facts)
    receipt = {"records": records, "expected_records": expected, "files": facts,
               "count_semantics": "Original records; duplicate classname/name pairs are not rejected."}
    save_json(output, receipt)
    require(paths, "Missing required original XML group")
    require(records == expected, "Original XML record count differs from reviewed source inventory")
    require(all(x["bad_records"] == 0 and x["nonzero_suite_counter_count"] == 0 for x in facts),
            "Original XML contains failed/error/skipped/disabled evidence")
    return receipt

def acquisition(root, original, derived, kind, source):
    definition = ACQUISITION[kind]
    prefix = original / definition["artifact_prefix"]
    reconstructed = derived / definition["directory_basename"]
    reconstructed.mkdir()
    copied = []
    for name, target_name in definition["map"].items():
        source_file = owned_path(prefix, name)
        require(source_file.is_file(), "Missing original acquisition input")
        target = owned_path(reconstructed, target_name)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source_file, target)
        found = file_identity(source_file, 32 << 20)
        require(file_identity(target, 32 << 20) == found, "Acquisition reconstruction differs")
        copied.append({"original": definition["artifact_prefix"] + name, "reconstructed": target_name, **found})
    binding = declared_source_binding(root, prefix / "source-manifest.json",
                                      derived / (kind + "-source-binding.json"))
    module = importlib.import_module("verify_god_acquisition" if kind == "god" else "verify_npc_aegis_acquisition")
    result, original_files = module.verify_run(reconstructed, None)
    require(type(result) is dict and result.get("status") == "pass"
            and result.get("workspace_bytes_verified") is False, "Acquisition replay scope/status differs")
    hosted = decode(read_bounded(prefix / "result.json", 8 << 20))
    require(hosted.get("source_commit") == source and hosted.get("committed_source_clean") is True
            and hosted.get("workspace_bytes_verified") is True, "Original hosted source/compiled-byte receipt is missing")
    for key, value in result.items():
        if key == "workspace_bytes_verified":
            continue
        require(hosted.get(key) == value, "Replay and original hosted acquisition field differ")
    return {"result": result, "source_binding": binding, "copied_original_inputs": copied,
            "original_hosted_result_identity": file_identity(prefix / "result.json", 8 << 20),
            "hosted_workspace_bytes_verified": True, "replay_workspace_bytes_verified": False,
            "original_file_keys": sorted(str(key) for key in original_files),
            "scope": "Unchanged receipt/NBT replay and every source-file hash; actual compiled classes remain original hosted evidence only."}

def invoke_cli(root, script, args, output_path, required_status):
    command = [sys.executable, "-B", str(root / script), *args]
    result = subprocess.run(command, cwd=root, timeout=240, check=False)
    require(output_path.is_file(), "Original verifier produced no separate derived result")
    parsed = decode(read_bounded(output_path, 16 << 20))
    require(result.returncode == 0 and parsed.get("status") == required_status, "Original verifier returned failure")
    return {"command": command, "returncode": result.returncode, "result": parsed,
            "output_identity": file_identity(output_path, 16 << 20)}

def replay_worker(config_path):
    config = decode(read_bounded(Path(config_path), 1 << 20))
    root, directory, derived = (Path(config[x]).resolve() for x in ("root", "original", "derived"))
    key, source = config["key"], config["source"]
    derived.mkdir(parents=True, exist_ok=True)
    sys.path.insert(0, str(root / "tools"))
    calls = []
    def call(name, operation):
        try:
            value = operation()
            row = {"name": name, "status": "passed", "returned_type": type(value).__name__}
            if type(value) is dict:
                raw = (json.dumps(value, indent=2, allow_nan=False) + "\n").encode()
                path = derived / (name + ".result.json")
                path.write_bytes(raw)
                row.update(result_identity=identity(raw), result_file=path.name,
                           returned_status=value.get("status"),
                           scope=value.get("scope"))
            calls.append(row)
            return value
        except Exception as error:
            calls.append({"name": name, "status": "failed", "error_type": type(error).__name__,
                          "error": str(error)[:2048], "traceback": traceback.format_exc()[-16384:]})
            return None
    def verify(module, function="verify", *args, **kwargs):
        return getattr(importlib.import_module(module), function)(*args, **kwargs)
    if key == "client":
        call("client", lambda: verify("verify_client_smoke", "verify", directory, source, "baseline", False))
        call("appearance", lambda: verify("verify_phase2_appearance", "verify", directory, source, None))
        call("history", lambda: verify("verify_history_client", "verify", directory, source))
    elif key == "city":
        call("city", lambda: verify("verify_city_smoke", "verify", directory, source))
        call("native-city", lambda: xml_group(directory, ["native-city-tests.xml"], 1052, derived / "native-city-xml-facts.json"))
    elif key == "journey":
        call("journey", lambda: verify("verify_modern_journeys", "verify", directory, source, 24, 1024))
    elif key == "ferry":
        call("ferry", lambda: verify("verify_modern_ferry", "verify", directory, source, 70, 8, 4096, 3, require_clock_pause=True))
    elif key.startswith("city-order-"):
        seed = int(key.rsplit("-", 1)[1])
        call("city-order", lambda: verify("verify_city_terrain_audit", "verify", directory, source, seed))
    elif key.startswith("modern-order-"):
        seed = int(key.rsplit("-", 1)[1])
        def modern_order():
            m = importlib.import_module("compare_modern_generation_order")
            result = m.compare(m.read(directory / f"modern-order-{seed}-forward/modern-evidence", source, seed, "forward"),
                               m.read(directory / f"modern-order-{seed}-reverse/modern-evidence", source, seed, "reverse"))
            result["source_commit"] = source
            raw = (json.dumps(result, indent=2) + "\n").encode()
            (derived / "original-cli-comparison.json").write_bytes(raw)
            require(read_bounded(directory / f"modern-order-{seed}-comparison.json", 32 << 20) == raw,
                    "Complete original modern comparison bytes differ")
            require(result.get("status") == "passed", "Original generation-order comparison is failed")
            return result
        call("modern-order", modern_order)
    elif key == "city-disabled":
        def city_disabled():
            m = importlib.import_module("compare_city_order_control")
            result = m.compare(m.read_report(directory / "city-order-control-forward/city-order-control-evidence/result.json"),
                               m.read_report(directory / "city-order-control-reverse/city-order-control-evidence/result.json"), source)
            raw = (json.dumps(result, indent=2, sort_keys=True) + "\n").encode()
            (derived / "original-cli-comparison.json").write_bytes(raw)
            require(read_bounded(directory / "city-order-control-comparison.json", 32 << 20) == raw,
                    "Complete original disabled-profile comparison bytes differ")
            require(result.get("status") == "diagnostic_completed" and result.get("city_audit_acceptance") is False,
                    "Disabled profile diagnostic scope/status differs")
            return result
        call("disabled-profile-diagnostic", city_disabled)
    elif key == "staff":
        call("staff", lambda: verify("verify_wukong_staff_client", "verify", directory / "client-evidence", source))
        call("staff-native", lambda: xml_group(directory, ["gametest-results.xml"], 5, derived / "staff-native-xml-facts.json"))
    elif key == "core":
        call("units", lambda: xml_group(directory, ["test-results/test/TEST-*.xml"], 951, derived / "unit-xml-facts.json"))
        call("full-native", lambda: xml_group(directory, ["gametest-world/gametest-results.xml"], 1011, derived / "full-native-xml-facts.json"))
        call("society-absence", lambda: xml_group(directory, ["gametest-without-society/gametest-results.xml"], 595, derived / "absence-xml-facts.json"))
        call("god", lambda: acquisition(root, directory, derived, "god", source))
        call("npc", lambda: acquisition(root, directory, derived, "npc", source))
    elif key == "native-modern":
        call("full-native", lambda: xml_group(directory, ["full-native.xml"], 1111, derived / "full-native-xml-facts.json"))
        call("society-absence", lambda: xml_group(directory, ["without-society.xml"], 681, derived / "absence-xml-facts.json"))
        def modern_source():
            report = decode(read_bounded(directory / "source.json", 1 << 20))
            require(report.get("source_commit") == source, "Original modern source declaration differs")
            return report
        call("native-modern-source", modern_source)
    elif key == "preflight-linux":
        output = derived / "linux-preflight" / "result.json"
        call("linux-preflight", lambda: invoke_cli(root, "tools/verify_phase6_workshop_preflight.py",
             ["--source", source, "--report", str(directory / "native.xml"), "--output", str(output)], output, "pass"))
        call("god", lambda: acquisition(root, directory, derived, "god", source))
        call("npc", lambda: acquisition(root, directory, derived, "npc", source))
    elif key == "preflight-windows":
        output = derived / "windows-preflight" / "qualification.json"
        call("windows-preflight", lambda: invoke_cli(root, "tools/verify_phase6_workshop_windows.py",
             ["--source", source, "--native-report", str(directory / "gametest-results.xml"),
              "--unit-reports", str(directory), "--output", str(output)], output, "pass"))
        call("npc", lambda: acquisition(root, directory, derived, "npc", source))
    elif key.startswith("restart-"):
        def restart():
            expected_os = "Linux" if key == "restart-linux" else "Windows"
            result = verify("verify_workshop_restart", "verify_run", directory / "host-result.json",
                            expected_source=source, required_os=expected_os)
            require(result.get("status") == "passed" and result.get("expected") == 6 and result.get("passed") == 6,
                    "Original six-cut restart result is incomplete")
            hosted = decode(read_bounded(directory / "verified-provider.json", 16 << 20))
            require(hosted == result, "Original and replay restart result fields differ")
            binding = declared_source_binding(root, directory / "prepared-source.json",
                                              derived / "restart-source-binding.json")
            return {"result": result, "source_binding": binding,
                    "compiled_and_jar_reinspection": False,
                    "scope": "All original six-cut native worlds and owner files verified by unchanged digest streaming. This Python replay does not execute a Windows/Linux native process or reopen absent compiled/JAR bytes."}
        call("restart", restart)
    elif key == "compatibility":
        def compatibility():
            result = decode(read_bounded(directory / "result.json", 2 << 20))
            require(result.get("status") == "pass" and result.get("minecraft") == "1.21.1", "Original compatibility result is not pass")
            require(all(result.get("stages", {}).get(s) == "pass" for s in
                        ("manifest", "mod_downloads", "loader_install", "startup", "tick_save_shutdown")),
                    "Original compatibility stage evidence is incomplete")
            return {"original_report": result, "scope": "Read original report and XML only. No compatibility main(), EULA acceptance, loader install or server boot was performed."}
        call("compatibility-original-report", compatibility)
        call("compatibility-original-xml", lambda: xml_group(directory, ["junit.xml"], 1, derived / "compatibility-xml-facts.json"))
    else:
        raise InspectionError("No artifact replay adapter for fixed lane")
    result = {"schema": 1, "lane": key, "source": source,
              "status": "passed" if calls and all(x["status"] == "passed" for x in calls) else "failed",
              "calls": calls, "native_acceptance_granted": False,
              "scope": "Original read-only evidence checks only; reported success is replay success, not new native execution or manual visual acceptance."}
    save_json(Path(config["result"]), result)


def inspection_error(error):
    result = {"error_type": type(error).__name__}
    if isinstance(error, InspectionError):
        result["reason"] = str(error)[:2048]
    if isinstance(error, urllib.error.HTTPError):
        result["http_status"] = error.code
    return result

def queue_export(path, lane, artifact, original_identity=None, payload_format="raw", priority=50):
    require(path.resolve().is_relative_to(OUT), "Export outside inspection output")
    require(len(EXPORTS) < 4096, "Portable export inventory exceeds separately reviewed 4096-entry bound")
    EXPORTS.append({"path": str(path), "name": str(path.relative_to(OUT)), "lane": lane,
                    "artifact": artifact, "original": original_identity or file_identity(path, 64 << 20),
                    "payload_format": payload_format, "priority": priority})

def gzip_original(source, target, limit):
    original = file_identity(source, limit)
    target.parent.mkdir(parents=True, exist_ok=True)
    with source.open("rb") as inp, target.open("xb") as out:
        with gzip.GzipFile(filename="", mode="wb", compresslevel=9, mtime=0, fileobj=out) as stream:
            shutil.copyfileobj(inp, stream, length=1 << 20)
    digest = hashlib.sha256()
    count = 0
    with gzip.open(target, "rb") as inp:
        for part in iter(lambda: inp.read(1 << 20), b""):
            count += len(part)
            require(count <= original["bytes"], "Lossless gzip reinspection expanded beyond original")
            digest.update(part)
    require(count == original["bytes"] and digest.hexdigest() == original["sha256"], "Gzip did not reproduce original bytes")
    return original

def original_log(lane, outdir):
    log = lane["original_log"]
    if log["state"] != "present":
        return {"state": log["state"], "retrieval_receipt_blob": log.get("retrieval_receipt_blob"),
                "original_actions_log_requests_by_reader": 0}
    record = api("/git/blobs/" + log["git_blob"], 2 * log["bytes"] + (1 << 20))
    require(record.get("sha") == log["git_blob"] and record.get("size") == log["bytes"]
            and record.get("encoding") == "base64", "Preserved log Git metadata differs")
    encoded = record["content"]
    require(type(encoded) is str and re.fullmatch(r"[A-Za-z0-9+/=\r\n]*", encoded) is not None, "Invalid Git base64")
    raw = base64.b64decode(encoded.replace("\r", "").replace("\n", ""), validate=True)
    found = identity(raw)
    require(found == {k: log[k] for k in ("bytes", "sha256", "git_blob")}, "Preserved log bytes differ")
    raw.decode("utf-8")
    path = outdir / "original-job-log.utf8.txt"
    path.write_bytes(raw)
    compressed = outdir / "original-job-log.utf8.txt.gz"
    gzip_original(path, compressed, 16 << 20)
    queue_export(compressed, lane["key"], None, found, "gzip", 15 if not LANES[lane["key"]]["artifact_names"] else 70)
    path.unlink()  # The complete lossless gzip is retained; this is our new copy, not original custody.
    excerpts = literal_excerpts(raw)
    save_json(outdir / "original-log-excerpts.derived.json", excerpts)
    queue_export(outdir / "original-log-excerpts.derived.json", lane["key"], None, priority=30)
    return {"state": "present", "identity": found, "retained_gzip": file_identity(compressed, 32 << 20),
            "retrieval_receipt_blob": log["retrieval_receipt_blob"],
            "binding_scope": "Frozen reviewed Git blob and original retrieval receipt; the reader never requests an Actions log.",
            "original_actions_log_requests_by_reader": 0}

def literal_excerpts(raw):
    markers = (b"HUNTERS_GATES_", b"HG_", b"FAILED", b"PASSED", b"BUILD SUCCESSFUL", b"BUILD FAILED",
               b"HEAD is now", b"Checking out", b"Exception", b"Caused by:", b"/ERROR]", b"##[error]")
    first, tail = [], []
    first_bytes = tail_bytes = offset = matches = omitted = evicted = 0
    for number, line in enumerate(raw.splitlines(keepends=True), 1):
        start = offset
        offset += len(line)
        if not any(marker in line for marker in markers):
            continue
        matches += 1
        if len(line) > 8192:
            omitted += 1
            continue
        try:
            text = line.decode("utf-8")
        except UnicodeDecodeError:
            omitted += 1
            continue
        row = {"line": number, "byte_start": start, "byte_end_exclusive": offset,
               "identity": identity(line), "text": text}
        if len(first) < 8 and first_bytes + len(line) <= 16 << 10:
            first.append(row)
            first_bytes += len(line)
        else:
            tail.append(row)
            tail_bytes += len(line)
            while len(tail) > 32 or tail_bytes > 32 << 10:
                tail_bytes -= tail.pop(0)["identity"]["bytes"]
                evicted += 1
    return {"schema": 1, "original": identity(raw), "matching_lines": matches,
            "long_or_non_utf8_matches_omitted": omitted, "tail_evictions": evicted,
            "first": first, "last": tail,
            "scope": "Literal original UTF8 lines and exact byte ranges only; absence of a selected line is not evidence of absent execution."}

def all_xml_summary(original, rows, outdir):
    facts = []
    for row in rows:
        if row["directory"] or not row["name"].lower().endswith(".xml"):
            continue
        try:
            facts.append({"name": row["name"], "parsed": True, **xml_facts(original / row["name"])})
        except Exception as error:
            facts.append({"name": row["name"], "parsed": False, **inspection_error(error)})
    save_json(outdir / "all-original-xml.json", {"schema": 1, "files": facts, "count_semantics": "All retained XML files; records and unique case identities are distinct."})
    return {"xml_files": len(facts), "parse_failures": sum(not f["parsed"] for f in facts),
            "records": sum(f.get("records", 0) for f in facts),
            "bad_records": sum(f.get("bad_records", 0) for f in facts),
            "receipt": file_identity(outdir / "all-original-xml.json", 16 << 20)}

def report_summary(original, rows):
    names = [x["name"] for x in rows if not x["directory"] and PurePosixPath(x["name"]).name in
             ("result.json", "qualification.json", "host-result.json", "verified-provider.json", "source.json")]
    values = []
    for name in names[:64]:
        try:
            raw = read_bounded(original / name, 32 << 20)
            report = decode(raw)
            require(type(report) is dict, "Original report is not an object")
            fields = {}
            for key in ("schema", "status", "source", "source_commit", "current_step", "error", "scope", "city_audit_acceptance"):
                if key not in report:
                    continue
                encoded = json.dumps(report[key], allow_nan=False, separators=(",", ":")).encode()
                fields[key] = report[key] if len(encoded) <= 4096 else {
                    "derived_summary_field_omitted": True, "original_value_json": identity(encoded)}
            values.append({"name": name, "identity": identity(raw), "fields": fields})
        except Exception as error:
            values.append({"name": name, "summary_unavailable": True, **inspection_error(error)})
    return {"reports": values, "reports_omitted": max(0, len(names) - 64)}

def png_report_binding(original, name, actual_sha):
    path = original / name
    report_dir = path.parent
    require((report_dir / "result.json").is_file(), "Missing exact containing original PNG report")
    report = decode(read_bounded(report_dir / "result.json", 32 << 20))
    captures = report.get("screenshots")
    require(type(captures) is dict and 0 < len(captures) <= 4096, "Missing bounded original screenshot map")
    stem = path.stem
    record = captures.get(stem)
    require(type(record) is dict and record.get("filename") == stem + ".png"
            and record.get("sha256") == actual_sha, "Selected PNG lacks its exact original stem/filename/hash record")
    return {"report": str((report_dir / "result.json").relative_to(original)),
            "report_identity": file_identity(report_dir / "result.json", 32 << 20),
            "screenshot_key": stem, "filename": path.name,
            "record_filename": record["filename"], "record_sha256": record["sha256"]}

def retain_selected(lane, original, rows, outdir, artifact_id):
    selected = []
    files = {row["name"]: row for row in rows if not row["directory"]}
    # Fixed text families; all original members remain in the unchanged retained ZIP.
    candidates = [name for name in sorted(files) if name.endswith((".json", ".xml"))
                  or ("log" in PurePosixPath(name).name.lower() and name.endswith(".txt"))
                  or "watchdog" in PurePosixPath(name).name.lower()]
    preferred = {"result.json", "evidence.json", "source-manifest.json", "prepared-source.json",
                 "host-result.json", "verified-provider.json", "qualification.json", "source.json"}
    candidates.sort(key=lambda name: (0 if PurePosixPath(name).name in preferred else
                    1 if "watchdog" in name.lower() or "diagnostic" in name.lower() or "log" in name.lower() else 2, name))
    for name in candidates[:96]:
        row = files[name]
        if row["bytes"] > 32 << 20:
            selected.append({"name": name, "status": "portable_omitted", "reason": "text_member32MiB_bound", "identity": row})
            continue
        target = outdir / "selected-originals" / (name + ".gz")
        original_id = gzip_original(original / name, target, 32 << 20)
        queue_export(target, lane["key"], artifact_id, original_id, "gzip",
                     35 if PurePosixPath(name).name in preferred else 55)
        selected.append({"name": name, "status": "lossless_copy_retained", "original": original_id,
                         "payload": file_identity(target, 64 << 20), "payload_format": "gzip"})
    if len(candidates) > 96:
        selected.append({"status": "portable_omitted", "reason": "fixed96_text_selection_limit", "members_omitted": len(candidates) - 96})
    for name in lane["portable_png_members"]:
        if name not in files:
            selected.append({"name": name, "status": "manual_png_omitted", "reason": "original_member_missing"})
            continue
        row = files[name]
        if row["bytes"] > LIMITS["portable_png_member_bytes"]:
            selected.append({"name": name, "status": "manual_png_omitted", "reason": "individual_png_export_bound", "identity": row})
            continue
        try:
            binding = png_report_binding(original, name, row["sha256"])
            raw = read_bounded(original / name, LIMITS["portable_png_member_bytes"])
            require(raw.startswith(b"\x89PNG\r\n\x1a\n"), "Selected original member lacks PNG signature")
            target = outdir / "selected-original-pngs" / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(raw)
            queue_export(target, lane["key"], artifact_id, identity(raw), "png", 45)
            selected.append({"name": name, "status": "original_manual_candidate_retained", "identity": identity(raw), "report_binding": binding,
                             "manual_visual_acceptance": False})
        except Exception as error:
            selected.append({"name": name, "status": "manual_png_omitted", **inspection_error(error)})
    return selected

def run_replay(spec, lane, original, outdir, source):
    role = LANES[lane["key"]]["role"]
    root = ROOTS["head" if role == "head" else "merge"]
    derived = outdir / "replay"
    derived.mkdir()
    config = {"key": lane["key"], "source": source, "root": str(root), "original": str(original),
              "derived": str(derived), "result": str(derived / "replay.json")}
    config_path = WORK / (lane["key"] + "-replay-input.json")
    save_json(config_path, config)
    stdout, stderr = derived / "stdout.txt", derived / "stderr.txt"
    environment = {k: v for k, v in os.environ.items()
                   if not any(word in k.upper() for word in ("TOKEN", "SECRET", "PASSWORD"))
                   and k not in ("GITHUB_SHA", "FINAL21_SPEC_JSON")}
    environment["PYTHONDONTWRITEBYTECODE"] = "1"
    environment["GIT_NO_LAZY_FETCH"] = "1"
    with stdout.open("wb") as out, stderr.open("wb") as err:
        try:
            completed = subprocess.run([sys.executable, "-B", str(Path(__file__).resolve()), "--replay", str(config_path)],
                                       cwd=root, env=environment, stdout=out, stderr=err,
                                       timeout=LIMITS["replay_seconds_per_lane"])
            code = completed.returncode
            if Path(config["result"]).is_file():
                result = decode(read_bounded(Path(config["result"]), 8 << 20))
                require(code == 0, "Replay worker returned failure with a result")
            else:
                result = {"status": "failed", "reason": "Read-only replay worker produced no complete result", "returncode": code}
        except subprocess.TimeoutExpired:
            result = {"status": "failed", "reason": "Separate inspection processing bound exhausted; original native limits unchanged", "returncode": None}
    result["stdout"] = file_identity(stdout, 32 << 20)
    result["stderr"] = file_identity(stderr, 32 << 20)
    result["native_acceptance_granted"] = False
    save_json(derived / "replay-summary.json", result)
    for path in sorted(derived.rglob("*")):
        # Reconstructed NBT/world bytes stay in the original ZIP and derived artifact, outside portable text selection.
        if not path.is_file() or path.suffix not in (".json", ".txt"):
            continue
        if path.stat().st_size <= 32 << 20:
            zipped = outdir / "derived-portable" / (str(path.relative_to(derived)) + ".gz")
            original_id = gzip_original(path, zipped, 32 << 20)
            priority = 20 if path.name in ("replay.json", "replay-summary.json") or "source-binding" in path.name else 40
            queue_export(zipped, lane["key"], lane["artifacts"][0].get("id"), original_id, "gzip", priority)
    return result

def inspect_lane(spec, lane):
    outdir = OUT / lane["key"]
    outdir.mkdir()
    run, job, source = original_metadata(spec, lane)
    save_json(outdir / "original-run-attempt-api.json", run)
    save_json(outdir / "original-job-api.json", job)
    result = {"schema": 1, "lane": lane["key"], "definition": LANES[lane["key"]],
              "fixed_original": lane, "api_run_head": run["head_sha"], "executed_source": source,
              "source_role": LANES[lane["key"]]["role"], "original_job_conclusion": job["conclusion"],
              "original_steps": job.get("steps", []), "artifacts": [], "native_acceptance_granted": False,
              "scope": "Frozen original attempts/bytes only; this reader cannot grant a native, source, release or manual-visual qualification."}
    retained = []
    # Retain each separately bound original ZIP before optional log readback or any replay.
    # Failure in one artifact/adapter does not suppress custody of another slot.
    for index, artifact in enumerate(lane["artifacts"]):
        facts = {"role": artifact["role"], "state": artifact["state"], "name": artifact["name"],
                 "inspection_complete": False}
        result["artifacts"].append(facts)
        try:
            metadata = artifact_metadata(spec, lane, artifact, index, source)
            if metadata is None:
                facts["inspection_complete"] = True
                continue
            save_json(outdir / (artifact["role"] + "-artifact-api.json"), metadata)
            facts["api"] = metadata
            zip_path = OUT / "original-zips" / (lane["key"] + "-" + artifact["role"] + "-" + str(artifact["id"]) + ".zip")
            zip_id = download_original(artifact, zip_path)  # One attempt only; no retry loop.
            facts.update(zip=zip_id, zip_retained_unchanged_in_inspection_artifact=True)
            retained.append((artifact, facts, zip_path, zip_id))
        except Exception as error:
            facts.update(inspection_error(error))
        save_json(outdir / "inspection-progress.json", result)
    try:
        result["original_log"] = original_log(lane, outdir)
        result["log_readback_complete"] = True
    except Exception as error:
        result["original_log"] = {"state": "preserved_git_log_readback_failed",
                                  "fixed_original": lane["original_log"], **inspection_error(error)}
        result["log_readback_complete"] = False
    result["log_custody_complete"] = result["log_readback_complete"] and (
        bool(LANES[lane["key"]]["artifact_names"]) or lane["original_log"]["state"] == "present")
    for artifact, facts, zip_path, zip_id in retained:
        directory = WORK / (lane["key"] + "-" + artifact["role"])
        rows = None
        try:
            rows = inspect_zip(zip_path, directory, artifact["bounds"])
            manifest_path = outdir / (artifact["role"] + "-all-members.json")
            manifest_id = save_json(manifest_path, {"schema": 1, "original_zip": zip_id, "members": rows,
                                                   "all_member_crc_checks_completed": True})
            zipped_manifest = outdir / (artifact["role"] + "-all-members.json.gz")
            gzip_original(manifest_path, zipped_manifest, 32 << 20)
            queue_export(zipped_manifest, lane["key"], artifact["id"], manifest_id, "gzip", 15)
            facts.update(members=len(rows), expanded_bytes=sum(r["bytes"] for r in rows),
                         member_manifest=manifest_id, all_member_crcs_checked=True)
            if artifact["role"] == "evidence":
                facts["xml"] = all_xml_summary(directory, rows, outdir)
                facts["original_reports"] = report_summary(directory, rows)
                facts["unchanged_replay"] = run_replay(spec, lane, directory, outdir, source)
                facts["selected_originals"] = retain_selected(lane, directory, rows, outdir, artifact["id"])
                xml_path = outdir / "all-original-xml.json"
                zipped_xml = outdir / "all-original-xml.json.gz"
                xml_id = gzip_original(xml_path, zipped_xml, 16 << 20)
                queue_export(zipped_xml, lane["key"], artifact["id"], xml_id, "gzip", 25)
            else:
                facts["scope"] = "Unchanged candidate-build package ZIP only; not a published release or compiled game-test reinspection."
            facts["inspection_complete"] = True
        except Exception as error:
            facts.update(inspection_complete=False, **inspection_error(error))
        finally:
            try:
                if rows is not None:
                    check_originals(directory, rows, artifact["bounds"])
                    facts["all_original_members_unchanged_after_replay"] = True
                require(file_identity(zip_path, artifact["bounds"]["zip_bytes_max"]) == zip_id, "Original ZIP changed during replay")
                facts["original_zip_unchanged_after_inspection"] = True
            except Exception as error:
                facts["inspection_complete"] = False
                facts["post_inspection_custody_error"] = inspection_error(error)
        if rows is not None and facts.get("all_original_members_unchanged_after_replay") is True:
            shutil.rmtree(directory)  # Temporary verified extraction only; complete original ZIP remains retained.
        save_json(outdir / "inspection-progress.json", result)
    result["inspection_complete"] = result["log_readback_complete"] and all(
        facts["inspection_complete"] for facts in result["artifacts"])
    save_json(outdir / "inspection.json", result)
    return result

def export_frames(spec, summary_path):
    # Portable custody is independently bounded. Complete ZIPs and receipts remain in
    # the always-upload output even when a selected portable item is explicitly omitted.
    rows = [{"path": str(summary_path), "name": str(summary_path.relative_to(OUT)), "lane": "all21",
             "artifact": None, "original": file_identity(summary_path, 4 << 20),
             "payload_format": "raw", "priority": 0}]
    for name in ("source-before.json", "source-after.json"):
        path = OUT / name
        compressed = OUT / (name + ".gz")
        original = gzip_original(path, compressed, 16 << 20)
        rows.append({"path": str(compressed), "name": compressed.name, "lane": "all21",
                     "artifact": None, "original": original, "payload_format": "gzip", "priority": 5})
    for lane in spec["lanes"]:
        path = OUT / lane["key"] / "inspection.json"
        if path.is_file():
            compressed = path.with_suffix(".json.gz")
            original = gzip_original(path, compressed, 16 << 20)
            rows.append({"path": str(compressed), "name": str(compressed.relative_to(OUT)),
                         "lane": lane["key"], "artifact": None, "original": original,
                         "payload_format": "gzip", "priority": 10})
    rows += EXPORTS
    rows.sort(key=lambda row: row["priority"])
    consumed = png_consumed = metadata_bytes = framed = 0
    emitted = []
    seen = set()
    for ordinal, item in enumerate(rows):
        if item["path"] in seen:
            continue
        seen.add(item["path"])
        path = Path(item["path"])
        found = file_identity(path, 64 << 20)
        header = {"schema": 1, "name": item["name"], "lane": item["lane"], "artifact": item["artifact"],
                  "helper_commit": os.environ["GITHUB_SHA"], "source": spec["source"],
                  "payload": found, "original": item["original"], "payload_format": item["payload_format"],
                  "transport_encoding": "base64"}
        begin = "HG_FINAL21_BASE64_BEGIN " + json.dumps(header, sort_keys=True)
        end = "HG_FINAL21_BASE64_END " + json.dumps(
            {"name": item["name"], "bytes": found["bytes"], "sha256": found["sha256"],
             "git_blob": found["git_blob"], "lane": item["lane"], "artifact": item["artifact"]}, sort_keys=True)
        framing_bytes = len((begin + "\n" + end + "\n").encode())
        reason = None
        if ordinal >= 512:
            reason = "bounded512_portable_candidates"
        elif consumed + found["bytes"] > PORTABLE_MAX:
            reason = "aggregate4MiB_payload_budget"
        elif item["payload_format"] == "png" and png_consumed + found["bytes"] > LIMITS["portable_png_total_bytes"]:
            reason = "aggregate2MiB_original_png_budget"
        elif metadata_bytes + framing_bytes > 1 << 20:
            reason = "aggregate1MiB_framing_metadata_budget"
        if reason:
            row = {"name": item["name"], "status": "omitted", "reason": reason, "payload": found}
            omission = "HG_FINAL21_PORTABLE_OMITTED " + json.dumps(row, sort_keys=True)
            omission_bytes = len((omission + "\n").encode())
            if ordinal < 512 and metadata_bytes + omission_bytes <= 1 << 20:
                print(omission)
                metadata_bytes += omission_bytes
                row["omission_record_logged"] = True
            else:
                row["omission_record_logged"] = False
            emitted.append(row)
            continue
        consumed += found["bytes"]
        metadata_bytes += framing_bytes
        framed += 1
        if item["payload_format"] == "png":
            png_consumed += found["bytes"]
        print(begin)
        with path.open("rb") as stream:
            for part in iter(lambda: stream.read(768), b""):
                print(base64.b64encode(part).decode("ascii"))
        print(end)
        emitted.append({"name": item["name"], "status": "framed", "payload": found,
                        "readback_completion_requires_matching_end_marker_and_independent_hash": True})
    index = {"schema": 1, "payload_bytes": consumed, "framing_metadata_bytes": metadata_bytes,
             "original_png_payload_bytes": png_consumed, "framed_items": framed,
             "items": emitted, "portable_candidates_limit": 512, "framing_metadata_limit_bytes": 1 << 20,
             "scope": "Framing records emission only; root must verify complete recovered bytes. Full inventory and original ZIPs remain in the custody artifact. Base64 adds one-third payload size plus bounded line breaks."}
    index_id = save_json(OUT / "portable-exports.json", index)
    print("HG_FINAL21_PORTABLE_INDEX " + json.dumps(
        {"identity": index_id, "items": len(emitted), "framed_items": framed,
         "omitted_items": sum(x["status"] == "omitted" for x in emitted),
         "omission_records_not_logged": sum(x.get("omission_record_logged") is False for x in emitted),
         "payload_bytes": consumed, "framing_metadata_bytes": metadata_bytes}, sort_keys=True))

def main():
    spec = decode(os.environ["FINAL21_SPEC_JSON"])
    validate_spec(spec)
    OUT.mkdir()
    WORK.mkdir()
    before = source_proof(spec)
    save_json(OUT / "source-before.json", before)
    results = []
    for lane in spec["lanes"]:
        try:
            results.append(inspect_lane(spec, lane))
        except Exception as error:
            result = {"schema": 1, "lane": lane["key"], "inspection_complete": False,
                      "native_acceptance_granted": False, **inspection_error(error)}
            save_json(OUT / lane["key"] / "inspection.json", result)
            results.append(result)
    source_after_verified = False
    try:
        after = source_proof(spec)
        require(after["checkout_files"] == before["checkout_files"], "Source bytes changed during replay")
        source_after_verified = True
    except Exception as error:
        after = {"source_after_verified": False, **inspection_error(error)}
    save_json(OUT / "source-after.json", after)
    summary = {"schema": 1, "kind": "fixed_final21_original_evidence_inspection_only",
               "inspection_complete": source_after_verified and all(x.get("inspection_complete") is True for x in results),
               "native_acceptance_granted": False, "source": spec["source"], "helper_commit": os.environ["GITHUB_SHA"],
               "case_inventory_review_blob": spec["case_inventory_review_blob"],
               "mandatory_leaf_count": 21, "root_workflow_count": 8,
               "original_job_conclusions": {lane["key"]: lane["job_conclusion"] for lane in spec["lanes"]},
               "inspection_results": [{"lane": x["lane"], "inspection_complete": x.get("inspection_complete"),
                  "log_custody_complete": x.get("log_custody_complete"),
                  "error_type": x.get("error_type"), "reason": x.get("reason"),
                  "artifact_replays": [{"role": a["role"], "state": a["state"], "zip": a.get("zip"),
                                       "replay_status": a.get("unchanged_replay", {}).get("status")}
                                      for a in x.get("artifacts", [])]} for x in results],
               "source_checkout_clean_before_and_after": source_after_verified,
               "original_actions_log_requests": 0, "spec": spec,
               "scope": ["Every original failure/skip/missing input remains explicit; inspection completion never qualifies native behavior.",
                         "Each complete original ZIP is retained in the90-day custody artifact even if later inspection fails. Successful archive inspections record all-member CRC/hash and post-replay byte checks; any incomplete custody remains explicit.",
                         "Read-only replay uses exact original Python verifier APIs/CLIs only. No collector, JVM, Gradle, Minecraft, display, publishing or ref action.",
                         "Per-artifact bounds are separately reviewed custody limits; restart raw files are streamed whole, not truncated to JSON limits.",
                         "PNG samples are exact optional manual-review candidates; no visual acceptance is manufactured, and failed verifiers may not reach image checks.",
                         "Full original Actions logs are never requested here; fixed already-preserved Git log bytes are separately authenticated and retained.",
                         "Core candidate package is not a public release. Source21, release12+publisher, activation and released-pack operation checks remain distinct."]}
    summary_path = OUT / "inspection-summary.json"
    save_json(summary_path, summary)
    require(summary_path.stat().st_size <= 4 << 20, "Portable overall summary exceeds bound")
    export_frames(spec, summary_path)
    print("HG_FINAL21_INSPECTION_SCOPE " + json.dumps(
        {"inspection_complete": summary["inspection_complete"], "native_acceptance_granted": False,
         "original_conclusions": summary["original_job_conclusions"], "lanes": 21}, sort_keys=True))
    return 0 if summary["inspection_complete"] else 1

if __name__ == "__main__":
    try:
        if len(sys.argv) == 3 and sys.argv[1] == "--replay":
            replay_worker(sys.argv[2])
            raise SystemExit(0)
        raise SystemExit(main())
    except Exception as error:
        # Do not print arbitrary HTTP exception text, signed storage URLs or tokens.
        failure = {"inspection_complete": False, "native_acceptance_granted": False, **inspection_error(error)}
        if OUT.exists():
            save_json(OUT / "inspection-error.json", failure)
        print("HG_FINAL21_INSPECTION_FAILED " + json.dumps(failure, sort_keys=True))
        raise SystemExit(1)
