"""Record only the fixed, project-original modern assets; never authorize a donor import."""
from pathlib import Path
import hashlib
import json
import re
import shutil

ROOT = Path(__file__).resolve().parents[1]
PREFIX = "addon/src/main/resources/"
NAMES = ("city_car", "city_taxi", "city_bus", "ambulance", "delivery_van", "freight_truck")
SOURCE = "Hunters & Gates original modern transport"


def update():
    path = ROOT / "asset-library/manifest.json"
    manifest = json.loads(path.read_text())
    manifest["assets"] = [record for record in manifest["assets"] if record.get("source") != SOURCE]
    files = [PREFIX + "assets/huntersgates/automobile_models/frame/" + name + ".json" for name in NAMES]
    files.append(PREFIX + "assets/huntersgates/textures/entity/automobile/city_palette.png")
    files.append(PREFIX + "assets/huntersgates/sounds/medical/ambulance_siren.ogg")
    for relative in files:
        manifest["assets"].append({
            "id": "huntersgates/modern/" + Path(relative).name,
            "source": SOURCE,
            "source_path": ("Original synthesized 1.6-second mono frequency sweep; no donor recording."
                            if relative.endswith(".ogg") else "Original CityVehicleModels.java geometry and its matching native frame/model definition"),
            "author": "Hunters & Gates project",
            "license": "PROJECT-ORIGINAL",
            "license_verified": True,
            "attribution": "Original project asset; no donor model, schematic or texture incorporated. No additional third-party license grant asserted.",
            "path": relative,
            "sha256": hashlib.sha256((ROOT / relative).read_bytes()).hexdigest(),
            "modifications": [],
            "purpose": ("Spatial emergency warning for actual player medical road journeys."
                        if relative.endswith(".ogg") else "Original road vehicle appearance; Automobility retains native physics, components, collision and passenger handling.")
        })
    path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n")
    notice = ROOT / "asset-library/licenses/Modern-Original.txt"
    shutil.copyfile(notice, ROOT / PREFIX / "META-INF/licenses/Modern-Original.txt")

    source = ROOT / "addon/src/main/java/com/huntersandgates/city/infrastructure/FacilityKind.java"
    kinds = re.findall(r'([A-Z_]+)\("([^"\n]+)",(\d+),(\d+),(\d+)\)', source.read_text())
    facilities = []
    for kind, label, width, depth, floors in kinds:
        training = kind in {"TRAINING_CENTER", "ACADEMY", "ARENA", "LABORATORY"}
        island = kind == "ISLAND_ESTATE"
        height = 32 if kind in {"RAIL_STATION", "RAIL_DEPOT", "METRO_STATION"} else 48 if kind in {"AIRPORT", "HELIPAD", "ISLAND_ESTATE"} else max(12, int(floors) * 5 + 8)
        facilities.append({
            "kind": kind, "label": label, "footprint_blocks": [int(width), int(depth)], "floors": int(floors),
            "reserved_y_relative_to_ground": [-12 if training else -5 if island else -4, height],
            "rotations": ["NORTH"] if island else ["NORTH", "EAST", "SOUTH", "WEST"],
            "entrance": "Center of the north shore, six blocks inside the reservation, at groundY + 1" if island else "Center of the selected outer facing edge at groundY + 1",
            "terminal": "Three blocks beside the entrance, outside private controlled interiors",
            "road_anchor": None if island else "Exact saved entrance coordinate, connected by a planned access spur",
            "water_anchor": "South public pier at groundY - 1, joined to the independently surveyed native ferry platform" if island else None,
            "private_residence": "Two furnished upper floors at groundY + 41 through groundY + 50, above a shared lobby and staircase" if kind == "PENTHOUSE" else None,
            "rail_anchor": "Exact native rail stop and accessible elevated platform" if kind in {"RAIL_STATION", "RAIL_DEPOT", "METRO_STATION"} else None,
            "placement": "Before first chunk FEATURES; original city shells, other facilities and protected routes are reserved",
            "source": "addon/src/main/java/com/huntersandgates/city/infrastructure/ModernFacilityTemplates.java",
            "palette": "Minecraft 1.21.1 native blocks; no third-party schematic or block palette",
            "status": "Blueprint entry; placement depends on city scale and the applicable terrain/access admission"
        })
    vehicles = []
    for name in NAMES:
        relative = PREFIX + "data/huntersgates/automobility/automobile_frame/" + name + ".json"
        data = json.loads((ROOT / relative).read_text())
        vehicles.append({"id": "huntersgates:" + name, "definition": relative,
                         "sha256": hashlib.sha256((ROOT / relative).read_bytes()).hexdigest(),
                         "width_blocks": data["width"], "passenger_seats": len(data["display"].get("passenger_seats", [])),
                         "driver_seats": 1, "geometry": "addon/src/main/java/com/huntersandgates/transport/vehicle/client/CityVehicleModels.java"})
    plan_source = (ROOT / "addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructurePlan.java").read_text()
    policy = re.search(r'TEMPLATE_POLICY="([a-z0-9_]+)"', plan_source)
    if policy is None:
        raise ValueError("The native facility template policy is missing.")
    metadata = {"schema": 1, "policy": policy.group(1), "provenance_notice": "licenses/Modern-Original.txt",
                "functional_verification": "InfrastructureConstructionGameTests, native vehicle trials and RenderedModernWorldSmoke are independent acceptance gates; this manifest alone is not runtime proof.",
                "facilities": facilities, "vehicles": vehicles}
    (ROOT / "asset-library/modern-infrastructure.json").write_text(json.dumps(metadata, indent=2) + "\n")
    print(f"Recorded {len(facilities)} original building blueprints and {len(vehicles)} original vehicle definitions.")


if __name__ == "__main__":
    update()
