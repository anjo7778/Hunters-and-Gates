"""Verify current rendered-client evidence and retain bounded scrubbed diagnostics."""
from pathlib import Path
import argparse
import hashlib
import json
import math
import os
import re
import struct
from uuid import UUID

from compatibility import scrub
from sans_menu_evidence import PAGES as COLOSSUS_MENU_PAGES, verify_colossus_menu
from sans_eye_evidence import CAPTURES as SANS_EYE_CAPTURES, verify_sans_eye
from osteoforge_evidence import CAPTURES as OSTEOFORGE_CAPTURES, verify_osteoforge

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/client-test-world"
EVIDENCE = CLIENT / "client-evidence"
LEGACY = {"bone_barrage", "shortcut", "gaster_blaster", "lightning_mantle", "arc_lightning", "spirit_arsenal", "kinetic_release"}
CATALOG=json.loads((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_text(encoding="utf-8"))
CATALOG_SHA=hashlib.sha256((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_bytes()).hexdigest()
GALLERY={a["id"]:a for a in CATALOG["abilities"] if a["id"] not in LEGACY}
BEAMS={key for key,a in GALLERY.items() if any(s["type"]=="beam" for s in a["operators"])}
FIELDS={key for key,a in GALLERY.items()if any(s['type']=='field'for s in a['operators'])}
ARMAMENTS={key for key,a in GALLERY.items()if any(s['type']=='formation'and s.get('behavior')=='armament'for s in a['operators'])}
ARMAMENT_FLIGHTS={key for key in ARMAMENTS if any(s.get('mode')in {'volley','pinning','dominion','parry'}for s in GALLERY[key]['operators'])}
REQUIRED = LEGACY | {"gaster_beam","reconnected","phase_wall_passage"} | {"family_"+key for key in GALLERY} | {"firing_"+key for key in BEAMS}
REQUIRED|={'active_'+key for key in FIELDS}
REQUIRED|={'flight_'+key for key in ARMAMENT_FLIGHTS}
SETTINGS_PAGES = {"settings_creation": "MASTERY", "settings_availability": "AVAILABILITY",
                  "settings_awakening": "AWAKENING", "settings_mastery": "MASTERY", "settings_conflict": "AWAKENING"}
REQUIRED |= SETTINGS_PAGES.keys() | {"npc_gaster_blaster"}
REQUIRED.add("npc_kinetic_release")
REQUIRED |= {"society_art_original", "society_art_active", "epicfight_art_original", "epicfight_art_active", "wom_art_original", "wom_art_active", "forgeworks_art_original", "forgeworks_art_active", "slr_art_original", "slr_art_active", "native_sls_skills", "system_skill_textures", "system_icon_atlas", "dungeon_volcanic_active", "dungeon_forest_active", "dungeon_celestial_active", "dungeon_corrupted_active", "dungeon_omega_vanilla", "dungeon_omega_active", "dungeon_demon_active", "city_interior_vanilla", "city_interior_active", "city_vanilla", "city_packs_active", "city_packs_restored", "equipment_uv_sweep", "equipment_gallery_low", "equipment_gallery_cinematic", "equipment_preview_fire", "equipment_preview_shadow", "gate_gallery_labels", "gate_inspection", "gate_inspection_break", "gate_gallery_omega_low", "gate_gallery_omega_break", "gate_gallery_omega_stabilizing", "gate_gallery_stable", "gate_gallery_break", "fx_animation_early", "fx_animation_late", "fx_gallery_low", "fx_gallery_cinematic", "appearance_studio", "bone_barrage", "gaster_blaster", "gaster_beam", "shortcut", "lightning_mantle", "arc_lightning", "spirit_arsenal", "kinetic_release", "reconnected"}
REQUIRED.add("fx_color_reference")
REQUIRED |= COLOSSUS_MENU_PAGES.keys()
REQUIRED |= set(SANS_EYE_CAPTURES)
if "sans_osteoforge" in GALLERY:
    REQUIRED |= set(OSTEOFORGE_CAPTURES)


TOGGLE_FRAMES=("fx_gallery_shader_before_toggle","fx_gallery_shader_disabled","fx_gallery_shader_restored")
TOGGLE_CHECKS={"snapshot shader toggle fixture state","disable shaders through native Iris API",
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

COUNTRY_PAGES = {"countries_creation": "CREATION", "countries_overview": "OVERVIEW",
                 "countries_cities": "CITIES", "countries_rankings": "RANKINGS",
                 "countries_relations": "RELATIONS", "countries_policy": "POLICY", "countries_conflict": "POLICY",
                 "countries_registered_rankings": "RANKINGS"}
REQUIRED |= COUNTRY_PAGES.keys()
SOCIETY_PAGES = {"society_overview": "OVERVIEW", "society_hunters": "HUNTERS", "society_academy": "ACADEMY",
                 "society_association": "ASSOCIATION", "society_news": "NEWS", "society_market": "MARKET",
                 "society_services": "SERVICES", "society_quote": "SERVICES", "society_settings": "SETTINGS",
                 "society_conflict": "SETTINGS", "society_rejoined_claim": "MARKET"}
REQUIRED |= SOCIETY_PAGES.keys()
REQUIRED |= {"npc_squad_heal", "npc_squad_beam", "npc_squad_defeat", "npc_squad_loot",
             "native_registered_nameplates", "native_registered_roster"}


PERFORMANCE_CAPACITIES={'gaster_blaster':1,'sans_quad_blasters':4,'sans_blaster_barrage':8,'sans_blaster_formation':16,
                        'sans_blaster_wall':24,'sans_blaster_tunnel':32,'sans_judgment_rain':64}
ARMAMENT_PERFORMANCE={'arsenal_blade_guard':(4,'guard'),'arsenal_guided_volley':(8,'flight'),
                     'arsenal_infinite_blade_dominion':(16,'mixed'),'arsenal_thousandfold_phalanx':(32,'flight'),'arsenal_skyfall':(64,'flight')}
PERFORMANCE_CAPACITIES.update({key:value[0]for key,value in ARMAMENT_PERFORMANCE.items()})


def verify_performance(result):
    records=result.get('formation_performance',{})
    if set(records)!=set(PERFORMANCE_CAPACITIES):raise ValueError('Missing actual progressive formation performance measurements')
    for key,capacity in PERFORMANCE_CAPACITIES.items():
        entry=records[key]
        weapons=key in ARMAMENT_PERFORMANCE
        if weapons and (entry.get('presentation')!='licensed_projected_weapons' or entry.get('activity_mode')!=ARMAMENT_PERFORMANCE[key][1]):
            raise ValueError('Weapon performance must identify its actual guarded, flying or mixed presentation: '+key)
        if any(entry.get(field)!=capacity for field in ('visible_capacity','max_visible','max_active'if weapons else'max_firing'))or entry.get('production_casts')!=3 or entry.get('controller_leaks')!=0 or entry.get('native_mana_spent',0)<=0:
            raise ValueError('Performance workload lacks its full visible/firing capacity, native payment or cleanup: '+key)
        for field,minimum in (('frame_ms',15),('active_frame_ms'if weapons else'firing_frame_ms',5),('server_tick_ms',10)):
            metric=entry.get(field,{})
            if type(metric.get('samples'))is not int or metric['samples']<minimum or any(type(metric.get(n))not in (int,float)or not math.isfinite(metric[n])or metric[n]<=0 for n in ('mean','p50','p95','p99','max')):
                raise ValueError('Performance receipt lacks real finite frame/tick samples: '+key)
            if not metric['p50']<=metric['p95']<=metric['p99']<=metric['max']:raise ValueError('Invalid performance percentiles: '+key)
        maximum=entry.get('heap_max_bytes',0)
        if type(maximum)is not int or maximum<=0 or any(type(entry.get(n))is not int or not 0<entry[n]<=maximum for n in ('heap_before_bytes','heap_after_bytes')):
            raise ValueError('Missing bounded actual heap measurements: '+key)
    # This validates measurement provenance/coverage, not crowded balance or a universal FPS promise.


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


def formation_steps(ability):
    return [step for step in ability['operators'] if step['type'] in {'beam','bone_field','formation'}
            and step.get('node_count',0)>0 and step.get('behavior')!='armament']


def verify_family_probes(catalog, result):
    for ability in catalog['abilities']:
        if any(step['type']=='extension' for step in ability['operators']):
            checks=result.get('family_probe_checks',{}).get(ability['id'])
            if (not isinstance(checks,list) or not 1<=len(checks)<=32
                    or any(not isinstance(check,str) or not check.strip() or len(check)>256 for check in checks)):
                raise ValueError('Family extension lacks bounded client-probe assertions: '+ability['id'])


def verify(evidence=EVIDENCE, expected=None, shader_mode="baseline", require_shader_toggle=False):
    if require_shader_toggle and shader_mode not in ("complementary","photon"):
        raise ValueError("Shader toggle requires an active pinned shader mode.")
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    result = json.loads((evidence / "result.json").read_text(encoding="utf-8"))
    if result.get("schema") != 1 or result.get("status") != "passed" or result.get("source_commit") != expected:
        raise ValueError("Rendered client did not pass for the current source commit.")
    if result.get("catalog_sha256")!=CATALOG_SHA:
        raise ValueError("Rendered client tested different kit definitions.")
    verify_family_probes(CATALOG,result)
    verify_performance(result)
    if result.get("observed_render_types") != [0, 1, 2, 3, 4] or result.get("world_frames", 0) < 20:
        raise ValueError("Missing actual world-frame evidence for the native and family construct models.")
    screenshots = result.get("screenshots", {})
    required=REQUIRED|set(TOGGLE_FRAMES) if require_shader_toggle else REQUIRED
    if not required.issubset(screenshots):
        if not REQUIRED.issubset(screenshots):
            raise ValueError("Client evidence is missing an ability, beam, or reconnect screenshot.")
        raise ValueError("Client evidence is missing a required shader toggle screenshot.")
    if set(result.get("family_native_casts",[]))!=set(GALLERY):
        raise ValueError("Every family ability must cast through the native skill interface.")
    audit=result.get("family_render_audit",{})
    for key,a in GALLERY.items():
        gameplay=result.get("family_gameplay",{}).get(key,{})
        if not gameplay.get("mana_after",0)<gameplay.get("mana_before",0) or gameplay.get("evolution_eligible") is not True:
            raise ValueError("Native gallery ability had no accepted gameplay effect: "+key)
        formations=formation_steps(a)
        fields=[s for s in a['operators']if s['type']=='field']
        armaments=[s for s in a['operators']if s['type']=='formation'and s.get('behavior')=='armament']
        if any(s.get('behavior','offense')!='offense'for s in formations)or any(s.get('mode')=='firebreak'for s in fields)or any(s.get('mode')in {'guard','parry','escort','citadel','dominion'}for s in armaments):
            if type(gameplay.get('real_hostile_interceptions'))is not int or gameplay['real_hostile_interceptions']<1:
                raise ValueError('Defensive formation lacks an actual hostile interception: '+key)
        for formation in formations:
            expected=formation['node_count'];charge=screenshots['family_'+key];firing=screenshots.get('firing_'+key,{})
            if formation.get('behavior')=='absolute_judgment':
                plan=gameplay.get('autonomy',{});threats=plan.get('threats',0);maximum=plan.get('maximum_constructs',0)
                if type(threats)is not int or not 1<=threats<=16 or type(maximum)is not int or not 3<=maximum<=16:
                    raise ValueError('Autonomy lacks a bounded native threat/allocation receipt: '+key)
                expected=min(maximum,16,1+min(6,threats)*2+(3 if plan.get('strongest_health',0)>80 else 0))
                # Default defense priority assigns one bone and up to two guards;
                # only the remaining skulls fire, with no fake beams on guards.
                expected_firing=expected-1-(2 if expected>=4 else 1)
                if plan.get('expected_nodes')!=expected or plan.get('expected_bones')!=1 or plan.get('expected_firing')!=expected_firing or not 0<=plan.get('reserve_percent',-1)<=90:
                    raise ValueError('Autonomy receipt disagrees with its threat-scaled default allocation: '+key)
                if any(frame.get('formation_nodes')!=expected or frame.get('formation_bone_nodes')!=1 for frame in (charge,firing)) or firing.get('formation_firing_nodes')!=expected_firing:
                    raise ValueError('Autonomy did not render its mixed allocation and real firing skulls: '+key)
            elif charge.get('formation_nodes')!=expected or key in BEAMS and (firing.get('formation_nodes')!=expected or firing.get('formation_firing_nodes')!=expected):
                raise ValueError('Formation did not render every configured skull and aligned firing beam: '+key)
        for field in fields:
            charge=screenshots['family_'+key];active=screenshots['active_'+key];expected=field['node_count']
            if any(frame.get('field_cells')!=expected or type(frame.get('field_height'))not in (int,float)
                   or not math.isfinite(frame['field_height']) or abs(frame['field_height']-field.get('height',3))>.001
                   for frame in (charge,active))or not 1<=active.get('active_field_cells',0)<=expected:
                raise ValueError('Field lacks its actual full allocation, configured column height or active rendered phase: '+key)
            if a['family']+':active_field_cells_'+str(active['active_field_cells'])not in audit.get(key,[]):
                raise ValueError('Field lacks actual production flame rendering: '+key)
            if a['family']+':animated_native_flame'not in audit.get(key,[]):
                raise ValueError('Field lacks its actual animated fire-atlas rendering: '+key)
        for armament in armaments:
            expected=gameplay.get('expected_armament_blades');maximum=armament['node_count']
            if type(expected)is not int or not 1<=expected<=maximum or armament.get('mode')!='dominion'and expected!=maximum:
                raise ValueError('Weapon allocation lacks its bounded native cast receipt: '+key)
            capture=screenshots['family_'+key]
            try:str(UUID(capture.get('armament_controller_uuid','')))
            except (ValueError,TypeError,AttributeError)as error:raise ValueError('Weapon frame lacks its actual controller identity: '+key)from error
            if capture.get('armament_blades')!=expected or a['family']+':armament_blades_'+str(expected)not in audit.get(key,[]):
                raise ValueError('Weapon frame lacks every licensed projected blade: '+key)
            if key in ARMAMENT_FLIGHTS:
                flight=screenshots['flight_'+key];flying=flight.get('armament_flying')
                if (flight.get('armament_controller_uuid')!=capture['armament_controller_uuid']or type(flying)is not int or not 1<=flying<=expected
                        or a['family']+':armament_flying_'+str(flying)not in audit.get(key,[])):
                    raise ValueError('Weapon flight must show the same real allocation traveling: '+key)
        if key=='arsenal_recall':
            capture=screenshots['family_'+key]
            if (capture.get('armament_controller_uuid')!=gameplay.get('recalled_controller_uuid')or type(gameplay.get('recalled_blades'))is not int
                    or not 1<=capture.get('armament_blades',0)<=gameplay['recalled_blades']):
                raise ValueError('Recall frame must show the actual rearranged owned allocation: '+key)
        if not audit.get(key) or any(not value.startswith(a["family"]+":") for value in audit[key]):
            raise ValueError("Missing the actual production renderer for "+key)
        if any(s['type']=='domain'and s.get('mode')=='ash'for s in a['operators'])and a['family']+':ash_veil'not in audit[key]:
            raise ValueError('Missing the authored ash-cloud production renderer: '+key)
        if any(s['type']=='control'and s.get('mode')in {'blue_soul','soul_slam','gravity_reverse','soul_lock','karma'}for s in a['operators']):
            if a['family']+':mechanical_soul_state'not in audit[key]or screenshots['family_'+key].get('soul_state_marker')is not True:
                raise ValueError('Missing an actual licensed mechanical soul-state marker: '+key)
        if key in BEAMS and a["family"]+":beam_firing" not in audit[key] and a["family"]!="sans":
            raise ValueError("Family beam never rendered its firing stage: "+key)
        expected_models={s["entity"] for s in a["operators"] if s["type"]=="summon"}
        if not expected_models.issubset(result.get("family_native_models",{}).get(key,[])):
            raise ValueError("Missing rendered native summon model: "+key)
        licensed={s['model']for s in a['operators']if s['type']=='summon'and s.get('model')}
        if not licensed.issubset(screenshots['family_'+key].get('licensed_creatures',[]))or any(a['family']+':licensed_creature_'+model not in audit[key]for model in licensed):
            raise ValueError('Missing actual licensed creature geometry in its capture frame: '+key)
        scales=[s["scale"] for s in a["operators"] if s["type"]=="transformation" and "scale" in s]
        if scales:
            actual=screenshots["family_"+key].get("client_actor_scale",0)
            baseline=gameplay.get("base_scale",0)
            if not math.isfinite(actual) or baseline<=0 or abs(actual-baseline*scales[0])>.01:
                raise ValueError("Missing synchronized client transformation scale: "+key)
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
    if screenshots["fx_animation_early"]["sha256"] == screenshots["fx_animation_late"]["sha256"]:
        raise ValueError("Animated effect frames must differ.")
    required_checks = {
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
        "phase native movement crosses solid wall", "phase restores native collision and gravity", "phase client collision restores",
        "native NPC growth saved with native profile", "native NPC growth survives actual reconnect",
        "native NPC casts through existing combat AI", "native NPC beam damages target with native fatigue cost",
        "native NPC family and cooldown survive actual reconnect",
        "creation power draft reaches the real server", "open world settings through pause entry",
        "implemented power settings are editable", "unapplied settings never change the server",
        "stale settings response preserves the unsaved draft", "stale payload cannot overwrite current world settings",
        "explicit settings reload adopts current revision", "owner payload commits the displayed world settings",
        "world power settings survive actual reconnect",
        "actual native NPC guard earns Kinetic energy", "native NPC Kinetic AI spends charge and native fatigue",
        "native NPC Kinetic wave rendered screenshot", "native Kinetic state saved without transient charge",
        "native Kinetic family and cooldown survive actual reconnect",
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
        "creation country draft reaches the real server", "open country records through native settings entry",
        "verify paged overview retains authoritative countries", "residence changes without teleport or nationality change",
        "unapplied country names never change world records", "stale country response preserves local name draft",
        "country owner payload commits names laws and fixed geometry", "countries and player residence survive actual reconnect",
        "native squad heals ally before custom offense", "native squad healing synchronizes to client",
        "native squad custom offense waits for native heal cooldown", "native squad blaster rendered screenshot",
        "native squad defeats adopted hostile with attributed beam",
        "native squad corpse clears naturally before loot capture",
        "native squad corpse removal synchronizes before loot capture",
        "view actual native enemy loot after squad defeat", "npc_squad_loot screenshot saved",
        "extended registered nameplates and native skins synchronize", "observe synchronized public native nameplates",
        "request authorized native guild roster payload", "native guild roster receives four registered ranks",
        "national rankings observe registered native identities", "registered native rank and skin survive actual reconnect",
        "phase native movement crosses solid wall", "phase restores native collision and gravity", "phase client collision restores",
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
                "fx_animation_early","gate_gallery_omega_break","city_packs_active","city_packs_restored"))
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
    npc = result.get("npc_combat", {})
    capture = screenshots["npc_gaster_blaster"]
    try:
        caster_id, construct_id = (str(UUID(npc.get(key, "")))
                                   for key in ("caster_entity_uuid", "construct_uuid"))
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing actual native NPC cast identity.") from error
    before, after = npc.get("target_health_before"), npc.get("target_health_after")
    fatigue_before, fatigue_after = npc.get("native_fatigue_before"), npc.get("native_fatigue_after")
    beam_length, charge_ticks = capture.get("beam_length"), capture.get("charge_ticks")
    if (npc.get("family") != "sans" or npc.get("ability") != "gaster_blaster"
            or npc.get("normal_native_tick") is not True or caster_id == construct_id
            or type(npc.get("native_skill_uses")) is not int or npc["native_skill_uses"] != 1
            or type(fatigue_before) is not int or type(fatigue_after) is not int
            or not 0 <= fatigue_before < fatigue_after <= 100
            or any(type(value) not in (int, float) or not math.isfinite(value) for value in (before, after))
            or not 0 <= after < before
            or capture.get("actor") != "managed_native_npc"
            or capture.get("construct_kind") != 2 or type(charge_ticks) is not int
            or not 1 <= charge_ticks <= 1200 or capture.get("construct_age", 0) < charge_ticks
            or type(beam_length) not in (int, float) or not math.isfinite(beam_length)
            or not 0 < beam_length <= 64
            or capture.get("construct_uuid") != construct_id):
        raise ValueError("Missing native NPC damage, resource cost, or matching rendered cast evidence.")
    kinetic = result.get("npc_kinetic", {})
    wave = screenshots["npc_kinetic_release"]
    try:
        kinetic_ids = [str(UUID(kinetic.get(key, ""))) for key in ("caster_entity_uuid", "target_entity_uuid", "effect_uuid")]
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing actual native Kinetic NPC identities.") from error
    kinetic_flags = ("actual_damage_event", "guard_event_canceled", "normal_native_tick",
                     "transient_charge_cleared", "save_rejoin_verified")
    measurements = [kinetic.get(key) for key in ("incoming_damage", "blocked_damage", "guard_health_before",
                    "guard_health_after", "energy_before", "energy_after_guard", "energy_after_release",
                    "target_health_before", "target_health_after")]
    deadlines = [kinetic.get(key) for key in ("guard_game_tick", "cast_game_tick", "ability_ready_at", "global_ready_at")]
    fatigue = [kinetic.get(key) for key in ("native_fatigue_before", "native_fatigue_after")]
    if (kinetic.get("family") != "kinetic" or kinetic.get("ability") != "kinetic_release"
            or kinetic.get("guard_source") != "slr_hunter_ai_block" or len(set(kinetic_ids)) != 3
            or any(kinetic.get(flag) is not True for flag in kinetic_flags)
            or any(type(value) not in (int, float) or not math.isfinite(value) for value in measurements)
            or any(type(value) is not int or value < 0 for value in deadlines)
            or any(type(value) is not int for value in fatigue)
            or type(kinetic.get("native_skill_uses")) is not int or kinetic["native_skill_uses"] != 1
            or type(kinetic.get("defense_cooldown_after_guard")) is not int
            or not 0 < kinetic["defense_cooldown_after_guard"] <= 26):
        raise ValueError("Missing native Kinetic NPC guard, cost, damage, or persistence evidence.")
    incoming, blocked, health_before, health_after, empty, earned, spent, target_before, target_after = measurements
    guard_tick, cast_tick, ability_ready, global_ready = deadlines
    if (not 0 < blocked <= incoming or not 0 < health_before == health_after
            or empty != 0 or not math.isclose(earned, min(40, blocked * .5), rel_tol=1e-6, abs_tol=1e-4)
            or earned < 1 or spent != 0 or not 0 <= target_after < target_before
            or not 0 <= fatigue[0] < fatigue[1] <= 100
            or not guard_tick <= cast_tick < min(ability_ready, global_ready)):
        raise ValueError("Native Kinetic NPC evidence must earn real guard charge and spend it with native resources.")
    age, life, radius = wave.get("effect_age"), wave.get("effect_lifetime"), wave.get("effect_radius")
    if (wave.get("actor") != "managed_native_npc" or wave.get("construct_kind") != -3
            or wave.get("effect_uuid") != kinetic_ids[2] or wave.get("effect_style") != 1
            or type(age) is not int or type(life) is not int or not 2 <= age <= 8 or not age < life <= 40
            or type(radius) not in (int, float) or not math.isfinite(radius) or not 0 < radius <= 5.5):
        raise ValueError("Native Kinetic NPC frame must show the matching live synchronized wave.")
    settings = result.get("world_settings", {})
    flags = ("creation_handoff", "owner_authorized", "implemented_editable", "stale_rejected",
             "draft_preserved", "owner_packet_apply", "save_rejoin_verified",
             "selected_start_applied", "unique_owner_claim", "unique_competitor_rejected")
    revisions = [settings.get(name) for name in ("base_revision", "conflict_revision", "applied_revision", "saved_revision", "reconnected_revision")]
    planned_count = sum(not family.get("enabled", False) for family in CATALOG["families"])
    if (any(settings.get(flag) is not True for flag in flags)
            or settings.get("pages") != ["AVAILABILITY", "AWAKENING", "MASTERY"]
            or settings.get("creation_mastery_mode") != "RESTRICTED"
            or settings.get("applied_mastery_mode") != "BALANCED"
            or settings.get("creation_start_family") != "sans"
            or settings.get("catalog_family_count") != len(CATALOG["families"])
            or settings.get("planned_family_count") != planned_count
            or settings.get("planned_rows_checked") != (1 if planned_count else 0)
            or any(type(value) is not int or value < 0 for value in revisions)
            or not revisions[0] < revisions[1] < revisions[2] <= revisions[3] <= revisions[4]):
        raise ValueError("Missing authoritative world settings, conflict, or save/rejoin evidence.")
    for name, page in SETTINGS_PAGES.items():
        capture = screenshots[name]
        if (capture.get("screen") != "huntersgates_settings" or capture.get("page") != page
                or capture.get("creation") is not (name == "settings_creation")
                or capture.get("construct_kind") != -2):
            raise ValueError("World settings evidence must capture each actual native screen page.")
    if (screenshots["settings_creation"].get("result_status") != "draft_applied"
            or screenshots["settings_conflict"].get("result_status") != "conflict"):
        raise ValueError("World settings frames are missing the committed creation draft or rejected stale edit.")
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
    verify_countries(result.get("countries", {}), screenshots)
    verify_squad(result.get("npc_squad", {}), screenshots)
    verify_presentation(result.get("native_presentation", {}), screenshots)
    verify_society_services(result.get("society_services", {}), screenshots, result.get("checks", []))
    verify_colossus_menu(result)
    verify_sans_eye(result)
    if "sans_osteoforge" in GALLERY:
        verify_osteoforge(result)
    return result


def verify_society_services(services, screenshots, checks):
    flags = ("registration_packet", "auction_packet", "quote_before_payment", "service_packet",
             "owner_packet", "stale_rejected", "save_rejoin_verified", "claim_after_rejoin")
    required = {"Association packet registers actual native player", "auction packet preserves original item in escrow",
                "reviewing service quote leaves native gold untouched", "accepted service pays exactly one native premium",
                "society owner packet changes actual policy", "stale society packet preserves current policy",
                "society services survive actual reconnect", "claim after reconnect returns only original item"}
    amounts = [services.get(key) for key in ("wallet_before", "wallet_after", "premium")]
    revisions = [services.get(key) for key in ("saved_policy_revision", "reconnected_policy_revision")]
    try:
        identities = [str(UUID(services.get(key, ""))) for key in ("auction_uuid", "contract_uuid")]
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing actual society transaction identities.") from error
    if (any(services.get(flag) is not True for flag in flags) or not required.issubset(checks)
            or any(type(v) is not int for v in amounts + revisions) or amounts[2] != 350
            or amounts[0] - amounts[1] != amounts[2] or amounts[1] < 0
            or revisions[0] < 1 or revisions[0] != revisions[1] or len(set(identities)) != 2
            or services.get("returned_item_count") != 1):
        raise ValueError("Missing authenticated society payment, policy, escrow or save/rejoin evidence.")
    for name, page in SOCIETY_PAGES.items():
        frame = screenshots[name]
        if (frame.get("screen") != "huntersgates_society" or frame.get("page") != page
                or frame.get("construct_kind") != -2 or frame.get("owner_authorized") is not True
                or type(frame.get("rows")) is not int or not 1 <= frame["rows"] <= 20):
            raise ValueError("Society evidence must capture each actual populated native screen page.")
    if (screenshots["society_conflict"].get("result_status") != "conflict"
            or screenshots["society_quote"].get("result_status") != "applied"
            or screenshots["society_rejoined_claim"].get("result_status") != "applied"):
        raise ValueError("Society frames are missing the price review, rejected stale edit or saved item claim.")


def verify_countries(countries, screenshots):
    flags = ("creation_handoff", "owner_authorized", "overview_paged", "own_migration_packet",
             "nationality_preserved", "no_migration_teleport", "stale_rejected", "draft_preserved",
             "owner_packet_apply", "diplomacy_packet_apply", "geometry_preserved", "save_rejoin_verified")
    revisions = [countries.get(key) for key in ("base_revision", "conflict_revision", "applied_revision",
                                               "saved_revision", "reconnected_revision")]
    nationality, residence = countries.get("nationality"), countries.get("residence")
    if (any(countries.get(flag) is not True for flag in flags)
            or countries.get("pages") != ["OVERVIEW", "CITIES", "RANKINGS", "RELATIONS", "POLICY"]
            or [countries.get(key) for key in ("country_count", "country_size", "regional_cities")] != [7, 2048, 2]
            or type(nationality) is not int or type(residence) is not int
            or not 0 <= nationality < 7 or not 0 <= residence < 7 or nationality == residence
            or any(type(value) is not int or value < 0 for value in revisions)
            or not revisions[0] < revisions[1] < revisions[2] <= revisions[3] == revisions[4]):
        raise ValueError("Country evidence requires creation, native owner/migration payloads, fixed geometry, conflict and persistence.")
    for name, page in COUNTRY_PAGES.items():
        capture = screenshots[name]
        if (capture.get("screen") != "huntersgates_countries" or capture.get("page") != page
                or capture.get("creation") is not (name == "countries_creation") or capture.get("construct_kind") != -2):
            raise ValueError("Country evidence must show each actual native screen page.")
    if (screenshots["countries_creation"].get("result_status") != "draft_applied"
            or screenshots["countries_conflict"].get("result_status") != "conflict"
            or screenshots["countries_policy"].get("result_status") != "applied"):
        raise ValueError("Country frames must show committed creation, stale rejection and acknowledged policy changes.")


def verify_squad(squad, screenshots):
    try:
        group, caster, ally, target, construct = [str(UUID(squad.get(key, ""))) for key in
                ("group_id", "caster_entity_uuid", "ally_entity_uuid", "target_entity_uuid", "construct_uuid")]
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Native squad evidence requires actual group, actors and beam identities.") from error
    flags = ("normal_native_tick", "native_team_target_adopted", "custom_cooldown_untouched_at_heal",
             "enemy_defeated", "no_manual_cast_or_resource_action", "native_resource_commit_observed", "custom_resource_commit_observed")
    hp = [squad.get(key) for key in ("ally_health_before", "ally_health_after_heal", "ally_max_health",
                                    "target_health_before", "target_health_after")]
    ticks = [squad.get(key) for key in ("heal_game_tick", "native_ready_after_heal", "cast_game_tick",
                                      "defeat_game_tick", "ability_ready_at", "custom_global_ready_at")]
    fatigue = [squad.get(key) for key in ("native_fatigue_before", "native_fatigue_after_heal", "native_fatigue_after_custom")]
    before_custom = squad.get("native_fatigue_before_custom_commit")
    if (len({group, caster, ally, target, construct}) != 5 or any(squad.get(flag) is not True for flag in flags)
            or squad.get("roles") != ["Healer", "Tanker"] or squad.get("family") != "sans"
            or squad.get("ability") != "gaster_blaster" or squad.get("native_heal_skill") != "Heal Beam"
            or type(squad.get("native_skill_uses_after_heal")) is not int
            or type(squad.get("native_skill_uses_after_custom")) is not int
            or squad.get("native_skill_uses_after_heal") != 1 or squad.get("native_skill_uses_after_custom") != 2
            or squad.get("damage_owner_uuid") != caster
            or any(type(value) not in (int, float) or not math.isfinite(value) for value in hp)
            or any(type(value) is not int or value < 0 for value in ticks)
            or any(type(value) is not int or not 0 <= value <= 100 for value in fatigue)
            or type(before_custom) is not int or not 0 <= before_custom < fatigue[2]):
        raise ValueError("Native squad evidence is missing actual heal, shared timing, custom cost or attributed defeat.")
    before, healed, maximum, target_before, target_after = hp
    heal_tick, native_ready, cast_tick, defeat_tick, ability_ready, custom_ready = ticks
    if (not 0 < before < healed <= maximum or not target_before > target_after == 0
            or not heal_tick < native_ready <= cast_tick <= defeat_tick
            or not cast_tick < min(ability_ready, custom_ready)
            or not fatigue[0] < min(fatigue[1], fatigue[2])):
        raise ValueError("Native squad must heal, respect the native delay, pay custom cost and defeat its target.")
    beam = screenshots["npc_squad_beam"]
    length, charge, age = (beam.get(key) for key in ("beam_length", "charge_ticks", "construct_age"))
    if (beam.get("actor") != "managed_native_npc" or beam.get("construct_kind") != 2
            or beam.get("construct_uuid") != construct or type(charge) is not int or not 1 <= charge <= 1200
            or type(age) is not int or age < charge or type(length) not in (int, float)
            or not math.isfinite(length) or not 0 < length <= 64):
        raise ValueError("Native squad beam frame must match the live owned construct after charge.")
    for name in ("npc_squad_heal", "npc_squad_defeat"):
        capture = screenshots[name]
        if (capture.get("actor") != "managed_native_squad" or capture.get("construct_kind") != -1
                or capture.get("caster_entity_uuid") != caster or capture.get("ally_entity_uuid") != ally
                or capture.get("target_entity_uuid") != target):
            raise ValueError("Native squad world frames must match the actual group actors.")
    client_health = screenshots["npc_squad_heal"].get("ally_health")
    if type(client_health) not in (int, float) or not math.isfinite(client_health) or not healed <= client_health <= maximum:
        raise ValueError("Native squad healing frame requires the synchronized recovered ally health.")
    try:
        loot_id = str(UUID(squad.get("loot_entity_uuid", "")))
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Native squad loot requires its actual new item entity identity.") from error
    loot = screenshots["npc_squad_loot"]
    if (squad.get("target_type") != "sololeveling:goblin_king" or squad.get("native_loot_drop") is not True
            or squad.get("no_manual_reward_action") is not True or loot_id in {group, caster, ally, target, construct}
            or squad.get("loot_item_id") != "sololeveling:mana_crystal_a" or type(squad.get("loot_count")) is not int
            or squad.get("loot_count") != 1 or loot.get("actor") != "native_enemy_loot"
            or loot.get("construct_kind") != -4 or loot.get("item_entity_uuid") != loot_id
            or loot.get("item_id") != squad["loot_item_id"] or loot.get("item_count") != squad["loot_count"]):
        raise ValueError("Native squad loot frame must match the real enemy's automatically produced native crystal.")
    cleared = squad.get("corpse_clear_game_tick")
    distances = [loot.get(key) for key in ("item_camera_distance", "item_player_distance", "item_center_dot")]
    if (squad.get("corpse_cleared_naturally") is not True or squad.get("corpse_removal_reason") != "KILLED"
            or squad.get("loot_same_entity_after_corpse") is not True
            or type(cleared) is not int or cleared <= defeat_tick
            or loot.get("client_corpse_absent") is not True or loot.get("camera_type") != "FIRST_PERSON"
            or any(type(value) not in (int, float) or not math.isfinite(value) for value in distances)):
        raise ValueError("Native squad loot needs natural corpse removal and a clear close view of the unchanged item.")
    camera_distance, player_distance, center_dot = distances
    if not (0 < camera_distance <= 3.5 and 1.8 <= player_distance <= 2.7 and .995 <= center_dot <= 1.000001):
        raise ValueError("Native squad loot must be centered and visible while its observer stays outside pickup range.")


def verify_presentation(presentation, screenshots):
    ranks = ["SS", "SSS", "EX", "X"]
    flags = ("client_nameplates_synced", "packaged_skin_identity_preserved", "functional_rank_preserved",
             "hidden_state_not_published", "native_tablet_authorized", "native_roster_payload_received",
             "national_rankings_observed", "save_rejoin_verified", "restored_public_projection_verified")
    try:
        profiles = [str(UUID(value)) for value in presentation.get("profile_ids", [])]
        entities = [str(UUID(value)) for value in presentation.get("entity_ids", [])]
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Native presentation requires stable profiles and actual rendered entity identities.") from error
    national_ranks = presentation.get("national_registered_ranks")
    country = presentation.get("country_id")
    if (any(presentation.get(flag) is not True for flag in flags)
            or presentation.get("registered_ranks") != ranks or presentation.get("roster_registered_ranks") != ranks
            or presentation.get("native_functional_ranks") != ["S"] * 4 or presentation.get("native_roster_tab") != "hunters"
            or len(profiles) != 4 or len(entities) != 4 or len(set(profiles + entities)) != 8
            or type(country) is not int or not 0 <= country < 7 or not isinstance(national_ranks, list)
            or "X" not in national_ranks or any(rank not in ranks for rank in national_ranks)
            or any(key in presentation for key in ("currentRank", "potentialCeiling", "unlockedCeiling", "huntersgates_growth"))):
        raise ValueError("Native presentation must publish registered ranks, retain native skin/rank state and survive save/rejoin.")
    nameplates, roster, national = (screenshots[name] for name in
            ("native_registered_nameplates", "native_registered_roster", "countries_registered_rankings"))
    if (nameplates.get("actor") != "managed_native_npcs" or nameplates.get("construct_kind") != -1
            or type(nameplates.get("visible_actor_count")) is not int or nameplates["visible_actor_count"] != 4
            or nameplates.get("entity_ids") != entities or nameplates.get("registered_ranks") != ranks
            or roster.get("screen") != "hunter_society_hub" or roster.get("construct_kind") != -2
            or roster.get("page") != "hunters" or roster.get("registered_ranks") != ranks
            or national.get("country_id") != country or national.get("displayed_registered_rank") != "X"):
        raise ValueError("Native presentation frames require four synchronized nameplates, real native roster and public national ranking.")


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
        print(f"Rendered client passed {len(result['checks'])} steps; {len(GALLERY)+len(LEGACY)} abilities and every firing beam, native NPC casts, settings and reconnect have current frame evidence.")


if __name__ == "__main__":
    main()
