"""Read-only recovery of one fixed presence class from one exact published dependency JAR."""
import base64, hashlib, json, os, re, stat, subprocess, sys, threading
from pathlib import Path, PurePosixPath
import urllib.error, urllib.parse, urllib.request
import zipfile

SPEC = json.loads(os.environ["CLASS_INSPECTION_SPEC_JSON"])
ROOT = Path("tested-source").resolve()
OUT = Path("native-presence-class-inspection").resolve()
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

def download_pinned_jar(path):
    jar = SPEC["jar"]
    require(0 < jar["size"] <= SPEC["limits"]["jar_bytes"], "JAR metadata exceeds bound")
    location = jar["url"]
    response = None
    for redirects in range(2):
        parsed = urllib.parse.urlsplit(location)
        require(parsed.scheme == "https" and not parsed.username and not parsed.password
                and parsed.port in (None, 443) and parsed.hostname
                and (parsed.hostname == "forgecdn.net" or parsed.hostname.endswith(".forgecdn.net")),
                "Unexpected official dependency storage host")
        # This fixed public storage request never carries the GitHub token or cookies.
        request = urllib.request.Request(location, headers={
            "User-Agent": "phase6-read-only-class-inspection", "Accept-Encoding": "identity"})
        try:
            response = OPENER.open(request, timeout=60)
            break
        except urllib.error.HTTPError as error:
            require(redirects == 0 and error.code in (301, 302, 303, 307, 308),
                    "Official JAR redirect refused")
            location = urllib.parse.urljoin(location, error.headers.get("Location", ""))
    require(response is not None and response.status == 200, "Official JAR response unavailable")
    size, digest = 0, hashlib.sha256()
    with response, path.open("wb") as output:
        while True:
            chunk = response.read(min(1 << 20, jar["size"] + 1 - size))
            if not chunk:
                break
            size += len(chunk)
            require(size <= jar["size"], "JAR exceeds exact locked size")
            output.write(chunk)
            digest.update(chunk)
    require(size == jar["size"] and digest.hexdigest() == jar["sha256"],
            "Official JAR differs from exact source lock")
    return file_identity(path)

def inspect_members(jar_path, report):
    with zipfile.ZipFile(jar_path) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= SPEC["limits"]["central_entries"], "JAR central entry cap exceeded")
        by_name = {}
        manifest = []
        for item in entries:
            name = item.filename
            p = PurePosixPath(name)
            require(item.orig_filename == name and name and not p.is_absolute()
                    and ".." not in p.parts and "\\" not in name and ":" not in name
                    and not any(ord(c) < 32 or ord(c) == 127 for c in name)
                    and p.as_posix() == (name[:-1] if name.endswith("/") else name)
                    and name not in by_name and not item.flag_bits & 1
                    and not stat.S_ISLNK(item.external_attr >> 16), "Unsafe or ambiguous JAR member")
            by_name[name] = item
            manifest.append({"member": name, "bytes": item.file_size,
                             "compressed_bytes": item.compress_size, "crc32": item.CRC})
        manifest_bytes = (json.dumps(manifest, indent=2) + "\n").encode("utf-8")
        (OUT / "jar-central-directory.json").write_bytes(manifest_bytes)
        report["jar_central_directory"] = {**identity(manifest_bytes), "entries": len(entries),
            "scope": "Central-directory metadata only; CRC and bytes are independently read for selected classes only."}
        selected = []
        for fixed in SPEC["classes"]:
            name = fixed["member"]
            item = by_name.get(name)
            row = {"member": name, "owner": fixed["owner"], "expected_identity": fixed["expected"]}
            report["classes"].append(row)
            if item is None or item.is_dir():
                row.update(status="missing_fixed_member", complete=False)
                continue
            if item.file_size > SPEC["limits"]["class_bytes"]:
                row.update(status="omitted_class_exceeds_bound", complete=False,
                           actual_declared_bytes=item.file_size)
                continue
            with archive.open(item) as stream:
                raw = stream.read(SPEC["limits"]["class_bytes"] + 1)
            require(len(raw) == item.file_size and raw[:4] == b"\xca\xfe\xba\xbe",
                    "Selected class is incomplete or invalid")
            actual = identity(raw)
            if fixed["expected"] is not None:
                require(actual == fixed["expected"], "Selected fixed class identity differs")
            target = OUT / "classes" / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(raw)
            row.update(status="original_class_verified", complete=True, identity=actual,
                       crc32=item.CRC, crc_verified=True, original_class_complete=True, major_version=int.from_bytes(raw[6:8], "big"),
                       retained_path=target.relative_to(OUT).as_posix())
            selected.append((fixed, row, target))
        return selected

def bounded_javap(command, target, environment):
    """Bound this owned javap process without Unix preexec/resource APIs."""
    cap = SPEC["limits"]["javap_output_bytes"]
    state = {"written_bytes": 0, "overflow": False, "eof": False, "reader_error": None}
    process = subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                               env=environment, stdin=subprocess.DEVNULL)
    timed_out = False
    def drain():
        try:
            with target.open("wb") as output:
                while True:
                    chunk = process.stdout.read(SPEC["limits"]["stdout_chunk_bytes"])
                    if not chunk:
                        state["eof"] = True
                        break
                    remaining = cap - state["written_bytes"]
                    kept = chunk[:remaining]
                    output.write(kept)
                    state["written_bytes"] += len(kept)
                    if len(chunk) > remaining:
                        state["overflow"] = True
                        process.kill()
                        break
        except Exception as error:
            state["reader_error"] = type(error).__name__
            try:
                process.kill()
            except OSError:
                pass
    reader = threading.Thread(target=drain, name="bounded-javap-output", daemon=True)
    try:
        reader.start()
        try:
            process.wait(timeout=SPEC["limits"]["javap_seconds"])
        except subprocess.TimeoutExpired:
            timed_out = True
            process.kill()
            process.wait(timeout=SPEC["limits"]["javap_shutdown_seconds"])
    finally:
        if process.poll() is None:
            process.kill()
            try:
                process.wait(timeout=SPEC["limits"]["javap_shutdown_seconds"])
            except subprocess.TimeoutExpired:
                pass
        if reader.ident is not None:
            reader.join(timeout=SPEC["limits"]["javap_shutdown_seconds"])
        # Never read or export a derived file while its writer could still change it.
        require(process.poll() is not None and not reader.is_alive(),
                "Owned javap process or bounded output reader did not stop")
        process.stdout.close()
    require(target.is_file(), "Javap output file was not created")
    return {**state, "return_code": process.returncode, "timed_out": timed_out,
            "reader_stopped": True, "process_stopped": True}

def disassemble(selected, report):
    java_home = Path(os.environ["JAVA_HOME"]).resolve()
    require(os.name == "nt" and SPEC["host"] == "windows", "Expected hosted Windows static inspector")
    executable = java_home / "bin" / "javap.exe"
    require(executable.is_file(), "Pinned setup-java did not provide javap")
    environment = os.environ.copy()
    for key in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH", "GH_TOKEN"):
        environment.pop(key, None)
    environment["LC_ALL"] = "C.UTF-8"
    version = subprocess.run([str(executable), "-version"], stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT, timeout=15, env=environment, check=False)
    require(version.returncode == 0 and len(version.stdout) <= 4096
            and re.match(rb"21(?:[.\s]|$)", version.stdout.strip()), "Expected hosted JDK21 javap")
    (OUT / "javap-version.txt").write_bytes(version.stdout)
    report["javap"] = {"version": version.stdout.decode("utf-8").strip(),
                       "version_output": identity(version.stdout),
                       "source": "Canonical setup-java action with Temurin21; this is a disassembler, not target-class execution."}
    for fixed, row, path in selected:
        target = OUT / (fixed["owner"] + ".javap.txt")
        command = [str(executable), "-J-Xmx256m", "-J-Dfile.encoding=UTF-8",
                   "-p", "-c", "-s", "-constants", "-sysinfo", "-v", str(path)]
        captured = bounded_javap(command, target, environment)
        raw = bounded(target, SPEC["limits"]["javap_output_bytes"])
        complete = (not captured["timed_out"] and captured["return_code"] == 0
                    and captured["eof"] and not captured["overflow"] and captured["reader_error"] is None
                    and len(raw) == captured["written_bytes"] < SPEC["limits"]["javap_output_bytes"])
        text = raw.decode("utf-8", errors="replace")
        methods = {name: re.search(r"(?m)^  [^#\r\n;{}]*\b"
                                  + re.escape(name) + r"\s*\(", text) is not None
                   for name in fixed["required_methods"]}
        complete = complete and all(methods.values())
        facts = {"retained_path": target.relative_to(OUT).as_posix(), **identity(raw), **captured,
                 "complete": complete, "complete_required_recovery": complete,
                 "required_method_declarations": methods,
                 "output_limit_bytes": SPEC["limits"]["javap_output_bytes"],
                 "invocation": command, "target_class_executed": False}
        row["disassembly"] = facts
        row["complete"] = row["complete"] and complete
        require(identity(bounded(path, SPEC["limits"]["class_bytes"])) == row["identity"],
                "Selected original class changed during disassembly")

def portable(report):
    candidates = []
    used = SPEC["limits"]["receipt_bytes"]
    for row in report["classes"]:
        for kind, value in (("original_class", row), ("derived_javap", row.get("disassembly", {}))):
            if "retained_path" not in value:
                continue
            path = OUT / value["retained_path"]
            facts = file_identity(path)
            entry = {"path": value["retained_path"], "kind": kind, **facts,
                     "complete": (value.get("original_class_complete", False) if kind == "original_class"
                                  else value.get("complete", False))}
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
    receipt = {"path": "inspection.json", "kind": "derived_receipt",
               **identity(data), "complete": True, "state": "emitted"}
    candidates.insert(0, (receipt, OUT / "inspection.json"))
    for entry, path in candidates:
        raw = bounded(path, SPEC["limits"]["portable_total_bytes"])
        require(identity(raw) == {key: entry[key] for key in ("bytes", "sha256", "git_blob")},
                "Portable bytes changed after inspection")
        encoded = base64.b64encode(raw).decode("ascii")
        count = (len(encoded) + 767) // 768
        header = {**entry, "source_commit": SPEC["source_commit"], "helper_commit": os.environ["GITHUB_SHA"],
                  "jar_sha256": SPEC["jar"]["sha256"], "base64_bytes": len(encoded), "chunk_count": count}
        print("HG_PHASE6_NATIVE_CLASS_FILE " + json.dumps(header, sort_keys=True))
        for index in range(count):
            print("HG_PHASE6_NATIVE_CLASS_BASE64 " + json.dumps({
                "path": entry["path"], "index": index, "total": count,
                "data": encoded[index * 768:(index + 1) * 768]}, sort_keys=True))
    print("HG_PHASE6_NATIVE_CLASS_COMPLETE " + json.dumps({
        "source_commit": SPEC["source_commit"], "helper_commit": os.environ["GITHUB_SHA"],
        "receipt": identity(data), "emitted": [entry["path"] for entry, _ in candidates],
        "omitted": [row for row in report["portable_files"] if row["state"] != "emitted"],
        "native_acceptance_granted": False}, sort_keys=True))

def main(report):
    require(SPEC["ready"] is True and SPEC["repository"] == REPO
            and os.environ["GITHUB_REPOSITORY"] == REPO
            and os.environ["GITHUB_EVENT_NAME"] == "push"
            and os.environ["GITHUB_REF"] == "refs/heads/" + SPEC["helper_branch"],
            "Wrong fixed source or isolated invocation")
    source = api("/git/commits/" + SPEC["source_commit"])
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require(source["tree"]["sha"] == SPEC["source_tree"]
            and [p["sha"] for p in helper["parents"]] == [SPEC["source_commit"]],
            "Wrong source tree or helper parent")
    require(git("rev-parse", "HEAD") == SPEC["source_commit"]
            and git("rev-parse", "HEAD^{tree}") == SPEC["source_tree"]
            and git("status", "--porcelain", "--untracked-files=all") == "", "Source checkout differs or is dirty")
    lock = bounded(ROOT / SPEC["lock"]["path"], 64 << 10)
    require(identity(lock) == {key: SPEC["lock"][key] for key in ("bytes", "sha256", "git_blob")},
            "Source lock differs")
    rows = [x for x in json.loads(lock)["mods"] if x.get("filename") == SPEC["jar"]["filename"]]
    require(len(rows) == 1 and all(rows[0].get(k) == SPEC["jar"][k]
            for k in ("projectID", "fileID", "filename", "url", "sha256", "size")),
            "Fixed published JAR does not match exact source lock")
    report["source_binding_verified"] = True
    inputs = OUT / "inputs"
    inputs.mkdir(parents=True, exist_ok=True)
    jar_path = inputs / SPEC["jar"]["filename"]
    report["original_jar"] = download_pinned_jar(jar_path)
    report["original_jar"]["retained_path"] = jar_path.relative_to(OUT).as_posix()
    report["original_jar"]["verified_against_source_lock"] = True
    selected = inspect_members(jar_path, report)
    disassemble(selected, report)
    require(file_identity(jar_path) == {k: report["original_jar"][k]
            for k in ("bytes", "sha256", "git_blob")}, "Original JAR changed during inspection")
    require(git("status", "--porcelain", "--untracked-files=all") == "", "Source changed during inspection")
    report["post_read_original_jar_unchanged"] = True
    report["status"] = ("static_recovery_complete" if len(report["classes"]) == len(SPEC["classes"])
                        and all(r.get("complete") for r in report["classes"]) else "static_recovery_incomplete")

if __name__ == "__main__":
    report = {"schema": 1, "kind": "pinned_native_presence_class_inspection", "status": "started",
              "source_commit": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
              "helper_commit": os.environ["GITHUB_SHA"], "provenance_map": SPEC["provenance_map"],
              "missing_input_receipt": SPEC["missing_input_receipt"], "inspection_host": SPEC["host"],
              "fixed_jar": SPEC["jar"], "fixed_classes": SPEC["classes"], "limits": SPEC["limits"],
              "classes": [], "portable_files": [], "native_acceptance_granted": False,
              "local_jvm_used": False, "native_gameplay_run": False, "original_actions_log_or_zip_requested": False,
              "scope": "Exact pinned primary bytecode and hosted JDK21 static disassembly only. No behavior-model test, execution of the target classes, original failure attribution or native acceptance."}
    try:
        main(report)
    except Exception as error:
        report.update(status="inspection_error", error_type=type(error).__name__,
                      http_status=getattr(error, "code", None))
    finally:
        portable(report)
    if report["status"] != "static_recovery_complete":
        raise SystemExit(1)
