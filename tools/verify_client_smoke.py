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
from sans_remote_evidence import CAPTURES as SANS_REMOTE_CAPTURES, verify_sans_remote_cues
from family_evidence import (NATIVE_ADMISSION_DENIALS, MONARCH_QUALIFICATION_ROOTS, NPC_ONLY_CAPABILITIES,
                             LINEAGE_CERTIFICATES, verify_monarch_qualification_fixtures,
                             verify_npc_only_capabilities, verify_lineage_fixtures,verify_material_fixtures,verify_route_fixtures,
                             NATIVE_ADOPTED_MODE_DENIALS, require_legacy_mode_denials)
from verify_interface_journeys import INTERFACE_FRAMES, verify_interface_journeys
from verify_tournament_enrollment import NPC_ENROLLMENT_FRAMES, verify_tournament_enrollment
from monarch_development_evidence import MONARCH_DEVELOPMENT_FRAMES, verify_monarch_development_frames
from hunter_class_contract import MODEL as CLASS_MODEL, inventory as class_inventory
from hunter_class_rendered_contract import verify as verify_class_inventory
from hunter_class_full_evidence import (CLASS_UI_FRAMES, CLASS_EXTRA_FRAMES, CLASS_CHECKS, REPLACED_CHECKS,
    verify_controls as verify_class_controls, verify_job_persistence, verify_npc_classes, verify_tank_guard)

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "addon/build/client-test-world"
EVIDENCE = CLIENT / "client-evidence"
LEGACY = {"bone_barrage", "shortcut", "gaster_blaster", "lightning_mantle", "arc_lightning", "spirit_arsenal", "kinetic_release"}
CATALOG=json.loads((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_text(encoding="utf-8"))
CATALOG_SHA=hashlib.sha256((ROOT / "addon/src/main/resources/data/huntersgates/powers/catalog.json").read_bytes()).hexdigest()
GALLERY={a["id"]:a for a in CATALOG["abilities"] if a["id"] not in LEGACY and a['id'] not in NPC_ONLY_CAPABILITIES}
NPC_GALLERY={a['id']:a for a in CATALOG['abilities'] if a['id'] in NPC_ONLY_CAPABILITIES}
BEAMS={key for key,a in GALLERY.items() if any(s["type"]=="beam" for s in a["operators"])}
FIELDS={key for key,a in GALLERY.items()if any(s['type']=='field'for s in a['operators'])}
ARMAMENTS={key for key,a in GALLERY.items()if any(s['type']=='formation'and s.get('behavior')=='armament'for s in a['operators'])}
ARMAMENT_FLIGHTS={key for key in ARMAMENTS if any(s.get('mode')in {'volley','pinning','dominion','parry'}for s in GALLERY[key]['operators'])}
PROJECTILES={key for key,a in GALLERY.items() if any(s["type"]=="projectile" for s in a["operators"])}
CAPTURE_BLOCKERS = {"GUI_SCREEN", "GUI_SETTLING", "WORLD_ABSENT", "SCREEN_OPEN", "WORLD_SETTLING", "NATIVE_ANNOUNCEMENT",
                    "KIND_NOT_VISIBLE", "CAMERA_NOT_APPLIED", "SOURCE_NOT_DRAWN", "TRANSFORMATION_NOT_SYNCED",
                    "SUMMON_NOT_VISIBLE", "CONSTRUCT_TOO_YOUNG", "NPC_BEAM_NOT_FIRING", "NPC_WAVE_NOT_READY",
                    "NAMEPLATES_NOT_READY", "NATIVE_LOOT_NOT_READY",
                    "DIRECTIONAL_POSE_NOT_READY", "DIRECTIONAL_PHASE_NOT_READY", "MONSTER_NOT_READY", "FAMILY_CONDITION",
                    "FORMATION_NODE_COUNT", "FORMATION_FIRING_COUNT"}
REQUIRED = LEGACY | {"gaster_beam","reconnected","phase_wall_passage"} | {"family_"+key for key in GALLERY} | {"firing_"+key for key in BEAMS}
REQUIRED |= {'npc_family_'+key for key in NPC_GALLERY}
REQUIRED|={'active_'+key for key in FIELDS}
REQUIRED|={'flight_'+key for key in ARMAMENT_FLIGHTS}
REQUIRED |= {name for key, name in MONARCH_DEVELOPMENT_FRAMES.items() if key in GALLERY}
SETTINGS_PAGES = {"settings_creation": "MASTERY", "settings_availability": "AVAILABILITY",
                  "settings_awakening": "AWAKENING", "settings_mastery": "MASTERY", "settings_mastery_wide": "MASTERY", "settings_conflict": "AWAKENING"}
REQUIRED |= SETTINGS_PAGES.keys() | {"npc_gaster_blaster"}
REQUIRED.add("npc_kinetic_release")
REQUIRED |= {"society_art_original", "society_art_active", "epicfight_art_original", "epicfight_art_active", "wom_art_original", "wom_art_active", "forgeworks_art_original", "forgeworks_art_active", "slr_art_original", "slr_art_active", "native_sls_skills", "system_skill_textures", "system_icon_atlas", "dungeon_volcanic_active", "dungeon_forest_active", "dungeon_celestial_active", "dungeon_corrupted_active", "dungeon_omega_vanilla", "dungeon_omega_active", "dungeon_demon_active", "city_interior_vanilla", "city_interior_active", "city_vanilla", "city_packs_active", "city_packs_restored", "equipment_uv_sweep", "equipment_gallery_low", "equipment_gallery_cinematic", "equipment_preview_fire", "equipment_preview_shadow", "gate_gallery_labels", "gate_inspection", "gate_inspection_break", "gate_gallery_omega_low", "gate_gallery_omega_break", "gate_gallery_omega_stabilizing", "gate_gallery_stable", "gate_gallery_break", "fx_animation_early", "fx_animation_late", "fx_gallery_low", "fx_gallery_cinematic", "appearance_studio", "bone_barrage", "gaster_blaster", "gaster_beam", "shortcut", "lightning_mantle", "arc_lightning", "spirit_arsenal", "kinetic_release", "reconnected"}
REQUIRED.add("fx_color_reference")
REQUIRED |= COLOSSUS_MENU_PAGES.keys()
REQUIRED |= set(SANS_EYE_CAPTURES)
if "sans_osteoforge" in GALLERY:
    REQUIRED |= set(OSTEOFORGE_CAPTURES)
if "sans_gaster_constellation" in GALLERY:
    REQUIRED |= set(SANS_REMOTE_CAPTURES)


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

REQUIRED.add("tournament_arena")
COUNTRY_PAGES = {"countries_creation": "CREATION", "countries_overview": "OVERVIEW",
                 "countries_cities": "CITIES", "countries_rankings": "RANKINGS",
                 "countries_relations": "RELATIONS", "countries_policy": "POLICY", "countries_conflict": "POLICY",
                 "countries_registered_rankings": "RANKINGS", "countries_overview_wide": "OVERVIEW"}
REQUIRED |= COUNTRY_PAGES.keys()
SOCIETY_PAGES = {"society_overview": "OVERVIEW", "society_hunters": "HUNTERS", "society_academy": "ACADEMY",
                 "society_association": "ASSOCIATION", "society_monster_response": "ASSOCIATION", "society_news": "NEWS", "society_market": "MARKET",
                 "society_services": "SERVICES", "society_quote": "SERVICES", "society_settings": "SETTINGS",
                 "society_conflict": "SETTINGS", "society_rejoined_claim": "MARKET", "society_overview_wide": "OVERVIEW",
                 "society_tournaments": "TOURNAMENTS", "society_tournaments_wide": "TOURNAMENTS",
                 "society_tournaments_tablet": "TOURNAMENTS"}
REQUIRED |= SOCIETY_PAGES.keys()
MARKET_INSPECTION_FRAMES = {"society_market_inspect": False, "society_market_compare": True,
                            "society_market_compare_wide": True}
REQUIRED |= MARKET_INSPECTION_FRAMES.keys()
SERVICE_RECORD_FRAMES = {"society_service_quote_details": ("QUOTE", False),
                         "society_service_quote_actions": ("QUOTE", True),
                         "society_service_contract_details": ("CONTRACT", False),
                         "society_service_contract_actions": ("CONTRACT", True)}
OPERATIONS_PAGES = {
    "society_command_live_terrain": (False, False),
    "society_command_hunter_picker": (False, False),
    "society_command_hunter_picker_review": (False, True),
    "society_command_dispatch_review": (False, True),
    "society_command_dispatch_receipt": (False, False),
    "society_command_live_details": (True, False),
    "society_command_recall_review": (False, True),
    "society_command_recall_receipt": (False, False),
}
OPERATIONS_CHECKS = {
    "actual loaded incident terrain received",
    "real native scheduler owns the reported breach",
    "prepare positive native Hunter candidate projection",
    "real eligible candidates reach the live client",
    "open exact native Hunter picker without a request",
    "review the exact selected native Hunter without submission",
    "dismiss exact Hunter review without submission",
    "Hunter picker leaves the native dispatch queue untouched",
    "native dispatch remains available after picker",
    "verify the request is only a local confirmation",
    "dismissed confirmation leaves the native queue untouched",
    "submit owner-confirmed native reinforcement request",
    "owner request receives actual native status",
    "native callback consumes authenticated owner request",
    "live client receives native dispatch receipt",
    "native responder positions visible on the live terrain map",
    "actual native response settles before ending fixture protection",
    "resolved response actors leave the independent survivor test area",
    "recall review remains local until confirmed",
    "submit owner-confirmed native withdrawal request",
    "client receives authenticated withdrawal command status",
    "native callback consumes owner recall and holds actual identities",
    "client receives actual native withdrawal receipt",
}
FLAT_DASHBOARDS = set(OPERATIONS_PAGES) | {"society_monster_response"} | set(SETTINGS_PAGES) | set(COUNTRY_PAGES) | set(SOCIETY_PAGES) | {"hunter_tablet_home", "hunter_tablet_home_wide"}
PHONE_LIFECYCLE_PAGES = {"phone_news": "NEWS", "phone_owned_bank": "BANK", "phone_owned_market": "MARKET",
               "phone_inbox": "INBOX", "phone_contacts": "CONTACTS", "phone_rankings": "RANKINGS",
               "phone_alerts": "ALERTS", "phone_estate": "ESTATE", "phone_identity": "IDENTITY",
               "phone_safety": "SAFETY", "phone_travel": "TRAVEL", "phone_market_wide": "MARKET",
               "phone_map": "MAP", "phone_map_auto": "MAP", "phone_rejoined": "NEWS"}
PLAYER_ACADEMY_FRAMES = {"society_player_course": False, "society_player_certificates": True}
FLAT_DASHBOARDS |= set(PHONE_LIFECYCLE_PAGES) | {"phone_regional_map", "society_hunter_dossier"} | SERVICE_RECORD_FRAMES.keys() | PLAYER_ACADEMY_FRAMES.keys() | INTERFACE_FRAMES
FLAT_DASHBOARDS |= NPC_ENROLLMENT_FRAMES
MONSTER_SPECIES = {"INSECTOID", "GOBLIN", "ORC", "UNDEAD", "DRAGON", "FUNGAL", "DEMON", "BEAST"}
REQUIRED |= {"monster_" + species.lower() for species in MONSTER_SPECIES} | {"society_monster_response", "monster_exceptional"}
NATIVE_COMBAT_FRAMES = {"native_combat_hud_page1": 1, "native_combat_hud_page2": 2}
NATIVE_EQUIPPED_FRAMES = {"native_equipped_slots_page1": 1, "native_equipped_slots_page2": 2}
FLAT_DASHBOARDS |= NATIVE_EQUIPPED_FRAMES.keys()
REQUIRED |= NATIVE_COMBAT_FRAMES.keys()
REQUIRED |= FLAT_DASHBOARDS
REQUIRED.add("gate_access_status")
SANCTUARY_CAPTURES={"sanctuary_residence","sanctuary_gallery","sanctuary_target","sanctuary_sparring","sanctuary_rejoined",
                    "sanctuary_inside_rejoined","sanctuary_vault_deposit","sanctuary_vault_rejoined"}
REQUIRED |= SANCTUARY_CAPTURES
PHONE_PAGES={"phone_bank":"BANK","phone_payment_confirm":"CONFIRM","phone_payment_result":"PAYMENTS","phone_market":"MARKET"}
REQUIRED |= PHONE_PAGES.keys()
PHONE_CHECKS={"open actual smartphone through native held-item packet","authenticated smartphone screen opens",
              "phone deposit debits original native wallet","phone withdrawal restores exactly the original native wallet",
              "restore held item and verify no money created"}
REQUIRED.add("intelligence_combat")
REQUIRED |= {"npc_squad_heal", "npc_squad_beam", "npc_squad_defeat", "npc_squad_loot",
             "native_registered_nameplates", "native_registered_roster",
             "native_registered_roster_wide", "native_registered_roster_full_size", "native_registered_roster_original_default",
             "native_tab_home", "native_tab_operations", "native_tab_emergency", "native_tab_market", "native_tab_rankings"}
RANKED_GALLERY_TRIALS = {
    "D": ("ore_gallery_trial", 2, 2, [15, 7, 13], {"argentite": 6}),
    "C": ("mithril_crypt_trial", 3, 12, [19, 9, 19], {"argentite": 4, "mithril": 6}),
    "B": ("adamantite_vault_trial", 4, 25, [23, 11, 21], {"mithril": 6, "adamantite": 8}),
    "A": ("orichalcum_den_trial", 5, 45, [27, 15, 25], {"adamantite": 6, "orichalcum": 10}),
    "S": ("aetherium_vault_trial", 6, 70, [29, 13, 27], {"orichalcum": 8, "aetherium": 10}),
}
RANKED_GALLERY_ENTITIES = {
    "D": ("huntersgates:green_slime", "huntersgates:orc_warrior"),
    "C": ("sololeveling:skeleton_warrior", "sololeveling:skeleton_brute"),
    "B": ("sololeveling:mini_gem_golem", "sololeveling:gem_golem"),
    "A": ("huntersgates:orc_warrior", "huntersgates:young_dragon"),
    "S": ("sololeveling:demon_knight", "sololeveling:cerberus"),
}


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


def verify_ranked_spawn_fit(proof, rank, level):
    """Verify adapter spawn geometry at saved markers without claiming natural waves."""
    flags = ("native_adapter_spawn_fit", "encounters_unchanged", "spawned_entities_removed")
    counts = {"spawned_markers": 3, "normal_spawned": 2, "boss_spawned": 1}
    if (not isinstance(proof, dict) or any(proof.get(key) is not True for key in flags)
            or proof.get("natural_waves") is not False
            or any(type(proof.get(key)) is not int or proof[key] != value for key, value in counts.items())):
        raise ValueError("Missing or inconsistent ranked gallery spawn-fit evidence: " + rank)
    markers = proof.get("markers")
    if not isinstance(markers, list) or len(markers) != 3:
        raise ValueError("Ranked gallery spawn-fit requires three actual markers: " + rank)
    seen = set()
    roles = {"normal": 0, "boss": 0}
    normal, boss = RANKED_GALLERY_ENTITIES[rank]
    for marker in markers:
        if not isinstance(marker, dict):
            raise ValueError("Malformed ranked gallery spawn-fit marker: " + rank)
        identity = (marker.get("encounter"), marker.get("marker"))
        role = marker.get("role")
        dimensions = [marker.get(key) for key in ("width", "height", "depth")]
        if (any(not isinstance(value, str) or not value.strip() for value in identity)
                or identity in seen or not isinstance(role, str) or role not in roles
                or marker.get("entity") != (boss if role == "boss" else normal)
                or type(marker.get("applied_level")) is not int or marker["applied_level"] != level
                or marker.get("collision_free") is not True
                or any(type(value) not in (int, float) or not math.isfinite(value) or value <= 0
                       for value in dimensions)):
            raise ValueError("Invalid ranked gallery spawn-fit marker identity, level or geometry: " + rank)
        seen.add(identity)
        roles[role] += 1
        # These pinned entity overrides are larger than their registry dimensions.
        expected_body = {"B": (1.5, 4.5, 1.5), "S": (9.0, 10.5, 9.0)}.get(rank)
        if role == "boss" and expected_body is not None and any(
                not math.isclose(actual, expected, rel_tol=0, abs_tol=.01)
                for actual, expected in zip(dimensions, expected_body)):
            raise ValueError("Ranked gallery spawn-fit did not measure the initialized boss body: " + rank)
    if roles != {"normal": 2, "boss": 1}:
        raise ValueError("Ranked gallery spawn-fit requires two normal mobs and one boss: " + rank)


def verify_ranked_gallery_trials(result):
    """Require every generated rank; this probe does not exercise portal entry or live combat."""
    proof = result.get("phase6_native_ore_trial")
    if not isinstance(proof, dict) or proof.get("all_five_ranked_trials_generated") is not True:
        raise ValueError("Missing complete ranked gallery generation evidence.")
    trials = proof.get("ranked_trials")
    if not isinstance(trials, list) or len(trials) != len(RANKED_GALLERY_TRIALS):
        raise ValueError("Ranked gallery evidence must contain exactly five trials.")
    seen = set()
    for trial in trials:
        rank = trial.get("rank") if isinstance(trial, dict) else None
        if not isinstance(rank, str) or rank not in RANKED_GALLERY_TRIALS or rank in seen:
            raise ValueError("Ranked gallery evidence has a missing, duplicate, or unsupported rank.")
        seen.add(rank)
        dungeon, threat, level, size, metals = RANKED_GALLERY_TRIALS[rank]
        expected_ores = {"huntersgates:" + metal + "_ore": count for metal, count in metals.items()}
        counts = {"native_rank": threat, "effective_level": level, "encounters": 2, "spawn_markers": 3,
                  "automatic_ore_blocks": sum(metals.values()), "native_loot_types_checked": len(metals)}
        ores = trial.get("ore_counts")
        actual_size = trial.get("structure_size")
        if (trial.get("definition") != "huntersgates:" + dungeon
                or trial.get("dimension") != "sololeveling:dungeon_dimension_" + rank.lower()
                or trial.get("template") != "huntersgates:gates/" + dungeon.removesuffix("_trial")
                or not isinstance(actual_size, list) or actual_size != size
                or any(type(value) is not int for value in actual_size)
                or trial.get("native_generator") is not True or trial.get("no_refill") is not True
                or trial.get("cold_site_before_generation") is not True
                or trial.get("explicit_level_override") is not False
                or trial.get("actual_portal_entry") is not False
                or any(type(trial.get(key)) is not int or trial[key] != value for key, value in counts.items())
                or not isinstance(ores, dict) or ores != expected_ores
                or any(type(value) is not int for value in ores.values())):
            raise ValueError("Incomplete or inconsistent ranked gallery evidence: " + rank)
        verify_ranked_spawn_fit(trial.get("native_spawn_fit"), rank, level)


def verify_live_ore_trial(result):
    """Require the existing D trial's real mining, deaths, completion and return-portal proof."""
    proof = result.get("phase6_live_ore_trial")
    counts = {"live_native_waves": 2, "normal_deaths": 2, "boss_deaths": 1,
              "slime_materials": 2, "orc_materials": 1}
    flags = ("native_generator", "actual_player_block_break", "native_completed", "native_return_portal")
    if (not isinstance(proof, dict) or any(proof.get(key) is not True for key in flags)
            or proof.get("actual_portal_entry") is not False
            or any(type(proof.get(key)) is not int or proof[key] != value for key, value in counts.items())):
        raise ValueError("Missing or inconsistent live D ore-trial acquisition evidence.")


RANKED_LIVE_STAGES = ("begin", "native normal wave", "survival mining and normal deaths",
                      "native terminal boss", "completion and return portal")
RANKED_LIVE_MATERIALS = {
    "D": {"huntersgates:slime_residue": 2, "huntersgates:orc_war_sigil": 1},
    "C": {}, "B": {},
    "A": {"huntersgates:orc_war_sigil": 2, "huntersgates:young_dragon_scale": 1},
    "S": {},
}

def verify_ranked_live_trials(result):
    """Require native wave progression and actual mining; never infer portal admission."""
    rows = result.get("phase6_ranked_live_trials")
    if not isinstance(rows, list) or len(rows) != len(RANKED_GALLERY_TRIALS):
        raise ValueError("Ranked live acquisition must include all five trials.")
    seen = set()
    for row in rows:
        rank = row.get("rank") if isinstance(row, dict) else None
        if not isinstance(rank,str) or rank not in RANKED_GALLERY_TRIALS or rank in seen:
            raise ValueError("Ranked live acquisition contains an unsupported or duplicate rank.")
        seen.add(rank)
        dungeon, threat, level, size, metals = RANKED_GALLERY_TRIALS[rank]
        normal,boss = RANKED_GALLERY_ENTITIES[rank]
        expected_maps = {
            "raw_mined": {"huntersgates:raw_"+metal:1 for metal in metals},
            "remaining_ores": {"huntersgates:"+metal+"_ore":count-1 for metal,count in metals.items()},
            "species_materials": RANKED_LIVE_MATERIALS[rank],
        }
        if (row.get("definition") != "huntersgates:"+dungeon
                or row.get("dimension") != "sololeveling:dungeon_dimension_"+rank.lower()
                or row.get("normal_entity") != normal or row.get("boss_entity") != boss
                or row.get("actual_portal_entry") is not False
                or any(row.get(flag) is not True for flag in ("native_generator","actual_player_block_break",
                      "native_completed","native_return_portal","controlled_combat_damage"))
                or any(type(row.get(key)) is not int or row[key] != value for key,value in
                      {"effective_level":level,"live_native_waves":2,"normal_deaths":2,"boss_deaths":1}.items())):
            raise ValueError("Ranked live acquisition has incomplete or altered native behavior: "+rank)
        for key,expected in expected_maps.items():
            actual=row.get(key)
            if (not isinstance(actual,dict) or actual!=expected
                    or any(type(count) is not int for count in actual.values())):
                raise ValueError("Ranked live acquisition has incorrect finite material evidence: "+rank+"/"+key)

UPPER_EXPANSION_PILOTS = {
    "SS": (7, "slrdungeons:demon_kingdoms_deep"),
    "NATIONAL": (8, "slrdungeons:kamishs_ember"),
    "GOD": (9, "slrdungeons:the_absolute_being"),
}


def verify_expansion_layouts(result):
    """Require real gate/destination/planner evidence, not a placement claim."""
    rows = result.get("phase6_expansion_layouts")
    if not isinstance(rows, list) or len(rows) != len(UPPER_EXPANSION_PILOTS):
        raise ValueError("Expansion layout evidence must contain all three upper ranks.")
    observed, identities = set(), set()
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("Expansion layout record is missing.")
        rank = row.get("rank")
        if not isinstance(rank, str) or rank not in UPPER_EXPANSION_PILOTS or rank in observed:
            raise ValueError("Expansion layout rank is unknown or duplicated.")
        observed.add(rank)
        threat, dungeon = UPPER_EXPANSION_PILOTS[rank]
        if (row.get("dungeon") != dungeon or row.get("dimension") != "sololeveling:dungeon_dimension_s"
                or type(row.get("threat")) is not int or row["threat"] != threat
                or type(row.get("requested_seed")) is not int or row["requested_seed"] != 81273 + threat):
            raise ValueError("Expansion layout identity, dimension or seed mismatch: " + rank)
        identity = row.get("gate_uuid")
        if (not isinstance(identity, str) or not re.fullmatch(r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", identity)
                or identity in identities):
            raise ValueError("Expansion layout missing distinct real gate identity: " + rank)
        identities.add(identity)
        for field in ("native_gate_binding", "destination_loaded", "native_preview", "instances_unchanged",
                      "receipts_unchanged", "gate_removed"):
            if row.get(field) is not True:
                raise ValueError("Expansion layout missing required behavior: " + rank + "/" + field)
        for field in ("actual_portal_entry", "physical_ore_placement"):
            if row.get(field) is not False:
                raise ValueError("Expansion layout falsely claims untested behavior: " + rank + "/" + field)
        rooms, connections = row.get("room_count"), row.get("connection_count")
        if (type(rooms) is not int or not 1 <= rooms <= 512
                or type(connections) is not int or not 0 <= connections <= 1024):
            raise ValueError("Expansion layout counts out of bounds: " + rank)
        geometry = row.get("room_geometry")
        if not isinstance(geometry, list) or len(geometry) != rooms:
            raise ValueError("Expansion layout missing actual room geometry: " + rank)
        for room in geometry:
            if (not isinstance(room, dict) or not 1 <= len(room) <= 32
                    or any(not isinstance(k, str) or not re.fullmatch(r"[A-Za-z_$][A-Za-z0-9_$]{0,63}", k)
                           or not isinstance(v, str) or not 1 <= len(v) <= 240 for k, v in room.items())):
                raise ValueError("Expansion layout has invalid bounded room geometry: " + rank)

        samples = row.get("template_capacity_samples")
        quota = sum(UPPER_OUTCROP_QUOTAS[rank].values())
        if not isinstance(samples, list) or len(samples) != 4:
            raise ValueError("Expansion layout requires four bounded native capacity samples: " + rank)
        for index, sample in enumerate(samples):
            if not isinstance(sample, dict):
                raise ValueError("Expansion layout invalid native capacity sample: " + rank)
            counts = [sample.get(k) for k in ("seed", "rooms", "normal_rooms", "supported_rooms", "candidate_blocks", "quota")]
            if any(type(v) is not int for v in counts):
                raise ValueError("Expansion layout invalid capacity sample counts: " + rank)
            seed, nrooms, normal, supported, capacity, sampled_quota = counts
            if (seed != row["requested_seed"] + 1009 * index or not 1 <= supported <= normal <= nrooms <= 32
                    or (index == 0 and nrooms != rooms) or sampled_quota != quota
                    or not quota <= capacity <= supported * 8 * 4
                    or sample.get("sufficient") is not True or sample.get("live_placement") is not False):
                raise ValueError("Expansion layout capacity shortfall or invalid template-only evidence: " + rank)

        normal_rooms = {}
        for room in geometry:
            if room.get("role") == "normal":
                definition, template = room.get("definitionId"), room.get("structureId")
                if (not isinstance(definition, str) or not re.fullmatch(r"slrdungeons:[a-z0-9_./-]+", definition)
                        or not isinstance(template, str) or not re.fullmatch(r"slrdungeons:[a-z0-9_./-]+", template)
                        or (definition in normal_rooms and normal_rooms[definition] != template)):
                    raise ValueError("Expansion ore survey has inconsistent normal room identity.")
                normal_rooms[definition] = template
        survey = row.get("ore_face_survey")
        if not normal_rooms or not isinstance(survey, list) or len(survey) != len(normal_rooms) or len(survey) > 64:
            raise ValueError("Expansion ore survey must cover every distinct native normal room.")
        surveyed = set()
        for room in survey:
            if not isinstance(room, dict):
                raise ValueError("Expansion ore survey record missing.")
            definition = room.get("definition")
            if (not isinstance(definition, str) or definition not in normal_rooms or definition in surveyed
                    or room.get("template") != normal_rooms[definition] or room.get("placement_approved") is not False):
                raise ValueError("Expansion ore survey identity or authorization mismatch.")
            surveyed.add(definition)
            size, faces, count = room.get("size"), room.get("faces"), room.get("candidate_count")
            if (not isinstance(size, list) or len(size) != 3 or any(type(v) is not int or v < 1 for v in size)
                    or type(count) is not int or not 0 <= count <= 256
                    or not isinstance(faces, list) or len(faces) != count):
                raise ValueError("Expansion ore survey invalid bounded geometry.")
            status = room.get("status")
            if status != "surveyed":
                if status not in ("unsupported_volume", "unsupported_origin_or_size", "unsupported_socket",
                                  "unsupported_protection_count") or count != 0:
                    raise ValueError("Expansion ore survey unsupported room cannot approve candidates.")
                continue
            if (any(v > 128 for v in size) or size[0] * size[1] * size[2] > 262144
                    or type(room.get("palette_count")) is not int or not 1 <= room["palette_count"] <= 16
                    or type(room.get("protected_count")) is not int or not 0 <= room["protected_count"] <= 2048
                    or room.get("anchor") != [v // 2 for v in size]
                    or any(type(v) is not int for v in room["anchor"])):
                raise ValueError("Expansion ore survey invalid template limits.")
            directions = {"NORTH": (0, -1), "EAST": (1, 0), "SOUTH": (0, 1), "WEST": (-1, 0)}
            ore, supports = set(), set()
            for face in faces:
                if not isinstance(face, dict) or not isinstance(face.get("facing"), str) or face["facing"] not in directions:
                    raise ValueError("Expansion ore survey invalid face direction.")
                pos = face.get("pos")
                if (not isinstance(pos, list) or len(pos) != 3 or any(type(v) is not int for v in pos)
                        or any(not 0 < p < n - 1 or abs(p - a) > 32 for p, n, a in zip(pos, size, room["anchor"]))):
                    raise ValueError("Expansion ore survey face outside bounded room interior.")
                x, y, z = pos
                dx, dz = directions[face["facing"]]
                required = {(x-dx,y,z-dz), (x+dx,y,z+dz), (x+dx,y+1,z+dz), (x+dx,y-1,z+dz)}
                if tuple(pos) in ore or any(any(not 0 <= p < n for p,n in zip(q,size)) for q in required):
                    raise ValueError("Expansion ore survey duplicate face or out-of-bounds support.")
                ore.add(tuple(pos)); supports.update(required)
            if ore & supports:
                raise ValueError("Expansion ore survey proposes mining a required support.")


UPPER_OUTCROP_QUOTAS = {
    "SS": {"aetherium":10,"abyssium":12},
    "NATIONAL": {"abyssium":12,"astralite":14},
    "GOD": {"astralite":12,"voidsteel":6,"primordium":2},
}


def verify_upper_outcrops(result):
    """Actual native entry and finite survival mining, not return/rejoin."""
    rows = result.get("phase6_upper_outcrops")
    if not isinstance(rows, list) or len(rows) != 3:
        raise ValueError("Upper outcrop evidence must include all three ranks.")
    ranks, gates, instances = set(), set(), set()
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("Upper outcrop record missing.")
        rank = row.get("rank")
        if not isinstance(rank, str) or rank not in UPPER_OUTCROP_QUOTAS or rank in ranks:
            raise ValueError("Upper outcrop rank missing or repeated.")
        ranks.add(rank)
        threat, dungeon = UPPER_EXPANSION_PILOTS[rank]
        quota = UPPER_OUTCROP_QUOTAS[rank]
        if (row.get("dungeon") != dungeon or row.get("dimension") != "sololeveling:dungeon_dimension_s"
                or type(row.get("native_threat")) is not int or row["native_threat"] != threat
                or type(row.get("automatic_blocks")) is not int or row["automatic_blocks"] != sum(quota.values())):
            raise ValueError("Upper outcrop identity or quota mismatch: "+rank)
        for key, seen in (("gate_uuid",gates),("instance_uuid",instances)):
            value=row.get(key)
            if not isinstance(value,str) or not re.fullmatch(r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}",value) or value in seen:
                raise ValueError("Upper outcrop native identity invalid: "+rank)
            seen.add(value)
        if gates & instances:
            raise ValueError("Upper outcrop gate and instance identities conflated.")
        for field in ("native_entry","society_solo_confirmed","physical_outcrops","one_receipt","native_completion_unchanged","survival_break","native_binding_cleared","society_raid_finished"):
            if row.get(field) is not True:
                raise ValueError("Upper outcrop missing behavior: "+rank+"/"+field)
        for field in ("actual_return_portal","save_rejoin"):
            if row.get(field) is not False:
                raise ValueError("Upper outcrop claims untested behavior: "+rank+"/"+field)
        expected={
            "ore_counts":{"huntersgates:"+m+"_ore":n for m,n in quota.items()},
            "raw_mined":{"huntersgates:raw_"+m:1 for m in quota},
            "remaining_ores":{"huntersgates:"+m+"_ore":n-1 for m,n in quota.items()},
        }
        for field,wanted in expected.items():
            actual=row.get(field)
            if not isinstance(actual,dict) or actual!=wanted or any(type(n) is not int for n in actual.values()):
                raise ValueError("Upper outcrop exact material mismatch: "+rank+"/"+field)
        for step in ("begin gate entry","native Society prompt","native Solo confirmation","automatic outcrops and survival extraction","Society raid cleanup"):
            if "upper native "+rank+" "+step not in result.get("checks",[]):
                raise ValueError("Upper outcrop missing execution step: "+rank+"/"+step)


def verify_upper_generated_ores(result):
    """Independent physical generation/replay proof, never a substitute for automatic entry."""
    rows = result.get("phase6_upper_generated_ores")
    if not isinstance(rows, list) or len(rows) != 3:
        raise ValueError("Upper generated ore evidence missing complete rank coverage.")
    ranks, gates, instances = set(), set(), set()
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("Upper generated ore evidence record missing.")
        rank = row.get("rank")
        if not isinstance(rank, str) or rank not in UPPER_OUTCROP_QUOTAS or rank in ranks:
            raise ValueError("Upper generated ore rank missing or repeated.")
        ranks.add(rank)
        if row.get("dungeon") != UPPER_EXPANSION_PILOTS[rank][1] or row.get("dimension") != "sololeveling:dungeon_dimension_s":
            raise ValueError("Upper generated ore native identity mismatch.")
        for field,seen in (("gate_uuid",gates),("instance_uuid",instances)):
            value=row.get(field)
            if not isinstance(value,str) or not re.fullmatch(r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}",value) or value in seen:
                raise ValueError("Upper generated ore duplicate or invalid native UUID.")
            seen.add(value)
        if gates & instances:
            raise ValueError("Upper generated ore identities conflated.")
        for field in ("native_generator","explicit_observer","one_receipt","no_refill"):
            if row.get(field) is not True:
                raise ValueError("Upper generated ore missing observed behavior: "+field)
        for field in ("automatic_gate_entry","actual_survival_break"):
            if row.get(field) is not False:
                raise ValueError("Upper generated ore claims behavior outside direct fixture: "+field)
        quota=UPPER_OUTCROP_QUOTAS[rank]
        for field,expected in (("ore_counts",{"huntersgates:"+m+"_ore":n for m,n in quota.items()}),
                               ("remaining_ores",{"huntersgates:"+m+"_ore":n-1 for m,n in quota.items()})):
            actual=row.get(field)
            if not isinstance(actual,dict) or actual!=expected or any(type(n) is not int for n in actual.values()):
                raise ValueError("Upper generated ore exact quota mismatch: "+rank+"/"+field)
        if type(row.get("native_loot_types_checked")) is not int or row["native_loot_types_checked"]!=len(quota):
            raise ValueError("Upper generated ore native loot checks missing.")
    if "native upper generation and explicit finite outcrop allocator replay" not in result.get("checks",[]):
        raise ValueError("Upper generated ore execution step missing.")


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


def verify_native_qualification_denials(catalog, result):
    """Only exact unavailable native prerequisites may substitute a visible denial for a cast."""
    denied=result.get('family_native_qualification_denied',{})
    abilities={ability['id']:ability for ability in catalog['abilities']}
    if not isinstance(denied,dict):raise ValueError('Invalid native qualification denial receipt.')
    require_legacy_mode_denials(abilities,denied)
    for key,receipt in denied.items():
        if key not in NATIVE_ADMISSION_DENIALS or key not in abilities or abilities[key].get('family')!='sans' or not isinstance(receipt,dict):
            raise ValueError('Unsupported native qualification denial: '+str(key))
        name='probe_'+key+'_native_gate';reason=NATIVE_ADMISSION_DENIALS[key]
        if (receipt.get('reason')!=reason or receipt.get('native_dispatch_recognized') is not True
                or type(receipt.get('committed_casts')) is not int or receipt['committed_casts']!=0
                or receipt.get('cooldown_started') is not False or receipt.get('native_qualification_available') is not False
                or receipt.get('native_state_preserved') is not True or receipt.get('screen_capture')!=name):
            raise ValueError('Native denial lacks an actual unchanged, rejected admission: '+key)
        if key in NATIVE_ADOPTED_MODE_DENIALS and (type(receipt.get('world_sans_ranged_version')) is not int
                or receipt['world_sans_ranged_version']!=0 or receipt.get('automatic_learning_available') is not False
                or receipt.get('no_effects') is not True):
            raise ValueError('Adopted-only utilities require the actual legacy mode, learning refusal and no-effect observation: '+key)
        before=receipt.get('mana_before');after=receipt.get('mana_after')
        if any(type(value) not in (int,float) or not math.isfinite(value) or value<=0 for value in (before,after)) or before!=after:
            raise ValueError('Denied native admission changed mana: '+key)
        capture=result.get('screenshots',{}).get(name,{});screen=capture.get('family_screen',{})
        if (capture.get('source_ability')!=key or type(capture.get('render_frame')) is not int or capture['render_frame']<1
                or screen.get('ability')!=key or screen.get('reason')!=reason
                or screen.get('native_qualification_available') is not False
                or type(screen.get('committed_casts')) is not int or screen['committed_casts']!=0
                or type(screen.get('drawn_frames')) is not int or screen['drawn_frames']<2):
            raise ValueError('Unavailable native gate lacks its actual rendered denial screen: '+key)
        if key in result.get('family_native_casts',[]) or key in result.get('family_render_audit',{}) or key in result.get('family_gameplay',{}):
            raise ValueError('A denied native root cannot also claim successful gameplay or attack rendering: '+key)
    return set(denied)


NEW_TRANSCENDENT_FIXTURE_ROOTS = {'sans_causality_lock', 'sans_gaster_constellation'}


def verify_qualification_fixtures(catalog, result):
    """Render tests may load explicit earned-state fixtures, never claim a progression playthrough or native future entitlement."""
    required = (NEW_TRANSCENDENT_FIXTURE_ROOTS | set(MONARCH_QUALIFICATION_ROOTS)) & {ability['id'] for ability in catalog['abilities']}
    fixtures = result.get('family_qualification_fixtures', {})
    if type(fixtures) is not dict or set(fixtures) != required:
        raise ValueError('Qualified rendering requires the exact declared client-only earned-state fixtures.')
    verify_monarch_qualification_fixtures(catalog, {key: value for key, value in fixtures.items()
                                                 if key in MONARCH_QUALIFICATION_ROOTS})
    expected = {'setup': 'synthetic_earned_state', 'progression_playthrough': False,
                'new_transcendent_qualified': True, 'master_certificates': 6,
                'transcendence_trial_certified': True, 'true_authority_qualified': False,
                'god_qualified': False, 'native_state_preserved': True}
    for key, receipt in fixtures.items():
        if key in MONARCH_QUALIFICATION_ROOTS:
            continue
        if type(receipt) is not dict or set(receipt) != set(expected) or any(
                type(receipt[field]) is not type(value) or receipt[field] != value for field, value in expected.items()):
            raise ValueError('Client newT setup must preserve native state and distinguish rendering from earning progression: ' + key)


def verify_monarch_manifestation_frames(catalog,result):
    for ability in catalog['abilities']:
        for step in ability['operators']:
            mode=step.get('mode','')
            if step['type']!='transformation' or not mode.startswith('monarch_'):continue
            key=ability['id'];name=('npc_family_' if key in NPC_ONLY_CAPABILITIES else 'family_')+key
            frame=result.get('screenshots',{}).get(name,{})
            if (frame.get('monarch_form_mode')!=mode or frame.get('monarch_form_in_frame') is not True
                    or ability['family']+':form_'+mode not in result.get('family_render_audit',{}).get(key,[])):
                raise ValueError('Monarch manifestation requires its exact synchronized form geometry in the captured frame: '+key)


def verify_monarch_field_outcomes(catalog,result):
    ids={ability['id'] for ability in catalog['abilities']}
    for key in ids & {'monarch_plague_domain','monarch_creation_workshop'}:
        receipt=result.get('family_gameplay',{}).get(key,{})
        if type(receipt) is not dict:raise ValueError('Missing actual Monarch field outcome: '+key)
        if key=='monarch_plague_domain':
            start=receipt.get('target_health_before');finish=receipt.get('target_health_after')
            if (receipt.get('poison_susceptible_target')!='minecraft:pillager' or receipt.get('actual_poison_infection') is not True
                    or any(type(value) not in (int,float) or not math.isfinite(value) for value in (start,finish))
                    or not 0<=finish<start):
                raise ValueError('Plague rendering requires actual infection of a susceptible native hostile.')
        elif (receipt.get('original_worn_item_repaired') is not True
                or type(receipt.get('item_damage_before')) is not int or receipt['item_damage_before']!=100
                or type(receipt.get('item_damage_after')) is not int or not 0<=receipt['item_damage_after']<100):
            raise ValueError('Creation workshop rendering requires actual finite repair of its original worn item.')


def verify_npc_monarch_gallery(catalog, result):
    """A separate actual saved NPC cast and its actor-matched frame satisfy the Shadow adapter audience."""
    required=verify_npc_only_capabilities(catalog,result.get('npc_only_capabilities',{}))
    casts=result.get('family_npc_native_casts',[])
    gameplay=result.get('family_npc_gameplay',{})
    fixtures=result.get('family_npc_qualification_fixtures',{})
    if (type(casts) is not list or set(casts)!=required or len(casts)!=len(required)
            or type(gameplay) is not dict or set(gameplay)!=required
            or type(fixtures) is not dict or set(fixtures)!=required):
        raise ValueError('NPC-only Shadow rendering requires every exact positive native NPC case.')
    if (required & set(result.get('family_native_casts',[]))
            or required & set(result.get('family_gameplay',{}))
            or required & set(result.get('family_qualification_fixtures',{}))
            or required & set(result.get('family_native_qualification_denied',{}))):
        raise ValueError('NPC-only Shadow adapters cannot be represented as player gameplay or denial evidence.')
    for key in required:
        qualification=fixtures[key]
        expected={'setup':'synthetic_earned_state','progression_playthrough':False,'monarch_id':'shadow',
                  'native_career_observed':True,'native_unique_claim':True,'restores_original_policy':True,
                  'eligible_hostile_defeat_recorded':True}
        if (type(qualification) is not dict or set(qualification)!=set(expected)|{'saved_retainer_count'}
                or any(type(qualification[field]) is not type(value) or qualification[field]!=value for field,value in expected.items())
                or type(qualification.get('saved_retainer_count')) is not int or not 1<=qualification['saved_retainer_count']<=6):
            raise ValueError('Shadow NPC qualification must prove its real career, hostile defeat and unique native claim: '+key)
        receipt=gameplay[key]
        if type(receipt) is not dict:
            raise ValueError('Malformed native NPC Monarch gameplay receipt: '+key)
        for field,value in {'actor_scope':'npc_only','native_cast_path':'paid_native_npc_adapter',
                            'native_monarch_id':'shadow','native_unique_claim':True,'native_cooldown_committed':True,
                            'fixture_profile_and_claim_removed':True}.items():
            if type(receipt.get(field)) is not type(value) or receipt[field]!=value:
                raise ValueError('NPC Monarch gameplay lost its original actor/payment/cleanup boundary: '+key)
        try:
            actor=UUID(receipt.get('caster_entity_uuid',''));owner=UUID(receipt.get('native_hunter_uuid',''))
        except (ValueError,TypeError,AttributeError) as error:
            raise ValueError('NPC Monarch receipt lacks real native actor/character identities: '+key) from error
        if not actor.int or not owner.int or actor==owner:
            raise ValueError('NPC body and canonical saved character identities must remain distinct: '+key)
        before=receipt.get('native_fatigue_before');after=receipt.get('native_fatigue_after')
        if (type(before) is not int or type(after) is not int or not 0<=before<after
                or type(receipt.get('native_skill_uses')) is not int or receipt['native_skill_uses']!=1):
            raise ValueError('NPC Monarch rendering requires one paid native fatigue/cooldown cast: '+key)
        frame=result.get('screenshots',{}).get('npc_family_'+key,{})
        if (frame.get('actor_scope')!='npc_only' or frame.get('source_ability')!=key
                or frame.get('caster_entity_uuid')!=str(actor) or frame.get('native_actor_visible') is not True
                or type(frame.get('world_frame')) is not int or frame['world_frame']<1
                or type(frame.get('render_frame')) is not int or frame['render_frame']<1
                or not result.get('family_render_audit',{}).get(key)):
            raise ValueError('NPC Monarch capture must show the same real paid caster and source effect: '+key)
        if key=='monarch_shadow_retinue':
            prior=receipt.get('target_health_before');current=receipt.get('target_health_after')
            bodies=receipt.get('deployed_body_types');visible=frame.get('visible_retainer_types')
            if (receipt.get('functional_outcome')!='saved_retainer_deployed_and_damaged_hostile'
                    or type(receipt.get('deployed_body_count')) is not int or not 1<=receipt['deployed_body_count']<=3
                    or type(bodies) is not list or not bodies or len(bodies)!=len(set(bodies))
                    or not set(bodies)<={'minecraft:skeleton','minecraft:phantom','minecraft:wolf','minecraft:polar_bear'}
                    or type(visible) is not list or not visible or not set(visible)<=set(bodies)
                    or any(type(value) not in (int,float) or not math.isfinite(value) for value in (prior,current))
                    or not 0<=current<prior):
                raise ValueError('Shadow retinue needs a real earned body, hostile damage and its visible native model: '+key)
        elif receipt.get('functional_outcome')!='paid_manifestation_attributes_changed':
            raise ValueError('Shadow manifestation must change actual native NPC attributes: '+key)
        ability=next(a for a in catalog['abilities'] if a['id']==key)
        for step in ability['operators']:
            if step['type']=='transformation' and 'scale' in step:
                actual=frame.get('client_actor_scale');baseline=receipt.get('base_scale')
                if (any(type(value) not in (int,float) or not math.isfinite(value) or value<=0 for value in (actual,baseline))
                        or abs(actual-baseline*step['scale'])>.01):
                    raise ValueError('NPC Monarch transformation requires its own synchronized body scale: '+key)
    return required


def verify_capture_diagnostics(result, screenshots):
    """Check the fixed-size diagnostic counters without replacing render gates."""
    diagnostics = result.get("capture_diagnostics")
    if type(diagnostics) is not dict or not 0 < len(diagnostics) <= 1024:
        raise ValueError("Capture diagnostics must use the bounded 1024-capture map.")
    known_fields = {"construct_kind", "source_ability", "frames_considered", "frame_limit", "saturated", "captured",
                    "first_rejection_counts", "last_rejection", "minimum_construct_age", "max_construct_age",
                    "max_source_client_age", "max_source_server_age", "max_visible_source_client_age",
                    "source_draw_frames", "source_visible_frames"}
    ages = ("max_construct_age", "max_source_client_age", "max_source_server_age", "max_visible_source_client_age")
    ability_ids = {ability["id"] for ability in CATALOG["abilities"]}
    for name, record in diagnostics.items():
        if (type(name) is not str or not re.fullmatch(r"[a-z0-9_]{1,128}", name)
                or type(record) is not dict or set(record) - known_fields
                or type(record.get("construct_kind")) is not int or not -4 <= record["construct_kind"] <= 4
                or record.get("source_ability") is not None and (type(record["source_ability"]) is not str or record["source_ability"] not in ability_ids)
                or type(record.get("frames_considered")) is not int or not 0 <= record["frames_considered"] <= 20_000
                or type(record.get("frame_limit")) is not int or record["frame_limit"] != 20_000
                or type(record.get("saturated")) is not bool or type(record.get("captured")) is not bool
                or record["saturated"] and record["frames_considered"] != 20_000
                or type(record.get("minimum_construct_age")) is not int or not 0 <= record["minimum_construct_age"] <= 20_000
                or any(type(record.get(field)) is not int or not -1 <= record[field] <= 20_000 for field in ages)):
            raise ValueError("Capture diagnostics contain invalid or unbounded measurements: " + str(name))
        frames = record["frames_considered"]
        counts = record.get("first_rejection_counts")
        source = record.get("source_ability")
        # Beam charge/firing follows synchronized server age; projectile capture
        # still follows client age. Neither clock is ordered against the other.
        # The legacy Gaster Blaster is excluded from the expanded gallery, but
        # directional captures use its same synchronized beam age (visualAge).
        kind = record["construct_kind"]
        server_age = (source == "gaster_blaster" and kind == 2
                      or source in BEAMS and kind == (2 if GALLERY[source]["family"] == "sans" else 4))
        if (type(counts) is not dict or not set(counts).issubset(CAPTURE_BLOCKERS)
                or any(type(value) is not int or not 1 <= value <= frames for value in counts.values())
                or sum(counts.values()) > frames
                or (record.get("last_rejection") not in counts if counts else record.get("last_rejection") is not None)
                or any(type(record.get(field)) is not int or not 0 <= record[field] <= frames
                       for field in ("source_draw_frames", "source_visible_frames"))
                or record["max_visible_source_client_age"] > record["max_source_client_age"]
                or not server_age and record["max_visible_source_client_age"] > record["max_construct_age"]
                or server_age and record["max_source_server_age"] >= 0 and record["max_construct_age"] > record["max_source_server_age"]
                or (record["source_visible_frames"] > 0) != (record["max_visible_source_client_age"] >= 0)):
            raise ValueError("Capture diagnostic counters contradict their bounded frame observations: " + name)
        if record["captured"] and (frames < 1 or name not in screenshots
                or screenshots[name].get("construct_kind") != record["construct_kind"]
                or not record["saturated"] and sum(counts.values()) != frames - 1):
            raise ValueError("Captured diagnostic must match its PNG and completed frame accounting: " + name)
    return diagnostics


def verify_projectile_gallery(result, screenshots, diagnostics):
    """Require the real target impact in addition to the existing cast/render proof."""
    checks = result.get("checks", [])
    if type(checks) is not list or any(type(check) is not str for check in checks):
        raise ValueError("Projectile impact proof requires completed ordered behavior checks.")
    target_ids = set()
    for key in sorted(PROJECTILES):
        gameplay = result.get("family_gameplay", {}).get(key, {})
        raw_id = gameplay.get("projectile_target_uuid")
        try:
            identity = UUID(raw_id) if type(raw_id) is str else None
        except (ValueError, TypeError, AttributeError) as error:
            raise ValueError("Projectile target identity must be an actual canonical UUID: " + key) from error
        if identity is None or identity.int == 0 or str(identity) != raw_id or raw_id in target_ids:
            raise ValueError("Projectile target identity is missing, invalid or reused: " + key)
        target_ids.add(raw_id)
        before, after = (gameplay.get(field) for field in ("target_health_before", "target_health_after"))
        if (any(type(value) not in (int, float) or not math.isfinite(value) for value in (before, after))
                or not 0 <= after < before or gameplay.get("target_damaged") is not True):
            raise ValueError("Projectile gallery lacks finite actual target-health loss: " + key)
        distance = gameplay.get("projectile_target_distance")
        if type(distance) not in (int, float) or not math.isfinite(distance) or distance != 16:
            raise ValueError("Projectile impact must use its real 16-block fixture target: " + key)
        required = [prefix + key for prefix in ("gallery native cast ", "gallery real render ",
                                                "gallery real projectile damages target ")]
        if any(checks.count(check) != 1 for check in required):
            raise ValueError("Projectile impact proof lacks a unique completed cast/render/damage check: " + key)
        positions = [checks.index(check) for check in required]
        if positions != sorted(positions):
            raise ValueError("Projectile impact checks do not follow the actual cast/render/damage sequence: " + key)
        name = "family_" + key
        capture, record = screenshots[name], diagnostics.get(name, {})
        kind = 0 if GALLERY[key]["family"] == "sans" else 3
        age, frame = capture.get("construct_age"), capture.get("world_frame")
        if (type(capture.get("construct_kind")) is not int or capture["construct_kind"] != kind
                or type(age) is not int or not 2 <= age <= 20_000
                or type(frame) is not int or not 0 < frame <= result["world_frames"]
                or record.get("captured") is not True or record.get("source_ability") != key
                or record.get("construct_kind") != kind or record.get("minimum_construct_age") != 2
                or record.get("max_construct_age", -1) < age
                or record.get("max_visible_source_client_age", -1) < 2
                or record.get("max_source_server_age", -1) < 0
                or record.get("source_draw_frames", 0) < 1 or record.get("source_visible_frames", 0) < 1):
            raise ValueError("Projectile capture lacks its matching live source, renderer or age evidence: " + key)


def verify_curios_artifacts(result):
    """Require evidence from the actual pinned equipped accessory inventory."""
    proof=result.get("phase6_curios_artifacts")
    if not isinstance(proof,dict) or proof.get("version")!="9.5.1+1.21.1":
        raise ValueError("Curios artifact proof requires the actual locked release.")
    for field,want in (("ring_slots",2),("necklace_slots",1),("ring_charges_after",5),
                       ("second_ring_charges_after",6),("pendant_charges_after",7),
                       ("regeneration_cooldown_ticks",1800),("guardian_cooldown_ticks",900),
                       ("aegis_cooldown_ticks",3600),("back_slots",1),("cloak_charges_after",3),("cloak_cooldown_ticks",1800),
                       ("catalog_slot_validated_count",55),("catalog_charges_after",7),("catalog_cooldown_ticks",900)):
        if type(proof.get(field)) is not int or proof[field]!=want:
            raise ValueError("Curios artifact incorrect finite inventory or cooldown: "+field)
    for field in ("native_slot_validation","authenticated_player_command","unequipped_denied",
                  "equipped_copy_denied","hand_copy_denied","main_hand_preserved",
                  "aegis_equipped_activation","aegis_token_rotated","aegis_stale_copy_denied",
                  "aegis_duplicate_mint_denied","aegis_unequipped_denied","aegis_world_cooldown_denied",
                  "aegis_frame_only_denied","aegis_core_consumed","aegis_discovery_fixture",
                  "cloak_equipped_activation","cloak_slot_validation","cloak_hand_copy_denied","cloak_unequipped_denied", "mana_heart_equipped_activation", "mana_heart_slot_validation",
                     "mana_heart_full_denied", "mana_heart_unequipped_denied", "mana_heart_hand_copy_denied",
                  "catalog_equipped_activation","catalog_unequipped_denied","catalog_variant_cooldown_denied"):
        if proof.get(field) is not True:
            raise ValueError("Curios artifact missing native behavior: "+field)
    for key,value in (("mana_heart_charges_after",4),("mana_heart_cooldown_ticks",2400)):
        if type(proof.get(key)) is not int or proof.get(key) != value:
            raise ValueError("Curios artifact Mana Heart native charge/cooldown evidence mismatch: "+key)
    if proof.get("actual_reconnect") is not False or proof.get("aegis_live_discovery") is not False:
        raise ValueError("Curios artifact proof cannot claim untested reconnect or live discovery.")
    if "actual Curios equipped artifact activation and shared cooldown" not in result.get("checks",[]):
        raise ValueError("Curios artifact missing mandatory integrated execution step.")


def verify_incident_operations(response, screenshots, checks):
    """Require actual owner packet, native consumption and matching live-screen evidence."""
    flags = ("dispatch_review_dismissed", "owner_dispatch_packet", "native_request_consumed", "response_scene_isolated",
             "owner_recall_packet", "withdrawal_held_for_debrief",
             "picker_positive_native_projection", "picker_review_dismissed",
             "scheduler_owned_incident", "native_debrief_released",
             "picker_controlled_primary", "picker_background_restored")
    assigned, physical = (response.get(key) for key in ("additional_hunters", "physical_responders"))
    outcome = response.get("dispatch_outcome")
    withdrawn = response.get("withdrawn_hunters")
    roster, power, required_power, candidates = (response.get(key) for key in
        ("picker_initial_roster", "picker_initial_power", "picker_required_power", "picker_native_candidate_count"))
    if (any(response.get(flag) is not True for flag in flags)
            or any(type(value) is not int for value in (roster, power, required_power, candidates))
            or not 1 <= roster < 24 or not 0 < power < required_power or not 2 <= candidates <= 12
            or not OPERATIONS_CHECKS.issubset(checks)
            or type(assigned) is not int or not 0 <= assigned <= 24
            or type(physical) is not int or not 1 <= physical <= 32
            or type(withdrawn) is not int or not 1 <= withdrawn <= 32
            or outcome not in ("DISPATCHED", "NO_ADDITIONAL_TEAM")
            or (assigned > 0) != (outcome == "DISPATCHED")):
        raise ValueError("Missing authenticated emergency dispatch and actual native response evidence.")
    ticks = []
    for name, (details, confirming) in OPERATIONS_PAGES.items():
        frame = screenshots.get(name, {})
        samples, tracked, on_map, tick = (frame.get(key) for key in ("terrain_samples", "physical_responders", "on_map_responders", "sampled_tick"))
        if (frame.get("screen") != "huntersgates_incident_live_operations"
                or frame.get("construct_kind") != -2 or frame.get("details") is not details
                or frame.get("confirming_dispatch") is not confirming
                or frame.get("confirming_recall") is not (name == "society_command_recall_review")
                or type(samples) is not int or not 1 <= samples <= 121
                or type(tracked) is not int or not 0 <= tracked <= 32
                or type(on_map) is not int or not 0 <= on_map <= tracked
                or type(tick) is not int or tick < 0):
            raise ValueError("Missing actual emergency operations framebuffer evidence: " + name)
        expected_feedback = ("NONE" if name in {"society_command_live_terrain",
            "society_command_hunter_picker", "society_command_hunter_picker_review",
            "society_command_dispatch_review"} else "ACCEPTED")
        if frame.get("command_feedback") != expected_feedback:
            raise ValueError("Emergency command acknowledgement evidence is missing or contradictory: " + name)
        picker = name in {"society_command_hunter_picker", "society_command_hunter_picker_review"}
        count = frame.get("picker_candidates")
        selected, available = frame.get("picker_selected"), frame.get("picker_request_available")
        if (frame.get("hunter_picker") is not picker
                or type(count) is not int or not 0 <= count <= 12
                or type(selected) is not bool or type(available) is not bool
                or not picker and (count != 0 or selected or available)
                or selected and count == 0 or available and not selected
                or picker and (count < 2 or not selected or frame.get("dispatch_status") != "READY")):
            raise ValueError("Emergency Hunter picker evidence contradicts its native candidate selection: " + name)
        visible, first, selected_index, page, pages = (frame.get(key) for key in
            ("picker_visible_rows", "picker_first_index", "picker_selected_index", "picker_page", "picker_pages"))
        if (any(type(value) is not int for value in (visible, first, selected_index, page, pages))
                or picker and not (1 <= pages <= 12 and 0 <= page < pages and 0 <= visible <= 8
                    and 0 <= first <= count and first + visible <= count
                    and visible >= 2 and first <= selected_index < first + visible
                    and selected == (selected_index >= 0))
                or not picker and (visible, first, selected_index, page, pages) != (0, 0, -1, 0, 0)):
            raise ValueError("Emergency Hunter roster pagination evidence is invalid: " + name)
        ticks.append(tick)
    receipt = screenshots["society_command_dispatch_receipt"]
    if (screenshots["society_command_dispatch_review"].get("dispatch_status") != "READY"
            or receipt.get("dispatch_status") != outcome
            or receipt.get("on_map_responders", 0) < 1
            or type(receipt.get("assigned_hunters")) is not int or receipt["assigned_hunters"] != assigned
            or ticks != sorted(ticks)):
        raise ValueError("Emergency dispatch receipt contradicts the native command or sample chronology.")
    recall = screenshots["society_command_recall_receipt"]
    if (recall.get("dispatch_status") != "WITHDRAWN"
            or type(recall.get("withdrawn_hunters")) is not int or recall["withdrawn_hunters"] != withdrawn):
        raise ValueError("Emergency recall receipt contradicts the actual native withdrawal.")


def verify_native_combat_interface(screenshots, checks):
    required = {"native modern vitals and first skill page actually render",
                "native modern vitals and second skill page actually render",
                "actual native equipped abilities menu and scoped font",
                "switch actual native equipped menu to second page",
                "native equipped menu retains second page and font",
                "opening native skill pages preserves actual equipment and combat mode",
                "restore original native custom HUD preference",
                "restore original native legacy HUD preference"}
    if not required.issubset(checks):
        raise ValueError("Missing native combat interface interaction evidence.")
    for name, page in NATIVE_COMBAT_FRAMES.items():
        frame = screenshots.get(name, {})
        values = frame.get("native_hud_values", {})
        badges = frame.get("native_skill_badges", {})
        expected_slot, expected_skill = ("1", "huntersgates:bone_barrage") if page == 1 else ("16", "huntersgates:gaster_blaster")
        if CATALOG.get('character_system')==CLASS_MODEL:
            expected_slot,expected_skill=('1','huntersgates:reinforcement_1') if page==1 else ('16','huntersgates:super_strength_2')
        if (not isinstance(badges, dict) or not 1 <= len(badges) <= 8
                or badges.get(expected_slot) != expected_skill
                or any(key not in {str(i) for i in range((page-1)*8+1,page*8+1)}
                       or not isinstance(skill,str) or not skill.startswith("huntersgates:") for key, skill in badges.items())):
            raise ValueError("Invalid actual native combat interface skill badges: " + name)
        if (frame.get("construct_kind") != -1 or frame.get("native_scoped_font") is not True
                or frame.get("native_state_matches") is not True
                or type(frame.get("native_skill_page")) is not int or frame["native_skill_page"] != page
                or type(frame.get("native_skill_strips")) is not int or frame["native_skill_strips"] != 1
                or type(frame.get("native_vital_bars")) is not int or frame["native_vital_bars"] != 2
                or not isinstance(values, dict)
                or any(type(values.get(key)) not in (int, float) or not math.isfinite(values[key])
                       or values[key] < 0 for key in ("hp", "max_hp", "mp", "max_mp"))
                or values["max_hp"] <= 0 or values["max_mp"] <= 0):
            raise ValueError("Invalid actual native combat interface HUD evidence: " + name)
    for name, page in NATIVE_EQUIPPED_FRAMES.items():
        frame = screenshots.get(name, {})
        if (frame.get("construct_kind") != -2 or frame.get("screen") != "sololeveling_equipped_abilities"
                or frame.get("native_scoped_font") is not True or frame.get("native_menu_instance") is not True
                or type(frame.get("native_skill_page")) is not int or frame["native_skill_page"] != page):
            raise ValueError("Invalid native combat interface equipped menu evidence: " + name)


def verify_monster_intelligence(record, screenshots, checks, world_frames):
    """Bind paid combat, delayed movement, actual outcomes and the same rendered bodies."""
    if type(record) is not dict or any(record.get(key) is not True for key in (
            "ordinary_ai", "native_tick_owner", "world_settings_unchanged", "native_cooldown",
            "can_see_caster_at_cast", "reaction_pending", "native_attributes_unchanged",
            "outcome_verified", "cleanup_complete", "screenshot_captured",
            "fixture_mana_restored", "fixture_regeneration_restored")):
        raise ValueError("Monster intelligence lacks its actual native combat and cleanup proof.")
    if record.get("ability") != "gaster_blaster" or record.get("observer_type") != "minecraft:cave_spider":
        raise ValueError("Monster intelligence must exercise the reviewed real paid encounter.")
    identities = []
    for key in ("caster_uuid", "observer_uuid", "construct_uuid"):
        raw = record.get(key)
        try:
            identity = UUID(raw) if type(raw) is str else None
        except (ValueError, TypeError, AttributeError) as error:
            raise ValueError("Monster intelligence has an invalid native identity.") from error
        if identity is None or identity.int == 0 or str(identity) != raw:
            raise ValueError("Monster intelligence requires canonical native identities.")
        identities.append(raw)
    if len(set(identities)) != 3:
        raise ValueError("Monster intelligence caster, creature and attack must be distinct bodies.")
    sources = {record["caster_uuid"], record["construct_uuid"]}
    outcome_sources = record.get("outcome_opponent_uuids")
    if (type(record.get("cue_opponent_uuid")) is not str or record["cue_opponent_uuid"] not in sources
            or type(record.get("caster_identified_from_cue")) is not bool
            or record["caster_identified_from_cue"] != (record["cue_opponent_uuid"] == record["caster_uuid"])
            or type(outcome_sources) is not list or len(outcome_sources) != 1
            or type(outcome_sources[0]) is not str or outcome_sources[0] not in sources):
        raise ValueError("Monster intelligence must bind the actual seen hazard and resolved outcome to this caster or exact construct.")

    def number(key):
        value = record.get(key)
        if type(value) not in (int, float) or not math.isfinite(value):
            raise ValueError("Monster intelligence needs finite measurements: " + key)
        return value

    if (number("mana_cost") <= 0 or number("mana_after") < 0
            or abs(number("mana_before") - number("mana_after") - number("mana_cost")) > .0001):
        raise ValueError("Monster intelligence must pay exactly one actual quoted mana cost.")
    if number("fixture_mana_before") < 0 or number("fixture_mana_before") != number("fixture_mana_after"):
        raise ValueError("Monster intelligence cleanup must preserve the preceding fixture's native resource proof.")
    for attribute in ("movement_speed", "attack_damage", "max_health"):
        if number(attribute + "_before") <= 0 or number(attribute + "_before") != number(attribute + "_after"):
            raise ValueError("Monster intelligence may not modify native combat attributes for the reaction.")
    if (number("fixture_max_health") != 100 or number("max_health_before") != 100
            or not 0 < number("health_after") <= number("health_before") <= 100
            or number("maximum_lateral_displacement") <= .25
            or number("maximum_client_lateral_displacement") <= .25):
        raise ValueError("Monster intelligence lacks actual physical movement in its disclosed survival fixture.")
    integer_keys = ("cast_game_tick", "observed_game_tick", "reaction_pending_tick", "dodge_game_tick",
                    "reaction_ticks", "measured_reaction_ticks", "observation_ticks", "cue_exposures",
                    "dodges", "failed_counters", "observed_hits", "body_render_frames", "firing_render_frames")
    if any(type(record.get(key)) is not int or record[key] < 0 for key in integer_keys):
        raise ValueError("Monster intelligence timings and counters must be native nonnegative integers.")
    if (not record["cast_game_tick"] <= record["observed_game_tick"] <= record["reaction_pending_tick"] < record["dodge_game_tick"]
            or record["measured_reaction_ticks"] != record["dodge_game_tick"] - record["observed_game_tick"]
            or not 3 <= record["reaction_ticks"] <= record["measured_reaction_ticks"]
            or not 45 <= record["observation_ticks"] <= 200
            or record["dodge_game_tick"] > record["cast_game_tick"] + record["observation_ticks"]):
        raise ValueError("Monster intelligence reaction proof violates real observation and native tick ordering.")
    if (record["dodges"] + record["failed_counters"] != 1 or record["cue_exposures"] < 2
            or not 1 <= record["firing_render_frames"] <= record["body_render_frames"] <= world_frames
            or record.get("outcome") != ("evaded" if record["dodges"] == 1 else "failed_evasion")
            or record["failed_counters"] and record["health_after"] >= record["health_before"]):
        raise ValueError("Monster intelligence must report an actual fired-beam outcome and rendered movement.")
    history = record.get("decision_history")
    if (type(history) is not list or not 2 <= len(history) <= 16
            or any(type(step) is not dict or type(step.get("game_tick")) is not int
                   or type(step.get("sample_game_tick")) is not int
                   or not 0 <= step["game_tick"] <= step["sample_game_tick"] <= record["cast_game_tick"] + record["observation_ticks"]
                   or type(step.get("target_uuid")) is not str or step["target_uuid"] not in sources | {""} for step in history)
            or [step["game_tick"] for step in history] != sorted(step["game_tick"] for step in history)
            or not any(step.get("reason") == "reaction_pending" and step["game_tick"] == record["reaction_pending_tick"]
                       and step["target_uuid"] in sources for step in history)
            or not any(step.get("action") == "DODGE" and step["game_tick"] == record["dodge_game_tick"]
                       and step["target_uuid"] in sources for step in history)):
        raise ValueError("Monster intelligence requires the actual bounded reaction and decision history.")
    for key in ("start_position", "end_position", "beam_direction"):
        vector = record.get(key)
        if type(vector) is not list or len(vector) != 3 or any(type(v) not in (int, float) or not math.isfinite(v) for v in vector):
            raise ValueError("Monster intelligence requires finite native geometry.")
    if abs(sum(v * v for v in record["beam_direction"]) - 1) > .0001:
        raise ValueError("Monster intelligence beam direction must be its normalized native ray.")
    frame = record.get("captured_frame")
    screenshot = screenshots.get("intelligence_combat", {})
    if (type(frame) is not dict or screenshot.get("native_intelligence") != frame
            or record.get("screenshot") != "intelligence_combat" or screenshot.get("construct_kind") != 2
            or type(screenshot.get("world_frame")) is not int or not 0 < screenshot["world_frame"] <= world_frames
            or frame.get("observer_uuid") != record["observer_uuid"] or frame.get("construct_uuid") != record["construct_uuid"]
            or frame.get("observer_renderer") not in ("CaveSpiderRenderer", "PSpiderRenderer") or frame.get("construct_renderer") != "PowerConstructRenderer"
            or frame.get("native_body_drawn") is not True or frame.get("firing_construct_drawn") is not True
            or type(frame.get("lateral_displacement")) not in (int, float) or not math.isfinite(frame["lateral_displacement"])
            or frame["lateral_displacement"] <= .25
            or type(frame.get("beam_length")) not in (int, float) or not math.isfinite(frame["beam_length"])
            or not 0 < frame["beam_length"] <= 2048
            or type(frame.get("construct_visual_age")) is not int or not 24 <= frame["construct_visual_age"] <= 200):
        raise ValueError("Monster intelligence PNG must bind the exact native moving body and actual firing blaster.")
    required = ("prepare native monster intelligence combat",
                "native intelligence combat arena and ordinary creature settle",
                "native intelligence creature synchronizes with its ordinary renderer",
                "arm actual native intelligence firing frame",
                "cast one paid blaster at the ordinary native creature",
                "ordinary native ticks complete delayed movement and actual beam outcome",
                "native intelligence firing screenshot saved", "clean up native intelligence combat fixture")
    if any(checks.count(step) != 1 for step in required) or [checks.index(step) for step in required] != sorted(checks.index(step) for step in required):
        raise ValueError("Monster intelligence lacks its uniquely completed native encounter sequence.")
    presets = {s + "/" + r for s in ("BASIC", "ADVANCED", "REALISTIC", "EXTREME")
               for r in ("ENCOUNTER", "SHORT_TERM", "LONG_TERM", "LIFETIME")}
    frames, native = record.get("preset_frame_intervals_ns"), record.get("preset_native_checks")
    if (type(frames) is not dict or set(frames) != presets or type(native) is not dict or set(native) != presets
            or record.get("frame_sweep_settings_restored") is not True
            or type(record.get("frame_sweep_game_ticks")) is not int or not 1 <= record["frame_sweep_game_ticks"] <= 1600
            or type(record.get("frame_timing_scope")) is not str or not record["frame_timing_scope"]):
        raise ValueError("Monster intelligence requires all sixteen measured client presets and restored settings.")

    def frame_times(sample, minimum):
        if (type(sample) is not dict or type(sample.get("samples")) is not int or not minimum <= sample["samples"] <= 20000
                or any(type(sample.get(key)) not in (int, float) or not math.isfinite(sample[key]) or sample[key] <= 0
                       for key in ("mean_ns", "p95_ns", "max_ns"))
                or sample["mean_ns"] > sample["max_ns"] or sample["p95_ns"] > sample["max_ns"]):
            raise ValueError("Monster intelligence frame costs must be actual bounded positive timing samples.")

    frame_times(record.get("combat_frame_intervals_ns"), 2)
    for key in sorted(presets):
        row, proof = frames[key], native[key]
        frame_times(row, 20)
        sophistication, retention = key.split("/")
        if (row.get("sophistication") != sophistication or row.get("retention") != retention
                or row.get("observer_uuid") != record["observer_uuid"] or row.get("native_body_drawn") is not True
                or type(proof) is not dict or proof.get("observer_uuid") != record["observer_uuid"]
                or any(proof.get(flag) is not True for flag in ("ordinary_ai", "native_attributes_unchanged", "observer_alive"))
                or any(type(proof.get(field)) is not int or proof[field] < 0
                       for field in ("game_tick", "active_minds", "stored_minds", "last_decisions", "decision_budget"))
                or not 1 <= proof["decision_budget"] <= 128 or proof["last_decisions"] > proof["decision_budget"]
                or not 1 <= proof["active_minds"] <= 4096 or not 1 <= proof["stored_minds"] <= 8192):
            raise ValueError("Monster intelligence frame timing must match its live body and applied native preset.")
    sweep_steps = ["begin separate native intelligence frame sweep"]
    for s in ("BASIC", "ADVANCED", "REALISTIC", "EXTREME"):
        for r in ("ENCOUNTER", "SHORT_TERM", "LONG_TERM", "LIFETIME"):
            preset = s + "/" + r
            sweep_steps += ["apply native intelligence frame preset " + preset,
                            "twenty actual native creature frame intervals " + preset,
                            "verify native creature and budget for timed preset " + preset]
    sweep_steps += ["restore original intelligence settings after timed frame sweep", "clean up native intelligence combat fixture"]
    if (any(checks.count(step) != 1 for step in sweep_steps)
            or [checks.index(step) for step in sweep_steps] != sorted(checks.index(step) for step in sweep_steps)
            or checks.index(sweep_steps[0]) <= checks.index("native intelligence firing screenshot saved")):
        raise ValueError("Monster intelligence frame sweep must follow real combat and restore settings before cleanup.")


def verify(evidence=EVIDENCE, expected=None, shader_mode="baseline", require_shader_toggle=False):
    if require_shader_toggle and shader_mode not in ("complementary","photon"):
        raise ValueError("Shader toggle requires an active pinned shader mode.")
    expected = expected if expected is not None else os.environ.get("GITHUB_SHA", "local")
    result = json.loads((evidence / "result.json").read_text(encoding="utf-8"))
    if result.get("verification_scope", "full") != "full":
        raise ValueError("Focused gallery evidence cannot establish complete rendered client acceptance.")
    class_model=CATALOG.get('character_system')==CLASS_MODEL
    schema=2 if class_model else 1
    if type(result.get("schema")) is not int or result.get("schema") != schema or result.get("status") != "passed" or result.get("source_commit") != expected:
        raise ValueError("Rendered client did not pass for the current source commit.")
    if result.get("catalog_sha256")!=CATALOG_SHA:
        raise ValueError("Rendered client tested different kit definitions.")
    # Trusted checked-in catalogue chooses the version. A report cannot opt a
    # current class release back into historical family acceptance.
    if class_model:
        verify_class_inventory(CATALOG,result,expected,CATALOG_SHA)
        verify_class_controls(result,result.get('screenshots',{}))
        verify_job_persistence(result)
        verify_npc_classes(result,result.get('screenshots',{}))
        verify_tank_guard(result,result.get('screenshots',{}))
    active_catalog=dict(CATALOG,abilities=[a for a in CATALOG['abilities'] if a['id'] in CLASS_ACTIVE]) if class_model else CATALOG
    if "sans_gaster_constellation" in GALLERY:
        verify_sans_remote_cues(result)
    denied=verify_native_qualification_denials(active_catalog,result)
    # A denied extension has an actual native-gate screen above, not positive
    # controller/render gameplay. All other extension probes remain mandatory.
    verify_family_probes(dict(active_catalog,abilities=[a for a in active_catalog['abilities'] if a['id'] not in denied]),result)
    verify_qualification_fixtures(active_catalog,result)
    verify_lineage_fixtures(active_catalog,result.get('family_lineage_fixtures',{}),advanced=True)
    verify_material_fixtures(active_catalog,result.get('family_material_fixtures',{}))
    verify_route_fixtures(active_catalog,result.get('family_route_fixtures',{}))
    verify_monarch_field_outcomes(active_catalog,result)
    verify_monarch_manifestation_frames(active_catalog,result)
    verify_monarch_development_frames(active_catalog,result)
    verify_npc_monarch_gallery(active_catalog,result)
    verify_performance(result)
    verify_ranked_gallery_trials(result)
    verify_live_ore_trial(result)
    verify_ranked_live_trials(result)
    verify_expansion_layouts(result)
    verify_curios_artifacts(result)
    verify_upper_generated_ores(result)
    verify_upper_outcrops(result)
    if result.get("observed_render_types") != [0, 1, 2, 3, 4] or result.get("world_frames", 0) < 20:
        raise ValueError("Missing actual world-frame evidence for the native and family construct models.")
    screenshots = result.get("screenshots", {})
    denied_frames={prefix+key for key in denied for prefix in ('family_','firing_','active_','flight_')}
    required=(REQUIRED-denied_frames)|{'probe_'+key+'_native_gate' for key in denied}
    if require_shader_toggle:required|=set(TOGGLE_FRAMES)
    if not required.issubset(screenshots):
        if require_shader_toggle and not set(TOGGLE_FRAMES).issubset(screenshots):
            raise ValueError("Client evidence is missing a required shader toggle screenshot.")
        raise ValueError("Client evidence is missing an ability, beam, native denial, or reconnect screenshot.")
    casts=result.get("family_native_casts",[])
    if set(casts)!=set(GALLERY)-denied or len(casts)!=len(GALLERY)-len(denied):
        raise ValueError("Every available family ability must cast through the native skill interface.")
    verify_native_combat_interface(screenshots, result.get("checks", []))
    verify_interface_journeys(result, screenshots, result.get("checks", []))
    phone = result.get("phone", {})
    if (any(phone.get(key) is not True for key in ("main_hand_use", "off_hand_use", "authenticated_payload",
            "non_pausing", "foreign_denied", "malformed_denied", "owner_rejoined", "fixture_restored"))
            or type(phone.get("native_wallet")) is not int or phone["native_wallet"] < 0
            or type(phone.get("map_sites")) is not int or not 1 <= phone["map_sites"] <= 288):
        raise ValueError("Missing actual smartphone ownership, native records or reconnect proof.")
    for name, page in PHONE_LIFECYCLE_PAGES.items():
        frame = screenshots[name]
        if (frame.get("screen") != "huntersgates_phone" or frame.get("page") != page
                or frame.get("construct_kind") != -2 or frame.get("non_pausing") is not True
                or frame.get("gui_scale") != (0 if name == "phone_map_auto" else 1 if name == "phone_market_wide" else 2)
                or frame.get("civic_ready") is not True or frame.get("civic_font_loaded") is not True
                or frame.get("selected_tab_highlight") is not True
                or frame.get("desktop_phone") is not (name == "phone_market_wide")
                or type(frame.get("visible_line_capacity")) is not int or not 1 <= frame["visible_line_capacity"] <= 32
                or any(type(frame.get(key)) is not int or frame[key] < 1 for key in ("gui_width", "gui_height"))
                or name == "phone_market_wide" and (frame["gui_width"] < 640 or frame["gui_height"] < 340)):
            raise ValueError("Missing actual smartphone tab or scale capture: " + name)
    regional = screenshots["phone_regional_map"]
    if (regional.get("screen") != "huntersgates_phone_regional_map" or regional.get("construct_kind") != -2
            or regional.get("non_pausing") is not True or regional.get("civic_ready") is not True
            or regional.get("civic_font_loaded") is not True or regional.get("gui_scale") != 2
            or type(regional.get("site_count")) is not int or regional["site_count"] != phone["map_sites"]
            or type(regional.get("selected_site")) is not int or regional["selected_site"] != 0
            or any(type(regional.get(key)) is not int or regional[key] < 1 for key in ("gui_width", "gui_height"))):
        raise ValueError("Missing actual smartphone regional map and saved sites.")
    response = result.get("monster_response", {})
    if response.get("native_escape_observed") is not True or response.get("public_association_card_rendered") is not True:
        raise ValueError("Missing rendered public Association report from a witnessed native escaped mob.")
    verify_incident_operations(response, screenshots, result.get("checks", []))
    monsters = result.get("monster_society", {})
    if (set(monsters.get("rendered_species", [])) != MONSTER_SPECIES
            or any(monsters.get(key) is not True for key in ("distinct_species_models", "exceptional_model_rendered", "owner_found_command",
                "owner_projection_command", "save_rejoin_verified", "same_survivor_identity", "injury_retained_after_reprojection",
                "intelligence_native_damage", "intelligence_same_mind_after_rejoin", "intelligence_knowledge_after_reprojection"))
            or type(monsters.get("intelligence_saved_exposures")) is not int or monsters["intelligence_saved_exposures"] < 1
            or not 0 < monsters.get("saved_health_fraction", 0) < 1):
        raise ValueError("Missing actual colony models, owner commands, or wounded survivor save/rejoin evidence.")
    audit=result.get("family_render_audit",{})
    for key,a in GALLERY.items():
        if key in denied:continue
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
        if key in BEAMS:
            if a["family"]+":beam_firing" not in audit[key] and a["family"]!="sans":
                raise ValueError("Family beam never rendered its firing stage: "+key)
            firing=screenshots["firing_"+key]
            step=next(s for s in a["operators"] if s["type"]=="beam")
            component="formation_firing" if formation_steps(a) else "legacy_construct_2" if a["family"]=="sans" else "beam_firing"
            length=firing.get("beam_length")
            age=firing.get("construct_age")
            if (firing.get("source_ability")!=key or firing.get("render_component")!=component
                    or firing.get("construct_kind")!=(2 if a["family"]=="sans" else 4)
                    or type(length) not in (int,float) or not math.isfinite(length) or not 0<length<=step.get("range",24)+.01
                    or type(age) is not int or age<step.get("charge_ticks",16)):
                raise ValueError("Missing source-matched firing-stage beam frame: "+key)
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
        if (width, height) != (entry.get("width"), entry.get("height")) or width < 640 or height < 360:
            raise ValueError("Blank or inconsistent framebuffer capture.")
        colors = entry.get("sampled_colors")
        if name in FLAT_DASHBOARDS:
            cells, rows, columns = (entry.get("dashboard_contrast_"+key) for key in ("cells", "rows", "columns"))
            if (type(colors) is not int or colors < 5
                    or any(type(value) is not int for value in (cells, rows, columns))
                    or not 6 <= cells <= 48 or not 2 <= rows <= 6 or not 2 <= columns <= 8
                    or cells > rows * columns or cells < max(rows, columns)):
                raise ValueError("Blank or inconsistent dashboard framebuffer capture: "+name)
        elif type(colors) is not int or colors < min_colors:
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
        "open authorized native guild roster through tablet app", "native guild roster receives four registered ranks",
        "tablet receives authenticated home records", "refresh tablet home through native control",
        "tablet refresh receives authenticated home records",
        "compact tablet shows authenticated national identity",
        "open tournaments from actual Hunter Tablet app", "tablet tournament page receives authoritative records",
        "return from tournaments to tablet home", "tournament navigation preserves tablet home",
        "society Tournaments snapshot arrives", "resize tournaments to desktop layout",
        "native tablet opens original dashboard without extra transform", "optional native frame remains accessible",
        "native tablet shell renders the actual roster",
        "native tablet full-size control retains the original screen",
        "restore framed native tablet using its keyboard shortcut",
        "desktop framed roster keeps authenticated records",
        "click native Home tab through transformed pointer coordinates",
        "native tab click receives a different authorized view",
        "open native operations through framed main tab", "native operations receives its authorized view",
        "open native emergency through framed main tab", "native emergency receives its authorized view",
        "open native market through framed main tab", "native market receives its authorized view",
        "open native rankings through framed main tab", "native rankings receives its authorized view",
        "return native page to tablet home through frame control",
        "returned tablet still opens the authorized native roster",
        "national rankings observe registered native identities", "registered native rank and skin survive actual reconnect",
        "phase native movement crosses solid wall", "phase restores native collision and gravity", "phase client collision restores",
        "actual SLR generators allocate exact D-S ore budgets without refill",
        "actual upper-rank Expansion gate binding and native layout survey",
        "enter generated native ore-trial fixture in survival",
        "native trigger independently spawns two slimes before boss",
        "real survival-player ore break and native first-wave deaths",
        "native delayed Orc wave and terminal completion",
        "native return portal and finite mined deposit",
    }
    required_checks.update("ranked live "+rank+" "+stage for rank in ("C","B","A","S") for stage in RANKED_LIVE_STAGES)
    if class_model:required_checks=(required_checks-REPLACED_CHECKS)|CLASS_CHECKS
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
    if not class_model:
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
        wide = screenshots["settings_mastery_wide"]
        if (wide.get("desktop_inspector") is not True or wide.get("dense_rows") is not True
                or type(wide.get("gui_width")) is not int or wide["gui_width"] < 600
                or type(wide.get("gui_height")) is not int or wide["gui_height"] < 274):
            raise ValueError("Desktop settings evidence must exercise the three-panel layout and compact rows.")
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
    verify_civic_layouts(screenshots)
    verify_squad(result.get("npc_squad", {}), screenshots)
    verify_presentation(result.get("native_presentation", {}), screenshots)
    verify_society_services(result.get("society_services", {}), screenshots, result.get("checks", []))
    verify_colossus_menu(result)
    verify_sans_eye(result)
    if "sans_osteoforge" in GALLERY:
        verify_osteoforge(result)
    verify_tournaments(result.get("tournaments", {}), screenshots, result.get("checks", []))
    verify_tournament_enrollment(result, screenshots, result.get("checks", []))
    verify_gate_access(result.get("gate_access", {}), screenshots, result.get("checks", []))
    verify_phone(screenshots,result.get("checks",[]))
    verify_sanctuary(result.get("phase6_sanctuary",{}),screenshots,result.get("checks",[]))
    diagnostics = verify_capture_diagnostics(result, screenshots)
    verify_projectile_gallery(result, screenshots, diagnostics)
    verify_monster_intelligence(result.get("monster_intelligence"), screenshots, result.get("checks", []), result["world_frames"])
    return result


def verify_sanctuary(proof, screenshots, checks):
    """Require exact native owner/return, live AI and original scene evidence."""
    flags=("native_entry","owner_checkpoint_verified","foreign_checkpoint_rejected","native_gallery",
           "native_lab_preview","client_melee_packet_observed","native_sparring","health_not_refunded",
           "no_progression_rewards","native_return","transient_cleanup","native_save_rejoin",
           "reentered_same_plot","rejoin_return","inside_disconnect","inside_logout_cleanup","inside_rejoin",
           "inside_checkpoint_retained","inside_no_resumed_simulation","vault_deposited","vault_first_rejoin",
           "vault_inside_rejoin","vault_withdrawn")
    if not isinstance(proof,dict) or any(proof.get(key) is not True for key in flags):
        raise ValueError("Sanctuary requires observed native entry, facilities, combat, return and save/rejoin.")
    try:
        owner=str(UUID(proof["owner_uuid"]))
        target=str(UUID(proof["practice_target_uuid"]))
        spar=str(UUID(proof["spar_target_uuid"]))
        logout_target=str(UUID(proof["logout_target_uuid"]))
        serial=str(UUID(proof["vault_serial"]))
    except (KeyError,ValueError,TypeError,AttributeError) as error:
        raise ValueError("Sanctuary evidence requires exact owner and two distinct native opponents.") from error
    plot=proof.get("plot_index")
    if (len({owner,target,spar,logout_target,serial})!=5 or type(plot) is not int or not 0<=plot<4096
            or proof.get("unlock_level")!=200):
        raise ValueError("Sanctuary ownership, native unlock or opponent identity is inconsistent.")
    ticks=proof.get("native_ai_ticks")
    movement=proof.get("native_ai_displacement")
    received=proof.get("native_ai_health_damage")
    dealt=proof.get("target_health_damage")
    if (type(ticks) is not int or not 0<ticks<600
            or any(type(value) not in (int,float) or not math.isfinite(value) for value in (movement,received,dealt))
            or not .1<=movement<8 or not 0<received<=1_000_000 or not 0<=dealt<=1_000_000
            or type(proof.get("target_finisher_intercepted")) is not bool
            or not (dealt>0 or proof["target_finisher_intercepted"])):
        raise ValueError("Sanctuary requires bounded actual native movement, received damage and observed client melee.")
    hashes=[proof.get(key) for key in ("vault_stack_sha256","vault_deposited_sha256","vault_rejoined_sha256","vault_withdrawn_sha256")]
    custody={"vault_damage":37,"vault_slots":54,"vault_deposit_inventory_count":0,
             "vault_deposit_storage_count":1,"vault_withdrawn_inventory_count":1,"vault_withdrawn_storage_count":0}
    if (any(not isinstance(value,str) or not re.fullmatch(r"[0-9a-f]{64}",value) for value in hashes)
            or len(set(hashes))!=1 or proof.get("vault_item")!="minecraft:iron_sword"
            or any(type(proof.get(key)) is not int or proof[key]!=value for key,value in custody.items())):
        raise ValueError("Sanctuary vault must conserve exactly one unchanged worn original through native transfers and both reopens.")
    ordered=("native sanctuary owner checkpoint and residence verified","sanctuary_residence screenshot saved",
             "native vault debits inventory and persists the exact original","sanctuary_vault_deposit native screen captured",
             "sanctuary_gallery screenshot saved","native sanctuary laboratory preserves held materials",
             "sanctuary_target screenshot saved","native sanctuary observes real client melee hit",
             "sanctuary_sparring screenshot saved","native sanctuary AI moves and lands nonlethal melee",
             "native sanctuary returns owner and cleans temporary bodies",
             "private sanctuary ownership survives actual save rejoin","sanctuary_rejoined screenshot saved",
             "retain exact inside sanctuary checkpoint before actual disconnect","save and disconnect while inside the owned sanctuary",
             "actual sanctuary logout retires its exact live practice body","reopen actual world saved inside sanctuary",
             "actual inside sanctuary rejoin restores owner checkpoint without simulation","sanctuary_inside_rejoined screenshot saved",
             "new native menu retains the exact stored original","sanctuary_vault_rejoined native screen captured",
             "native vault withdrawal returns one unchanged original",
             "saved sanctuary returns without a resumed simulation")
    if any(checks.count(step)!=1 for step in ordered) or [checks.index(step) for step in ordered]!=sorted(checks.index(step) for step in ordered):
        raise ValueError("Sanctuary checks must retain actual entry/combat/return/rejoin order exactly once.")
    for name in SANCTUARY_CAPTURES:
        capture=screenshots.get(name,{})
        frame=capture.get("sanctuary",{})
        is_vault=name.startswith("sanctuary_vault_")
        if (capture.get("construct_kind")!=(-2 if is_vault else -1) or frame.get("dimension")!="huntersgates:system_sanctuary"
                or frame.get("owner_uuid")!=owner or frame.get("plot_index")!=plot
                or frame.get("physical_layout_verified") is not True
                or type(frame.get("scene_frames")) is not int or not 3<=frame["scene_frames"]<=10_000):
            raise ValueError("Sanctuary screenshot lacks its current exact owner, dimension and physical layout: "+name)
        if is_vault and (capture.get("screen")!="huntersgates_sanctuary_vault"
                or frame.get("screen_class")!="net.minecraft.client.gui.screens.inventory.ContainerScreen"
                or frame.get("menu_class")!="net.minecraft.world.inventory.ChestMenu" or frame.get("screen_menu_identity") is not True
                or frame.get("menu_type")!="minecraft:generic_9x6" or frame.get("vault_slots")!=54
                or type(frame.get("menu_id")) is not int or not 1<=frame["menu_id"]<=100
                or frame.get("stack_sha256")!=hashes[0] or frame.get("stack_serial")!=serial or frame.get("stack_count")!=1):
            raise ValueError("Sanctuary vault screenshot must bind the actual native menu to the conserved original stack.")
        if name in ("sanctuary_target","sanctuary_sparring") and (frame.get("target_uuid")!=(target if name=="sanctuary_target" else spar)
                or frame.get("entity_type")!="minecraft:husk"
                or not isinstance(frame.get("renderer"),str) or not frame["renderer"].startswith("net.minecraft.client.renderer.entity.")):
            raise ValueError("Sanctuary combat screenshot does not match the observed native opponent and renderer.")
        if name=="sanctuary_gallery":
            try:
                displays=[str(UUID(value)) for value in frame.get("display_uuids",[])]
            except (ValueError,TypeError,AttributeError) as error:
                raise ValueError("Sanctuary gallery lacks native display identities.") from error
            if len(displays)!=3 or len(set(displays))!=3:
                raise ValueError("Sanctuary gallery requires exactly three original private displays.")


def verify_tournaments(tournaments, screenshots, checks):
    required = {"tournament arena packet creates actual organizer record",
                "native rank ascension finishes before arena capture",
                "physical tournament arena geometry reaches the client", "tournament_arena screenshot saved",
                "tournament creation packet opens actual training bracket",
                "tournament entry packet enrolls actual player without new gold",
                "tournament withdrawal releases entry without minting prizes",
                "native tournament limiter reaches the real client",
                "native client APIs and HUD remain limited after refresh",
                "native tournament limiter clear reaches the real client",
                "native client clear restores maxima without a mana refill"}
    resource_sequence = ("measure original neutral server stats after passive effects settle",
                         "uncapped neutral tournament stats agree before the lease",
                         "native tournament limiter reaches the real client",
                         "native client APIs and HUD remain limited after refresh",
                         "end isolated limiter without restoring spent native mana",
                         "native tournament limiter clear reaches the real client",
                         "native client clear restores maxima without a mana refill",
                         "restore isolated client limiter fixture equipment and regeneration",
                         "refill independent reconnect combat after limiter proof")
    required.update(resource_sequence)
    try:
        arena, event = (str(UUID(tournaments.get(key, ""))) for key in ("arena_uuid", "event_uuid"))
        UUID(tournaments.get("client_match_uuid", ""))
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Tournament UI evidence needs actual arena and event identities.") from error
    before, after = tournaments.get("wallet_before"), tournaments.get("wallet_after")
    licensed, venue = tournaments.get("license_country"), tournaments.get("venue_country")
    if (arena == event or any(tournaments.get(flag) is not True for flag in
                             ("arena_packet", "create_packet", "enter_packet", "withdraw_packet", "entry_preflight", "physical_venue_ready",
                              "client_cap_packet", "client_clear_packet", "reconnect_refill_after_proof"))
            or type(before) is not int or type(after) is not int or before < 0 or before != after
            or type(licensed) is not int or type(venue) is not int or licensed < 0 or licensed != venue
            or not required.issubset(checks)
            or [checks.index(step) for step in resource_sequence] != sorted(checks.index(step) for step in resource_sequence)):
        raise ValueError("Tournament UI evidence must show authenticated construction, entry and withdrawal without new money.")
    frame = screenshots.get("tournament_arena", {})
    announcements = frame.get("native_announcement_state", {})
    venue_dot = frame.get("venue_center_dot")
    if (frame.get("arena_uuid") != arena or frame.get("world_geometry_verified") is not True
            or frame.get("camera_type") != "FIRST_PERSON" or frame.get("construct_kind") != -1
            or frame.get("announcements_clear") is not True or announcements.get("active") is not False
            or type(announcements.get("queued")) is not int or announcements["queued"] != 0
            or type(announcements.get("clear_ticks")) is not int or announcements["clear_ticks"] < 10
            or type(announcements.get("clear_world_frames")) is not int or announcements["clear_world_frames"] < 4
            or type(venue_dot) not in (int, float) or not math.isfinite(venue_dot) or not .995 < venue_dot <= 1.000001):
        raise ValueError("Tournament arena evidence must show the synchronized packet-built physical venue from its unobstructed camera.")
    for stage in ("prepared_ranks", "entered_ranks"):
        ranks = tournaments.get(stage, {})
        if (ranks.get("actual_rank") != "S" or ranks.get("registered_rank") != "S"
                or any(type(ranks.get(key)) not in (int, float) or ranks[key] != 6
                       for key in ("hunter_rank", "previous_rank", "rank_number"))
                or type(ranks.get("level")) not in (int, float) or ranks["level"] != 1
                or ranks.get("system_player") is not False):
            raise ValueError("Tournament entry must retain the fixture's real native and assessed S ranks under its E cap.")
    limited, restored = tournaments.get("limited_client", {}), tournaments.get("restored_client", {})
    numbers = [tournaments.get(key) for key in ("uncapped_mana", "uncapped_intelligence", "spent_mana")]
    fields = ("maximum_mana", "effective_intelligence", "hud_mana", "mana", "speed")
    numbers += [sample.get(key) for sample in (limited, restored) for key in fields]
    if any(type(value) not in (int, float) or not math.isfinite(value) for value in numbers):
        raise ValueError("Tournament native client limits need finite API and HUD observations.")
    if (tournaments["uncapped_mana"] <= 1000 or tournaments["uncapped_intelligence"] <= 5 or tournaments["spent_mana"] <= 0
            or not 0 < limited["maximum_mana"] <= 1000 or not 0 <= limited["effective_intelligence"] <= 5
            or not 0 < limited["hud_mana"] <= 1000 or not 0 < limited["speed"] <= .12001
            or limited["mana"] != tournaments["spent_mana"] or restored["mana"] != tournaments["spent_mana"]
            or not math.isclose(restored["maximum_mana"], tournaments["uncapped_mana"], abs_tol=.001)
            or not math.isclose(restored["hud_mana"], tournaments["uncapped_mana"], abs_tol=.001)
            or not math.isclose(restored["effective_intelligence"], tournaments["uncapped_intelligence"], abs_tol=.001)
            or restored["speed"] <= .12):
        raise ValueError("Tournament native client and HUD limits must apply and clear without refilling spent mana.")


def verify_phone(screenshots, checks):
    if not PHONE_CHECKS.issubset(checks):
        raise ValueError("Missing native smartphone use or gold conservation evidence.")
    for name,page in PHONE_PAGES.items():
        frame=screenshots[name]
        if (frame.get("screen")!="huntersgates_phone" or frame.get("page")!=page
                or frame.get("construct_kind")!=-2
                or type(frame.get("gui_width")) is not int or type(frame.get("gui_height")) is not int
                or frame["gui_width"]<238 or frame["gui_height"]<120):
            raise ValueError("Missing actual rendered smartphone page: "+name)


def verify_gate_access(access, screenshots, checks):
    flags = ("active_recognized_license", "owner_authorized", "government_configured", "government_granted",
             "government_revoked", "public_cleared", "association_self_permit", "authenticated_commands",
             "no_currency_change", "no_membership_change", "no_registration_change", "no_inventory_change",
             "native_owner_unchanged", "gate_entity_reloaded", "save_rejoin_verified",
             "status_feedback_received", "client_gate_synced", "fixture_cleaned")
    lifecycle = ("owner gate commands prepare persisted entry permissions", "save native progress before reconnect",
                 "save and disconnect actual singleplayer session", "world fully disconnected", "reopen saved test world",
                 "saved singleplayer rejoins", "society services survive actual reconnect",
                 "gate access survives actual reconnect", "show restored gate status through real command",
                 "connected client receives restored gate status", "gate_access_status screenshot saved",
                 "clean gate command fixture without changing native ownership")
    if (any(access.get(flag) is not True for flag in flags) or not set(lifecycle).issubset(checks)
            or [checks.index(step) for step in lifecycle] != sorted(checks.index(step) for step in lifecycle)
            or type(access.get("command_permission_level")) is not int or access["command_permission_level"] != 0
            or type(access.get("command_count")) is not int or access["command_count"] != 10
            or type(access.get("government_duration")) is not int or access["government_duration"] != 3):
        raise ValueError("Missing actual owner gate commands or the ordered real save/rejoin lifecycle.")
    rule, grant = access.get("saved_rule"), access.get("saved_grant")
    if (not isinstance(rule, dict) or not isinstance(grant, dict)
            or rule != access.get("reconnected_rule") or grant != access.get("reconnected_grant")):
        raise ValueError("Gate access must restore the exact saved restriction and permit without replacement.")
    try:
        gate, player, mandate = (str(UUID(value)) for value in
                                 (access.get("gate_uuid", ""), access.get("player_uuid", ""), rule.get("mandate", "")))
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing real gate, owner or civic mandate identity.") from error
    cycles = [rule.get("issued_cycle"), grant.get("issued_cycle"), grant.get("expires_cycle"), access.get("reconnected_cycle")]
    countries = [access.get("country_id"), access.get("license_country"), rule.get("country"), grant.get("country")]
    funds = [access.get(key) for key in ("wallet_before", "wallet_after_commands", "wallet_after_rejoin", "wallet_after_cleanup")]
    if (len({gate, player, mandate}) != 3 or access.get("reconnected_gate_uuid") != gate
            or access.get("gate_dimension") != "minecraft:overworld"
            or rule.get("gate_uuid") != gate or grant.get("gate_uuid") != gate
            or rule.get("dimension") != "minecraft:overworld" or grant.get("dimension") != "minecraft:overworld"
            or rule.get("restriction") != "ASSOCIATION" or grant.get("authority") != "ASSOCIATION"
            or grant.get("mode") != "BOTH" or grant.get("recipient") != player
            or grant.get("mandate") != mandate or grant.get("issuer") != mandate
            or any(type(value) is not int for value in cycles + countries + funds)
            or not 0 <= cycles[0] <= cycles[1] <= cycles[3] or cycles[2] - cycles[1] != 1
            or access.get("reconnected_permit_active") is not (cycles[1] <= cycles[3] < cycles[2])
            or any(not 0 <= value < 32 for value in countries) or countries[0] != countries[2] or countries[0] != countries[3]
            or funds[0] < 0 or any(value != funds[0] for value in funds[1:])):
        raise ValueError("Gate access identity, authority, original expiry or unchanged native currency is inconsistent.")
    frame = screenshots["gate_access_status"]
    if (frame.get("actor") != "native_gate_command_status" or frame.get("construct_kind") != -1
            or frame.get("gate_uuid") != gate or frame.get("client_gate_synced") is not True
            or frame.get("status_feedback_received") is not True
            or type(access.get("status_message_count")) is not int or not 4 <= access["status_message_count"] <= 32):
        raise ValueError("Gate access needs the saved gate's actual connected-client status frame.")


def verify_market_comparison(services, screenshots, checks):
    required = {"auction comparison item through real client packet", "two exact items remain in native escrow",
                "both authorized comparison previews received", "verify comparison mode",
                "resize exact comparison to desktop scale", "market comparison preserves both exact lots and native wallet",
                "comparison item returns once without disturbing original escrow"}
    try:
        first, second = [str(UUID(services.get(key, ""))) for key in ("auction_uuid", "comparison_auction_uuid")]
    except (ValueError, TypeError, AttributeError) as error:
        raise ValueError("Missing native market comparison identities.") from error
    if (first == second or services.get("comparison_escrow_verified") is not True
            or services.get("comparison_read_only") is not True
            or type(services.get("comparison_returned_count")) is not int
            or services["comparison_returned_count"] != 1 or not required.issubset(checks)):
        raise ValueError("Missing two-item native market comparison and conservation evidence.")
    for name, comparing in MARKET_INSPECTION_FRAMES.items():
        frame = screenshots.get(name, {})
        if (frame.get("screen") != "huntersgates_market_inspection" or frame.get("construct_kind") != -2
                or frame.get("comparison") is not comparing or type(frame.get("comparison_count")) is not int
                or frame["comparison_count"] != 1 or frame.get("selected_lot") != first or frame.get("comparison_lot") != second
                or frame.get("item_type") != "minecraft:diamond_sword" or frame.get("comparison_type") != "minecraft:diamond_sword"
                or frame.get("damage") != 87 or frame.get("comparison_damage") != 31
                or frame.get("reserve") != 1_000_000_000 or frame.get("comparison_reserve") != 999_999_999
                or type(frame.get("side_by_side")) is not bool or not comparing and frame["side_by_side"]
                or type(frame.get("gui_width")) is not int or type(frame.get("gui_height")) is not int
                or name.endswith("_wide") and (frame["gui_width"] < 640 or frame["gui_height"] < 340
                    or not frame["side_by_side"])):
            raise ValueError("Market comparison frame does not match the two native escrow lots: " + name)


def verify_service_records(services, screenshots, checks):
    required = {"open actual native quote detail record", "verify service quote actions remain local",
                "native quote reader does not charge wallet", "open actual purchased native contract details",
                "verify actual contract offers cancellation", "review contract cancellation without submission",
                "native contract detail and dismissed review conserve wallet and terms"}
    ends, retainer = services.get("contract_ends"), services.get("contract_retainer")
    if (services.get("contract_read_only") is not True or not required.issubset(checks)
            or type(ends) is not int or ends < 0 or type(retainer) is not int or retainer < 0):
        raise ValueError("Missing native service record and read-only contract evidence.")
    quote_id = None
    for name, (kind, actions) in SERVICE_RECORD_FRAMES.items():
        frame = screenshots.get(name, {})
        if (frame.get("screen") != "huntersgates_service_record" or frame.get("construct_kind") != -2
                or frame.get("record_kind") != kind or frame.get("actions") is not actions
                or frame.get("ready") is not True or type(frame.get("snapshot_day")) is not int
                or frame["snapshot_day"] < 0 or type(frame.get("offered_actions")) is not int):
            raise ValueError("Invalid rendered native service record: " + name)
        if kind == "QUOTE":
            if (frame.get("quote_gold") != 350 or frame.get("quote_days") != 7
                    or frame["offered_actions"] != 2 or not frame.get("record_id")):
                raise ValueError("Native service record quote terms are missing: " + name)
            if quote_id is None:
                quote_id = frame["record_id"]
            elif quote_id != frame["record_id"]:
                raise ValueError("Native service record lost exact quote selection: " + name)
        elif (frame.get("record_id") != services.get("contract_uuid") or frame.get("contract_status") != "ACTIVE"
                or frame.get("contract_ends") != ends or frame.get("contract_retainer") != retainer
                or frame["snapshot_day"] > ends or frame["offered_actions"] != 1):
            raise ValueError("Native service record contract terms contradict the actual owner contract: " + name)


def verify_society_services(services, screenshots, checks):
    verify_market_comparison(services, screenshots, checks)
    verify_service_records(services, screenshots, checks)
    required_course_checks = {"open actual personal academy qualification", "verify no unearned certificates",
                              "personal course reader leaves enrollment and certificates unchanged"}
    if not required_course_checks.issubset(checks):
        raise ValueError("Missing personal academy read-only acceptance.")
    for name, certificates in PLAYER_ACADEMY_FRAMES.items():
        frame = screenshots.get(name, {})
        if (frame.get("screen") != "huntersgates_player_academy" or frame.get("construct_kind") != -2
                or frame.get("ready") is not True or frame.get("certificates") is not certificates
                or frame.get("enrolled") is not False or frame.get("can_exam") is not False
                or frame.get("certificate_count") != 0 or frame.get("progress") != 0 or frame.get("required") != 1
                or type(frame.get("snapshot_day")) is not int or frame["snapshot_day"] < 0):
            raise ValueError("Invalid personal academy initial course evidence: " + name)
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


def verify_civic_layouts(screenshots):
    for name, flag in (("countries_overview_wide", "desktop_directory"),
                       ("society_overview_wide", "desktop_sidebar"),
                       ("society_tournaments_wide", "desktop_sidebar"),
                       ("hunter_tablet_home_wide", "desktop_apps")):
        frame = screenshots[name]
        if (frame.get(flag) is not True or type(frame.get("gui_width")) is not int
                or type(frame.get("gui_height")) is not int
                or frame["gui_width"] < 640 or frame["gui_height"] < 340
                or frame.get("construct_kind") != -2):
            raise ValueError("Missing wide civic layout evidence: " + name)
    for name, flag in (("countries_overview_wide", "national_dashboard"),
                       ("society_overview_wide", "dashboard_metrics")):
        if screenshots[name].get(flag) is not True:
            raise ValueError("Missing live civic dashboard evidence: " + name)
    for name, desktop in (("hunter_tablet_home", False), ("hunter_tablet_home_wide", True)):
        frame = screenshots[name]
        if (frame.get("screen") != "huntersgates_tablet" or frame.get("page") != "HOME"
                or frame.get("desktop_apps") is not desktop or frame.get("framed_app_grid") is not True
                or frame.get("home_records_loaded") is not True
                or frame.get("compact_identity_strip") is not (not desktop)
                or type(frame.get("public_report_count")) is not int or not 0 <= frame["public_report_count"] <= 3
                or frame.get("construct_kind") != -2):
            raise ValueError("Missing authentic redesigned tablet home: " + name)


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
             "guild_member_mark_preserved",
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
            or presentation.get("guild_member_mark") != " • [HG public rank fixture]"
            or presentation.get("registered_ranks") != ranks or presentation.get("roster_registered_ranks") != ranks
            or presentation.get("native_functional_ranks") != ["S"] * 4 or presentation.get("native_roster_tab") != "hunters"
            or len(profiles) != 4 or len(entities) != 4 or len(set(profiles + entities)) != 8
            or type(country) is not int or not 0 <= country < 7 or not isinstance(national_ranks, list)
            or "X" not in national_ranks or any(rank not in ranks for rank in national_ranks)
            or any(key in presentation for key in ("currentRank", "potentialCeiling", "unlockedCeiling", "huntersgates_growth"))):
        raise ValueError("Native presentation must publish registered ranks, retain native skin/rank state and survive save/rejoin.")
    dossier = screenshots.get("society_hunter_dossier", {})
    skin = presentation.get("dossier_skin_key")
    if (presentation.get("dossier_native_portrait") is not True
            or presentation.get("dossier_profile_uuid") != profiles[-1]
            or presentation.get("dossier_entity_uuid") != entities[-1]
            or type(skin) is not str or not 1 <= len(skin) <= 512
            or dossier.get("screen") != "huntersgates_society_details" or dossier.get("construct_kind") != -2
            or dossier.get("native_portrait") is not True
            or dossier.get("portrait_profile") != profiles[-1] or dossier.get("portrait_entity") != entities[-1]
            or dossier.get("portrait_skin") != skin):
        raise ValueError("Native presentation dossier must draw the exact tracked profile, entity and synchronized skin.")
    nameplates, roster, national = (screenshots[name] for name in
            ("native_registered_nameplates", "native_registered_roster", "countries_registered_rankings"))
    if (nameplates.get("actor") != "managed_native_npcs" or nameplates.get("construct_kind") != -1
            or type(nameplates.get("visible_actor_count")) is not int or nameplates["visible_actor_count"] != 4
            or nameplates.get("entity_ids") != entities or nameplates.get("registered_ranks") != ranks
            or roster.get("screen") != "hunter_society_hub" or roster.get("construct_kind") != -2
            or roster.get("page") != "hunters" or roster.get("registered_ranks") != ranks
            or national.get("country_id") != country or national.get("displayed_registered_rank") != "X"):
        raise ValueError("Native presentation frames require four synchronized nameplates, real native roster and public national ranking.")
    for name, framed, dimensions in (
            ("native_registered_roster", True, (480, 270)),
            ("native_registered_roster_wide", True, (960, 540)),
            ("native_registered_roster_full_size", False, (480, 270)),
            ("native_registered_roster_original_default", False, (480, 270))):
        frame = screenshots[name]
        scale = frame.get("native_frame_scale")
        if (frame.get("screen") != "hunter_society_hub" or frame.get("page") != "hunters"
                or frame.get("construct_kind") != -2 or frame.get("registered_ranks") != ranks
                or frame.get("native_frame_drawn") is not framed
                or (frame.get("gui_width"), frame.get("gui_height")) != dimensions
                or type(scale) not in (int, float) or not math.isfinite(scale)
                or (not 0.7 <= scale < 1 if framed else scale != 1)):
            raise ValueError("Native tablet framing or full-size fallback evidence is missing: " + name)
        verify_native_palette(frame, framed)
    # The actual native tab names are supplied by the matching server
    # snapshots, not assumed from English labels. Each real main-tab click
    # must reach a distinct authorized non-roster page.
    pages = {"hunters"}
    for name in ("home", "operations", "emergency", "market", "rankings"):
        frame = screenshots["native_tab_" + name]
        page = frame.get("page")
        if (frame.get("screen") != "hunter_society_hub" or frame.get("construct_kind") != -2
                or not isinstance(page, str) or not page.strip() or page in pages
                or frame.get("native_frame_drawn") is not True
                or (frame.get("gui_width"), frame.get("gui_height")) != (480, 270)):
            raise ValueError("Missing distinct authorized native main-tab frame: " + name)
        pages.add(page)
        verify_native_palette(frame, True)


def verify_native_palette(frame, framed):
    surfaces, labels = frame.get("native_theme_surfaces"), frame.get("native_theme_labels")
    if (type(surfaces) is not int or type(labels) is not int or surfaces < 0 or labels < 0
            or (surfaces <= 0 if framed else surfaces != 0 or labels != 0)):
        raise ValueError("Native tablet palette must render inside the frame only.")



# Frozen historical metadata contract is useful for authenticated archived
# receipts and explicitly historical unit fixtures. CLI/default validation always
# selects from the checked-in catalogue, never from untrusted result fields.
HISTORICAL_CAPTURE_CONTRACT={name:globals()[name] for name in (
    'LEGACY','GALLERY','NPC_GALLERY','BEAMS','FIELDS','ARMAMENTS','ARMAMENT_FLIGHTS','PROJECTILES',
    'REQUIRED','SETTINGS_PAGES','FLAT_DASHBOARDS')}
CLASS_ACTIVE={};CLASS_RETIRED=set()
def _select_checked_in_character_contract():
    global CLASS_ACTIVE,CLASS_RETIRED,LEGACY,GALLERY,BEAMS,FIELDS,ARMAMENTS,ARMAMENT_FLIGHTS,PROJECTILES,REQUIRED,SETTINGS_PAGES,FLAT_DASHBOARDS
    if CATALOG.get('character_system')!=CLASS_MODEL:return
    CLASS_ACTIVE,CLASS_RETIRED=class_inventory(CATALOG)
    LEGACY={'bone_barrage','shortcut','gaster_blaster','spirit_arsenal'}
    GALLERY={a['id']:a for a in CATALOG['abilities'] if a['id'] in CLASS_ACTIVE and a['id'] not in LEGACY and a['id'] not in NPC_ONLY_CAPABILITIES}
    BEAMS={k for k,a in GALLERY.items() if any(s['type']=='beam' for s in a['operators'])}
    FIELDS={k for k,a in GALLERY.items() if any(s['type']=='field' for s in a['operators'])}
    ARMAMENTS={k for k,a in GALLERY.items() if any(s['type']=='formation' and s.get('behavior')=='armament' for s in a['operators'])}
    ARMAMENT_FLIGHTS={k for k in ARMAMENTS if any(s.get('mode') in {'volley','pinning','dominion','parry'} for s in GALLERY[k]['operators'])}
    PROJECTILES={k for k,a in GALLERY.items() if any(s['type']=='projectile' for s in a['operators'])}
    removed=set(SETTINGS_PAGES)|{'phase_wall_passage','npc_kinetic_release'}
    removed|={prefix+k for k in CLASS_RETIRED for prefix in ('','family_','firing_','active_','flight_')}
    REQUIRED=(REQUIRED-removed)|CLASS_UI_FRAMES|CLASS_EXTRA_FRAMES
    FLAT_DASHBOARDS=(FLAT_DASHBOARDS-set(SETTINGS_PAGES))|CLASS_UI_FRAMES
    SETTINGS_PAGES={}
_select_checked_in_character_contract()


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
