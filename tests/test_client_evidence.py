"""The client gate must reject stale evidence, incomplete runs, and changed images."""
from pathlib import Path
from copy import deepcopy
from functools import lru_cache
import hashlib
import json
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_client_smoke as client


@lru_cache(maxsize=64)
def png_fixture(menu_variant=0):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\0" + bytes((x * 17 + y * 31 + menu_variant * 7) % 256 for x in range(640 * 3)) for y in range(360))
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b"")


@lru_cache(maxsize=1)
def png_fixture_variant():
    # A genuinely different valid PNG, not trailing bytes appended to the image.
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\0" + bytes((x * 23 + y * 11) % 256 for x in range(640 * 3)) for y in range(360))
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 640, 360, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b"")


class ClientEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.evidence = self.root / "evidence"
        self.evidence.mkdir()
        data = png_fixture()
        self.result = {"schema": 1, "status": "passed", "source_commit": "abc123", "world_frames": 300,
            "catalog_sha256":client.CATALOG_SHA,
            "compatibility_mods": {"epicfight": True, "wom": True}, "observed_beam_geometry": {"length": 24, "direction": [0, 0, 1]},
            "observed_render_types": [0, 1, 2, 3, 4], "family_native_casts":list(client.GALLERY),
            "family_gameplay":{key:{"mana_before":1000,"mana_after":900,"evolution_eligible":True,"base_scale":1,"real_hostile_interceptions":1} for key in client.GALLERY},
            "family_probe_checks":{key:["Synthetic unit-test fixture for the family probe contract"]
                for key,ability in client.GALLERY.items() if any(step['type']=='extension' for step in ability['operators'])},
            "family_native_models":{key:[s["entity"] for s in a["operators"] if s["type"]=="summon"] for key,a in client.GALLERY.items()},
            "family_render_audit":{key:[a["family"]+":effect_4",a["family"]+":beam_firing",a['family']+':mechanical_soul_state'] for key,a in client.GALLERY.items()},
            "society_visible_textures":{"society_art_original":6,"society_art_active":6},
            "shader_environment":{"iris_loaded":False,"oculus_loaded":False,"mode":"baseline-no-shader"},
            "shader_gallery_color_evidence":{name:{"upper_red":40,"lower_cyan":40}
                for name in ("fx_gallery_low","fx_gallery_cinematic")},
            "compatibility_mods": {"epicfight": True, "wom": True}, "observed_beam_geometry": {"length": 24, "direction": [0, 0, 1]},
            "city_resource_packs": {"loaded_textures": 89, "loaded_models": 4, "baked_road_facings": 16, "baked_interior_faces": 12, "baked_dungeon_faces": 40, "restored": True, "restored_resources": 93, "protected_computer_images":3, "restored_society_art":3,
                "society_dimensions":{"assets/hunter_society/textures/block/computer/"+stem+".png":"16x16" for stem in ("bras","supp","connect")},
                "society_baked_bindings":{"assets/hunter_society/textures/block/computer/"+stem+".png":"hunter_society:guild_computer" for stem in ("bras","supp","connect")}, "restored_slr_art":6, "restored_forgeworks_art":4, "restored_combat_art":10,
                "combat_art_dimensions":{path:"32x32" for path in ("assets/epicfight/textures/gui/skills/dodge/roll.png","assets/epicfight/textures/gui/skills/dodge/step.png","assets/epicfight/textures/gui/skills/guard/guard.png","assets/epicfight/textures/gui/skills/guard/impact_guard.png","assets/epicfight/textures/gui/skills/guard/parrying.png","assets/wom/textures/gui/skills/dodge/precise_roll.png","assets/wom/textures/gui/skills/dodge/ender_step.png","assets/wom/textures/gui/skills/guard/counter_attack.png","assets/wom/textures/gui/skills/guard/perfect_bulwark.png","assets/wom/textures/gui/skills/guard/vengeful_parry.png")},
                "forgeworks_dimensions":{"assets/slrforge/textures/block/"+stem+".png":"32x32" for stem in ("forge_side","gem_cutting_station_side","mana_anvil_side","mana_pylon_base_side")},
                "forgeworks_baked_bindings":{"assets/slrforge/textures/block/"+stem+".png":"slrforge:fixture" for stem in ("forge_side","gem_cutting_station_side","mana_anvil_side","mana_pylon_base_side")},
                "slr_art_dimensions": {"assets/sololeveling/textures/screens/"+stem+".png":"64x64" for stem in ("icon_magicmissiles","icon_shadowstep","icon_telekinesis","icon_swordbeam","icon_slashfury","icon_groundslam")}, "active_pack_ids": ["file/HG-City-Architecture.zip","file/HG-City-Roads.zip","file/HG-Dungeon-Environments.zip","file/HG-SLR-Skill-Art.zip","file/HG-Forgeworks-Materials.zip","file/HG-EpicFight-Skill-Art.zip","file/HG-WoM-Skill-Art.zip","file/HG-HunterSociety-Office-Materials.zip"]},
            "icon_visible_cells": {"system_icon_atlas":25,"system_skill_textures":7},
            "native_sls_icons":{"version":"1.2.0","release":"1.2.2","jar_sha256":"04bbce31305aa29ee806eb88ebfa2f7c4a031f44a95ba824ddf366af50fa8d0b","resolved_skills":7,"donor_preserved":True,"unknown_fallback_preserved":True,
                "textures":["huntersgates:textures/appearance/skills/"+name+".png" for name in ("bone_barrage","shortcut","gaster_blaster","lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release")]},
            "native_sls_window":{"window":"com.nexs.sls.client.hud.SkillsWindow","native_access":True,
                "renderer_textures":["huntersgates:textures/appearance/skills/"+name+".png" for name in ("bone_barrage","shortcut","gaster_blaster")]},
            "observed_render_types": [0, 1, 2, 3, 4], "screenshots": {}, "checks": [
                "six original computer textures drawn", "society_art_original screenshot saved", "original computer fixture closed", "six replacement computer textures drawn", "society_art_active screenshot saved", "replacement computer fixture closed",
                "verify actual SLS resolver and native fallback",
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
                "native System remains locked before fixture grant", "temporary native System access and slots synchronized",
                "open actual native equipped skills window", "native equipped skills window draws three original icons",
                "native_sls_skills screenshot saved", "native equipped skills window closed", "original native System access restored",
                "all original System icon cells rendered", "system_icon_atlas screenshot saved", "all 25 icon cells contain visible artwork", "System icon fixture returns to gameplay",
                "all standalone skill textures rendered", "system_skill_textures screenshot saved", "all seven standalone skill textures contain visible artwork",
                "unawakened command rejects assignment", "native skills synchronize before System unlock",
                "combat off cannot cast", "survival cast consumes native mana", "cooldown repeat does not spend twice",
                "insufficient mana cannot create a cast", "second skill page synchronized", "shortcut moves to supported ground",
                "mantle buffs actual player attributes", "arc damages native-valid target", "family change clears mantle",
                "real damage event credits guard energy", "kinetic release damages target and spends charge",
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
                "phase native movement crosses solid wall", "phase restores native collision and gravity", "phase client collision restores"],
            "world_settings": {"creation_handoff": True, "owner_authorized": True, "implemented_editable": True,
                "planned_locked": True,
                "catalog_family_count": len(client.CATALOG["families"]),
                "planned_family_count": sum(not family.get("enabled", False) for family in client.CATALOG["families"]),
                "planned_rows_checked": 1 if any(not family.get("enabled", False) for family in client.CATALOG["families"]) else 0,
                "stale_rejected": True, "draft_preserved": True, "owner_packet_apply": True, "save_rejoin_verified": True,
                "selected_start_applied": True, "unique_owner_claim": True, "unique_competitor_rejected": True,
                "pages": ["AVAILABILITY", "AWAKENING", "MASTERY"], "creation_mastery_mode": "RESTRICTED",
                "applied_mastery_mode": "BALANCED", "creation_start_family": "sans", "base_revision": 1,
                "conflict_revision": 2, "applied_revision": 3, "saved_revision": 8, "reconnected_revision": 8},
            "npc_combat": {"family": "sans", "ability": "gaster_blaster", "normal_native_tick": True,
                "caster_entity_uuid": "11111111-1111-4111-8111-111111111111",
                "construct_uuid": "22222222-2222-4222-8222-222222222222",
                "native_fatigue_before": 0, "native_fatigue_after": 18, "native_skill_uses": 1,
                "target_health_before": 200, "target_health_after": 180},
            "npc_kinetic": {"family": "kinetic", "ability": "kinetic_release", "guard_source": "slr_hunter_ai_block",
                "actual_damage_event": True, "guard_event_canceled": True, "normal_native_tick": True,
                "transient_charge_cleared": True, "save_rejoin_verified": True,
                "caster_entity_uuid": "33333333-3333-4333-8333-333333333333",
                "target_entity_uuid": "44444444-4444-4444-8444-444444444444",
                "effect_uuid": "55555555-5555-4555-8555-555555555555",
                "incoming_damage": 12, "blocked_damage": 12, "guard_health_before": 100, "guard_health_after": 100,
                "energy_before": 0, "energy_after_guard": 6, "energy_after_release": 0,
                "defense_cooldown_after_guard": 24, "guard_game_tick": 100, "cast_game_tick": 101,
                "native_fatigue_before": 0, "native_fatigue_after": 10, "native_skill_uses": 1,
                "target_health_before": 200, "target_health_after": 193.1, "ability_ready_at": 201, "global_ready_at": 211},
            "countries": {"creation_handoff": True, "owner_authorized": True, "overview_paged": True,
                "own_migration_packet": True, "nationality_preserved": True, "no_migration_teleport": True,
                "stale_rejected": True, "draft_preserved": True, "owner_packet_apply": True,
                "diplomacy_packet_apply": True, "geometry_preserved": True, "save_rejoin_verified": True,
                "country_count": 7, "country_size": 2048, "regional_cities": 2, "nationality": 0, "residence": 1,
                "pages": ["OVERVIEW", "CITIES", "RANKINGS", "RELATIONS", "POLICY"],
                "base_revision": 1, "conflict_revision": 2, "applied_revision": 3, "saved_revision": 3, "reconnected_revision": 3},
            "npc_squad": {"group_id": "66666666-6666-4666-8666-666666666666",
                "caster_entity_uuid": "77777777-7777-4777-8777-777777777777",
                "ally_entity_uuid": "88888888-8888-4888-8888-888888888888",
                "target_entity_uuid": "99999999-9999-4999-8999-999999999999",
                "construct_uuid": "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa", "roles": ["Healer", "Tanker"],
                "family": "sans", "ability": "gaster_blaster", "normal_native_tick": True,
                "native_team_target_adopted": True, "native_heal_skill": "Heal Beam",
                "custom_cooldown_untouched_at_heal": True, "enemy_defeated": True,
                "no_manual_cast_or_resource_action": True, "native_resource_commit_observed":True, "native_skill_uses_after_heal": 1,
                "native_skill_uses_after_custom": 2, "native_fatigue_before": 0,
                "native_fatigue_after_heal": 8, "native_fatigue_after_custom": 24,
                "custom_resource_commit_observed": True, "native_fatigue_before_custom_commit": 6,
                "ally_health_before": 10, "ally_health_after_heal": 40, "ally_max_health": 100,
                "target_health_before": 8, "target_health_after": 0,
                "heal_game_tick": 100, "native_ready_after_heal": 130, "cast_game_tick": 132,
                "defeat_game_tick": 157, "ability_ready_at": 250, "custom_global_ready_at": 200,
                "damage_owner_uuid": "77777777-7777-4777-8777-777777777777",
                "target_type": "sololeveling:goblin_king", "native_loot_drop": True, "no_manual_reward_action": True,
                "loot_entity_uuid": "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb", "loot_item_id": "sololeveling:mana_crystal_a", "loot_count": 1,
                "corpse_cleared_naturally": True, "corpse_removal_reason": "KILLED", "corpse_clear_game_tick": 237,
                "loot_same_entity_after_corpse": True},
            "native_presentation": {"registered_ranks": ["SS", "SSS", "EX", "X"],
                "roster_registered_ranks": ["SS", "SSS", "EX", "X"], "native_functional_ranks": ["S"] * 4,
                "profile_ids": [f"10000000-0000-4000-8000-{index:012d}" for index in range(4)],
                "entity_ids": [f"20000000-0000-4000-8000-{index:012d}" for index in range(4)],
                "client_nameplates_synced": True, "packaged_skin_identity_preserved": True, "functional_rank_preserved": True,
                "hidden_state_not_published": True, "native_tablet_authorized": True, "native_roster_payload_received": True,
                "national_rankings_observed": True, "save_rejoin_verified": True, "restored_public_projection_verified": True,
                "native_roster_tab": "hunters", "country_id": 4, "national_registered_ranks": ["SS", "SSS", "EX", "X"]}}
        self.result["society_services"] = {"registration_packet": True, "auction_packet": True, "quote_before_payment": True,
            "service_packet": True, "owner_packet": True, "stale_rejected": True, "save_rejoin_verified": True,
            "claim_after_rejoin": True, "wallet_before": 10000, "wallet_after": 9650, "premium": 350,
            "saved_policy_revision": 2, "reconnected_policy_revision": 2, "returned_item_count": 1,
            "auction_uuid": "31111111-1111-4111-8111-111111111111", "contract_uuid": "32222222-2222-4222-8222-222222222222"}
        self.result["checks"] += ["Association packet registers actual native player", "auction packet preserves original item in escrow",
            "reviewing service quote leaves native gold untouched", "accepted service pays exactly one native premium",
            "society owner packet changes actual policy", "stale society packet preserves current policy",
            "society services survive actual reconnect", "claim after reconnect returns only original item"]
        for name in client.REQUIRED:
            frame = png_fixture_variant() if name in {"fx_animation_late","fx_color_reference","city_packs_active","city_interior_active","dungeon_omega_active","slr_art_active","forgeworks_art_active","epicfight_art_active","wom_art_active","society_art_active"} else data
            if name in client.COLOSSUS_MENU_PAGES:
                frame = png_fixture(list(client.COLOSSUS_MENU_PAGES).index(name) + 1)
            if name in client.SANS_EYE_CAPTURES:
                frame = png_fixture(client.SANS_EYE_CAPTURES.index(name) + 17)
            (self.evidence / (name + ".png")).write_bytes(frame)
            self.result["screenshots"][name] = {"filename": name + ".png", "width": 640, "height": 360,
                "client_actor_scale":2 if name in {"family_titan_1","family_titan_authority"} else 1,
                "sampled_colors": 120, "sha256": hashlib.sha256(frame).hexdigest(),"soul_state_marker":True}
        for key,ability in client.GALLERY.items():
            licensed=[s['model']for s in ability['operators']if s.get('model')]
            self.result['screenshots']['family_'+key]['licensed_creatures']=licensed
            self.result['family_render_audit'][key].extend(ability['family']+':licensed_creature_'+model for model in licensed)
            for step in ability['operators']:
                if step['type']=='formation'and step.get('behavior')=='armament':
                    expected=min(8,step['node_count'])if step.get('mode')=='dominion'else step['node_count']
                    self.result['family_gameplay'][key]['expected_armament_blades']=expected
                    for prefix in ('family_','flight_'):
                        if prefix+key not in self.result['screenshots']:continue
                        self.result['screenshots'][prefix+key].update({'armament_controller_uuid':'cccccccc-cccc-4ccc-8ccc-cccccccccccc',
                            'armament_blades':expected,'armament_flying':expected if prefix=='flight_'else 0})
                    self.result['family_render_audit'][key].extend([ability['family']+':armament_blades_'+str(expected),ability['family']+':armament_flying_'+str(expected)])
                    if step.get('mode')in {'guard','parry','escort','citadel','dominion'}:self.result['family_gameplay'][key]['real_hostile_interceptions']=1
                if step.get('behavior')=='arsenal_recall':
                    self.result['family_gameplay'][key].update({'recalled_controller_uuid':'cccccccc-cccc-4ccc-8ccc-cccccccccccc','recalled_blades':32})
                    self.result['screenshots']['family_'+key].update({'armament_controller_uuid':'cccccccc-cccc-4ccc-8ccc-cccccccccccc','armament_blades':32})
                if step['type']=='domain'and step.get('mode')=='ash':
                    self.result['family_render_audit'][key].append(ability['family']+':ash_veil')
                if step['type']=='field':
                    for prefix in ('family_','active_'):
                        self.result['screenshots'][prefix+key].update({'field_cells':step['node_count'],'active_field_cells':step['node_count']if prefix=='active_'else 0,'field_height':step.get('height',3)})
                    self.result['family_render_audit'][key].append(ability['family']+':active_field_cells_'+str(step['node_count']))
                    self.result['family_render_audit'][key].append(ability['family']+':animated_native_flame')
                if step.get('node_count',0)>0:
                    for prefix in ('family_','firing_'):
                        if prefix+key not in self.result['screenshots']:continue
                        self.result['screenshots'][prefix+key].update({'formation_nodes':step['node_count'],'formation_firing_nodes':step['node_count']if prefix=='firing_'else 0})
                        if step.get('behavior')=='absolute_judgment':
                            self.result['family_gameplay'][key]['autonomy']={'threats':1,'strongest_health':200,'maximum_constructs':8,'reserve_percent':25,'expected_nodes':6,'expected_bones':1,'expected_firing':3}
                            self.result['screenshots'][prefix+key].update({'formation_nodes':6,'formation_bone_nodes':1,'formation_firing_nodes':3 if prefix=='firing_'else 0})
        metric={'samples':30,'mean':20,'p50':20,'p95':25,'p99':30,'max':35}
        self.result['formation_performance']={key:{'visible_capacity':capacity,'max_visible':capacity,'max_firing':capacity,
            'production_casts':3,'controller_leaks':0,'native_mana_spent':100,'frame_ms':dict(metric),'firing_frame_ms':dict(metric),'server_tick_ms':dict(metric),
            'heap_max_bytes':4000000,'heap_before_bytes':1000000,'heap_after_bytes':1100000}for key,capacity in client.PERFORMANCE_CAPACITIES.items()}
        for key,(capacity,mode)in client.ARMAMENT_PERFORMANCE.items():
            self.result['formation_performance'][key].update({'max_active':capacity,'active_frame_ms':dict(metric),'presentation':'licensed_projected_weapons','activity_mode':mode})
        for name, page in client.SOCIETY_PAGES.items():
            self.result["screenshots"][name].update({"screen": "huntersgates_society", "page": page,
                "construct_kind": -2, "owner_authorized": True, "rows": 4,
                "result_status": "conflict" if name == "society_conflict" else "applied"})
        self.result["screenshots"]["npc_gaster_blaster"].update({"actor": "managed_native_npc",
            "construct_kind": 2, "construct_age": 26, "charge_ticks": 24, "beam_length": 24,
            "construct_uuid": self.result["npc_combat"]["construct_uuid"]})
        self.result["screenshots"]["npc_kinetic_release"].update({"actor": "managed_native_npc", "construct_kind": -3,
            "effect_uuid": self.result["npc_kinetic"]["effect_uuid"], "effect_style": 1,
            "effect_age": 3, "effect_lifetime": 12, "effect_radius": 5.5})
        for name, page in client.SETTINGS_PAGES.items():
            self.result["screenshots"][name].update({"screen": "huntersgates_settings", "page": page,
                "creation": name == "settings_creation", "construct_kind": -2,
                "result_status": "draft_applied" if name == "settings_creation" else "conflict" if name == "settings_conflict" else "loaded"})
        for name, page in client.COUNTRY_PAGES.items():
            self.result["screenshots"][name].update({"screen": "huntersgates_countries", "page": page,
                "creation": name == "countries_creation", "construct_kind": -2,
                "result_status": "draft_applied" if name == "countries_creation" else "conflict" if name == "countries_conflict"
                    else "applied" if name == "countries_policy" else "loaded"})
        self.result["screenshots"]["npc_squad_beam"].update({"actor": "managed_native_npc",
            "construct_kind": 2, "construct_age": 26, "charge_ticks": 24, "beam_length": 16,
            "construct_uuid": self.result["npc_squad"]["construct_uuid"]})
        for name in ("npc_squad_heal", "npc_squad_defeat"):
            self.result["screenshots"][name].update({"actor": "managed_native_squad", "construct_kind": -1,
                **{key: self.result["npc_squad"][key] for key in ("caster_entity_uuid", "ally_entity_uuid", "target_entity_uuid")}})
        self.result["screenshots"]["npc_squad_heal"]["ally_health"] = 40
        self.result["screenshots"]["npc_squad_loot"].update({"actor": "native_enemy_loot", "construct_kind": -4,
            "item_entity_uuid": self.result["npc_squad"]["loot_entity_uuid"], "item_id": "sololeveling:mana_crystal_a", "item_count": 1,
            "client_corpse_absent": True, "camera_type": "FIRST_PERSON", "item_camera_distance": 2.65,
            "item_player_distance": 2.25, "item_center_dot": 1.0})
        self.result["screenshots"]["native_registered_nameplates"].update({"actor": "managed_native_npcs", "construct_kind": -1,
            "visible_actor_count": 4, "entity_ids": self.result["native_presentation"]["entity_ids"], "registered_ranks": ["SS", "SSS", "EX", "X"]})
        self.result["screenshots"]["native_registered_roster"].update({"screen": "hunter_society_hub", "construct_kind": -2,
            "page": "hunters", "registered_ranks": ["SS", "SSS", "EX", "X"]})
        self.result["screenshots"]["countries_registered_rankings"].update({"country_id": 4, "displayed_registered_rank": "X"})
        menu = json.loads((Path(__file__).parent / "fixtures/sans_colossus_menu.json").read_text(encoding="utf-8"))
        for name, metadata in menu["screenshots"].items():
            self.result["screenshots"][name].update(metadata)
        self.result["checks"].extend(menu["checks"])
        self.result["rendered_frames"] = menu["rendered_frames"]
        eye = json.loads((Path(__file__).parent / "fixtures/sans_eye_acceptance.json").read_text(encoding="utf-8"))
        for name, metadata in eye["screenshots"].items():
            self.result["screenshots"][name].update(metadata)
        self.result["checks"].extend(eye["checks"])
        self.result["world_frames"] = max(self.result["world_frames"], eye["world_frames"])
        # Synthetic verifier fixture only, never a runtime acceptance receipt.
        if "sans_osteoforge" in client.GALLERY:
            forms=("SPEAR","STAFF","ECLIPSE","SPEAR")
            items={"SPEAR":"wom:agony","STAFF":"wom:netherite_staff","ECLIPSE":"wom:moonless"}
            for i,name in enumerate(client.OSTEOFORGE_CAPTURES):
                data=png_fixture(45+i)
                (self.evidence/(name+".png")).write_bytes(data)
                generation=i//2+1;form=forms[generation-1]
                phase={"owner":"11111111-1111-1111-1111-111111111111","source":"22222222-2222-2222-2222-222222222222",
                       "generation":generation,"form":form,"native_item":items[form],"phase":"morph" if i%2 else "held"}
                if i%2:phase["to"]=forms[generation]
                self.result["screenshots"][name]={"filename":name+".png","width":640,"height":360,"sampled_colors":120,
                    "sha256":hashlib.sha256(data).hexdigest(),"world_frame":100+i,"source_ability":"sans_osteoforge","family_phase":phase}
            self.result["family_render_audit"]["sans_osteoforge"]+=["sans:osteoforge_summon","sans:osteoforge_held_spear",
                "sans:osteoforge_held_staff","sans:osteoforge_held_eclipse","sans:osteoforge_morph"]
        self.save()

    def save(self):
        (self.evidence / "result.json").write_text(json.dumps(self.result), encoding="utf-8")

    def test_current_complete_evidence_passes_but_wrong_source_fails(self):
        self.assertEqual(client.verify(self.evidence, "abc123")["status"], "passed")
        with self.assertRaisesRegex(ValueError, "current source"):
            client.verify(self.evidence, "different")

    def test_actual_colossus_menu_acceptance_is_required(self):
        reopened = self.result["screenshots"]["probe_sans_gaster_colossus_menu_reopened"]
        reopened["family_screen"]["acceptance"]["selected_dismiss_packet"] = False
        self.save()
        with self.assertRaisesRegex(ValueError, "Colossus menu"):
            client.verify(self.evidence, "abc123")

    def test_rendered_eye_continuity_contract_is_required(self):
        frame = self.result["screenshots"]["probe_sans_twin_blasters_eye_always_on_end"]
        frame["family_phase"]["window"]["minimum_opacity"] = 0
        self.save()
        with self.assertRaisesRegex(ValueError, "Sans eye"):
            client.verify(self.evidence, "abc123")

    def test_rendered_eye_save_rejoin_contract_is_required(self):
        frame = self.result["screenshots"]["probe_sans_twin_blasters_eye_saved_rejoined"]
        frame["family_phase"]["save"]["server_player_changed"] = False
        self.save()
        with self.assertRaisesRegex(ValueError, "Sans eye"):
            client.verify(self.evidence, "abc123")

    def test_rendered_eye_hash_must_match_its_actual_png(self):
        source = "probe_sans_twin_blasters_eye_always_on_before"
        target = "probe_sans_twin_blasters_eye_always_on_after"
        (self.evidence / (target + ".png")).write_bytes((self.evidence / (source + ".png")).read_bytes())
        with self.assertRaisesRegex(ValueError, "hash|SHA|bytes|PNG|changed"):
            client.verify(self.evidence, "abc123")

    def test_colossus_menu_cannot_reuse_one_frame_for_different_tabs(self):
        source = "probe_sans_gaster_colossus_menu_roster"
        target = "probe_sans_gaster_colossus_menu_orders"
        (self.evidence / (target + ".png")).write_bytes((self.evidence / (source + ".png")).read_bytes())
        self.result["screenshots"][target]["sha256"] = self.result["screenshots"][source]["sha256"]
        self.save()
        with self.assertRaisesRegex(ValueError, "Colossus menu"):
            client.verify(self.evidence, "abc123")

    def test_society_requires_actual_money_item_and_rejoin_evidence(self):
        good = deepcopy(self.result)
        for field, bad in (("wallet_after", 10000), ("returned_item_count", 2), ("reconnected_policy_revision", 0),
                           ("quote_before_payment", False), ("save_rejoin_verified", False)):
            self.result = deepcopy(good); self.result["society_services"][field] = bad; self.save()
            with self.assertRaisesRegex(ValueError, "society"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(good); self.result["screenshots"]["society_conflict"]["result_status"] = "loaded"; self.save()
        with self.assertRaisesRegex(ValueError, "Society"):
            client.verify(self.evidence, "abc123")

    def test_failed_or_incomplete_run_cannot_pass(self):
        for status in ("running", "failed", "not_run"):
            self.result["status"] = status
            self.save()
            with self.assertRaises(ValueError):
                client.verify(self.evidence, "abc123")
        self.result["status"] = "passed"
        self.result["checks"].remove("family and native progress survive actual reconnect")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")

    def test_missing_render_type_or_beam_is_rejected(self):
        self.result["observed_render_types"] = [0, 1]
        self.save()
        with self.assertRaisesRegex(ValueError, "construct models"):
            client.verify(self.evidence, "abc123")
        self.result["observed_render_types"] = [0, 1, 2, 3, 4]
        del self.result["screenshots"]["gaster_beam"]
        self.save()
        with self.assertRaisesRegex(ValueError, "beam"):
            client.verify(self.evidence, "abc123")

    def test_appearance_editor_evidence_is_mandatory(self):
        self.result["checks"].remove("appearance editor receives authoritative save acknowledgment")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")
        self.result["checks"].append("appearance editor receives authoritative save acknowledgment")
        del self.result["screenshots"]["appearance_studio"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_effect_gallery_frames_are_required(self):
        del self.result["screenshots"]["fx_gallery_low"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_identical_animation_frames_are_rejected(self):
        early = (self.evidence / "fx_animation_early.png").read_bytes()
        (self.evidence / "fx_animation_late.png").write_bytes(early)
        self.result["screenshots"]["fx_animation_late"]["sha256"] = hashlib.sha256(early).hexdigest()
        self.save()
        with self.assertRaisesRegex(ValueError, "frames must differ"):
            client.verify(self.evidence, "abc123")

    def test_gate_warning_evidence_is_mandatory(self):
        self.result["checks"].remove("Low quality retains dungeon break markers")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")
        self.result["checks"].append("Low quality retains dungeon break markers")
        del self.result["screenshots"]["gate_gallery_break"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_omega_evidence_is_mandatory(self):
        self.result["checks"].remove("Omega emblem retained at Low quality")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")
        self.result["checks"].append("Omega emblem retained at Low quality")
        del self.result["screenshots"]["gate_gallery_omega_break"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_gate_inspection_evidence_is_mandatory(self):
        self.result["checks"].remove("gate inspector exposes exact reported snapshot")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")
        self.result["checks"].append("gate inspector exposes exact reported snapshot")
        del self.result["screenshots"]["gate_inspection_break"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_equipment_evidence_is_mandatory(self):
        self.result["checks"].remove("Low equipment ornament cores retained")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")
        self.result["checks"].append("Low equipment ornament cores retained")
        del self.result["screenshots"]["equipment_preview_shadow"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_equipment_layer_and_sweep_evidence_is_mandatory(self):
        self.result["checks"].remove("weapon sweep uses sampled base and tip")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")
        self.result["checks"].append("weapon sweep uses sampled base and tip")
        del self.result["screenshots"]["equipment_uv_sweep"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_city_resource_reload_evidence_is_mandatory(self):
        self.result["city_resource_packs"]["baked_road_facings"]=15
        self.save()
        with self.assertRaisesRegex(ValueError, "native city resource"):
            client.verify(self.evidence, "abc123")
        self.result["city_resource_packs"]["baked_road_facings"]=16
        self.result["city_resource_packs"]["baked_interior_faces"]=11
        self.save()
        with self.assertRaisesRegex(ValueError, "native city resource"):
            client.verify(self.evidence, "abc123")
        self.result["city_resource_packs"]["baked_interior_faces"]=12
        self.result["city_resource_packs"]["baked_dungeon_faces"]=39
        self.save()
        with self.assertRaisesRegex(ValueError, "native city resource"):
            client.verify(self.evidence, "abc123")
        self.result["city_resource_packs"]["baked_dungeon_faces"]=40
        self.result["city_resource_packs"]["restored"]=False
        self.save()
        with self.assertRaisesRegex(ValueError, "native city resource"):
            client.verify(self.evidence, "abc123")

    def test_flat_palette_requires_spatial_artwork_and_actual_resolver_evidence(self):
        self.result["screenshots"]["system_icon_atlas"]["sampled_colors"]=8
        self.save()
        self.assertEqual(client.verify(self.evidence,"abc123")["status"],"passed")
        self.result["icon_visible_cells"]["system_icon_atlas"]=24
        self.save()
        with self.assertRaisesRegex(ValueError,"per-cell"):
            client.verify(self.evidence,"abc123")
        self.result["icon_visible_cells"]["system_icon_atlas"]=25
        self.result["native_sls_icons"]["donor_preserved"]=False
        self.save()
        with self.assertRaisesRegex(ValueError,"native SLS resolver"):
            client.verify(self.evidence,"abc123")
        self.result["native_sls_icons"]["donor_preserved"]=True
        self.result["screenshots"]["city_vanilla"]["sampled_colors"]=8
        self.save()
        with self.assertRaisesRegex(ValueError,"Blank"):
            client.verify(self.evidence,"abc123")

    def test_native_window_and_exact_sls_file_pin_are_mandatory(self):
        self.result["native_sls_icons"]["jar_sha256"]="0"*64
        self.save()
        with self.assertRaisesRegex(ValueError,"native SLS resolver"):
            client.verify(self.evidence,"abc123")
        self.result["native_sls_icons"]["jar_sha256"]="04bbce31305aa29ee806eb88ebfa2f7c4a031f44a95ba824ddf366af50fa8d0b"
        self.result["native_sls_window"]["renderer_textures"].pop()
        self.save()
        with self.assertRaisesRegex(ValueError,"native equipped-window"):
            client.verify(self.evidence,"abc123")

    def test_society_flat_color_gallery_requires_six_actual_texture_matches(self):
        self.result["screenshots"]["society_art_original"]["sampled_colors"]=8
        self.save()
        self.assertEqual(client.verify(self.evidence,"abc123")["status"],"passed")
        self.result["society_visible_textures"]["society_art_active"]=5
        self.save()
        with self.assertRaisesRegex(ValueError,"computer texture pixels"):
            client.verify(self.evidence,"abc123")

    def test_iris_off_requires_real_runtime_identity_and_all_checkpoints(self):
        with self.assertRaisesRegex(ValueError,"shader-off checkpoint"):
            client.verify(self.evidence,"abc123",shader_mode="iris-off")
        shader={"mode":"iris-off","iris_loaded":True,"sodium_loaded":True,"oculus_loaded":False,
                "iris_version":"1.8.12-snapshot+mc1.21.1-local","sodium_version":"0.6.13+mc1.21.1",
                "shaders_enabled":False,"shader_pack_in_use":False,"runtime_pins_verified":True}
        self.result["shader_environment"]=dict(shader)
        self.result["shader_checkpoints"]={stage:dict(shader) for stage in ["title","joined","reconnected","packs-active","packs-restored","completed"]}
        self.result["checks"]+=["verify actual renderer environment at title","verify actual renderer environment after join",
                "verify actual renderer environment after reconnect","verify actual renderer environment after resource activation",
                "verify actual renderer environment after resource restoration","verify actual renderer environment at completion"]
        self.save()
        self.assertEqual(client.verify(self.evidence,"abc123",shader_mode="iris-off")["status"],"passed")
        for stage in ("joined","packs-active","completed"):
            self.result["shader_checkpoints"][stage]["shader_pack_in_use"]=True
            self.save()
            with self.assertRaisesRegex(ValueError,"shader-off checkpoint"):
                client.verify(self.evidence,"abc123",shader_mode="iris-off")
            self.result["shader_checkpoints"][stage]["shader_pack_in_use"]=False
        self.result["shader_environment"]["runtime_pins_verified"]=False
        self.save()
        with self.assertRaisesRegex(ValueError,"shader-off checkpoint"):
            client.verify(self.evidence,"abc123",shader_mode="iris-off")

    def test_active_shader_modes_require_exact_pack_pipeline_and_rendered_frames(self):
        lock=json.loads((client.ROOT/"addon/shader-test.lock.json").read_text())
        mods={item["role"]:item for item in lock["artifacts"]}
        stages=["title","joined","reconnected","packs-active","packs-restored","completed"]
        frames=["frame/"+name for name in ("gaster_blaster","gaster_beam","shortcut","reconnected",
                "fx_color_reference","fx_gallery_low","fx_gallery_cinematic","fx_animation_early","gate_gallery_omega_break","city_packs_active","city_packs_restored")]
        self.result["checks"]+=["verify actual renderer environment at title","verify actual renderer environment after join",
                "verify actual renderer environment after reconnect","verify actual renderer environment after resource activation",
                "verify actual renderer environment after resource restoration","verify actual renderer environment at completion"]
        for mode in ("complementary","photon"):
            with self.subTest(mode=mode):
                shader={"mode":mode,"iris_loaded":True,"sodium_loaded":True,"oculus_loaded":False,
                        "iris_version":mods["iris"]["declared_version"],"sodium_version":mods["sodium"]["declared_version"],
                        "shaders_enabled":True,"shader_pack_in_use":True,"runtime_pins_verified":True,
                        "shader_pack_name":mods[mode]["filename"],"shader_pack_sha256":mods[mode]["sha256"],"fallback":False,
                        "shader_test_profile":"sh-skylight-off" if mode=="photon" else "original-settings"}
                self.result["shader_environment"]=dict(shader)
                receipts={stage:dict(shader) for stage in stages+frames}
                receipts["title"]["shader_pack_in_use"]=False
                self.result["shader_checkpoints"]=receipts
                self.save()
                self.assertEqual(client.verify(self.evidence,"abc123",shader_mode=mode)["status"],"passed")
                for stage,field,value in (
                        ("title","fallback",True),("joined","shader_pack_in_use",False),
                        ("reconnected","shader_pack_name","other.zip"),
                        ("packs-restored","shader_pack_sha256","0"*64),
                        ("frame/gaster_beam","shader_pack_in_use",False),
                        ("frame/gate_gallery_omega_break","fallback",True)):
                    original=receipts[stage][field]
                    receipts[stage][field]=value
                    self.save()
                    with self.assertRaisesRegex(ValueError,"shader-active checkpoint"):
                        client.verify(self.evidence,"abc123",shader_mode=mode)
                    receipts[stage][field]=original
                missing=receipts.pop("frame/shortcut")
                self.save()
                with self.assertRaisesRegex(ValueError,"shader-active checkpoint"):
                    client.verify(self.evidence,"abc123",shader_mode=mode)
                receipts["frame/shortcut"]=missing

    def test_shader_toggle_requires_independent_ordered_off_on_receipts(self):
        # Start from genuine verifier-shaped active shader evidence, then add
        # distinct hashed PNG fixtures for the native round-trip contract.
        lock=json.loads((client.ROOT/"addon/shader-test.lock.json").read_text())
        mods={item["role"]:item for item in lock["artifacts"]}
        mode="complementary"
        shader={"mode":mode,"iris_loaded":True,"sodium_loaded":True,"oculus_loaded":False,
                "iris_version":mods["iris"]["declared_version"],"sodium_version":mods["sodium"]["declared_version"],
                "shaders_enabled":True,"shader_pack_in_use":True,"runtime_pins_verified":True,
                "shader_pack_name":mods[mode]["filename"],"shader_pack_sha256":mods[mode]["sha256"],"fallback":False,
                        "shader_test_profile":"sh-skylight-off" if mode=="photon" else "original-settings"}
        stages=["title","joined","reconnected","packs-active","packs-restored","completed"]
        stages.extend("frame/"+name for name in ("gaster_blaster","gaster_beam","shortcut","reconnected",
            "fx_color_reference","fx_gallery_low","fx_gallery_cinematic","fx_animation_early","gate_gallery_omega_break","city_packs_active","city_packs_restored"))
        self.result["shader_environment"]=dict(shader)
        self.result["shader_checkpoints"]={stage:dict(shader) for stage in stages}
        self.result["checks"]+=["verify actual renderer environment at title","verify actual renderer environment after join",
                "verify actual renderer environment after reconnect","verify actual renderer environment after resource activation",
                "verify actual renderer environment after resource restoration","verify actual renderer environment at completion"]
        self.save()
        self.assertEqual(client.verify(self.evidence,"abc123",shader_mode=mode)["status"],"passed")
        with self.assertRaisesRegex(ValueError,"shader toggle screenshot"):
            client.verify(self.evidence,"abc123",shader_mode=mode,require_shader_toggle=True)
        self.result["checks"]+=sorted(client.TOGGLE_CHECKS)
        receipts={}
        for index,name in enumerate(client.TOGGLE_FRAMES):
            data=png_fixture_variant() if index==1 else png_fixture()
            (self.evidence/(name+".png")).write_bytes(data)
            self.result["screenshots"][name]={"filename":name+".png","width":640,"height":360,
                    "sampled_colors":120,"sha256":hashlib.sha256(data).hexdigest(),"world_frame":200+index*5}
            receipt=dict(shader,selected_pack_name=shader["shader_pack_name"])
            if index==1:receipt.update(shaders_enabled=False,shader_pack_in_use=False,shader_pack_name="(off)")
            receipts["frame/"+name]=receipt
        self.result["shader_toggle_checkpoints"]=receipts
        for name in ("fx_gallery_shader_before_toggle","fx_gallery_shader_restored"):
            self.result["shader_gallery_color_evidence"][name]={"upper_red":40,"lower_cyan":40}
        self.save()
        self.assertEqual(client.verify(self.evidence,"abc123",shader_mode=mode,require_shader_toggle=True)["status"],"passed")
        off="frame/"+client.TOGGLE_FRAMES[1]
        on="frame/"+client.TOGGLE_FRAMES[2]
        for stage,field,value in ((off,"shader_pack_in_use",True),(off,"selected_pack_name","wrong.zip"),
                (on,"fallback",True),(on,"shader_pack_sha256","0"*64)):
            old=receipts[stage][field]
            receipts[stage][field]=value
            self.save()
            with self.assertRaisesRegex(ValueError,"Wrong shader toggle"):
                client.verify(self.evidence,"abc123",shader_mode=mode,require_shader_toggle=True)
            receipts[stage][field]=old
        last=self.result["screenshots"][client.TOGGLE_FRAMES[2]]
        last["world_frame"]=200
        self.save()
        with self.assertRaisesRegex(ValueError,"ordered world frames"):
            client.verify(self.evidence,"abc123",shader_mode=mode,require_shader_toggle=True)
        last["world_frame"]=210
        removed="verify restored shader retains world pack order quality and expired effects"
        self.result["checks"].remove(removed)
        self.save()
        with self.assertRaisesRegex(ValueError,"state-preservation"):
            client.verify(self.evidence,"abc123",shader_mode=mode,require_shader_toggle=True)
        with self.assertRaisesRegex(ValueError,"requires an active"):
            client.verify(self.evidence,"abc123",shader_mode="iris-off",require_shader_toggle=True)

    def test_society_material_and_shader_baseline_are_mandatory(self):
        self.result["city_resource_packs"]["protected_computer_images"]=2
        self.save()
        with self.assertRaisesRegex(ValueError,"Hunter Society"):
            client.verify(self.evidence,"abc123")
        self.result["city_resource_packs"]["protected_computer_images"]=3
        self.result["shader_environment"]["iris_loaded"]=True
        self.save()
        with self.assertRaisesRegex(ValueError,"no-shader baseline"):
            client.verify(self.evidence,"abc123")

    def test_combat_art_evidence_is_mandatory(self):
        self.result["city_resource_packs"]["restored_combat_art"]=9
        self.save()
        with self.assertRaisesRegex(ValueError,"combat artwork"):
            client.verify(self.evidence,"abc123")
        self.result["city_resource_packs"]["restored_combat_art"]=10
        self.result["city_resource_packs"]["combat_art_dimensions"].pop("assets/epicfight/textures/gui/skills/dodge/roll.png")
        self.save()
        with self.assertRaisesRegex(ValueError,"combat artwork"):
            client.verify(self.evidence,"abc123")

    def test_forgeworks_material_evidence_is_mandatory(self):
        self.result["city_resource_packs"]["restored_forgeworks_art"]=3
        self.save()
        with self.assertRaisesRegex(ValueError,"Forgeworks material"):
            client.verify(self.evidence,"abc123")
        self.result["city_resource_packs"]["restored_forgeworks_art"]=4
        self.result["city_resource_packs"]["forgeworks_baked_bindings"].pop("assets/slrforge/textures/block/forge_side.png")
        self.save()
        with self.assertRaisesRegex(ValueError,"Forgeworks material"):
            client.verify(self.evidence,"abc123")

    def test_slr_compatibility_art_evidence_is_mandatory(self):
        self.result["city_resource_packs"]["restored_slr_art"]=5
        self.save()
        with self.assertRaisesRegex(ValueError,"SLR artwork"):
            client.verify(self.evidence,"abc123")
        self.result["city_resource_packs"]["restored_slr_art"]=6
        self.result["city_resource_packs"]["slr_art_dimensions"]["assets/sololeveling/textures/screens/icon_magicmissiles.png"]="0x0"
        self.save()
        with self.assertRaisesRegex(ValueError,"SLR artwork"):
            client.verify(self.evidence,"abc123")

    def test_standalone_skill_texture_evidence_is_mandatory(self):
        self.result["checks"].remove("all seven standalone skill textures contain visible artwork")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")
        self.result["checks"].append("all seven standalone skill textures contain visible artwork")
        del self.result["screenshots"]["system_skill_textures"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_system_icon_atlas_evidence_is_mandatory(self):
        self.result["checks"].remove("all 25 icon cells contain visible artwork")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")
        self.result["checks"].append("all 25 icon cells contain visible artwork")
        del self.result["screenshots"]["system_icon_atlas"]
        self.save()
        with self.assertRaisesRegex(ValueError, "missing"):
            client.verify(self.evidence, "abc123")

    def test_altered_image_and_unexpected_path_are_rejected(self):
        path = self.evidence / "gaster_blaster.png"
        path.write_bytes(path.read_bytes() + b"changed")
        with self.assertRaisesRegex(ValueError, "hash"):
            client.verify(self.evidence, "abc123")
        self.result["screenshots"]["gaster_blaster"]["filename"] = "../outside.png"
        self.save()
        with self.assertRaisesRegex(ValueError, "path"):
            client.verify(self.evidence, "abc123")

    def test_catalogue_entries_and_cooldowns_are_not_render_evidence(self):
        key=next(iter(client.GALLERY))
        del self.result["family_render_audit"][key];self.save()
        with self.assertRaisesRegex(ValueError,"production renderer"):client.verify(self.evidence,"abc123")
        self.result["family_render_audit"][key]=[client.GALLERY[key]["family"]+":effect_4"]
        self.result["family_native_casts"].remove(key);self.save()
        with self.assertRaisesRegex(ValueError,"native skill"):client.verify(self.evidence,"abc123")

    def test_no_effect_cast_and_sigil_without_summon_are_rejected(self):
        key=next(iter(client.GALLERY));self.result["family_gameplay"][key]["mana_after"]=1000;self.save()
        with self.assertRaisesRegex(ValueError,"accepted gameplay"):client.verify(self.evidence,"abc123")
        self.result["family_gameplay"][key]["mana_after"]=900
        summon=next(key for key,a in client.GALLERY.items() if any(s["type"]=="summon" for s in a["operators"]))
        del self.result["family_native_models"][summon];self.save()
        with self.assertRaisesRegex(ValueError,"summon model"):client.verify(self.evidence,"abc123")

    def test_transformation_requires_actual_client_scale(self):
        self.result["screenshots"]["family_titan_1"]["client_actor_scale"]=1;self.save()
        with self.assertRaisesRegex(ValueError,"transformation scale"):client.verify(self.evidence,"abc123")

    def test_defensive_cost_and_visuals_do_not_prove_interception(self):
        key=next(key for key,a in client.GALLERY.items()if any(s.get('behavior','offense')!='offense'for s in a['operators']))
        self.result['family_gameplay'][key]['real_hostile_interceptions']=0;self.save()
        with self.assertRaisesRegex(ValueError,'actual hostile interception'):client.verify(self.evidence,'abc123')

    def test_squad_resources_require_native_action_boundary_observation(self):
        self.result['npc_squad']['native_resource_commit_observed']=False;self.save()
        with self.assertRaisesRegex(ValueError,'shared timing'):client.verify(self.evidence,'abc123')

    def test_partial_formation_render_is_not_full_capacity_evidence(self):
        self.result['screenshots']['firing_sans_judgment_rain']['formation_firing_nodes']=32;self.save()
        with self.assertRaisesRegex(ValueError,'every configured skull'):client.verify(self.evidence,'abc123')

    def test_weapon_frames_require_full_geometry_and_the_same_controller_in_flight(self):
        original=deepcopy(self.result)
        for name,field,value in (('family_arsenal_skyfall','armament_blades',32),
                                 ('flight_arsenal_guided_volley','armament_flying',0),
                                 ('flight_arsenal_guided_volley','armament_controller_uuid','dddddddd-dddd-4ddd-8ddd-dddddddddddd')):
            self.result=deepcopy(original);self.result['screenshots'][name][field]=value;self.save()
            with self.subTest(field=field),self.assertRaisesRegex(ValueError,'Weapon'):client.verify(self.evidence,'abc123')

    def test_weapon_performance_cannot_label_a_guard_as_firing_or_omit_an_allocation(self):
        original=deepcopy(self.result)
        for mutate in (lambda d:d['formation_performance']['arsenal_blade_guard'].update(activity_mode='flight'),
                       lambda d:d['formation_performance']['arsenal_skyfall'].update(max_active=32),
                       lambda d:d['formation_performance']['arsenal_infinite_blade_dominion'].pop('active_frame_ms')):
            self.result=deepcopy(original);mutate(self.result);self.save()
            with self.assertRaisesRegex(ValueError,'performance|Performance'):client.verify(self.evidence,'abc123')

    def test_recall_requires_a_matching_rearranged_owned_allocation(self):
        self.result['family_gameplay']['arsenal_recall']['recalled_controller_uuid']='dddddddd-dddd-4ddd-8ddd-dddddddddddd';self.save()
        with self.assertRaisesRegex(ValueError,'Recall frame'):client.verify(self.evidence,'abc123')

    def test_field_height_accepts_network_quantization_but_rejects_a_wrong_column(self):
        key='fire_firebreak'
        for prefix in ('family_','active_'):
            self.result['screenshots'][prefix+key]['field_height']=round(2.8*4096)/4096
        self.save();self.assertEqual(client.verify(self.evidence,'abc123')['status'],'passed')
        for invalid in (2.6,float('nan'),True):
            self.result['screenshots']['active_'+key]['field_height']=invalid;self.save()
            with self.subTest(height=invalid),self.assertRaisesRegex(ValueError,'column height'):client.verify(self.evidence,'abc123')

    def test_ash_requires_its_authored_cloud_renderer(self):
        self.result['family_render_audit']['fire_ash_veil'].remove('fire:ash_veil');self.save()
        with self.assertRaisesRegex(ValueError,'ash-cloud'):client.verify(self.evidence,'abc123')

    def test_performance_requires_the_actual_full_capacity_and_finite_measurements(self):
        original=deepcopy(self.result)
        for mutate in (
            lambda d:d['formation_performance'].pop('sans_judgment_rain'),
            lambda d:d['formation_performance']['sans_judgment_rain'].update(max_firing=32),
            lambda d:d['formation_performance']['sans_blaster_wall'].update(controller_leaks=1),
            lambda d:d['formation_performance']['gaster_blaster']['frame_ms'].update(p95=float('nan')),
            lambda d:d['formation_performance']['sans_blaster_tunnel']['server_tick_ms'].update(samples=0),
        ):
            self.result=deepcopy(original);mutate(self.result);self.save()
            with self.assertRaisesRegex(ValueError,'[Pp]erformance'):client.verify(self.evidence,expected='abc123')

    def test_summon_type_and_generic_sigil_do_not_prove_licensed_creature_rendering(self):
        key='ten_shadows_round_deer';self.result['screenshots']['family_'+key]['licensed_creatures']=[];self.save()
        with self.assertRaisesRegex(ValueError,'licensed creature geometry'):client.verify(self.evidence,expected='abc123')

    def test_control_state_and_generic_tether_are_not_licensed_soul_marker_evidence(self):
        self.result['screenshots']['family_sans_blue_soul']['soul_state_marker']=False;self.save()
        with self.assertRaisesRegex(ValueError,'mechanical soul-state marker'):client.verify(self.evidence,'abc123')

    def test_diagnostics_are_bounded_and_scrubbed(self):
        logs = self.root / "logs"
        logs.mkdir()
        (logs / "latest.log").write_text("old line\n" * 50000 + "access_token=secret-value --accessToken, game-token admin@example.com 127.0.0.1\n")
        (self.root / "accounts.json").write_text("never copy this")
        client.collect(self.root, self.evidence)
        diagnostic = self.evidence / "diagnostic-latest.log.txt"
        text = diagnostic.read_text()
        self.assertLessEqual(diagnostic.stat().st_size, 270000)
        self.assertNotIn("secret-value", text)
        self.assertNotIn("game-token", text)
        self.assertNotIn("admin@example.com", text)
        self.assertNotIn("127.0.0.1", text)
        self.assertFalse((self.evidence / "accounts.json").exists())

    def test_missing_compatibility_mod_or_invalid_beam_cannot_pass(self):
        self.result["compatibility_mods"]["wom"]=False;self.save()
        with self.assertRaisesRegex(ValueError,"Weapons of Miracles"):client.verify(self.evidence,"abc123")
        self.result["compatibility_mods"]["wom"]=True
        self.result["observed_beam_geometry"]["direction"]=[float("nan"),0,1];self.save()
        with self.assertRaisesRegex(ValueError,"beam geometry"):client.verify(self.evidence,"abc123")

    def test_npc_capture_requires_damage_cost_and_matching_server_construct(self):
        original = deepcopy(self.result)
        for field, value in (("native_fatigue_after", 0), ("native_skill_uses", 2),
                             ("target_health_after", 200), ("normal_native_tick", False)):
            self.result = deepcopy(original)
            self.result["npc_combat"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "NPC"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        self.result["screenshots"]["npc_gaster_blaster"]["construct_uuid"] = original["npc_combat"]["caster_entity_uuid"]
        self.save()
        with self.assertRaisesRegex(ValueError, "NPC"):
            client.verify(self.evidence, "abc123")
        for field, value in (("construct_age", 8), ("beam_length", 0)):
            self.result = deepcopy(original)
            self.result["screenshots"]["npc_gaster_blaster"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "NPC"):
                client.verify(self.evidence, "abc123")


    def test_kinetic_npc_requires_real_guard_charge_cost_and_native_cooldowns(self):
        original = deepcopy(self.result)
        for field, value in (("actual_damage_event", False), ("guard_event_canceled", False),
                             ("guard_source", "damage_canceled"), ("normal_native_tick", False),
                             ("energy_before", 1), ("energy_after_guard", 40), ("energy_after_release", 1),
                             ("blocked_damage", float("nan")), ("guard_health_after", 99),
                             ("defense_cooldown_after_guard", 0), ("native_fatigue_after", 0),
                             ("native_skill_uses", 2), ("target_health_after", 200),
                             ("ability_ready_at", 101), ("global_ready_at", 101),
                             ("transient_charge_cleared", False), ("save_rejoin_verified", False)):
            self.result = deepcopy(original)
            self.result["npc_kinetic"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Kinetic NPC"):
                client.verify(self.evidence, "abc123")

    def test_kinetic_npc_frame_must_match_an_owned_live_wave(self):
        original = deepcopy(self.result)
        for field, value in (("effect_uuid", original["npc_kinetic"]["caster_entity_uuid"]),
                             ("effect_style", 0), ("effect_age", 0), ("effect_age", 12),
                             ("effect_lifetime", 3), ("effect_radius", 6), ("effect_radius", float("nan"))):
            self.result = deepcopy(original)
            self.result["screenshots"]["npc_kinetic_release"][field] = value
            self.save()
            with self.subTest(field=field, value=value), self.assertRaisesRegex(ValueError, "Kinetic NPC"):
                client.verify(self.evidence, "abc123")

    def test_world_settings_require_authority_conflict_and_persistence(self):
        original = deepcopy(self.result)
        for field, value in (("creation_handoff", False), ("owner_packet_apply", False),
                             ("draft_preserved", False), ("selected_start_applied", False),
                             ("unique_owner_claim", False), ("unique_competitor_rejected", False),
                             ("reconnected_revision", 1), ("pages", ["AVAILABILITY"])):
            self.result = deepcopy(original)
            self.result["world_settings"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "world settings"):
                client.verify(self.evidence, "abc123")

    def test_world_settings_frames_must_show_real_pages_and_conflict(self):
        original = deepcopy(self.result)
        for name, field, value in (("settings_creation", "creation", False),
                                   ("settings_mastery", "page", "AVAILABILITY"),
                                   ("settings_conflict", "result_status", "applied")):
            self.result = deepcopy(original)
            self.result["screenshots"][name][field] = value
            self.save()
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "World settings"):
                client.verify(self.evidence, "abc123")

    def test_country_evidence_requires_real_mutation_conflict_geometry_and_rejoin(self):
        original = deepcopy(self.result)
        for field, value in (("creation_handoff", False), ("own_migration_packet", False),
                             ("nationality_preserved", False), ("no_migration_teleport", False),
                             ("geometry_preserved", False), ("draft_preserved", False),
                             ("owner_packet_apply", False), ("diplomacy_packet_apply", False),
                             ("reconnected_revision", 4), ("residence", 0), ("country_count", 8)):
            self.result = deepcopy(original)
            self.result["countries"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Country"):
                client.verify(self.evidence, "abc123")

    def test_country_frames_require_actual_pages_and_acknowledged_changes(self):
        original = deepcopy(self.result)
        for name, field, value in (("countries_creation", "creation", False),
                                   ("countries_rankings", "screen", "huntersgates_settings"),
                                   ("countries_policy", "result_status", "loaded"),
                                   ("countries_conflict", "result_status", "applied")):
            self.result = deepcopy(original)
            self.result["screenshots"][name][field] = value
            self.save()
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "Country"):
                client.verify(self.evidence, "abc123")

    def test_squad_requires_actual_heal_native_delay_and_attributed_defeat(self):
        original = deepcopy(self.result)
        for field, value in (("native_team_target_adopted", False), ("native_heal_skill", "test heal"),
                             ("ally_health_after_heal", 10), ("cast_game_tick", 129),
                             ("custom_cooldown_untouched_at_heal", False), ("native_skill_uses_after_custom", 3),
                             ("native_skill_uses_after_heal", True),
                             ("native_fatigue_after_custom", 0), ("custom_resource_commit_observed",False),
                             ("native_fatigue_before_custom_commit",24), ("target_health_after", 1),
                             ("damage_owner_uuid", original["npc_squad"]["ally_entity_uuid"])):
            self.result = deepcopy(original)
            self.result["npc_squad"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Native squad"):
                client.verify(self.evidence, "abc123")

    def test_squad_frames_require_matching_actors_live_beam_and_synced_heal(self):
        original = deepcopy(self.result)
        for name, field, value in (("npc_squad_beam", "construct_uuid", original["npc_squad"]["caster_entity_uuid"]),
                                   ("npc_squad_beam", "construct_age", 1), ("npc_squad_beam", "beam_length", 0),
                                   ("npc_squad_heal", "ally_health", 10),
                                   ("npc_squad_defeat", "target_entity_uuid", original["npc_squad"]["ally_entity_uuid"])):
            self.result = deepcopy(original)
            self.result["screenshots"][name][field] = value
            self.save()
            with self.subTest(name=name, field=field), self.assertRaisesRegex(ValueError, "Native squad"):
                client.verify(self.evidence, "abc123")

    def test_squad_native_loot_requires_actual_drop_and_matching_frame(self):
        original = deepcopy(self.result)
        for field, value in (("native_loot_drop", False), ("no_manual_reward_action", False),
                             ("target_type", "minecraft:husk"), ("loot_item_id", "minecraft:diamond"),
                             ("loot_count", 0), ("loot_entity_uuid", original["npc_squad"]["caster_entity_uuid"])):
            self.result = deepcopy(original)
            self.result["npc_squad"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Native squad loot"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        self.result["screenshots"]["npc_squad_loot"]["item_entity_uuid"] = original["npc_squad"]["target_entity_uuid"]
        self.save()
        with self.assertRaisesRegex(ValueError, "Native squad loot"):
            client.verify(self.evidence, "abc123")

    def test_squad_loot_rejects_corpse_occlusion_and_distant_or_pickup_views(self):
        original = deepcopy(self.result)
        for field, value in (("corpse_cleared_naturally", False), ("corpse_removal_reason", "DISCARDED"),
                             ("loot_same_entity_after_corpse", False), ("corpse_clear_game_tick", 157)):
            self.result = deepcopy(original)
            self.result["npc_squad"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Native squad loot"):
                client.verify(self.evidence, "abc123")
        for field, value in (("client_corpse_absent", False), ("camera_type", "THIRD_PERSON_BACK"),
                             ("item_camera_distance", 8), ("item_camera_distance", float("nan")),
                             ("item_player_distance", 1), ("item_center_dot", .5)):
            self.result = deepcopy(original)
            self.result["screenshots"]["npc_squad_loot"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Native squad loot"):
                client.verify(self.evidence, "abc123")

    def test_public_native_rank_evidence_requires_real_viewers_and_saved_identities(self):
        original = deepcopy(self.result)
        for field, value in (("client_nameplates_synced", False), ("packaged_skin_identity_preserved", False),
                             ("native_tablet_authorized", False), ("hidden_state_not_published", False),
                             ("save_rejoin_verified", False), ("native_functional_ranks", ["X"] * 4),
                             ("roster_registered_ranks", ["X"] * 4), ("national_registered_ranks", [])):
            self.result = deepcopy(original)
            self.result["native_presentation"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Native presentation"):
                client.verify(self.evidence, "abc123")

    def test_public_native_rank_frames_require_visible_actors_and_registered_pages(self):
        original = deepcopy(self.result)
        for name, field, value in (("native_registered_nameplates", "visible_actor_count", 3),
                                   ("native_registered_nameplates", "registered_ranks", ["X"] * 4),
                                   ("native_registered_roster", "screen", "huntersgates_settings"),
                                   ("native_registered_roster", "page", "debug"),
                                   ("countries_registered_rankings", "displayed_registered_rank", "S")):
            self.result = deepcopy(original)
            self.result["screenshots"][name][field] = value
            self.save()
            with self.subTest(name=name, field=field), self.assertRaisesRegex(ValueError, "Native presentation"):
                client.verify(self.evidence, "abc123")


if __name__ == "__main__":
    unittest.main()
