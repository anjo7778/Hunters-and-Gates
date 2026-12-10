"""Reproduce/verify the pinned offline Natural Earth catalogue; never fetch during gameplay."""
import argparse
import hashlib
import json
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
MANIFEST=ROOT/"docs/modern-city-overhaul/vendor/natural-earth/source.json"
CATALOGUE=ROOT/"addon/src/main/resources/data/huntersgates/geography/natural-earth-50m.json"


def convert(raw, manifest):
    if hashlib.sha256(raw).hexdigest()!=manifest["sha256"]:
        raise ValueError("Original Natural Earth bytes do not match the pinned revision")
    original=json.loads(raw)
    entries=[]
    for feature in original["features"]:
        props=feature["properties"];geometry=feature["geometry"]
        if geometry["type"] not in ("Polygon","MultiPolygon"):
            raise ValueError("Unsupported native geographic geometry")
        entries.append({"code":props["ADM0_A3"],"name":props["NAME_EN"],
                        "label":[props["LABEL_X"],props["LABEL_Y"]],
                        "polygons":geometry["coordinates"] if geometry["type"]=="MultiPolygon" else [geometry["coordinates"]]})
    if len(entries)!=242 or len({e["code"] for e in entries})!=242:
        raise ValueError("Changed/duplicate geographic catalogue")
    entries.sort(key=lambda e:e["code"])
    return (json.dumps({"schema":1,"countries":entries},separators=(",",":"),ensure_ascii=False)+"\n").encode("utf-8")


def verify(source=None):
    manifest=json.loads(MANIFEST.read_text(encoding="utf-8"))
    actual=CATALOGUE.read_bytes()
    if hashlib.sha256(actual).hexdigest()!=manifest["catalogue_sha256"]:
        raise ValueError("Packaged geographic catalogue differs from its recorded original conversion")
    if source is not None and convert(Path(source).read_bytes(),manifest)!=actual:
        raise ValueError("Original geographic source does not reproduce the packaged catalogue")
    return manifest


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source",type=Path,help="Optional exact original pinned GeoJSON for full reproduction")
    args=parser.parse_args()
    record=verify(args.source)
    print("Verified pinned offline catalogue:",record["catalogue_entries"],"countries/areas; no world generation claim")
