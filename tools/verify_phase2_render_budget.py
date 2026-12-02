"""Require actual bounded native rendering, cached fallback and recovery evidence."""
import hashlib
import math
from pathlib import Path
import struct

COUNTERS=("draws","torsoDraws","jacketDraws","armDraws","armoredDraws","firstPersonDraws",
          "edgeTriangles","jacketEdgeDraws","hatEdgeDraws","armEdgeDraws","preparations",
          "wallFallbacks","failedPreparations","layersHiddenDraws")
LAST=("lastVertices","lastEdgeTriangles","lastOuterVertices")
FIXTURE="original 1024 PNG with four-texel alternating alpha cells; native ALEX mesh"


def require(condition,message):
    if not condition:
        raise ValueError(message)


def shape_matches(actual,expected):
    if type(actual) is not dict or type(expected) is not dict or actual.keys()!=expected.keys():
        return False
    for key,value in expected.items():
        if type(value) is bool:
            if type(actual[key]) is not bool or actual[key] is not value:
                return False
        elif type(value) not in (int,float) or type(actual[key]) not in (int,float) or not math.isfinite(actual[key]) or actual[key]!=value:
            return False
    return True


def framebuffer(row,evidence,name):
    filename="phase2_render_budget_"+name+".png"
    require(row.get("file")==filename,"Wrong native render-budget screenshot name")
    path=Path(evidence)/filename
    require(path.is_file() and not path.is_symlink(),"Missing or linked native render-budget screenshot")
    data=path.read_bytes()
    require(len(data)>1000 and data[:16]==b"\x89PNG\r\n\x1a\n\0\0\0\rIHDR"
            and hashlib.sha256(data).hexdigest()==row.get("sha256"),"Invalid native render-budget framebuffer/hash")
    width,height=struct.unpack(">II",data[16:24])
    require(width>=640 and height>=360,"Native render-budget screenshot is too small")


def verify_render_budget(result,evidence):
    report=result.get("phase2_render_budget",{})
    require(report.get("fixture")==FIXTURE,"Missing original native render-budget fixture")
    appearance=result.get("phase2_appearance",{})
    identity=appearance.get("project_identity",{})
    shape=appearance.get("project_settings",{})
    require(identity.get("model") in ("slim","classic") and type(identity.get("resolution")) is int
            and 64<=identity["resolution"]<=8192 and identity["resolution"]&(identity["resolution"]-1)==0,
            "Missing original selected appearance identity for render recovery")
    require(shape.get("enabled") is True and shape.get("layers") is True and shape.get("connectedLayers") is True,
            "Render-budget recovery requires the selected connected body profile")
    rows={}
    for name,minimum in (("fallback",1),("cached",30),("hidden_layers",5),("recovered",5)):
        row=report.get(name,{})
        before,after=row.get("before",{}),row.get("after",{})
        require(all(type(before.get(key)) is int and type(after.get(key)) is int and 0<=before[key]<=after[key]
                    for key in COUNTERS),"Invalid cumulative native render-budget counters")
        require(all(type(before.get(key)) is int and type(after.get(key)) is int and before[key]>=0 and after[key]>=0
                    for key in LAST),"Missing native render-budget geometry counts")
        require(after["failedPreparations"]==before["failedPreparations"],"Native render-budget preparation failed")
        frames=row.get("observed_frames")
        require(type(frames) is int and frames>=minimum,"Insufficient observed native render-budget frames")
        draws,torso=row.get("native_draws_this_frame"),row.get("native_torso_draws_this_frame")
        require(type(draws) is int and 0<draws<=after["draws"]-before["draws"]
                and type(torso) is int and 0<=torso<=after["torsoDraws"]-before["torsoDraws"]
                and after["draws"]-before["draws"]>=frames and after["lastVertices"]>0,
                "Native render-budget geometry was not submitted in the captured frame")
        require(row.get("native_override") is True,"Native player renderer did not own the budget fixture")
        if name=="recovered":
            require(row.get("resolution")==identity["resolution"] and row.get("model")==identity["model"]
                    and row.get("camera")=="THIRD_PERSON_BACK" and shape_matches(row.get("shape"),shape),
                    "Recovered renderer changed the original selected appearance or camera")
            require(torso>0 and after["torsoDraws"]-before["torsoDraws"]>=frames
                    and after["jacketDraws"]>before["jacketDraws"] and after["jacketEdgeDraws"]>before["jacketEdgeDraws"]
                    and after["edgeTriangles"]>before["edgeTriangles"] and after["lastEdgeTriangles"]>0
                    and after["lastOuterVertices"]>0 and after["wallFallbacks"]==before["wallFallbacks"],
                    "Original connected body/layers did not recover after the budget fixture")
        else:
            require(row.get("resolution")==1024 and row.get("model")=="slim" and row.get("camera")=="THIRD_PERSON_FRONT",
                    "Wrong native detailed-skin fixture, model or camera")
            expected=dict(shape)
            if name=="hidden_layers":
                expected.update(enabled=False,layers=False)
                require(row.get("exploration_mode") is True and torso==0
                        and after["torsoDraws"]==before["torsoDraws"]
                        and after["layersHiddenDraws"]-before["layersHiddenDraws"]>=frames
                        and after["lastOuterVertices"]==0 and after["lastEdgeTriangles"]==0,
                        "Flat exploration did not independently hide the outer clothing layers")
            else:
                require(torso>0 and after["torsoDraws"]>before["torsoDraws"]
                        and after["jacketDraws"]>before["jacketDraws"] and after["lastOuterVertices"]>0
                        and after["lastEdgeTriangles"]==0,
                        "Budget fallback did not retain native body and textured clothing surfaces")
                require(after["preparations"]==before["preparations"]+1 and after["wallFallbacks"]==before["wallFallbacks"]+1,
                        "Native detailed mesh was not prepared exactly once")
            require(shape_matches(row.get("shape"),expected),"Native render-budget fixture altered unrelated body settings")
        framebuffer(row,evidence,name)
        rows[name]=row
    fallback,cached=rows["fallback"],rows["cached"]
    require(cached["before"]==fallback["before"]
            and cached["after"]["preparations"]==fallback["after"]["preparations"]
            and cached["after"]["wallFallbacks"]==fallback["after"]["wallFallbacks"]
            and cached["after"]["torsoDraws"]-fallback["after"]["torsoDraws"]>=cached["observed_frames"],
            "Connected-wall budget fallback was not reused over real rendered frames")
    for earlier,later in (("cached","hidden_layers"),("hidden_layers","recovered")):
        require(all(rows[later]["before"][key]>=rows[earlier]["after"][key] for key in COUNTERS),
                "Native render-budget stages did not retain cumulative observations")
    return report
