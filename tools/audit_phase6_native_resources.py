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

ROOT = Path(__file__).resolve().parents[1]
PROJECTS = (1003429, 1673957, 1679201, 1686831)
MAX_RECIPE_BYTES = 128_000
MAX_SIGNATURE_CLASSES = 20
MAX_REPORTED_RECIPES = 120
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

def inspect(path: Path, pin: dict) -> dict:
    verify_pin(path, pin)
    with zipfile.ZipFile(path) as jar:
        members = jar.namelist()
        if len(members) != len(set(members)):
            raise ValueError("Ambiguous duplicate JAR members")
        meta = next((name for name in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml") if name in members), None)
        mods = tomllib.loads(jar.read(meta).decode("utf-8")).get("mods", []) if meta else []
        recipes = []
        recipe_types = {}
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
                    recipes.append({"resource": name, "type": kind, "resource_ids": names_for(fields),
                                    "fields": sorted(fields)})
            if name.endswith(".class") and "$" not in name and re.fullmatch(r"[a-zA-Z0-9_/$]+\.class", name):
                qualified = name[:-6].replace("/", ".")
                simple = qualified.rsplit(".", 1)[-1]
                if any(pattern.lower() in simple.lower() for pattern in CLASS_PATTERNS):
                    candidate_classes.append(qualified)
                if pin["projectID"] == 1673957 and re.search(r"recipe|forge|alloy|material|regist", simple, re.I):
                    classes.append(qualified)
                elif re.search(r"instance|dungeon|gate|storage|mining|spawn", simple, re.I):
                    classes.append(qualified)
        classes = sorted(set(classes))
        candidate_classes = sorted(set(candidate_classes), key=lambda c: (
            next((i for i, name in enumerate(CLASS_PATTERNS) if name.lower() in c.rsplit(".",1)[-1].lower()), 999), c))
        if pin["projectID"] == 1673957:
            candidate_classes += [c for c in classes if c not in candidate_classes and re.search(r"recipe|blockentity|registry", c, re.I)]
    signatures = {}
    for cls in candidate_classes[:MAX_SIGNATURE_CLASSES]:
        proc = subprocess.run(["javap", "-public", "-s", "-classpath", str(path), cls],
                              capture_output=True, text=True, timeout=15)
        if proc.returncode:
            signatures[cls] = {"available": False}
        else:
            signatures[cls] = {"available": True, "public_signatures": proc.stdout[:12000]}
    return {"project_id": pin["projectID"], "filename": path.name, "sha256": pin["sha256"],
            "mods": [{"mod_id": m.get("modId"), "version": m.get("version")} for m in mods],
            "recipe_types": recipe_types, "forgeworks_recipe_count": len(recipes),
            "forgeworks_recipes": recipes[:MAX_REPORTED_RECIPES],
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
        for cls in item["public_api_candidates"]:
            print("PHASE6_API_CANDIDATE " + cls)
    return report

if __name__ == "__main__":
    audit()
