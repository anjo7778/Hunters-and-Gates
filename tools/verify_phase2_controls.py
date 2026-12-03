"""Independently verify native control-review snapshots, saved options and real captures."""
import hashlib
import math
from pathlib import Path
import struct
from verify_native_gui_text import verify_control_pixels,verify_appearance_pixels

RESERVED={"key.keyboard."+key for key in (
    "escape","enter","tab","f1","f2","f3","f4","f5","f10","f11","f12",
    "left.shift","right.shift","left.control","right.control","left.alt","right.alt",
    "left.win","right.win","caps.lock","num.lock","scroll.lock","unknown")}
EVADE={"key.parcool.Breakfall","key.parcool.Dodge","key.parcool.HorizontalWallRun"}
TRAVERSE={"key.parcool.ClingToCliff","key.parcool.RideZipline","key.parcool.WallSlide","key.parcool.Vault","key.parcool.HangDown"}
PROTECTED={"key.epicfight.switch_mode","key.epicfight.dodge"}
RUN={"key.sprint","key.parcool.FastRun"}
PREFIXES=("key.sololeveling.","key.slrdungeons.","key.hunter_society.","key.epicfight.","key.sls.","key.parcool.")


def require(condition,message):
    if not condition:
        raise ValueError(message)


def chord(value):
    require(type(value) is dict and set(value)=={"key","modifier"}
            and type(value["key"]) is str and value["key"].startswith("key.")
            and value["modifier"] in ("NONE","SHIFT","CONTROL","ALT"),"Invalid native control chord")
    return value["key"],value["modifier"]


def snapshot(value):
    require(type(value) is dict and set(value)=={"bindings","overlaps","inGame","modifierKeys"},
            "Missing native control context inventory")
    rows=value["bindings"]
    require(type(rows) is list and bool(rows),"Missing native control binding inventory")
    bindings={}
    for row in rows:
        require(type(row) is dict and set(row)=={"id","label","chord","context"}
                and type(row["id"]) is str and bool(row["id"]) and row["id"] not in bindings
                and type(row["label"]) is str and type(row["context"]) is str and bool(row["context"]),
                "Invalid or duplicate native control mapping")
        chord(row["chord"])
        bindings[row["id"]]=row
    contexts={row["context"] for row in rows}
    require(type(value["overlaps"]) is list and type(value["inGame"]) is list and type(value["modifierKeys"]) is dict,
            "Invalid native control context sets")
    overlaps=set()
    for pair in value["overlaps"]:
        require(type(pair) is dict and set(pair)=={"first","second"}
                and pair["first"] in contexts and pair["second"] in contexts and pair["first"]<=pair["second"],
                "Invalid native control conflict-context pair")
        overlaps.add((pair["first"],pair["second"]))
    in_game=value["inGame"]
    require(all(type(context) is str and context in contexts for context in in_game)
            and len(set(in_game))==len(in_game) and len(overlaps)==len(value["overlaps"]),
            "Invalid repeated native control contexts")
    modifiers={}
    for name,keys in value["modifierKeys"].items():
        require(name in ("NONE","SHIFT","CONTROL","ALT") and type(keys) is list
                and all(type(key) is str and key.startswith("key.") for key in keys)
                and len(keys)==len(set(keys)),"Invalid native modifier-key inventory")
        modifiers[name]=frozenset(keys)
    require(set(modifiers)=={"NONE","SHIFT","CONTROL","ALT"},"Incomplete native modifier inventory")
    metadata={key:(row["label"],row["context"]) for key,row in bindings.items()}
    chords={key:chord(row["chord"]) for key,row in bindings.items()}
    return bindings,chords,(metadata,frozenset(overlaps),frozenset(in_game),modifiers)


def collides(a,b,metadata):
    _,overlaps,in_game,modifiers=metadata
    ak,am=chord(a["chord"]);bk,bm=chord(b["chord"])
    if ak=="key.keyboard.unknown" or bk=="key.keyboard.unknown" or tuple(sorted((a["context"],b["context"]))) not in overlaps:
        return False
    if bk in modifiers[am] or ak in modifiers[bm]:
        return True
    return ak==bk and (am==bm or ((a["context"] in in_game or b["context"] in in_game) and "NONE" in (am,bm)))


def retained_run_carrier(run,shortcut,original,metadata):
    carrier=chord(run["chord"]);primary=chord(shortcut["chord"])
    return (run["id"] in RUN and shortcut["id"]=="key.parcool.Enable"
            and carrier[1]=="NONE" and primary[1]=="CONTROL" and carrier[0]!=primary[0]
            and carrier[0] in metadata[3]["CONTROL"]
            and all(key in original and chord(original[key]["chord"])==carrier for key in RUN))


def actionable_collision(a,b,original,metadata):
    return (collides(a,b,metadata) and not retained_run_carrier(a,b,original,metadata)
            and not retained_run_carrier(b,a,original,metadata))


def saved_matches(saved,chords):
    expected={"key_"+key:value[0]+("" if value[1]=="NONE" else ":"+value[1]) for key,value in chords.items()}
    require(saved==expected,"Actual saved native options do not match every observed binding")


def screen_capture(row,evidence,name,scale,page,changes):
    filename="phase2_controls_"+name+".png"
    require(type(row) is dict and row.get("file")==filename,"Wrong native controls screenshot filename")
    path=Path(evidence)/filename
    require(path.is_file() and not path.is_symlink(),"Missing or linked native controls screenshot")
    image=path.read_bytes()
    require(len(image)>1000 and image[:16]==b"\x89PNG\r\n\x1a\n\0\0\0\rIHDR"
            and hashlib.sha256(image).hexdigest()==row.get("sha256"),"Native controls screenshot checksum/header mismatch")
    width,height=struct.unpack(">II",image[16:24])
    require(width>=640 and height>=360,"Native controls screenshot is too small")
    for key in ("gui_width","gui_height","gui_scale","page","pages","visible_rows"):
        require(type(row.get(key)) is int,"Invalid native controls screen measurement")
    require(row["gui_scale"]==scale and (row["gui_width"],row["gui_height"])==(math.ceil(width/scale),math.ceil(height/scale))
            and row["page"]==page and row.get("fits") is True,"Wrong native controls scale/page or clipped layout")
    h=row["gui_height"]
    rows_top=(40 if h>=230 else 24)+26
    footer=h-24;pager=footer-28-23
    capacity=max(1,(pager-4-rows_top)//44)
    pages=max(1,(changes+capacity-1)//capacity)
    visible=min(capacity,max(0,changes-page*capacity))
    require(row["pages"]==pages and page<pages and row["visible_rows"]==visible and visible>0
            and rows_top+visible*44<=pager-4 and footer+20<=h,
            "Native control rows/pages do not fit the measured screen")
    verify_control_pixels(image,row)
    return width,height


def appearance_panel(result,evidence,dimensions):
    row=result.get("phase2_appearance_panel")
    require(type(row) is dict and row.get("file")=="phase2_appearance_panel.png"
            and row.get("title")=="Hunters & Gates | Appearance" and row.get("gui_scale")==2,
            "Missing actual compact Appearance panel capture")
    path=Path(evidence)/row["file"]
    require(path.is_file() and not path.is_symlink(),"Missing or linked Appearance panel framebuffer")
    data=path.read_bytes()
    require(len(data)>1000 and hashlib.sha256(data).hexdigest()==row.get("sha256"),
            "Appearance panel screenshot checksum mismatch")
    verify_appearance_pixels(data,row)
    require(struct.unpack(">II",data[16:24])==dimensions,
            "Appearance panel changed the actual controls framebuffer dimensions")


def verify_controls(result,evidence):
    report=result.get("phase2_controls",{})
    require(report.get("duplicate_inventory_recovery")=={
        "review_unavailable":True,"apply_disabled":True,"native_editor_accessible":True,
        "appearance_accessible":True,"done_returned":True}
        and report.get("duplicate_inventory_restored") is True,
        "Duplicate native bindings did not retain safe editor access and restore the actual inventory")
    stages={}
    for name in ("original","applied","after_personal_edit","undone","restored","stale_before","stale_after"):
        stages[name]=snapshot(report.get(name+"_snapshot"))
    original,old,metadata=stages["original"]
    require(all(stage[2]==metadata for stage in stages.values()),"Control review changed mapping identities or conflict contexts")
    require(RUN<=set(old) and old["key.sprint"]==old["key.parcool.FastRun"]
            and old["key.sprint"][1]=="NONE" and old["key.sprint"][0] in metadata[3]["CONTROL"],
            "Native controls fixture is missing the shared Sprint / Fast Run carrier")
    require(all(all(stage[1][key]==old[key] for key in RUN) for stage in stages.values()),
            "Control review split the intentional Sprint / Fast Run input")
    inventory=result.get("phase2_appearance",{}).get("key_mappings",[])
    require(type(inventory) is list and len(inventory)==len(original)
            and {row.get("name") for row in inventory if type(row) is dict}==set(original),
            "Controls snapshot is not the complete observed native key inventory")
    require(all(row.get("binding")==old[row["name"]][0] for row in inventory),
            "Original controls differ from the independently observed native key inventory")
    changes=report.get("review_changes",[])
    require(type(changes) is list and len(changes)>1,"No actual native control suggestions were reviewed")
    targets={};target_keys=set();original_keys={value[0] for value in old.values()}
    groups=[]
    for change in changes:
        require(type(change) is dict and set(change)=={"ids","label","before","after","reason"}
                and type(change["ids"]) is list and bool(change["ids"])
                and type(change["label"]) is str and bool(change["label"])
                and type(change["reason"]) is str and bool(change["reason"]),"Invalid native control suggestion")
        ids=change["ids"]
        require(all(type(key) is str and key in original and key not in targets and key.startswith(PREFIXES)
                    and key not in PROTECTED|RUN for key in ids) and len(ids)==len(set(ids)),
                "Control proposal changed a protected, unknown or repeated mapping")
        require(len(ids)==1 or set(ids)<=EVADE or set(ids)<=TRAVERSE,"Unrelated controls were grouped together")
        before,after=chord(change["before"]),chord(change["after"])
        require(all(old[key]==before for key in ids) and before!=after and before[1]==after[1],
                "Control proposal changed modifiers or does not match original native bindings")
        require(after[0] not in RESERVED and after[0] not in original_keys and after[0] not in target_keys,
                "Control proposal used a reserved or already occupied native key")
        require(any(actionable_collision(original[key],other,original,metadata) for key in ids for other_id,other in original.items() if other_id not in ids),
                "Control proposal did not resolve an observed native input overlap")
        for key in ids:
            proposed=dict(original[key],chord=change["after"])
            require(not any(actionable_collision(proposed,other,original,metadata)
                            for other_id,other in original.items() if other_id not in ids),
                    "Control proposal introduced a native key or modifier collision")
            targets[key]=after
        target_keys.add(after[0]);groups.append(ids)
    expected=dict(old);expected.update(targets)
    require(stages["applied"][1]==expected,"Apply changed unrelated controls or failed to apply a reviewed choice")
    saved_matches(report.get("applied_saved_bindings"),expected)
    stale=dict(old)
    require("key.huntersgates.appearance" in old,"Missing native appearance mapping in controls fixture")
    stale["key.huntersgates.appearance"]=chord(changes[0]["after"])
    require(stale!=old and stages["stale_before"][1]==stale and stages["stale_after"][1]==stale
            and type(report.get("stale_rejection")) is str and report["stale_rejection"].startswith("Bindings changed."),
            "Stale control proposal did not preserve the actual later personal edit")
    skipped=report.get("skipped_personal_group")
    edited=report.get("personal_edit_id")
    require(skipped==groups[0] and edited==groups[0][0]
            and chord(report.get("personal_edit_chord"))==("key.keyboard.unknown","NONE"),
            "Missing actual personal unbind and skipped undo group")
    personal=dict(expected);personal[edited]=("key.keyboard.unknown","NONE")
    require(stages["after_personal_edit"][1]==personal,"The later personal edit changed other native controls")
    undone=dict(old)
    for key in skipped:
        undone[key]=personal[key]
    require(stages["undone"][1]==undone,"Undo overwrote a personal edit or failed to restore other original groups")
    saved_matches(report.get("undone_saved_bindings"),undone)
    require(stages["restored"][1]==old,"Disposable control fixture did not restore original controls")
    saved_matches(report.get("restored_saved_bindings"),old)
    require(report.get("native_editor_returned") is True and report.get("appearance_returned") is True,
            "Native Key Binds/Appearance navigation did not return to the review")
    shots=report.get("screenshots",{})
    dimensions=[]
    for name,scale,page in (("wide",1,0),("compact",2,0),("compact_page2",2,1)):
        dimensions.append(screen_capture(shots.get(name),evidence,name,scale,page,len(changes)))
    require(len(set(dimensions))==1,"Control-scale comparison changed framebuffer dimensions")
    appearance_panel(result,evidence,dimensions[0])
    return report
