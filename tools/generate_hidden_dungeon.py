#!/usr/bin/env python3
"""Regenerate the original Buried Annex native structure and SLR definition.

Only Python's standard library and Minecraft's native block palette are used.
No downloaded schematics, upstream dungeon layouts, scripts, or textures are
embedded. The sealed combat annex has no switches, riddles, or statue puzzle.
"""
from pathlib import Path
import gzip
import hashlib
import json
import struct

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "addon/src/main/resources/data/huntersgates"
SIZE = (29, 9, 47)


def utf(text):
    raw = text.encode("utf-8")
    return struct.pack(">H", len(raw)) + raw


def compound(values):
    return b"".join(bytes([kind]) + utf(name) + payload for name, (kind, payload) in values.items()) + b"\0"


def integer(value):
    return 3, struct.pack(">i", value)


def string(value):
    return 8, utf(value)


def sequence(kind, values):
    return 9, bytes([kind]) + struct.pack(">i", len(values)) + b"".join(values)


def vector(values):
    return sequence(3, [struct.pack(">i", value) for value in values])


def block_at(x, y, z):
    if y == 0:
        return "minecraft:polished_deepslate" if z >= 26 else "minecraft:stone_bricks"
    if y == 8 or x in (0, 28) or z in (0, 46):
        return "minecraft:deepslate_bricks" if z >= 26 else "minecraft:stone_bricks"
    if z == 19:
        # The only blocks the observer may remove. Native first-boss death is
        # authoritative; ordinary replacement/player blocks remain untouched.
        return "minecraft:polished_deepslate" if 13 <= x <= 15 and 1 <= y <= 4 else "minecraft:stone_bricks"
    if 20 <= z <= 25 and not 12 <= x <= 16:
        return "minecraft:deepslate_bricks"
    if x in (5, 23) and z in (7, 15, 30, 41) and y <= 6:
        return "minecraft:chiseled_stone_bricks" if y in (1, 6) else "minecraft:stone_bricks"
    if y == 7 and x in (7, 21) and z in (6, 16, 29, 43):
        return "minecraft:sea_lantern"
    if y == 1 and x in (2, 26) and (z in (8, 14) or z in (32, 40)):
        return "minecraft:chiseled_deepslate"
    return "minecraft:air"


def main():
    palette = []
    blocks = []
    for y in range(SIZE[1]):
        for z in range(SIZE[2]):
            for x in range(SIZE[0]):
                name = block_at(x, y, z)
                if name not in palette:
                    palette.append(name)
                blocks.append(compound({"pos": vector((x, y, z)), "state": integer(palette.index(name))}))
    root = compound({
        "DataVersion": integer(3955),
        "author": string("Hunters and Gates: original generated architecture"),
        "size": vector(SIZE),
        "palette": sequence(10, [compound({"Name": string(name)}) for name in palette]),
        "blocks": sequence(10, blocks),
        "entities": sequence(10, []),
    })
    structure = DATA / "structure/buried_annex.nbt"
    structure.parent.mkdir(parents=True, exist_ok=True)
    structure.write_bytes(gzip.compress(b"\x0a\0\0" + root, mtime=0))
    markers = [
        {"id": "entry", "type": "player_start", "position": [14, 1, 4]},
        {"id": "return", "type": "return_portal", "position": [14, 1, 2]},
        {"id": "outer_left", "type": "mob_spawn", "group": "outer_guards", "position": [9, 1, 10]},
        {"id": "outer_right", "type": "mob_spawn", "group": "outer_guards", "position": [19, 1, 10]},
        {"id": "outer_boss", "type": "boss_spawn", "group": "outer_boss", "position": [14, 1, 15]},
        {"id": "inner_left", "type": "elite_spawn", "group": "inner_guards", "position": [9, 1, 32]},
        {"id": "inner_right", "type": "elite_spawn", "group": "inner_guards", "position": [19, 1, 32]},
        {"id": "inner_boss", "type": "boss_spawn", "group": "inner_boss", "position": [14, 1, 40]},
    ]
    definition = {
        "format_version": 3, "generation": "preset", "ranks": ["D"],
        "structure": "huntersgates:buried_annex", "size": list(SIZE), "origin": [0, 0, 0],
        "level": 22,
        "default_mob_pool": "huntersgates:annex_outer", "boss_mob_pool": "huntersgates:annex_outer",
        "shell": {"enabled": True, "block": "minecraft:bedrock", "thickness": 1, "cover_floor": True, "cover_ceiling": True},
        "regions": [
            {"id": "outer_room", "type": "combat", "min": [1, 1, 3], "max": [27, 7, 18]},
            {"id": "inner_room", "type": "combat", "min": [1, 1, 26], "max": [27, 7, 45]},
        ],
        "markers": markers,
        "encounters": [
            {"id": "outer", "trigger_region": "outer_room", "waves": [
                {"id": "guards", "marker_group": "outer_guards", "pool": "huntersgates:annex_outer", "count": 2},
                {"id": "warden", "marker_group": "outer_boss", "pool": "huntersgates:annex_outer", "count": 1, "boss": True, "delay_ticks": 20},
            ]},
            {"id": "inner", "trigger_region": "inner_room", "waves": [
                {"id": "guards", "marker_group": "inner_guards", "pool": "huntersgates:annex_inner", "count": 2, "level": {"min": 26, "max": 28}},
                {"id": "keeper", "marker_group": "inner_boss", "pool": "huntersgates:annex_keeper", "count": 1, "boss": True, "delay_ticks": 20, "level": 30},
            ]},
        ],
    }
    resources = {"slr/dungeons/buried_annex.json": definition}
    for name, entity in (("outer", "husk"), ("inner", "vindicator"), ("keeper", "ravager")):
        resources[f"slr/mob_pools/annex_{name}.json"] = {"format_version": 2, "entries": [{"entity": "minecraft:" + entity, "weight": 1}]}
    for path, data in resources.items():
        output = DATA / path
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(json.dumps(data, indent=2) + "\n")
    manifest = {
        "schema": 1, "author": "Hunters and Gates", "source": "tools/generate_hidden_dungeon.py",
        "license": "Original project asset; same license as the repository.",
        "structure": str(structure.relative_to(ROOT)), "sha256": hashlib.sha256(structure.read_bytes()).hexdigest(),
        "dimensions": list(SIZE), "native_owner": "SLR DungeonRuntimeGenerator / DungeonEncounterRuntime",
        "description": "Original two-stage combat dungeon with a concealed ordinary annex; no puzzle or statue-trial content.",
    }
    (ROOT / "asset-library/hidden-dungeon.json").write_text(json.dumps(manifest, indent=2) + "\n")


if __name__ == "__main__":
    main()
