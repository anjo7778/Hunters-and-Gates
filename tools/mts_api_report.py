"""Read public API signatures from the exact MTS engine JAR; never load its code.

This is a static integration aid, not proof that any vehicle drives or saves.
The report contains no class files, method bodies, models or textures.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import shutil
import subprocess
import tempfile
import zipfile
from pathlib import Path

MAX_JAR = 128 * 1024 * 1024
MAX_CLASSES = 10000
MAX_SELECTED = 100
MAX_REPORT = 2 * 1024 * 1024
CLASS_NAME = re.compile(r"(?:[A-Za-z_$][A-Za-z0-9_$]*\.)+[A-Za-z_$][A-Za-z0-9_$]*\Z")
# Discovery only: these are search terms, not asserted released class names.
TERMS = re.compile(r"vehicle|packparser|packitem|itemvehicle|partengine|partseat|grounddevice|wrapperworld|wrappernbt|builderentity|entitybuilder|interfaceentity|interfacemanager|controlsystem|computedvariable", re.I)


def inspect(jar_path, expected_sha256):
    jar_path = Path(jar_path).resolve(strict=True)
    if not jar_path.is_file() or not 0 < jar_path.stat().st_size <= MAX_JAR:
        raise ValueError("Invalid engine archive size")
    data = jar_path.read_bytes()
    digest = hashlib.sha256(data).hexdigest()
    if digest != expected_sha256:
        raise ValueError("Engine SHA-256 does not match acquisition receipt")
    javap = shutil.which("javap")
    if not javap:
        raise RuntimeError("JDK javap is required")
    import io
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        names = [entry.filename for entry in archive.infolist()
                 if entry.filename.endswith(".class") and not entry.filename.startswith("META-INF/")]
        if len(names) > MAX_CLASSES or len(names) != len(set(names)):
            raise ValueError("Excessive or ambiguous class entries")
        classes = sorted(n[:-6].replace("/", ".") for n in names
                         if CLASS_NAME.fullmatch(n[:-6].replace("/", ".")))
    selected = [name for name in classes if TERMS.search(name.rsplit(".", 1)[-1]) and "$" not in name]
    if len(selected) > MAX_SELECTED:
        raise ValueError("Too many candidate API classes; narrow discovery terms")
    if not selected:
        raise ValueError("No vehicle-related classes discovered")
    # Work from the same verified byte buffer, avoiding a changed input file
    # between hashing and inspection. javap parses bytecode without executing it.
    with tempfile.TemporaryDirectory(prefix="hg-mts-api-") as temp:
        local = Path(temp) / "engine.jar"
        local.write_bytes(data)
        result = subprocess.run([javap, "-public", "-s", "-classpath", str(local), *selected],
                                capture_output=True, timeout=90, check=False)
    if result.returncode or result.stderr.strip():
        raise RuntimeError("Public signature inspection failed")
    if len(result.stdout) > MAX_REPORT:
        raise ValueError("Public signature report exceeds limit")
    return {"schema": 1, "status": "static_api_only", "sha256": digest,
            "size": len(data), "class_count": len(classes),
            "selected_classes": selected, "public_signatures": result.stdout.decode("utf-8"),
            "requires_native_verification": True}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--sha256", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    report = inspect(args.jar, args.sha256)
    with args.output.open("x", encoding="utf-8") as out:
        json.dump(report, out, indent=2)
        out.write("\n")
