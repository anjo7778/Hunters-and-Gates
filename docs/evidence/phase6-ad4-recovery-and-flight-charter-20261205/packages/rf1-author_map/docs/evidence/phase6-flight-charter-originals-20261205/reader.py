"""Prepare fixed fc1 push Journey whole-report and optional-watchdog custody; terminal identity/outcome unbound; never native qualification."""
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
OUT = Path("journey-movement-originals").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-journey-movement-originals"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    "addon/src/clientTest/java/com/huntersandgates/test/client/JourneyMovementChunkObservation.java": "78508af7bbdd063e65d55f117c8c87765bef8a77",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementPacketMixin.java": "8921f0c7e015d27d747836f179f98815dfe116da",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementEntityMixin.java": "9c718fc6d39fbd24c9424425a83d78b4e0d5ba69",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementLevelMixin.java": "65f30a16bcf6f5fcc80e9c9680e3777954dee294",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementChunkCacheMixin.java": "7425d6680dfe6ec7cf2cdb7e1f3507b6bddb44cb",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyMovementMixinPlugin.java": "d5b1f091577e4aabc40fbaf5f23a3ca89350d659",
    "addon/src/clientTest/resources/huntersgates.client_test.journey_movement_observation.mixins.json": "8c8f220af1f898e49f019323e84520fa8dc1c65e",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java": "6d5b5b06f58ade59914fe70a767f36197294a423",
    "addon/src/clientTest/resources/META-INF/neoforge.mods.toml": "f314147760e6c2dace66646de329a5962b8b41d1",
    ".github/workflows/modern-world.yml": "84b0c23d80a6663a253d389ebda7ca4f2ba0026d",
    "tools/verify_modern_journeys.py": "1f477cf9b994b527462edb7785f4c31883420d8d",
    "tools/verify_modern_smoke.py": "ae496a0200738c546a8c8483b4f865632c81ba1b",
    "tools/verify_client_smoke.py": "bed659d55236c1bc7afaf86a434a92ac7ca7a156",
    "addon/src/clientTest/java/com/huntersandgates/test/client/CityFixtureWatchdog.java": "51b81ffbce4cef0592883dd8b83452911d64b19b",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernRoadJourneys.java": "9522db4133bb700a66edba92a4c1aa8e70c7b3f4",
    "addon/src/main/java/com/huntersandgates/transport/vehicle/RoadTrafficServer.java": "33be2c873a69e71acb3f0742ea6096b9e16545f8",
    "addon/src/clientTest/java/com/huntersandgates/test/client/JourneyVehicleTickingObservation.java": "949faf4d027e983e7953ed5072405f9d0c8f87d4",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyVehicleTickMixin.java": "0467fbbc1320e8741163a9eba3f68f0bad69aa84",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyVehicleLifecycleMixin.java": "db62b4a2760f7733440885617efed90b10d65ea3",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/JourneyVehicleRoadLookupMixin.java": "7ab644243ccd4fd865a0d1a2942b9e4553cb34ad",
    ".github/workflows/powers.yml": "f66285dab3a0d8aa2d68dff32a2492df31d11fdb",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java": "a55c80e21fcf5bb0a85456c9d67cdae8fafbed87",
    "addon/src/clientTest/java/com/huntersandgates/test/client/JourneyCharterAvailabilityObservation.java": "d0233eff24a49df5fe9d6d4456c0ecd818f4ba8c",
    "addon/build.gradle": "b1f431953a5b49d5bac512632f17d335a1914977",
    ".github/workflows/phase6-combined157af-journey-charter-observation.yml": "21634ce81d55353d93235d8c456428bbf178dfe0",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailAdmissionBoundaryObservationMixin.java": "fe6c4225c6a822ad851e24bd97267ede279a3c1b",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailSimulatorRideObservationMixin.java": "6d60bb436bb3d74c3ff3c5b1348697c89fa13a1b",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailProtocolObservationPlugin.java": "10e680bf7d391fe6d6a1fdae3db587097cd0f519",
    "addon/src/clientTest/resources/huntersgates.client_test.rail_protocol_observation.mixins.json": "d17e7e20f3c598a6bac1658c4ba4827b7f7007ab",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RailAdmissionBoundaryObservation.java": "69953c987e45ccec72e859372326875db6fd88bd",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RailPassengerProtocolObservation.java": "e8b763fb13f8b6d934776aee0b91d63b4056c632",
    "addon/src/clientTest/java/com/huntersandgates/test/client/RailBoardingControllerObservation.java": "5ec8fcef1238577d08e899420fa7e8dca94e80b6",
    ".github/workflows/phase6-journey-rail-admission-controller.yml": "c98d08af8c4aa9dca644272957901d8fdc1e25c8",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailPacketContentAccess.java": "bd3868263c25d3692e9b3499da4ad77f2f6fd4bf",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailTicketAdmissionObservationMixin.java": "72436487192a08f1359043fcc698c80a9c5258bf",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailExitObservationMixin.java": "8af282ed1d18c5363b22c8dab3ea23d6cf8f62b1",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailNativeProtocolObservationMixin.java": "87b2b8dc610abf87df364d934b1272f2353c27ba",
    "addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailPacketDispatchObservationMixin.java": "a5075be89d476b4875df0377739dc549cd2b0d1b",
    ".github/workflows/phase6-journey-rider-input.yml": "dd7b569c7c7618d6c29168c8df91d3fe64426e29",
    "addon/src/main/java/com/huntersandgates/transport/service/PrivateAirService.java": "f61ad89330e192bd3a483a2dc801cd69fbb734e6",
    "addon/src/clientTest/java/com/huntersandgates/test/client/ModernSlowTickObservation.java": "af646ba4f1d3cbf61b0d08145afc2912322e151e",
    ".github/workflows/phase6-flight-charter-observations.yml": "00aeefc2c8a5ec2b62976f37fdcbbae9bb2eb803"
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
    "source_commit": "9038074f33fff741ebacb11b3d75c119d7d33cff",
    "source_tree": "f43c0dc9216c4a9677723c0f0363bc61a27842ed",
    "event_head": "9038074f33fff741ebacb11b3d75c119d7d33cff",
    "source_parent": "ad4e80d58376cf4ca5306a96729d7fa7132cdb66",
    "source_role": "push_head",
    "source_event": "push",
    "source_branch": "diagnostic/phase6-flight-charter-observations-20261205",
    "source_workflow": ".github/workflows/phase6-flight-charter-observations.yml",
    "run_id": 47577552331,
    "run_attempt": 1,
    "run_terminal_required": True,
    "run_conclusion": None,
    "job_id": 145854239599,
    "job_name": "rendered-journeys",
    "job_conclusion": None,
    "artifact_id": None,
    "artifact_name": None,
    "artifact_bytes": None,
    "artifact_sha256": None,
    "expected_seed": 24,
    "expected_country_size": 1024,
    "helper_branch": "diagnostic/phase6-flight-charter-originals-20261205",
    "helper_parent": "9038074f33fff741ebacb11b3d75c119d7d33cff"
}

def validate_spec():
    require(type(SPEC.get("schema")) is int and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(all(SPEC.get(key) == value and type(SPEC.get(key)) is type(value) for key, value in FIXED.items()),
            "Fixed original journey specification differs")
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

REPORT_LIMIT = 16 << 20
PNG_LIMIT = 2 << 20
SELECTED = (
    ("result.json", "original-result.json.gz", 16777216, "original_report", None, True),
    ("diagnostic-watchdog-modern-smoke.txt", "original-watchdog-modern-smoke.txt", 1048576, "original_watchdog", None, False),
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

def derive_protocol_export(original, result_summary):
    """Preserve the whole existing observer value; never choose, cap or rewrite its fields."""
    key = "journey_movement_chunk_observation"
    parsed = type(original) is dict
    present = key in original if parsed else None
    source_report = result_summary.get("original_report_identity")
    document = {"schema": 1, "kind": "derived_whole_journey_movement_report_section",
                "source_commit": SPEC["source_commit"], "original_report": source_report,
                "report_parse_available": parsed, "section_key": key, "section_present": present,
                "scope": "Whole value from the original report, with no event/field selection or truncation. This is derived JSON, not an original archive member. Missing or unavailable observer data does not prove absent native calls; original snapshot age, caps and fallback fields remain authoritative."}
    if present:
        document["section"] = original[key]
    raw = (json.dumps(document, indent=2, allow_nan=False) + "\n").encode("utf-8")
    output = "derived-movement-sections.json.gz"
    row = {"output": output, "role": "derived_whole_original_report_section",
           "section_key": key, "source_report": source_report, "report_parse_available": parsed,
           "section_present": present, "limit": REPORT_LIMIT, "original": identity(raw)}
    if len(raw) > REPORT_LIMIT:
        row.update(status="portable_omitted", reason="derived_export_bound")
        return row, None
    payload = gzip.compress(raw, compresslevel=9, mtime=0)
    require(gzip.decompress(payload) == raw, "Derived section compression is not lossless")
    (OUT / output).write_bytes(payload)
    row.update(payload=identity(payload), payload_format="gzip", retained_in_inspection_artifact=True)
    if len(payload) > PORTABLE_TOTAL:
        row.update(status="portable_omitted", reason="compressed_export_bound", compressed_limit=PORTABLE_TOTAL)
        return row, None
    row.update(status="retained_in_inspection_artifact", portable_completion_requires_end_marker=True)
    return row, (output, payload, raw, "gzip")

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
    require(SPEC["source_role"] == "push_head" and SPEC["source_commit"] == SPEC["event_head"],
            "Original source is not the fixed push head")
    require(original_commit["sha"] == SPEC["source_commit"] and original_commit["tree"]["sha"] == SPEC["source_tree"],
            "Original push-source API tree differs")
    require([p["sha"] for p in original_commit["parents"]] == [SPEC["source_parent"]],
            "Original push-source sole parent differs")
    require(helper["sha"] == os.environ["GITHUB_SHA"] and [p["sha"] for p in helper["parents"]] == [SPEC["helper_parent"]],
            "Inspector is not an exact single-parent child of the original push source")
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    job = api("/actions/jobs/" + str(SPEC["job_id"]))
    artifact = api("/actions/artifacts/" + str(SPEC["artifact_id"]))
    require(run["id"] == SPEC["run_id"] and run["head_sha"] == SPEC["event_head"] and run["event"] == SPEC["source_event"]
            and run["run_attempt"] == SPEC["run_attempt"] and run["head_branch"] == SPEC["source_branch"]
            and run["path"] == SPEC["source_workflow"] and SPEC["run_terminal_required"] is True
            and run["status"] == "completed" and run["conclusion"] == SPEC["run_conclusion"],
            "Original terminal push run identity or conclusion differs")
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
                        ("original-artifact-api.json", artifact), ("original-source-api.json", original_commit),
                        ("inspection-commit-api.json", helper)):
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
            result_summary.update({key: original.get(key) for key in ("schema", "status", "source_commit", "recorded_at", "current_step", "error", "fixture")})
            result_summary["source_matches"] = original.get("source_commit") == SPEC["source_commit"]
            result_summary["fixture_matches"] = original.get("fixture") == "modern_complete"
            result_summary["failure_status_matches"] = original.get("status") == "failed"
        except (ValueError, TypeError, UnicodeError):
            original = None
            result_summary["summary_unavailable"] = "Invalid original UTF-8 JSON or explicit16MiB report bound exceeded; complete original remains in retained ZIP."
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
        selected.append(row)
        items.append((output_name, payload, raw, "gzip" if compress else "raw"))
    derived_observer, derived_item = derive_protocol_export(original, result_summary)
    if derived_item is not None:
        items.append(derived_item)
    check_originals(destination, members)
    require(identity(read_bounded(OUT / "original.zip", MAX_ZIP)) == zip_identity, "Original ZIP changed during inspection")
    require(source_proof() == source_rows, "Original source changed during inspection")
    summary = {"schema": 1, "kind": "original_failed_journey_movement_chunk_report_custody_only",
               "inspection_complete": True, "native_acceptance_granted": False,
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "event_head": SPEC["event_head"], "source_parent": SPEC["source_parent"], "source_role": SPEC["source_role"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_run_snapshot": {"status": run["status"], "conclusion": run["conclusion"],
                                         "terminal_required": True, "scope": "The fixed original push run and exact journey job must match their terminal-bound conclusions; original_steps preserves each actual step outcome."},
               "original_job_conclusion": job["conclusion"], "original_steps": job.get("steps", []),
               "original_zip": zip_identity, "original_zip_retained_in_inspection_artifact": "original.zip",
               "members": members, "all_member_crcs_checked": True,
               "canonical_collector_report_sources": source_rows, "original_result_summary": result_summary,
               "all_original_member_hashes_unchanged_after_inspection": True,
               "original_zip_hash_unchanged_after_inspection": True, "source_checkout_clean_before_and_after": True,
               "selected_original_exports": selected, "derived_observer_export": derived_observer,
               "portable_aggregate_payload_limit": PORTABLE_TOTAL,
               "archive_limits": {"zip": MAX_ZIP, "member": MAX_MEMBER, "expanded": MAX_TOTAL, "members": MAX_MEMBERS},
               "archive_limit_provenance": "Unchanged reviewed original-archive bounds; original report uses the same16MiB member ceiling.",
               "strict_replay": {"status": "not_requested", "executed": False,
                                  "scope": "No verifier, collector, native task or original job-log request is executed by this custody reader."},
               "scope": ["The original result and original strict-step outcome remain unchanged.",
                         "No JVM, Gradle, native rerun, fixture collection, verifier replay, original job-log request, release or ref write.",
                         "All archive members retain original bytes and CRC/hash custody; no selected member is synthesized.",
                         "The complete original report is transported as lossless gzip with original and compressed identities kept separate.",
                         "The existing journey_movement_chunk_observation value is exported whole as separately identified derived JSON; no field or event is truncated.",
                         "No PNG payload is requested. All original PNG members still receive complete ZIP CRC/hash custody and remain in the retained original ZIP.",
                         "The fixed fc1 push source, run 47577552331, job 145854239599 and attempt 1 are registered, but terminal conclusions, artifact identity and root original-log custody remain unbound. This ready-false preparation makes no original request and cannot be activated by a ready-only edit; terminal fill and actual-outcome compatibility require separate review.",
                         "The original checkout is fixed source 9038074f33fff741ebacb11b3d75c119d7d33cff with sole parent ad4e80d58376cf4ca5306a96729d7fa7132cdb66. This inspection helper must be a sole child of that original push source; no PR test-merge role is claimed.",
                         "The fc1 source retains the charter and three rail observation flags and forwards modernSlowTickObservation. The complete original report preserves all original fields, including direct eligibility values, normal/terminal sampler snapshots and encoded scalar rows, opaquely. No new parser, selector or derived schema is introduced; absence, staleness, caps and refusal remain explicit.",
                         "The complete raw report retains native_waits, runtime_cost, memory and movement observation values exactly as published; snapshot staleness and omissions remain authoritative.",
                         "The optional watchdog is the exact CityFixtureWatchdog MODERN output path. Its absence remains explicit; no diagnostic is synthesized.",
                         "Complete original ZIP remains under the always-upload90-day path even if portable outputs are omitted or a later inspection error occurs.",
                         "Once this original journey ZIP is consumed, no full21 or other reader may download it again for this source."]}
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
