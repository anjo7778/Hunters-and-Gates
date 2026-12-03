"""The client gate must reject stale evidence, incomplete runs, and changed images."""
from pathlib import Path
from copy import deepcopy
import hashlib
import json
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_client_smoke as client
from interface_journey_fixtures import add_interface_journeys
from tournament_enrollment_fixtures import add_tournament_enrollment


def png_fixture():
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    pixels = b"".join(b"\0" + bytes((x * 17 + y * 31) % 256 for x in range(640 * 3)) for y in range(360))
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
                "same_survivor_identity": True, "injury_retained_after_reprojection": True, "saved_health_fraction": .75,
                "intelligence_native_damage": True, "intelligence_same_mind_after_rejoin": True,
                "intelligence_knowledge_after_reprojection": True, "intelligence_saved_exposures": 1},
            "compatibility_mods": {"epicfight": True, "wom": True}, "observed_beam_geometry": {"length": 24, "direction": [0, 0, 1]},
            "observed_render_types": [0, 1, 2, 3, 4], "family_native_casts":list(client.GALLERY),
            "family_gameplay":{key:{"mana_before":1000,"mana_after":900,"evolution_eligible":True,"base_scale":1} for key in client.GALLERY},
            "family_native_models":{key:[s["entity"] for s in a["operators"] if s["type"]=="summon"] for key,a in client.GALLERY.items()},
            "family_render_audit":{key:[a["family"]+":effect_4",a["family"]+":beam_firing"] for key,a in client.GALLERY.items()}, "screenshots": {}, "checks": [
                "unawakened command rejects assignment", "native skills synchronize before System unlock",
                "combat off cannot cast", "survival cast consumes native mana", "cooldown repeat does not spend twice",
                "insufficient mana cannot create a cast", "second skill page synchronized", "shortcut moves to supported ground",
                "mantle buffs actual player attributes", "arc damages native-valid target", "family change clears mantle",
                "real damage event credits guard energy", "kinetic release damages target and spends charge",
                "family and native progress survive actual reconnect", "clean singleplayer shutdown",
                "native NPC growth saved with native profile", "native NPC growth survives actual reconnect",
                "native NPC casts through existing combat AI", "native NPC beam damages target with native fatigue cost",
                "native NPC family and cooldown survive actual reconnect",
                "creation power draft reaches the real server", "open world settings through pause entry",
                "planned power settings remain locked", "unapplied settings never change the server",
                "stale settings response preserves the unsaved draft", "stale payload cannot overwrite current world settings",
                "explicit settings reload adopts current revision", "owner payload commits the displayed world settings",
                "world power settings survive actual reconnect",
                "actual native NPC guard earns Kinetic energy", "native NPC Kinetic AI spends charge and native fatigue",
                "native NPC Kinetic wave rendered screenshot", "native Kinetic state saved without transient charge",
                "native Kinetic family and cooldown survive actual reconnect",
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
            "world_settings": {"creation_handoff": True, "owner_authorized": True, "planned_locked": True,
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
                "custom_cooldown_untouched_at_heal": True, "native_resource_commit_observed": True, "enemy_defeated": True,
                "no_manual_cast_or_resource_action": True, "native_skill_uses_after_heal": 1,
                "native_skill_uses_after_custom": 2, "native_fatigue_before": 0,
                "native_fatigue_after_heal": 8, "native_fatigue_after_custom": 24,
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
            (self.evidence / (name + ".png")).write_bytes(data)
            self.result["screenshots"][name] = {"filename": name + ".png", "width": 640, "height": 360,
                "client_actor_scale":2 if name in {"family_titan_1","family_titan_authority"} else 1,
                "sampled_colors": 120, "sha256": hashlib.sha256(data).hexdigest()}
            if name in client.FLAT_DASHBOARDS:
                self.result["screenshots"][name].update({"dashboard_contrast_cells": 24,
                    "dashboard_contrast_rows": 6, "dashboard_contrast_columns": 8})
        # Synthetic validator input; this is never supplied as executed game evidence.
        intelligence = {"ability": "gaster_blaster", "observer_type": "minecraft:cave_spider",
            "caster_uuid": "11111111-1111-4111-8111-111111111111",
            "observer_uuid": "22222222-2222-4222-8222-222222222222",
            "construct_uuid": "33333333-3333-4333-8333-333333333333",
            "cue_opponent_uuid": "11111111-1111-4111-8111-111111111111",
            "caster_identified_from_cue": True,
            "outcome_opponent_uuids": ["11111111-1111-4111-8111-111111111111"],
            "fixture_max_health": 100, "mana_before": 400, "mana_after": 350, "mana_cost": 50,
            "fixture_mana_before": 275, "fixture_mana_after": 275,
            "movement_speed_before": .3, "movement_speed_after": .3,
            "attack_damage_before": 2, "attack_damage_after": 2,
            "max_health_before": 100, "max_health_after": 100, "health_before": 100, "health_after": 100,
            "maximum_lateral_displacement": 1.2, "maximum_client_lateral_displacement": 1.1,
            "cast_game_tick": 100, "observed_game_tick": 104, "reaction_pending_tick": 104,
            "dodge_game_tick": 114, "reaction_ticks": 8, "measured_reaction_ticks": 10,
            "observation_ticks": 45, "cue_exposures": 2, "dodges": 1, "failed_counters": 0,
            "observed_hits": 0, "body_render_frames": 20, "firing_render_frames": 2, "outcome": "evaded",
            "decision_history": [{"game_tick": 104, "sample_game_tick": 104, "action": "CONTINUE_NATIVE", "reason": "reaction_pending",
                                  "target_uuid": "11111111-1111-4111-8111-111111111111"},
                                 {"game_tick": 114, "sample_game_tick": 114, "action": "DODGE", "reason": "visible_threat",
                                  "target_uuid": "11111111-1111-4111-8111-111111111111"}],
            "start_position": [0, 64, 10], "end_position": [1, 64, 10], "beam_direction": [0, 0, 1],
            "screenshot": "intelligence_combat"}
        intelligence.update({key: True for key in ("ordinary_ai", "native_tick_owner", "world_settings_unchanged",
            "native_cooldown", "can_see_caster_at_cast", "reaction_pending", "native_attributes_unchanged",
            "outcome_verified", "cleanup_complete", "screenshot_captured",
            "fixture_mana_restored", "fixture_regeneration_restored")})
        native_frame = {"observer_uuid": intelligence["observer_uuid"], "construct_uuid": intelligence["construct_uuid"],
            "observer_renderer": "CaveSpiderRenderer", "construct_renderer": "PowerConstructRenderer",
            "observer_position": [1, 64, 10], "lateral_displacement": 1, "beam_length": 24,
            "construct_visual_age": 25, "native_body_drawn": True, "firing_construct_drawn": True}
        intelligence["captured_frame"] = deepcopy(native_frame)
        self.result["monster_intelligence"] = intelligence
        self.result["screenshots"]["intelligence_combat"].update({"construct_kind": 2, "world_frame": 100,
            "native_intelligence": native_frame})
        self.result["checks"] += ["prepare native monster intelligence combat",
            "native intelligence combat arena and ordinary creature settle",
            "native intelligence creature synchronizes with its ordinary renderer",
            "arm actual native intelligence firing frame", "cast one paid blaster at the ordinary native creature",
            "ordinary native ticks complete delayed movement and actual beam outcome",
            "native intelligence firing screenshot saved", "begin separate native intelligence frame sweep"]
        timings = {"samples": 20, "mean_ns": 33333333, "p95_ns": 35000000, "max_ns": 40000000}
        intelligence.update({"combat_frame_intervals_ns": deepcopy(timings), "preset_frame_intervals_ns": {},
            "preset_native_checks": {}, "frame_sweep_settings_restored": True, "frame_sweep_game_ticks": 500,
            "frame_timing_scope": "Synthetic verifier fixture; total render intervals in capped client"})
        for sophistication in ("BASIC", "ADVANCED", "REALISTIC", "EXTREME"):
            for retention in ("ENCOUNTER", "SHORT_TERM", "LONG_TERM", "LIFETIME"):
                key = sophistication + "/" + retention
                intelligence["preset_frame_intervals_ns"][key] = {**timings, "sophistication": sophistication,
                    "retention": retention, "observer_uuid": intelligence["observer_uuid"], "native_body_drawn": True}
                intelligence["preset_native_checks"][key] = {"ordinary_ai": True, "native_attributes_unchanged": True,
                    "observer_alive": True, "observer_uuid": intelligence["observer_uuid"], "game_tick": 150,
                    "active_minds": 1, "stored_minds": 20, "last_decisions": 1, "decision_budget": 16}
                self.result["checks"] += ["apply native intelligence frame preset " + key,
                    "twenty actual native creature frame intervals " + key,
                    "verify native creature and budget for timed preset " + key]
        self.result["checks"] += ["restore original intelligence settings after timed frame sweep",
            "clean up native intelligence combat fixture"]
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
        for name, page in client.PHONE_PAGES.items():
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
                "beam_length":step.get("range",24),"render_component":"legacy_construct_2" if sans else "beam_firing"})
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
        add_interface_journeys(self.result)
        add_tournament_enrollment(self.result)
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
        self.save()

    def save(self):
        (self.evidence / "result.json").write_text(json.dumps(self.result), encoding="utf-8")

    def test_current_complete_evidence_passes_but_wrong_source_fails(self):
        self.assertEqual(client.verify(self.evidence, "abc123")["status"], "passed")
        with self.assertRaisesRegex(ValueError, "current source"):
            client.verify(self.evidence, "different")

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
                      "save_rejoin_verified", "same_survivor_identity", "injury_retained_after_reprojection",
                      "intelligence_native_damage", "intelligence_same_mind_after_rejoin", "intelligence_knowledge_after_reprojection"):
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

    def test_intelligence_rejects_claimed_dodge_without_real_movement_or_payment(self):
        original = deepcopy(self.result)
        for field, value in (("ordinary_ai", False), ("mana_after", 400), ("maximum_lateral_displacement", 0),
                             ("maximum_client_lateral_displacement", float("nan")), ("movement_speed_after", .6),
                             ("dodges", 0), ("cue_exposures", 1), ("cleanup_complete", False),
                             ("fixture_mana_after", 350), ("fixture_mana_restored", False),
                             ("fixture_regeneration_restored", False)):
            with self.subTest(field=field):
                self.result = deepcopy(original); self.result["monster_intelligence"][field] = value; self.save()
                with self.assertRaisesRegex(ValueError, "Monster intelligence"):
                    client.verify(self.evidence, "abc123")

    def test_intelligence_rejects_reaction_before_knowledge_and_substitute_rendered_body(self):
        original = deepcopy(self.result)
        for field, value in (("dodge_game_tick", 103), ("measured_reaction_ticks", 2),
                             ("reaction_ticks", True), ("firing_render_frames", 0)):
            with self.subTest(field=field):
                self.result = deepcopy(original); self.result["monster_intelligence"][field] = value; self.save()
                with self.assertRaisesRegex(ValueError, "Monster intelligence"):
                    client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        self.result["screenshots"]["intelligence_combat"]["native_intelligence"]["observer_uuid"] = original["monster_intelligence"]["caster_uuid"]
        self.save()
        with self.assertRaisesRegex(ValueError, "Monster intelligence"):
            client.verify(self.evidence, "abc123")

    def test_intelligence_failed_evasion_requires_native_damage(self):
        record = self.result["monster_intelligence"]
        record.update({"dodges": 0, "failed_counters": 1, "outcome": "failed_evasion"})
        self.save()
        with self.assertRaisesRegex(ValueError, "Monster intelligence"):
            client.verify(self.evidence, "abc123")
        # FAILED_COUNTER is the native damage receipt category for a failed
        # attempted defense; it is not duplicated as a second HIT exposure.
        record.update({"observed_hits": 0, "health_after": 82})
        self.save(); client.verify(self.evidence, "abc123")

    def test_intelligence_visible_hazard_does_not_require_unseen_caster_identity(self):
        record = self.result["monster_intelligence"]
        record.update({"cue_opponent_uuid": record["construct_uuid"], "caster_identified_from_cue": False})
        for step in record["decision_history"]:
            step["target_uuid"] = record["construct_uuid"]
        # The real impact may identify its caster later; either authenticated
        # source can hold the single factual outcome, never another opponent.
        self.save(); client.verify(self.evidence, "abc123")
        record["outcome_opponent_uuids"] = [record["construct_uuid"]]
        self.save(); client.verify(self.evidence, "abc123")

    def test_intelligence_rejects_unrelated_cue_or_outcome_identity(self):
        original = deepcopy(self.result)
        for field, value in (("cue_opponent_uuid", original["monster_intelligence"]["observer_uuid"]),
                             ("caster_identified_from_cue", False),
                             ("outcome_opponent_uuids", [original["monster_intelligence"]["observer_uuid"]]),
                             ("outcome_opponent_uuids", [original["monster_intelligence"]["caster_uuid"],
                                                         original["monster_intelligence"]["construct_uuid"]])):
            with self.subTest(field=field, value=value):
                self.result = deepcopy(original); self.result["monster_intelligence"][field] = value; self.save()
                with self.assertRaisesRegex(ValueError, "Monster intelligence"):
                    client.verify(self.evidence, "abc123")

    def test_intelligence_frame_costs_require_every_real_preset_and_native_budget(self):
        original = deepcopy(self.result)
        for section, key, value in (("preset_frame_intervals_ns", "samples", 0),
                                    ("preset_frame_intervals_ns", "mean_ns", float("nan")),
                                    ("preset_native_checks", "last_decisions", 17),
                                    ("preset_native_checks", "observer_alive", False)):
            with self.subTest(section=section, key=key):
                self.result = deepcopy(original)
                self.result["monster_intelligence"][section]["EXTREME/LIFETIME"][key] = value
                self.save()
                with self.assertRaisesRegex(ValueError, "Monster intelligence"):
                    client.verify(self.evidence, "abc123")
        self.result = deepcopy(original)
        del self.result["monster_intelligence"]["preset_frame_intervals_ns"]["BASIC/ENCOUNTER"]
        self.save()
        with self.assertRaisesRegex(ValueError, "Monster intelligence"):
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
        for name, field, bad in (("phone_inbox", "civic_font_loaded", False),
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

    def test_gallery_beam_screenshot_requires_actual_firing_stage(self):
        original=deepcopy(self.result)
        key="shrine_authority"
        for field,bad in (("beam_length",0),("source_ability","fire_1"),("render_component","beam_charging"),("construct_age",0)):
            self.result=deepcopy(original)
            self.result["screenshots"]["firing_"+key][field]=bad
            self.save()
            with self.subTest(field=field), self.assertRaisesRegex(ValueError,"firing-stage beam frame"):
                client.verify(self.evidence,"abc123")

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
        self.reject_projectile_change(lambda result: result.update({"capture_diagnostics": {str(index): {} for index in range(513)}}),
                                      "512-capture map")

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
                             ("native_skill_uses_after_heal", True), ("native_resource_commit_observed", False),
                             ("native_fatigue_after_custom", 0), ("target_health_after", 1),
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


if __name__ == "__main__":
    unittest.main()
