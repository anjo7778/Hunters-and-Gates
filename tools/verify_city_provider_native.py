"""Verify the ordinary-server native provider component, not full city acceptance."""
import argparse
import json
from pathlib import Path

def verify(path,source=None):
    data=json.loads(Path(path).read_text(encoding="utf-8-sig"))
    if data.get("schema")!=1 or data.get("status")!="passed":
        raise ValueError("Native provider component did not pass: "+str(data.get("error",data.get("status"))))
    if source is not None and data.get("source")!=source:
        raise ValueError("Native provider evidence belongs to another source")
    checks=data.get("checks",[])
    wanted={"unselected_native_generator_not_adopted","native_planning_without_chunk_generation","native_full_road_blocks_and_clearance"}
    if len(checks)!=3 or {x.get("name") for x in checks}!=wanted:
        raise ValueError("Missing/duplicate native provider checks")
    road=next(x for x in checks if x["name"]=="native_full_road_blocks_and_clearance")
    if not 32<=road.get("paved_columns",0)<=256 or not 32<=road.get("clear_columns",0)<=256 or not road.get("materials"):
        raise ValueError("Missing real native pavement and clearance evidence")
    if road["materials"].get("roads:asphalt",0)<32:
        raise ValueError("The selected Roads palette did not physically generate native asphalt")
    planned=next(x for x in checks if x["name"]=="native_planning_without_chunk_generation")
    if not planned.get("lot","").endswith("/lot/-131/227") or not planned.get("district","").endswith("/district/-14/22"):
        raise ValueError("Native negative-coordinate identity is incorrect")
    return data

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("result",type=Path);p.add_argument("--source");a=p.parse_args();d=verify(a.result,a.source)
    print("Verified",len(d["checks"]),"real native provider component checks; full integration remains separate")
if __name__=="__main__":main()
