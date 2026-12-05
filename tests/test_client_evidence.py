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
from test_sans_remote_evidence import receipt as synthetic_remote_receipt
from osteoforge_fixtures import receipt as synthetic_osteoforge_receipt
from interface_journey_fixtures import add_interface_journeys
from tournament_enrollment_fixtures import add_tournament_enrollment


SOCIETY_CREATION_CHECKS = (
    "open mature Society fixture creation settings",
    "mature Society fixture uses actual creation editor",
    "select explicit Legacy baseline for mature Society services",
    "apply mature Society fixture creation baseline",
    "mature Society fixture returns to native creation",
    "create configured disposable world",
    "singleplayer joined",
    "actual native owner retained explicit Legacy fixture choice",
)


def add_sequential_barrage(result):
    """Synthetic parser inputs only; never submitted as rendered-game acceptance."""
    key = "sans_blaster_barrage"
    native = {"schema": 1, "source_ability": key, "catalog_sha256": client.CATALOG_SHA,
              "controller_uuid": "a0000000-0000-4000-8000-000000000001",
              "owner_uuid": "a0000000-0000-4000-8000-000000000002",
              "native_event_uuid": "a0000000-0000-4000-8000-000000000003",
              "cast_session_uuid": "a0000000-0000-4000-8000-000000000004",
              "world": "minecraft:overworld", "native_cast_tick": 1000, "native_paid": 100,
              "payment_kind": "PLAYER_MANA", "borrowed": False, "expected_nodes": 8,
              "mode": "sequential", "charge_ticks": 24, "duration_ticks": 16, "firing_gap": 2,
              "created_in_native_invocation": True, "commit_observed": True}
    identities = {field: native[field] for field in ("controller_uuid", "owner_uuid", "native_event_uuid", "source_ability")}
    observed = [dict(identities, index=index, audit_frame=110 + 2 * index, local_age=24,
                     formation_age=24 + 2 * index, charge_ticks=24, beam_length=32, submitted_vertices=96)
                for index in range(8)]
    result["sequential_barrage"] = dict(native, armed_frame=100, last_observed_frame=124, complete=True, nodes=observed)
    result.setdefault("family_gameplay", {}).setdefault(key, {})["native_formation"] = dict(native)
    captures = result.setdefault("screenshots", {})
    captures.setdefault("family_" + key, {})["formation_nodes"] = 8
    rows = [dict(observed[index], audit_frame=114, local_age=28 - 2 * index, formation_age=28) for index in range(3)]
    captures.setdefault("firing_" + key, {}).update({
        "source_ability": key, "render_component": "formation_firing", "construct_age": 28,
        "formation_nodes": 8, "formation_firing_nodes": 3,
        "sequential_formation": dict(identities, catalog_sha256=client.CATALOG_SHA, audit_frame=114, nodes=rows)})
    result.setdefault("family_render_audit", {}).setdefault(key, []).extend(["sans:formation_nodes_8", "sans:formation_firing_3"])
    result.setdefault("checks", []).extend([
        "observe original sequential Barrage invocation", "gallery native input sans_blaster_barrage",
        "gallery native cast sans_blaster_barrage", "gallery beam firing sans_blaster_barrage",
        "gallery all sequential firing nodes sans_blaster_barrage", "retain sequential Barrage render coverage"])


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
            "monster_response": {"native_escape_observed": True, "public_association_card_rendered": True,
                "dispatch_review_dismissed": True, "owner_dispatch_packet": True, "native_request_consumed": True,
                "dispatch_outcome": "DISPATCHED", "additional_hunters": 2, "physical_responders": 2,
                "response_scene_isolated": True, "owner_recall_packet": True,
                "withdrawal_held_for_debrief": True, "withdrawn_hunters": 2,
                "picker_positive_native_projection": True, "picker_review_dismissed": True,
                "scheduler_owned_incident": True, "native_debrief_released": True,
                "picker_controlled_primary": True, "picker_background_restored": True,
                "picker_initial_roster": 5, "picker_initial_power": 400, "picker_required_power": 5000,
                "picker_native_candidate_count": 2},
            "monster_society": {"rendered_species": list(client.MONSTER_SPECIES), "distinct_species_models": True, "exceptional_model_rendered": True,
                "owner_found_command": True, "owner_projection_command": True, "save_rejoin_verified": True,
                "same_survivor_identity": True, "injury_retained_after_reprojection": True, "saved_health_fraction": .75},
            "compatibility_mods": {"epicfight": True, "wom": True}, "observed_beam_geometry": {"length": 24, "direction": [0, 0, 1]},
            "observed_render_types": [0, 1, 2, 3, 4], "family_native_casts":list(client.GALLERY),
            "family_gameplay":{key:{"mana_before":1000,"mana_after":900,"evolution_eligible":True,"base_scale":1,"real_hostile_interceptions":1} for key in client.GALLERY},
            "family_probe_checks":{key:["Synthetic unit-test fixture for the family probe contract"]
                for key,ability in client.GALLERY.items() if any(step['type']=='extension' for step in ability['operators'])},
            "family_qualification_fixtures":{key:{"setup":"synthetic_earned_state","progression_playthrough":False,
                "new_transcendent_qualified":True,"master_certificates":6,"transcendence_trial_certified":True,
                "true_authority_qualified":False,"god_qualified":False,"native_state_preserved":True}
                for key in client.NEW_TRANSCENDENT_FIXTURE_ROOTS & client.GALLERY.keys()},
            "family_native_models":{key:[s["entity"] for s in a["operators"] if s["type"]=="summon"] for key,a in client.GALLERY.items()},
            "family_render_audit":{key:[a["family"]+":effect_4",a["family"]+":beam_firing",a['family']+':mechanical_soul_state'] for key,a in client.GALLERY.items()},
            # Synthetic parser receipt; the real producer records this only after owner UI selection and native join.
            "society_creation_baseline":{"selection":"actual_owner_creation_ui", "mode":"LEGACY", "era_policy_present":False},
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
                *SOCIETY_CREATION_CHECKS,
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
                "guild_member_mark_preserved": True, "guild_member_mark": " • [HG public rank fixture]",
                "hidden_state_not_published": True, "native_tablet_authorized": True, "native_roster_payload_received": True,
                "national_rankings_observed": True, "save_rejoin_verified": True, "restored_public_projection_verified": True,
                "native_roster_tab": "hunters", "country_id": 4, "national_registered_ranks": ["SS", "SSS", "EX", "X"]}}
        # Synthetic identity metadata for verifier rejection tests, never a native portrait capture.
        presentation = self.result["native_presentation"]
        presentation.update({"dossier_native_portrait": True,
            "dossier_profile_uuid": presentation["profile_ids"][-1],
            "dossier_entity_uuid": presentation["entity_ids"][-1],
            "dossier_skin_key": "synthetic/native/skin"})
        self.result["society_services"] = {"registration_packet": True, "auction_packet": True, "quote_before_payment": True,
            "service_packet": True, "owner_packet": True, "stale_rejected": True, "save_rejoin_verified": True,
            "claim_after_rejoin": True, "wallet_before": 10000, "wallet_after": 9650, "premium": 350,
            "saved_policy_revision": 2, "reconnected_policy_revision": 2, "returned_item_count": 1,
            "auction_uuid": "31111111-1111-4111-8111-111111111111", "contract_uuid": "32222222-2222-4222-8222-222222222222",
            "comparison_auction_uuid": "33333333-3333-4333-8333-333333333333", "comparison_escrow_verified": True,
            "comparison_read_only": True, "comparison_returned_count": 1,
            "contract_read_only": True, "contract_ends": 12, "contract_retainer": 0}
        self.result["tournaments"] = {"arena_packet": True, "create_packet": True, "enter_packet": True,
            "withdraw_packet": True, "wallet_before": 10000, "wallet_after": 10000,
            "license_country": 5, "venue_country": 5, "entry_preflight": True, "physical_venue_ready": True,
            "client_cap_packet": True, "client_clear_packet": True, "reconnect_refill_after_proof": True,
            "client_match_uuid": "43333333-3333-4333-8333-333333333333",
            "uncapped_mana": 11000, "uncapped_intelligence": 100, "spent_mana": 275,
            "limited_client": {"maximum_mana": 1000, "effective_intelligence": 5, "hud_mana": 1000, "mana": 275, "speed": .12},
            "restored_client": {"maximum_mana": 11000, "effective_intelligence": 100, "hud_mana": 11000, "mana": 275, "speed": .6},
            "arena_uuid": "41111111-1111-4111-8111-111111111111", "event_uuid": "42222222-2222-4222-8222-222222222222"}
        for stage in ("prepared_ranks", "entered_ranks"):
            self.result["tournaments"][stage] = {"actual_rank": "S", "registered_rank": "S",
                "hunter_rank": 6, "previous_rank": 6, "rank_number": 6, "level": 1, "system_player": False}
        self.result["checks"] += ["tournament arena packet creates actual organizer record",
            "native rank ascension finishes before arena capture",
            "physical tournament arena geometry reaches the client", "tournament_arena screenshot saved",
            "tournament creation packet opens actual training bracket",
            "tournament entry packet enrolls actual player without new gold",
            "tournament withdrawal releases entry without minting prizes",
            "native tournament limiter reaches the real client",
            "native client APIs and HUD remain limited after refresh",
            "end isolated limiter without restoring spent native mana",
            "native tournament limiter clear reaches the real client",
            "native client clear restores maxima without a mana refill",
            "restore isolated client limiter fixture equipment and regeneration",
            "refill independent reconnect combat after limiter proof"]
        self.result["checks"] += ["Association packet registers actual native player", "auction packet preserves original item in escrow",
            "reviewing service quote leaves native gold untouched", "accepted service pays exactly one native premium",
            "society owner packet changes actual policy", "stale society packet preserves current policy",
            "society services survive actual reconnect", "claim after reconnect returns only original item"]
        spawn_entities = {
            "D": ("huntersgates:green_slime", "huntersgates:orc_warrior"),
            "C": ("sololeveling:skeleton_warrior", "sololeveling:skeleton_brute"),
            "B": ("sololeveling:mini_gem_golem", "sololeveling:gem_golem"),
            "A": ("huntersgates:orc_warrior", "huntersgates:young_dragon"),
            "S": ("sololeveling:demon_knight", "sololeveling:cerberus"),
        }
        trials = []
        for rank, dungeon, threat, level, size, ores in (
                ("D", "ore_gallery_trial", 2, 2, [15, 7, 13], {"argentite": 6}),
                ("C", "mithril_crypt_trial", 3, 12, [19, 9, 19], {"argentite": 4, "mithril": 6}),
                ("B", "adamantite_vault_trial", 4, 25, [23, 11, 21], {"mithril": 6, "adamantite": 8}),
                ("A", "orichalcum_den_trial", 5, 45, [27, 15, 25], {"adamantite": 6, "orichalcum": 10}),
                ("S", "aetherium_vault_trial", 6, 70, [29, 13, 27], {"orichalcum": 8, "aetherium": 10})):
            trials.append({"rank": rank, "definition": "huntersgates:" + dungeon,
                "dimension": "sololeveling:dungeon_dimension_" + rank.lower(), "native_rank": threat,
                "template": "huntersgates:gates/" + dungeon.removesuffix("_trial"), "structure_size": size,
                "effective_level": level, "native_generator": True, "encounters": 2, "spawn_markers": 3,
                "cold_site_before_generation": True, "explicit_level_override": False,
                "automatic_ore_blocks": sum(ores.values()), "native_loot_types_checked": len(ores),
                "ore_counts": {"huntersgates:" + metal + "_ore": count for metal, count in ores.items()},
                "no_refill": True, "actual_portal_entry": False})
            markers = []
            for index, role in enumerate(("normal", "normal", "boss")):
                width, height, depth = (1, 2, 1)
                if role == "boss":
                    width, height, depth = {"B": (1.5, 4.5, 1.5), "S": (9.0, 10.5, 9.0)}.get(rank, (1, 2, 1))
                markers.append({"encounter": "test/" + role, "marker": "marker_" + str(index),
                    "entity": spawn_entities[rank][1 if role == "boss" else 0], "role": role,
                    "applied_level": level, "width": width, "height": height, "depth": depth,
                    "collision_free": True})
            trials[-1]["native_spawn_fit"] = {"native_adapter_spawn_fit": True, "spawned_markers": 3,
                "normal_spawned": 2, "boss_spawned": 1, "markers": markers,
                "encounters_unchanged": True, "spawned_entities_removed": True, "natural_waves": False}
        self.result["phase6_native_ore_trial"] = {**trials[0], "ranked_trials": trials,
            "all_five_ranked_trials_generated": True}
        self.result["checks"].append("actual SLR generators allocate exact D-S ore budgets without refill")
        self.result["checks"].append("actual upper-rank Expansion gate binding and native layout survey")
        self.result["phase6_expansion_layouts"] = [
            {"rank":rank,"threat":threat,"dungeon":dungeon,"dimension":"sololeveling:dungeon_dimension_s",
             "gate_uuid":f"00000000-0000-4000-8000-{threat:012d}","requested_seed":81273+threat,
             "native_gate_binding":True,"destination_loaded":True,"native_preview":True,
             "room_count":2,"connection_count":1,
             "room_geometry":[{"structureId":"slrdungeons:fixture_room","definitionId":"slrdungeons:fixture_normal","role":"normal"},
                              {"structureId":"slrdungeons:fixture_boss","definitionId":"slrdungeons:fixture_boss","role":"boss"}],
             "ore_face_survey":[{"definition":"slrdungeons:fixture_normal","template":"slrdungeons:fixture_room",
                 "size":[17,9,17],"status":"surveyed","anchor":[8,4,8],"palette_count":1,"protected_count":2,
                 "candidate_count":1,"faces":[{"pos":[4,3,4],"facing":"EAST"}],"placement_approved":False}],
             "template_capacity_samples":[{"seed":81273+threat+1009*i,"rooms":2,"normal_rooms":1,
                 "supported_rooms":1,"candidate_blocks":32,"quota":sum(client.UPPER_OUTCROP_QUOTAS[rank].values()),
                 "sufficient":True,"live_placement":False} for i in range(4)],
             "instances_unchanged":True,"receipts_unchanged":True,"gate_removed":True,
             "actual_portal_entry":False,"physical_ore_placement":False}
            for rank,(threat,dungeon) in client.UPPER_EXPANSION_PILOTS.items()]
        self.result["phase6_curios_artifacts"] = {
            "version":"9.5.1+1.21.1","ring_slots":2,"necklace_slots":1,"ring_charges_after":5,
            "second_ring_charges_after":6,"pendant_charges_after":7,"regeneration_cooldown_ticks":1800,
            "guardian_cooldown_ticks":900,"native_slot_validation":True,"authenticated_player_command":True,
            "unequipped_denied":True,"equipped_copy_denied":True,"hand_copy_denied":True,
            "main_hand_preserved":True,"aegis_equipped_activation":True,"aegis_token_rotated":True,
            "aegis_stale_copy_denied":True,"aegis_duplicate_mint_denied":True,
            "aegis_unequipped_denied":True,"aegis_world_cooldown_denied":True,
            "aegis_cooldown_ticks":3600,"back_slots":1,"cloak_charges_after":3,"cloak_cooldown_ticks":1800,
            "cloak_equipped_activation":True,"cloak_slot_validation":True,"cloak_hand_copy_denied":True,"cloak_unequipped_denied":True,
            "aegis_frame_only_denied":True,"aegis_core_consumed":True,"aegis_discovery_fixture":True,"aegis_live_discovery":False,"actual_reconnect":False,
            "mana_heart_equipped_activation":True,"mana_heart_slot_validation":True,"mana_heart_full_denied":True,
            "mana_heart_unequipped_denied":True,"mana_heart_hand_copy_denied":True,
            "mana_heart_charges_after":4,"mana_heart_cooldown_ticks":2400,
            "catalog_slot_validated_count":55,"catalog_equipped_activation":True,"catalog_unequipped_denied":True,
            "catalog_variant_cooldown_denied":True,"catalog_charges_after":7,"catalog_cooldown_ticks":900}
        self.result["checks"].append("actual Curios equipped artifact activation and shared cooldown")
        self.result["phase6_upper_generated_ores"] = [
            {"rank":rank,"dungeon":client.UPPER_EXPANSION_PILOTS[rank][1],
             "dimension":"sololeveling:dungeon_dimension_s","gate_uuid":f"30000000-0000-4000-8000-{i:012d}",
             "instance_uuid":f"40000000-0000-4000-8000-{i:012d}","native_generator":True,
             "explicit_observer":True,"automatic_gate_entry":False,"actual_survival_break":False,
             "ore_counts":{"huntersgates:"+m+"_ore":n for m,n in quota.items()},
             "remaining_ores":{"huntersgates:"+m+"_ore":n-1 for m,n in quota.items()},
             "native_loot_types_checked":len(quota),"one_receipt":True,"no_refill":True}
            for i,(rank,quota) in enumerate(client.UPPER_OUTCROP_QUOTAS.items(),1)]
        self.result["checks"].append("native upper generation and explicit finite outcrop allocator replay")
        self.result["phase6_upper_outcrops"] = [
            {"rank":rank,"dungeon":client.UPPER_EXPANSION_PILOTS[rank][1],
             "dimension":"sololeveling:dungeon_dimension_s","native_threat":client.UPPER_EXPANSION_PILOTS[rank][0],
             "gate_uuid":f"10000000-0000-4000-8000-{i:012d}","instance_uuid":f"20000000-0000-4000-8000-{i:012d}",
             "native_entry":True,"society_solo_confirmed":True,"physical_outcrops":True,"automatic_blocks":sum(quota.values()),
             "ore_counts":{"huntersgates:"+m+"_ore":n for m,n in quota.items()},
             "raw_mined":{"huntersgates:raw_"+m:1 for m in quota},
             "remaining_ores":{"huntersgates:"+m+"_ore":n-1 for m,n in quota.items()},
             "one_receipt":True,"native_completion_unchanged":True,"survival_break":True,
             "actual_return_portal":False,"save_rejoin":False,"native_binding_cleared":True,"society_raid_finished":True}
            for i,(rank,quota) in enumerate(client.UPPER_OUTCROP_QUOTAS.items(),1)]
        self.result["checks"] += ["upper native "+rank+" "+step for rank in client.UPPER_OUTCROP_QUOTAS
            for step in ("begin gate entry","native Society prompt","native Solo confirmation","automatic outcrops and survival extraction","Society raid cleanup")]
        self.result["phase6_live_ore_trial"] = {"native_generator": True, "live_native_waves": 2,
            "normal_deaths": 2, "boss_deaths": 1, "slime_materials": 2, "orc_materials": 1,
            "actual_player_block_break": True, "native_completed": True, "native_return_portal": True,
            "actual_portal_entry": False}
        self.result["checks"] += ["enter generated native ore-trial fixture in survival",
            "native trigger independently spawns two slimes before boss",
            "real survival-player ore break and native first-wave deaths",
            "native delayed Orc wave and terminal completion", "native return portal and finite mined deposit"]
        self.result["phase6_ranked_live_trials"] = []
        for trial in trials:
            rank=trial["rank"]
            normal,boss=spawn_entities[rank]
            metals=trial["ore_counts"]
            materials={"D":{"huntersgates:slime_residue":2,"huntersgates:orc_war_sigil":1},
                       "A":{"huntersgates:orc_war_sigil":2,"huntersgates:young_dragon_scale":1}}.get(rank,{})
            self.result["phase6_ranked_live_trials"].append({
                "rank":rank,"definition":trial["definition"],"dimension":trial["dimension"],
                "effective_level":trial["effective_level"],"normal_entity":normal,"boss_entity":boss,
                "native_generator":True,"live_native_waves":2,"normal_deaths":2,"boss_deaths":1,
                "actual_player_block_break":True,"native_completed":True,"native_return_portal":True,
                "actual_portal_entry":False,"controlled_combat_damage":True,
                "raw_mined":{"huntersgates:raw_"+ore.split(":")[1].removesuffix("_ore"):1 for ore in metals},
                "remaining_ores":{ore:count-1 for ore,count in metals.items()},"species_materials":materials})
        self.result["checks"] += ["ranked live "+rank+" "+stage for rank in ("C","B","A","S")
                                  for stage in client.RANKED_LIVE_STAGES]
        gate_id, player_id, mandate = ("41111111-1111-4111-8111-111111111111",
                                      "42222222-2222-4222-8222-222222222222", "43333333-3333-4333-8333-333333333333")
        rule = {"gate_uuid": gate_id, "dimension": "minecraft:overworld", "country": 4,
                "restriction": "ASSOCIATION", "mandate": mandate, "issued_cycle": 7}
        grant = {"gate_uuid": gate_id, "dimension": "minecraft:overworld", "recipient": player_id,
                 "mode": "BOTH", "authority": "ASSOCIATION", "issuer": mandate, "country": 4,
                 "mandate": mandate, "issued_cycle": 7, "expires_cycle": 8}
        self.result["gate_access"] = {key: True for key in (
            "active_recognized_license", "owner_authorized", "government_configured", "government_granted",
            "government_revoked", "public_cleared", "association_self_permit", "authenticated_commands",
            "no_currency_change", "no_membership_change", "no_registration_change", "no_inventory_change",
            "native_owner_unchanged", "gate_entity_reloaded", "save_rejoin_verified", "status_feedback_received",
            "client_gate_synced", "fixture_cleaned")}
        self.result["gate_access"].update({"player_uuid": player_id, "gate_uuid": gate_id,
            "reconnected_gate_uuid": gate_id, "gate_dimension": "minecraft:overworld", "country_id": 4,
            "license_country": 1, "command_permission_level": 0, "command_count": 10, "government_duration": 3,
            "wallet_before": 9650, "wallet_after_commands": 9650, "wallet_after_rejoin": 9650, "wallet_after_cleanup": 9650,
            "saved_rule": rule, "saved_grant": grant, "reconnected_rule": deepcopy(rule), "reconnected_grant": deepcopy(grant),
            "reconnected_cycle": 7, "reconnected_permit_active": True, "status_message_count": 6})
        lifecycle = ["owner gate commands prepare persisted entry permissions", "save native progress before reconnect",
            "save and disconnect actual singleplayer session", "world fully disconnected", "reopen saved test world",
            "saved singleplayer rejoins", "society services survive actual reconnect", "gate access survives actual reconnect",
            "show restored gate status through real command", "connected client receives restored gate status",
            "gate_access_status screenshot saved", "clean gate command fixture without changing native ownership"]
        self.result["checks"] = [name for name in self.result["checks"] if name not in lifecycle] + lifecycle
        self.result["checks"] += sorted(client.OPERATIONS_CHECKS)
        self.result["checks"] += ["auction comparison item through real client packet", "two exact items remain in native escrow",
            "both authorized comparison previews received", "verify comparison mode", "resize exact comparison to desktop scale",
            "market comparison preserves both exact lots and native wallet",
            "comparison item returns once without disturbing original escrow"]
        self.result["checks"] += ["open actual native quote detail record", "verify service quote actions remain local",
            "native quote reader does not charge wallet", "open actual purchased native contract details",
            "verify actual contract offers cancellation", "review contract cancellation without submission",
            "native contract detail and dismissed review conserve wallet and terms"]
        self.result["phone"] = {key: True for key in ("main_hand_use", "off_hand_use", "authenticated_payload",
            "non_pausing", "foreign_denied", "malformed_denied", "owner_rejoined", "fixture_restored")}
        self.result["phone"].update({"native_wallet": 10000, "map_sites": 7})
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
            if name in client.FLAT_DASHBOARDS:
                self.result["screenshots"][name].update({"dashboard_contrast_cells": 24,
                    "dashboard_contrast_rows": 6, "dashboard_contrast_columns": 8})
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
        for name, comparing in client.MARKET_INSPECTION_FRAMES.items():
            self.result["screenshots"][name].update({"screen": "huntersgates_market_inspection", "construct_kind": -2,
                "comparison": comparing, "comparison_count": 1, "selected_lot": self.result["society_services"]["auction_uuid"],
                "comparison_lot": self.result["society_services"]["comparison_auction_uuid"],
                "item_type": "minecraft:diamond_sword", "comparison_type": "minecraft:diamond_sword",
                "damage": 87, "comparison_damage": 31, "reserve": 1_000_000_000, "comparison_reserve": 999_999_999,
                "side_by_side": comparing, "gui_width": 960 if name.endswith("_wide") else 480,
                "gui_height": 540 if name.endswith("_wide") else 270})
        self.result["checks"] += ["open actual personal academy qualification", "verify no unearned certificates",
            "personal course reader leaves enrollment and certificates unchanged"]
        for name, certificates in client.PLAYER_ACADEMY_FRAMES.items():
            self.result["screenshots"][name].update({"screen": "huntersgates_player_academy", "construct_kind": -2,
                "ready": True, "certificates": certificates, "certificate_count": 0, "enrolled": False,
                "progress": 0, "required": 1, "can_exam": False, "snapshot_day": 5})
        for name, (kind, actions) in client.SERVICE_RECORD_FRAMES.items():
            quote = kind == "QUOTE"
            self.result["screenshots"][name].update({"screen": "huntersgates_service_record", "construct_kind": -2,
                "record_id": "quote-fixture" if quote else self.result["society_services"]["contract_uuid"],
                "record_kind": kind, "snapshot_day": 5, "actions": actions, "ready": True,
                "offered_actions": 2 if quote else 1, "quote_gold": 350 if quote else -1, "quote_days": 7 if quote else -1,
                "contract_status": "" if quote else "ACTIVE", "contract_ends": -1 if quote else 12,
                "contract_retainer": -1 if quote else 0})
        for name, page in client.PHONE_LIFECYCLE_PAGES.items():
            wide = name == "phone_market_wide"
            self.result["screenshots"][name].update({"screen": "huntersgates_phone", "page": page,
                "construct_kind": -2, "non_pausing": True, "gui_width": 960 if wide else 320,
                "gui_height": 540 if wide else 240, "civic_ready": True, "civic_font_loaded": True,
                "selected_tab_highlight": True, "desktop_phone": wide, "visible_line_capacity": 15 if wide else 3,
                "gui_scale": 0 if name == "phone_map_auto" else 1 if wide else 2})
        self.result["screenshots"]["phone_regional_map"].update({"screen": "huntersgates_phone_regional_map",
            "construct_kind": -2, "non_pausing": True, "civic_ready": True, "civic_font_loaded": True,
            "gui_scale": 2, "gui_width": 480, "gui_height": 270, "site_count": 7, "selected_site": 0})
        # Synthetic verifier inputs only, never actual Minecraft evidence.
        for index, (name, (details, confirming)) in enumerate(client.OPERATIONS_PAGES.items()):
            settled = name in {"society_command_dispatch_receipt", "society_command_live_details", "society_command_recall_review"}
            withdrawn = name == "society_command_recall_receipt"
            picker = name in {"society_command_hunter_picker", "society_command_hunter_picker_review"}
            self.result["screenshots"][name].update({"screen": "huntersgates_incident_live_operations",
                "construct_kind": -2, "details": details, "confirming_dispatch": confirming,
                "confirming_recall": name == "society_command_recall_review",
                "hunter_picker": picker,
                "command_feedback": "NONE" if picker or name in {"society_command_live_terrain",
                    "society_command_dispatch_review"} else "ACCEPTED",
                "picker_candidates": 2 if picker else 0,
                "picker_visible_rows": 2 if picker else 0,
                "picker_first_index": 0,
                "picker_selected_index": 1 if picker else -1,
                "picker_page": 0,
                "picker_pages": 1 if picker else 0,
                "picker_selected": picker,
                "picker_request_available": picker,
                "terrain_samples": 50, "physical_responders": 2 if settled else 0, "on_map_responders": 2 if settled else 0,
                "sampled_tick": 100 + index, "dispatch_status": "WITHDRAWN" if withdrawn else "DISPATCHED" if settled else "READY",
                "assigned_hunters": 2 if settled else 0, "withdrawn_hunters": 2 if withdrawn else 0})
        self.result["screenshots"]["gate_access_status"].update({"actor": "native_gate_command_status", "construct_kind": -1,
            "gate_uuid": gate_id, "status_feedback_received": True, "client_gate_synced": True})
        for key in client.BEAMS:
            ability=client.GALLERY[key]
            step=next(s for s in ability["operators"] if s["type"]=="beam")
            sans=ability["family"]=="sans"
            self.result["screenshots"]["firing_"+key].update({"source_ability":key,
                "construct_kind":2 if sans else 4,"construct_age":step.get("charge_ticks",16),
                "beam_length":step.get("range",24),"render_component":"formation_firing" if client.formation_steps(ability) else "legacy_construct_2" if sans else "beam_firing"})
        self.result["checks"] += ["native modern vitals and first skill page actually render",
            "native modern vitals and second skill page actually render",
            "actual native equipped abilities menu and scoped font", "switch actual native equipped menu to second page",
            "native equipped menu retains second page and font",
            "opening native skill pages preserves actual equipment and combat mode",
            "restore original native custom HUD preference", "restore original native legacy HUD preference"]
        for name, page in client.NATIVE_COMBAT_FRAMES.items():
            self.result["screenshots"][name].update({"construct_kind": -1, "native_skill_page": page,
                "native_skill_strips": 1, "native_vital_bars": 2, "native_scoped_font": True,
                "native_state_matches": True, "native_hud_values": {"hp": 20, "max_hp": 20, "mp": 100, "max_mp": 1000},
                "native_skill_badges": {"1":"huntersgates:bone_barrage"} if page==1 else {"16":"huntersgates:gaster_blaster"}})
        for name, page in client.NATIVE_EQUIPPED_FRAMES.items():
            self.result["screenshots"][name].update({"construct_kind": -2, "screen": "sololeveling_equipped_abilities",
                "native_skill_page": page, "native_scoped_font": True, "native_menu_instance": True})
        for name, page in client.SOCIETY_PAGES.items():
            self.result["screenshots"][name].update({"screen": "huntersgates_society", "page": page,
                "construct_kind": -2, "owner_authorized": True, "rows": 4,
                "result_status": "conflict" if name == "society_conflict" else "applied"})
        self.result["screenshots"]["tournament_arena"].update({"arena_uuid": self.result["tournaments"]["arena_uuid"],
            "camera_type": "FIRST_PERSON", "world_geometry_verified": True, "construct_kind": -1,
            "venue_center_dot": 1.0,
            "announcements_clear": True, "native_announcement_state": {"active": False, "queued": 0,
                "clear_ticks": 10, "clear_world_frames": 4}})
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
        self.result["screenshots"]["settings_mastery_wide"].update({
            "desktop_inspector": True, "dense_rows": True, "gui_width": 960, "gui_height": 540})
        for name, page in client.COUNTRY_PAGES.items():
            self.result["screenshots"][name].update({"screen": "huntersgates_countries", "page": page,
                "creation": name == "countries_creation", "construct_kind": -2,
                "result_status": "draft_applied" if name == "countries_creation" else "conflict" if name == "countries_conflict"
                    else "applied" if name == "countries_policy" else "loaded"})
        for name, flag in (("countries_overview_wide", "desktop_directory"),
                           ("society_overview_wide", "desktop_sidebar"),
                           ("society_tournaments_wide", "desktop_sidebar"),
                           ("hunter_tablet_home_wide", "desktop_apps")):
            self.result["screenshots"][name].update({flag: True, "gui_width": 960, "gui_height": 540})
        self.result["screenshots"]["countries_overview_wide"]["national_dashboard"] = True
        self.result["screenshots"]["society_overview_wide"]["dashboard_metrics"] = True
        for name, desktop in (("hunter_tablet_home", False), ("hunter_tablet_home_wide", True)):
            self.result["screenshots"][name].update({"screen": "huntersgates_tablet", "page": "HOME",
                "construct_kind": -2, "desktop_apps": desktop, "framed_app_grid": True,
                "home_records_loaded": True, "public_report_count": 0, "compact_identity_strip": not desktop,
                "gui_width": 960 if desktop else 480, "gui_height": 540 if desktop else 270})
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
        self.result["screenshots"].setdefault("society_hunter_dossier", {}).update({
            "screen": "huntersgates_society_details", "construct_kind": -2,
            "native_portrait": True, "portrait_profile": presentation["profile_ids"][-1],
            "portrait_entity": presentation["entity_ids"][-1], "portrait_skin": "synthetic/native/skin"})
        for name, framed, width, height, scale in (
                ("native_registered_roster", True, 480, 270, 222/270),
                ("native_registered_roster_wide", True, 960, 540, 492/540),
                ("native_registered_roster_full_size", False, 480, 270, 1.0),
                ("native_registered_roster_original_default", False, 480, 270, 1.0)):
            self.result["screenshots"][name].update({"screen": "hunter_society_hub", "construct_kind": -2,
                "page": "hunters", "registered_ranks": ["SS", "SSS", "EX", "X"],
                "native_frame_drawn": framed, "native_frame_scale": scale, "gui_width": width, "gui_height": height,
                "native_theme_surfaces": 20 if framed else 0, "native_theme_labels": 6 if framed else 0})
        for name in ("home", "operations", "emergency", "market", "rankings"):
            self.result["screenshots"]["native_tab_" + name].update({"screen": "hunter_society_hub",
                "construct_kind": -2, "page": name, "native_frame_drawn": True, "native_frame_scale": 222/270,
                "gui_width": 480, "gui_height": 270, "native_theme_surfaces": 12, "native_theme_labels": 4})
        self.result["screenshots"]["countries_registered_rankings"].update({"country_id": 4, "displayed_registered_rank": "X"})
        self.result["checks"] += sorted(client.PHONE_CHECKS)
        for name,page in client.PHONE_PAGES.items():
            self.result["screenshots"][name].update({"screen":"huntersgates_phone","page":page,
                "gui_width":480,"gui_height":270,"construct_kind":-2})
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
        # Shared synthetic full-receipt fixture: retain the PNG bytes/hashes
        # written above while adding the two distinct paid warning/firing pairs.
        # These parser inputs never stand in for actual Minecraft acceptance.
        if "sans_gaster_constellation" in client.GALLERY:
            remote = synthetic_remote_receipt()
            for name, metadata in remote["screenshots"].items():
                self.result["screenshots"][name].update({key: value for key, value in metadata.items() if key != "sha256"})
            self.result["world_frames"] = max(self.result["world_frames"], remote["world_frames"])
        # Synthetic verifier fixture only, never a runtime acceptance receipt.
        if "sans_osteoforge" in client.GALLERY:
            osteoforge=synthetic_osteoforge_receipt()
            for i,(name,metadata) in enumerate(osteoforge["screenshots"].items()):
                data=png_fixture(45+i)
                (self.evidence/(name+".png")).write_bytes(data)
                self.result["screenshots"][name]=dict(metadata,filename=name+".png",width=640,height=360,sampled_colors=120,
                    sha256=hashlib.sha256(data).hexdigest())
            self.result["family_render_audit"]["sans_osteoforge"]+=osteoforge["family_render_audit"]["sans_osteoforge"]
        add_interface_journeys(self.result)
        add_tournament_enrollment(self.result)
        add_sequential_barrage(self.result)
        # Synthetic protocol inputs for verifier rejection tests; these counters
        # and health values are not actual rendered-gameplay evidence.
        diagnostics = self.result["capture_diagnostics"] = {}
        for name, capture in self.result["screenshots"].items():
            capture.setdefault("construct_kind", -1)
            capture.setdefault("construct_age", 0)
            capture.setdefault("world_frame", 100)
            diagnostics[name] = {"construct_kind": capture["construct_kind"], "frames_considered": 3,
                "frame_limit": 20_000, "saturated": False, "captured": True,
                "first_rejection_counts": {"WORLD_SETTLING": 2}, "last_rejection": "WORLD_SETTLING",
                "minimum_construct_age": 0, "max_construct_age": capture["construct_age"],
                "max_source_client_age": -1, "max_source_server_age": -1,
                "max_visible_source_client_age": -1, "source_draw_frames": 0, "source_visible_frames": 0}
        for index, key in enumerate(sorted(client.PROJECTILES), 1):
            self.result["family_gameplay"][key].update({
                "projectile_target_uuid": f"40000000-0000-4000-8000-{index:012d}",
                "projectile_target_distance": 16, "target_health_before": 200, "target_health_after": 190,
                "target_damaged": True})
            self.result["checks"] += [prefix + key for prefix in (
                "gallery native cast ", "gallery real render ", "gallery real projectile damages target ")]
            name = "family_" + key
            kind = 0 if client.GALLERY[key]["family"] == "sans" else 3
            self.result["screenshots"][name].update({"construct_kind": kind, "construct_age": 3})
            diagnostics[name].update({"construct_kind": kind, "source_ability": key,
                "frames_considered": 5, "first_rejection_counts": {"KIND_NOT_VISIBLE": 2, "CONSTRUCT_TOO_YOUNG": 2},
                "last_rejection": "CONSTRUCT_TOO_YOUNG", "minimum_construct_age": 2, "max_construct_age": 3,
                "max_source_client_age": 3, "max_source_server_age": 5, "max_visible_source_client_age": 3,
                "source_draw_frames": 3, "source_visible_frames": 3})
        owner="10000000-0000-4000-8000-000000000001"
        target="10000000-0000-4000-8000-000000000002"
        spar="10000000-0000-4000-8000-000000000003"
        self.result["phase6_sanctuary"]={key:True for key in (
            "native_entry","owner_checkpoint_verified","foreign_checkpoint_rejected","native_gallery",
            "native_lab_preview","client_melee_packet_observed","native_sparring","health_not_refunded",
            "no_progression_rewards","native_return","transient_cleanup","native_save_rejoin","reentered_same_plot","rejoin_return",
            "inside_disconnect","inside_logout_cleanup","inside_rejoin","inside_checkpoint_retained","inside_no_resumed_simulation",
            "vault_deposited","vault_first_rejoin","vault_inside_rejoin","vault_withdrawn")}
        serial="10000000-0000-4000-8000-000000000008"
        self.result["phase6_sanctuary"].update({"owner_uuid":owner,"practice_target_uuid":target,"spar_target_uuid":spar,
            "plot_index":0,"unlock_level":200,"native_ai_ticks":40,"native_ai_displacement":2,
            "native_ai_health_damage":3,"target_health_damage":1,"target_finisher_intercepted":False,
            "logout_target_uuid":"10000000-0000-4000-8000-000000000007","vault_serial":serial,
            "vault_item":"minecraft:iron_sword","vault_damage":37,"vault_slots":54,
            "vault_stack_sha256":"a"*64,"vault_deposited_sha256":"a"*64,"vault_rejoined_sha256":"a"*64,"vault_withdrawn_sha256":"a"*64,
            "vault_deposit_inventory_count":0,"vault_deposit_storage_count":1,"vault_withdrawn_inventory_count":1,"vault_withdrawn_storage_count":0})
        self.result["checks"] += ["native sanctuary owner checkpoint and residence verified","sanctuary_residence screenshot saved",
            "native vault debits inventory and persists the exact original","sanctuary_vault_deposit native screen captured",
            "sanctuary_gallery screenshot saved","native sanctuary laboratory preserves held materials",
            "sanctuary_target screenshot saved","native sanctuary observes real client melee hit",
            "sanctuary_sparring screenshot saved","native sanctuary AI moves and lands nonlethal melee",
            "native sanctuary returns owner and cleans temporary bodies","private sanctuary ownership survives actual save rejoin",
            "sanctuary_rejoined screenshot saved","retain exact inside sanctuary checkpoint before actual disconnect",
            "save and disconnect while inside the owned sanctuary","actual sanctuary logout retires its exact live practice body",
            "reopen actual world saved inside sanctuary","actual inside sanctuary rejoin restores owner checkpoint without simulation",
            "sanctuary_inside_rejoined screenshot saved","new native menu retains the exact stored original",
            "sanctuary_vault_rejoined native screen captured","native vault withdrawal returns one unchanged original",
            "saved sanctuary returns without a resumed simulation"]
        for name in client.SANCTUARY_CAPTURES:
            frame={"dimension":"huntersgates:system_sanctuary","owner_uuid":owner,"plot_index":0,
                   "physical_layout_verified":True,"scene_frames":7}
            if name in ("sanctuary_target","sanctuary_sparring"):
                frame.update({"target_uuid":target if name=="sanctuary_target" else spar,
                    "entity_type":"minecraft:husk","renderer":"net.minecraft.client.renderer.entity.HuskRenderer"})
            if name=="sanctuary_gallery":
                frame["display_uuids"]=["10000000-0000-4000-8000-00000000000"+str(i) for i in (4,5,6)]
            if name.startswith("sanctuary_vault_"):
                self.result["screenshots"][name]["screen"]="huntersgates_sanctuary_vault"
                frame.update({"menu_type":"minecraft:generic_9x6","menu_id":2,"vault_slots":54,
                    "screen_class":"net.minecraft.client.gui.screens.inventory.ContainerScreen",
                    "menu_class":"net.minecraft.world.inventory.ChestMenu","screen_menu_identity":True,
                    "stack_sha256":"a"*64,"stack_serial":serial,"stack_count":1})
            self.result["screenshots"][name].update({"construct_kind":-2 if name.startswith("sanctuary_vault_") else -1,"sanctuary":frame})
            diagnostics[name]["construct_kind"]=self.result["screenshots"][name]["construct_kind"]
        self.save()

    def save(self):
        (self.evidence / "result.json").write_text(json.dumps(self.result), encoding="utf-8")

    def test_society_creation_baseline_is_required_by_full_gate(self):
        self.result.pop("society_creation_baseline")
        self.save()
        with self.assertRaisesRegex(ValueError, "actual owner-selected Legacy"):
            client.verify(self.evidence, "abc123")

    def test_society_creation_baseline_requires_exact_native_owner_receipt(self):
        good = self.result["society_creation_baseline"]
        invalid = [None, {}, [], True]
        for field, value in (("selection", "fixture_handoff"), ("selection", "default"),
                             ("mode", "ORIGINAL"), ("mode", "legacy"),
                             ("era_policy_present", True), ("era_policy_present", 0),
                             ("era_policy_present", None)):
            invalid.append(dict(good, **{field: value}))
        invalid.append(dict(good, synthetic_owner_override=True))
        for field in good:
            incomplete = dict(good)
            incomplete.pop(field)
            invalid.append(incomplete)
        for baseline in invalid:
            with self.subTest(baseline=baseline):
                changed = dict(self.result, society_creation_baseline=baseline)
                with self.assertRaisesRegex(ValueError, "actual owner-selected Legacy"):
                    client.verify_society_creation_baseline(changed)

    def test_society_creation_baseline_requires_every_real_creation_checkpoint(self):
        for checkpoint in SOCIETY_CREATION_CHECKS:
            with self.subTest(checkpoint=checkpoint):
                checks = list(self.result["checks"])
                checks.remove(checkpoint)
                with self.assertRaisesRegex(ValueError, "real creation UI or native saved-owner"):
                    client.verify_society_creation_baseline(dict(self.result, checks=checks))

    def test_society_creation_baseline_cannot_be_selected_after_world_creation(self):
        for checkpoint in SOCIETY_CREATION_CHECKS[:5]:
            with self.subTest(late_selection=checkpoint):
                checks = list(self.result["checks"])
                checks.remove(checkpoint)
                checks.insert(checks.index("singleplayer joined") + 1, checkpoint)
                with self.assertRaisesRegex(ValueError, "before creating its actual native world"):
                    client.verify_society_creation_baseline(dict(self.result, checks=checks))
        checks = list(self.result["checks"])
        confirmation = SOCIETY_CREATION_CHECKS[-1]
        checks.remove(confirmation)
        checks.insert(checks.index("singleplayer joined"), confirmation)
        with self.assertRaisesRegex(ValueError, "before creating its actual native world"):
            client.verify_society_creation_baseline(dict(self.result, checks=checks))

    def test_society_creation_baseline_rejects_duplicate_creation_checkpoints(self):
        for checkpoint in SOCIETY_CREATION_CHECKS:
            with self.subTest(checkpoint=checkpoint):
                checks = self.result["checks"] + [checkpoint]
                with self.assertRaisesRegex(ValueError, "real creation UI or native saved-owner"):
                    client.verify_society_creation_baseline(dict(self.result, checks=checks))

    def test_current_complete_evidence_passes_but_wrong_source_fails(self):
        self.assertEqual(client.verify(self.evidence, "abc123")["status"], "passed")
        with self.assertRaisesRegex(ValueError, "current source"):
            client.verify(self.evidence, "different")

    def test_sanctuary_requires_actual_native_combat_return_and_saved_owner(self):
        proof=self.result["phase6_sanctuary"]
        for field,value in (("native_return",False),("native_save_rejoin",False),("transient_cleanup",False),
                            ("native_ai_health_damage",0),("native_ai_displacement",0),("native_ai_ticks",600),
                            ("target_health_damage",0),("spar_target_uuid",proof["practice_target_uuid"])):
            with self.subTest(field=field):
                changed=deepcopy(proof);changed[field]=value
                with self.assertRaises(ValueError):
                    client.verify_sanctuary(changed,self.result["screenshots"],self.result["checks"])

    def test_sanctuary_capture_cannot_substitute_foreign_plot_or_opponent(self):
        for field,value in (("owner_uuid","10000000-0000-4000-8000-000000000099"),("plot_index",1),
                            ("target_uuid",self.result["phase6_sanctuary"]["spar_target_uuid"]),
                            ("dimension","minecraft:overworld"),("physical_layout_verified",False),("scene_frames",0),
                            ("entity_type","minecraft:zombie")):
            with self.subTest(field=field):
                captures=deepcopy(self.result["screenshots"]);captures["sanctuary_target"]["sanctuary"][field]=value
                with self.assertRaises(ValueError):
                    client.verify_sanctuary(self.result["phase6_sanctuary"],captures,self.result["checks"])

    def test_sanctuary_vault_requires_actual_custody_and_inside_disconnect_cleanup(self):
        proof=self.result["phase6_sanctuary"]
        for field,value in (("inside_disconnect",False),("inside_logout_cleanup",False),("inside_rejoin",False),
                            ("inside_checkpoint_retained",False),("inside_no_resumed_simulation",False),
                            ("vault_first_rejoin",False),("vault_inside_rejoin",False),("vault_withdrawn",False),
                            ("vault_rejoined_sha256","b"*64),("vault_withdrawn_sha256","b"*64),
                            ("vault_deposit_inventory_count",1),("vault_withdrawn_storage_count",1),
                            ("logout_target_uuid",proof["practice_target_uuid"])):
            with self.subTest(field=field):
                changed=deepcopy(proof);changed[field]=value
                with self.assertRaises(ValueError):client.verify_sanctuary(changed,self.result["screenshots"],self.result["checks"])
        for field,value in (("menu_type","minecraft:generic_9x3"),("menu_id",0),("vault_slots",27),
                            ("stack_serial",proof["owner_uuid"]),("stack_sha256","b"*64),("stack_count",2)):
            with self.subTest(field=field):
                captures=deepcopy(self.result["screenshots"]);captures["sanctuary_vault_rejoined"]["sanctuary"][field]=value
                with self.assertRaises(ValueError):client.verify_sanctuary(proof,captures,self.result["checks"])

    def test_sanctuary_vault_capture_requires_exact_native_screen_menu_and_gui_classification(self):
        for name in ("sanctuary_vault_deposit","sanctuary_vault_rejoined"):
            for screen in (None,"hunter_society_hub","sololeveling_equipped_abilities","huntersgates_settings"):
                with self.subTest(name=name,screen=screen):
                    captures=deepcopy(self.result["screenshots"]);captures[name]["screen"]=screen
                    with self.assertRaises(ValueError):
                        client.verify_sanctuary(self.result["phase6_sanctuary"],captures,self.result["checks"])
            for field,value in (("screen_class","com.huntersandgates.client.PowerSettingsScreen"),
                                ("screen_class","net.minecraft.client.gui.screens.inventory.InventoryScreen"),
                                ("menu_class","net.minecraft.world.inventory.InventoryMenu"),
                                ("screen_menu_identity",False),("scene_frames",2),
                                ("owner_uuid","10000000-0000-4000-8000-000000000099"),
                                ("dimension","minecraft:overworld")):
                with self.subTest(name=name,field=field):
                    captures=deepcopy(self.result["screenshots"]);captures[name]["sanctuary"][field]=value
                    with self.assertRaises(ValueError):
                        client.verify_sanctuary(self.result["phase6_sanctuary"],captures,self.result["checks"])
            with self.subTest(name=name,field="construct_kind"):
                captures=deepcopy(self.result["screenshots"]);captures[name]["construct_kind"]=-1
                with self.assertRaises(ValueError):
                    client.verify_sanctuary(self.result["phase6_sanctuary"],captures,self.result["checks"])

    def test_sanctuary_finisher_requires_real_return_order_and_three_displays(self):
        proof=deepcopy(self.result["phase6_sanctuary"]);proof.update({"target_health_damage":0,"target_finisher_intercepted":True})
        client.verify_sanctuary(proof,self.result["screenshots"],self.result["checks"])
        checks=self.result["checks"]+ ["sanctuary_sparring screenshot saved"]
        with self.assertRaises(ValueError):client.verify_sanctuary(proof,self.result["screenshots"],checks)
        captures=deepcopy(self.result["screenshots"])
        captures["sanctuary_gallery"]["sanctuary"]["display_uuids"]*=2
        with self.assertRaises(ValueError):client.verify_sanctuary(proof,captures,self.result["checks"])

    def test_expansion_layouts_require_actual_distinct_bounded_proof(self):
        original=deepcopy(self.result)
        rows=original["phase6_expansion_layouts"]
        for bad in (None, [], rows[:-1], rows[:-1]+rows[:1], rows+[rows[0]]):
            self.result=deepcopy(original);self.result["phase6_expansion_layouts"]=bad;self.save()
            with self.subTest(rows=bad),self.assertRaisesRegex(ValueError,"Expansion layout"):
                client.verify(self.evidence,"abc123")
        for field,bad in (("rank","S"),("threat",True),("dungeon","slrdungeons:unapproved"),
                          ("dimension","minecraft:overworld"),("gate_uuid",rows[1]["gate_uuid"]),
                          ("requested_seed",0),("native_gate_binding",False),("destination_loaded",False),
                          ("native_preview",1),("instances_unchanged",False),("receipts_unchanged",False),
                          ("gate_removed",False),("actual_portal_entry",True),("physical_ore_placement",True),
                          ("room_count",True),("connection_count",1025),("room_geometry",[]),
                          ("room_geometry",[{},{}])):
            self.result=deepcopy(original);self.result["phase6_expansion_layouts"][0][field]=bad;self.save()
            with self.subTest(field=field),self.assertRaisesRegex(ValueError,"Expansion layout"):
                client.verify(self.evidence,"abc123")
        self.result=deepcopy(original);self.result["checks"].remove("actual upper-rank Expansion gate binding and native layout survey");self.save()
        with self.assertRaisesRegex(ValueError,"behavior check"):
            client.verify(self.evidence,"abc123")
        self.result=original;self.save()

    def test_expansion_capacity_samples_reject_shortfall_and_fake_live_proof(self):
        original=deepcopy(self.result)
        for field,bad in (("seed",81273),("rooms",33),("normal_rooms",0),("supported_rooms",0),
                          ("candidate_blocks",21),("quota",1),("sufficient",False),("live_placement",True)):
            self.result=deepcopy(original)
            self.result["phase6_expansion_layouts"][0]["template_capacity_samples"][0][field]=bad;self.save()
            with self.subTest(field=field),self.assertRaisesRegex(ValueError,"Expansion layout"):
                client.verify(self.evidence,"abc123")
        for bad in ([],[original["phase6_expansion_layouts"][0]["template_capacity_samples"][0]]*4):
            self.result=deepcopy(original);self.result["phase6_expansion_layouts"][0]["template_capacity_samples"]=bad;self.save()
            with self.assertRaisesRegex(ValueError,"Expansion layout"):
                client.verify(self.evidence,"abc123")
        self.result=original;self.save()

    def test_expansion_ore_faces_require_bounded_normal_room_survey(self):
        original=deepcopy(self.result)
        for field,bad in (("definition","slrdungeons:fixture_boss"),("template","slrdungeons:wrong"),
                          ("placement_approved",True),("candidate_count",True),("candidate_count",2),
                          ("status","unsupported_socket"),("anchor",[0,0,0]),("palette_count",17),
                          ("protected_count",2049),("faces",[{"pos":[0,3,4],"facing":"EAST"}]),
                          ("faces",[{"pos":[4,3,4],"facing":"UP"}])):
            self.result=deepcopy(original)
            self.result["phase6_expansion_layouts"][0]["ore_face_survey"][0][field]=bad;self.save()
            with self.subTest(field=field),self.assertRaisesRegex(ValueError,"Expansion ore survey"):
                client.verify(self.evidence,"abc123")
        self.result=deepcopy(original)
        self.result["phase6_expansion_layouts"][0]["ore_face_survey"]=[];self.save()
        with self.assertRaisesRegex(ValueError,"Expansion ore survey"):
            client.verify(self.evidence,"abc123")
        self.result=original;self.save()

    def test_curios_requires_real_paid_equipped_artifact_evidence(self):
        original=deepcopy(self.result)
        for field,bad in (("version","9.6.1"),("ring_slots",1),("necklace_slots",True),
                          ("ring_charges_after",6),("second_ring_charges_after",5),("pendant_charges_after",8),
                          ("guardian_cooldown_ticks",0),("regeneration_cooldown_ticks",True),
                          ("native_slot_validation",False),("authenticated_player_command",False),
                          ("unequipped_denied",False),("equipped_copy_denied",False),("hand_copy_denied",False),
                          ("main_hand_preserved",False),("aegis_equipped_activation",False),
                          ("aegis_token_rotated",False),("aegis_stale_copy_denied",False),
                          ("aegis_duplicate_mint_denied",False),("aegis_unequipped_denied",False),
                          ("aegis_world_cooldown_denied",False),("aegis_cooldown_ticks",3599),
                          ("back_slots",0),("cloak_charges_after",4),("cloak_cooldown_ticks",0),
                          ("cloak_equipped_activation",False),("cloak_slot_validation",False),("cloak_hand_copy_denied",False),("cloak_unequipped_denied",False),
                          ("aegis_frame_only_denied",False),("aegis_core_consumed",False),
                          ("aegis_discovery_fixture",False),("aegis_live_discovery",True),("actual_reconnect",True),
                          ("mana_heart_equipped_activation",False),("mana_heart_slot_validation",False),("mana_heart_full_denied",False),
                          ("mana_heart_unequipped_denied",False),("mana_heart_hand_copy_denied",False),
                          ("mana_heart_charges_after",5),("mana_heart_charges_after",4.0),
                          ("mana_heart_cooldown_ticks",0),("mana_heart_cooldown_ticks",2400.0),
                          ("catalog_slot_validated_count",24),("catalog_slot_validated_count",54),("catalog_slot_validated_count",56),("catalog_equipped_activation",False),
                          ("catalog_unequipped_denied",False),("catalog_variant_cooldown_denied",False),
                          ("catalog_charges_after",8),("catalog_cooldown_ticks",0)):
            self.result=deepcopy(original);self.result["phase6_curios_artifacts"][field]=bad;self.save()
            with self.subTest(field=field),self.assertRaisesRegex(ValueError,"Curios artifact"):
                client.verify(self.evidence,"abc123")
        self.result=deepcopy(original);self.result["checks"].remove("actual Curios equipped artifact activation and shared cooldown");self.save()
        with self.assertRaisesRegex(ValueError,"Curios artifact"):
            client.verify(self.evidence,"abc123")
        self.result=original;self.save()

    def test_direct_upper_generation_is_not_automatic_entry(self):
        original=deepcopy(self.result)
        rows=original["phase6_upper_generated_ores"]
        for bad in (None,[],rows[:-1],rows[:-1]+rows[:1]):
            self.result=deepcopy(original);self.result["phase6_upper_generated_ores"]=bad;self.save()
            with self.subTest(rows=bad),self.assertRaisesRegex(ValueError,"Upper generated ore"):
                client.verify(self.evidence,"abc123")
        for field,bad in (("explicit_observer",False),("automatic_gate_entry",True),("actual_survival_break",True),
                          ("ore_counts",{}),("remaining_ores",{}),("native_loot_types_checked",True),
                          ("one_receipt",False),("no_refill",False)):
            self.result=deepcopy(original);self.result["phase6_upper_generated_ores"][0][field]=bad;self.save()
            with self.subTest(field=field),self.assertRaisesRegex(ValueError,"Upper generated ore"):
                client.verify(self.evidence,"abc123")
        self.result=original;self.save()

    def test_upper_outcrops_require_real_entry_and_exact_finite_mining(self):
        original=deepcopy(self.result)
        rows=original["phase6_upper_outcrops"]
        for bad in (None, [], rows[:-1], rows[:-1]+rows[:1]):
            self.result=deepcopy(original);self.result["phase6_upper_outcrops"]=bad;self.save()
            with self.subTest(rows=bad),self.assertRaisesRegex(ValueError,"Upper outcrop"):
                client.verify(self.evidence,"abc123")
        for field,bad in (("native_entry",False),("physical_outcrops",1),("automatic_blocks",21),
                          ("native_threat",True),("instance_uuid",rows[1]["instance_uuid"]),("gate_uuid",rows[0]["instance_uuid"]),
                          ("raw_mined",{}),("remaining_ores",{}),("ore_counts",{"huntersgates:abyssium_ore":22}),
                          ("one_receipt",False),("native_completion_unchanged",False),("actual_return_portal",True),
                          ("save_rejoin",True),("survival_break",False),("native_binding_cleared",False),
                          ("society_solo_confirmed",False),("society_raid_finished",False)):
            self.result=deepcopy(original);self.result["phase6_upper_outcrops"][0][field]=bad;self.save()
            with self.subTest(field=field),self.assertRaisesRegex(ValueError,"Upper outcrop"):
                client.verify(self.evidence,"abc123")
        self.result=deepcopy(original)
        self.result["checks"].remove("upper native SS automatic outcrops and survival extraction");self.save()
        with self.assertRaisesRegex(ValueError,"Upper outcrop"):
            client.verify(self.evidence,"abc123")
        self.result=original;self.save()

    def test_ranked_live_requires_exact_rows_and_materials(self):
        original=deepcopy(self.result)
        rows=original["phase6_ranked_live_trials"]
        for bad in (None, [], rows[:-1], rows[:-1]+rows[:1], rows+[rows[0]], rows[:-1]+[None]):
            self.result=deepcopy(original);self.result["phase6_ranked_live_trials"]=bad;self.save()
            with self.subTest(rows=bad),self.assertRaisesRegex(ValueError,"Ranked live acquisition"):
                client.verify(self.evidence,"abc123")
        for index in range(5):
            row=rows[index]
            for field,bad in (("native_completed",False),("native_return_portal",1),
                    ("actual_player_block_break",False),("actual_portal_entry",True),("controlled_combat_damage",False),
                    ("normal_deaths",True),("boss_deaths",1.0),("effective_level",row["effective_level"]+1),
                    ("normal_entity","minecraft:pig"),("boss_entity","minecraft:pig"),
                    ("raw_mined",{key:True for key in row["raw_mined"]}),
                    ("remaining_ores",{}),("species_materials",{"huntersgates:young_dragon_scale":99})):
                self.result=deepcopy(original);self.result["phase6_ranked_live_trials"][index][field]=bad;self.save()
                with self.subTest(rank=row["rank"],field=field),self.assertRaisesRegex(ValueError,"Ranked live acquisition"):
                    client.verify(self.evidence,"abc123")
        for rank in ("C","B","A","S"):
            for stage in client.RANKED_LIVE_STAGES:
                self.result=deepcopy(original);self.result["checks"].remove("ranked live "+rank+" "+stage);self.save()
                with self.subTest(rank=rank,stage=stage),self.assertRaisesRegex(ValueError,"behavior check"):
                    client.verify(self.evidence,"abc123")
        self.result=original;self.save()

    def test_ranked_gallery_rejects_missing_partial_and_duplicate_evidence(self):
        original = deepcopy(self.result)
        proof = original["phase6_native_ore_trial"]
        rows = proof["ranked_trials"]
        bad_proofs = [None, {}, rows[0], {**proof, "all_five_ranked_trials_generated": 1},
            {**proof, "ranked_trials": None}, {**proof, "ranked_trials": rows[:1]},
            {**proof, "ranked_trials": rows[:-1]}, {**proof, "ranked_trials": rows + rows[:1]},
            {**proof, "ranked_trials": rows[:-1] + rows[:1]},
            {**proof, "ranked_trials": rows[:-1] + [None]},
            {**proof, "ranked_trials": rows[:-1] + [{**rows[-1], "rank": "SS"}]}]
        for bad in bad_proofs:
            self.result = deepcopy(original)
            self.result["phase6_native_ore_trial"] = bad
            self.save()
            with self.subTest(proof=bad), self.assertRaisesRegex(ValueError, "[Rr]anked gallery"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        del self.result["phase6_native_ore_trial"]
        self.save()
        with self.assertRaisesRegex(ValueError, "ranked gallery"):
            client.verify(self.evidence, "abc123")

    def test_ranked_gallery_requires_each_native_identity_budget_and_no_refill(self):
        original = deepcopy(self.result)
        for index in range(5):
            row = original["phase6_native_ore_trial"]["ranked_trials"][index]
            mutations = [("definition", "huntersgates:unapproved"), ("dimension", "minecraft:overworld"),
                ("template", "huntersgates:gates/unapproved"), ("structure_size", [1, 1, 1]),
                ("structure_size", None), ("structure_size", [float(value) for value in row["structure_size"]]),
                ("native_rank", row["native_rank"] + 1), ("effective_level", row["effective_level"] + 1),
                ("native_generator", False), ("native_generator", 1), ("no_refill", False),
                ("cold_site_before_generation", False), ("cold_site_before_generation", 1),
                ("cold_site_before_generation", None), ("explicit_level_override", True),
                ("explicit_level_override", 0), ("explicit_level_override", None),
                ("actual_portal_entry", True), ("actual_portal_entry", 0), ("encounters", 1),
                ("spawn_markers", 2), ("automatic_ore_blocks", row["automatic_ore_blocks"] + 1),
                ("native_loot_types_checked", 0), ("native_loot_types_checked", True),
                ("ore_counts", {}), ("ore_counts", None),
                ("ore_counts", {**row["ore_counts"], "huntersgates:primordium_ore": 1})]
            for field, bad in mutations:
                self.result = deepcopy(original)
                self.result["phase6_native_ore_trial"]["ranked_trials"][index][field] = bad
                self.save()
                with self.subTest(rank=row["rank"], field=field, value=bad), self.assertRaisesRegex(ValueError, "ranked gallery"):
                    client.verify(self.evidence, "abc123")

    def test_ranked_gallery_rejects_equal_total_wrong_metals_and_missing_execution_step(self):
        original = deepcopy(self.result)
        # The C trial still totals ten blocks, but its metal allocation is wrong.
        row = self.result["phase6_native_ore_trial"]["ranked_trials"][1]
        row["ore_counts"] = {"huntersgates:argentite_ore": 6, "huntersgates:mithril_ore": 4}
        self.save()
        with self.assertRaisesRegex(ValueError, "ranked gallery"):
            client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        self.result["checks"].remove("actual SLR generators allocate exact D-S ore budgets without refill")
        self.save()
        with self.assertRaisesRegex(ValueError, "behavior check"):
            client.verify(self.evidence, "abc123")

    def test_live_d_trial_requires_actual_acquisition_completion_and_limited_portal_claim(self):
        original = deepcopy(self.result)
        for bad in (None, {}, []):
            self.result = deepcopy(original)
            self.result["phase6_live_ore_trial"] = bad
            self.save()
            with self.subTest(proof=bad), self.assertRaisesRegex(ValueError, "live D ore-trial"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        del self.result["phase6_live_ore_trial"]
        self.save()
        with self.assertRaisesRegex(ValueError, "live D ore-trial"):
            client.verify(self.evidence, "abc123")
        for field, value in original["phase6_live_ore_trial"].items():
            self.result = deepcopy(original)
            del self.result["phase6_live_ore_trial"][field]
            self.save()
            with self.subTest(missing=field), self.assertRaisesRegex(ValueError, "live D ore-trial"):
                client.verify(self.evidence, "abc123")
            mutations = (not value, int(value)) if type(value) is bool else (0, True, float(value))
            for bad in mutations:
                self.result = deepcopy(original)
                self.result["phase6_live_ore_trial"][field] = bad
                self.save()
                with self.subTest(field=field, value=bad), self.assertRaisesRegex(ValueError, "live D ore-trial"):
                    client.verify(self.evidence, "abc123")

    def test_ranked_spawn_fit_requires_each_rank_and_its_actual_entities(self):
        original = deepcopy(self.result)
        for index in range(5):
            self.result = deepcopy(original)
            del self.result["phase6_native_ore_trial"]["ranked_trials"][index]["native_spawn_fit"]
            self.save()
            with self.subTest(rank=index, missing=True), self.assertRaisesRegex(ValueError, "spawn-fit"):
                client.verify(self.evidence, "abc123")
            for marker_index in (0, 2):
                self.result = deepcopy(original)
                marker = self.result["phase6_native_ore_trial"]["ranked_trials"][index]["native_spawn_fit"]["markers"][marker_index]
                marker["entity"] = "minecraft:pig"
                self.save()
                with self.subTest(rank=index, marker=marker_index), self.assertRaisesRegex(ValueError, "spawn-fit"):
                    client.verify(self.evidence, "abc123")

    def test_ranked_spawn_fit_rejects_partial_marker_proof_and_changed_native_state(self):
        original = deepcopy(self.result)
        proof = original["phase6_native_ore_trial"]["ranked_trials"][1]["native_spawn_fit"]
        for field, bad in (("native_adapter_spawn_fit", 1), ("encounters_unchanged", False),
                ("spawned_entities_removed", False), ("natural_waves", True), ("natural_waves", 0),
                ("spawned_markers", 2), ("normal_spawned", 2.0), ("boss_spawned", True),
                ("markers", None), ("markers", proof["markers"][:2]),
                ("markers", [proof["markers"][0], proof["markers"][0], proof["markers"][2]])):
            self.result = deepcopy(original)
            self.result["phase6_native_ore_trial"]["ranked_trials"][1]["native_spawn_fit"][field] = bad
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "spawn-fit"):
                client.verify(self.evidence, "abc123")

    def test_ranked_spawn_fit_requires_measured_bodies_levels_and_clearance(self):
        original = deepcopy(self.result)
        for field, bad in (("encounter", " "), ("marker", ""), ("role", "unknown"),
                ("applied_level", 2), ("collision_free", False), ("width", 0),
                ("height", float("nan")), ("depth", True)):
            self.result = deepcopy(original)
            self.result["phase6_native_ore_trial"]["ranked_trials"][1]["native_spawn_fit"]["markers"][0][field] = bad
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "spawn-fit"):
                client.verify(self.evidence, "abc123")
        for index, registry_body in ((2, (1, 3, 1)), (4, (3, 3.5, 3))):
            self.result = deepcopy(original)
            boss = self.result["phase6_native_ore_trial"]["ranked_trials"][index]["native_spawn_fit"]["markers"][2]
            boss.update(dict(zip(("width", "height", "depth"), registry_body)))
            self.save()
            with self.subTest(rank=index), self.assertRaisesRegex(ValueError, "initialized boss body"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        proof = self.result["phase6_native_ore_trial"]["ranked_trials"][1]["native_spawn_fit"]
        proof["markers"][0].update({"role": "boss", "entity": "sololeveling:skeleton_brute"})
        self.save()
        with self.assertRaisesRegex(ValueError, "two normal mobs and one boss"):
            client.verify(self.evidence, "abc123")

    def test_live_d_trial_requires_all_five_execution_steps(self):
        original = deepcopy(self.result)
        for step in ("enter generated native ore-trial fixture in survival",
                "native trigger independently spawns two slimes before boss",
                "real survival-player ore break and native first-wave deaths",
                "native delayed Orc wave and terminal completion", "native return portal and finite mined deposit"):
            self.result = deepcopy(original)
            self.result["checks"].remove(step)
            self.save()
            with self.subTest(step=step), self.assertRaisesRegex(ValueError, "behavior check"):
                client.verify(self.evidence, "abc123")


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
    def test_native_tablet_palette_is_scoped_and_main_tabs_are_distinct(self):
        good = deepcopy(self.result)
        for name, field, value in (
                ("native_registered_roster", "native_theme_surfaces", 0),
                ("native_registered_roster_full_size", "native_theme_labels", 1),
                ("native_registered_roster_original_default", "native_frame_drawn", True),
                ("native_registered_roster_original_default", "native_frame_scale", .9),
                ("hunter_tablet_home", "compact_identity_strip", False),
                ("native_tab_market", "native_theme_surfaces", -1),
                ("native_tab_rankings", "page", "market")):
            self.result = deepcopy(good)
            self.result["screenshots"][name][field] = value
            self.save()
            with self.assertRaises(ValueError):
                client.verify(self.evidence, "abc123")
        self.result = good
        self.save()

    def test_live_operations_require_authenticated_command_and_real_receipt(self):
        good = deepcopy(self.result)
        for field, bad in (("owner_dispatch_packet", False), ("native_request_consumed", False),
                           ("additional_hunters", 0), ("dispatch_outcome", "QUEUED")):
            self.result = deepcopy(good); self.result["monster_response"][field] = bad; self.save()
            with self.assertRaisesRegex(ValueError, "emergency dispatch"):
                client.verify(self.evidence, "abc123")
        for name, field, bad in (
                ("society_command_live_terrain", "terrain_samples", 0),
                ("society_command_hunter_picker", "hunter_picker", False),
                ("society_command_hunter_picker", "command_feedback", "ACCEPTED"),
                ("society_command_dispatch_receipt", "command_feedback", "UNKNOWN"),
                ("society_command_recall_receipt", "command_feedback", "REJECTED"),
                ("society_command_hunter_picker", "picker_candidates", 13),
                ("society_command_hunter_picker", "picker_candidates", 1),
                ("society_command_hunter_picker_review", "confirming_dispatch", False),
                ("society_command_hunter_picker_review", "dispatch_status", "QUEUED"),
                ("society_command_hunter_picker_review", "picker_selected_index", -1),
                ("society_command_hunter_picker", "picker_visible_rows", 0),
                ("society_command_hunter_picker", "picker_first_index", 2),
                ("society_command_hunter_picker", "picker_selected_index", 2),
                ("society_command_hunter_picker", "picker_pages", 0),
                ("society_command_live_terrain", "picker_visible_rows", 1),
                ("society_command_hunter_picker", "picker_candidates", 0),
                ("society_command_hunter_picker", "picker_selected", False),
                ("society_command_live_terrain", "picker_request_available", True),
                ("society_command_dispatch_review", "confirming_dispatch", False),
                ("society_command_dispatch_receipt", "assigned_hunters", 3),
                ("society_command_dispatch_receipt", "on_map_responders", 0),
                ("society_command_dispatch_receipt", "sampled_tick", 0)):
            self.result = deepcopy(good); self.result["screenshots"][name][field] = bad; self.save()
            with self.assertRaisesRegex(ValueError, "[Ee]mergency"):
                client.verify(self.evidence, "abc123")
        self.result = good
        self.save()

    def test_recall_evidence_requires_actual_owner_and_retained_debrief(self):
        good = deepcopy(self.result)
        for key, value in (("owner_recall_packet", False), ("withdrawal_held_for_debrief", False), ("withdrawn_hunters", 0),
                           ("scheduler_owned_incident", False), ("native_debrief_released", False),
                           ("picker_controlled_primary", False), ("picker_background_restored", False),
                           ("picker_initial_roster", 0), ("picker_initial_power", 5000),
                           ("picker_required_power", 400), ("picker_native_candidate_count", 1)):
            self.result = deepcopy(good); self.result["monster_response"][key] = value; self.save()
            with self.assertRaisesRegex(ValueError, "emergency dispatch"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(good)
        self.result["screenshots"]["society_command_recall_receipt"]["withdrawn_hunters"] = 3
        self.save()
        with self.assertRaisesRegex(ValueError, "Emergency recall"):
            client.verify(self.evidence, "abc123")
        self.result = good; self.save()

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

    def test_native_combat_interface_requires_real_draws_and_pages(self):
        good = deepcopy(self.result)
        for name, key, bad in (("native_combat_hud_page1", "native_skill_page", 2),
                ("native_combat_hud_page2", "native_vital_bars", 0),
                ("native_combat_hud_page1", "native_skill_strips", 2),
                ("native_combat_hud_page2", "native_skill_badges", {"1":"huntersgates:bone_barrage"}),
                ("native_combat_hud_page1", "native_skill_badges", {}),
                ("native_combat_hud_page1", "native_scoped_font", False),
                ("native_combat_hud_page2", "native_state_matches", False),
                ("native_equipped_slots_page2", "native_menu_instance", False),
                ("native_equipped_slots_page1", "native_skill_page", 2)):
            self.result = deepcopy(good); self.result["screenshots"][name][key] = bad; self.save()
            with self.assertRaisesRegex(ValueError, "native combat interface"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(good)
        self.result["screenshots"]["native_combat_hud_page1"]["native_hud_values"]["max_mp"] = 0
        self.save()
        with self.assertRaisesRegex(ValueError, "native combat interface"):
            client.verify(self.evidence, "abc123")
        self.result = good; self.save()

    def test_personal_academy_does_not_invent_exam_credit(self):
        good = deepcopy(self.result)
        for name, key, bad in (("society_player_course", "can_exam", True),
                ("society_player_course", "progress", 1), ("society_player_certificates", "certificate_count", 1),
                ("society_player_certificates", "certificates", False)):
            self.result = deepcopy(good); self.result["screenshots"][name][key] = bad; self.save()
            with self.assertRaisesRegex(ValueError, "personal academy"):
                client.verify(self.evidence, "abc123")
        self.result = good; self.save()

    def test_service_details_require_exact_native_record_and_conservation(self):
        good = deepcopy(self.result)
        self.result["society_services"]["contract_read_only"] = False
        self.save()
        with self.assertRaisesRegex(ValueError, "service record"):
            client.verify(self.evidence, "abc123")
        for name, key, bad in (("society_service_quote_details", "quote_gold", 349),
                ("society_service_quote_actions", "record_id", "other"),
                ("society_service_contract_details", "contract_retainer", 1),
                ("society_service_contract_actions", "actions", False),
                ("society_service_contract_actions", "offered_actions", 0)):
            self.result = deepcopy(good)
            self.result["screenshots"][name][key] = bad
            self.save()
            with self.assertRaisesRegex(ValueError, "service record"):
                client.verify(self.evidence, "abc123")
        self.result = good; self.save()

    def test_market_comparison_requires_two_real_lots_and_read_only_conservation(self):
        good = deepcopy(self.result)
        for field, value in (("comparison_escrow_verified", False), ("comparison_read_only", False),
                             ("comparison_returned_count", 2), ("comparison_auction_uuid", good["society_services"]["auction_uuid"])):
            self.result = deepcopy(good); self.result["society_services"][field] = value; self.save()
            with self.assertRaisesRegex(ValueError, "[Mm]arket comparison"):
                client.verify(self.evidence, "abc123")
        for name, field, value in (("society_market_compare", "comparison_count", 0),
                ("society_market_compare", "comparison_lot", good["society_services"]["auction_uuid"]),
                ("society_market_compare", "comparison_damage", 87), ("society_market_compare", "comparison_reserve", 1),
                ("society_market_compare_wide", "side_by_side", False),
                ("society_market_compare_wide", "gui_width", 480)):
            self.result = deepcopy(good); self.result["screenshots"][name][field] = value; self.save()
            with self.assertRaisesRegex(ValueError, "Market comparison"):
                client.verify(self.evidence, "abc123")
        self.result = good; self.save()

    def test_tournament_evidence_requires_real_entry_and_no_training_money(self):
        good = deepcopy(self.result)
        for field, bad in (("enter_packet", False), ("withdraw_packet", False), ("wallet_after", 10001),
                           ("venue_country", 4), ("physical_venue_ready", False),
                           ("client_cap_packet", False), ("client_clear_packet", False),
                           ("event_uuid", good["tournaments"]["arena_uuid"])):
            self.result = deepcopy(good)
            self.result["tournaments"][field] = bad
            self.save()
            with self.assertRaisesRegex(ValueError, "Tournament"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(good)
        self.result["checks"].remove("tournament creation packet opens actual training bracket")
        self.save()
        with self.assertRaisesRegex(ValueError, "Tournament"):
            client.verify(self.evidence, "abc123")

    def test_tournament_arena_requires_its_actual_world_frame(self):
        good = deepcopy(self.result)
        for field, bad in (("arena_uuid", good["tournaments"]["event_uuid"]), ("world_geometry_verified", False),
                           ("camera_type", "THIRD_PERSON_BACK"), ("construct_kind", -2), ("announcements_clear", False),
                           ("venue_center_dot", .5), ("venue_center_dot", True), ("venue_center_dot", float("nan")),
                           ("native_announcement_state", {"active": True, "queued": 0}),
                           ("native_announcement_state", {"active": False, "queued": 1}),
                           ("native_announcement_state", {"active": False, "queued": 0, "clear_ticks": 9, "clear_world_frames": 4}),
                           ("native_announcement_state", {"active": False, "queued": 0, "clear_ticks": 10, "clear_world_frames": 3}),
                           ("native_announcement_state", {"active": False, "queued": 0, "clear_ticks": True, "clear_world_frames": 4})):
            self.result = deepcopy(good)
            self.result["screenshots"]["tournament_arena"][field] = bad
            self.save()
            with self.assertRaisesRegex(ValueError, "Tournament"):
                client.verify(self.evidence, "abc123")

    def test_reconnect_fixture_cannot_refill_before_tournament_resource_proof(self):
        sequence = self.result["checks"]
        refill = sequence.index("refill independent reconnect combat after limiter proof")
        proof = sequence.index("native client clear restores maxima without a mana refill")
        sequence[refill], sequence[proof] = sequence[proof], sequence[refill]
        self.save()
        with self.assertRaisesRegex(ValueError, "Tournament"):
            client.verify(self.evidence, "abc123")

    def test_tournament_entry_requires_the_actual_assessed_higher_rank(self):
        good = deepcopy(self.result)
        for stage, field, bad in (("prepared_ranks", "actual_rank", ""),
                                  ("prepared_ranks", "hunter_rank", 0),
                                  ("entered_ranks", "registered_rank", "E"),
                                  ("entered_ranks", "rank_number", 1)):
            self.result = deepcopy(good)
            self.result["tournaments"][stage][field] = bad
            self.save()
            with self.assertRaisesRegex(ValueError, "Tournament"):
                client.verify(self.evidence, "abc123")

    def test_tournament_native_client_limits_require_real_cap_and_clear_observations(self):
        good = deepcopy(self.result)
        for sample, key, bad in (("limited_client", "effective_intelligence", 100),
                                 ("limited_client", "hud_mana", 11000), ("limited_client", "speed", .6),
                                 ("restored_client", "hud_mana", 1000), ("restored_client", "mana", 11000),
                                 ("restored_client", "maximum_mana", float("nan"))):
            self.result = deepcopy(good)
            self.result["tournaments"][sample][key] = bad
            self.save()
            with self.assertRaisesRegex(ValueError, "Tournament"):
                client.verify(self.evidence, "abc123")
    def test_monsters_require_actual_models_owner_commands_and_wounded_rejoin(self):
        original = deepcopy(self.result)
        for field in ("distinct_species_models", "exceptional_model_rendered", "owner_found_command", "owner_projection_command",
                      "save_rejoin_verified", "same_survivor_identity", "injury_retained_after_reprojection"):
            self.result = deepcopy(original)
            self.result["monster_society"][field] = False
            self.save()
            with self.assertRaises(ValueError):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        self.result["monster_society"]["rendered_species"] = ["GOBLIN"]
        self.save()
        with self.assertRaises(ValueError):
            client.verify(self.evidence, "abc123")

    def test_gate_access_rejects_missing_owner_commands_or_substitute_persistence(self):
        good = deepcopy(self.result)
        for field, value in (("owner_authorized", False), ("command_permission_level", 2),
                             ("government_revoked", False), ("gate_entity_reloaded", False),
                             ("wallet_after_rejoin", 10000), ("command_count", 9)):
            self.result = deepcopy(good); self.result["gate_access"][field] = value; self.save()
            with self.assertRaisesRegex(ValueError, "[Gg]ate"):
                client.verify(self.evidence, "abc123")
        for section, field, value in (("reconnected_grant", "expires_cycle", 9),
                                      ("reconnected_rule", "mandate", "45555555-5555-4555-8555-555555555555")):
            self.result = deepcopy(good); self.result["gate_access"][section][field] = value; self.save()
            with self.assertRaisesRegex(ValueError, "[Gg]ate"):
                client.verify(self.evidence, "abc123")

    def test_gate_access_binds_authority_recipient_mode_and_original_expiry(self):
        good = deepcopy(self.result)
        for field, value in (("recipient", "46666666-6666-4666-8666-666666666666"),
                             ("issuer", good["gate_access"]["player_uuid"]), ("mode", "SOLO"),
                             ("authority", "GOVERNMENT"), ("expires_cycle", 9)):
            self.result = deepcopy(good)
            for section in ("saved_grant", "reconnected_grant"):
                self.result["gate_access"][section][field] = value
            self.save()
            with self.assertRaisesRegex(ValueError, "[Gg]ate"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(good)
        self.result["gate_access"].update({"reconnected_cycle": 8, "reconnected_permit_active": False})
        self.save()
        self.assertEqual(client.verify(self.evidence, "abc123")["status"], "passed")
        self.result["gate_access"]["reconnected_permit_active"] = True; self.save()
        with self.assertRaisesRegex(ValueError, "[Gg]ate"):
            client.verify(self.evidence, "abc123")

    def test_gate_access_requires_same_gate_client_feedback_after_actual_rejoin(self):
        good = deepcopy(self.result)
        for field, value in (("gate_uuid", "47777777-7777-4777-8777-777777777777"),
                             ("status_feedback_received", False), ("client_gate_synced", False)):
            self.result = deepcopy(good); self.result["screenshots"]["gate_access_status"][field] = value; self.save()
            with self.assertRaisesRegex(ValueError, "[Gg]ate"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(good)
        sequence = self.result["checks"]
        first = sequence.index("owner gate commands prepare persisted entry permissions")
        last = sequence.index("gate access survives actual reconnect")
        sequence[first], sequence[last] = sequence[last], sequence[first]
        self.save()
        with self.assertRaisesRegex(ValueError, "[Gg]ate"):
            client.verify(self.evidence, "abc123")

    def test_phone_requires_real_owner_and_original_reconnect(self):
        good = deepcopy(self.result)
        for key in ("foreign_denied", "owner_rejoined", "authenticated_payload"):
            self.result = deepcopy(good)
            self.result["phone"][key] = False
            self.save()
            with self.assertRaisesRegex(ValueError, "smartphone"):
                client.verify(self.evidence, "abc123")
        self.result = deepcopy(good)
        self.result["screenshots"]["phone_map_auto"]["gui_scale"] = 2
        self.save()
        with self.assertRaisesRegex(ValueError, "smartphone"):
            client.verify(self.evidence, "abc123")

    def test_phone_civic_layout_and_actual_map_are_required(self):
        good = deepcopy(self.result)
        for name, field, bad in (("phone_estate", "civic_ready", False),
                ("phone_identity", "page", "BANK"), ("phone_safety", "selected_tab_highlight", False),
                ("phone_travel", "page", "MAP"), ("phone_inbox", "civic_font_loaded", False),
                ("phone_contacts", "selected_tab_highlight", False), ("phone_market_wide", "desktop_phone", False),
                ("phone_map_auto", "visible_line_capacity", 0), ("phone_regional_map", "site_count", 1),
                ("phone_regional_map", "selected_site", -1)):
            self.result = deepcopy(good); self.result["screenshots"][name][field] = bad; self.save()
            with self.assertRaisesRegex(ValueError, "smartphone"):
                client.verify(self.evidence, "abc123")
        self.result = good; self.save()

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

    def test_gallery_beam_screenshot_requires_actual_firing_stage(self):
        original=deepcopy(self.result)
        key="shrine_authority"
        for field,bad in (("beam_length",0),("source_ability","fire_1"),("render_component","beam_charging"),("construct_age",0)):
            self.result=deepcopy(original)
            self.result["screenshots"]["firing_"+key][field]=bad
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError,"firing-stage beam frame"):
                client.verify(self.evidence,"abc123")

    def test_sequential_barrage_full_gate_accepts_all_eight_draws_across_one_cast(self):
        self.assertEqual(len(self.result["sequential_barrage"]["nodes"]), 8)
        self.assertEqual(self.result["screenshots"]["firing_sans_blaster_barrage"]["formation_firing_nodes"], 3)
        self.assertEqual(client.verify(self.evidence, "abc123")["status"], "passed")

    def test_sequential_barrage_full_gate_cannot_substitute_a_partial_firing_frame_for_coverage(self):
        self.result.pop("sequential_barrage")
        self.save()
        with self.assertRaisesRegex(ValueError, "Sequential Barrage"):
            client.verify(self.evidence, "abc123")

    def test_flat_dashboard_uses_spatial_contrast_not_world_color_count(self):
        good=deepcopy(self.result)
        self.result["screenshots"]["settings_creation"]["sampled_colors"]=8
        self.save()
        self.assertEqual(client.verify(self.evidence,"abc123")["status"],"passed")
        for field,value in (("sampled_colors",1),("dashboard_contrast_cells",1),
                            ("dashboard_contrast_rows",1),("dashboard_contrast_columns",1),
                            ("dashboard_contrast_cells",49),("dashboard_contrast_rows",True)):
            self.result=deepcopy(good)
            self.result["screenshots"]["settings_creation"][field]=value
            self.save()
            with self.subTest(field=field,value=value),self.assertRaisesRegex(ValueError,"dashboard framebuffer"):
                client.verify(self.evidence,"abc123")
        self.result=deepcopy(good)
        self.result["screenshots"]["gaster_blaster"]["sampled_colors"]=8
        self.save()
        with self.assertRaisesRegex(ValueError,"framebuffer"):
            client.verify(self.evidence,"abc123")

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

    def reject_projectile_change(self, mutation, message):
        original = deepcopy(self.result)
        try:
            mutation(self.result)
            self.save()
            with self.assertRaisesRegex(ValueError, message):
                client.verify(self.evidence, "abc123")
        finally:
            self.result = original

    def test_every_projectile_requires_actual_target_health_measurement(self):
        for key in client.PROJECTILES:
            with self.subTest(ability=key):
                self.reject_projectile_change(lambda result: result["family_gameplay"][key].pop("target_health_after"),
                                              "target-health loss: " + key)

    def test_projectile_cast_flags_cannot_replace_finite_health_loss(self):
        for field, value in (("target_health_after", 200), ("target_health_after", -1),
                             ("target_health_after", float("nan")), ("target_health_before", float("inf")),
                             ("target_health_after", False), ("target_damaged", False), ("target_damaged", 1)):
            with self.subTest(field=field, value=value):
                self.reject_projectile_change(lambda result: result["family_gameplay"]["fire_1"].update({field: value}),
                                              "target-health loss")

    def test_projectile_target_uuid_cannot_be_missing_malformed_or_reused(self):
        repeated = self.result["family_gameplay"]["ice_1"]["projectile_target_uuid"]
        for value in (None, "invented-target", "00000000-0000-0000-0000-000000000000", repeated):
            with self.subTest(uuid=value):
                self.reject_projectile_change(lambda result: result["family_gameplay"]["fire_1"].update({"projectile_target_uuid": value}),
                                              "Projectile target identity")

    def test_projectile_target_distance_must_match_the_real_fixture(self):
        for value in (None, 5, "16", True):
            with self.subTest(distance=value):
                self.reject_projectile_change(lambda result: result["family_gameplay"]["fire_1"].update({"projectile_target_distance": value}),
                                              "16-block fixture target")

    def test_projectile_damage_check_must_complete_once_after_cast_and_render(self):
        name = "gallery real projectile damages target fire_1"
        self.reject_projectile_change(lambda result: result["checks"].remove(name), "completed cast/render/damage check")
        self.reject_projectile_change(lambda result: result["checks"].append(name), "completed cast/render/damage check")
        def before_render(result):
            result["checks"].remove(name)
            result["checks"].insert(result["checks"].index("gallery real render fire_1"), name)
        self.reject_projectile_change(before_render, "actual cast/render/damage sequence")

    def test_projectile_impact_cannot_replace_matching_live_render_and_age(self):
        for field, value in (("construct_age", 1), ("world_frame", 0)):
            with self.subTest(capture_field=field):
                self.reject_projectile_change(lambda result: result["screenshots"]["family_fire_1"].update({field: value}),
                                              "matching live source, renderer or age")
        self.reject_projectile_change(lambda result: result["capture_diagnostics"].pop("family_fire_1"),
                                      "matching live source, renderer or age")
        for field, value in (("source_ability", "ice_1"), ("captured", False), ("minimum_construct_age", 0),
                             ("source_draw_frames", 0)):
            with self.subTest(diagnostic_field=field):
                self.reject_projectile_change(lambda result: result["capture_diagnostics"]["family_fire_1"].update({field: value}),
                                              "matching live source, renderer or age")

    def test_capture_diagnostics_cannot_invent_unbounded_or_extra_frame_records(self):
        self.reject_projectile_change(lambda result: result["capture_diagnostics"]["family_fire_1"].update({"frames_considered": 20_001}),
                                      "unbounded measurements")
        self.reject_projectile_change(lambda result: result["capture_diagnostics"]["family_fire_1"].update({"per_frame_events": ["invented"]}),
                                      "unbounded measurements")
        self.reject_projectile_change(lambda result: result["capture_diagnostics"]["family_fire_1"]["first_rejection_counts"].update({"INVENTED_REASON": 1}),
                                      "bounded frame observations")
        self.reject_projectile_change(lambda result: result["capture_diagnostics"]["family_fire_1"]["first_rejection_counts"].update({"KIND_NOT_VISIBLE": 20}),
                                      "bounded frame observations")
        self.reject_projectile_change(lambda result: result.update({"capture_diagnostics": {str(index): {} for index in range(1025)}}),
                                      "1024-capture map")

    def test_beam_diagnostics_compare_server_age_without_ordering_client_ticks(self):
        key = sorted(client.BEAMS)[0]
        record = self.result["capture_diagnostics"]["firing_" + key]
        age = record["max_construct_age"]
        record.update({"source_ability": key, "max_source_server_age": age,
                       "max_source_client_age": age + 4, "max_visible_source_client_age": age + 4,
                       "source_draw_frames": 1, "source_visible_frames": 1})
        self.save()
        self.assertEqual(client.verify(self.evidence, "abc123")["status"], "passed")
        record["max_source_server_age"] = age - 1
        self.save()
        with self.assertRaisesRegex(ValueError, "bounded frame observations"):
            client.verify(self.evidence, "abc123")

    def test_legacy_directional_beam_diagnostics_use_server_age_and_account_for_rejections(self):
        name = "gaster_aim_0"
        record = {"construct_kind": 2, "source_ability": "gaster_blaster",
                  "frames_considered": 3, "frame_limit": 20_000, "saturated": False,
                  "captured": True, "first_rejection_counts": {
                      "DIRECTIONAL_POSE_NOT_READY": 1, "DIRECTIONAL_PHASE_NOT_READY": 1},
                  "last_rejection": "DIRECTIONAL_PHASE_NOT_READY", "minimum_construct_age": 4,
                  "max_construct_age": 5, "max_source_client_age": 9,
                  "max_source_server_age": 5, "max_visible_source_client_age": 9,
                  "source_draw_frames": 3, "source_visible_frames": 3}
        result = {"capture_diagnostics": {name: record}}
        screenshots = {name: {"construct_kind": 2}}
        self.assertEqual(client.verify_capture_diagnostics(result, screenshots)[name], record)
        record["max_source_server_age"] = 4
        with self.assertRaisesRegex(ValueError, "bounded frame observations"):
            client.verify_capture_diagnostics(result, screenshots)
        record["max_source_server_age"] = 5
        record["first_rejection_counts"].pop("DIRECTIONAL_POSE_NOT_READY")
        with self.assertRaisesRegex(ValueError, "completed frame accounting"):
            client.verify_capture_diagnostics(result, screenshots)

    def test_projectile_diagnostics_still_require_consistent_client_age(self):
        self.reject_projectile_change(lambda result: result["capture_diagnostics"]["family_fire_1"].update({
            "max_source_client_age": 4, "max_visible_source_client_age": 4}), "bounded frame observations")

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
                             ("guild_member_mark_preserved", False), ("guild_member_mark_preserved", None),
                             ("guild_member_mark", None), ("guild_member_mark", ""),
                             ("guild_member_mark", " • [Another guild]"),
                             ("guild_member_mark", " • [HG public rank fixture]extra"),
                             ("native_tablet_authorized", False), ("hidden_state_not_published", False),
                             ("save_rejoin_verified", False), ("native_functional_ranks", ["X"] * 4),
                             ("roster_registered_ranks", ["X"] * 4), ("national_registered_ranks", [])):
            self.result = deepcopy(original)
            if value is None:
                self.result["native_presentation"].pop(field)
            else:
                self.result["native_presentation"][field] = value
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "Native presentation"):
                client.verify(self.evidence, "abc123")

    def test_dossier_portrait_requires_an_actual_native_render_observation(self):
        presentation = self.result["native_presentation"]
        screenshots = self.result["screenshots"]
        client.verify_presentation(presentation, screenshots)
        for source, field, value in (("presentation", "dossier_native_portrait", False),
                                     ("frame", "native_portrait", False),
                                     ("frame", "screen", "static_portrait"),
                                     ("frame", "construct_kind", -1)):
            observed, frames = deepcopy(presentation), deepcopy(screenshots)
            target = observed if source == "presentation" else frames["society_hunter_dossier"]
            target[field] = value
            with self.subTest(source=source, field=field), self.assertRaisesRegex(ValueError, "dossier must draw"):
                client.verify_presentation(observed, frames)

    def test_dossier_portrait_cannot_substitute_another_registered_profile_or_entity(self):
        presentation = self.result["native_presentation"]
        screenshots = self.result["screenshots"]
        for field, wrong in (("portrait_profile", presentation["profile_ids"][0]),
                             ("portrait_entity", presentation["entity_ids"][0]),
                             ("portrait_entity", presentation["profile_ids"][-1])):
            frames = deepcopy(screenshots)
            frames["society_hunter_dossier"][field] = wrong
            with self.subTest(field=field, wrong=wrong), self.assertRaisesRegex(ValueError, "dossier must draw"):
                client.verify_presentation(presentation, frames)
        for observed_field, frame_field, wrong in (
                ("dossier_profile_uuid", "portrait_profile", presentation["profile_ids"][0]),
                ("dossier_entity_uuid", "portrait_entity", presentation["entity_ids"][0])):
            observed, frames = deepcopy(presentation), deepcopy(screenshots)
            observed[observed_field] = frames["society_hunter_dossier"][frame_field] = wrong
            with self.subTest(field=observed_field), self.assertRaisesRegex(ValueError, "dossier must draw"):
                client.verify_presentation(observed, frames)

    def test_dossier_portrait_must_use_the_exact_bounded_synchronized_skin_key(self):
        presentation = self.result["native_presentation"]
        screenshots = self.result["screenshots"]
        frames = deepcopy(screenshots)
        frames["society_hunter_dossier"]["portrait_skin"] = "synthetic/another/skin"
        with self.assertRaisesRegex(ValueError, "dossier must draw"):
            client.verify_presentation(presentation, frames)
        for invalid in ("", "x" * 513, None, True):
            observed, frames = deepcopy(presentation), deepcopy(screenshots)
            observed["dossier_skin_key"] = frames["society_hunter_dossier"]["portrait_skin"] = invalid
            with self.subTest(skin=invalid), self.assertRaisesRegex(ValueError, "dossier must draw"):
                client.verify_presentation(observed, frames)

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


class SequentialBarrageEvidenceTests(unittest.TestCase):
    """Malformed parser receipts cannot weaken the actual sequential-cast requirement."""

    def setUp(self):
        self.result = {}
        add_sequential_barrage(self.result)
        self.formation = deepcopy(client.GALLERY["sans_blaster_barrage"]["operators"][0])

    def reject(self, change, message="Sequential Barrage"):
        result = deepcopy(self.result)
        change(result)
        with self.assertRaisesRegex(ValueError, message):
            client.verify_sequential_barrage(result, self.formation)

    def test_all_nodes_may_be_drawn_in_shared_frames_and_capture_may_show_one_or_eight(self):
        client.verify_sequential_barrage(self.result, self.formation)
        for count in (1, 8):
            result = deepcopy(self.result)
            proof = result["sequential_barrage"]
            for row in proof["nodes"]:
                row.update(audit_frame=124, formation_age=38, local_age=38 - 2 * row["index"])
            frame = result["screenshots"]["firing_sans_blaster_barrage"]
            frame["formation_firing_nodes"] = count
            frame["sequential_formation"].update(audit_frame=124, nodes=deepcopy(proof["nodes"][:count]))
            result["family_render_audit"]["sans_blaster_barrage"].append("sans:formation_firing_" + str(count))
            with self.subTest(captured_nodes=count):
                client.verify_sequential_barrage(result, self.formation)

    def test_coverage_and_native_binding_have_exact_bounded_schemas(self):
        for value in (None, {}, [], True):
            self.reject(lambda r, value=value: r.update(sequential_barrage=value))
        for field in self.result["sequential_barrage"]:
            with self.subTest(missing=field):
                self.reject(lambda r, field=field: r["sequential_barrage"].pop(field))
        self.reject(lambda r: r["sequential_barrage"].update(per_frame_events=[]))
        for value in (None, {}, [], True):
            self.reject(lambda r, value=value: r["family_gameplay"]["sans_blaster_barrage"].update(native_formation=value))
        self.reject(lambda r: r["family_gameplay"]["sans_blaster_barrage"]["native_formation"].update(complete=True))

    def test_missing_duplicate_or_unrelated_nodes_cannot_complete_coverage(self):
        self.reject(lambda r: r["sequential_barrage"]["nodes"].pop())
        self.reject(lambda r: r["sequential_barrage"]["nodes"].append(deepcopy(r["sequential_barrage"]["nodes"][0])))
        for index in (-1, 8, True, 0.0, "0", 1):
            with self.subTest(index=index):
                self.reject(lambda r, index=index: r["sequential_barrage"]["nodes"][0].update(index=index))
        self.reject(lambda r: r["sequential_barrage"]["nodes"][0].update(extra_draw=True))
        self.reject(lambda r: r["sequential_barrage"]["nodes"][0].pop("submitted_vertices"))

    def test_nodes_and_capture_cannot_mix_native_casts_owners_or_controllers(self):
        for field in ("controller_uuid", "owner_uuid", "native_event_uuid", "source_ability"):
            with self.subTest(field=field):
                self.reject(lambda r, field=field: r["sequential_barrage"]["nodes"][0].update({field: "another-cast"}))
                self.reject(lambda r, field=field: r["screenshots"]["firing_sans_blaster_barrage"]["sequential_formation"].update({field: "another-cast"}))
                self.reject(lambda r, field=field: r["screenshots"]["firing_sans_blaster_barrage"]["sequential_formation"]["nodes"][0].update({field: "another-cast"}))

    def test_completed_native_receipt_must_match_every_binding_field_and_type(self):
        native = self.result["family_gameplay"]["sans_blaster_barrage"]["native_formation"]
        for field, value in native.items():
            bad = not value if type(value) is bool else value + 1 if type(value) is int else value + "changed"
            with self.subTest(field=field):
                self.reject(lambda r, field=field, bad=bad: r["family_gameplay"]["sans_blaster_barrage"]["native_formation"].update({field: bad}))
        # Python equality alone would accept these booleans as matching numeric receipts.
        self.reject(lambda r: r["family_gameplay"]["sans_blaster_barrage"]["native_formation"].update(schema=True))
        self.reject(lambda r: r["family_gameplay"]["sans_blaster_barrage"]["native_formation"].update(commit_observed=1))

    def test_all_original_identities_must_be_canonical_nonzero_uuids(self):
        for field in ("controller_uuid", "owner_uuid", "native_event_uuid", "cast_session_uuid"):
            for value in (None, True, "invented", "00000000-0000-0000-0000-000000000000",
                          "A0000000-0000-4000-8000-000000000001"):
                with self.subTest(field=field, value=value):
                    self.reject(lambda r, field=field, value=value: r["sequential_barrage"].update({field: value}))

    def test_catalog_payment_and_authored_schedule_cannot_be_replaced(self):
        for field, value in (("schema", True), ("source_ability", "sans_quad_blasters"), ("catalog_sha256", "0" * 64),
                             ("expected_nodes", 4), ("mode", "parallel"), ("charge_ticks", 1), ("duration_ticks", 160),
                             ("firing_gap", 0), ("world", "minecraft:the_nether"), ("payment_kind", "NPC_FATIGUE"),
                             ("borrowed", True), ("created_in_native_invocation", False), ("commit_observed", False),
                             ("complete", False), ("native_paid", 0), ("native_paid", True), ("native_paid", 100.0),
                             ("native_cast_tick", -1), ("native_cast_tick", True), ("native_cast_tick", 1000.0)):
            with self.subTest(field=field, value=value):
                self.reject(lambda r, field=field, value=value: r["sequential_barrage"].update({field: value}))
        for field, value in (("node_count", 4), ("mode", "parallel"), ("duration_ticks", 32), ("firing_gap", 1)):
            formation = dict(self.formation, **{field: value})
            with self.subTest(catalog_field=field), self.assertRaisesRegex(ValueError, "exact authored"):
                client.verify_sequential_barrage(self.result, formation)

    def test_node_clocks_cannot_predate_arming_or_exceed_retained_observation(self):
        for frame in (100, 125, -1, True, 110.0, "110"):
            with self.subTest(frame=frame):
                self.reject(lambda r, frame=frame: r["sequential_barrage"]["nodes"][0].update(audit_frame=frame))
        for field, value in (("armed_frame", -1), ("armed_frame", True), ("last_observed_frame", 100),
                             ("last_observed_frame", 123), ("last_observed_frame", 124.0)):
            with self.subTest(field=field, value=value):
                self.reject(lambda r, field=field, value=value: r["sequential_barrage"].update({field: value}))

    def test_each_node_requires_its_real_integer_firing_age_and_sequential_offset(self):
        for field, value in (("local_age", 23), ("local_age", 40), ("local_age", 24.0), ("local_age", True),
                             ("charge_ticks", 0), ("charge_ticks", 24.0), ("formation_age", 25),
                             ("formation_age", True), ("formation_age", 24.0)):
            with self.subTest(field=field, value=value):
                self.reject(lambda r, field=field, value=value: r["sequential_barrage"]["nodes"][0].update({field: value}))
        self.reject(lambda r: r["sequential_barrage"]["nodes"][7].update(formation_age=24))

    def test_positive_finite_submitted_beam_geometry_is_mandatory(self):
        for length in (0, -1, True, "32", float("nan"), float("inf"), 32.02):
            with self.subTest(length=length):
                self.reject(lambda r, length=length: r["sequential_barrage"]["nodes"][0].update(beam_length=length))
        for count in (0, -1, True, 96.0, "96", 100_001):
            with self.subTest(vertices=count):
                self.reject(lambda r, count=count: r["sequential_barrage"]["nodes"][0].update(submitted_vertices=count))

    def test_screenshot_requires_its_exact_current_frame_and_not_just_the_coverage_list(self):
        frame = "firing_sans_blaster_barrage"
        for value in (None, {}, [], True):
            self.reject(lambda r, value=value: r["screenshots"][frame].update(sequential_formation=value))
        for field in self.result["screenshots"][frame]["sequential_formation"]:
            with self.subTest(missing=field):
                self.reject(lambda r, field=field: r["screenshots"][frame]["sequential_formation"].pop(field))
        for value in ([], deepcopy(self.result["sequential_barrage"]["nodes"]),
                      [deepcopy(self.result["screenshots"][frame]["sequential_formation"]["nodes"][0])] * 2):
            self.reject(lambda r, value=value: r["screenshots"][frame]["sequential_formation"].update(nodes=value))
        for field, value in (("catalog_sha256", "0" * 64), ("audit_frame", 100), ("audit_frame", 125),
                             ("audit_frame", True), ("audit_frame", 113)):
            with self.subTest(field=field, value=value):
                self.reject(lambda r, field=field, value=value: r["screenshots"][frame]["sequential_formation"].update({field: value}))
        self.reject(lambda r: r["screenshots"][frame]["sequential_formation"].update(unbounded_events=[]))

    def test_capture_cannot_precede_a_retained_first_draw_or_mix_actual_formation_ages(self):
        self.reject(lambda r: r["sequential_barrage"]["nodes"][0].update(audit_frame=115))
        self.reject(lambda r: r["sequential_barrage"]["nodes"][0].update(local_age=29, formation_age=29))
        self.reject(lambda r: r["screenshots"]["firing_sans_blaster_barrage"]["sequential_formation"]["nodes"][0].update(
            local_age=27, formation_age=27))

    def test_capture_counts_and_production_audit_must_match_the_actual_firing_subset(self):
        for name, field, value in (("family_", "formation_nodes", 7), ("firing_", "formation_nodes", 7),
                                   ("firing_", "formation_firing_nodes", 8), ("firing_", "formation_firing_nodes", True),
                                   ("firing_", "source_ability", "sans_quad_blasters"),
                                   ("firing_", "render_component", "beam_charging")):
            with self.subTest(name=name, field=field):
                self.reject(lambda r, name=name, field=field, value=value: r["screenshots"][name + "sans_blaster_barrage"].update({field: value}))
        for missing in ("sans:formation_nodes_8", "sans:formation_firing_3"):
            self.reject(lambda r, missing=missing: r["family_render_audit"]["sans_blaster_barrage"].remove(missing))

    def test_checkpoints_cannot_be_missing_duplicated_or_reordered(self):
        for checkpoint in self.result["checks"]:
            with self.subTest(checkpoint=checkpoint):
                self.reject(lambda r, checkpoint=checkpoint: r["checks"].remove(checkpoint))
                self.reject(lambda r, checkpoint=checkpoint: r["checks"].append(checkpoint))
        for index in range(len(self.result["checks"]) - 1):
            def swapped(result, index=index):
                checks = result["checks"]
                checks[index], checks[index + 1] = checks[index + 1], checks[index]
            with self.subTest(swapped_index=index):
                self.reject(swapped)


if __name__ == "__main__":
    unittest.main()
