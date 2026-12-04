"""Stage verified self-contained glTF monster sources; never install runtime assets."""
import argparse
import base64
import hashlib
import json
import math
from pathlib import Path
import re
import zipfile

ARCHIVE_SHA = "b661df3f6c24a10bafc9c613b2838e9c25eadc63992dac5127acc9c12c95be76"
LICENSE_SHA = "de990ef6fc68cffd7fd1ae342c4d0c823b541b8848d8f76bca5d3339f4de6f6e"
LICENSE_PATH = "Ultimate Monsters/License.txt"
DEFAULT_IDS = ("green_slime", "orc_warrior", "young_dragon")
ROOT = Path(__file__).resolve().parents[1]


def digest(data):
    return hashlib.sha256(data).hexdigest()


def read_member(archive, name, limit=8_000_000):
    matches = [i for i in archive.infolist() if i.filename == name]
    if len(matches) != 1 or matches[0].is_dir() or matches[0].file_size > limit:
        raise ValueError("Missing, duplicate or oversized member: " + name)
    return archive.read(matches[0])


def inspect_gltf(raw, clips):
    model = json.loads(raw)
    if model.get("asset", {}).get("version") != "2.0":
        raise ValueError("Only glTF 2.0 is supported")
    buffers = []
    for buf in model["buffers"]:
        uri = buf.get("uri", "")
        prefix = "data:application/octet-stream;base64,"
        if not uri.startswith(prefix):
            raise ValueError("External glTF buffers are not allowed")
        data = base64.b64decode(uri[len(prefix):], validate=True)
        if len(data) != buf["byteLength"]:
            raise ValueError("Buffer length mismatch")
        buffers.append(data)
    views = []
    for view in model["bufferViews"]:
        data = buffers[view["buffer"]]
        offset, length = view.get("byteOffset", 0), view["byteLength"]
        if offset < 0 or length < 0 or offset + length > len(data):
            raise ValueError("Out-of-range buffer view")
        views.append(data[offset:offset+length])
    images = []
    for image in model.get("images", []):
        if "uri" in image or image.get("mimeType") != "image/png":
            raise ValueError("Expected an embedded PNG")
        data = views[image["bufferView"]]
        if data[:8] != b"\x89PNG\r\n\x1a\n":
            raise ValueError("Invalid embedded PNG")
        images.append(data)
    accessors = model["accessors"]
    vertices = triangles = 0
    for mesh in model["meshes"]:
        for prim in mesh["primitives"]:
            if prim.get("mode", 4) != 4:
                raise ValueError("Expected triangle mesh")
            attrs = prim["attributes"]
            if not {"POSITION", "NORMAL", "TEXCOORD_0", "JOINTS_0", "WEIGHTS_0"} <= attrs.keys():
                raise ValueError("Missing skinned mesh attributes")
            vertices += accessors[attrs["POSITION"]]["count"]
            count = accessors[prim["indices"]]["count"]
            if count % 3:
                raise ValueError("Invalid triangle indices")
            triangles += count // 3
    names = [a["name"] for a in model["animations"]]
    if len(set(names)) != len(names) or not set(clips.values()) <= set(names):
        raise ValueError("Missing or duplicate animation clip")
    times = {}
    for anim in model["animations"]:
        duration = max(accessors[s["input"]]["max"][0] for s in anim["samplers"])
        if not math.isfinite(duration) or duration <= 0 or duration > 120:
            raise ValueError("Invalid animation duration")
        times[anim["name"]] = {"seconds": round(duration, 6), "ticks_at_20hz": math.ceil(duration * 20)}
    joints = sum(len(s["joints"]) for s in model["skins"])
    if not vertices or not triangles or not joints or not images:
        raise ValueError("Missing mesh, skin or texture")
    return {"vertices": vertices, "triangles": triangles, "joints": joints,
            "clips": times, "selected_clips": clips,
            "textures": [{"sha256": digest(i), "width": int.from_bytes(i[16:20], "big"),
                          "height": int.from_bytes(i[20:24], "big")} for i in images]}, images


def stage(archive_path, catalog_path, output, ids=DEFAULT_IDS):
    with archive_path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != ARCHIVE_SHA:
            raise ValueError("Ultimate Monsters archive SHA-256 mismatch")
    catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
    entries = {e["id"]: e for e in catalog["entries"]}
    if len(entries) != len(catalog["entries"]) or len(set(ids)) != len(ids):
        raise ValueError("Duplicate catalog or selection ID")
    prepared = []
    with zipfile.ZipFile(archive_path) as archive:
        license_bytes = read_member(archive, LICENSE_PATH, 100_000)
        if digest(license_bytes) != LICENSE_SHA:
            raise ValueError("Source license hash mismatch")
        for id in ids:
            if not re.fullmatch(r"[a-z0-9_]+", id) or id not in entries:
                raise ValueError("Invalid monster ID: " + id)
            entry = entries[id]
            member = entry["path"]
            if not re.fullmatch(r"Ultimate Monsters/(?:Blob|Big|Flying)/glTF/[A-Za-z0-9_]+\.gltf", member):
                raise ValueError("Unexpected source member path")
            raw = read_member(archive, member)
            metadata, textures = inspect_gltf(raw, entry["clips"])
            prepared.append((id, member, raw, metadata, textures))
    # Do not write anything until all selected sources have passed validation.
    output.mkdir(parents=True, exist_ok=False)
    (output / "LICENSE.txt").write_bytes(license_bytes)
    report = {"schema": 1, "status": "staged_source_only", "source_archive_sha256": ARCHIVE_SHA, "license_sha256": LICENSE_SHA, "models": []}
    for id, member, raw, metadata, textures in prepared:
        folder = output / id
        folder.mkdir()
        (folder / "source.gltf").write_bytes(raw)
        for index, texture in enumerate(textures):
            (folder / f"atlas_{index}.png").write_bytes(texture)
        report["models"].append({"id": id, "source_member": member, "source_sha256": digest(raw), **metadata})
    (output / "report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("output", type=Path, help="New staging directory outside runtime resources")
    parser.add_argument("--catalog", type=Path, default=ROOT / "asset-library/phase6-monster-pilot.json")
    parser.add_argument("--all", action="store_true", help="Stage all mapped candidates instead of the three prototypes")
    args = parser.parse_args()
    ids = tuple(e["id"] for e in json.loads(args.catalog.read_text())["entries"]) if args.all else DEFAULT_IDS
    report = stage(args.archive, args.catalog, args.output, ids)
    print(f"Staged {len(report['models'])} verified source rigs; no runtime registration.")
