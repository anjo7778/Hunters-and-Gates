"""Prepare verified NeoForge assets before native tests; never retry gameplay."""
from pathlib import Path
import argparse
import hashlib
import json
import os
import re
import subprocess
import time

TRANSIENT_HTTP = {304, 408, 429, 500, 502, 503, 504}
OFFICIAL_ASSETS = ("resources.download.minecraft.net/", "piston-meta.mojang.com/", "piston-data.mojang.com/")

def retryable_asset_failure(text):
    clean = re.sub(r"\x1b\[[0-?]*[ -/]*[@-~]", "", text)
    tasks = re.findall(r"Execution failed for task '([^']+)'", clean)
    codes = {int(code) for code in re.findall(r"HTTP Status Code\s+(\d{3})", clean, re.IGNORECASE)}
    return bool(tasks and tasks[-1] == ":downloadAssets"
                and any(host in clean for host in OFFICIAL_ASSETS)
                and codes.intersection(TRANSIENT_HTTP))

def prepare(root, output, *, run=None, sleep=None, source="local-diagnostic"):
    root, output = Path(root).resolve(), Path(output).resolve()
    wrapper = root / "addon" / ("gradlew.bat" if os.name == "nt" else "gradlew")
    if not wrapper.is_file():
        raise ValueError("Original addon Gradle wrapper is missing")
    output.mkdir(parents=True, exist_ok=False)
    command = [str(wrapper), "--no-daemon", "-PfullPackRuntime=true", ":downloadAssets"]
    run = subprocess.run if run is None else run
    sleep = time.sleep if sleep is None else sleep
    record = {"source": source, "scope": "Official hash-verified asset preparation only; no Minecraft or gameplay task is retried",
              "status": "failed_assets_only", "maximum_attempts": 3, "command": command, "attempts": []}
    try:
        for number in range(1, 4):
            path = output / ("attempt-" + str(number) + ".log")
            with path.open("xb") as log:
                result = run(command, cwd=wrapper.parent, stdin=subprocess.DEVNULL,
                             stdout=log, stderr=subprocess.STDOUT, check=False)
            raw = path.read_bytes()
            retryable = result.returncode != 0 and retryable_asset_failure(raw.decode("utf-8", errors="replace"))
            record["attempts"].append({"attempt": number, "exit_code": result.returncode,
                                       "log": path.name, "bytes": len(raw),
                                       "sha256": hashlib.sha256(raw).hexdigest(),
                                       "retryable_asset_network_failure": retryable})
            if result.returncode == 0:
                record["status"] = "prepared_assets_only"
                return 0
            if not retryable or number == 3:
                return result.returncode if result.returncode > 0 else 1
            sleep(5 * number)
        raise AssertionError("Unreachable preparation state")
    finally:
        (output / "result.json").write_text(json.dumps(record, indent=2) + "\n", encoding="utf-8")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    code = prepare(root, args.output, source=os.environ.get("GITHUB_SHA", "local-diagnostic"))
    result = json.loads((args.output / "result.json").read_text(encoding="utf-8"))
    print(json.dumps({"status": result["status"], "attempts": len(result["attempts"]), "scope": result["scope"]}))
    raise SystemExit(code)

if __name__ == "__main__":
    main()
