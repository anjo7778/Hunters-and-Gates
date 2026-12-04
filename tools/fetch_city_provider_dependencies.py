"""Fetch only the two experimental generator pins; never alter the published pack."""
from __future__ import annotations
import argparse
import hashlib
import json
import os
from pathlib import Path
import tempfile
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]

def verify(path: Path, pin: dict) -> bool:
    if not path.is_file() or path.stat().st_size != pin["size"]:
        return False
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest() == pin["sha256"]

def fetch(pin: dict, target: Path) -> None:
    if verify(target, pin):
        return
    target.parent.mkdir(parents=True, exist_ok=True)
    temporary = None
    try:
        with tempfile.NamedTemporaryFile(dir=target.parent, prefix=target.name+".", suffix=".partial", delete=False) as out:
            temporary = Path(out.name)
            with urlopen(Request(pin["url"], headers={"User-Agent":"HuntersGates-GeneratorAudit/1"}), timeout=90) as response:
                total = 0
                while chunk := response.read(65536):
                    total += len(chunk)
                    if total > pin["size"]:
                        raise ValueError("Generator download exceeds its pinned size")
                    out.write(chunk)
        if not verify(temporary, pin):
            raise ValueError("Generator download does not match the pinned original bytes")
        os.replace(temporary, target)
    finally:
        if temporary is not None:
            temporary.unlink(missing_ok=True)

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify-only", action="store_true")
    args = parser.parse_args()
    lock = json.loads((ROOT/"addon/modern-city-dependencies.lock.json").read_text())
    for pin in lock["mods"]:
        path = ROOT/"addon/.runtime-libs"/pin["filename"]
        if not args.verify_only:
            fetch(pin, path)
        if not verify(path, pin):
            raise SystemExit("Missing or changed experimental generator: "+pin["filename"])
        print("Verified original "+pin["modId"]+" "+pin["version"]+" "+pin["sha256"])
if __name__ == "__main__":
    main()
