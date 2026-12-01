#!/usr/bin/env python3
"""Exact six-pack equipment candidate inventory; does not install or activate."""
import argparse
import json
import os
import tempfile
import zipfile
from pathlib import Path
from index_packs import inspect_pack, require
import index_equipment_bundle as gear
import audit_wom_visuals as wom
import generate_wom_signature_trails as signature

INDEX="combat-visual-bundle-index.json"
AXES=("diamond_greataxe","golden_greataxe","iron_greataxe","netherite_greataxe")
SIGNATURE=("satsujin","moonless","antitheus")
COUNTS=(21,6,9,6,8,6)
REQUIRED_MODS=("Minecraft 1.21.1","NeoForge 21.1.259","Epic Fight 21.17.3.1","Weapons of Miracles 2.0.178")


def scopes():
    return {**gear.scopes(),
        wom.PACK:(("wom","huntersgates"),
          {"assets/wom/item_skins/"+m+".json" for m in AXES}
          |{"assets/huntersgates/textures/particle/wom_pilot/"+m+".png" for m in AXES}),
        signature.PACK:(("wom","huntersgates"),
          {signature.skin(m) for m in SIGNATURE}|{signature.texture(m) for m in SIGNATURE}),
    }


def index(directory):
    directory=Path(directory)
    require(directory.is_dir(),"Missing equipment candidate directory")
    reviewed=scopes()
    actual={p.name for p in directory.iterdir()
            if p.name.lower().startswith("hg-") and p.suffix.lower()==".zip"}
    require(actual==set(reviewed),"Unexpected six-pack membership")
    packs=[];seen=set()
    for name,(namespaces,paths) in reviewed.items():
        p=inspect_pack(directory/name,namespaces)
        resources=set(p["resources"])
        require(resources==paths,"Unreviewed resource scope: "+name)
        require(not (seen&resources),"Conflicting pack resource addresses: "+name)
        seen.update(resources)
        p["requires"]={
            "HG-Equipment-Pilot.zip":[],
            "HG-Equipment-Glow-Pilot.zip":["HG-Equipment-Pilot.zip","Hunters & Gates native armor glow adapter"],
            "HG-Weapon-Glow-Pilot.zip":["NeoForge 21.1 native item_layers"],
            "HG-EpicFight-Weapon-Trails.zip":["Epic Fight 21.17.3.1"],
            wom.PACK:["Epic Fight 21.17.3.1","Weapons of Miracles 2.0.178"],
            signature.PACK:["Epic Fight 21.17.3.1","Weapons of Miracles 2.0.178"],
        }[name]
        packs.append(p)
    require(tuple(p["resource_count"] for p in packs)==COUNTS and len(seen)==56,
            "Incomplete combined equipment candidate")
    # The archive is optional and requires the matching addon build for armor
    # glow. Never assert release approval or managed lock membership.
    return {"schema":1,"minecraft":"1.21.1","pack_format":34,"resource_count":56,
            "scope":"six-pack equipment candidate; not a release or activation",
            "runtime_requirements":list(REQUIRED_MODS),
            "source_commit":os.environ.get("GITHUB_SHA","local"),
            "default_enabled":False,"packs":packs}


def write_index(directory):
    directory=Path(directory);receipt=index(directory)
    target=directory/INDEX
    require(not target.is_symlink(),"Candidate index target cannot be symlink")
    with tempfile.NamedTemporaryFile(dir=directory,delete=False) as f:
        f.write((json.dumps(receipt,indent=2,sort_keys=True)+"\n").encode())
        temp=Path(f.name)
    try:os.replace(temp,target)
    finally:temp.unlink(missing_ok=True)
    return target


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory",type=Path)
    print(write_index(parser.parse_args().directory))
