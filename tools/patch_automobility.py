"""Reproducible, MIT-permitted distribution fix for the exact official Automobility jar.

Upstream EntityMixin only performs client dismount synchronization but is registered
as a common mixin, resolving LocalPlayer on dedicated servers. Move that one entry
to the client list; every other archive entry and all bytecode remain unchanged.
"""
from __future__ import annotations

import hashlib
import io
import json
from pathlib import Path
from zipfile import ZipFile

SOURCE_SHA256 = "06f66575d4451cf003ff44ab52cf0f825d0ced7f0b250bcb037f143115a0a1a5"
PATCH = "automobility-client-entity-mixin-v1"


def patch(source: bytes) -> bytes:
    if hashlib.sha256(source).hexdigest() != SOURCE_SHA256:
        raise ValueError("The compatibility patch accepts only the reviewed upstream jar")
    output = io.BytesIO()
    with ZipFile(io.BytesIO(source)) as original, ZipFile(output, "w") as target:
        names = original.namelist()
        if len(set(names)) != len(names):
            raise ValueError("Duplicate archive entry")
        for entry in original.infolist():
            payload = original.read(entry)
            if entry.filename == "automobility.mixins.json":
                config = json.loads(payload)
                if config["mixins"].count("EntityMixin") != 1 or "EntityMixin" in config["client"]:
                    raise ValueError("Unexpected upstream mixin registration")
                config["mixins"].remove("EntityMixin")
                config["client"].append("EntityMixin")
                payload = (json.dumps(config, indent=2) + "\n").encode("utf-8")
            target.writestr(entry, payload)
    return output.getvalue()


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    result = patch(args.source.read_bytes())
    args.destination.write_bytes(result)
    print(f"{len(result)} bytes sha256 {hashlib.sha256(result).hexdigest()}")
