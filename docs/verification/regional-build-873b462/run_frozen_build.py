"""Retain an actual ordinary build at a clean frozen source; no native pass is inferred."""
import argparse
import datetime
import gzip
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tarfile
import time
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument("--repo", type=Path, required=True)
parser.add_argument("--source", required=True)
parser.add_argument("--out", type=Path, required=True)
args = parser.parse_args()
repo, out = args.repo.resolve(), args.out.resolve()
runtime = Path(__file__).resolve().parent

def git(*arguments):
    return subprocess.check_output(["git", *arguments], cwd=repo, text=True).strip()

def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

def write(name, value):
    (out / name).write_text(json.dumps(value, indent=2) + "\n")

assert git("rev-parse", "HEAD") == args.source and not git("status", "--porcelain")
assert not (repo / "addon/build/test-results/test").exists(), "Use a fresh ordinary-test output directory"
out.mkdir(parents=True, exist_ok=False)
tasks = [":compileJava", ":compileGameTestJava", ":compileCityProviderJava",
         ":compileCityStorefrontTestJava", ":compileCityRegionalFoodTestJava", ":test", "--rerun", ":jar"]
command = ["python3", str(runtime / "run_regional_gradle.py"), "-I",
           str(runtime / "declared-artifacts.init.gradle"),
           "-Dorg.gradle.jvmargs=-Xmx512m -XX:ActiveProcessorCount=2", *tasks]
env = os.environ.copy()
env["GITHUB_SHA"] = args.source
manifest = {"source_revision": args.source, "source_tree": git("rev-parse", "HEAD^{tree}"),
            "files": [], "runtime_mods": []}
prefixes = ("addon/src/", "wukong-port-compile/", "tools/")
configurations = {"addon/build.gradle", "addon/settings.gradle", "addon/gradle.properties",
                  "addon/gradle/wrapper/gradle-wrapper.properties", "addon/dependencies.lock.json",
                  "addon/modern-city-dependencies.lock.json", "pack.lock.json"}
for name in git("ls-files", "-z").split("\0"):
    if not name or not (name.startswith(prefixes) or name in configurations):
        continue
    path = repo / name
    manifest["files"].append({"path": name, "size": path.stat().st_size, "sha256": digest(path)})
for path in sorted((repo / "addon/.runtime-libs").glob("*.jar")):
    manifest["runtime_mods"].append({"filename": path.name, "size": path.stat().st_size, "sha256": digest(path)})
write("command.json", {"source_revision": args.source, "cwd": str(repo / "addon"), "command": command,
      "started_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(),
      "scope": "Actual ordinary test execution and archive inspection; native fixture compilation only",
      "launcher_inputs_sha256": {p.name: digest(p) for p in
          (Path(__file__), runtime / "run_regional_gradle.py", runtime / "declared-artifacts.init.gradle")}})
(out / "source-manifest.json.gz").write_bytes(gzip.compress((json.dumps(manifest, indent=2) + "\n").encode(), mtime=0))
started = time.monotonic()
with (out / "gradle.log").open("x") as stream:
    result = subprocess.run(command, cwd=repo / "addon", env=env, stdout=stream, stderr=subprocess.STDOUT)
reports = sorted((repo / "addon/build/test-results/test").glob("TEST-*.xml"))
counts = {"case_count": 0, "failures": 0, "errors": 0, "skipped": 0}
for report in reports:
    cases = list(ET.parse(report).getroot().iter("testcase"))
    counts["case_count"] += len(cases)
    for field, tag in (("failures", "failure"), ("errors", "error"), ("skipped", "skipped")):
        counts[field] += sum(len(case.findall(tag)) for case in cases)
with tarfile.open(out / "junit-reports.tar.gz", "w:gz") as archive:
    for path in reports:
        archive.add(path, arcname=path.name, recursive=False)
summary = {"source_revision": args.source, "head_after": git("rev-parse", "HEAD"),
           "clean_after": not git("status", "--porcelain"), "exit_code": result.returncode,
           "elapsed_seconds": round(time.monotonic() - started, 3), "suite_count": len(reports),
           **counts, "log_sha256": digest(out / "gradle.log")}
summary["qualified"] = (result.returncode == 0 and len(reports) > 0 and counts["case_count"] > 0
                        and not any(counts[key] for key in ("failures", "errors", "skipped"))
                        and summary["clean_after"] and summary["head_after"] == args.source)
version = next(line.split("=", 1)[1] for line in (repo / "addon/gradle.properties").read_text().splitlines()
               if line.startswith("mod_version="))
archive = repo / "addon/build/libs" / ("huntersgates-" + version + ".jar")
if result.returncode == 0 and archive.is_file():
    sys.path.insert(0, str(repo / "tools"))
    import publish_power_release
    try:
        provider = publish_power_release.inspect_jar(archive.read_bytes(), version, require_provider=True)
        summary["addon_archive"] = {"path": str(archive), "version": version, "qualified": True,
                                    "sha256": digest(archive), "size": archive.stat().st_size, "provider": provider}
    except Exception as failure:
        summary["addon_archive"] = {"qualified": False, "failure": repr(failure)}
        summary["qualified"] = False
else:
    summary["addon_archive"] = {"qualified": False, "failure": "Build failed or archive absent"}
    summary["qualified"] = False
write("summary.json", summary)
print(json.dumps(summary), flush=True)
raise SystemExit(0 if summary["qualified"] else 1)
