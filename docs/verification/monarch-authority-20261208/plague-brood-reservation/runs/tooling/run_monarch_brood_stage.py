"""Run and retain one source-attributed local Monarch Plague/Brood diagnostic stage."""
from pathlib import Path
import argparse
import datetime
import hashlib
import json
import os
import subprocess
import shutil
from urllib.parse import urlparse

parser = argparse.ArgumentParser()
parser.add_argument("stage")
parser.add_argument("gradle_args", nargs=argparse.REMAINDER)
args = parser.parse_args()
workspace = Path(__file__).resolve().parent
root = workspace / "monarch-development"
out = workspace / "validation-brood-20261208" / args.stage
out.mkdir(parents=True, exist_ok=False)
gradle_home = workspace / "monarch-gradle-cache"
gradle_home.mkdir(exist_ok=True)
properties = ["org.gradle.daemon=false", "systemProp.javax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"]
for protocol in ("http", "https"):
    address = os.environ.get(protocol.upper() + "_PROXY") or os.environ.get(protocol + "_proxy")
    if address:
        proxy = urlparse(address)
        if proxy.hostname:
            properties += [f"systemProp.{protocol}.proxyHost={proxy.hostname}",
                           f"systemProp.{protocol}.proxyPort={proxy.port or (443 if proxy.scheme == 'https' else 80)}"]
properties += ["systemProp.http.nonProxyHosts=localhost|127.*|[::1]",
               "systemProp.https.nonProxyHosts=localhost|127.*|[::1]"]
# The execution proxy is invocation-local; derive this immediately before Java.
(gradle_home / "gradle.properties").write_text("\n".join(properties) + "\n")
source = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip()
tree = subprocess.check_output(["git", "rev-parse", "HEAD^{tree}"], cwd=root, text=True).strip()
dirty = subprocess.check_output(["git", "status", "--porcelain"], cwd=root, text=True)
jdk = str(workspace / "java21/jdk-21.0.13.1+2")
env = dict(os.environ, JAVA_HOME=jdk, PATH=jdk + "/bin:" + os.environ["PATH"],
           GITHUB_SHA=source, EXACT_SOURCE=source)
command = ["./gradlew", "--gradle-user-home", str(gradle_home), "--no-daemon", "--max-workers=2",
           "--console=plain", "-Dorg.gradle.jvmargs=-Xmx2G -XX:ActiveProcessorCount=2",
           "-PfullPackRuntime=true"] + args.gradle_args
record = {"schema": 1, "scope": "local-monarch-plague-brood-diagnostic", "stage": args.stage,
          "runner_sha256": hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
          "source_commit": source, "source_tree": tree, "dirty_source": dirty,
          "command": command, "java_home": jdk, "ci_receipt": False,
          "started_at": datetime.datetime.now(datetime.timezone.utc).isoformat()}
native_dir = root / "addon/build/gametest-monarch-npc-trial-prefix"
if any(argument == "-PmonarchNpcVoidPursuit=true" for argument in args.gradle_args):
    native_dir = root / "addon/build/gametest-monarch-npc-void-pursuit"
marker_path = native_dir / "fresh-world.marker"
previous_marker = marker_path.read_bytes() if marker_path.is_file() else None
jvm_dir = root / "addon/build/test-results/test"
previous_jvm_reports = {path.name: (path.stat().st_size, path.stat().st_mtime_ns)
                        for path in jvm_dir.glob("TEST-*.xml") if path.is_file()}
record["native_marker_before"] = previous_marker.decode(errors="replace").strip() if previous_marker else None
receipt = out / "launch.json"
receipt.write_text(json.dumps(record, indent=2) + "\n")
print(json.dumps({"stage": args.stage, "source": source, "dirty": bool(dirty), "log": str(out / "gradle.log")}), flush=True)
with (out / "gradle.log").open("wb") as stream:
    result = subprocess.run(command, cwd=root / "addon", env=env, stdout=stream, stderr=subprocess.STDOUT)
record.update(exit_code=result.returncode, finished_at=datetime.datetime.now(datetime.timezone.utc).isoformat(),
              log_sha256=hashlib.sha256((out / "gradle.log").read_bytes()).hexdigest())
# Retain the outputs immediately: the native Gradle preparation intentionally
# rebuilds its disposable world on every run. Never reuse another stage's files.
retained = {}
collection_errors = []
def retain(path, relative):
    try:
        if not path.is_file() or path.is_symlink():
            return
        destination = out / "originals" / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, destination)
        raw = destination.read_bytes()
        retained[str(relative)] = {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest()}
    except Exception as error:
        collection_errors.append({"path": str(relative), "error": type(error).__name__ + ": " + str(error)})

if any("runMonarchNpcTrialPrefixGameTest" in argument for argument in args.gradle_args):
    current_marker = marker_path.read_bytes() if marker_path.is_file() else None
    fresh_marker = current_marker is not None and current_marker != previous_marker
    record["native_marker_after"] = current_marker.decode(errors="replace").strip() if current_marker else None
    record["fresh_native_output_observed"] = fresh_marker
    # A failed compile may leave the previous native directory untouched. Do not
    # attribute any of those old reports, logs or world bytes to this attempt.
    if fresh_marker:
        for name in ("fresh-world.marker", "gametest-results.xml", "gametest-results.partial.xml",
                     "server.properties", "world/data/huntersgates_world_powers.dat"):
            retain(native_dir / name, Path(name))
        for path in sorted(native_dir.glob("*.json")):
            retain(path, path.relative_to(native_dir))
        for path in sorted((native_dir / "logs").rglob("*")):
            retain(path, path.relative_to(native_dir))
if ":test" in args.gradle_args or "test" in args.gradle_args:
    unchanged_jvm_reports = []
    for path in sorted(jvm_dir.glob("TEST-*.xml")):
        state = (path.stat().st_size, path.stat().st_mtime_ns)
        if previous_jvm_reports.get(path.name) == state:
            unchanged_jvm_reports.append(path.name)
        else:
            retain(path, Path("jvm") / path.name)
    record["unchanged_jvm_reports_not_reexecuted"] = unchanged_jvm_reports
record["source_commit_after"] = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip()
record["dirty_source_after"] = subprocess.check_output(["git", "status", "--porcelain"], cwd=root, text=True)
record["retained_file_count"] = len(retained)
record["collection_errors"] = collection_errors
(out / "retention.json").write_text(json.dumps({"schema": 1, "scope": "unchanged_local_execution_outputs",
    "source_commit": source, "source_tree": tree, "stage": args.stage,
    "files": retained, "collection_errors": collection_errors}, indent=2) + "\n")
receipt.write_text(json.dumps(record, indent=2) + "\n")
print(json.dumps({"stage": args.stage, "exit_code": result.returncode,
                 "retained_files": len(retained), "collection_errors": collection_errors}), flush=True)
lines = (out / "gradle.log").read_text(errors="replace").splitlines()
print("\n".join(line[:700] for line in [line for line in lines if "GameTestServer]: [" not in line][-45:]), flush=True)
raise SystemExit(result.returncode)
