"""Verify native facility-reservation evidence; never treats a reserved pad as functional transport."""
from pathlib import Path
import argparse, hashlib, json, re

FRESH={"native_foreign_dimension_metadata_preserved","fresh_native_facility_reserved_before_generation","duplicate_reservation_preserves_native_file",
       "conflicting_facility_preserves_prior_reservation","malformed_native_reservation_file_is_preserved",
       "reservation_is_not_facility_completion","initialized_world_cannot_acquire_new_native_reservation",
       "native_generated_facility_ground_and_collision_clearance","actual_solid_obstruction_fails_collision_clearance"}
REOPEN={"native_reservation_survives_real_server_reopen","provider_binding_survives_real_server_reopen",
        "native_generated_facility_ground_and_collision_clearance","actual_solid_obstruction_fails_collision_clearance"}

def verify(path:Path,source:str,native_sites:Path,reopen=False):
    data=json.loads(path.read_text(encoding="utf-8"))
    if data.get("schema")!=1 or data.get("status")!="passed" or data.get("source")!=source or data.get("mode")!=("reopen" if reopen else "fresh"):
        raise ValueError("Missing, failed or stale native facility evidence")
    if type(data.get("elapsed_ms")) is not int or not 0<data["elapsed_ms"]<=180_000:
        raise ValueError("Native fixture exceeded its bounded real duration")
    checks=data.get("checks");expected=REOPEN if reopen else FRESH
    if not isinstance(checks,list) or len(checks)!=len(expected) or {x.get("name") for x in checks}!=expected:
        raise ValueError("Missing or duplicated actual reservation checks")
    by_name={x["name"]:x for x in checks};request=data.get("request",{})
    if set(request)!={"facility","min_x","min_z","max_x","max_z","ground_y","clear_top_y","clearance"}:
        raise ValueError("Missing exact requested facility geometry")
    if request["facility"]!="f/0/0/airport/0" or any(type(v) is not int for k,v in request.items() if k!="facility"):
        raise ValueError("Invalid native request identity/coordinates")
    if request["max_x"]-request["min_x"]!=191 or request["max_z"]-request["min_z"]!=95 or request["clearance"]!=32 or request["clear_top_y"]-request["ground_y"]!=48:
        raise ValueError("A smaller unrelated reservation cannot substitute for the airport envelope")
    for key in ("native_sites_sha256","configuration"):
        if not re.fullmatch("[0-9a-f]{64}",data.get(key,"")):raise ValueError("Missing durable native reservation/provider identity")
    if hashlib.sha256(native_sites.read_bytes()).hexdigest()!=data["native_sites_sha256"]:
        raise ValueError("Actual native reservation file differs from the observed durable bytes")
    left=(request["min_x"]-32)//16;right=(request["max_x"]+32)//16
    top=(request["min_z"]-32)//16;bottom=(request["max_z"]+32)//16
    x=(left+right)//2;z=(top+bottom)//2;radius=max(x-left,right-x,z-top,bottom-z)
    wanted={"x":x,"z":z,"radius":radius,"ground":request["ground_y"],"margin":2,"paved":False}
    root=json.loads(native_sites.read_text(encoding="utf-8"));sites=root.get("minecraft:overworld",[])
    if root.get("minecraft:the_end")!=[{"x":1_000_000,"z":-1_000_000,"radius":1,"ground":300,"margin":2,"paved":False}]:
        raise ValueError("The unrelated pre-existing native metadata fixture was lost or clamped")
    if sites.count(wanted)!=1:raise ValueError("The requested exact native site is absent or duplicated on disk")
    physical=by_name["native_generated_facility_ground_and_collision_clearance"]
    if (physical.get("actual_full_chunks")!=9 or physical.get("sampled_columns")!=9 or physical.get("clear_blocks")!=432
            or type(physical.get("noncolliding_nonair_blocks")) is not int or not 0<=physical["noncolliding_nonair_blocks"]<=432
            or physical.get("ground_y")!=request["ground_y"] or physical.get("clear_top_y")!=request["clear_top_y"]):
        raise ValueError("Missing real FULL chunk ground/collision measurements")
    if reopen:
        if by_name["native_reservation_survives_real_server_reopen"].get("native_sites_sha256")!=data["native_sites_sha256"] or by_name["provider_binding_survives_real_server_reopen"].get("configuration")!=data["configuration"]:
            raise ValueError("Native disk reopen did not retain the same reservation/provider")
    else:
        reservation=by_name["fresh_native_facility_reserved_before_generation"]
        if (reservation.get("center")!=[x,z] or reservation.get("radius")!=radius or reservation.get("cold_chunks")!=(2*(radius+2)+1)**2
                or reservation.get("ground_y")!=request["ground_y"] or reservation.get("clear_top_y")!=request["clear_top_y"] or reservation.get("clearance")!=32
                or by_name["reservation_is_not_facility_completion"].get("configuration")!=data["configuration"]):
            raise ValueError("Native metadata was not cold, complete and explicitly non-operational")
    return data

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("result",type=Path);parser.add_argument("--source",required=True);parser.add_argument("--native-sites",type=Path,required=True);parser.add_argument("--reopen",action="store_true")
    args=parser.parse_args();data=verify(args.result,args.source,args.native_sites,args.reopen)
    print("Verified",len(data["checks"]),"native reservation checks; functional infrastructure/transport remains separate")
if __name__=="__main__":main()
