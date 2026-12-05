#!/usr/bin/env python3
"""Validate and package the independent Hunters & Gates visual starter."""
import argparse
import json
import re
import struct
import zipfile
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent
PACK = ROOT / "resourcepack"
ASSETS = PACK / "assets" / "huntersgates"
COLORS = {"skull", "eye", "charge", "beam_core", "beam_glow", "aura",
          "bone", "bone_glow", "soul", "shortcut"}
HEX = re.compile(r"#[0-9A-Fa-f]{6}")
PRESETS = {"classic", "crimson", "void", "divine", "frost"}
TEXTURES = {"charge": (64, 64), "eye_flare": (64, 64),
            "beam_profile": (128, 32), "aura": (64, 64),
            "trail": (128, 32), "soul": (64, 64),
            "spark": (32, 32), "impact_ring": (64, 64)}

def require(ok, message):
    if not ok:
        raise ValueError(message)

def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))

def check_png(path, size, neutral=True):
    """Check generated RGBA PNG chunks, dimensions, CRCs, alpha and neutral RGB."""
    data = path.read_bytes()
    require(data[:8] == b"\x89PNG\r\n\x1a\n", f"Bad PNG signature: {path}")
    pos, payload, ended, header = 8, bytearray(), False, False
    while pos < len(data):
        require(pos + 12 <= len(data), f"Truncated PNG: {path}")
        n = struct.unpack_from(">I", data, pos)[0]
        kind = data[pos+4:pos+8]
        chunk = data[pos+8:pos+8+n]
        require(pos+12+n <= len(data), f"Truncated chunk: {path}")
        crc = struct.unpack_from(">I", data, pos+8+n)[0]
        require(crc == zlib.crc32(kind + chunk), f"Bad CRC: {path}")
        if kind == b"IHDR":
            require(not header and pos == 8 and n == 13, f"Bad IHDR: {path}")
            w, h, depth, color, compression, filt, interlace = struct.unpack(">IIBBBBB", chunk)
            require((w, h) == size and (depth, color, compression, filt, interlace) ==
                    (8, 6, 0, 0, 0), f"Unexpected PNG format: {path}")
            header = True
        elif kind == b"IDAT":
            payload.extend(chunk)
        elif kind == b"IEND":
            require(n == 0 and pos+12 == len(data), f"Invalid PNG end: {path}")
            ended = True
        pos += n + 12
    require(header and ended and payload, f"Missing PNG chunks: {path}")
    pixels = zlib.decompress(payload)
    stride = size[0]*4 + 1
    require(len(pixels) == stride*size[1], f"Incorrect raw data length: {path}")
    if neutral:
        alphas = []
        for y in range(size[1]):
            row = pixels[y*stride:(y+1)*stride]
            require(row[0] == 0, f"Unexpected filter in starter mask: {path}")
            for i in range(1, len(row), 4):
                require(row[i] == row[i+1] == row[i+2] == 255, f"Non-neutral RGB: {path}")
                alphas.append(row[i+3])
        require(min(alphas) == 0 and max(alphas) > 150, f"Empty or opaque mask: {path}")

def validate():
    require(read_json(PACK / "pack.mcmeta")["pack"]["pack_format"] == 34,
            "Wrong 1.21.1 resource pack format")
    definition = read_json(ASSETS / "appearance" / "sans.json")
    require(definition["schema"] == 1 and definition["power"] == "huntersgates:sans",
            "Wrong power or profile version")
    require(set(definition["fields"]) == COLORS, "Wrong palette fields")
    require(set(definition["presets"]) == PRESETS and
            definition["default_preset"] == "classic", "Wrong preset catalog")
    require(definition["semantic_colors"] ==
            {"blue_bone": "#32ADFF", "blue_soul_marker": "#32ADFF"},
            "Mechanical warning colors changed")
    for name, preset in definition["presets"].items():
        require(set(preset["palette"]) == COLORS, f"Wrong palette fields: {name}")
        require(all(isinstance(v, str) and HEX.fullmatch(v)
                    for v in preset["palette"].values()), f"Invalid color: {name}")
        intensity = preset["intensity"]
        require(type(intensity) in (int, float) and 0.1 <= intensity <= 1.0,
                f"Invalid intensity: {name}")
    require(set(definition["textures"]) == set(TEXTURES), "Wrong texture catalog")
    for name, dimensions in TEXTURES.items():
        expected = f"huntersgates:textures/appearance/sans/{name}.png"
        require(definition["textures"][name] == expected, f"Bad texture ID: {name}")
        check_png(ASSETS / "textures" / "appearance" / "sans" / f"{name}.png", dimensions)
    for name in ("surface", "rim", "warning", "question", "eclipse", "omega"):
        check_png(ASSETS / "textures" / "appearance" / "gate" / f"{name}.png", (64,64))
    for name in ("rune_strip", "socket", "plate_material", "plate_emission"):
        check_png(ASSETS / "textures" / "appearance" / "equipment" / f"{name}.png", (64,64))
    check_png(ASSETS / "textures" / "appearance" / "ui" / "icons.png", (160,160))
    skill_icons = ("bone_barrage", "shortcut", "gaster_blaster", "lightning_mantle", "arc_lightning", "spirit_arsenal", "kinetic_release")
    for name in skill_icons:
        check_png(ASSETS / "textures" / "appearance" / "skills" / f"{name}.png", (32,32))
    check_png(PACK / "pack.png", (64, 64), neutral=False)
    studio = (ROOT / "appearance-studio.html").read_text(encoding="utf-8")
    marker = '<script id="sans-profile" type="application/json">'
    require(marker in studio, "Missing preview profile definition")
    embedded = studio.split(marker, 1)[1].split("</script>", 1)[0]
    require(json.loads(embedded) == definition, "Preview/resource definition drift")
    # Cross-check the plain Java preset catalog against the JSON/HTML definition.
    # The unit test classpath deliberately has no external JSON libraries.
    java = (ROOT.parent / "addon" / "src" / "main" / "java" /
            "com" / "huntersandgates" / "appearance" / "SansAppearance.java").read_text(encoding="utf-8")
    enum_body = java.split("public enum Channel {", 1)[1].split(";", 1)[0]
    channels = re.findall(r'[A-Z_]+\("([a-z_]+)"\)', enum_body)
    require(channels == list(definition["fields"]), "Java palette channel order differs")
    actual_presets = {}
    pattern = r'presets\.put\("([a-z]+)", new SansAppearance\(([\d.]+), palette\(([^)]+)\)\)\);'
    for name, intensity, colors in re.findall(pattern, java):
        values = [v.strip() for v in colors.split(",")]
        require(len(values) == len(channels), f"Wrong Java palette length: {name}")
        actual_presets[name] = {
            "intensity": float(intensity),
            "palette": dict(zip(channels, (f"#{int(v, 16):06X}" for v in values)))
        }
    expected_presets = {k: {"intensity": v["intensity"], "palette": v["palette"]}
                        for k, v in definition["presets"].items()}
    require(actual_presets == expected_presets, "Java and JSON preset definitions drifted")
    require("SEMANTIC_BLUE = 0x32ADFF;" in java, "Java warning marker changed")
    # Core runtime copies must remain byte-identical to the starter source.
    bundled = ROOT.parent / "addon" / "src" / "main" / "resources"
    for source in (PACK / "assets").rglob("*"):
        if source.is_file():
            target = bundled / source.relative_to(PACK)
            require(target.is_file() and source.read_bytes() == target.read_bytes(),
                    f"Runtime asset differs from starter: {source.relative_to(PACK)}")
    expected_files = {"pack.mcmeta", "pack.png",
                      "assets/huntersgates/appearance/sans.json"}
    expected_files.update(f"assets/huntersgates/textures/appearance/sans/{n}.png"
                          for n in TEXTURES)
    expected_files.update(f"assets/huntersgates/textures/appearance/gate/{n}.png"
                          for n in ("surface", "rim", "warning", "question", "eclipse", "omega"))
    expected_files.update(f"assets/huntersgates/textures/appearance/equipment/{n}.png"
                          for n in ("rune_strip", "socket", "plate_material", "plate_emission"))
    expected_files.add("assets/huntersgates/textures/appearance/ui/icons.png")
    expected_files.update(f"assets/huntersgates/textures/appearance/skills/{name}.png" for name in skill_icons)
    expected_files.update({
        "assets/huntersgates/blockstates/disaster_rubble.json",
        "assets/huntersgates/blockstates/scorched_masonry.json",
        "assets/huntersgates/models/block/disaster_rubble.json",
        "assets/huntersgates/models/block/scorched_masonry.json",
    })
    actual = {p.relative_to(PACK).as_posix() for p in PACK.rglob("*") if p.is_file()}
    require(actual == expected_files, "Unexpected or missing pack files: missing="
            + str(sorted(expected_files - actual)) + " extra="
            + str(sorted(actual - expected_files)))
    return sorted(actual)

def build(output):
    files = validate()
    output = output.resolve()
    require(not output.is_relative_to(PACK.resolve()), "Output cannot be inside the source pack")
    output.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for name in files:
            info = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            archive.writestr(info, (PACK / name).read_bytes(), compresslevel=9)
    with zipfile.ZipFile(output) as archive:
        require(archive.testzip() is None and archive.namelist() == files,
                "Failed built archive verification")
    return output

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--check", action="store_true", help="Validate without writing")
    group.add_argument("--output", type=Path, help="Build and verify a resource pack ZIP")
    args = parser.parse_args()
    if args.check:
        print(f"Validated {len(validate())} resource-pack files and preview data.")
    else:
        print(build(args.output))
