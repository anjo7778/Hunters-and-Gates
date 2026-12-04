"""Fail closed on incomplete, stale or changed generator-preview evidence."""
import argparse
import hashlib
import json
from pathlib import Path

from verify_city_smoke import png_measurements

def verify(root, source=None, seed=None):
    root=Path(root).resolve()
    result=json.loads((root/"result.json").read_text(encoding="utf-8"))
    if result.get("schema")!=2:
        raise ValueError("Preview schema lacks actual provider rejoin proof")
    if result.get("status")!="PREVIEW_COMPLETE":
        raise ValueError("Generator preview did not complete: "+str(result.get("error",result.get("phase"))))
    if source is not None and result.get("source")!=source:
        raise ValueError("Preview source does not match requested commit")
    if seed is not None and result.get("seed")!=seed:
        raise ValueError("Preview seed does not match requested seed")
    frames=result.get("frames",[])
    if len(frames)!=3 or {f["name"] for f in frames}!={"downtown","residential-interior","residential-street"}:
        raise ValueError("Missing/duplicate required native preview frames")
    hashes=set()
    for frame in frames:
        path=(root/frame["file"]).resolve()
        if path.parent!=root or path.suffix!=".png":
            raise ValueError("Preview frame escapes evidence directory")
        if path.is_symlink() or not 100 <= path.stat().st_size <= 32_000_000:
            raise ValueError("Missing, oversized or nonregular native framebuffer")
        data=path.read_bytes()
        if not data.startswith(b"\x89PNG\r\n\x1a\n") or hashlib.sha256(data).hexdigest()!=frame["sha256"]:
            raise ValueError("Preview frame changed or is not a PNG")
        width,height,actual_colors=png_measurements(data)
        if actual_colors<40 or frame.get("colors",0)<40:
            raise ValueError("Preview scene lacks framebuffer detail")
        hashes.add(frame["sha256"])
    if len(hashes)!=3:
        raise ValueError("Repeated frame substituted for different scenes")
    rooms=[x for x in result.get("checks",[]) if x.get("step")=="observed original residence furniture"]
    if len(rooms)!=1 or not rooms[0].get("blocks"):
        raise ValueError("Missing actual native furniture-block observation")
    if sum(x.get("step")=="same-provider real disk-save and fresh native server rejoin" for x in result.get("checks",[]))!=1:
        raise ValueError("Missing actual provider disk-save and fresh-server rejoin proof")
    return result

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("evidence",type=Path);p.add_argument("--source");p.add_argument("--seed",type=int);a=p.parse_args()
    result=verify(a.evidence,a.source,a.seed)
    print("Verified generator PREVIEW ONLY:",len(result["frames"]),"native frames; final integration/visual acceptance still separate")
if __name__=="__main__":main()
