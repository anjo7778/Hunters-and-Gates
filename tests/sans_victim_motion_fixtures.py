"""Synthetic parser inputs only; these arrays are not Minecraft runtime evidence."""
import hashlib
from pathlib import Path
import sys
from uuid import UUID

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from sans_victim_motion_evidence import ABILITY, PHASES


def _sample(age, tick, start, rise, landing, clear):
    position = list(start)
    controlled = False
    state, ticks = "NONE", 0
    if 8 <= age <= 12:
        position[1] += rise * (age - 7) / 5
        controlled = True
        state, ticks = ("COMPLETE" if age == 12 else "ACTIVE"), 5
    elif 12 < age < landing:
        position[1] += rise * (landing - age) / (landing - 12)
    if clear and age >= 45:
        position[0] -= 1.6 * min(age - 44, 3)
        if age <= 47:
            controlled = True
            state, ticks = ("COMPLETE" if age == 47 else "ACTIVE"), 3
    return {"age": age, "tick": tick + age, "position": position,
            "health": 996.67 if clear and age >= 49 else 1000,
            "no_gravity": False, "no_ai": controlled, "controlled": controlled,
            "body_clear": True, "motion_state": state, "motion_ticks": ticks}


def _case(name, index):
    clear = name == "clear"
    owner, target, source, observer = (str(UUID(int=value)) for value in (1 + index * 10, 3 + index * 10, 4 + index * 10, 2))
    start, height = [0.5 + index * 64, 81.0, 10.5], 1.95
    rise, terminal, landing, tick = (2.4, 241, 23, 1000) if clear else (1.03, 30, 20, 2000)
    return {
        "owner_uuid": owner, "target_uuid": target, "source_uuid": source, "observer_uuid": observer,
        "target_entity_id": 200 + index * 10, "source_entity_id": 201 + index * 10,
        "dimension": "minecraft:overworld", "start": start, "target_height": height,
        "ceiling_bottom": 0 if clear else start[1] + 3,
        "qualification_fixture": {"setup": "synthetic_prior_mastery_and_room_witnesses",
            "native_authority": True, "real_fragment_consumed": True},
        "body_fixture": {"entity_type": "minecraft:husk", "no_gravity": False, "no_ai": False,
            "knockback_resistance": 0, "voluntary_motion": "native_goals_removed_and_speed_zero"},
        "native_claim": {"limit_before": 1, "limit_after_claim": 1, "limit_after_cleanup": 1,
            "count_before": 0, "count_after_claim": 1, "count_after_cleanup": 0,
            "other_claims_preserved": True, "observer_claims_preserved": True},
        "payment": {"commits": 1, "maximum_mana": 1000, "mana_before": 1000,
            "mana_after_opening": 700, "paid": 300, "cooldown_opening": 2400,
            "mana_after_cleanup": 700, "cooldown_retained": True},
        "samples": [_sample(age, tick, start, rise, landing, clear) for age in range(terminal + 1)],
        "fall": {"raw_distance": rise - .08, "adjusted_distance": 0,
            "multiplier_before": 1, "multiplier_after": 1, "canceled_before": False, "canceled_after": False,
            "event_tick": tick + landing, "landing_tick": tick + landing, "landing_age": landing,
            "landing_position": start.copy(), "health_before": 1000, "health_after": 1000, "credit_retired": True},
        "impact": {"age": 49, "owner_uuid": owner, "target_uuid": target, "source_uuid": source,
            "damage": 3.33, "bone_touches": True, "health_before": 1000, "health_after": 996.67} if clear else {},
        "cleanup": {"retirement": "natural" if clear else "after_ceiling_landing", "retired_age": terminal,
            "observed_ticks": 8, "native_control_released": True, "no_ai_restored": True,
            "no_gravity_restored": True, "fall_allowance_retired": True, "source_removed": True,
            "client_source_removed": True, "owner_removed": True, "target_removed": True,
            "client_actors_removed": True, "owner_profile_removed": True, "observer_state_preserved": True,
            "terrain_restored": True, "view_restored": True},
    }


def synthetic_victim_motion_receipt():
    cases = {name: _case(name, index) for index, name in enumerate(PHASES)}
    screenshots = {}
    frame = 100
    for name, phases in PHASES.items():
        case = cases[name]
        start = case["start"]
        rise = 2.4 if name == "clear" else case["ceiling_bottom"] - start[1] - case["target_height"] - .02
        ages = {"grounded": 7, "lift": 12, "landed": 26, "left": 47, "impact": 50,
                "cleanup": case["cleanup"]["retired_age"]}
        counts = {"grounded": 1, "lift": 5, "landed": 10, "left": 13, "impact": 14, "cleanup": 20}
        camera_position = [start[0] - 4, start[1] + 1.62, start[2] - 5]
        for index, phase in enumerate(phases):
            frame += 10
            key = f"probe_{ABILITY}_mobile_{name}_{phase}"
            sample = case["samples"][ages[phase]]
            world = sample["position"].copy()
            if phase == "lift":
                world[1] = start[1] + rise * .8
            elif phase == "left":
                world[0] = start[0] - 4
            pose = [1., 0, 0, 0, 0, 1., 0, 0, 0, 0, 1., 0,
                    world[0] - camera_position[0], world[1] - camera_position[1], world[2] - camera_position[2], 1.]
            screenshots[key] = {
                "filename": key + ".png", "source_ability": ABILITY, "width": 960, "height": 540,
                "sampled_colors": 120, "sha256": hashlib.sha256(key.encode()).hexdigest(), "world_frame": frame,
                "family_phase": {"fixture": "native_mobile_victim", "case": name, "phase": phase,
                    "owner_uuid": case["owner_uuid"], "target_uuid": case["target_uuid"], "source_uuid": case["source_uuid"],
                    "current_frame": frame + 1000, "source_present": phase != "cleanup", "server_sample": dict(sample),
                    "body": {"entity_id": case["target_entity_id"], "target_uuid": case["target_uuid"],
                        "renderer": "epicfight_skinned_mesh", "frame": frame + 1000, "partial": .5,
                        "world_position": world, "entity_position": sample["position"].copy(), "pose_matrix": pose,
                        "draw_count": 30 + index * 10, "distinct_positions": counts[phase], "hurt_time": 9 if phase == "impact" else 0},
                    "camera": {"frame": frame + 1000, "position": camera_position.copy(), "look": [0., 0., 1.],
                        "projection": [1., 0, 0, 0, 0, 1., 0, 0, 0, 0, -1.001, -1., 0, 0, -.1, 0.],
                        "fixed": True, "target_visible": True}},
            }
    return {"synthetic_fixture": "Synthetic parser data only; not runtime evidence or rendered Minecraft frames",
            "sans_judgment_victim_motion": {"schema": 1, "failure": "", "completed": True, "cases": cases},
            "screenshots": screenshots}
