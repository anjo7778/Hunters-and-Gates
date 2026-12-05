#!/usr/bin/env python3
"""Reproduce the immutable, original Adaptive Practice v1 native resources.

Only the standard library and original vanilla blocks/entities are used. The
single arena contains no blocks obtainable by ordinary mining, containers,
loot tables, or embedded entities. Changing these bytes requires a new trial
version and a separately reviewed reward contract.
"""
from pathlib import Path
import hashlib
import json
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "addon/src/main/resources/data/huntersgates"
SIZE = (15, 6, 13)
DATA_VERSION = 3955
RULES = ("adaptive_practice_v1;roster=1..4;source=party_highest;range=1..1000;"
         "variance=0;waves=2+1;rewards=practice_only_v1")


def integer(value):
    return struct.pack(">i", value)


def string(value):
    raw = value.encode("utf-8")
    return struct.pack(">H", len(raw)) + raw


def named(kind, name, payload):
    return bytes([kind]) + string(name) + payload


def sequence(kind, values):
    return bytes([kind]) + integer(len(values)) + b"".join(values)


def compound(*fields):
    return b"".join(fields) + b"\0"


def block_at(x, y, z):
    if y in (0, SIZE[1] - 1) or x in (0, SIZE[0] - 1) or z in (0, SIZE[2] - 1):
        return 1
    # Original invisible light blocks make the arena readable without a
    # breakable material, item drop, or altered player status effect.
    if y == 4 and x in (3, 11) and z in (3, 9):
        return 2
    return 0


def structure_bytes():
    palette = [compound(named(8, "Name", string(name)))
               for name in ("minecraft:air", "minecraft:bedrock")]
    palette.append(compound(named(8, "Name", string("minecraft:light")),
                            named(10, "Properties", compound(
                                named(8, "level", string("15")),
                                named(8, "waterlogged", string("false"))))))
    blocks = [compound(named(9, "pos", sequence(3, [integer(x), integer(y), integer(z)])),
                       named(3, "state", integer(block_at(x, y, z))))
              for y in range(SIZE[1]) for z in range(SIZE[2]) for x in range(SIZE[0])]
    return named(10, "", compound(named(3, "DataVersion", integer(DATA_VERSION)),
                                 named(9, "size", sequence(3, [integer(n) for n in SIZE])),
                                 named(9, "palette", sequence(10, palette)),
                                 named(9, "blocks", sequence(10, blocks)),
                                 named(9, "entities", sequence(10, []))))


def structure_gzip():
    # A stored DEFLATE block fixes the complete compressed bytes independently
    # of Python/zlib versions, platform gzip metadata, or wall-clock time.
    raw = structure_bytes()
    if len(raw) > 65535:
        raise ValueError("Practice structure exceeds the reviewed stored-block bound")
    return (bytes.fromhex("1f8b08000000000000ff") + b"\x01"
            + struct.pack("<HH", len(raw), 65535 - len(raw)) + raw
            + struct.pack("<II", zlib.crc32(raw), len(raw)))


def resources():
    pool = "huntersgates:adaptive_practice_v1/vindicator"
    definition = {
        "format_version": 3, "generation": "preset", "ranks": ["D"],
        "structure": "huntersgates:gates/adaptive_practice_v1", "size": list(SIZE), "origin": [0, 0, 0],
        "level": {"source": "party_highest", "min": 1, "max": 1000, "variance": 0},
        "default_mob_pool": pool, "boss_mob_pool": pool,
        "shell": {"enabled": True, "block": "minecraft:bedrock", "thickness": 1,
                  "cover_floor": True, "cover_ceiling": True},
        "regions": [{"id": "arena", "type": "combat", "min": [1, 1, 1], "max": [13, 4, 11]}],
        "markers": [
            {"id": "entry", "type": "player_start", "position": [7, 1, 2]},
            {"id": "return", "type": "return_portal", "position": [7, 1, 11]},
            {"id": "guard_left", "type": "mob_spawn", "group": "guards", "position": [4, 1, 6]},
            {"id": "guard_right", "type": "mob_spawn", "group": "guards", "position": [10, 1, 6]},
            {"id": "champion", "type": "boss_spawn", "group": "champion", "position": [7, 1, 10]},
        ],
        "encounters": [{"id": "practice", "trigger_region": "arena", "waves": [
            {"id": "guards", "marker_group": "guards", "pool": pool, "count": 2},
            {"id": "champion", "marker_group": "champion", "pool": pool, "count": 1,
             "boss": True, "delay_ticks": 20},
        ]}],
    }
    mob_pool = {"format_version": 2, "entries": [{"entity": "minecraft:vindicator", "weight": 1, "xp": 0}]}
    return {
        "slr/dungeons/adaptive_practice_v1.json": (json.dumps(definition, indent=2) + "\n").encode("utf-8"),
        "slr/mob_pools/adaptive_practice_v1/vindicator.json": (json.dumps(mob_pool, indent=2) + "\n").encode("utf-8"),
        "structure/gates/adaptive_practice_v1.nbt": structure_gzip(),
    }


def fingerprint(values):
    """SHA-256 of length-prefixed UTF-8 rules, then sorted path/byte fields."""
    digest = hashlib.sha256()
    for value in [RULES.encode("utf-8")]:
        digest.update(integer(len(value))); digest.update(value)
    for path, value in sorted(values.items()):
        encoded = path.encode("utf-8")
        digest.update(integer(len(encoded))); digest.update(encoded)
        digest.update(integer(len(value))); digest.update(value)
    return digest.hexdigest()


def main():
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Read-only exact resource reproduction check")
    args = parser.parse_args()
    values = resources()
    for name, raw in values.items():
        path = DATA / name
        if args.check:
            if not path.is_file() or path.read_bytes() != raw:
                raise SystemExit("Adaptive Practice v1 resource differs: " + name)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(raw)
    print(json.dumps({"profile_sha256": fingerprint(values), "resources": {
        name: {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest()}
        for name, raw in sorted(values.items())}}, indent=2))


if __name__ == "__main__":
    main()
