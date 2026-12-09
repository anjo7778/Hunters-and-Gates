"""Build an inert ordinary mod JAR retaining saved city registry resources."""
import argparse
import hashlib
import json
from pathlib import Path
import stat
import tomllib
import zipfile

MOD_ID = "huntersgates_city_preview"
REQUIRED = "data/huntersgates_city_preview/cityworld/world_settings/furnished.json"
CLASS = "com/huntersandgates/dev/CityDevResources.class"

def build(resources, classes, output):
    resources, classes, output = map(Path, (resources, classes, output))
    if output.exists():
        raise ValueError("Preserve existing resource packages")
    metadata = (resources / "META-INF/neoforge.mods.toml").read_bytes()
    parsed = tomllib.loads(metadata.decode("utf-8"))
    if [x.get("modId") for x in parsed.get("mods", [])] != [MOD_ID] or parsed.get("mixins"):
        raise ValueError("Expected only the inert city resource mod without test mixins")
    entries = {"META-INF/neoforge.mods.toml": metadata}
    for directory in ("data", "assets"):
        base = resources / directory
        for file in sorted(base.rglob("*")) if base.exists() else []:
            if file.is_symlink() or file.is_junction():
                raise ValueError("Linked registry resources are not accepted")
            if file.is_file():
                name = file.relative_to(resources).as_posix()
                entries[name] = file.read_bytes()
    if REQUIRED not in entries or not json.loads(entries[REQUIRED]):
        raise ValueError("Saved world CityWorld settings are missing")
    files = sorted(p.relative_to(classes).as_posix() for p in classes.rglob("*.class"))
    if files != [CLASS]:
        raise ValueError("Only the inert marker class may enter a player resource package")
    bytecode = (classes / CLASS).read_bytes()
    if not bytecode.startswith(bytes.fromhex("cafebabe")):
        raise ValueError("The resource marker is not compiled Java bytecode")
    entries[CLASS] = bytecode
    entries["pack.mcmeta"] = json.dumps({"pack": {"pack_format": 48, "description": "Hunters & Gates saved city registry resources"}}).encode()
    output.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(output, "x", compression=zipfile.ZIP_DEFLATED) as archive:
        for name, data in sorted(entries.items()):
            entry = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
            entry.compress_type = zipfile.ZIP_DEFLATED
            entry.external_attr = (stat.S_IFREG | 0o644) << 16
            archive.writestr(entry, data)
    return {"schema": 1, "mod_id": MOD_ID, "jar_sha256": hashlib.sha256(output.read_bytes()).hexdigest(),
            "entries": {name: hashlib.sha256(data).hexdigest() for name, data in sorted(entries.items())},
            "scope": "Inert player registry resources only; native loading must be checked separately."}

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--resources", type=Path, required=True)
    parser.add_argument("--classes", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    result = build(args.resources, args.classes, args.output)
    args.output.with_suffix(".manifest.json").write_text(json.dumps(result, indent=2)+"\n", encoding="utf-8")
    print(json.dumps(result, indent=2))
