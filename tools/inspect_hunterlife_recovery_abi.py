"""Read exact reviewed donor signatures needed to reconstruct private integration seams.

This is bounded metadata only: no donor binaries, textures, method bodies, source
decompilation, runtime activation, or unsupported API assumptions are published.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
MAX_CLASS = 512 * 1024
MAX_OUTPUT = 2 * 1024 * 1024
MAX_CLASSES = 180

HUNTER_TERMS = re.compile(
    r"phone|contact|relationship|friend|romance|bond|companion|partner|rescu|downed|reviv|memory|presence|follow|gift|network|payload|config",
    re.IGNORECASE,
)
FIXED = {
    "mca-crime": (
        "dev.otectus.mcacrime.compat.ReviveCompat",
        "dev.otectus.mcacrime.compat.revive.PlayerReviveAdapter",
        "dev.otectus.mcacrime.McaCrimeConfig",
        "dev.otectus.mcacrime.McaCrimeConfig$Common",
    ),
    "playerrevive": (
        "team.creative.playerrevive.PlayerRevive",
        "team.creative.playerrevive.api.IBleeding",
        "team.creative.playerrevive.server.PlayerReviveServer",
    ),
    "minecraft-comes-alive-reborn": ("net.conczin.mca.server.SpawnQueue",),
}


def verified_archive(directory, item):
    filename = item["filename"]
    path = directory / filename
    if Path(filename).name != filename or "\\" in filename or (
            not path.is_file() or path.is_symlink() or path.stat().st_size != item["size"]):
        raise ValueError("Missing or unsafe pinned archive: " + filename)
    with path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != item["sha256"]:
            raise ValueError("Changed reviewed archive: " + filename)
    return path


def inventory(path, role):
    with zipfile.ZipFile(path) as jar:
        infos = jar.infolist()
        if len(infos) > 100000:
            raise ValueError("Excessive archive entries")
        names = {}
        for info in infos:
            if not info.filename.endswith(".class") or info.filename.startswith("META-INF/"):
                continue
            name = info.filename[:-6].replace("/", ".")
            if name in names or not 0 < info.file_size <= MAX_CLASS:
                raise ValueError("Invalid class metadata: " + name)
            names[name] = info.file_size
    if role == "hunterlife":
        # Do not accidentally match all classes solely because the package is
        # com.hunterbond. Inspect class basenames and non-root package segments.
        selected = sorted(name for name in names if name.startswith("com.hunterbond.")
                          and HUNTER_TERMS.search(name[len("com.hunterbond."):])
                          and not re.search(r"\$\d+(?:$|\$)",name))
    else:
        selected = list(FIXED[role])
    if not selected or len(selected) > MAX_CLASSES or any(n not in names for n in selected):
        raise ValueError("Missing/excessive native signature candidates: " + role)
    signatures = {}
    total = 0
    for start in range(0, len(selected), 12):
        group = selected[start:start+12]
        result = subprocess.run(["javap", "-classpath", str(path), "-p", "-s", *group],
                                check=True, capture_output=True, text=True, timeout=30)
        data = result.stdout
        total += len(data.encode("utf-8"))
        if total > MAX_OUTPUT:
            raise ValueError("Excessive native signature metadata")
        # javap -s -p prints declarations and JVM descriptors, never code.
        signatures[str(start)] = {"classes":group, "declarations":data}
    return {"class_count":len(names), "class_names":sorted(names),
            "selected_count":len(selected),"signature_batches":signatures}


def inspect(directory):
    lock = json.loads((ROOT/"addon/hunterlife-dependency-trial.audit.json").read_text(encoding="utf-8"))
    if lock.get("scope") != "isolated-hunterlife-dependency-trial-only" or lock.get("approvedForActivation") is not False:
        raise ValueError("Wrong reviewed trial lock")
    roles = {"hunterlife":lock["hunter"]}
    for role in FIXED:
        item, = [x for x in lock["dependencies"] if x["role"] == role]
        roles[role] = item
    report = {}
    for role, item in roles.items():
        path = verified_archive(directory, item)
        report[role] = {"filename":item["filename"], "sha256":item["sha256"],
                        **inventory(path, role)}
    return {"schema":1, "scope":"exact-donor-signatures-only", "archives":report,
            "native_gameplay_passed":False, "approved_for_activation":False}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory",type=Path,required=True)
    print(json.dumps(inspect(parser.parse_args().directory),indent=2))
