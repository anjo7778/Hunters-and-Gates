"""Private-aircraft component only; never grants full journey/release acceptance."""
from pathlib import Path
import json
import os
from verify_city_smoke import _capture, _read_file, _unique_object, _invalid_constant, mapping, require
from verify_modern_journeys import validate_private_aircraft, uuid

def main():
    evidence=Path("addon/build/modern-test-world/modern-evidence")
    r=json.loads(_read_file(evidence/"result.json",100,4_000_000),object_pairs_hook=_unique_object,parse_constant=_invalid_constant)
    require(r.get("schema")==1 and r.get("status")=="passed","Private aircraft diagnostic did not finish.")
    require(r.get("fixture")=="private_aircraft_diagnostic","Wrong component fixture.")
    require(r.get("source_commit")==os.environ["GITHUB_SHA"],"Wrong source.")
    journeys=mapping(r.get("journeys"),"Private aircraft journeys")
    gallery=mapping(journeys.get("private_aircraft_gallery"),"Actual purchases")
    owner=uuid(gallery.get("owner_uuid"),"Actual private owner")
    images=validate_private_aircraft(journeys,owner,set(),set())
    screenshots=mapping(r.get("screenshots"),"Actual captured frames")
    for name,view in images.items():
        capture=_capture(evidence,screenshots.get(name),name)
        require(capture.get("view")==view,"Wrong native private-aircraft image surface.")
    _capture(evidence,screenshots.get("creation"),"creation")
    reload=mapping(r.get("reload"),"Actual common-world reload")
    require(reload.get("deed_preserved") is True and reload.get("city_terrain_resampled") is False,"Original deed/terrain changed.")
    tick=reload.get("game_tick_delta");native=reload.get("native_millis_delta")
    require(type(tick) is int and tick>=0 and type(native) is int and native>=0 and abs(native-50*tick)<=500,"Reopen native clock differs from real ticks.")
    print(json.dumps({"scope":"private_aircraft_component_only","full_gate_acceptance":False,"source":r["source_commit"],"owned_aircraft":3,"piloted_flights":2,"authenticated_private_images":len(images),"same_world_reopen":True},indent=2))

if __name__=="__main__":
    main()
