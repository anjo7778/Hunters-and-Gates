"""Install only family-owned sources/content in a disposable candidate checkout.

Usage: python install.py C:/path/to/disposable-candidate
Run the lead-owned tools/family_content.py generate --write afterwards. No shared
Java source, test matrix, build, switch, enum, or registry file is edited here.
"""
from pathlib import Path
import json
import shutil
import sys

fixture = Path(__file__).resolve().parent
import hashlib
manifest = json.loads((fixture / "manifest.json").read_text(encoding="utf-8"))
for name, expected in manifest["fixture_files_canonical_lf_sha256"].items():
    relative = Path(name)
    if relative.is_absolute() or ".." in relative.parts:
        raise SystemExit("Unsafe disposable fixture manifest path")
    path = fixture / relative
    if not path.is_file() or hashlib.sha256(path.read_bytes().replace(b"\r\n", b"\n")).hexdigest() != expected:
        raise SystemExit("Disposable fixture bytes differ from the reviewed manifest: " + name)
if "--disposable" not in sys.argv:
    raise SystemExit("Use --disposable only with an isolated test clone; this is not Water content.")
target = Path(sys.argv[1]).resolve()
if not (target / "addon/build.gradle").is_file() and not (target / "addon/build.gradle.kts").is_file():
    raise SystemExit("Target is not an addon candidate checkout")
new_abilities = [json.loads((fixture / "ability.json").read_text(encoding="utf-8"))] + json.loads((fixture / "status_abilities.json").read_text(encoding="utf-8"))
providers = json.loads((fixture / "providers.json").read_text(encoding="utf-8"))
family_dir = target / "powers/families/water"
family_path = family_dir / "family.json"
abilities_path = family_dir / "abilities.json"
family = json.loads(family_path.read_text(encoding="utf-8-sig"))
abilities = json.loads(abilities_path.read_text(encoding="utf-8-sig"))
if family["family"] != "water" or abilities["family"] != "water":
    raise SystemExit("Refusing foreign-family metadata")
for key, value in providers.items():
    if key in family and family[key] != value:
        raise SystemExit(f"Refusing to overwrite an existing family provider: {key}")
    family[key] = value
for ability in new_abilities:
    old = [entry for entry in abilities["abilities"] if entry["id"] == ability["id"]]
    if old and old != [ability]:
        raise SystemExit("Refusing to replace an existing skill: " + ability["id"])
    if not old:
        abilities["abilities"].append(ability)
for source in sorted((fixture / "addon").rglob("*.java")):
    relative = source.relative_to(fixture)
    if "/com/huntersandgates/families/water/" not in relative.as_posix():
        raise SystemExit(f"Non-family contribution path: {relative}")
    destination = target / relative
    if destination.exists() and destination.read_bytes() != source.read_bytes():
        raise SystemExit(f"Refusing to overwrite existing implementation: {relative}")
    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, destination)
for path, content in ((family_path, family), (abilities_path, abilities)):
    path.write_text(json.dumps(content, indent=2, ensure_ascii=True) + "\n", encoding="utf-8")
marker = "## Disposable READY contribution proof"
status_path = family_dir / "status.md"
status = status_path.read_text(encoding="utf-8") if status_path.exists() else "# Water\n"
if marker not in status:
    status_path.write_text(status.rstrip() + "\n\n" + marker + "\n\nOne native paid nine-cell EXTENSION ability, three declared-status EXTENSION proofs, and family-owned native/client probes. Synthetic API acceptance fixture only; Water content and visual quality remain incomplete.\n", encoding="utf-8")
print("Installed Water contribution using only family-local Java, metadata, ability content and status. Regenerate derived outputs with the lead-owned generator.")
