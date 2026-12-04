"""Run the pinned Gradle-configured native Java process after Gradle exits.

This only removes the concurrent build JVM. It does not change the game JVM's
classpath, heap, processors, arguments, configuration, test filter, or clocks.
"""
import argparse
import datetime
import hashlib
import json
import os
from pathlib import Path
import subprocess

parser = argparse.ArgumentParser()
parser.add_argument("--capture", type=Path, required=True)
parser.add_argument("--out", type=Path, required=True)
arguments = parser.parse_args()
spec = json.loads(arguments.capture.read_text())
assert spec["mainClass"] == "net.neoforged.devlaunch.Main"
assert spec["mainModule"] is None
assert spec["selectedEnvironment"] == {}, "Unexpected native environment override"
assert "-Xmx1536m" in spec["allJvmArgs"]
assert "-XX:ActiveProcessorCount=2" in spec["allJvmArgs"]
assert spec["argumentProviders"] == []
assert len(spec["classpath"]) == 114
root = Path("/tmp/phase7-native-block-signals")
assert Path(spec["workingDirectory"]) == root / "addon/build/gametest-world"
assert not (Path(spec["workingDirectory"]) / "gametest-results.xml").exists()
command = [spec["executable"], *spec["allJvmArgs"], "-cp", os.pathsep.join(spec["classpath"]),
           spec["mainClass"], *spec["args"]]
arguments.out.mkdir(parents=True, exist_ok=True)
sources = [
    "addon/src/main/java/com/huntersandgates/transport/roads/RoadFurnitureServer.java",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeSignalBlockTickingGameTests.java",
    "addon/src/gameTest/java/com/huntersandgates/test/RoadFurnitureGameTests.java",
    "addon/src/gameTest/java/com/huntersandgates/test/NativeTransportSignalGameTests.java",
]
classes = [
    "addon/build/classes/java/main/com/huntersandgates/transport/roads/RoadFurnitureServer.class",
    "addon/build/classes/java/gameTest-pack-cities-transport-society-no-tacz/com/huntersandgates/test/NativeSignalBlockTickingGameTests.class",
    "addon/build/classes/java/gameTest-pack-cities-transport-society-no-tacz/com/huntersandgates/test/RoadFurnitureGameTests.class",
    "addon/build/classes/java/gameTest-pack-cities-transport-society-no-tacz/com/huntersandgates/test/NativeTransportSignalGameTests.class",
]
def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
def utc_now():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()
record = {
    "started_utc": utc_now(),
    "source_head": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip(),
    "source_status": subprocess.check_output(["git", "status", "--porcelain=v1"], cwd=root, text=True),
    "launch_method": "Exact configured ModDev JavaExec inputs, run after the build JVM exits",
    "capture_sha256": digest(arguments.capture),
    "command": command,
    "working_directory": spec["workingDirectory"],
    "sources_sha256": {name: digest(root / name) for name in sources},
    "classes_sha256": {name: digest(root / name) for name in classes},
    "argfiles_sha256": {
        name: digest(Path(name)) for value in spec["allJvmArgs"] + spec["args"]
        if value.startswith("@") for name in [value[1:]]
    },
}
(arguments.out / "run-input.json").write_text(json.dumps(record, indent=2) + "\n")
with (arguments.out / "native.log").open("wb") as output:
    completed = subprocess.run(command, cwd=spec["workingDirectory"], stdin=subprocess.DEVNULL,
                               stdout=output, stderr=subprocess.STDOUT, check=False)
result = {"completed_utc": utc_now(), "native_returncode": completed.returncode,
          "native_log_sha256": digest(arguments.out / "native.log")}
(arguments.out / "run-result.json").write_text(json.dumps(result, indent=2) + "\n")
print(json.dumps(result))
raise SystemExit(completed.returncode if completed.returncode >= 0 else 128 - completed.returncode)
