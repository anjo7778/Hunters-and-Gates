#!/usr/bin/env python3
"""Index four optional equipment packs without changing managed delivery."""
import argparse
import json
import os
import tempfile
from pathlib import Path
from index_packs import inspect_pack, require
import generate_equipment_pilot as gear
import generate_equipment_glow as armor
import generate_weapon_glow as weapon
import generate_epic_trails as trails

INDEX="equipment-bundle-index.json"


def scopes():
    return {
        gear.PACK:(("minecraft",),gear.expected_paths()),
        armor.PACK:(("huntersgates",),{armor.mask_path(m,l) for m in gear.MATERIALS for l in (1,2)}),
        weapon.PACK:(("minecraft","huntersgates"),{weapon.model_path(m) for m in gear.MATERIALS}
                     |{weapon.texture_path(m,l) for m in gear.MATERIALS for l in ("base","glow")}),
        trails.PACK:(("minecraft","huntersgates"),{trails.skin_path(m) for m in trails.PALETTES}
                     |{trails.texture_path(m) for m in trails.PALETTES}),
    }


def index(directory):
    directory=Path(directory)
    expected=scopes()
    require(directory.is_dir(),"Missing equipment pilot directory")
    actual={p.name for p in directory.iterdir() if p.name.lower().startswith("hg-") and p.suffix.lower()==".zip"}
    require(actual==set(expected),"Unexpected equipment ZIP membership")
    seen=set();packs=[]
    for name,(namespaces,paths) in expected.items():
        p=inspect_pack(directory/name,namespaces)
        resources=set(p["resources"])
        require(resources==paths,"Unexpected equipment resource scope: "+name)
        require(not (resources&seen),"Equipment pack path collision")
        seen.update(resources)
        p["requires"]={
            gear.PACK:[],
            armor.PACK:[gear.PACK,"Hunters & Gates native armor glow adapter"],
            weapon.PACK:["NeoForge 21.1 native item_layers"],
            trails.PACK:["Epic Fight 21.17.3.1"],
        }[name]
        packs.append(p)
    require(len(seen)==42,"Unexpected combined equipment resource count")
    return {"schema":1,"minecraft":"1.21.1","pack_format":34,"resource_count":42,
            "scope":"experimental optional equipment only; not managed delivery or activation",
            "packs":packs}


def write_index(directory):
    directory=Path(directory)
    receipt=index(directory)
    target=directory/INDEX
    require(not target.is_symlink(),"Equipment index target cannot be symlink")
    with tempfile.NamedTemporaryFile(dir=directory,delete=False) as f:
        f.write((json.dumps(receipt,indent=2,sort_keys=True)+"\n").encode())
        temp=Path(f.name)
    try:os.replace(temp,target)
    finally:temp.unlink(missing_ok=True)
    return target


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("directory",type=Path)
    print(write_index(p.parse_args().directory))
