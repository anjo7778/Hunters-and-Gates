"""Synthetic Authority verifier inputs; never Minecraft runtime evidence."""
import hashlib
from pathlib import Path
import sys
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from sans_authority_evidence import CAPTURES, COMMANDS, OPENING, ROOTS


def qualification(god):
    return {"setup": "synthetic_prior_mastery_and_room_witnesses", "progression_playthrough": False,
            "native_soul_warden_selected": True, "real_fragment_consumed": True, "authority_claimed": True,
            "god_observations": "synthetic_outcomes_on_ordinary_server_ticks", "god_observation_count": 19 if god else 0,
            "god_quest_claimed": god, "ascension_claimed": god}


def synthetic_receipt():
    owner, observer, target, bystander = (str(UUID(int=i)) for i in (1, 2, 3, 4))
    data = {"schema": 1, "owner_uuid": owner, "observer_uuid": observer, "qualification_fixture": qualification(True),
            "owner_removed": True, "client_sources_removed": True, "observer_native_state_preserved": True,
            "client_owner_profile_seen": True, "owner_player_info_removed": True,
            "observer_player_info_preserved": True,
            "terrain_restored": True, "failure": "", "receipts": {},
            "native_claim_accounting": {"key": "vessel:huntersgates:soul_warden", "limit_before": 1,
                "limit_after_claim": 1, "limit_after_cleanup": 1, "count_before": 0, "count_after_claim": 1,
                "count_after_cleanup": 0, "caster_claim_created": True, "caster_claim_released": True,
                "other_soul_warden_claims_preserved": True, "observer_claims_preserved": True}}
    for i, root in enumerate(ROOTS):
        opening, cooldown = (100, 900) if i == 2 else (300, 1800 if i == 0 else 2400)
        bills, upkeep, age = (1, 10, 24) if i == 2 else (12, 240, 261) if i == 3 else (0, 0, 35 if i == 0 else 241)
        data["receipts"][root] = {"owner_uuid": owner, "source_uuid": str(UUID(int=i + 10)), "target_uuid": target,
            "bystander_uuid": bystander, "mana_before": 1000, "mana_after_opening": 1000 - opening, "maximum_mana": 1000,
            "opening_paid": opening, "native_commits": 1, "cooldown_ticks": cooldown, "native_owner_qualified": True,
            "source_owned": True, "native_survival": True, "free_cast": False, "god_qualified": i == 3,
            "upkeep_bills": bills, "upkeep_paid": upkeep, "mana_after_cleanup": 1000 - opening - upkeep,
            "source_age_at_close": age, "damage": 50 if i in (1, 3) else 0, "damage_budget": 100,
            "bystander_damage": 0, "source_removed": True, "cooldown_retained": True, "cleanup_verified": True}
        target_scope, budget_scope, bystander_role = (
            ("captured_victim", "captured_victim", "intersecting_unselected_hostile") if i == 1 else
            ("observed_hostiles", "per_victim", "off_ray_hostile") if i == 3 else
            ("none", "none", "no_damage_control"))
        data["receipts"][root].update(target_scope=target_scope, damage_budget_scope=budget_scope,
                                      bystander_role=bystander_role)
        if i == 1:
            data["receipts"][root]["final_target_control"] = {
                "geometry": "server_published_firing_bone_overlap", "placement": "after_native_target_capture",
                "eligible_hostile": True, "captured_target_unchanged": True, "shared_intersections": 1}
        if i == 3:
            data["receipts"][root]["off_ray_control"] = {
                "geometry": "server_published_native_rays_with_collision_margin", "collision_margin": .125,
                "observed_source_ticks": 261, "firing_ticks": 100, "beam_segments_checked": 500,
                "hostile_observed": True, "intersections": 0}
    frames = {}
    for index, (name, (root, phase)) in enumerate(CAPTURES.items(), 1):
        controller = "SansSpatialFieldController" if root == ROOTS[0] else "SansCorridorController" if root == ROOTS[2] else "SansGasterController"
        geometry = {"render_admitted": True, "entity_class": "com.huntersandgates.families.sans." + controller}
        if root == ROOTS[0]:
            geometry.update(kind="dominion", radius=10, age=25)
            draws = ["sans:absolute_dominion"]
        elif root == ROOTS[2]:
            geometry.update(kind="corridor", remaining=390, endpoints=[{"feet": [0, 81, 0], "normal": [0, 0, -1]}, {"feet": [0, 81, 8], "normal": [0, 0, -1]}])
            draws = ["sans:bounded_corridor_apertures"]
        elif phase in COMMANDS:
            geometry.update(kind="gaster", owner_uuid=owner, nodes=[])
            draws = []
        else:
            geometry.update(kind="gaster", owner_uuid=owner, nodes=[{"kind": 0 if phase == "bones" else 2,
                "age": 12 if phase == "bones" else 26 if phase == "firing" else 3, "charge": 12 if phase == "bones" else 24,
                "length": 12 if phase == "firing" else 0, "width": 1}])
            draws = ["sans:paid_gaster_nodes_1"]
        frames[name] = {"source_ability": root, "filename": name + ".png", "construct_kind": -1, "world_frame": index,
            "sha256": hashlib.sha256(name.encode()).hexdigest(), "family_phase": {"ability": root, "phase": phase,
                "owner_uuid": owner, "source_uuid": data["receipts"][root]["source_uuid"],
                "native_paid_receipt": {key: data["receipts"][root][key] for key in OPENING},
                "qualification_fixture": qualification(root == ROOTS[3]), "geometry": geometry, "production_draws": draws}}
        if phase in COMMANDS:
            side = "LEFT" if phase == "command_left" else "RIGHT"
            rotation = {"command_left": [-.95, .95, -.30], "command_right": [-.95, -.95, .30],
                        "command_up": [-1.5, 0, .10], "command_down": [-.20, 0, .08]}[phase]
            matrix = [1.0, 0, 0, 0, 0, 1.0, 0, 0, 0, 0, 1.0, 0, 0, 0, 0, 1.0]
            frames[name]["family_phase"]["caster_motion"] = {
                "actor": "paid_authority_owner", "owner_uuid": owner, "gesture": "JUDGMENT_" + phase.removeprefix("command_").upper(),
                "renderer": "epicfight_native", "source": ROOTS[1], "generation": index + 100, "elapsed_ticks": 6.5,
                "arm": side, "selected_hand_joint": "Hand_L" if side == "LEFT" else "Hand_R", "arm_rotation": rotation,
                "other_parts_untouched": True, "hand_matrix": matrix.copy(), "root_matrix": matrix.copy(), "right_thigh_matrix": matrix.copy(),
                "draw_frame": index + 200, "current_cast_frame": index + 200, "fixture_scope": "fully_resistant_target_caster_pose_only",
                "motion": {"generation": index + 100, "frames": 4, "maximum_hand_change": .25,
                           "maximum_root_change": 0, "maximum_thigh_change": 0}}
    return {"synthetic_fixture": "Parser data only, not runtime evidence", "sans_authority_positive": data, "screenshots": frames}
