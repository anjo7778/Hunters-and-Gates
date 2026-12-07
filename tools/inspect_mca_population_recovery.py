"""Read-only exact-donor check for the candidate MCA queue hook."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zipfile

FILENAME = "mca-neoforge-7.7.36-beta.3+1.21.1.jar"
SHA256 = "de4763d34a41cb84ffa392b87cdb23191beddda2323b56552a1a2fcd7c436fc3"
SIZE = 12141510
CLASS = "net.conczin.mca.server.SpawnQueue"
DESCRIPTOR = "(Lnet/minecraft/world/entity/Entity;)Z"


def admission_shape(output):
    sections = re.split(r"(?m)(?=^  (?:public|protected|private) )", output)
    methods = [x for x in sections if re.search(
        r"(?m)^  public boolean addVillager\(net\.minecraft\.world\.entity\.Entity\);$", x)]
    if len(methods) != 1:
        raise ValueError("Unexpected exact donor automatic admission method")
    body = methods[0]
    if "descriptor: " + DESCRIPTOR not in body or not all(
            marker in body for marker in ("overwriteOriginalVillagers", "villagerSpawnQueue", "ConcurrentLinkedQueue.add")):
        raise ValueError("Exact donor automatic admission shape differs from the candidate")
    return True


def inspect(path):
    if path.name != FILENAME or path.is_symlink() or not path.is_file() or path.stat().st_size != SIZE:
        raise ValueError("Unexpected pinned MCA archive")
    with path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != SHA256:
            raise ValueError("Pinned MCA archive hash mismatch")
    with zipfile.ZipFile(path) as archive:
        entry = CLASS.replace(".", "/") + ".class"
        entries = [x for x in archive.infolist() if x.filename == entry]
        if len(entries) != 1 or not 0 < entries[0].file_size < 256_000:
            raise ValueError("Missing, duplicated or oversized native queue")
        class_sha = hashlib.sha256(archive.read(entries[0])).hexdigest()
    result = subprocess.run(["javap", "-classpath", str(path), "-p", "-s", "-c", CLASS],
                            check=True, text=True, capture_output=True, timeout=20)
    if len(result.stdout) > 512_000:
        raise ValueError("Excessive queue inventory")
    admission_shape(result.stdout)
    return {"scope": "pinned-native-queue-ABI-only", "archive": FILENAME, "sha256": SHA256,
            "class": CLASS, "class_sha256": class_sha, "method": "addVillager",
            "descriptor": DESCRIPTOR, "native_gameplay_passed": False,
            "approved_for_activation": False}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    print(json.dumps(inspect(parser.parse_args().archive), indent=2))
