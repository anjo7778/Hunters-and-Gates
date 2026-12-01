"""Verify dedicated equipment shader evidence, never substitute for full regression."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import struct
from verify_client_smoke import collect

ROOT=Path(__file__).resolve().parents[1]
FRAMES={
    "equipment_pilot_before","equipment_pilot_active","equipment_pilot_restored",
    "equipment_glow_dark_base","equipment_glow_dark_active","equipment_glow_dark_low",
    "equipment_glow_dark_restored","weapon_glow_dark_base","weapon_glow_dark_active",
    "weapon_glow_dark_restored","equipment_all_effects_active","epic_trail_crimson",
    "epic_armor_idle_high","epic_armor_idle_low","epic_armor_optout",
    "wom_trail_attack_netherite_greataxe","wom_trail_attack_satsujin","wom_trail_attack_moonless","wom_trail_attack_antitheus",
}
STAGES={"title","joined","equipment-ready","completed"}|{"frame/"+f for f in FRAMES}


def verify(root,mode):
    if mode not in ("iris-off","complementary","photon"):
        raise ValueError("Unrecognized gear test profile")
    r=json.loads((root/"result.json").read_text(encoding="utf-8"))
    if r.get("status")!="passed" or r.get("verification_scope")!="equipment-shader-only" or r.get("source_commit")!=os.environ.get("GITHUB_SHA","local"):
        raise ValueError("Missing current dedicated gear verification")
    lock=json.loads((ROOT/"addon/shader-test.lock.json").read_text())
    pins={a["role"]:a for a in lock["artifacts"]}
    active=mode!="iris-off"
    shader={"mode":mode,"iris_loaded":True,"sodium_loaded":True,"oculus_loaded":False,
            "iris_version":pins["iris"]["declared_version"],"sodium_version":pins["sodium"]["declared_version"],
            "shaders_enabled":active,"shader_pack_in_use":active,"runtime_pins_verified":True}
    if active:
        shader.update(shader_pack_name=pins[mode]["filename"],shader_pack_sha256=pins[mode]["sha256"],
                      fallback=False,shader_test_profile="sh-skylight-off" if mode=="photon" else "original-settings")
    if r.get("shader_environment")!=shader or set(r.get("shader_checkpoints",{}))!=STAGES:
        raise ValueError("Missing exact renderer state or dedicated frame checkpoints")
    for stage,value in r["shader_checkpoints"].items():
        expected=dict(shader)
        if active and stage=="title" and type(value.get("shader_pack_in_use")) is bool:
            expected["shader_pack_in_use"]=value["shader_pack_in_use"]
        if value!=expected:
            raise ValueError("Incorrect renderer state at "+stage)
    if set(r.get("screenshots",{}))!=FRAMES:
        raise ValueError("Missing exact equipment framebuffer captures")
    for name,receipt in r["screenshots"].items():
        if receipt.get("filename")!=name+".png":
            raise ValueError("Unexpected screenshot filename")
        data=(root/(name+".png")).read_bytes()
        if not 1000<=len(data)<=4_000_000 or data[:8]!=b"\x89PNG\r\n\x1a\n":
            raise ValueError("Missing or invalid equipment PNG")
        width,height=struct.unpack(">II",data[16:24])
        if (width,height)!=(receipt.get("width"),receipt.get("height")) or width<640 or height<360 or receipt.get("sampled_colors",0)<33:
            raise ValueError("Blank or inconsistent equipment screenshot")
        if hashlib.sha256(data).hexdigest()!=receipt.get("sha256"):
            raise ValueError("Equipment capture hash mismatch")
    required={"prepare isolated equipment shader arena","equipment shader arena synchronized",
              "verify equipment test starts with explicit pinned renderer state",
              "complete dedicated equipment shader regression","clean singleplayer shutdown"}
    # The actual animation capture loop uses its specific moving-vertex
    # completion label, rather than screenshot()'s generic wait label.
    required.update(f+" screenshot saved" for f in FRAMES-{"epic_trail_crimson"} if not f.startswith("wom_trail_attack_"))
    required.update("capture actual native "+m+" moving trail vertices" for m in ("netherite_greataxe","satsujin","moonless","antitheus"))
    required.update(("actual local animated armor remains active with all six packs","animated armor remains active after WoM pack opt-out"))
    required.add("capture actual Epic Fight animated trail vertex submission")
    missing=required-set(r.get("checks",[]))
    if missing:
        raise ValueError("Missing dedicated equipment checks: "+", ".join(sorted(missing)))
    p=r["equipment_pilot"]
    assert p["loaded_resources"]==21 and p["restored_resources"]==21
    assert p["baked_item_sprites"]==15 and p["worn_layer_resources"]==6
    assert all(p[k]==3 for k in ("baseline_renderers","active_renderers","restored_renderers"))
    assert p["selection_restored"] is True and p["fixture_removed"] is True
    assert p["changed_world_pixels"]>=120 and p["restored_world_pixels"]>=p["changed_world_pixels"]*.5
    assert set(p["equipment_pixel_regions"])=={"iron","diamond","netherite"}
    assert all(v["changed"]>=120 and v["restored"]>=v["changed"]*.5 for v in p["equipment_pixel_regions"].values())
    assert p["glow_masks"]==6 and p["glow_native_overlays"]>=12
    assert len(p["glow_native_masks"])==6 and p["glow_base_block_light"]<=7
    assert p["glow_low_disabled"] is True and p["glow_optout_disabled"] is True
    assert p["glow_brightened_pixels"]>=30
    assert p["glow_low_reverted_pixels"]>=p["glow_brightened_pixels"]*.5
    assert p["glow_removed_reverted_pixels"]>=p["glow_brightened_pixels"]*.5
    assert p["weapon_glow_resources"]==9 and p["weapon_glow_restored_resources"]==9
    assert p["weapon_glow_base_quads"]>=6 and p["weapon_glow_fullbright_quads"]>=6
    assert len(p["weapon_glow_per_sword"])==3 and p["weapon_glow_transform_count"]>=24
    assert p["weapon_glow_renderers"]==3
    assert p["weapon_glow_brighter_pixels"]>=15
    assert p["weapon_glow_reverted_pixels"]>=p["weapon_glow_brighter_pixels"]*.5
    t=r["epic_trail_pilot"]
    assert t["loaded_resources"]==6 and t["restored_resources"]==6 and t["native_skins_restored"] is True
    assert set(t["native_skins"])=={"iron","diamond","netherite"}
    assert t["native_render_calls"]>=1 and t["native_edges"]>=2 and t["observed_motion_blocks"]>=.04
    assert t["native_fullbright"] is True and t["native_joint"] in ("Tool_R","Tool_L")
    assert set(t["combined_attack_packs"])=={
        "file/HG-Equipment-Pilot.zip","file/HG-Equipment-Glow-Pilot.zip",
        "file/HG-Weapon-Glow-Pilot.zip","file/HG-EpicFight-Weapon-Trails.zip"}
    assert p["combined_equipment_resources"]==36 and p["combined_equipment_resources"]+t["loaded_resources"]==42
    assert p["combined_armor_overlays"]>=12 and len(p["combined_mask_bindings"])==6
    assert p["combined_equipped_renderers"]==3 and p["combined_optout_restored"] is True
    assert r["screenshots"]["epic_trail_crimson"]["sha256"]==hashlib.sha256((root/"epic_trail_crimson.png").read_bytes()).hexdigest()
    for n in ("equipment_pilot_before","equipment_pilot_active","equipment_pilot_restored",
              "weapon_glow_dark_base","weapon_glow_dark_active","weapon_glow_dark_restored",
              "equipment_glow_dark_base","equipment_glow_dark_active","equipment_glow_dark_low",
              "equipment_glow_dark_restored","equipment_all_effects_active"):
        assert r["screenshots"][n]["sha256"]==hashlib.sha256((root/(n+".png")).read_bytes()).hexdigest()
    a=r["epic_animated_armor"]
    assert a["idle_base_layers"]>=4 and a["idle_glow_layers"]>=4
    assert a["attack_base_layers"]>=4 and a["attack_glow_layers"]>=4
    assert a["idle_pose_signature"]!=a["attack_pose_signature"]
    for state in ("idle_masks","attack_masks"):
        assert a[state]["huntersgates:textures/appearance/equipment/pilot/netherite_layer_1.png"]>=3
        assert a[state]["huntersgates:textures/appearance/equipment/pilot/netherite_layer_2.png"]>=1
    assert a["low_disabled"] is True and a["optout_disabled"] is True
    assert a["optout_base_layers"]>=4 and a["original_armor_restored"] is True
    for name in ("epic_armor_idle_high","epic_armor_idle_low","epic_armor_optout"):
        assert r["screenshots"][name]["sha256"]==hashlib.sha256((root/(name+".png")).read_bytes()).hexdigest()
    assert r["screenshots"]["epic_armor_idle_high"]["sha256"]!=r["screenshots"]["epic_armor_idle_low"]["sha256"]
    wom=r["wom_trail_pilot"]
    assert wom["loaded_resources"]==14 and wom["restored_resources"]==14 and wom["native_skins_restored"] is True
    assert set(wom["native_skins"])=={"diamond_greataxe","golden_greataxe","iron_greataxe",
        "netherite_greataxe","satsujin","moonless","antitheus"}
    assert set(wom["native_attacks"])=={"netherite_greataxe","satsujin","moonless","antitheus"}
    packs={"file/HG-Equipment-Pilot.zip","file/HG-Equipment-Glow-Pilot.zip",
           "file/HG-Weapon-Glow-Pilot.zip","file/HG-EpicFight-Weapon-Trails.zip",
           "file/HG-WoM-Weapon-Trails-Pilot.zip","file/HG-WoM-Signature-Trails-Pilot.zip"}
    assert p["combined_equipment_resources"]+t["loaded_resources"]+wom["loaded_resources"]==56
    for item,receipt in wom["native_attacks"].items():
        assert receipt["native_render_calls"]>=1 and receipt["native_edges"]>=2 and receipt["motion_blocks"]>=.04
        assert receipt["texture"]==wom["native_skins"][item]["texture"]
        assert set(receipt["equipment_packs"])==packs
        assert receipt["armor_base_layers"]>=4 and receipt["armor_glow_layers"]>=4
        name="wom_trail_attack_"+item
        assert r["screenshots"][name]["sha256"]==hashlib.sha256((root/(name+".png")).read_bytes()).hexdigest()
    return r


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--shader-mode",required=True,choices=("iris-off","complementary","photon"))
    parser.add_argument("--collect-only",action="store_true")
    args=parser.parse_args()
    client=ROOT/"addon/build"/("client-gear-"+args.shader_mode+"-test-world")
    evidence=client/"client-evidence"
    collect(client,evidence)
    if not args.collect_only:
        result=verify(evidence,args.shader_mode)
        print("Dedicated native equipment shader verification passed:",args.shader_mode,len(result["checks"]),"checks")


if __name__=="__main__":
    main()
