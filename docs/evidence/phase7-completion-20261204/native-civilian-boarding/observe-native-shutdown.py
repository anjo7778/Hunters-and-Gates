"""Read-only JVM inspection if the native Gradle run stalls while saving."""
import json
import os
from pathlib import Path
import subprocess
import sys
import time

owner_pid = int(sys.argv[1])
directory = Path(__file__).resolve().parent
log = directory / "fixed-code.log"
jcmd = "/workspace/scratch/1b79c3526799/toolchain/jdk-21.0.13.1+2/bin/jcmd"
saving_since = None

while True:
    try:
        os.kill(owner_pid, 0)
    except ProcessLookupError:
        break
    if log.exists():
        text = log.read_text(errors="replace")
        now = time.time()
        if "Saving worlds" in text:
            if saving_since is None:
                saving_since = now
            if now - saving_since >= 30 and now - log.stat().st_mtime >= 30:
                outcome = {"trigger": "native log stalled after Saving worlds for at least 30 seconds",
                           "captured_epoch": now, "read_only": True, "jvms": []}
                try:
                    listing = subprocess.run([jcmd, "-l"], capture_output=True, text=True, timeout=20)
                    (directory / "fixed-code-jvm-list.txt").write_text(listing.stdout + listing.stderr)
                    for line in listing.stdout.splitlines():
                        fields = line.split(maxsplit=1)
                        if not fields or not fields[0].isdigit() or "sun.tools.jcmd.JCmd" in line:
                            continue
                        pid = fields[0]
                        item = {"pid": pid, "description": fields[1] if len(fields) > 1 else ""}
                        try:
                            dump = subprocess.run([jcmd, pid, "Thread.print", "-l"], capture_output=True,
                                                  text=True, timeout=20)
                            (directory / ("fixed-code-threads-" + pid + ".txt")).write_text(dump.stdout + dump.stderr)
                            item["exit"] = dump.returncode
                        except Exception as failure:
                            item["error"] = str(failure)
                        outcome["jvms"].append(item)
                except Exception as failure:
                    outcome["error"] = str(failure)
                (directory / "fixed-code-shutdown-observation.json").write_text(json.dumps(outcome, indent=2) + "\n")
                break
    time.sleep(5)
