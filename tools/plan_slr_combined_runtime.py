"""Plan exact shared SLR/food dependencies without changing or enabling a runtime."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]


def read(root, path):
    return json.loads((root / path).read_text(encoding="utf-8"))


def normalize(item, source):
    ids = item.get("modIds")
    if ids is None:
        ids = {item["modId"]: item["modVersion"]}
    if not ids or any(not re.fullmatch(r"[a-z][a-z0-9_]{1,63}", k) or not v
                      for k, v in ids.items()):
        raise ValueError(f"Invalid native identities: {source}")
    if item.get("projectID") is not None:
        project = ("curseforge", item["projectID"], item["fileID"])
    else:
        project = ("modrinth", item.get("modrinthProjectID", item.get("projectId")),
                   item.get("modrinthVersionID", item.get("versionId")))
    if any(x is None for x in project):
        raise ValueError(f"Missing official file identity: {source}")
    name = item["filename"]
    if (Path(name).name != name or not name.endswith(".jar") or "\\" in name
            or not re.fullmatch(r"[a-f0-9]{64}", item["sha256"])
            or not isinstance(item["size"], int) or item["size"] <= 0):
        raise ValueError(f"Invalid archive identity: {source}")
    return {"project": list(project), "filename": name, "size": item["size"],
            "sha256": item["sha256"], "modIds": dict(sorted(ids.items()))}


def merge(items):
    records = []
    for source, item in items:
        pin = normalize(item, source)
        collisions = [r for r in records if
                      r["project"][:2] == pin["project"][:2]
                      or r["filename"].casefold() == pin["filename"].casefold()
                      or r["sha256"] == pin["sha256"]
                      or r["modIds"].keys() & pin["modIds"].keys()]
        if collisions:
            if len(collisions) != 1 or any(collisions[0][k] != v for k, v in pin.items()):
                raise ValueError(f"Conflicting provider; no automatic upgrade or replacement: {source}")
            if source not in collisions[0]["sources"]:
                collisions[0]["sources"].append(source)
        else:
            records.append({**pin, "sources": [source]})
    return records


def plan(root=ROOT):
    addon = read(root, "addon/slr-addon-trial.audit.json")
    hunter = read(root, "addon/hunterlife-dependency-trial.audit.json")
    food = read(root, "addon/food-test.lock.json")
    pack = read(root, "pack.lock.json")
    if (addon["approvedForRuntime"] is not False or hunter["approvedForActivation"] is not False
            or food["integrationAllowed"] is not False or pack["minecraft"] != food["minecraft"]
            or pack["neoforge"] != food["neoforge"]):
        raise ValueError("Unexpected qualification or platform policy; re-review the source")
    auras, = [x for x in addon["artifacts"] if x["role"] == "auras"]
    hunter_audit, = [x for x in addon["artifacts"] if x["role"] == "hunterlife"]
    if normalize(hunter_audit, "original HunterLife audit") != normalize(hunter["hunter"], "provider audit"):
        raise ValueError("HunterLife trial pins disagree")
    items = [("auras", auras), ("hunterlife", hunter["hunter"])]
    items += [("hunterlife", x) for x in hunter["dependencies"]]
    items += [("food", x) for x in food["mods"]]
    records = merge(items)
    addon_dependencies = read(root, "addon/dependencies.lock.json")["mods"]
    staged = [normalize(x, "staged food") for x in addon_dependencies if x.get("runtimeGroup") == "food"]
    food_pins = [normalize(x, "food fixture") for x in food["mods"]]
    if sorted(staged, key=lambda x: x["filename"]) != sorted(food_pins, key=lambda x: x["filename"]):
        raise ValueError("Staged food and fixture locks disagree")
    # Managed-pack and pre-existing non-food runtime artifacts must not be replaced.
    baseline = list(pack["mods"]) + pack.get("external_runtime", [])
    baseline += [x for x in addon_dependencies if x.get("runtimeGroup") != "food"]
    for existing in baseline:
        for record in records:
            project = record["project"]
            project_collision = ((project[0] == "curseforge" and existing.get("projectID") == project[1])
                                 or (project[0] == "modrinth" and existing.get("modrinthProjectID") == project[1]))
            if (project_collision or existing["filename"].casefold() == record["filename"].casefold()
                    or existing.get("sha256") == record["sha256"]
                    or existing.get("modId") in record["modIds"]):
                raise ValueError(f"Candidate overlaps non-food baseline: {record['filename']}")
    return {"schema": 1, "scope": "combined-slr-food-lock-planning-only",
            "approvedForActivation": False, "nativeGameplayPassed": False,
            "minecraft": pack["minecraft"], "neoforge": pack["neoforge"],
            "archiveCount": len(records), "archives": records,
            "sharedArchives": [r["filename"] for r in records if len(r["sources"]) > 1]}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    args = parser.parse_args()
    print(json.dumps(plan(args.root), indent=2))
