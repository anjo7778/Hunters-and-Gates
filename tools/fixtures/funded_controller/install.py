"""Install the canonical funded-boundary proof into a separate disposable source copy.

Does not regenerate derived files, touch dependencies, run Gradle, or create Git
commits. Never invoke against a working family checkout or installed instance.
"""
from pathlib import Path
import argparse
import json
import shutil


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("target", type=Path)
    parser.add_argument("--disposable", action="store_true")
    args = parser.parse_args()
    target = args.target.resolve()
    fixture = Path(__file__).resolve().parent
    source = fixture.parents[2]
    if not args.disposable or target == source or not (target / "powers/families/water/family.json").is_file():
        parser.error("A distinct, explicitly disposable complete source copy is required")
    family_path = target / "powers/families/water/family.json"
    abilities_path = target / "powers/families/water/abilities.json"
    family = json.loads(family_path.read_text(encoding="utf-8"))
    abilities = json.loads(abilities_path.read_text(encoding="utf-8"))
    providers = {
        "module_provider": "com.huntersandgates.families.water.FundedFixtureModule",
        "game_test_provider": "com.huntersandgates.families.water.gametest.FundedNativeProbe",
    }
    if any(family.get(key) not in (None, value) for key, value in providers.items()):
        parser.error("The disposable Water fixture cannot overwrite another provider")
    ids = {"water_funded_fixture", "water_funded_reserve_fixture"}
    if any(a["id"] in ids for a in abilities["abilities"]):
        parser.error("Funded fixture is already present; refuse duplicate installation")
    for identity, mode, cost in [("water_funded_fixture", "normal", "MEDIUM"),
                                 ("water_funded_reserve_fixture", "reserve", "NOMINAL")]:
        abilities["abilities"].append({
            "id": identity, "family": "water", "name": "Hunter " + identity.replace("_", " "),
            "summary": "Disposable funded native admission proof",
            "detail": "Synthetic canonical SPI fixture only; not a Water power or release content.",
            "color": "AQUA", "cost": cost, "cooldown_ticks": 100,
            "tier": "awakening", "npc_mastery": "beginner",
            "operators": [{"type": "extension", "handler": "water:funded_fixture", "mode": mode,
                           "node_count": 1, "range": 8, "duration_ticks": 40, "damage": 1}],
        })
    files = sorted((fixture / "addon").rglob("*.java"))
    for path in files:
        destination = target / path.relative_to(fixture)
        if destination.exists():
            parser.error("Refuse overwriting fixture destination: " + str(destination))
    family.update(providers)
    for path, data in [(family_path, family), (abilities_path, abilities)]:
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    for path in files:
        destination = target / path.relative_to(fixture)
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, destination)
    print(json.dumps({"installed": "funded_controller_boundary_fixture", "target": str(target),
                      "java_files": len(files), "canonical_abilities": sorted(ids),
                      "next": "Lead review, then regenerate derived content before approved compile/native checks"}, indent=2))


if __name__ == "__main__":
    main()
