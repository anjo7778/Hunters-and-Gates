"""Bounded, read-only inventory of the pinned native dungeon rank contracts."""
import json
import re
import subprocess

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

# Existing top-level classes found in the exact 0.34.1-beta inventory, artifact
# 15560741045. Missing classes are not fabricated or treated as working hooks.
EXPANSION_LIFECYCLE_CLASSES = (
    "fr.saruki.slrdungeons.api.DungeonRank",
    "fr.saruki.slrdungeons.compat.solocraft.GateOpener",
    "fr.saruki.slrdungeons.dungeon.access.DungeonBinding",
    "fr.saruki.slrdungeons.dungeon.access.GateAccessHandler",
    "fr.saruki.slrdungeons.dungeon.definition.DungeonEntry",
    "fr.saruki.slrdungeons.dungeon.GateOffer",
    "fr.saruki.slrdungeons.dungeon.GateSeeding",
    "fr.saruki.slrdungeons.mixin.NaturalGateBindMixin",
    "fr.saruki.slrdungeons.dungeon.OfflineInstances",
    "fr.saruki.slrdungeons.dungeon.InstanceHousekeeping",
    "fr.saruki.slrdungeons.dungeon.GateSiteReclaim",
    "fr.saruki.slrdungeons.config.DungeonBalance",
    "fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat",
    "fr.saruki.slrdungeons.dungeon.definition.ContentIndex",
    "fr.saruki.slrdungeons.util.SlrWorlds",
    "fr.saruki.slrdungeons.dungeon.access.RankAccess",
    "fr.saruki.slrdungeons.dungeon.DungeonScalingHandler",
    "fr.saruki.slrdungeons.compat.solocraft.GateAppearance",
)
SLR_LIFECYCLE_CLASSES = (
    "net.solocraft.dungeon.DatapackDungeonGateHandler",
    "net.solocraft.dungeon.ProceduralDungeonRank",
    "net.solocraft.dungeon.runtime.DungeonSiteAllocator",
    "net.solocraft.dungeon.runtime.DungeonRuntimeGenerator",
)
MAX_TRACE_REFERENCES = 1024
MAX_TRACE_CHARS = 2_000_000
TRACE_PREFIXES = ("fr/saruki/slrdungeons/", "net/solocraft/",
                  "net/minecraft/server/level/ServerLevel", "net/minecraft/server/level/ServerPlayer",
                  "net/minecraft/server/MinecraftServer", "net/minecraft/resources/ResourceKey",
                  "net/minecraft/resources/ResourceLocation", "net/minecraft/nbt/CompoundTag")
TRACE_COMMENT = re.compile(r"^\s*\d+:\s+[a-z][a-z0-9_]*\b.*?// (Method|InterfaceMethod|Field|String) (.+)$")


def lifecycle_classes(members, project):
    """Select only present, reviewed native classes from the verified JAR."""
    targets = {1003429: SLR_LIFECYCLE_CLASSES, 1679201: EXPANSION_LIFECYCLE_CLASSES}.get(project, ())
    present = set(members)
    return tuple(name for name in targets
                 if name.replace(".", "/") + ".class" in present)


def summarize_lifecycle_references(output):
    """Extract bounded method/field references and relevant resource literals.

    Do not retain instructions, offsets, operands, or full donor method bodies.
    References are possible static dependencies, not proof of runtime routing.
    """
    if len(output) > MAX_TRACE_CHARS:
        raise ValueError("Native lifecycle reference output exceeds bound")
    method = None
    references = set()
    truncated = False
    for line in output.splitlines():
        if line.startswith("  ") and not line.startswith("   "):
            header = line.strip()
            if header == "static {};":
                method = "<clinit>"
            elif "(" in header and header.endswith(";"):
                method = header
            elif header.endswith(";"):
                method = None
        match = TRACE_COMMENT.match(line)
        if method is None or match is None:
            continue
        kind, target = match.groups()
        target = target.strip()
        if len(target) > 768:
            truncated = True
            continue
        if kind == "String":
            # Only exact resource IDs or compact gate/rank keys, never prose.
            keep = bool(RESOURCE.fullmatch(target)) or (
                bool(re.fullmatch(r"[A-Za-z0-9_.:/-]{1,180}", target))
                and any(word in target.lower() for word in ("gate", "rank", "dungeon", "instance")))
        else:
            # javap omits the owner on references to the declaring class.
            member = target.split(":", 1)[0]
            keep = target.startswith(TRACE_PREFIXES) or (
                ":" in target and "/" not in member and "." not in member
                and bool(re.fullmatch(r'[A-Za-z0-9_$"<>]+', member)))
        if not keep:
            continue
        ref = (method, kind, target)
        if ref in references:
            continue
        if len(references) == MAX_TRACE_REFERENCES:
            truncated = True
            continue
        references.add(ref)
    return {"reference_count": len(references), "truncated": truncated,
            "references": [{"caller": caller, "kind": kind, "target": target}
                           for caller, kind, target in sorted(references)]}


def inspect_lifecycle_references(path, classes):
    """Inspect pinned donor references only; never load or execute donor classes."""
    result = {}
    for cls in classes:
        try:
            proc = subprocess.run(["javap", "-c", "-p", "-classpath", str(path), cls],
                                  capture_output=True, text=True, timeout=15)
            if proc.returncode:
                result[cls] = {"available": False}
            else:
                result[cls] = {"available": True, **summarize_lifecycle_references(proc.stdout)}
        except (subprocess.TimeoutExpired, ValueError):
            result[cls] = {"available": False, "bounded_inspection_failed": True}
    return result
