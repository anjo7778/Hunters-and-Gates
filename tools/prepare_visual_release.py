#!/usr/bin/env python3
"""Prepare immutable resource-pack release pins from a verified client artifact.

Does not publish or mutate pack.lock.json. Run only on the verified source.
"""
import argparse
import json
import re
import sys
from pathlib import Path

import packlib
import verify_client_smoke

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"visuals"))
import index_packs


def prepare(bundle,evidence,version,source,output):
    bundle,evidence,output=map(Path,(bundle,evidence,output))
    if (not isinstance(version,str) or len(version)>100 or not packlib.SEMVER.fullmatch(version)
            or not re.fullmatch(r"[a-f0-9]{40}",source)):
        raise ValueError("Exact visual release version and source SHA required.")
    # The full native baseline verifies the actual resource reload/restoration
    # and power graphics. The CI job must supply the bundle generated from
    # the same fixture and source. Recompute the index rather than trusting it.
    verify_client_smoke.verify(evidence,source,shader_mode="baseline")
    actual=index_packs.index(bundle,"full")
    recorded=json.loads((bundle/index_packs.INDEX_NAME).read_text(encoding="utf-8"))
    if actual!=recorded:
        raise ValueError("Bundle differs from the verified generated inventory.")
    if set(packlib.VISUAL_PACKS)!=set(index_packs.PROFILES["full"]):
        raise ValueError("Producer and Studio filename catalogs disagree.")
    tag="huntersgates-visuals-v"+version
    pins=[]
    for pack in actual["packs"]:
        filename=pack["filename"]
        pin={"repository":packlib.FIRST_PARTY_REPOSITORY,"version":version,"tag":tag,
             "filename":filename,"url":"https://github.com/"+packlib.FIRST_PARTY_REPOSITORY+
             "/releases/download/"+tag+"/"+filename,"size":pack["size"],"sha256":pack["sha256"],
             "pack_format":34,"default_enabled":False}
        packlib.inspect_visual_zip((bundle/filename).read_bytes(),pin)
        pins.append(pin)
    packlib.visual_pins({"schema":3,"resource_packs":pins})
    receipt={"schema":1,"source_sha":source,"release_tag":tag,
             "minimum_studio":"0.5.2","resource_packs":pins,
             "scope":"prepared pins; release publication and managed activation not performed"}
    if output.resolve().parent!=bundle.resolve():
        raise ValueError("Pin receipt must be written alongside the generated bundle.")
    packlib.atomic(output,(json.dumps(receipt,indent=2,sort_keys=True)+"\n").encode("utf-8"))
    return receipt


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bundle",type=Path,required=True)
    parser.add_argument("--evidence",type=Path,required=True)
    parser.add_argument("--version",required=True)
    parser.add_argument("--source",required=True)
    args=parser.parse_args()
    print(json.dumps(prepare(args.bundle,args.evidence,args.version,args.source,
                             args.bundle/"resource-pack-pins.json"),indent=2))
