"""Inventory the pinned gate/forge resource contracts, without executing donor code.
The full-pack CI downloader must have prepared the exact locked JARs first.
"""
from __future__ import annotations
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tomllib
import zipfile
from phase6_gate_rank_audit import (RANK_ENUMS, EXPANSION_LIFECYCLE_CLASSES, inspect_gate_resources,
                                    rank_constants, lifecycle_classes, inspect_lifecycle_references)

ROOT = Path(__file__).resolve().parents[1]
PROJECTS = (1003429, 1673957, 1679201, 1686831)
MAX_RECIPE_BYTES = 128_000
MAX_SIGNATURE_CLASSES = 20
MAX_REPORTED_RECIPES = 400
MAX_EXTRA_SIGNATURE_CLASSES = 40
CLASS_PATTERNS = (
    "DungeonMobLevelAdapter", "DungeonInstanceManager", "DungeonInstance",
    "DungeonManager", "DungeonInstanceSavedData", "GateInstance",
    "GateInstanceManager", "GateGeneration", "GatePlacement", "GuildGateHelper",
    "GuildStorageManager", "GateOperationsManager", "GateEntryManager",
    "ForgingRecipe", "SmithingRecipe", "AlloyRecipe", "ForgeRecipe",
    "ForgeBlockEntity", "ForgeMenu", "ForgeworksItems", "ModRecipes",
)

def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()

def verify_pin(path: Path, pin: dict) -> None:
    if path.stat().st_size != pin["size"]:
        raise ValueError("Native dependency size mismatch: " + path.name)
    with path.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if digest != pin["sha256"]:
        raise ValueError("Native dependency hash mismatch: " + path.name)

def names_for(value) -> list[str]:
    result = set()
    def walk(v):
        if isinstance(v, str) and re.fullmatch(r"[#]?[a-z0-9_.-]+:[a-z0-9_./-]+", v):
            result.add(v)
        elif isinstance(v, list):
            for item in v:
                walk(item)
        elif isinstance(v, dict):
            for item in v.values():
                walk(item)
    walk(value)
    return sorted(result)

# Exact runtime classes selected from the first hash-pinned audit, not guessed hooks.
NATIVE_DETAIL_PREFIXES = {
    1003429: (
        RANK_ENUMS[1003429],
        "net.solocraft.dungeon.runtime.DungeonRuntimeGenerator",
        "net.solocraft.dungeon.runtime.DungeonInstanceSavedData",
        "net.solocraft.dungeon.runtime.DungeonMobLevelAdapter",
        "net.solocraft.dungeon.runtime.DungeonEncounterRuntime",
        "net.solocraft.dungeon.runtime.DungeonSiteAllocator",
        "net.solocraft.dungeon.runtime.DungeonTemplatePlacer",
        "net.solocraft.dungeon.runtime.DungeonShellBuilder",
        "net.solocraft.dungeon.runtime.layout.DungeonLayoutPlan",
        "net.solocraft.dungeon.runtime.layout.DungeonLayoutPreview",
        "net.solocraft.dungeon.runtime.layout.DungeonLayoutPlanner",
        "net.solocraft.dungeon.data.DungeonDataSnapshot",
        "net.solocraft.dungeon.runtime.layout.DungeonRoomGeometry",
        "net.solocraft.dungeon.data.DungeonDefinition",
        "net.solocraft.dungeon.data.DungeonRoomDefinition",
        "net.solocraft.dungeon.DatapackDungeonGateHandler",
    ),
    1673957: (
        "net.slrforge.block.entity.ForgeTileEntity",
        "net.slrforge.block.entity.ManaPylonTileEntity",
        "net.slrforge.block.entity.ManaAnvilTileEntity",
        "net.slrforge.world.inventory.ManaPylonMenu",
        "net.slrforge.world.inventory.ManaAnvilMenu",
        "net.slrforge.init.SlrForgeModBlocks",
        "net.slrforge.init.SlrForgeModBlockEntities",
        "net.slrforge.block.entity.AbstractStationTileEntity",
        "net.slrforge.world.inventory.AbstractStationMenu",
        "net.slrforge.init.SlrForgeModItems",
        "net.slrforge.data.MaterialDropChances",
        "net.slrforge.procedures.MonsterMaterialDropProcedure",
    ),
    1679201: EXPANSION_LIFECYCLE_CLASSES,
}

def detailed_classes(members, project):
    """Include existing nested records and lifecycle enums; no arbitrary class execution."""
    classes = set()
    discovered = set()
    for member in members:
        if not re.fullmatch(r"[a-zA-Z0-9_/$]+\.class", member):
            continue
        name = member[:-6].replace("/", ".")
        # Omit compiler-generated anonymous classes.
        if any(not part or part[0].isdigit() for part in name.split("$")[1:]):
            continue
        if any(name == p or name.startswith(p + "$") for p in NATIVE_DETAIL_PREFIXES.get(project, ())):
            classes.add(name)
        # Inspect actual class names matching workstation/network roles even when
        # the locked donor uses a different suffix. Public signatures only.
        if project == 1673957 and "$" not in name and re.search(
                r"(ManaPylon|ManaAnvil|ManaNetwork|ManaStorage)",name.rsplit(".",1)[-1]):
            discovered.add(name)
    prefixes = NATIVE_DETAIL_PREFIXES.get(project, ())
    # Prioritize all selected top-level classes, then the nested API records.
    ordered = sorted(classes, key=lambda name: (
        "$" in name, next(i for i,p in enumerate(prefixes) if name==p or name.startswith(p+"$")), name
    ))
    ordered += sorted(discovered-classes)
    return ordered[:MAX_EXTRA_SIGNATURE_CLASSES]

def summarize_shape(value, depth=0):
    """Record codec shapes without reproducing native recipe content."""
    if depth > 5:
        return "nested"
    if isinstance(value, dict):
        return {k: summarize_shape(v, depth+1) for k,v in sorted(value.items())}
    if isinstance(value, list):
        types = []
        for item in value[:16]:
            shape = summarize_shape(item, depth+1)
            if shape not in types:
                types.append(shape)
        return {"kind": "array", "length": len(value), "element_shapes": types}
    if type(value) is bool:
        return "boolean"
    if type(value) is int:
        return "integer"
    if isinstance(value, float):
        return "number"
    if isinstance(value, str):
        return "resource_id" if re.fullmatch(r"[#]?[a-z0-9_.-]+:[a-z0-9_./-]+", value) else "string"
    return "null"

def inspect(path: Path, pin: dict) -> dict:
    verify_pin(path, pin)
    with zipfile.ZipFile(path) as jar:
        members = jar.namelist()
        if len(members) != len(set(members)):
            raise ValueError("Ambiguous duplicate JAR members")
        gate_resources = inspect_gate_resources(jar, members, pin["projectID"])
        lifecycle_targets = lifecycle_classes(members, pin["projectID"])
        meta = next((name for name in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml") if name in members), None)
        mods = tomllib.loads(jar.read(meta).decode("utf-8")).get("mods", []) if meta else []
        recipes = []
        recipe_types = {}
        recipe_shapes = {}
        all_recipe_resource_ids = set()
        candidate_classes = []
        classes = []
        for name in sorted(members):
            if re.fullmatch(r"data/[^/]+/recipes?/.+\.json", name):
                if jar.getinfo(name).file_size > MAX_RECIPE_BYTES:
                    raise ValueError("Oversized native recipe: " + name)
                recipe = json.loads(jar.read(name))
                if not isinstance(recipe, dict):
                    continue
                kind = recipe.get("type", "unknown")
                if not isinstance(kind, str):
                    kind = "unknown"
                recipe_types[kind] = recipe_types.get(kind, 0) + 1
                if pin["projectID"] == 1673957:
                    fields = {k: v for k, v in recipe.items() if k not in ("type", "group", "category", "show_notification")}
                    resource_ids = names_for(fields)
                    all_recipe_resource_ids.update(resource_ids)
                    recipes.append({"resource": name, "type": kind, "resource_ids": resource_ids,
                                    "fields": sorted(fields)})
                    shape = summarize_shape(fields)
                    samples = recipe_shapes.setdefault(kind, [])
                    numeric = {key: fields[key] for key in ("tier", "mana", "time")
                               if type(fields.get(key)) is int}
                    if len(samples) < 6 and not any(x["shape"] == shape and x["numeric"] == numeric for x in samples):
                        samples.append({"resource": name, "shape": shape, "numeric": numeric})
            if name.endswith(".class") and "$" not in name and re.fullmatch(r"[a-zA-Z0-9_/$]+\.class", name):
                qualified = name[:-6].replace("/", ".")
                simple = qualified.rsplit(".", 1)[-1]
                if any(pattern.lower() in simple.lower() for pattern in CLASS_PATTERNS):
                    candidate_classes.append(qualified)
                if pin["projectID"] == 1673957 and re.search(r"recipe|forge|alloy|material|regist", simple, re.I):
                    classes.append(qualified)
                elif re.search(r"instance|dungeon|gate|storage|mining|spawn", simple, re.I):
                    classes.append(qualified)
        extra_classes = detailed_classes(members, pin["projectID"])
        classes = sorted(set(classes))
        candidate_classes = sorted(set(candidate_classes), key=lambda c: (
            next((i for i, name in enumerate(CLASS_PATTERNS) if name.lower() in c.rsplit(".",1)[-1].lower()), 999), c))
        if pin["projectID"] == 1673957:
            candidate_classes += [c for c in classes if c not in candidate_classes and re.search(r"recipe|blockentity|registry", c, re.I)]
    signatures = {}
    primary = candidate_classes[:MAX_SIGNATURE_CLASSES]
    for cls in dict.fromkeys(primary + extra_classes):
        proc = subprocess.run(["javap", "-public", "-s", "-constants", "-classpath", str(path), cls],
                              capture_output=True, text=True, timeout=15)
        if proc.returncode:
            signatures[cls] = {"available": False}
        else:
            signatures[cls] = {"available": True, "public_signatures": proc.stdout[:12000]}
    if gate_resources is not None:
        gate_resources["rank_enum_class"] = RANK_ENUMS[pin["projectID"]]
        gate_resources["declared_rank_constants"] = rank_constants(pin["projectID"], signatures)
        gate_resources["lifecycle_reference_inventory"] = inspect_lifecycle_references(path, lifecycle_targets)
    return {"project_id": pin["projectID"], "filename": path.name, "sha256": pin["sha256"],
            "gate_rank_resources": gate_resources,
            "mods": [{"mod_id": m.get("modId"), "version": m.get("version")} for m in mods],
            "recipe_types": recipe_types, "forgeworks_recipe_count": len(recipes),
            "forgeworks_recipes": recipes[:MAX_REPORTED_RECIPES],
            "forgeworks_recipe_shapes": recipe_shapes,
            "forgeworks_recipe_resource_ids": sorted(all_recipe_resource_ids)[:2000],
            "detailed_lifecycle_classes": extra_classes,
            "forgeworks_recipe_list_truncated": len(recipes) > MAX_REPORTED_RECIPES,
            "relevant_class_count": len(classes), "relevant_classes": classes[:250],
            "public_api_candidates": signatures}

def audit(root: Path = ROOT) -> dict:
    lock = json.loads((root / "pack.lock.json").read_text())
    pins = {p["projectID"]: p for p in lock["mods"]}
    result = []
    for project in PROJECTS:
        pin = pins[project]
        name = pin["filename"]
        if Path(name).name != name or not name.endswith(".jar"):
            raise ValueError("Invalid locked native filename")
        result.append(inspect(root / "addon" / ".runtime-libs" / name, pin))
    report = {"schema": 1, "status": "metadata_and_public_api_only", "dependencies": result}
    out = root / "test-results" / "powers" / "phase6-native-resource-audit.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    for item in result:
        print(f"PHASE6_NATIVE {item['filename']}: {len(item['recipe_types'])} recipe types; "
              f"{item['relevant_class_count']} candidate classes; {len(item['public_api_candidates'])} public signatures inspected")
        if item["project_id"] == 1673957:
            print("PHASE6_FORGE_RECIPE_TYPES " + json.dumps(item["recipe_types"], sort_keys=True))
        if item["gate_rank_resources"] is not None:
            rank_report = item["gate_rank_resources"]
            print("PHASE6_GATE_RANK_METADATA " + json.dumps({
                "project": item["project_id"], "constants": rank_report["declared_rank_constants"],
                "dimensions": [d["id"] for d in rank_report["dimension_ids"]],
                "upper_rank_candidate_counts": {k: len(v) for k, v in rank_report["upper_rank_candidates"].items()},
                "lifecycle_classes": list(rank_report["lifecycle_reference_inventory"]),
                "runtime_routing_verified": False}, sort_keys=True))
        for cls in item["public_api_candidates"]:
            print("PHASE6_API_CANDIDATE " + cls)
    return report

if __name__ == "__main__":
    audit()
