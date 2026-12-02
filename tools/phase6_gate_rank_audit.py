"""Bounded, read-only inventory of the pinned native dungeon rank contracts."""
import json
import re

MAX_GATE_RESOURCE_FILES = 2048
MAX_GATE_RESOURCE_BYTES = 128_000
RANK_ENUMS = {
    1003429: "net.solocraft.dungeon.ProceduralDungeonRank",
    1679201: "fr.saruki.slrdungeons.api.DungeonRank",
}
UPPER_RANKS = ("SS", "NATIONAL", "GOD")
RANK_FIELDS = ("ranks", "rank", "allowed_ranks", "allowedRanks")
DIMENSION_FIELDS = ("dimension", "dimensions", "dimension_id", "target_dimension")
RESOURCE = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+")
DIMENSION_PATH = re.compile(r"data/([a-z0-9_.-]+)/(dimension|dimension_type)/([a-z0-9_./-]+)\.json")
DUNGEON_PATH = re.compile(r"data/([a-z0-9_.-]+)/(?:slr/dungeons|dungeons|dungeon)/([a-z0-9_./-]+)\.json")


def rank_constants(project, signatures):
    """Read declared public enum constants, not ordinal or rank arithmetic."""
    enum = RANK_ENUMS.get(project)
    if enum is None:
        return []
    api = signatures.get(enum, {})
    if not api.get("available"):
        return []
    return re.findall(r"^\s*public static final " + re.escape(enum) + r" ([A-Z][A-Z0-9_]*);\s*$",
                      api.get("public_signatures", ""), re.M)


def string_list(value):
    if isinstance(value, str):
        value = [value]
    if not isinstance(value, list) or len(value) > 64 or any(
            not isinstance(x, str) or not x or len(x) > 256 for x in value):
        return None
    return value


def inspect_gate_resources(jar, members, project):
    """Inventory exact resource IDs and explicitly declared ranks, not routing."""
    if project not in RANK_ENUMS:
        return None
    dimensions, dimension_types, definitions, non_objects = [], [], [], []
    examined = 0
    for name in sorted(members):
        dimension = DIMENSION_PATH.fullmatch(name)
        dungeon = DUNGEON_PATH.fullmatch(name)
        if dimension is None and dungeon is None:
            continue
        match = dimension or dungeon
        path = match.group(match.lastindex)
        if any(part in ("", ".", "..") for part in path.split("/")):
            raise ValueError("Unsafe native gate resource: " + name)
        examined += 1
        if examined > MAX_GATE_RESOURCE_FILES or jar.getinfo(name).file_size > MAX_GATE_RESOURCE_BYTES:
            raise ValueError("Native gate resource audit exceeds bound: " + name)
        content = json.loads(jar.read(name))
        if not isinstance(content, dict):
            non_objects.append(name)
            continue
        resource_id = match.group(1) + ":" + path
        if dimension is not None:
            if dimension.group(2) == "dimension_type":
                dimension_types.append(resource_id)
            else:
                kind = content.get("type")
                dimensions.append({"id": resource_id,
                                   "type": kind if isinstance(kind, str) and RESOURCE.fullmatch(kind) else None,
                                   "inline_type": isinstance(kind, dict)})
            continue
        ranks, declared_dimensions, unsupported = {}, {}, []
        for key in RANK_FIELDS + DIMENSION_FIELDS:
            if key not in content:
                continue
            values = string_list(content[key])
            if values is None or (key in DIMENSION_FIELDS and any(not RESOURCE.fullmatch(x) for x in values)):
                unsupported.append(key)
            else:
                (ranks if key in RANK_FIELDS else declared_dimensions)[key] = values
        definitions.append({"id": resource_id, "resource": name, "rank_fields": ranks,
                            "declared_dimension_fields": declared_dimensions,
                            "unsupported_fields": unsupported})
    return {"status": "metadata_only", "resources_examined": examined,
            "dimension_ids": dimensions, "dimension_type_ids": dimension_types,
            "dungeon_definitions": definitions, "non_object_resources": non_objects,
            "upper_rank_candidates": {rank: sorted({row["resource"] for row in definitions
                if any(value.upper() == rank for values in row["rank_fields"].values() for value in values)})
                for rank in UPPER_RANKS},
            "runtime_routing_verified": False}
