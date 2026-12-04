"""Read-only inspection of fixed, original Actions artifacts; never native acceptance."""
import base64, collections, hashlib, importlib, json, os, re, shutil, stat, subprocess, sys
from pathlib import Path, PurePosixPath
import urllib.error, urllib.parse, urllib.request
import xml.etree.ElementTree as ET
import zipfile

SPEC = json.loads(os.environ["TERMINAL_SPEC_JSON"])
ROOT = Path("tested-source").resolve()
OUT = Path(os.environ["INSPECTION_OUTPUT"]).resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-release-core-artifact-inspection"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 32 << 20, 16 << 20, 256 << 20, 4096
TOKEN = os.environ["GH_TOKEN"]
REPO = "anjo7778/Hunters-and-Gates"
API = "https://api.github.com/repos/" + REPO
OUT.mkdir(parents=True, exist_ok=True)
WORK.mkdir(parents=True, exist_ok=True)

def require(value, message):
    if not value:
        raise ValueError(message)

def identity(data):
    return {"bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}

def bounded(path, limit=MAX_MEMBER):
    require(path.is_file() and not path.is_symlink(), "Missing or linked original input: " + path.name)
    with path.open("rb") as stream:
        data = stream.read(limit + 1)
    require(len(data) <= limit, "Original input exceeds bound: " + path.name)
    return data

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

OPENER = urllib.request.build_opener(NoRedirect())

def api(path):
    request = urllib.request.Request(API + path, headers={
        "Authorization": "Bearer " + TOKEN, "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "phase6-read-only-original-inspection"})
    with OPENER.open(request, timeout=60) as response:
        raw = response.read(4 * 1024 * 1024 + 1)
    require(len(raw) <= 4 * 1024 * 1024, "API response exceeds bound")
    return json.loads(raw)

def archive_download(artifact, target):
    request = urllib.request.Request(API + "/actions/artifacts/" + str(artifact["id"]) + "/zip",
        headers={"Authorization": "Bearer " + TOKEN, "Accept": "application/vnd.github+json",
                 "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "phase6-read-only-original-inspection"})
    try:
        response = OPENER.open(request, timeout=60)
    except urllib.error.HTTPError as error:
        require(error.code == 302, "Artifact API did not provide its expected redirect")
        location = error.headers.get("Location", "")
        parsed = urllib.parse.urlsplit(location)
        require(parsed.scheme == "https" and parsed.hostname and not parsed.username
                and not parsed.password and parsed.port in (None, 443), "Unsafe archive redirect")
        require(parsed.hostname.endswith((".blob.core.windows.net", ".amazonaws.com",
                                          ".githubusercontent.com")), "Unexpected archive storage host")
        # A fresh request has NO authorization header. Onward redirects are refused.
        response = OPENER.open(urllib.request.Request(location,
            headers={"User-Agent": "phase6-read-only-original-inspection"}), timeout=60)
    else:
        response.close()
        raise ValueError("Artifact API unexpectedly returned a non-redirect response")
    size, digest = 0, hashlib.sha256()
    with response, target.open("wb") as output:
        while True:
            chunk = response.read(min(1024 * 1024, artifact["size"] + 1 - size))
            if not chunk:
                break
            size += len(chunk)
            require(size <= artifact["size"], "Original ZIP exceeds exact API size")
            digest.update(chunk)
            output.write(chunk)
    require(size == artifact["size"] and digest.hexdigest() == artifact["sha256"],
            "Original ZIP size or SHA256 differs from frozen metadata")
    return {"bytes": size, "sha256": digest.hexdigest()}

def inspect_zip(path, destination):
    rows, names, total = [], set(), 0
    destination.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(path) as archive:
        infos = archive.infolist()
        require(0 < len(infos) <= MAX_MEMBERS, "Archive member count exceeds bound")
        for info in infos:
            name = info.filename
            relative = PurePosixPath(name)
            require(name and not relative.is_absolute() and ".." not in relative.parts
                    and "\\" not in name and ":" not in name and "\x00" not in name
                    and relative.as_posix() == name.rstrip("/"),
                    "Unsafe archive member path")
            require(name not in names and not info.flag_bits & 1
                    and not stat.S_ISLNK(info.external_attr >> 16), "Duplicate, encrypted or linked archive member")
            names.add(name)
            require(info.file_size <= MAX_MEMBER, "Archive member exceeds bound")
            total += info.file_size
            require(total <= MAX_TOTAL, "Uncompressed archive exceeds bound")
            if info.is_dir():
                require(info.file_size == 0 and info.CRC == 0, "Directory entry is not empty")
                with archive.open(info) as stream:
                    require(stream.read(1) == b"", "Directory entry contains data")
                (destination / name).mkdir(parents=True, exist_ok=True)
                rows.append({"name": name, "directory": True, "bytes": 0, "crc32": info.CRC})
                continue
            require(not name.lower().endswith((".jar", ".class", ".mca", ".mcc")),
                    "Unexpected runtime/world file in bounded diagnostic artifact")
            with archive.open(info) as stream:
                raw = stream.read(MAX_MEMBER + 1)  # EOF verifies this member's original CRC.
            require(len(raw) == info.file_size, "Archive member length changed")
            target = destination / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(raw)
            rows.append({"name": name, **identity(raw), "crc32": info.CRC})
    return rows

def xml_summary(path):
    raw = bounded(path)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Unexpected XML declaration")
    document = ET.fromstring(raw)
    cases = list(document.iter("testcase"))
    require(len(cases) <= 50000, "XML case count exceeds bound")
    ids = collections.Counter((c.get("classname", ""), c.get("name", "")) for c in cases)
    failures = []
    counts = {"cases": len(cases), "failures": 0, "errors": 0, "skipped": 0}
    for case in cases:
        for tag in ("failure", "error", "skipped"):
            children = list(case.findall(tag))
            if children:
                counts[{"failure": "failures", "error": "errors", "skipped": "skipped"}[tag]] += 1
                if len(failures) < 64:
                    failures.append({"classname": case.get("classname"), "name": case.get("name"),
                        "kind": tag, "message": (children[0].get("message") or children[0].text or "")[:2048]})
    fuel_pair = ("huntersgates:empty", "nativeworkshopconsumesoneownedcrystalandrecoversfuelwitness")
    return {**identity(raw), **counts, "unique_classname_name_pairs": len(ids),
        "fuel_case_occurrences": ids.get(fuel_pair, 0),
        "case_statuses": dict(collections.Counter(c.get("status", "run") for c in cases)),
        "suite_declarations": [dict(s.attrib) for s in document.iter("testsuite")],
        "duplicate_pairs": [{"classname": key[0], "name": key[1], "occurrences": count}
                            for key, count in ids.items() if count > 1],
        "failed_or_skipped_cases": failures,
        "scope": "Actual XML rows; existing duplicate family labels are reported, not silently rejected."}

def marked_json(raw, marker, limit):
    text = raw.decode("utf-8", errors="replace")
    records = []
    # Exact marker token; *_UNAVAILABLE is intentionally not treated as JSON evidence.
    for match in re.finditer(re.escape(marker) + r"(?![A-Z0-9_])", text):
        if len(records) >= 4:
            break
        following = text[match.end():].lstrip()
        try:
            row, end = json.JSONDecoder().raw_decode(following[:limit + 1])
            require(end <= limit and type(row) is dict and type(row.get("schema")) is int and row["schema"] == 1,
                    "Incomplete or unrecognized bounded observation")
            records.append({"status": "complete_schema1_object", "value": row})
        except (ValueError, TypeError, json.JSONDecodeError):
            records.append({"status": "not_a_complete_bounded_schema1_object"})
    return records

def replay_acquisition(kind, extracted):
    module = importlib.import_module("verify_god_acquisition" if kind == "god" else "verify_npc_aegis_acquisition")
    original = extracted / ("god-acquisition" if kind == "god" else "npc-aegis-acquisition")
    directory = WORK / "reconstructed-inputs" / module.WORLD
    directory.mkdir(parents=True, exist_ok=True)
    prefix = "god" if kind == "god" else "npc-aegis"
    mapping = {"native.xml": "gametest-results.xml", "evidence.json": prefix + "-acquisition-evidence.json",
               "fresh-world.marker": "fresh-world.marker", "source-manifest.json": prefix + "-acquisition-source.json"}
    if kind == "god":
        mapping["native-data/god-acquired-inventory.nbt"] = "god-acquired-inventory.nbt"
        for name in module.LEDGERS:
            mapping["native-data/" + name + ".dat"] = "world/data/" + name + ".dat"
    else:
        for name in ("npc-aegis-acquired-inventory.nbt", "npc-aegis-funded-escrow.nbt",
                     "npc-aegis-restored-escrow.nbt", "npc-aegis-restored-ledger.dat"):
            mapping["native-data/" + name] = name
        mapping["native-data/huntersgates_unique_aegis.dat"] = "world/data/huntersgates_unique_aegis.dat"
    missing = []
    for saved, native in mapping.items():
        source = original / saved
        if not source.is_file():
            missing.append(saved)
            continue
        target = directory / native
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(bounded(source))
    result = {"missing_original_inputs": missing, "compiled_bytes_reinspected": False,
              "scope": "Unchanged receipt checks plus independent original source hashing; no JVM or new native acceptance."}
    try:
        shared = importlib.import_module("verify_god_acquisition")
        marker = bounded(original / "fresh-world.marker", 128).decode().strip()
        shared.verify_source_manifest(original / "source-manifest.json", marker, None,
            additional_sources=("addon/gradle.properties",) if kind == "npc" else ())
        manifest = json.loads(bounded(original / "source-manifest.json", 8 << 20))
        verified = 0
        for relative, expected in manifest["source_files"].items():
            source = ROOT / relative
            require(source.is_file() and not source.is_symlink()
                    and source.resolve().is_relative_to(ROOT), "Missing or unsafe original source")
            with source.open("rb") as stream:
                actual = hashlib.file_digest(stream, "sha256").hexdigest()
            require(actual == expected, "Source manifest differs from exact tested checkout: " + relative)
            verified += 1
        result["exact_source_files_hashed"] = verified
        result["source_manifest_validation"] = "complete"
    except (OSError, ValueError, KeyError, TypeError, AssertionError) as error:
        result.update(status="rejected_or_incomplete", source_manifest_validation="unavailable_or_rejected",
                      error_type=type(error).__name__, reason=str(error)[:2048])
        return result
    try:
        replay, _ = module.verify_run(directory, None)
        hosted = json.loads(bounded(original / "result.json"))
        require(hosted.get("source_commit") == SPEC["source_commit"]
                and hosted.get("committed_source_clean") is True
                and hosted.get("workspace_bytes_verified") is True, "Original hosted strict source receipt is missing")
        for key, value in replay.items():
            if key != "workspace_bytes_verified":
                require(hosted.get(key) == value, "Replay differs from original strict receipt: " + key)
        result.update(status="original_receipt_checks_pass", replay=replay,
                      exact_source_files_hashed=verified, hosted_result=hosted)
    except (OSError, ValueError, KeyError, TypeError, AssertionError) as error:
        result.update(status="rejected_or_incomplete", error_type=type(error).__name__,
                      reason=str(error)[:2048])
    return result

def inspect_context(extracted):
    result = {"fuel": [], "npc_phase0": [], "dedicated_npc_keepalive_reply_markers": [],
              "readiness": [], "retention": []}
    for path in extracted.rglob("retention.json"):
        row = json.loads(bounded(path))
        if row.get("kind") == "bounded_postmerge_native_diagnostic_v1":
            require(row.get("source_commit") == SPEC["source_commit"]
                    and row.get("checkout_head") == SPEC["source_commit"]
                    and row.get("tracked_status") == "", "Diagnostic checkout binding differs")
        result["retention"].append({"member": str(path.relative_to(extracted)), "value": row})
    for path in extracted.rglob("fuel-checkpoint-context.scrubbed.log"):
        result["fuel"].append({"member": str(path.relative_to(extracted)),
            "original": identity(bounded(path)), "records": marked_json(bounded(path), "HG_NATIVE_FUEL_PRE_ADVANCE", 4096),
            "scope": "Scrubbed observed values only; native ownership/custody assertions remain authoritative."})
    npc_log = extracted / "npc-aegis-acquisition/latest.scrubbed.log"
    if npc_log.is_file():
        raw = bounded(npc_log, 2 << 20)
        result["npc_phase0"] = marked_json(raw, "HG_NPC_PHASE0_TERMINAL", 8192)
        result["dedicated_npc_keepalive_reply_markers"] = [
            int(value) for value in re.findall(rb"HG_TEST_NATIVE_KEEPALIVE_REPLIES handled=([0-9]{1,19})", raw)[:64]]
        result["npc_log_original"] = identity(raw)
        result["npc_scope"] = "Cached wait snapshots; entrant-trigger intentionally lacks current/elapsed time. Reply counts are native handler calls, not independent pending-state clearance."
    for path in sorted(extracted.glob("*failure*.json")):
        row = json.loads(bounded(path, 128 << 10))
        if "chunks" not in row:
            continue
        require(row.get("source_commit") == SPEC["source_commit"], "Readiness source differs")
        result["readiness"].append({"member": path.name, "original": identity(bounded(path)), "value": row})
    return result

def main():
    require(SPEC.get("ready") is True and SPEC.get("repository") == REPO, "Draft spec is not finalized")
    require(re.fullmatch(r"[0-9a-f]{40}", SPEC.get("source_commit", "")) is not None
            and re.fullmatch(r"[0-9a-f]{40}", SPEC.get("source_tree", "")) is not None, "Missing exact source identity")
    require(type(SPEC.get("run_id")) is int and SPEC["run_id"] > 0, "Missing exact original run")
    artifacts = SPEC["artifacts"]
    require(type(artifacts) is list and len(artifacts) == 1
            and {a["kind"] for a in artifacts} == {"core"}
            and len({a["kind"] for a in artifacts}) == len(artifacts)
            and len({a["id"] for a in artifacts}) == len(artifacts), "Require the single fixed terminal release CORE artifact")
    require(os.environ["GITHUB_REPOSITORY"] == REPO, "Repository context differs")
    source = api("/git/commits/" + SPEC["source_commit"])
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require(source["tree"]["sha"] == SPEC["source_tree"], "Tested source tree differs")
    require([p["sha"] for p in helper["parents"]] == [SPEC["source_commit"]],
            "Inspection workflow must be a single-parent addition on the original tested source")
    require(subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
            == SPEC["source_commit"], "Checkout differs from original tested source")
    sys.path.insert(0, str(ROOT / "tools"))
    shared = importlib.import_module("verify_god_acquisition")
    shared.assert_clean_source(ROOT, SPEC["source_commit"])
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    require(run["head_sha"] == SPEC["source_commit"] and run["event"] == "push"
            and run["path"] == ".github/workflows/powers.yml", "Original run identity differs")
    report = {"schema": 1, "kind": "original_release_core_artifact_inspection_v1", "status": "analysis_only",
              "tested_source": SPEC["source_commit"], "tested_tree": SPEC["source_tree"],
              "original_run": SPEC["run_id"], "inspection_commit": os.environ["GITHUB_SHA"],
              "compiled_byte_reinspection": "Unavailable: canonical artifacts omit .class files. Original hosted strict result remains authoritative.",
              "selected_kinds": sorted(a["kind"] for a in artifacts),
              "uninspected_kinds": sorted({"core", "city", "modern"} - {a["kind"] for a in artifacts}),
              "artifacts": {}, "native_acceptance_granted": False,
              "instrumentation_scope": "This original release source has neither the added phase0 terminal producer nor the TestHunters keepalive reply marker. Empty marker arrays mean no retained instrumentation, not zero native waits or challenges."}
    for artifact in artifacts:
        require(artifact["name"] == "huntersgates-test-results-" + SPEC["source_commit"]
                and type(artifact["id"]) is int and type(artifact["job_id"]) is int
                and type(artifact["size"]) is int and 0 < artifact["size"] <= MAX_ZIP
                and re.fullmatch(r"[0-9a-f]{64}", artifact["sha256"]) is not None, "Invalid frozen artifact metadata")
        meta = api("/actions/artifacts/" + str(artifact["id"]))
        job = api("/actions/jobs/" + str(artifact["job_id"]))
        require(meta["id"] == artifact["id"] and meta["name"] == artifact["name"]
                and meta["size_in_bytes"] == artifact["size"]
                and meta["digest"] == "sha256:" + artifact["sha256"] and not meta["expired"]
                and meta["workflow_run"]["id"] == SPEC["run_id"]
                and meta["workflow_run"]["head_sha"] == SPEC["source_commit"], "Artifact API identity differs")
        require(job["run_id"] == SPEC["run_id"] and job["name"] == "build-and-test"
                and job["status"] == "completed" and job["conclusion"] == artifact["job_conclusion"],
                "Original job is not the frozen terminal result")
        require("head_sha" not in job or job["head_sha"] == SPEC["source_commit"],
                "Terminal job head differs from the tested source")
        temporary = WORK / (artifact["kind"] + ".zip")
        archive_identity = archive_download(artifact, temporary)
        extracted = WORK / ("extracted-" + artifact["kind"])
        members = inspect_zip(temporary, extracted)
        shutil.copyfile(temporary, OUT / (artifact["kind"] + ".original.zip"))
        (OUT / (artifact["kind"] + ".members.json")).write_text(json.dumps(members, indent=2) + "\n")
        detail = {"api": {key: meta.get(key) for key in ("id", "name", "size_in_bytes", "digest", "expired", "created_at", "expires_at", "workflow_run")},
                  "original_job": {"id": job["id"], "name": job["name"], "conclusion": job["conclusion"]},
                  "original_zip": archive_identity, "crc_verified_members": len(members),
                  "xml": {str(p.relative_to(extracted)): xml_summary(p) for p in sorted(extracted.rglob("*.xml"))},
                  "context": inspect_context(extracted)}
        # Prior qualified originals: manifest61d532fbef4e5689d3e40ca5e65de4c9fcaa8314;
        # root reviewf4f68d3e274ab51f42cf4c276f1155eab334636a. This release preserves that test inventory.
        required_xml = {
            "city": {"native.xml": 1052},
            "modern": {"full-native.xml": 1111, "without-society.xml": 681},
            "core": {"gametest-world/gametest-results.xml": 1011,
                     "gametest-without-society/gametest-results.xml": 595},
        }[artifact["kind"]]
        detail["required_xml_record_counts"] = required_xml
        detail["missing_required_xml"] = [name for name in required_xml if name not in detail["xml"]]
        if artifact["job_conclusion"] == "success":
            require(not detail["missing_required_xml"], "Successful original job is missing native XML")
            require(all(detail["xml"][name]["cases"] == expected for name, expected in required_xml.items()),
                    "Successful original job is missing its source-established native XML records")
            for row in detail["xml"].values():
                require(row["failures"] == row["errors"] == row["skipped"] == 0
                        and set(row["case_statuses"]).issubset({"run", "pass", "passed"})
                        and all(suite.get(key, "0") == "0" for suite in row["suite_declarations"]
                                for key in ("errors", "failures", "skipped", "disabled")),
                        "Successful original job contains rejected XML rows or suite declarations")
            if artifact["kind"] == "city":
                require(detail["xml"]["native.xml"]["cases"] == 1052
                        and detail["xml"]["native.xml"]["fuel_case_occurrences"] == 1,
                        "Successful CITY must retain all1052 original rows and exactly one original fuel case")
            if artifact["kind"] == "core":
                units = [row for name, row in detail["xml"].items() if name.startswith("test-results/test/TEST-")]
                require(units and sum(row["cases"] for row in units) == 951,
                        "Successful CORE must retain all951 original ordinary unit records")
        if artifact["kind"] == "core":
            detail["acquisition_replays"] = {kind: replay_acquisition(kind, extracted) for kind in ("god", "npc")}
            if artifact["job_conclusion"] == "success":
                require(all(r["status"] == "original_receipt_checks_pass" for r in detail["acquisition_replays"].values()),
                        "Successful original CORE did not reproduce its strict original receipt checks")
        report["artifacts"][artifact["kind"]] = detail
        (OUT / "inspection.json").write_text(json.dumps(report, indent=2) + "\n")
    shared.assert_clean_source(ROOT, SPEC["source_commit"])
    report["status"] = "inspection_complete_native_failures_preserved"
    portable_zip_total = sum(row["original_zip"]["bytes"] for row in report["artifacts"].values())
    report["portable_original_zip_export"] = {
        "limit_bytes": 4 << 20, "selected_zip_bytes": portable_zip_total,
        "eligible": portable_zip_total <= 4 << 20,
        "completion_requires_all_end_markers": True,
    }
    encoded = (json.dumps(report, indent=2) + "\n").encode()
    require(len(encoded) <= 2 << 20, "Inspection report exceeds bound")
    (OUT / "inspection.json").write_bytes(encoded)
    print(json.dumps({"kind": report["kind"], "status": report["status"], "report": identity(encoded),
        "tested_source": report["tested_source"], "run": report["original_run"],
        "native_acceptance_granted": False}, indent=2))
    # Bounded portable exact bytes for independent remote readback; original ZIPs remain in the output artifact.
    if len(encoded) <= 256 << 10:
        print("HG_ORIGINAL_INSPECTION_JSON_BASE64_BEGIN")
        portable = base64.b64encode(encoded).decode("ascii")
        for start in range(0, len(portable), 1024):
            print(portable[start:start + 1024])
        print("HG_ORIGINAL_INSPECTION_JSON_BASE64_END")
    else:
        print("HG_ORIGINAL_INSPECTION_PORTABLE_OMITTED report_exceeds_256_KiB")

    # Export only the already-verified original ZIP bytes, with a total 4 MiB cap.
    # Readers must verify each hash/size and require its matching end marker.
    if portable_zip_total <= 4 << 20:
        for artifact in SPEC["artifacts"]:
            kind = artifact["kind"]
            raw = bounded(OUT / (kind + ".original.zip"), 4 << 20)
            require(identity(raw) == report["artifacts"][kind]["original_zip"],
                    "Original ZIP changed before bounded portable export")
            header = {"kind": kind, "artifact_id": artifact["id"], **identity(raw)}
            print("HG_ORIGINAL_ZIP_BASE64_BEGIN " + json.dumps(header, sort_keys=True))
            portable = base64.b64encode(raw).decode("ascii")
            for start in range(0, len(portable), 1024):
                print(portable[start:start + 1024])
            print("HG_ORIGINAL_ZIP_BASE64_END " + json.dumps(
                {"kind": kind, "artifact_id": artifact["id"]}, sort_keys=True))
    else:
        print("HG_ORIGINAL_ZIP_PORTABLE_OMITTED " + json.dumps(
            {"selected_zip_bytes": portable_zip_total, "limit_bytes": 4 << 20}))

if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        # Never print an HTTP exception URL: storage URLs carry temporary signatures.
        failure = {"kind": "original_artifact_inspection_failure", "error_type": type(error).__name__,
                   "http_status": getattr(error, "code", None), "native_acceptance_granted": False}
        (OUT / "inspection-failure.json").write_text(json.dumps(failure, indent=2) + "\n")
        print(json.dumps(failure))
        raise SystemExit(1)
