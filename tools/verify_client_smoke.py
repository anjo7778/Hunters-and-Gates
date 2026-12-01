"""Verify current rendered-client evidence and retain bounded scrubbed diagnostics."""
from pathlib import Path
import argparse
import hashlib
import json
import math
import os
import re
import struct

from compatibility import scrub

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/client-test-world"
EVIDENCE = CLIENT / "client-evidence"
REQUIRED = {"society_art_original", "society_art_active", "epicfight_art_original", "epicfight_art_active", "wom_art_original", "wom_art_active", "forgeworks_art_original", "forgeworks_art_active", "slr_art_original", "slr_art_active", "native_sls_skills", "system_skill_textures", "system_icon_atlas", "dungeon_volcanic_active", "dungeon_forest_active", "dungeon_celestial_active", "dungeon_corrupted_active", "dungeon_omega_vanilla", "dungeon_omega_active", "dungeon_demon_active", "city_interior_vanilla", "city_interior_active", "city_vanilla", "city_packs_active", "city_packs_restored", "equipment_uv_sweep", "equipment_gallery_low", "equipment_gallery_cinematic", "equipment_preview_fire", "equipment_preview_shadow", "gate_gallery_labels", "native_gate_rank_badge", "native_red_gate_low", "native_red_gate_high", "native_portal1_low", "native_portal1_high", "native_datapack_gate_low", "native_datapack_gate_high", "gate_inspection", "gate_inspection_break", "gate_gallery_omega_low", "gate_gallery_omega_break", "gate_gallery_omega_stabilizing", "gate_gallery_stable", "gate_gallery_break", "fx_animation_early", "fx_animation_late", "fx_color_reference", "fx_gallery_low", "fx_gallery_cinematic", "appearance_studio", "bone_barrage", "gaster_blaster", "gaster_beam", "shortcut", "lightning_mantle", "arc_lightning", "spirit_arsenal", "kinetic_release", "reconnected"}


TOGGLE_FRAMES=("fx_gallery_shader_before_toggle","fx_gallery_shader_disabled","fx_gallery_shader_restored")
TOGGLE_CHECKS={"snapshot shader toggle fixture state","disable shaders through native Iris API",
    "snapshot authoritative hunter state before shader toggle","disabled shader retains authoritative hunter state",
    "restored shader retains authoritative hunter state",
    "verify disabled shader retains world pack order quality and expired effects",
    "restore shaders through native Iris API","verify restored shader retains world pack order quality and expired effects",
    *(name+" screenshot saved" for name in TOGGLE_FRAMES)}


def verify_toggle(result, shader):
    """The ordinary shader-active receipt cannot substitute for the off/on round trip."""
    screenshots=result.get("screenshots",{})
    receipts=result.get("shader_toggle_checkpoints")
    if not isinstance(receipts,dict) or set(receipts)!={"frame/"+name for name in TOGGLE_FRAMES}:
        raise ValueError("Missing shader toggle frame receipts.")
    if not TOGGLE_CHECKS.issubset(result.get("checks",[])):
        raise ValueError("Missing shader toggle state-preservation checks.")
    frames=[]
    for index,name in enumerate(TOGGLE_FRAMES):
        expected=dict(shader,selected_pack_name=shader["shader_pack_name"])
        if index==1:
            expected.update(shaders_enabled=False,shader_pack_in_use=False,shader_pack_name="(off)")
        if receipts["frame/"+name]!=expected:
            raise ValueError("Wrong shader toggle pipeline or selected pack: "+name)
        frames.append(screenshots[name])
    numbers=[entry.get("world_frame") for entry in frames]
    if (any(type(number) is not int or number<=0 for number in numbers)
            or not numbers[0]<numbers[1]<numbers[2]):
        raise ValueError("Shader toggle captures are not three ordered world frames.")
    if frames[1]["sha256"] in {frames[0]["sha256"],frames[2]["sha256"]}:
        raise ValueError("Shader toggle disabled frame did not differ from enabled captures.")


def collect(client=CLIENT, evidence=EVIDENCE):
    """Copy just recent log tails and crash text, never worlds/accounts/options."""
    evidence.mkdir(parents=True, exist_ok=True)
    sources = [client / "logs/latest.log"]
    sources += sorted((client / "crash-reports").glob("crash-*.txt"))[-3:]
    for source in sources:
        if not source.is_file():
            continue
        with source.open("rb") as stream:
            stream.seek(max(0, source.stat().st_size - 256 * 1024))
            text = stream.read(256 * 1024).decode("utf-8", errors="replace")
        text = scrub(text)
        text = re.sub(r"(?i)((?:--)?(?:access[_-]?token|refresh[_-]?token)(?:[\s,=:]+))[^\s,]+", r"\1[REDACTED]", text)
        text = text.replace("\r\n", "\n").replace("\r", "\n")
        (evidence / ("diagnostic-" + source.name + ".txt")).write_text(text, encoding="utf-8", newline="\n")


def verify(evidence=EVIDENCE, expected=None, shader_mode="baseline", require_shader_toggle=False):
    if require_shader_toggle and shader_mode not in ("complementary","photon"):
        raise ValueError("Shader toggle requires an active pinned shader mode.")
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    result = json.loads((evidence / "result.json").read_text(encoding="utf-8"))
    if result.get("schema") != 1 or result.get("status") != "passed" or result.get("source_commit") != expected:
        raise ValueError("Rendered client did not pass for the current source commit.")
    if result.get("observed_render_types") != [0, 1, 2] or result.get("world_frames", 0) < 20:
        raise ValueError("Missing actual world-frame evidence for all three construct models.")
    screenshots = result.get("screenshots", {})
    required=REQUIRED|set(TOGGLE_FRAMES) if require_shader_toggle else REQUIRED
    if not required.issubset(screenshots):
        if not REQUIRED.issubset(screenshots):
            raise ValueError("Client evidence is missing an ability, beam, or reconnect screenshot.")
        raise ValueError("Client evidence is missing a required shader toggle screenshot.")
    for name in required:
        entry = screenshots[name]
        if entry.get("filename") != name + ".png":
            raise ValueError("Unexpected screenshot path in client evidence.")
        data = (evidence / entry["filename"]).read_bytes()
        if not (1000 <= len(data) <= 4_000_000) or data[:8] != b"\x89PNG\r\n\x1a\n":
            raise ValueError("Missing or invalid client screenshot.")
        if hashlib.sha256(data).hexdigest() != entry.get("sha256"):
            raise ValueError("Client screenshot does not match its recorded hash.")
        width, height = struct.unpack(">II", data[16:24])
        min_colors=3 if name in {"system_icon_atlas","system_skill_textures","society_art_original","society_art_active"} else 33
        if (width, height) != (entry.get("width"), entry.get("height")) or width < 640 or height < 360 or entry.get("sampled_colors", 0) < min_colors:
            raise ValueError("Blank or inconsistent framebuffer capture.")
    native_portals={"native_red_gate":("net.solocraft.entity.RedGateEntity",{"net.solocraft.client.renderer.RedGateRenderer"}),
                    "native_portal1":("net.solocraft.entity.Portal1Entity",{"net.solocraft.client.renderer.Portal1Renderer"}),
                    "native_datapack_gate":("net.solocraft.entity.DatapackGateEntity",{"net.solocraft.client.renderer.Portal1Renderer"})}
    receipts=result.get("native_portal_receipts",{})
    if set(receipts)!={name+"_high" for name in native_portals}:
        raise ValueError("Missing native portal model and pixel receipts.")
    for name,(entity,renderers) in native_portals.items():
        low,high=name+"_low",name+"_high"
        row=receipts[high]
        if screenshots[low]["sha256"]==screenshots[high]["sha256"]:
            raise ValueError("Native gate quality frames are identical.")
        if (row.get("entity")!=entity or row.get("renderer") not in renderers
                or type(row.get("vertices")) is not int or not 4<=row["vertices"]<=4096
                or row["vertices"]%4 or row.get("halo_scale")!=1.22
                or row.get("alignment") not in ("native-plane","rendered-bounds")
                or type(row.get("changed_outer_pixels")) is not int or row["changed_outer_pixels"]<=50
                or type(row.get("tint")) is not int or not 0xff000000<=row["tint"]<=0xffffffff
                or not isinstance(row.get("texture"),str) or not row["texture"].startswith("sololeveling:")):
            raise ValueError("Wrong native portal model/texture evidence: "+high)
        for k,minimum in (("model_half_width",.3),("model_half_height",.4)):
            n=row.get(k)
            if type(n) not in (int,float) or not math.isfinite(n) or not minimum<n<=7.9/1.22:
                raise ValueError("Native portal model bounds invalid: "+high)
    if screenshots["fx_animation_early"]["sha256"] == screenshots["fx_animation_late"]["sha256"]:
        raise ValueError("Animated effect frames must differ.")
    required_checks = {
        "native advanced tooltips disclose only actual equipment rarity",
        "actual gate screen exposes only its reported rank",
        "native_gate_rank_badge screenshot saved",
        "actual native gate rank accent is visible in framebuffer",
        "native gate display closes without action",
        "actual native red gate renderer observed at Low",
        "actual native red gate renders five added quads",
        "native native_red_gate_low actual renderer and quality budget verified",
        "native native_red_gate_high actual renderer and quality budget verified",
        "native red gate quality frames differ",
        "removed native gate no longer submits decoration",
        "invisible native gate contributes no decoration",
        "opaque wall prevents native portal decoration",
        "visible native portal decoration resumes after occlusion",
        *(name+" actual Low renderer" for name in ("native_portal1","native_datapack_gate")),
        *(name+" actual High decoration" for name in ("native_portal1","native_datapack_gate")),
        *(name+" removed without lingering decoration" for name in ("native_portal1","native_datapack_gate")),
        *("native "+name+"_"+quality+" actual renderer and quality budget verified"
          for name in ("native_portal1","native_datapack_gate") for quality in ("low","high")),
        "optional lighting is safely disabled without Veil",
        "local eye anchor persists and resets without changing default placement",
        "six original computer textures drawn", "society_art_original screenshot saved", "original computer fixture closed", "six replacement computer textures drawn", "society_art_active screenshot saved", "replacement computer fixture closed",
        "five original Epic Fight textures drawn",
        "epicfight_art_original screenshot saved",
        "original Epic Fight artwork fixture closed",
        "five replacement Epic Fight textures drawn",
        "epicfight_art_active screenshot saved",
        "replacement Epic Fight artwork fixture closed",
        "five original Weapons of Miracles textures drawn",
        "wom_art_original screenshot saved",
        "original Weapons of Miracles artwork fixture closed",
        "five replacement Weapons of Miracles textures drawn",
        "wom_art_active screenshot saved",
        "replacement Weapons of Miracles artwork fixture closed",
        "four original Forgeworks textures drawn", "forgeworks_art_original screenshot saved", "original Forgeworks fixture closed",
        "four replacement Forgeworks textures drawn", "forgeworks_art_active screenshot saved", "replacement Forgeworks fixture closed",
        "six original SLR textures drawn", "slr_art_original screenshot saved", "original artwork fixture closed",
        "six replacement SLR textures drawn", "slr_art_active screenshot saved", "replacement artwork fixture closed",
        "verify actual SLS resolver and native fallback",
        "native System remains locked before fixture grant", "temporary native System access and slots synchronized",
        "open actual native equipped skills window", "native equipped skills window draws three original icons",
        "native_sls_skills screenshot saved", "native equipped skills window closed", "original native System access restored",
        "all original System icon cells rendered", "system_icon_atlas screenshot saved", "all 25 icon cells contain visible artwork", "System icon fixture returns to gameplay",
        "all standalone skill textures rendered", "system_skill_textures screenshot saved", "all seven standalone skill textures contain visible artwork",
        "unawakened command rejects assignment", "native skills synchronize before System unlock",
        "combat off cannot cast", "survival cast consumes native mana",
        "cooldown repeat does not spend twice", "insufficient mana cannot create a cast",
        "second skill page synchronized", "shortcut moves to supported ground",
        "mantle buffs actual player attributes", "arc damages native-valid target",
        "family change clears mantle", "real damage event credits guard energy",
        "kinetic release damages target and spends charge",
        "family and native progress survive actual reconnect", "clean singleplayer shutdown",
        "appearance editor opens via owner payload", "appearance editor saves Crimson via owner payload",
        "appearance editor receives authoritative save acknowledgment", "appearance palette survives actual reconnect",
        "fx_color_reference screenshot saved", "fx_gallery_low screenshot saved", "fx_gallery_cinematic screenshot saved",
        "restore local visual quality and clear gallery",
        "fx_animation_early screenshot saved", "fx_animation_late screenshot saved",
        "animated gallery has different frame samples",
        "actual bone_barrage synchronized Crimson palette", "actual gaster_blaster synchronized Crimson palette",
        "actual gaster_beam synchronized Crimson palette", "actual Crimson beam framebuffer contains red pixels",
        "actual Shortcut receives Crimson endpoint appearance",
        "actual blaster eye cue selected from synchronized owner", "expired cast removes player eye cue",
        "actual player head layer submits Crimson eye vertices",
        "gate_gallery_stable screenshot saved", "gate_gallery_break screenshot saved",
        "Low quality retains dungeon break markers", "stable Red Gate has no break warning", "clear isolated gate gallery",
        "Omega emblem retained at Low quality", "Omega break retains warnings", "Explicit stabilization overlay renders",
        "gate_gallery_omega_low screenshot saved", "gate_gallery_omega_break screenshot saved", "gate_gallery_omega_stabilizing screenshot saved",
        "near gate labels render and far labels are culled", "gate_gallery_labels screenshot saved",
        "gate inspector exposes exact reported snapshot", "gate_inspection screenshot saved",
        "update inspector from explicit provider snapshot", "gate_inspection_break screenshot saved", "gate inspector returns to gameplay",
        "Low equipment ornament cores retained", "Cinematic equipment budget verified",
        "equipment_gallery_low screenshot saved", "equipment_gallery_cinematic screenshot saved",
        "equipment gallery displays fire sample", "select same-rarity shadow sample",
        "equipment_preview_fire screenshot saved", "equipment_preview_shadow screenshot saved", "equipment preview returns to gameplay",
        "equipment_uv_sweep screenshot saved", "UV material and emission layers remain independent", "weapon sweep uses sampled base and tip",
        "city fixture blocks synchronized", "city_vanilla screenshot saved",
        "office interior synchronized", "city_interior_vanilla screenshot saved",
        "active office viewpoint synchronized", "city_interior_active screenshot saved",
        "Omega environment fixture synchronized", "dungeon_omega_vanilla screenshot saved",
        "demon environment viewpoint synchronized", "dungeon_demon_active screenshot saved",
        "Omega environment viewpoint synchronized", "dungeon_omega_active screenshot saved",
        "volcanic environment viewpoint synchronized", "dungeon_volcanic_active screenshot saved",
        "forest environment viewpoint synchronized", "dungeon_forest_active screenshot saved",
        "celestial environment viewpoint synchronized", "dungeon_celestial_active screenshot saved",
        "corrupted environment viewpoint synchronized", "dungeon_corrupted_active screenshot saved",
        "city resource reload completed", "verify loaded city textures and all sixteen road facings",
        "city_packs_active screenshot saved", "original resource reload completed",
        "verify all prior resources restored", "city_packs_restored screenshot saved",
    }
    if not required_checks.issubset(result.get("checks", [])):
        raise ValueError("Rendered client evidence is missing a required behavior check.")
    if shader_mode=="baseline":
        if result.get("shader_environment")!={"iris_loaded":False,"oculus_loaded":False,"mode":"baseline-no-shader"}:
            raise ValueError("Missing explicit no-shader baseline evidence.")
    elif shader_mode in ("iris-off","complementary","photon"):
        locked=json.loads((ROOT/"addon/shader-test.lock.json").read_text(encoding="utf-8"))
        mods={a["role"]:a for a in locked["artifacts"]}
        active=shader_mode!="iris-off"
        shader={"mode":shader_mode,"iris_loaded":True,"sodium_loaded":True,"oculus_loaded":False,
                "iris_version":mods["iris"]["declared_version"],"sodium_version":mods["sodium"]["declared_version"],
                "shaders_enabled":active,"shader_pack_in_use":active,"runtime_pins_verified":True}
        stages=["title","joined","reconnected","packs-active","packs-restored","completed"]
        if active:
            shader.update(shader_pack_name=mods[shader_mode]["filename"],
                          shader_pack_sha256=mods[shader_mode]["sha256"],fallback=False,
                          shader_test_profile="sh-skylight-off" if shader_mode=="photon" else "original-settings")
            stages.extend("frame/"+capture for capture in (
                "gaster_blaster","gaster_beam","shortcut","reconnected","fx_color_reference","fx_gallery_low","fx_gallery_cinematic",
                "fx_animation_early","gate_gallery_omega_break","native_red_gate_low","native_red_gate_high",
            "native_portal1_low","native_portal1_high","native_datapack_gate_low","native_datapack_gate_high","city_packs_active","city_packs_restored"))
        checkpoints=result.get("shader_checkpoints")
        valid=isinstance(checkpoints,dict) and set(checkpoints)==set(stages)
        if valid:
            for stage in stages:
                expected_stage=dict(shader)
                actual=checkpoints[stage]
                if active and stage=="title" and isinstance(actual,dict) and type(actual.get("shader_pack_in_use")) is bool:
                    expected_stage["shader_pack_in_use"]=actual["shader_pack_in_use"]
                if actual!=expected_stage:
                    valid=False
                    break
        if result.get("shader_environment")!=shader or not valid:
            label="shader-active" if active else "shader-off"
            raise ValueError("Missing actual pinned Iris/Sodium "+label+" checkpoint evidence.")
        required_shader_checks={"verify actual renderer environment at title","verify actual renderer environment after join",
                "verify actual renderer environment after reconnect","verify actual renderer environment after resource activation",
                "verify actual renderer environment after resource restoration","verify actual renderer environment at completion"}
        if not required_shader_checks.issubset(result.get("checks",[])):
            raise ValueError("Missing actual shader runtime behavior check.")
        if active:
            expected_galleries={"fx_gallery_low","fx_gallery_cinematic"}
            if require_shader_toggle:
                expected_galleries.update(("fx_gallery_shader_before_toggle","fx_gallery_shader_restored"))
            colors=result.get("shader_gallery_color_evidence",{})
            if set(colors)!=expected_galleries:
                raise ValueError("Missing localized shader gallery color receipts")
            for name,counts in colors.items():
                if (set(counts)!={"upper_red","lower_cyan"}
                        or any(type(n) is not int or n<=20 for n in counts.values())
                        or screenshots[name]["sha256"]==screenshots["fx_color_reference"]["sha256"]):
                    raise ValueError("Shader gallery did not show independent red and cyan effects: "+name)
        if require_shader_toggle:
            verify_toggle(result,shader)
    else:
        raise ValueError("Unknown shader test mode.")
    if result.get("compatibility_mods") != {"epicfight": True, "wom": True}:
        raise ValueError("Compatibility evidence requires Epic Fight and Weapons of Miracles loaded together.")
    beam=result.get("observed_beam_geometry", {})
    direction=beam.get("direction", [])
    if (not 0 < beam.get("length", 0) <= 64 or len(direction) != 3
            or any(type(v) not in (int, float) or not math.isfinite(v) for v in direction)
            or abs(sum(v*v for v in direction)-1) > .001):
        raise ValueError("Missing bounded synchronized beam geometry.")
    if result.get("icon_visible_cells")!={"system_icon_atlas":25,"system_skill_textures":7}:
        raise ValueError("Missing per-cell visible System artwork evidence.")
    native=result.get("native_sls_icons",{})
    expected_icons={"huntersgates:textures/appearance/skills/"+name+".png" for name in
                    ("bone_barrage","shortcut","gaster_blaster","lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release")}
    if (native.get("version")!="1.2.0" or native.get("release")!="1.2.2"
            or native.get("jar_sha256")!="04bbce31305aa29ee806eb88ebfa2f7c4a031f44a95ba824ddf366af50fa8d0b"
            or native.get("resolved_skills")!=7
            or native.get("donor_preserved") is not True or native.get("unknown_fallback_preserved") is not True
            or set(native.get("textures",[]))!=expected_icons):
        raise ValueError("Missing actual native SLS resolver or fallback evidence.")
    window=result.get("native_sls_window",{})
    if (window.get("window")!="com.nexs.sls.client.hud.SkillsWindow"
            or window.get("native_access") is not True
            or set(window.get("renderer_textures",[]))!={"huntersgates:textures/appearance/skills/"+name+".png"
                                                        for name in ("bone_barrage","shortcut","gaster_blaster")}):
        raise ValueError("Missing actual native equipped-window artwork evidence.")
    city=result.get("city_resource_packs", {})
    if (city.get("loaded_textures")!=89 or city.get("loaded_models")!=4
            or city.get("baked_dungeon_faces")!=40
            or city.get("baked_interior_faces")!=12
            or city.get("baked_road_facings")!=16 or city.get("restored") is not True
            or city.get("restored_resources")!=city.get("loaded_textures",0)+4
            or city.get("active_pack_ids")!=["file/HG-City-Architecture.zip","file/HG-City-Roads.zip","file/HG-Dungeon-Environments.zip","file/HG-SLR-Skill-Art.zip","file/HG-Forgeworks-Materials.zip","file/HG-EpicFight-Skill-Art.zip","file/HG-WoM-Skill-Art.zip","file/HG-HunterSociety-Office-Materials.zip"]):
        raise ValueError("Missing native city resource reload and road model evidence.")
    slr_dimensions=city.get("slr_art_dimensions",{})
    expected_slr_paths={"assets/sololeveling/textures/screens/"+stem+".png" for stem in
                        ("icon_magicmissiles","icon_shadowstep","icon_telekinesis","icon_swordbeam","icon_slashfury","icon_groundslam")}
    if (set(slr_dimensions)!=expected_slr_paths or city.get("restored_slr_art")!=6
            or any(not isinstance(value,str) or not re.fullmatch(r"[0-9]{2,3}x[0-9]{2,3}",value)
                   or any(not 16<=int(n)<=512 for n in value.split("x"))
                   for value in slr_dimensions.values())):
        raise ValueError("Missing native SLR artwork dimensions or restoration evidence.")
    forge_dimensions=city.get("forgeworks_dimensions",{})
    forge_bindings=city.get("forgeworks_baked_bindings",{})
    expected_forge={"assets/slrforge/textures/block/"+name+".png" for name in ("forge_side","gem_cutting_station_side","mana_anvil_side","mana_pylon_base_side")}
    if (set(forge_dimensions)!=expected_forge or set(forge_bindings)!=expected_forge
            or city.get("restored_forgeworks_art")!=4
            or any(not isinstance(v,str) or not re.fullmatch(r"slrforge:[a-z0-9_/]+",v) for v in forge_bindings.values())
            or any(not isinstance(v,str) or not re.fullmatch(r"[0-9]{2,3}x[0-9]{2,3}",v)
                   or any(not 16<=int(n)<=512 for n in v.split("x")) for v in forge_dimensions.values())):
        raise ValueError("Missing native Forgeworks material bindings or restoration evidence.")
    if result.get("society_visible_textures")!={"society_art_original":6,"society_art_active":6}:
        raise ValueError("Missing actual computer texture pixels in both Hunter Society galleries.")
    society_dims=city.get("society_dimensions",{})
    society_bindings=city.get("society_baked_bindings",{})
    expected_society={"assets/hunter_society/textures/block/computer/"+stem+".png" for stem in ("bras","supp","connect")}
    if (society_dims!={p:"16x16" for p in expected_society}
            or set(society_bindings)!=expected_society
            or any(v!="hunter_society:guild_computer" for v in society_bindings.values())
            or city.get("protected_computer_images")!=3 or city.get("restored_society_art")!=3):
        raise ValueError("Missing native Hunter Society material or protected-resource evidence.")
    if screenshots["society_art_original"]["sha256"]==screenshots["society_art_active"]["sha256"]:
        raise ValueError("Hunter Society material frame did not change.")
    combat_dimensions=city.get("combat_art_dimensions",{})
    expected_combat={"assets/epicfight/textures/gui/skills/dodge/roll.png",
                     "assets/epicfight/textures/gui/skills/dodge/step.png",
                     "assets/epicfight/textures/gui/skills/guard/guard.png",
                     "assets/epicfight/textures/gui/skills/guard/impact_guard.png",
                     "assets/epicfight/textures/gui/skills/guard/parrying.png",
                     "assets/wom/textures/gui/skills/dodge/precise_roll.png",
                     "assets/wom/textures/gui/skills/dodge/ender_step.png",
                     "assets/wom/textures/gui/skills/guard/counter_attack.png",
                     "assets/wom/textures/gui/skills/guard/perfect_bulwark.png",
                     "assets/wom/textures/gui/skills/guard/vengeful_parry.png"}
    if (set(combat_dimensions)!=expected_combat or city.get("restored_combat_art")!=10
            or any(not isinstance(v,str) or not re.fullmatch(r"[0-9]{2,3}x[0-9]{2,3}",v)
                   or any(not 16<=int(n)<=512 for n in v.split("x")) for v in combat_dimensions.values())):
        raise ValueError("Missing native combat artwork dimensions or restoration evidence.")
    for prefix in ("epicfight","wom"):
        if screenshots[prefix+"_art_original"]["sha256"]==screenshots[prefix+"_art_active"]["sha256"]:
            raise ValueError("Combat artwork frame did not change: "+prefix)
    if screenshots["forgeworks_art_original"]["sha256"]==screenshots["forgeworks_art_active"]["sha256"]:
        raise ValueError("Forgeworks artwork frame did not change.")
    if screenshots["slr_art_original"]["sha256"]==screenshots["slr_art_active"]["sha256"]:
        raise ValueError("SLR artwork frame did not change.")
    if screenshots["city_vanilla"]["sha256"]==screenshots["city_packs_active"]["sha256"]:
        raise ValueError("City resource capture did not change.")
    if screenshots["city_interior_vanilla"]["sha256"]==screenshots["city_interior_active"]["sha256"]:
        raise ValueError("City interior resource capture did not change.")
    if screenshots["dungeon_omega_vanilla"]["sha256"]==screenshots["dungeon_omega_active"]["sha256"]:
        raise ValueError("Omega environment resource capture did not change.")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--collect-only", action="store_true")
    parser.add_argument("--shader-mode", choices=("baseline","iris-off","complementary","photon"), default="baseline")
    parser.add_argument("--require-shader-toggle", action="store_true")
    args = parser.parse_args()
    if args.require_shader_toggle and args.shader_mode not in ("complementary","photon"):
        parser.error("--require-shader-toggle requires complementary or photon")
    suffix="-toggle" if args.require_shader_toggle else ""
    directory="client-iris-test-world" if args.shader_mode=="iris-off" else "client-"+args.shader_mode+suffix+"-test-world"
    client=CLIENT if args.shader_mode=="baseline" else ROOT/"addon/build"/directory
    evidence=client/"client-evidence"
    collect(client,evidence)
    if not args.collect_only:
        result = verify(evidence,shader_mode=args.shader_mode,require_shader_toggle=args.require_shader_toggle)
        print(f"Rendered client passed {len(result['checks'])} steps; all 7 abilities, the beam, appearance editor, static/animated effect galleries and reconnect have current frame evidence.")


if __name__ == "__main__":
    main()
