"""Prepare only the exact audited Auras JAR in an explicitly supplied disposable directory."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
from pathlib import Path
import subprocess
import zipfile

from audit_slr_addons import fetch, inspect
from verify_slr_addon_trial import reviewed_candidates

ROOT = Path(__file__).resolve().parents[1]
AUDIT = ROOT / "addon/slr-addon-trial.audit.json"


def verify_auras(raw: bytes, pin: dict) -> dict:
    if (len(raw) != pin["size"] or hashlib.sha256(raw).hexdigest() != pin["sha256"]
            or hashlib.sha512(raw).hexdigest() != pin["sha512"]):
        raise ValueError("Auras bytes differ from the successful official CDN audit")
    observed = inspect("auras", raw, "official-cdn-observed")
    for key in ("modIds", "license", "dependencies", "mixins", "nestedJarsDeclared"):
        if observed[key] != pin[key]:
            raise ValueError("Auras metadata differs from the reviewed archive: " + key)
    return observed


def signatures(jar: Path, raw: bytes) -> str:
    # Public declarations only, no class initialization or execution.
    # This identifies the actual API candidate surface rather than guessing names.
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        classes = sorted({name[:-6].replace("/", ".") for name in archive.namelist()
                          if name.endswith(".class") and "$" not in name
                          and not name.startswith("META-INF/") and "/" in name})
    if not 1 <= len(classes) <= 100:
        raise ValueError("Unexpected Auras class inventory")
    chunks = []
    for name in classes:
        output = subprocess.run(["javap", "-classpath", str(jar), "-public", name],
                                check=True, capture_output=True, text=True, timeout=20).stdout
        if len(output) > 32768:
            raise ValueError("Oversized signature output")
        chunks.append(output)
    return "\n".join(chunks)


def prepare(directory: Path) -> Path:
    pin, = reviewed_candidates(json.loads(AUDIT.read_text(encoding="utf-8")), "auras")
    # Only a new disposable directory is permitted; never use a live mods directory.
    directory.mkdir(parents=False, exist_ok=False)
    raw = fetch("auras")
    observed = verify_auras(raw, pin)
    jar = directory / pin["filename"]
    with jar.open("xb") as stream:
        stream.write(raw)
    with (directory / "auras-public-signatures.txt").open("x", encoding="utf-8") as stream:
        stream.write(signatures(jar, raw))
    with (directory / "auras-observation.json").open("x", encoding="utf-8") as stream:
        json.dump(observed, stream, indent=2, sort_keys=True)
        stream.write("\n")
    return jar


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", required=True, type=Path)
    args = parser.parse_args()
    print("Prepared verified trial-only archive:", prepare(args.directory))


if __name__ == "__main__":
    main()
