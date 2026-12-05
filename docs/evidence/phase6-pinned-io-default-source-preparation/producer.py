"""Fixed primary Java-source recovery from the exact historical NeoForge source archive.
No application/GameTest/native execution, original log/artifact request or acceptance replay.
"""
import base64, hashlib, json, os, re, shutil, signal, stat, subprocess, sys, threading, time
from pathlib import Path, PurePosixPath
import urllib.error, urllib.parse, urllib.request
import zipfile

SPEC = json.loads(os.environ["IO_SOURCE_INSPECTION_SPEC_JSON"])
ROOT = Path("tested-source").resolve()
OUT = Path("native-io-source-inspection").resolve()
WORK = Path("pinned-io-source-project").resolve()
REPO = "anjo7778/Hunters-and-Gates"
API = "https://api.github.com/repos/" + REPO
TOKEN = os.environ["GH_TOKEN"]
OUT.mkdir(parents=True, exist_ok=True)

def require(value, message):
    if not value:
        raise ValueError(message)

def identity(data):
    return {"bytes": len(data), "sha256": hashlib.sha256(data).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(data)).encode("ascii") + b"\0" + data).hexdigest()}

def bounded(path, limit):
    require(path.is_file() and not path.is_symlink(), "Missing or linked fixed input")
    with path.open("rb") as stream:
        data = stream.read(limit + 1)
    require(len(data) <= limit, "Fixed input exceeds bound")
    return data

def file_identity(path):
    size = path.stat().st_size
    digest = hashlib.sha256()
    git = hashlib.sha1(b"blob " + str(size).encode("ascii") + b"\0")
    seen = 0
    with path.open("rb") as stream:
        while chunk := stream.read(1 << 20):
            seen += len(chunk)
            digest.update(chunk)
            git.update(chunk)
    require(seen == size, "Input changed while hashing")
    return {"bytes": size, "sha256": digest.hexdigest(), "git_blob": git.hexdigest()}

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

OPENER = urllib.request.build_opener(NoRedirect())

def api(path):
    request = urllib.request.Request(API + path, headers={
        "Authorization": "Bearer " + TOKEN, "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "phase6-read-only-class-inspection"})
    with OPENER.open(request, timeout=60) as response:
        raw = response.read((4 << 20) + 1)
    require(len(raw) <= 4 << 20, "API response exceeds bound")
    return json.loads(raw)

def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()

def safe_relative(name):
    p = PurePosixPath(name)
    require(isinstance(name, str) and name and not p.is_absolute()
            and ".." not in p.parts and "\\" not in name and ":" not in name
            and not any(ord(c) < 32 or ord(c) == 127 for c in name)
            and p.as_posix() == name and len(name) <= SPEC["limits"]["source_path_chars"],
            "Unsafe fixed relative path")
    return p

def verify_source(report):
    require(SPEC["ready"] is True and SPEC["repository"] == REPO
            and os.environ["GITHUB_REPOSITORY"] == REPO
            and os.environ["GITHUB_EVENT_NAME"] == "push"
            and os.environ["GITHUB_REF"] == "refs/heads/" + SPEC["helper_branch"],
            "Wrong fixed source or isolated invocation")
    require(SPEC["helper_parent"] == SPEC["source_commit"], "Unexpected helper-parent contract")
    require(len(SPEC["source_pins"]) == 8 and len(SPEC["members"]) == 20
            and len(SPEC["materialization"]["project_files"]) == 3
            and len(SPEC["materialization"]["copy_wrapper"]) == 3, "Fixed selector/project cardinality differs")
    source = api("/git/commits/" + SPEC["source_commit"])
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require(source["tree"]["sha"] == SPEC["source_tree"]
            and [p["sha"] for p in source["parents"]] == SPEC["source_parents"]
            and [p["sha"] for p in helper["parents"]] == [SPEC["helper_parent"]],
            "Wrong actual source tree or ordered parents")
    require(git("rev-parse", "HEAD") == SPEC["source_commit"]
            and git("rev-parse", "HEAD^{tree}") == SPEC["source_tree"]
            and git("status", "--porcelain", "--untracked-files=all") == "",
            "Source checkout differs or is dirty")
    for pin in SPEC["source_pins"]:
        path = ROOT / str(safe_relative(pin["path"]))
        data = bounded(path, 2 << 20)
        facts = identity(data)
        require(facts["bytes"] == pin["bytes"] and facts["git_blob"] == pin["git_blob"],
                "Fixed source pin differs")
        report["source_files"].append({"path": pin["path"], **facts})
    inventory = json.loads(bounded(ROOT / "docs/evidence/phase6-landmark-work-observation-2be1a446/pinned-source-inventory.json", 64 << 10))
    io_manifest = json.loads(bounded(ROOT / "docs/evidence/phase6-readiness-failure-observation-2be1a446/pinned-source-manifest.json", 64 << 10))
    require(inventory["pinned_archive"]["bytes"] == SPEC["archive"]["bytes"]
            and inventory["pinned_archive"]["sha256"] == SPEC["archive"]["sha256"]
            and io_manifest["archive_sha256"] == SPEC["archive"]["sha256"],
            "Historical pinned archive identities disagree")
    known = {}
    for row in inventory["pinned_source_files"]:
        known[row["path"]] = {"bytes": row["bytes"], "sha256": row["sha256"]}
    for row in io_manifest["files"]:
        value = {"bytes": row["size"], "sha256": row["sha256"]}
        require(row["member"] not in known or known[row["member"]] == value,
                "Historical source-member identities disagree")
        known[row["member"]] = value
    for fixed in SPEC["members"]:
        if fixed["expected"] is not None:
            require(known.get(fixed["member"]) == fixed["expected"], "Unknown or altered expected member pin")
    props = bounded(ROOT / "addon/gradle.properties", 4096).decode("utf-8", "strict")
    build = bounded(ROOT / "addon/build.gradle", 2 << 20).decode("utf-8", "strict")
    wrapper = bounded(ROOT / "addon/gradle/wrapper/gradle-wrapper.properties", 4096).decode("utf-8", "strict")
    require(re.search(r"(?m)^minecraft_version=1\.21\.1$", props)
            and re.search(r"(?m)^neo_version=21\.1\.259$", props)
            and "id 'net.neoforged.moddev' version '2.0.149'" in build,
            "Pipeline versions differ from the actual source")
    require("distributionUrl=https\\://services.gradle.org/distributions/gradle-9.2.1-bin.zip" in wrapper
            and "distributionSha256Sum=" + SPEC["materialization"]["gradle_distribution_sha256"] in wrapper,
            "Gradle distribution pin differs")
    report["source_binding_verified"] = True

def prepare_project(report):
    require(not WORK.exists(), "Isolated source project already exists")
    WORK.mkdir()
    rows = []
    for entry in SPEC["materialization"]["project_files"]:
        path = WORK / str(safe_relative(entry["path"]))
        data = entry["text"].encode("utf-8")
        require(identity(data) == {"bytes": entry["size_bytes"], "sha256": entry["sha256"], "git_blob": entry["git_blob"]},
                "Isolated source-project bytes differ")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        rows.append({"path": entry["path"], **identity(data)})
    pins = {row["path"]: row for row in SPEC["source_pins"]}
    for entry in SPEC["materialization"]["copy_wrapper"]:
        source = ROOT / str(safe_relative(entry["source"]))
        target = WORK / str(safe_relative(entry["target"]))
        raw = bounded(source, 1 << 20)
        facts = identity(raw)
        pin = pins[entry["source"]]
        require(facts["bytes"] == pin["bytes"] and facts["git_blob"] == pin["git_blob"], "Copied wrapper pin differs")
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(raw)
        if entry["target"] == "gradlew":
            target.chmod(0o755)
        rows.append({"path": entry["target"], "source_path": entry["source"], **facts})
    report["isolated_project_files"] = rows

def materialize_sources(report):
    command = SPEC["materialization"]["command"]
    require(command == ["bash", "gradlew", "--no-daemon", "--max-workers=2",
                        "--console=plain", ":createMinecraftArtifacts"],
            "Unexpected source-only command")
    require(SPEC["host"] == "ubuntu" and os.name == "posix", "Source pipeline requires the reviewed POSIX process group")
    environment = {key: os.environ[key] for key in
                   ("PATH", "JAVA_HOME", "HOME", "LANG", "LC_ALL", "TMPDIR", "USER", "LOGNAME", "SHELL", "TZ", "CI")
                   if key in os.environ}
    environment["GRADLE_USER_HOME"] = str(WORK / "gradle-home")
    # No GitHub/Actions token, JAVA_TOOL_OPTIONS, JDK_JAVA_OPTIONS, GRADLE_OPTS or CLASSPATH reaches the child.
    target = OUT / "dependency-source-materialization.log"
    cap = SPEC["limits"]["materialization_log_bytes"]
    row = {"command": command, "working_directory_scope": "isolated dependency project outside tested-source",
           "timeout_seconds": SPEC["limits"]["materialization_seconds"], "output_cap_bytes": cap,
           "target_game_or_test_executed": False, "timed_out": False, "overflow": False,
           "reader_error": None, "eof": False, "bytes_retained": 0, "return_code": None,
           "process_stopped": False, "reader_stopped": False, "duration_nanos": None}
    report["materialization"] = row
    process = None
    reader = None
    began = time.monotonic_ns()
    def stop_group():
        if process is not None:
            try:
                os.killpg(process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
    try:
        process = subprocess.Popen(command, cwd=WORK, env=environment, stdin=subprocess.DEVNULL,
                                   stdout=subprocess.PIPE, stderr=subprocess.STDOUT, start_new_session=True)
        def drain():
            try:
                with target.open("wb") as output:
                    while True:
                        chunk = process.stdout.read(65536)
                        if not chunk:
                            row["eof"] = True
                            break
                        remaining = cap - row["bytes_retained"]
                        keep = chunk[:max(0, remaining)]
                        output.write(keep)
                        row["bytes_retained"] += len(keep)
                        if len(chunk) > remaining:
                            row["overflow"] = True
                            stop_group()
                            break
            except Exception as error:
                row["reader_error"] = type(error).__name__
                stop_group()
            finally:
                process.stdout.close()
        reader = threading.Thread(target=drain, daemon=True)
        reader.start()
        try:
            row["return_code"] = process.wait(timeout=SPEC["limits"]["materialization_seconds"])
        except subprocess.TimeoutExpired:
            row["timed_out"] = True
            stop_group()
            row["return_code"] = process.wait(timeout=SPEC["limits"]["shutdown_seconds"])
        reader.join(timeout=SPEC["limits"]["shutdown_seconds"])
        if reader.is_alive():
            stop_group()
            reader.join(timeout=SPEC["limits"]["shutdown_seconds"])
    finally:
        if process is not None and process.poll() is None:
            stop_group()
            try:
                process.wait(timeout=SPEC["limits"]["shutdown_seconds"])
            except subprocess.TimeoutExpired:
                pass
        if reader is not None and reader.is_alive():
            stop_group()
            reader.join(timeout=SPEC["limits"]["shutdown_seconds"])
        row["process_stopped"] = process is not None and process.poll() is not None
        row["reader_stopped"] = reader is not None and not reader.is_alive()
        row["duration_nanos"] = time.monotonic_ns() - began
    require(row["process_stopped"] and row["reader_stopped"], "Source process/output reader did not stop")
    if target.is_file():
        row["log"] = {**file_identity(target), "retained_path": target.relative_to(OUT).as_posix()}
    require(not row["timed_out"] and not row["overflow"] and row["reader_error"] is None
            and row["eof"] and row["return_code"] == 0, "Dependency source pipeline did not complete")
    require(SPEC["materialization"]["result"] == "build/moddev/artifacts/neoforge-21.1.259-sources.jar", "Wrong fixed result path")
    generated = WORK / SPEC["materialization"]["result"]
    require(generated.resolve().is_relative_to(WORK)
            and all(not parent.is_symlink() for parent in (generated, generated.parent, generated.parent.parent, generated.parent.parent.parent)),
            "Generated source archive escapes the isolated project")
    raw = bounded(generated, SPEC["limits"]["archive_bytes"])
    inputs = OUT / "inputs"
    inputs.mkdir()
    destination = inputs / SPEC["archive"]["filename"]
    destination.write_bytes(raw)
    facts = identity(raw)
    report["materialized_archive"] = {**facts, "retained_path": destination.relative_to(OUT).as_posix(),
                                      "verified_against_historical_pin": False}
    require(facts["bytes"] == SPEC["archive"]["bytes"] and facts["sha256"] == SPEC["archive"]["sha256"],
            "Materialized archive differs from exact historical primary input")
    report["materialized_archive"]["verified_against_historical_pin"] = True
    return destination

def inspect_sources(archive_path, report):
    manifest = []
    selected = {row["member"]: row for row in SPEC["members"]}
    require(len(selected) == len(SPEC["members"]), "Duplicate fixed source selector")
    selected_bytes = {}
    with zipfile.ZipFile(archive_path) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= SPEC["limits"]["central_entries"], "Source archive member count exceeds bound")
        names = set()
        expanded = 0
        for item in entries:
            name = item.filename
            normalized = name[:-1] if name.endswith("/") else name
            p = PurePosixPath(name)
            require(item.orig_filename == name and name and len(name) <= SPEC["limits"]["source_path_chars"]
                    and not p.is_absolute() and ".." not in p.parts and "\\" not in name and ":" not in name
                    and not any(ord(c) < 32 or ord(c) == 127 for c in name)
                    and p.as_posix() == normalized and name not in names
                    and not item.flag_bits & 1 and not stat.S_ISLNK(item.external_attr >> 16),
                    "Unsafe or ambiguous source archive member")
            require(0 <= item.file_size <= SPEC["limits"]["member_bytes"], "Source archive member exceeds bound")
            names.add(name)
            expanded += item.file_size
        require(expanded <= SPEC["limits"]["expanded_bytes"], "Source archive expanded bound exceeded")
        for item in entries:
            size = 0
            sha = hashlib.sha256()
            git_hash = hashlib.sha1(b"blob " + str(item.file_size).encode("ascii") + b"\0")
            pieces = [] if item.filename in selected else None
            with archive.open(item) as stream:
                while True:
                    chunk = stream.read(min(65536, item.file_size + 1 - size))
                    if not chunk:
                        break
                    size += len(chunk)
                    require(size <= item.file_size, "Source member grew beyond central size")
                    sha.update(chunk)
                    git_hash.update(chunk)
                    if pieces is not None:
                        pieces.append(chunk)
            require(size == item.file_size, "Source member incomplete")
            facts = {"bytes": size, "sha256": sha.hexdigest(), "git_blob": git_hash.hexdigest()}
            manifest.append({"member": item.filename, **facts, "compressed_bytes": item.compress_size,
                             "crc32": item.CRC, "crc_verified": True})
            if pieces is not None:
                require(not item.is_dir(), "Selected source is a directory")
                selected_bytes[item.filename] = (b"".join(pieces), facts, item.CRC)
    manifest_raw = (json.dumps(manifest, indent=2) + "\n").encode("utf-8")
    require(len(manifest_raw) <= SPEC["limits"]["manifest_bytes"], "All-member custody manifest exceeds bound")
    (OUT / "source-archive-members.json").write_bytes(manifest_raw)
    report["archive_members"] = {**identity(manifest_raw), "retained_path": "source-archive-members.json",
                                 "member_count": len(manifest), "expanded_bytes": expanded,
                                 "all_crcs_verified": True, "all_member_hashes_retained": True}
    for fixed in SPEC["members"]:
        row = {"member": fixed["member"], "expected_identity": fixed["expected"], "complete": False}
        report["sources"].append(row)
        require(fixed["member"] in selected_bytes, "Fixed Java source member missing")
        raw, facts, crc = selected_bytes[fixed["member"]]
        require(len(raw) <= SPEC["limits"]["selected_source_bytes"], "Selected source exceeds bound")
        if fixed["expected"] is not None:
            require(all(facts[key] == fixed["expected"][key] for key in ("bytes", "sha256")),
                    "Selected Java source differs from historical member pin")
        target = OUT / "sources" / str(safe_relative(fixed["member"]))
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(raw)
        row.update(identity=facts, crc32=crc, crc_verified=True,
                   retained_path=target.relative_to(OUT).as_posix(), original_member_complete=True)
        try:
            source = raw.decode("utf-8", "strict")
            row["utf8"] = "strict_valid"
        except UnicodeDecodeError:
            row["utf8"] = "unavailable"
            raise ValueError("Pinned Java source is not strict UTF-8")
        declarations = {name: bool(re.search(r"\b" + re.escape(name) + r"\s*\(", source))
                        for name in fixed["required_methods"]}
        row["required_method_names"] = declarations
        require(all(declarations.values()), "Required original source method name missing")
        row.update(status="original_source_verified", complete=True)
    report["post_read_archive_unchanged"] = (
        file_identity(archive_path) == {key: report["materialized_archive"][key]
                                      for key in ("bytes", "sha256", "git_blob")})
    require(report["post_read_archive_unchanged"], "Historical source archive changed during inspection")

def portable(report):
    candidates = []
    used = SPEC["limits"]["receipt_bytes"]
    materialization = report.get("materialization", {})
    log = materialization.get("log")
    if log is not None:
        require(materialization.get("process_stopped") is True and materialization.get("reader_stopped") is True,
                "Cannot export a live dependency-process log")
        require(log.get("retained_path") == "dependency-source-materialization.log", "Unexpected process-log path")
        path = OUT / log["retained_path"]
        facts = file_identity(path)
        require(facts == {key: log[key] for key in ("bytes", "sha256", "git_blob")}
                and facts["bytes"] <= SPEC["limits"]["materialization_log_bytes"],
                "Retained dependency-process log changed or exceeds bound")
        # Complete here means the whole retained file; materialization flags separately disclose truncated capture.
        entry = {"path": log["retained_path"], "kind": "original_dependency_process_log",
                 **facts, "complete": True}
        if used + facts["bytes"] <= SPEC["limits"]["portable_total_bytes"]:
            entry["state"] = "emitted"
            used += facts["bytes"]
            candidates.append((entry, path))
        else:
            entry["state"] = "omitted_aggregate_portable_bound"
        report["portable_files"].append(entry)
    for row in report["sources"]:
        if "retained_path" not in row:
            continue
        path = OUT / row["retained_path"]
        facts = file_identity(path)
        entry = {"path": row["retained_path"], "kind": "original_java_source",
                 **facts, "complete": row.get("complete", False)}
        if used + facts["bytes"] <= SPEC["limits"]["portable_total_bytes"]:
            entry["state"] = "emitted"
            used += facts["bytes"]
            candidates.append((entry, path))
        else:
            entry["state"] = "omitted_aggregate_portable_bound"
        report["portable_files"].append(entry)
    data = (json.dumps(report, indent=2) + "\n").encode("utf-8")
    (OUT / "inspection.json").write_bytes(data)
    require(len(data) <= SPEC["limits"]["receipt_bytes"], "Inspection receipt exceeds portable bound")
    receipt = {"path": "inspection.json", "kind": "derived_receipt", **identity(data),
               "complete": True, "state": "emitted"}
    candidates.insert(0, (receipt, OUT / "inspection.json"))
    for entry, path in candidates:
        raw = bounded(path, SPEC["limits"]["portable_total_bytes"])
        require(identity(raw) == {key: entry[key] for key in ("bytes", "sha256", "git_blob")},
                "Portable bytes changed after inspection")
        encoded = base64.b64encode(raw).decode("ascii")
        count = (len(encoded) + 767) // 768
        header = {**entry, "source_commit": SPEC["source_commit"], "helper_commit": os.environ["GITHUB_SHA"],
                  "archive_sha256": SPEC["archive"]["sha256"], "base64_bytes": len(encoded), "chunk_count": count}
        print("HG_PHASE6_IO_SOURCE_FILE " + json.dumps(header, sort_keys=True))
        for index in range(count):
            print("HG_PHASE6_IO_SOURCE_BASE64 " + json.dumps({
                "path": entry["path"], "index": index, "total": count,
                "data": encoded[index * 768:(index + 1) * 768]}, sort_keys=True))
    print("HG_PHASE6_IO_SOURCE_COMPLETE " + json.dumps({
        "source_commit": SPEC["source_commit"], "helper_commit": os.environ["GITHUB_SHA"],
        "receipt": identity(data), "emitted": [entry["path"] for entry, _ in candidates],
        "omitted": [row for row in report["portable_files"] if row["state"] != "emitted"],
        "native_acceptance_granted": False}, sort_keys=True))

def main(report):
    verify_source(report)
    prepare_project(report)
    archive = materialize_sources(report)
    inspect_sources(archive, report)
    require(git("status", "--porcelain", "--untracked-files=all") == "", "Source checkout changed during recovery")
    report["source_checkout_unchanged"] = True
    report["status"] = ("source_recovery_complete" if len(report["sources"]) == len(SPEC["members"])
                        and all(row.get("complete") for row in report["sources"]) else "source_recovery_incomplete")

if __name__ == "__main__":
    report = {"schema": 1, "kind": "pinned_native_io_java_source_inspection", "status": "started",
              "fixed_spec": SPEC, "source_commit": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
              "helper_commit": os.environ["GITHUB_SHA"], "run_id": os.environ["GITHUB_RUN_ID"],
              "run_attempt": os.environ["GITHUB_RUN_ATTEMPT"], "job": os.environ["GITHUB_JOB"],
              "source_files": [], "sources": [], "portable_files": [],
              "native_acceptance_granted": False, "native_gameplay_run": False,
              "addon_compilation_or_tests_run": False, "javap_used": False,
              "original_actions_log_or_artifact_requested": False,
              "scope": "Exact hash-pinned source text only. Dependency materialization is not runtime qualification or a cause determination."}
    try:
        main(report)
    except Exception as error:
        report.update(status="inspection_error", error_type=type(error).__name__,
                      error_message=str(error)[:512], http_status=getattr(error, "code", None))
    finally:
        portable(report)
    if report["status"] != "source_recovery_complete":
        raise SystemExit(1)
