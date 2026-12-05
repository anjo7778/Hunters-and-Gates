#!/usr/bin/env python3
"""Reproduce the bounded versioned Ashglass room; native pools retain rewards."""
from pathlib import Path
import hashlib
import json
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "addon/src/main/resources/data/huntersgates"
SIZE = (21, 8, 23)
RULES = "ashglass_vault_v1;fire_storm_entry;native_kill_objective;fixed22;waves2+1;native_kobold_rewards"


def integer(n):
    return struct.pack(">i", n)


def string(text):
    raw = text.encode("utf-8")
    return struct.pack(">H", len(raw)) + raw


def named(kind, key, data):
    return bytes([kind]) + string(key) + data


def compound(*fields):
    return b"".join(fields) + b"\0"


def sequence(kind, rows):
    return bytes([kind]) + integer(len(rows)) + b"".join(rows)


def block_at(x, y, z):
    if x in (0, SIZE[0] - 1) or y in (0, SIZE[1] - 1) or z in (0, SIZE[2] - 1):
        return 1
    if y == 6 and x in (4, 16) and z in (4, 18):
        return 2
    return 0


def structure():
    palette = [compound(named(8, "Name", string(name))) for name in ("minecraft:air", "minecraft:bedrock")]
    palette.append(compound(named(8, "Name", string("minecraft:light")), named(10, "Properties", compound(
        named(8, "level", string("15")), named(8, "waterlogged", string("false"))))))
    blocks = [compound(named(9, "pos", sequence(3, [integer(x), integer(y), integer(z)])),
                       named(3, "state", integer(block_at(x, y, z))))
              for y in range(SIZE[1]) for z in range(SIZE[2]) for x in range(SIZE[0])]
    raw = named(10, "", compound(named(3, "DataVersion", integer(3955)),
        named(9, "size", sequence(3, [integer(n) for n in SIZE])), named(9, "palette", sequence(10, palette)),
        named(9, "blocks", sequence(10, blocks)), named(9, "entities", sequence(10, []))))
    # Stored DEFLATE blocks have reproducible bytes across zlib versions.
    parts = [raw[i:i + 65535] for i in range(0, len(raw), 65535)]
    encoded = b"".join(bytes([int(i == len(parts) - 1)]) + struct.pack("<HH", len(p), 65535 - len(p)) + p
                       for i, p in enumerate(parts))
    return bytes.fromhex("1f8b08000000000000ff") + encoded + struct.pack("<II", zlib.crc32(raw), len(raw))


def resources():
    ordinary, boss = "slrdungeons:kobold_fortress_normal", "slrdungeons:kobold_fortress_boss"
    definition = {
        "format_version": 3, "generation": "preset", "ranks": ["D"],
        "structure": "huntersgates:gates/ashglass_vault_v1", "size": list(SIZE), "origin": [0, 0, 0],
        "level": 22, "default_mob_pool": ordinary, "boss_mob_pool": boss,
        "shell": {"enabled": True, "block": "minecraft:bedrock", "thickness": 1, "cover_floor": True, "cover_ceiling": True},
        "regions": [{"id": "vault", "type": "combat", "min": [1, 1, 1], "max": [19, 6, 21]}],
        "markers": [
            {"id": "entry", "type": "player_start", "position": [10, 1, 3]},
            {"id": "return", "type": "return_portal", "position": [10, 1, 2]},
            {"id": "guard_left", "type": "mob_spawn", "group": "guards", "position": [6, 1, 11]},
            {"id": "guard_right", "type": "mob_spawn", "group": "guards", "position": [14, 1, 11]},
            {"id": "warden", "type": "boss_spawn", "group": "warden", "position": [10, 1, 19]},
        ],
        "encounters": [{"id": "vault", "trigger_region": "vault", "waves": [
            {"id": "guards", "marker_group": "guards", "pool": ordinary, "count": 2},
            {"id": "warden", "marker_group": "warden", "pool": boss, "count": 1, "boss": True, "delay_ticks": 20},
        ]}],
    }
    return {"slr/dungeons/ashglass_vault_v1.json": (json.dumps(definition, indent=2) + "\n").encode(),
            "structure/gates/ashglass_vault_v1.nbt": structure()}


def fingerprint(values):
    h = hashlib.sha256()
    for raw in [RULES.encode()] + [part for name, value in sorted(values.items()) for part in (name.encode(), value)]:
        h.update(integer(len(raw))); h.update(raw)
    return h.hexdigest()


if __name__ == "__main__":
    values = resources()
    for name, value in values.items():
        p = DATA / name; p.parent.mkdir(parents=True, exist_ok=True); p.write_bytes(value)
    print(json.dumps({"profile_sha256": fingerprint(values), "files": {name: {"bytes": len(value), "sha256": hashlib.sha256(value).hexdigest()}
                     for name, value in values.items()}}, indent=2))
