"""Build the optional source-derived monster development resource pack, not a release."""
import argparse
import hashlib
import json
from pathlib import Path
import tempfile
import zipfile
from convert_phase6_large_rigs import stage

def package(archive, output):
    if output.exists():
        raise FileExistsError(output)
    with tempfile.TemporaryDirectory() as work:
        folder=Path(work)/"rigs"
        stage(archive,folder)
        files={"pack.mcmeta":(json.dumps({"pack":{"pack_format":34,"description":"Hunters & Gates Phase 6 original monster development rigs"}},indent=2)+"\n").encode(),
               "README.txt":b"Optional development resource pack. Requires the matching addon rig loader; not a standalone mod or verified release.\n",
               "LICENSE.txt":(folder/"orc_warrior/LICENSE.txt").read_bytes()}
        for id in ("orc_warrior","young_dragon"):
            source=folder/id
            files[f"assets/huntersgates/meshes/bestiary/{id}/model.bin"]=(source/"model.bin").read_bytes()
            files[f"assets/huntersgates/textures/entity/bestiary/{id}.png"]=(source/"atlas.png").read_bytes()
        with zipfile.ZipFile(output,"x",compression=zipfile.ZIP_DEFLATED,compresslevel=9) as z:
            for name,data in sorted(files.items()):
                info=zipfile.ZipInfo(name,(2026,12,1,0,0,0))
                info.compress_type=zipfile.ZIP_DEFLATED
                info.external_attr=0o644<<16
                z.writestr(info,data)
        with zipfile.ZipFile(output) as z:
            if z.testzip() is not None or any(z.read(name)!=data for name,data in files.items()):
                raise ValueError("Unexpected resource pack contents")
    print("Development pack SHA-256:",hashlib.sha256(output.read_bytes()).hexdigest())

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("archive",type=Path)
    p.add_argument("output",type=Path)
    a=p.parse_args()
    package(a.archive,a.output)
