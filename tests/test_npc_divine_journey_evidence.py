"""Synthetic corruption controls for the independent reader; these are not native gameplay evidence."""
from copy import deepcopy
import gzip
import importlib.util
import math
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_npc_divine_journey as verifier


def hall_fixture(row, authority="COMPLETE", paid=False):
    """Synthetic native-owner relationships only; never a gameplay result."""
    def uid(label): return str(uuid.uuid5(uuid.UUID(row["body"]), label))
    transit = row.get("native_transit")
    first = min(p["tick"] for p in transit["paths"]) - 1 if transit else min(p["tick"] for p in row["paid_casts"]) - 20
    held = max(s["tick"] for s in transit["steps"]) + 1 if transit else first + 15
    drained = held + 1
    party, player = uid("party"), transit["player"] if transit else uid("player")
    def session(body): return str(uuid.uuid5(uuid.UUID(body), "native_runtime"))
    def state(body, hunter, tick, selected, ready=0, uses=0, bound=True):
        return dict(tick=tick, body=body, hunter=hunter, skills_used=uses, native_ready=ready, native_ready_type=4,
                    fatigue=0, fatigue_type=3, last_skill="", last_skill_type=0, power_ready=0, cooldowns={},
                    power_present=True, power_hunter=hunter, power_family=verifier.FAMILY, power_families=[verifier.FAMILY],
                    authority=authority if selected else "NONE", no_ai=False, observer_session=session(body) if bound else "",
                    runtime=dict(present=True, session=session(body), family=verifier.FAMILY, hunter=hunter,
                                 retiring=False, current=True, eligible=True))
    actors = []
    for i in range(8):
        body, hunter = (row["body"], row["hunter"]) if i == 0 else (uid("body" + str(i)), uid("hunter" + str(i)))
        admission = dict(tick=first, body=body, hunter=hunter, body_tick=0, profile_present=True, controlled_profile=True,
                         capacity_before=i, canonical_profile=True, body_profile_same=True, helper_join_seen=True, live_loaded_body=True,
                         name="Synthetic reader helper", profile_name="Synthetic reader helper", raid_helper=True, raid_helper_type=1,
                         body_profile=hunter, body_profile_type=8, owner=player, owner_uuid_present=True, owner_type=11,
                         gate=row["gate"], gate_uuid_present=True, gate_type=11, party=party, party_uuid_present=True, party_type=11,
                         instance=row["instance"], instance_type=8, roster_type=9, roster_element_type=10, roster_size=8,
                         body_rows=1, live_profile_rows=1)
        initial = state(body, hunter, first, i == 0, bound=False)
        binding = dict(tick=first, source="first_entity_pre", body=body, hunter=hunter, session=session(body),
                       holder="NATIVE_HUNTER:" + hunter, native_owner_same=True, runtime_owner_unchanged_after_watch=True,
                       original_state=deepcopy(initial))
        actors.append(dict(body=body, hunter=hunter, cast_session=session(body), session_bound=True, session_binding=binding,
                           first_tick=first, first_entity_tick=0,
                           admission=admission, watch_started_tick=first, watch_started_at="first_entity_pre",
                           initial=initial, at_hold=state(body, hunter, held, i == 0),
                           at_drain=state(body, hunter, drained, i == 0, 2**63 - 1 if i == 0 else 0)))
    phase = dict(schema=3, scope="original_hall_combat_before_controlled_boss_measurement", instance=row["instance"], gate=row["gate"],
                 party=party, player=player, selected_body=row["body"],
                 started_tick=first - 1, held_tick=held, drained_tick=drained, actors=actors, payments=[], outcomes=[], effects=[],
                 residuals=[dict(tick=drained, counts=[dict(body=a["body"], timed=0, operations=0, sources=0) for a in actors])])
    if paid:
        at = first + 1; actor = actors[0]
        target = dict(present=True, id=uid("actual_target"), type="slrdungeons:the_last_experiment", health=50., alive=True,
                      same_level=True, current_loaded_object=True, position=[3.5, 97., 2.5])
        for key, value in (("slr_dungeon_instance", row["instance"]), ("slr_dungeon_encounter", "r1:hall_pack:hall_pack_wave"),
                           ("slr_dungeon_marker", "hall_0_0"), ("slr_dungeon_role", "normal")):
            target[key] = value; target[key + "_type"] = 8
        after = state(row["body"], row["hunter"], at, True, at + 10, 1)
        after.update(fatigue=7, last_skill="HG:divine_energy_1", last_skill_type=8, power_ready=at + 10, cooldowns={"divine_energy_1": at + 100})
        for key in ("at_hold", "at_drain"):
            actor[key].update(skills_used=1, power_ready=after["power_ready"], cooldowns=after["cooldowns"].copy())
        actor["at_hold"]["native_ready"] = at + 10
        receipt = dict(id=uid("hall_payment"), ability="divine_energy_1", tick=at, body=row["body"], holder="NATIVE_HUNTER:" + row["hunter"],
                       paid=7, kind="MANAGED_FATIGUE", policy_revision=row["paid_casts"][0]["policy_revision"], cast_session=actor["cast_session"],
                       catalogue_fingerprint="b" * 64, ability_family=verifier.FAMILY, authority=authority,
                       current_native_target=target, original_state_after=after, phase="navigation")
        phase["payments"].append(receipt)
        phase["effects"].append(dict(id=uid("beam"), owner=row["body"], type="huntersgates:power_construct", kind="power_construct",
                                     cast=receipt["id"], spawn_tick=at, ended_tick=drained, removal="DISCARDED"))
        phase["outcomes"].append(dict(sequence=0, kind="damage", tick=at + 1, source=row["body"], target=deepcopy(target), damage=3., damage_type="mage"))
    return phase


def fixture():
    counter = iter(range(1, 10_000))
    def new(): return str(uuid.UUID(int=next(counter)))
    hunter, run, player = new(), new(), new()
    def pay(ability, tick, body):
        return dict(id=new(), ability=ability, tick=tick, body=body, holder="NATIVE_HUNTER:" + hunter, paid=7, kind="MANAGED_FATIGUE", policy_revision=2)
    encounters = []
    for i, at in enumerate((100, 20_000, 50_000, 60_000, 70_000)):
        body, boss, instance, gate = new(), new(), new(), new()
        paid = [pay("divine_energy_1", at + t, body) for t in (1, 10, 20, 30)]
        if i in (2, 4): paid.append(pay("divine_energy_2", at + 40, body))
        observations = [dict(cast=p["id"], beam=new(), target=boss, tick=p["tick"], damage=10., health_after=200. - j * 10,
                             window_ticks=100) for j, p in enumerate(paid[1:4])]
        encounters.append(dict(leg=i, hunter=hunter, body=body, boss=boss, instance=instance, gate=gate,
                               dungeon=verifier.TEMPLATES["ABSOLUTE_BEING" if i < 3 else "RULERS_VIGIL"][0], encounter="native:boss", marker="native:marker",
                               closed_paid_beam_denied=True, native_hits=4, native_damage=40., altar_strikes=7, actual_deaths=1, actual_drops=1,
                               paid_casts=paid, positive_beam_observations=observations, support_wound_tick=at + 35 if i in (2, 4) else -1,
                               support_hp_loss=3. if i in (2, 4) else 0.))
    for i, encounter in enumerate(encounters):
        encounter["native_entry_combat"] = hall_fixture(encounter, "NONE" if i == 0 else "PARTIAL" if i == 1 else "COMPLETE")
    patients = [new() for _ in range(10)]; pairs = []
    for stage, count, at in (("PARTIAL", 12, 1000), ("COMPLETE", 24, 21_000)):
        body = new()
        for i in range(count):
            tick = at + 100 + i * 850
            pairs.append(dict(stage=stage, round=i, body=body, patient=patients[i % 10], wounder=new(), target=new(),
                              native_wound=3., wound_tick=tick, native_beam_hp_loss=10.,
                              paid_beam=pay("divine_energy_1" if stage == "PARTIAL" else "divine_energy_authority", tick + 1, body),
                              paid_heal=pay("divine_energy_2", tick + 10, body), control_outcomes=i + 1, balance_outcomes=i + 1,
                              authority_attuned_at=at, native_mastery_encounter=new(), native_outcome_tick=tick + 11))
    ward_body, attacker = new(), new()
    ward_paid = [pay("divine_energy_authority", t, ward_body) for t in (72_000, 73_000, 74_000)]
    attacks = []
    def hit(purpose, tick, absorption, before, blocked, damage=3.):
        attacks.append(dict(purpose=purpose, tick=tick, patient=new(), original_attacker=attacker, post_armor=damage,
                            absorption_before=absorption, absorption_after=max(0., absorption - damage),
                            actual_hp_loss=max(0., damage - absorption - blocked), ward_before=before, ward_after=before - blocked,
                            extra_blocked=blocked))
    for j, (absorption, before, blocked) in enumerate(((4., 8., 0.), (1., 8., 2.), (0., 6., 3.), (0., 3., 3.))):
        hit("conserved_native_absorption_and_ward", 72_001 + 21 * j, absorption, before, blocked)
    hit("exhausted_original_payment", 72_100, 0., 0., 0.)
    for j, purpose in enumerate(("wrong_native_roster", "observed_disabled", "restored_option_without_new_payment",
                                 "observed_companion_profile_replacement", "restored_same_id_without_new_payment")):
        hit(purpose, 73_001 + 1000 * (j >= 3), 0., 8., 0.)
    ward = dict(actual_paid_casts=ward_paid, native_attacks=attacks, aggregate_extra_hp_blocked=8.,
                original_absorption_preserved=True, exhausted_no_refresh=True, friendly_denied=True, zero_denied=True,
                wrong_roster_denied=True, disabled_no_bank=True, observed_invalid_identity_cannot_revive=True)
    fragment_ids = [new(), new()]
    row = dict(schema=1, status="pass", test="huntersgates:npc_divine_earned_journey", fresh_world_run=run, hunter=hunter, family="divine_energy",
               world_seed=42, final_game_time=80_000, authority_or_divine_state_seeded=False, controlled_earlier_transcendent_mastery=True,
               controlled_ordinary_party_endowment=True, controlled_survival_and_navigation=True, controlled_initial_entrant_health=True,
               invalid_native_attempt_cannot_revive=True, direct_forged_hp_report_denied=True, actual_original_files_reopened=True,
               old_terminal_replay_denied=True, native_clock_jumps=0, manual_recovery_cycles=0, native_elapsed_ticks=80_000,
               encounters=encounters, paid_trial_pairs=pairs, ward=ward, authority_fragment_ids=fragment_ids,
               actual_native_recovery=[dict(leg=i, native_ticks=5, cycle_before=1, cycle_after=1,
                   original_injury_days={p: 0 for p in [hunter, *patients[:7]]}) for i in range(5)])
    authority = dict(partial_fragment=fragment_ids[0], partial_attuned_at=1000, partial_certified_at=10_500,
                     complete_fragment=fragment_ids[1], complete_attuned_at=21_000, complete_certified_at=41_000)
    def receipt(index, template, admit):
        enc = encounters[index]; session = new()
        admission = dict(hunter=hunter, body=enc["body"], cast_session=session, player=player, party=new(), gate=enc["gate"], instance=enc["instance"],
                         dimension="sololeveling:dungeon_dimension_s", template=template, dungeon=enc["dungeon"], room=verifier.TEMPLATES[template][1],
                         boss_type=verifier.TEMPLATES[template][2], encounter=enc["encounter"], marker=enc["marker"], boss=enc["boss"], admitted_at=admit,
                         catalogue_fingerprint="a" * 64, power_policy_revision=2, evolution_revision=3)
        def paid(p): return dict(identity=p["id"], body=p["body"], session=session, ability=p["ability"], catalogue_fingerprint="a" * 64,
                                 policy_revision=2, paid_at=p["tick"], paid_fatigue=p["paid"])
        damage = [dict(cast=paid(p), target=enc["boss"], tick=p["tick"], health_before=h["health_after"] + 10,
                       health_after=h["health_after"], altar_window_ticks=100) for p, h in zip(enc["paid_casts"][1:4], enc["positive_beam_observations"])]
        support = dict(cast=paid(enc["paid_casts"][-1]), kind="HEAL", recipient=player, aggressor=enc["boss"], native_event=new(),
                       tick=admit + 41, available=3., contributed=2.)
        return dict(admission=admission, damage=damage, support=support, death_tick=admit + 100, drops_tick=admit + 100)
    terminal = dict(schema=1, route_version=1, family="divine_energy", hunter=hunter, world_seed=42, authority=authority,
                    qualification=receipt(2, "ABSOLUTE_BEING", 50_000), ascension=receipt(4, "RULERS_VIGIL", 70_000))
    def native_uuid(value): return struct.unpack(">4i", uuid.UUID(value).bytes)
    native = dict(hunterId=native_uuid(hunter), combatSkillsUsed=100, trainingSessions=0, raidsCompleted=5,
                  huntersgates_divine_evolution=terminal, huntersgates_powers=dict(hunter_id=hunter, family="divine_energy", portfolio=dict(families=dict(
                  divine_energy=dict(completed=["authority_divine_energy_" + s + "_" + k for s in ("partial", "complete") for k in ("control", "balance")], evidence={})))))
    powers = dict(schema=1, grants=[dict(holder="NATIVE_HUNTER:" + hunter, family="divine_energy", **{
        stage: dict(fragment=native_uuid(fragment_ids[i]), attuned_at=authority[stage + "_attuned_at"], certified_at=authority[stage + "_certified_at"])
        for i, stage in enumerate(("partial", "complete"))})], fragments=[dict(identity=native_uuid(fragment_ids[i]),
            holder="NATIVE_HUNTER:" + hunter, family="divine_energy", custody="CONSUMED", instance=native_uuid(encounters[i]["instance"]),
            encounter=encounters[i]["encounter"], marker=encounters[i]["marker"], tick=(200 if i == 0 else 20_100)) for i in range(2)])
    types = {}
    def type_map(value, schema, path=()):
        if isinstance(schema, dict):
            types[path] = 10
            for k, child in schema.items(): type_map(value[k], child, (*path, k))
        elif isinstance(schema, list):
            types[path] = 9
            for i, child in enumerate(value): type_map(child, schema[0], (*path, str(i)))
        else: types[path] = 8 if isinstance(schema, str) else schema
    type_map(terminal, verifier.TERMINAL, ("data", "hunters", "0", verifier.KEY))
    types.update({("data", "hunters", "0", "hunterId"): 11, ("data", "hunters", "0", "combatSkillsUsed"): 4})
    power_types = {("data", "authorities", "grants", "0", stage, key): kind
                   for stage in ("partial", "complete") for key, kind in (("fragment", 11), ("attuned_at", 4), ("certified_at", 4))}
    power_types[("data", "revision")] = 4
    final = deepcopy(native); final["combatSkillsUsed"] += 3
    originals = {"hunter_society.dat": ({"data": {"hunters": [native]}}, types),
                 "final-hunter_society.dat": ({"data": {"hunters": [final]}}, types),
                 "huntersgates_world_powers.dat": ({"data": {"authorities": powers, "revision": 2}}, power_types.copy()),
                 "final-world-powers.dat": ({"data": {"authorities": deepcopy(powers), "revision": 2}}, power_types.copy()),
                 "level.dat": ({"Data": {"WorldGenSettings": {"seed": 42}}}, {("Data", "WorldGenSettings", "seed"): 4})}
    return row, originals


def ground_fixture(body, coarse, *, height=None, block="minecraft:stone", shape=None):
    """Synthetic original-owner floor result for independent corruption controls, never runtime evidence."""
    cell = [math.floor(n) for n in coarse]; below = [cell[0], cell[1] - 1, cell[2]]
    height = coarse[1] if height is None else height
    if shape is None: shape = [[*below, below[0] + 1, height, below[2] + 1]]
    return dict(owner="net.minecraft.world.entity.ai.navigation.PathNavigation.getGroundY",
                floor_owner="net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getFloorLevel", body=body,
                navigation_class="net.minecraft.world.entity.ai.navigation.GroundPathNavigation", coarse_node=list(coarse),
                cell=cell, below=below, block=block, block_state="Block{" + block + "}",
                below_air=block in ("minecraft:air", "minecraft:cave_air", "minecraft:void_air"), collision_shape=deepcopy(shape),
                shape_context="BlockState.getCollisionShape(BlockGetter,BlockPos)", returned_y=height,
                target=[coarse[0], height, coarse[2]], read_only=True)


def motion_fixture(player, body, start, end, coarse=None, physical=None):
    """Reader-only data; this does not execute the native collision owner."""
    coarse = list(end if coarse is None else coarse); physical = list(coarse if physical is None else physical)
    def observed(identity):
        x, y, z = start
        ex, ey, ez = end
        floor = math.floor(ey) if ey % 1 else int(ey) - 1
        support = dict(owner="net.minecraft.world.level.CollisionGetter.findSupportingBlock", entity=identity,
                       context="net.minecraft.world.phys.shapes.CollisionContext.of(entity)",
                       probe=[ex - .3, ey - 1.0e-6, ez - .3, ex + .3, ey, ez + .3], present=True,
                       block_position=[math.floor(ex), floor, math.floor(ez)], block="minecraft:stone", block_state="Block{minecraft:stone}",
                       collision_shape=[[math.floor(ex), floor, math.floor(ez), math.floor(ex) + 1, ey, math.floor(ez) + 1]], intersects_probe=True)
        return dict(id=identity, before=list(start), box=[x - .3, y, z - .3, x + .3, y + 1.8, z + .3],
                    request=[physical[0] - start[0], 0 if physical[1] > start[1] + 1.0e-7 else physical[1] - start[1], physical[2] - start[2]],
                    request_basis="horizontal_original_step" if physical[1] > start[1] + 1.0e-7 else "native_ground_target",
                    on_ground=True, max_up_step=.6,
                    calculated=True, allowed=[end[i] - start[i] for i in range(3)], resolved=list(end),
                    coarse_vertical_delta=coarse[1] - start[1], physical_vertical_delta=physical[1] - start[1],
                    additional_step_height=end[1] - physical[1], support=support,
                    raw_block_shapes=[], raw_entity_shapes=[], resolved_block_shapes=[], resolved_entity_shapes=[],
                    sweep_block_shapes=[], sweep_entity_shapes=[], raw_no_collision=True, resolved_no_collision=True,
                    raw_block_clear=True, raw_entity_clear=True, resolved_block_clear=True, resolved_entity_clear=True, read_only=True)
    return dict(owner="net.minecraft.world.entity.Entity.collide", coarse_node=coarse, ground=ground_fixture(body, coarse, height=physical[1]),
                player=observed(player), body=observed(body),
                same_horizontal_node=True, same_resolved_feet=True, within_original_step=True, original_sturdy_floor=True,
                original_supported=True, movement_scope="controlled_placement_after_native_collision", refusal="none")


def readiness_fixture(target, tick, *, ticking=True):
    return dict(tick=tick, chunk=[math.floor(target[axis]) // 16 for axis in (0, 2)], block_loaded=True, forced=True,
                entities_loaded=ticking, position_ticking=ticking)


def candidate_fixture(step):
    return dict(tick=step["tick"], path=step["path"], cursor=step["node"], selected=step["node"],
                candidates=[dict(node=step["node"], coarse_node=list(step["coarse_node"]), player=list(step["from"]),
                                 body=list(step["motion"]["body"]["before"]), reason="none")])


def entry_fixture():
    counter = iter(range(20_000, 30_000))
    def new(): return str(uuid.UUID(int=next(counter)))
    run = new()
    def identities(): return {key: new() for key in ("hunter", "body", "gate", "instance", "boss")}
    def paid(row, tick, revision):
        return dict(id=new(), ability="divine_energy_1", tick=tick, body=row["body"], holder="NATIVE_HUNTER:" + row["hunter"],
                    paid=7, kind="MANAGED_FATIGUE", policy_revision=revision)
    def transit(row, tick):
        player = new()
        def step(time, start, end, node):
            value = dict(tick=time, **{"from": start, "to": end}, floor="minecraft:stone", feet="minecraft:air", head="minecraft:air",
                        native_path_selected=True, native_collision_clear=True, native_sturdy_floor=True, native_supported=True, path=0, node=node,
                        coarse_node=list(end), motion=motion_fixture(player, row["body"], start, end), node_readiness=readiness_fixture(end, time),
                        retained_route_chunks=dict(target=readiness_fixture([8.5, 97, 2.5], time)), ticket_count=4)
            value["candidate_search"] = candidate_fixture(value)
            return value
        return dict(schema=13, instance=row["instance"], player=player, body=row["body"], rooms=[
            dict(room="slrdungeons:the_absolute_being_entrance", structure="slrdungeons:test_entrance", bounds=[0, 96, 0, 3, 101, 4]),
            dict(room="slrdungeons:the_absolute_being_lair", structure="slrdungeons:test_lair", bounds=[8, 96, 0, 11, 101, 4])],
            connections=[[3, 97, 1, 8, 99, 3]], native_path_steps=3,
            connection_cells=54, connection_only_cells=36, reachable_connection_only=True, native_connection_only_proved=True,
            paths=[dict(path=0, tick=tick, player=[2.5, 97, 2.5], body=[2.5, 97, 2.5], target=[8.5, 97, 2.5],
                        native_target=[8, 97, 2], native_next_node=0, can_reach=True,
                        chunk_readiness=dict(**readiness_fixture([8.5, 97, 2.5], tick, ticking=False),
                                             prefetch=dict(status="no_later_chunk"), ticket_count=4),
                        nodes=[[2.5, 97, 2.5], [4.5, 97, 2.5], [6.5, 97, 2.5], [8.5, 97, 2.5]])],
            steps=[step(tick, [2.5, 97, 2.5], [4.5, 97, 2.5], 1), step(tick + 2, [4.5, 97, 2.5], [6.5, 97, 2.5], 2),
                   step(tick + 3, [6.5, 97, 2.5], [8.5, 97, 2.5], 3)],
            corridor_checks=[dict(entered_tick=tick, checked_tick=tick + 1, position=[4.5, 97, 2.5],
                                  player=[4.5, 97, 2.5], body=[4.5, 97, 2.5], same_attempt=True, connection_only=True)])
    primary = dict(schema=1, test="huntersgates:npc_divine_native_entry", status="pass", fresh_world_run=run,
                   scope="native_entry_paid_invalidity_and_abandon_only", controlled_prior_authority=True,
                   earned_divine_certificate=False, native_closed_window_refused=True, unrelated_candidate_harmless=True,
                   observed_bound_marker_invalidity_retired=True, actual_native_disconnect_abandoned=True,
                   own_ore_receipt="a" * 64, native_elapsed_ticks=300, **identities())
    primary["paid_casts"] = [paid(primary, 100, 2), paid(primary, 200, 3)]
    primary["native_transit"] = transit(primary, 50)
    prior = {primary["instance"]: primary["own_ore_receipt"]}; controls = {}
    for i, control in enumerate(verifier.ENTRY_CONTROLS):
        row = dict(schema=1, test="huntersgates:npc_divine_scope_" + control, status="pass", fresh_world_run=run,
                   scope="native_entry_scoped_owner_and_abandon_only", control=control, controlled_prior_authority=True,
                   earned_divine_certificate=False, actual_native_disconnect_abandoned=True, native_closed_window_refused=True,
                   actual_first_paid_hit_observed=True, scope_outcome_observed=True, prior_ore_receipts_unchanged=True,
                   prior_ore_receipts=prior.copy(), own_ore_receipt=hex(i + 11)[2:] * 64, native_elapsed_ticks=300,
                   admission_revision=10 + 10 * i, **identities())
        row["paid_casts"] = [paid(row, 1000 + i * 1000, row["admission_revision"])]
        row["native_transit"] = transit(row, 950 + i * 1000)
        if control == "gate":
            row.update(original_gate_removal="DISCARDED", same_id_new_object=True, original_party_fields_unchanged=True,
                       captured_gate_not_rebound=True, actual_gate_leave_retired=True)
        else:
            row.update(revision_before=row["admission_revision"], revision_after=row["admission_revision"] + 2,
                       change_tick=1100 + i * 1000, scope_survived=control == "unrelated", actual_second_paid_hit_observed=True,
                       current_actor_eligibility_preserved=True, settings_restored=True, own_family_restored=True)
            row["paid_casts"].append(paid(row, 1200 + i * 1000, row["revision_after"]))
            if control == "unrelated": row.update(unrelated_hunter=new(), unrelated_body=new(), actual_original_acquired_family="lightning",
                                                   original_enrollment_producer="NativePowerStorage.ensure")
        prior[row["instance"]] = row["own_ore_receipt"]; controls[control] = row
    for row in [primary, *controls.values()]: row["native_entry_combat"] = hall_fixture(row)
    return primary, controls


class DivineEntryScopeRejections(unittest.TestCase):
    def setUp(self): self.primary, self.controls = entry_fixture()
    def reject(self, change):
        change(self.controls)
        with self.assertRaises((ValueError, KeyError, TypeError)): verifier.verify_entry_controls(self.primary, self.controls)
    def test_all_five_synthetic_reader_components_are_required(self):
        result = verifier.verify_entry_controls(self.primary, self.controls)
        self.assertEqual(5, result["sequential_native_components"]); self.assertEqual(9, result["distinct_paid_casts"])
    def test_missing_independent_gate_control(self): self.reject(lambda rows: rows.pop("gate"))
    def test_reuses_already_retired_marker_attempt(self):
        self.reject(lambda rows: rows["settings"].update(body=self.primary["body"]))
    def test_reuses_actual_paid_invocation(self):
        self.reject(lambda rows: rows["holder"]["paid_casts"][0].update(id=self.primary["paid_casts"][0]["id"]))
    def test_count_only_ore_snapshot_cannot_replace_exact_prior_receipts(self):
        self.reject(lambda rows: rows["holder"].update(prior_ore_receipts={key: "0" * 64 for key in rows["holder"]["prior_ore_receipts"]}))
    def test_omitted_real_policy_edit(self): self.reject(lambda rows: rows["settings"].update(revision_after=rows["settings"]["revision_before"]))
    def test_wrong_scope_survives_holder_restoration(self): self.reject(lambda rows: rows["holder"].update(scope_survived=True))
    def test_legitimate_unload_is_not_discarded_gate_replacement(self): self.reject(lambda rows: rows["gate"].update(original_gate_removal="UNLOADED_TO_CHUNK"))
    def test_unrelated_enrollment_cannot_use_measured_hunter(self):
        self.reject(lambda rows: rows["unrelated"].update(unrelated_hunter=rows["unrelated"]["hunter"]))
    def test_positive_control_requires_actual_later_paid_hit(self):
        self.reject(lambda rows: rows["unrelated"].update(actual_second_paid_hit_observed=False))
    def test_corridor_evidence_is_required(self): self.reject(lambda rows: rows["unrelated"].pop("native_transit"))
    def test_other_instances_geometry_is_rejected(self):
        self.reject(lambda rows: rows["holder"]["native_transit"].update(instance=self.primary["instance"]))
    def test_enclosing_hull_cannot_replace_an_actual_connection(self):
        self.reject(lambda rows: rows["settings"]["native_transit"].update(connections=[[3, 97, 0, 8, 99, 0]]))
    def test_solid_bedrock_is_not_a_walkable_path(self):
        self.reject(lambda rows: rows["unrelated"]["native_transit"]["steps"][0].update(feet="minecraft:bedrock"))
    def test_corridor_check_needs_a_later_native_tick(self):
        self.reject(lambda rows: rows["gate"]["native_transit"]["corridor_checks"][0].update(checked_tick=3950))
    def test_restored_attempt_is_not_the_captured_attempt(self):
        self.reject(lambda rows: rows["holder"]["native_transit"]["corridor_checks"][0].update(same_attempt=False))
    def test_native_floor_observation_cannot_be_dropped(self):
        self.reject(lambda rows: rows["settings"]["native_transit"]["steps"][1].update(native_sturdy_floor=False))
    def test_a_point_outside_the_connection_does_not_prove_its_lifetime(self):
        self.reject(lambda rows: rows["unrelated"]["native_transit"]["corridor_checks"][0].update(player=[2.5, 97, 2.5]))
    def test_valid_endpoints_cannot_hide_a_diagonal_exterior_shortcut(self):
        def change(rows):
            transit = rows["holder"]["native_transit"]
            transit["steps"][0].update(**{"from": [3.5, 97, 4.9], "to": [4.5, 97, 3.8]})
            transit["steps"][1]["from"] = [4.5, 97, 3.8]
            transit["corridor_checks"][0].update(position=[4.5, 97, 3.8], player=[4.5, 97, 3.8], body=[4.5, 97, 3.8])
            observed = transit["paths"][0]
            observed.update(player=[3.5, 97, 4.9], body=[3.5, 97, 4.9])
            observed["nodes"][0] = [3.5, 97, 4.9]; observed["nodes"][1] = [4.5, 97, 3.8]
            for step in transit["steps"][:2]:
                step["coarse_node"] = list(step["to"])
                step["motion"] = motion_fixture(transit["player"], transit["body"], step["from"], step["to"])
        change(self.controls)
        with self.assertRaisesRegex(ValueError, "crossed shell or space outside"):
            verifier.verify_entry_controls(self.primary, self.controls)

    def test_actual_path_observations_cannot_be_omitted(self):
        self.reject(lambda rows: rows["holder"]["native_transit"].pop("paths"))
    def test_consumed_native_path_node_cannot_be_replayed(self):
        self.reject(lambda rows: rows["unrelated"]["native_transit"]["steps"][1].update(node=1))
    def test_movement_cannot_name_another_observed_node(self):
        self.reject(lambda rows: rows["settings"]["native_transit"]["paths"][0]["nodes"].__setitem__(2, [6.0, 97, 2.5]))
    def test_original_native_cursor_cannot_be_rewound(self):
        self.reject(lambda rows: rows["gate"]["native_transit"]["paths"][0].update(native_next_node=2))
    def test_future_path_observation_cannot_authorize_earlier_movement(self):
        self.reject(lambda rows: rows["unrelated"]["native_transit"]["paths"][0].update(tick=951))
    def test_a_fresh_original_path_may_restart_its_own_index(self):
        row = deepcopy(self.primary); transit = row["native_transit"]; original = transit["paths"][0]
        later = deepcopy(original); later.update(path=1, tick=original["tick"] + 1,
                player=[4.5, 97, 2.5], body=[4.5, 97, 2.5], nodes=[[6.5, 97, 2.5], [8.5, 97, 2.5]])
        later["chunk_readiness"]["tick"] = later["tick"]
        transit["paths"].append(later)
        transit["steps"][1].update(path=1, node=0); transit["steps"][2].update(path=1, node=1)
        for step in transit["steps"][1:]: step["candidate_search"] = candidate_fixture(step)
        verifier.verify_transit(row)

    def test_overlapping_native_connections_are_reported_without_an_exterior_claim(self):
        row = deepcopy(self.primary); transit = row["native_transit"]
        transit["rooms"][0]["bounds"][3] = 7
        transit.update(connection_only_cells=0, reachable_connection_only=False, native_connection_only_proved=False)
        transit["corridor_checks"][0]["connection_only"] = False
        result = verifier.verify_transit(row)
        self.assertEqual(54, result["connection_cells"])
        self.assertEqual(0, result["connection_only_cells"])
        self.assertFalse(result["native_connection_only_proved"])
        self.assertEqual(1, result["native_connection_checks"])

    def test_overlap_cannot_be_relabeled_as_an_exterior_native_witness(self):
        row = deepcopy(self.primary); transit = row["native_transit"]
        transit["rooms"][0]["bounds"][3] = 7
        transit["connection_only_cells"] = 0
        with self.assertRaisesRegex(ValueError, "mislabeled as connection-only"):
            verifier.verify_transit(row)

    def test_claimed_overlap_count_must_match_independent_native_bounds(self):
        self.reject(lambda rows: rows["gate"]["native_transit"].update(connection_only_cells=0))

    def test_connection_cell_volume_is_bounded_before_iteration(self):
        row = deepcopy(self.primary); row["native_transit"]["connections"] = [[-30_000_000] * 3 + [30_000_000] * 3]
        with self.assertRaisesRegex(ValueError, "exceeded its cell bound"):
            verifier.verify_transit(row)

    def stepped_fixture(self):
        row = deepcopy(self.primary); transit = row["native_transit"]; step = transit["steps"][0]
        step["to"] = [4.5, 97.4375, 2.5]; step["feet"] = "minecraft:amethyst_cluster"
        step["motion"] = motion_fixture(transit["player"], transit["body"], step["from"], step["to"], step["coarse_node"])
        surface = [4.1875, 97., 2.1875, 4.8125, 97.4375, 2.8125]
        for key in ("player", "body"):
            step["motion"][key].update(raw_block_shapes=[surface.copy()], sweep_block_shapes=[surface.copy()],
                                       raw_no_collision=False, raw_block_clear=False)
            step["motion"][key]["support"].update(block="minecraft:amethyst_cluster", block_state="Block{minecraft:amethyst_cluster}[facing=up,waterlogged=false]",
                                                   collision_shape=[surface.copy()])
        following = transit["steps"][1]; following["from"] = list(step["to"])
        following["motion"] = motion_fixture(transit["player"], transit["body"], following["from"], following["to"])
        for updated in (step, following): updated["candidate_search"] = candidate_fixture(updated)
        transit["corridor_checks"][0].update(position=list(step["to"]), player=list(step["to"]), body=list(step["to"]))
        return row

    def test_native_step_can_resolve_partial_block_without_relabeling_coarse_node(self):
        row = self.stepped_fixture()
        result = verifier.verify_transit(row)
        self.assertEqual(97, row["native_transit"]["steps"][0]["coarse_node"][1])
        self.assertEqual(97.4375, row["native_transit"]["steps"][0]["to"][1])
        self.assertEqual(3, result["measured_collide_steps"])

    def test_manually_padded_feet_cannot_replace_native_displacement(self):
        row = self.stepped_fixture(); row["native_transit"]["steps"][0]["motion"]["player"]["allowed"][1] = 0
        with self.assertRaisesRegex(ValueError, "requested/resolved displacement"):
            verifier.verify_transit(row)

    def test_step_must_fit_both_actual_native_step_limits(self):
        row = self.stepped_fixture(); row["native_transit"]["steps"][0]["motion"]["body"]["max_up_step"] = .25
        with self.assertRaisesRegex(ValueError, "actual step limit"):
            verifier.verify_transit(row)

    def test_step_requires_actual_ground_or_a_real_clipped_downward_request(self):
        row = self.stepped_fixture(); row["native_transit"]["steps"][0]["motion"]["player"]["on_ground"] = False
        with self.assertRaisesRegex(ValueError, "grounded or actual clipped-downward"):
            verifier.verify_transit(row)

    def test_step_requires_an_observed_original_collision_surface(self):
        row = self.stepped_fixture(); row["native_transit"]["steps"][0]["motion"]["player"]["sweep_block_shapes"] = []
        with self.assertRaisesRegex(ValueError, "collision-shape surface"):
            verifier.verify_transit(row)

    def test_bodies_cannot_have_different_native_resolved_feet(self):
        row = self.stepped_fixture(); row["native_transit"]["steps"][0]["motion"]["body"]["resolved"][1] = 97.
        with self.assertRaisesRegex(ValueError, "requested/resolved displacement"):
            verifier.verify_transit(row)

    def test_final_native_collision_refusal_cannot_be_silently_ignored(self):
        row = self.stepped_fixture(); row["native_transit"]["steps"][0]["motion"]["body"]["resolved_no_collision"] = False
        with self.assertRaisesRegex(ValueError, "still collides"):
            verifier.verify_transit(row)

    def thin_support_fixture(self):
        row = deepcopy(self.primary); transit = row["native_transit"]; previous = [2.5, 97, 2.5]
        for index, step in enumerate(transit["steps"]):
            endpoint = [4.5 + index * 2, 98, 2.5]
            step.update({"from": previous, "to": endpoint, "coarse_node": list(endpoint)})
            step["motion"] = motion_fixture(transit["player"], transit["body"], previous, endpoint)
            step["candidate_search"] = candidate_fixture(step)
            previous = list(endpoint)
        transit["paths"][0].update(nodes=[[2.5, 97, 2.5]] + [list(s["to"]) for s in transit["steps"]],
                                    target=list(previous), native_target=[8, 98, 2])
        step = transit["steps"][0]; step.update(floor="minecraft:iron_bars", native_sturdy_floor=False)
        step["motion"]["original_sturdy_floor"] = False
        shape = [4.4375, 97, 2.4375, 4.5625, 98, 2.5625]
        for key in ("player", "body"):
            step["motion"][key].update(on_ground=True, max_up_step=1.0)
            step["motion"][key]["sweep_block_shapes"] = [shape.copy()]
            step["motion"][key]["support"].update(block="minecraft:iron_bars",
                    block_state="Block{minecraft:iron_bars}[east=false,north=false,south=false,waterlogged=false,west=false]",
                    collision_shape=[shape.copy()])
        transit["corridor_checks"][0].update(position=list(step["to"]), player=list(step["to"]), body=list(step["to"]))
        return row

    def test_thin_original_support_can_hold_both_bodies_without_a_full_face(self):
        row = self.thin_support_fixture()
        result = verifier.verify_transit(row)
        self.assertFalse(row["native_transit"]["steps"][0]["native_sturdy_floor"])
        self.assertEqual(3, result["measured_collide_steps"])

    def test_candidate_support_must_exist_for_each_original_body(self):
        row = self.thin_support_fixture(); support = row["native_transit"]["steps"][0]["motion"]["body"]["support"]
        for key in ("block_position", "block", "block_state", "collision_shape"): support.pop(key)
        support.update(present=False, intersects_probe=False)
        with self.assertRaisesRegex(ValueError, "found no actual support"): verifier.verify_transit(row)

    def test_a_support_shape_below_the_actual_feet_cannot_authorize_floating(self):
        row = self.thin_support_fixture(); row["native_transit"]["steps"][0]["motion"]["body"]["support"]["collision_shape"][0][4] = 97.5
        with self.assertRaisesRegex(ValueError, "does not intersect the exact feet slab"): verifier.verify_transit(row)

    def test_candidate_support_query_uses_the_precise_original_slab(self):
        row = self.thin_support_fixture(); row["native_transit"]["steps"][0]["motion"]["player"]["support"]["probe"][1] -= .01
        with self.assertRaisesRegex(ValueError, "not the original slab"): verifier.verify_transit(row)

    def test_support_cannot_substitute_another_body_context(self):
        row = self.thin_support_fixture(); row["native_transit"]["steps"][0]["motion"]["body"]["support"]["entity"] = row["native_transit"]["player"]
        with self.assertRaisesRegex(ValueError, "found no actual support"): verifier.verify_transit(row)

    def test_air_is_not_a_supporting_native_block(self):
        row = self.thin_support_fixture(); row["native_transit"]["steps"][0]["motion"]["player"]["support"].update(block="minecraft:air", block_state="Block{minecraft:air}")
        with self.assertRaisesRegex(ValueError, "actual original support block"): verifier.verify_transit(row)

    def test_sturdy_label_cannot_replace_the_actual_support_query(self):
        row = deepcopy(self.primary); row["native_transit"]["steps"][0]["motion"]["player"]["support"]["intersects_probe"] = False
        with self.assertRaisesRegex(ValueError, "support shape does not intersect"): verifier.verify_transit(row)

    def test_coarse_native_elevation_is_distinct_from_the_extra_collision_step(self):
        row = self.thin_support_fixture(); body = row["native_transit"]["steps"][0]["motion"]["body"]
        self.assertEqual(1, body["coarse_vertical_delta"]); self.assertEqual(0, body["additional_step_height"])
        self.assertEqual(body["max_up_step"], body["coarse_vertical_delta"])
        self.assertEqual(0, body["request"][1])  # original horizontal step, no supplied upward input
        verifier.verify_transit(row)

    def test_coarse_elevation_cannot_be_mislabeled_as_automatic_step_up(self):
        row = self.thin_support_fixture(); row["native_transit"]["steps"][0]["motion"]["body"]["additional_step_height"] = 1
        with self.assertRaisesRegex(ValueError, "confused with an extra native collision step"): verifier.verify_transit(row)

    def test_disclosed_collision_placement_cannot_claim_a_native_jump(self):
        row = self.thin_support_fixture(); row["native_transit"]["steps"][0]["motion"]["movement_scope"] = "native_jump"
        with self.assertRaisesRegex(ValueError, "accepted original collision calculation"): verifier.verify_transit(row)

    def later_supported_node_fixture(self, refusals=1):
        # Reader-only control: a downward coarse request clips on the current bar,
        # leaving an unsupported higher endpoint. A later captured node has support.
        row = self.thin_support_fixture(); transit = row["native_transit"]; step = transit["steps"][1]
        coarse = [5.5, 97, 2.5]
        transit["paths"][0]["nodes"][2:2] = [coarse.copy() for _ in range(refusals)]
        step["node"] = 2 + refusals; step["candidate_search"] = candidate_fixture(step)
        rejected = []
        for index in range(2, 2 + refusals):
            observed = motion_fixture(transit["player"], transit["body"], step["from"], [5.5, 98, 2.5], coarse)
            observed.update(within_original_step=True, original_supported=False, refusal="original_support_absent")
            for key in ("player", "body"):
                support = observed[key]["support"]
                for field in ("block_position", "block", "block_state", "collision_shape"): support.pop(field)
                support.update(present=False, intersects_probe=False)
                observed[key]["sweep_block_shapes"] = [[4.4375, 97, 2.4375, 4.5625, 98, 2.5625]]
            rejected.append(dict(node=index, coarse_node=coarse.copy(), player=list(step["from"]), body=list(step["from"]),
                                 reason=observed["refusal"], motion=observed, node_readiness=readiness_fixture(coarse, step["tick"])))
        step["candidate_search"]["cursor"] = 2
        step["candidate_search"]["candidates"] = rejected + step["candidate_search"]["candidates"]
        transit["steps"][2]["node"] = 3 + refusals
        transit["steps"][2]["candidate_search"] = candidate_fixture(transit["steps"][2])
        return row

    def test_later_actual_node_retains_the_refused_downward_native_calculation(self):
        row = self.later_supported_node_fixture(); result = verifier.verify_transit(row)
        search = row["native_transit"]["steps"][1]["candidate_search"]
        self.assertEqual([2, 3], [candidate["node"] for candidate in search["candidates"]])
        self.assertEqual("original_support_absent", search["candidates"][0]["reason"])
        self.assertEqual(3, result["measured_collide_steps"])

    def test_four_consecutive_candidates_remain_inside_the_existing_movement_bound(self):
        row = self.later_supported_node_fixture(3)
        self.assertEqual(4, len(row["native_transit"]["steps"][1]["candidate_search"]["candidates"]))
        verifier.verify_transit(row)

    def test_a_fifth_candidate_is_rejected_even_with_a_valid_final_position(self):
        with self.assertRaises(ValueError): verifier.verify_transit(self.later_supported_node_fixture(4))

    def test_skipped_native_candidate_refusal_cannot_be_omitted(self):
        row = self.later_supported_node_fixture(); row["native_transit"]["steps"][1]["candidate_search"]["candidates"].pop(0)
        with self.assertRaisesRegex(ValueError, "omitted a refusal"): verifier.verify_transit(row)

    def test_skipped_reason_must_match_the_actual_native_collision_result(self):
        row = self.later_supported_node_fixture()
        row["native_transit"]["steps"][1]["candidate_search"]["candidates"][0]["reason"] = "native_feet_exceed_original_step"
        with self.assertRaisesRegex(ValueError, "changed the actual collision refusal"): verifier.verify_transit(row)

    def test_candidate_cursor_cannot_hide_unconsumed_native_nodes(self):
        row = self.later_supported_node_fixture(); search = row["native_transit"]["steps"][1]["candidate_search"]
        search["cursor"] = 3; search["candidates"].pop(0)
        with self.assertRaisesRegex(ValueError, "advanced past unconsumed original nodes"): verifier.verify_transit(row)

    def test_candidate_search_cannot_replace_a_coarse_node_with_an_intermediate_coordinate(self):
        row = self.later_supported_node_fixture()
        row["native_transit"]["steps"][1]["candidate_search"]["candidates"][0]["coarse_node"][0] += .25
        with self.assertRaisesRegex(ValueError, "substituted or reordered"): verifier.verify_transit(row)

    def test_rejected_candidate_cannot_use_another_original_body(self):
        row = self.later_supported_node_fixture(); transit = row["native_transit"]
        transit["steps"][1]["candidate_search"]["candidates"][0]["motion"]["body"]["id"] = transit["player"]
        with self.assertRaisesRegex(ValueError, "changed an original body"): verifier.verify_transit(row)

    def test_rejected_candidate_cannot_borrow_earlier_chunk_readiness(self):
        row = self.later_supported_node_fixture()
        row["native_transit"]["steps"][1]["candidate_search"]["candidates"][0]["node_readiness"]["tick"] -= 1
        with self.assertRaisesRegex(ValueError, "another position or tick"): verifier.verify_transit(row)

    def test_a_successful_candidate_cannot_be_silently_skipped(self):
        row = self.later_supported_node_fixture(); transit = row["native_transit"]; step = transit["steps"][1]
        candidate = step["candidate_search"]["candidates"][0]
        candidate["motion"] = motion_fixture(transit["player"], transit["body"], step["from"], candidate["coarse_node"])
        candidate["reason"] = "none"
        with self.assertRaisesRegex(ValueError, "successful candidate was silently skipped"): verifier.verify_transit(row)

    def test_a_bounded_original_candidate_cannot_claim_to_be_outside_the_leg(self):
        row = self.later_supported_node_fixture(); candidate = row["native_transit"]["steps"][1]["candidate_search"]["candidates"][0]
        candidate.pop("motion"); candidate.pop("node_readiness"); candidate["reason"] = "native_path_outside_original_leg"
        with self.assertRaisesRegex(ValueError, "falsely rejected a bounded original leg"): verifier.verify_transit(row)

    def adjacent_support_fixture(self):
        row = deepcopy(self.primary); transit = row["native_transit"]; first, second = transit["steps"][:2]
        first["to"] = [4.95, 97, 2.5]; first["coarse_node"] = list(first["to"])
        first.update(floor="minecraft:air", native_sturdy_floor=False)
        first["motion"] = motion_fixture(transit["player"], transit["body"], first["from"], first["to"])
        first["motion"]["original_sturdy_floor"] = False
        for key in ("player", "body"):
            first["motion"][key]["support"].update(block_position=[5, 96, 2], collision_shape=[[5, 96, 2, 6, 97, 3]])
        second["from"] = list(first["to"])
        second["motion"] = motion_fixture(transit["player"], transit["body"], second["from"], second["to"])
        for step in (first, second): step["candidate_search"] = candidate_fixture(step)
        transit["paths"][0]["nodes"][1] = list(first["to"])
        transit["corridor_checks"][0].update(position=list(first["to"]), player=list(first["to"]), body=list(first["to"]))
        return row

    def test_actual_adjacent_support_can_intersect_the_body_while_the_center_floor_is_air(self):
        row = self.adjacent_support_fixture()
        self.assertEqual("minecraft:air", row["native_transit"]["steps"][0]["floor"])
        verifier.verify_transit(row)

    def test_neighbor_support_outside_the_actual_body_slab_cannot_authorize_floating(self):
        row = self.adjacent_support_fixture()
        row["native_transit"]["steps"][0]["motion"]["body"]["support"]["collision_shape"][0][0] = 5.3
        with self.assertRaisesRegex(ValueError, "does not intersect the exact feet slab"): verifier.verify_transit(row)

    def test_collision_observation_cannot_use_a_different_native_body(self):
        self.reject(lambda rows: rows["settings"]["native_transit"]["steps"][0]["motion"]["body"].update(id=self.primary["body"]))

    def test_native_path_query_can_precede_remote_entity_ticking(self):
        path = self.primary["native_transit"]["paths"][0]
        self.assertTrue(path["chunk_readiness"]["block_loaded"])
        self.assertFalse(path["chunk_readiness"]["entities_loaded"])
        self.assertFalse(path["chunk_readiness"]["position_ticking"])
        verifier.verify_entry_controls(self.primary, self.controls)

    def test_original_block_readiness_is_still_required_before_path_query(self):
        self.reject(lambda rows: rows["holder"]["native_transit"]["paths"][0]["chunk_readiness"].update(block_loaded=False))

    def test_future_path_query_cannot_authorize_a_non_ticking_movement_node(self):
        row = deepcopy(self.primary); row["native_transit"]["steps"][0]["node_readiness"]["position_ticking"] = False
        with self.assertRaisesRegex(ValueError, "actual movement-node readiness"):
            verifier.verify_transit(row)

    def test_movement_chunk_readiness_cannot_name_a_different_native_chunk(self):
        self.reject(lambda rows: rows["gate"]["native_transit"]["steps"][0]["node_readiness"].update(chunk=[1, 0]))

    def prefetch_fixture(self):
        row = deepcopy(self.primary); transit = row["native_transit"]
        transit["rooms"][1]["bounds"][3] = 31
        path = transit["paths"][0]; later = [24.5, 97, 2.5]
        path["chunk_readiness"]["prefetch"] = dict(**readiness_fixture(later, path["tick"], ticking=False),
                                                   status="requested", waypoint=later)
        for step in transit["steps"]:
            step["retained_route_chunks"]["lookahead"] = readiness_fixture(later, step["tick"], ticking=False)
        return row

    def test_bounded_early_prefetch_does_not_invent_future_entity_readiness(self):
        row = self.prefetch_fixture()
        verifier.verify_transit(row)
        self.assertFalse(row["native_transit"]["paths"][0]["chunk_readiness"]["prefetch"]["position_ticking"])

    def test_original_sixteen_ticket_cap_cannot_be_increased_by_prefetch(self):
        row = self.prefetch_fixture(); row["native_transit"]["paths"][0]["chunk_readiness"]["ticket_count"] = 17
        with self.assertRaises(ValueError): verifier.verify_transit(row)

    def test_declined_prefetch_retains_its_actual_unready_chunk(self):
        row = self.prefetch_fixture(); query = row["native_transit"]["paths"][0]["chunk_readiness"]
        query["ticket_count"] = 16
        query["prefetch"].update(status="ticket_bound", block_loaded=False, forced=False)
        for step in row["native_transit"]["steps"]: step["retained_route_chunks"].pop("lookahead")
        verifier.verify_transit(row)

    def test_prefetch_cannot_claim_an_unloaded_chunk_was_requested_successfully(self):
        row = self.prefetch_fixture(); row["native_transit"]["paths"][0]["chunk_readiness"]["prefetch"]["block_loaded"] = False
        with self.assertRaisesRegex(ValueError, "not loaded and retained"):
            verifier.verify_transit(row)

    def test_actual_target_ticket_survives_the_original_per_step_release(self):
        row = deepcopy(self.primary)
        for step in row["native_transit"]["steps"]:
            self.assertTrue(step["retained_route_chunks"]["target"]["forced"])
        verifier.verify_transit(row)

    def test_original_move_cannot_drop_the_planned_target_ticket(self):
        row = deepcopy(self.primary); row["native_transit"]["steps"][0]["retained_route_chunks"]["target"]["forced"] = False
        with self.assertRaisesRegex(ValueError, "not loaded and retained"):
            verifier.verify_transit(row)

    def test_later_route_ticket_cannot_disappear_between_query_and_move(self):
        row = self.prefetch_fixture(); row["native_transit"]["steps"][1]["retained_route_chunks"].pop("lookahead")
        with self.assertRaises(ValueError): verifier.verify_transit(row)

    def test_retaining_a_future_chunk_does_not_invent_entity_readiness(self):
        row = self.prefetch_fixture()
        for step in row["native_transit"]["steps"]:
            self.assertFalse(step["retained_route_chunks"]["lookahead"]["position_ticking"])
        verifier.verify_transit(row)

    def test_unrelated_third_route_ticket_is_rejected(self):
        row = self.prefetch_fixture(); row["native_transit"]["steps"][0]["retained_route_chunks"]["another"] = readiness_fixture([32.5, 97, 2.5], 50)
        with self.assertRaises(ValueError): verifier.verify_transit(row)

    def test_retained_ticket_observation_must_follow_this_actual_step(self):
        row = deepcopy(self.primary); row["native_transit"]["steps"][1]["retained_route_chunks"]["target"]["tick"] -= 1
        with self.assertRaisesRegex(ValueError, "another position or tick"):
            verifier.verify_transit(row)

    def test_retained_target_cannot_substitute_a_different_chunk(self):
        row = deepcopy(self.primary); row["native_transit"]["steps"][0]["retained_route_chunks"]["target"]["chunk"] = [1, 0]
        with self.assertRaisesRegex(ValueError, "another position or tick"):
            verifier.verify_transit(row)

    def test_actual_movement_retention_cannot_expand_the_sixteen_ticket_limit(self):
        row = self.prefetch_fixture(); row["native_transit"]["steps"][0]["ticket_count"] = 17
        with self.assertRaises(ValueError): verifier.verify_transit(row)


class DivineEvidenceRejections(unittest.TestCase):
    def setUp(self): self.row, self.originals = fixture()
    def test_complete_synthetic_reader_control(self):
        verifier.verify_evidence(self.row); verifier.verify_saved(self.row, self.originals)
    def reject_row(self, change):
        change(self.row)
        with self.assertRaises((ValueError, KeyError, TypeError)): verifier.verify_evidence(self.row)
    def reject_native(self, change):
        change(self.originals)
        with self.assertRaises((ValueError, KeyError, TypeError)): verifier.verify_saved(self.row, self.originals)
    def revisions(self, first=(2, 3, 4, 5), later=(5, 6, 7, 8)):
        for filename in ("hunter_society.dat", "final-hunter_society.dat"):
            terminal = self.originals[filename][0]["data"]["hunters"][0][verifier.KEY]
            for name, values, admission, index in (("qualification", first, 2, 2), ("ascension", later, max(first), 4)):
                terminal[name]["admission"]["power_policy_revision"] = admission
                for outcome, revision in zip([*terminal[name]["damage"], terminal[name]["support"]], values):
                    outcome["cast"]["policy_revision"] = revision
                    for paid in self.row["encounters"][index]["paid_casts"]:
                        if paid["id"] == outcome["cast"]["identity"]: paid["policy_revision"] = revision
        for filename in ("huntersgates_world_powers.dat", "final-world-powers.dat"):
            self.originals[filename][0]["data"]["revision"] = max(*first, *later)
    def test_original_unrelated_transaction_revisions_are_retained(self):
        self.revisions(); verifier.verify_evidence(self.row); verifier.verify_saved(self.row, self.originals)
    def test_terminal_revision_ahead_of_current_original_owner(self):
        self.reject_native(lambda o: o["huntersgates_world_powers.dat"][0]["data"].update(revision=1))
    def test_original_revision_requires_native_long_type(self):
        self.reject_native(lambda o: o["huntersgates_world_powers.dat"][1].update({("data", "revision"): 3}))
    def test_actual_payment_revision_cannot_be_normalized_or_rewritten(self):
        self.revisions(); self.row["encounters"][2]["paid_casts"][2]["policy_revision"] = 2
        with self.assertRaises(ValueError): verifier.verify_saved(self.row, self.originals)
    def test_payment_revision_cannot_move_backwards_on_a_later_tick(self):
        self.revisions(first=(2, 4, 3, 5))
        with self.assertRaises(ValueError): verifier.verify_saved(self.row, self.originals)
    def test_later_ascension_cannot_start_before_prior_payment_revision(self):
        self.revisions()
        for filename in ("hunter_society.dat", "final-hunter_society.dat"):
            self.originals[filename][0]["data"]["hunters"][0][verifier.KEY]["ascension"]["admission"]["power_policy_revision"] = 4
        with self.assertRaises(ValueError): verifier.verify_saved(self.row, self.originals)
    def test_equal_tick_payments_do_not_infer_commit_order(self):
        self.revisions(first=(4, 2, 3, 4), later=(4, 5, 5, 6))
        for filename in ("hunter_society.dat", "final-hunter_society.dat"):
            receipt = self.originals[filename][0]["data"]["hunters"][0][verifier.KEY]["qualification"]
            for hit in receipt["damage"]:
                hit["cast"]["paid_at"] = 50_010
                for paid in self.row["encounters"][2]["paid_casts"]:
                    if paid["id"] == hit["cast"]["identity"]: paid["tick"] = 50_010
        verifier.verify_evidence(self.row); verifier.verify_saved(self.row, self.originals)
    def test_reused_trial_payment(self):
        self.reject_row(lambda r: r["paid_trial_pairs"][1].update(paid_heal=r["paid_trial_pairs"][0]["paid_heal"]))
    def test_trial_before_attunement(self):
        self.reject_row(lambda r: r["paid_trial_pairs"][0].update(authority_attuned_at=90_000))
    def test_farmed_encounter_variety(self):
        self.reject_row(lambda r: [p.update(native_mastery_encounter=r["paid_trial_pairs"][0]["native_mastery_encounter"]) for p in r["paid_trial_pairs"]])
    def test_missing_original_recovery(self):
        self.reject_row(lambda r: r["actual_native_recovery"][0]["original_injury_days"].update({r["hunter"]: 7}))
    def test_banked_disabled_ward(self):
        self.reject_row(lambda r: r["ward"]["native_attacks"][-1].update(extra_blocked=1., ward_after=7., actual_hp_loss=2.))
    def test_ward_steals_native_absorption(self):
        self.reject_row(lambda r: r["ward"]["native_attacks"][0].update(absorption_after=4.))
    def test_invented_extra_ward_budget(self):
        self.reject_row(lambda r: r["ward"].update(aggregate_extra_hp_blocked=9.))
    def test_claimed_seeded_progression(self): self.reject_row(lambda r: r.update(authority_or_divine_state_seeded=True))
    def test_foreign_original_world(self):
        self.reject_native(lambda o: o["level.dat"][0]["Data"]["WorldGenSettings"].update(seed=43))
    def test_original_uncertified_partial(self):
        self.reject_native(lambda o: o["huntersgates_world_powers.dat"][0]["data"]["authorities"]["grants"][0]["partial"].update(certified_at=-1))
    def test_original_unconsumed_fragment(self):
        self.reject_native(lambda o: o["huntersgates_world_powers.dat"][0]["data"]["authorities"]["fragments"][0].update(custody="GROUND"))
    def test_raw_saved_trial_not_completed(self):
        self.reject_native(lambda o: o["hunter_society.dat"][0]["data"]["hunters"][0]["huntersgates_powers"]["portfolio"]["families"]["divine_energy"].update(completed=[]))
    def test_foreign_terminal_owner(self):
        self.reject_native(lambda o: o["hunter_society.dat"][0]["data"]["hunters"][0][verifier.KEY].update(hunter=str(uuid.UUID(int=9999))))
    def test_unknown_terminal_field_quarantines(self):
        self.reject_native(lambda o: o["hunter_society.dat"][0]["data"]["hunters"][0][verifier.KEY].update(future_reward=1))
    def test_coerced_native_numeric_type(self):
        self.reject_native(lambda o: o["hunter_society.dat"][1].update({("data", "hunters", "0", verifier.KEY, "authority", "complete_certified_at"): 3}))
    def test_ascension_replays_prior_instance(self):
        def change(o):
            t = o["hunter_society.dat"][0]["data"]["hunters"][0][verifier.KEY]
            t["ascension"]["admission"]["instance"] = t["qualification"]["admission"]["instance"]
        self.reject_native(change)
    def test_changed_terminal_after_reopen(self):
        self.reject_native(lambda o: o["final-hunter_society.dat"][0]["data"]["hunters"][0][verifier.KEY]["authority"].update(complete_certified_at=42_000))
    def test_fake_training_counter_for_ward(self):
        self.reject_native(lambda o: o["final-hunter_society.dat"][0]["data"]["hunters"][0].update(trainingSessions=1))
    def test_original_nbt_trailing_bytes_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "native.dat"; path.write_bytes(gzip.compress(b"\x0a\x00\x00\x00\x01"))
            with self.assertRaises(ValueError): verifier.nbt(path)
    def test_duplicate_native_compound_key_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "native.dat"; field = b"\x03\x00\x01x\x00\x00\x00\x01"
            path.write_bytes(gzip.compress(b"\x0a\x00\x00" + field + field + b"\x00"))
            with self.assertRaises(ValueError): verifier.nbt(path)


def landing_position_fixture(identity, feet, *, supported, grounded=False, tick=200, origin=None, velocity=None):
    """Synthetic reader control only; no Java movement or native support query is executed."""
    x, y, z = feet
    support = dict(owner="net.minecraft.world.level.CollisionGetter.findSupportingBlock", entity=identity,
                   context="net.minecraft.world.phys.shapes.CollisionContext.of(entity)",
                   probe=[x - .3, y - 1.0e-6, z - .3, x + .3, y, z + .3], present=supported, intersects_probe=supported)
    if supported:
        floor = math.floor(y) if y % 1 else int(y) - 1
        support.update(block_position=[math.floor(x), floor, math.floor(z)], block="minecraft:stone", block_state="Block{minecraft:stone}",
                       collision_shape=[[math.floor(x), floor, math.floor(z), math.floor(x) + 1, y, math.floor(z) + 1]])
    return dict(id=identity, dimension="sololeveling:dungeon_dimension_s", origin=list(feet if origin is None else origin), position=list(feet),
                box=[x - .3, y, z - .3, x + .3, y + 1.8, z + .3], velocity=list([0, 0, 0] if velocity is None else velocity),
                on_ground=grounded, entity_tick=tick, max_up_step=.6, block_shapes=[], entity_shapes=[], no_collision=True,
                supported=supported, support=support, block_loaded=True, entities_loaded=True, position_ticking=True)


def player_alignment_fixture(before, destination, *, supported, native_grounded, desired=None, obstruction=None):
    """Synthetic packet/shape control, not a real native movement or support receipt."""
    query = landing_position_fixture(before["id"], destination, supported=supported, grounded=before["on_ground"],
                                     tick=before["entity_tick"], origin=before["position"], velocity=before["velocity"])
    grounded = native_grounded and supported; called = before["position"] != destination
    after = landing_position_fixture(before["id"], destination, supported=supported, grounded=grounded,
                                     tick=before["entity_tick"], velocity=before["velocity"]) if called else deepcopy(before)
    packet = dict(owner="net.minecraft.server.network.ServerGamePacketListenerImpl.handleMovePlayer",
                  basis="bounded_horizontal_input_after_native_tick", before=deepcopy(before), position=list(destination),
                  on_ground=grounded, teleport=7, called=True, returned=True, accepted=True, after=deepcopy(after)) if called else {}
    desired = list(destination if desired is None else desired)
    collision = motion_fixture(before["id"], before["id"], before["position"], destination, desired)["player"]
    collision.update(request_basis="horizontal_original_input", on_ground=before["on_ground"], max_up_step=before["max_up_step"],
                     support=deepcopy(query["support"]))
    if obstruction is not None:
        collision.update(raw_block_shapes=[list(obstruction)], raw_block_clear=False, raw_no_collision=False,
                         sweep_block_shapes=[list(obstruction)])
    return dict(before=deepcopy(before), desired=desired, collision=collision, deferred_vertical_step=False, deferred_after_jump=False,
                target=query, request=[destination[i] - before["position"][i] for i in range(3)],
                on_ground=grounded, called=called, packet=packet, after=after)


def settlement_fixture(*, full_block=False):
    controls = DivineEntryScopeRejections(); controls.setUp()
    row = controls.thin_support_fixture() if full_block else controls.stepped_fixture()
    if full_block:
        # Reader-only geometry: the first supported platform is one block above the
        # next native floor. Its falling bodies retain their original .6 step limit.
        transit = row["native_transit"]
        for index in (1, 2):
            current = transit["steps"][index]
            current.update({"from": list(transit["steps"][index - 1]["to"]),
                            "to": [current["to"][0], 97, current["to"][2]],
                            "coarse_node": [current["to"][0], 97, current["to"][2]]})
            current["motion"] = motion_fixture(transit["player"], transit["body"], current["from"], current["to"])
            current["candidate_search"] = candidate_fixture(current)
        transit["paths"][0].update(nodes=[[2.5, 97, 2.5]] + [list(s["to"]) for s in transit["steps"]],
                                    target=list(transit["steps"][-1]["to"]), native_target=[8, 97, 2])
    transit = row["native_transit"]; step = transit["steps"][1]; start = step["from"]; target = step["to"]
    player, body = transit["player"], transit["body"]; started = step["tick"]
    airborne = [target[0], start[1], target[2]]
    collision = motion_fixture(player, body, start, airborne, target)
    collision.update(original_supported=False, refusal="original_support_absent")
    for key in ("player", "body"):
        collision[key]["on_ground"] = False
        collision[key]["support"] = landing_position_fixture(transit[key], airborne, supported=False)["support"]

    def packet(before, after, basis):
        return dict(owner="net.minecraft.server.network.ServerGamePacketListenerImpl.handleMovePlayer", basis=basis,
                    before=deepcopy(before), position=list(after["position"]), on_ground=after["on_ground"], teleport=7,
                    called=True, returned=True, accepted=True, after=deepcopy(after))
    def move(before, after):
        request = [target[0] - before["position"][0], 0, target[2] - before["position"][2]]
        return dict(owner="net.minecraft.world.entity.Entity.move", mover="SELF", deferred_after_jump=False, before=deepcopy(before), request=request,
                    called=any(v != 0 for v in request), after=deepcopy(after), reached_column=True)
    before_player = landing_position_fixture(player, start, supported=True)
    before_body = landing_position_fixture(body, start, supported=True)
    airborne_player = landing_position_fixture(player, airborne, supported=False)
    airborne_body = landing_position_fixture(body, airborne, supported=False)
    initial = dict(tick=started, server_tick=started, teleport=7, player_before=before_player, body_before=before_body,
                   target_player=landing_position_fixture(player, target, supported=True, origin=start),
                   target_body=landing_position_fixture(body, target, supported=True, origin=start),
                   horizontal_player=landing_position_fixture(player, airborne, supported=False, origin=start),
                   horizontal_body=landing_position_fixture(body, airborne, supported=False, origin=start),
                   packet=packet(before_player, airborne_player, "own_unchanged_height_initial_input"),
                   player_initial_called=True, player_after=deepcopy(airborne_player), body_after=deepcopy(airborne_body),
                   body_move=move(before_body, airborne_body))
    for key in ("player", "body"):
        calculation = motion_fixture(transit[key], transit[key], start, airborne)[key]
        calculation.update(request_basis="horizontal_original_input", on_ground=initial[key + "_before"]["on_ground"],
                           support=deepcopy(initial["horizontal_" + key]["support"]))
        initial["horizontal_collision_" + key] = calculation
    frames = []; previous = list(airborne)
    heights = (97.9216, 97.766368, 97.53584064, 97.2315238272, 97.0) if full_block else (97.3591, 97.203868, 97.0)
    for index, height in enumerate(heights, 1):
        current = [target[0], height, target[2]]; landed = height == 97.0
        observations = {}
        for key, identity in (("player", player), ("body", body)):
            pre = landing_position_fixture(identity, previous, supported=False, tick=200 + index)
            post = landing_position_fixture(identity, current, supported=landed, grounded=landed, tick=200 + index)
            event_owner = "net.neoforged.neoforge.event.tick." + ("PlayerTickEvent.Post" if key == "player" else "EntityTickEvent.Post")
            observations[key] = dict(tick=started + index - 1, server_tick=started + index, event_owner=event_owner,
                                     sequence=index, teleport=7, before=pre, after=post)
        rewound = landing_position_fixture(player, previous, supported=False, grounded=landed, tick=200 + index)
        post_player, post_body = observations["player"]["after"], observations["body"]["after"]
        frames.append(dict(tick=started + index, server_tick=started + index,
                           player_physics=observations["player"], body_physics=observations["body"],
                           packet=packet(rewound, post_player, "observed_native_player_tick"),
                           player_alignment=player_alignment_fixture(post_player, current, supported=landed, native_grounded=landed),
                           body_move=move(post_body, post_body),
                           player=deepcopy(post_player), body=deepcopy(post_body), terminal=landed, player_arrived=landed, body_arrived=landed,
                           jump_retries={},
                           player_tick_distance=math.dist(previous, current),
                           body_tick_distance=math.dist(previous, current), ground_current=deepcopy(collision["ground"])))
        previous = current
    step["motion"] = dict(movement_scope="native_movement_then_tick_settlement", mode="descent", body_modes=dict(player="descent", body="descent"),
                          max_jump_inputs_per_body=3, jump_input_counts=dict(player=0, body=0),
                          physical_target=list(target), coarse_node=list(target), started_tick=started, started_server_tick=started,
                          max_ticks=32, initial_collision=collision, initial=initial, frames=frames,
                          terminal=dict(tick=started + len(frames), server_tick=started + len(frames), physics_server_tick=started + len(frames),
                                        player=deepcopy(frames[-1]["player"]), body=deepcopy(frames[-1]["body"])),
                          complete=True, waiting="landed", refusal="")
    step["candidate_search"] = dict(tick=started, path=step["path"], cursor=step["node"], selected=step["node"],
                                    candidates=[dict(node=step["node"], coarse_node=list(target), player=list(start), body=list(start), reason="none")])
    step["tick"] = started + len(frames)
    step["node_readiness"] = readiness_fixture(target, step["tick"])
    step["retained_route_chunks"]["target"] = readiness_fixture(transit["paths"][0]["target"], step["tick"])
    following = transit["steps"][2]; following["tick"] = started + len(frames) + 1
    following["node_readiness"] = readiness_fixture(following["to"], following["tick"])
    following["retained_route_chunks"]["target"] = readiness_fixture(transit["paths"][0]["target"], following["tick"])
    following["candidate_search"] = candidate_fixture(following)
    return row


class DivineNativeSettlementReaderControls(unittest.TestCase):
    def setUp(self):
        self.row = settlement_fixture(); self.step = self.row["native_transit"]["steps"][1]
        self.motion = self.step["motion"]
    def reject(self, change, message):
        change()
        with self.assertRaisesRegex(ValueError, message): verifier.verify_transit(self.row)
    def test_native_airborne_frames_are_separate_from_terminal_supported_placement(self):
        result = verifier.verify_transit(self.row)
        self.assertEqual(2, result["measured_collide_steps"])
        self.assertEqual(1, result["measured_native_settlements"])
    def test_supported_origin_is_required_before_horizontal_departure(self):
        state = self.motion["initial"]["player_before"]
        self.reject(lambda: state.update(supported=False, support=landing_position_fixture(state["id"], state["position"], supported=False)["support"]),
                    "did not begin on actual original support")
    def test_airborne_input_cannot_fabricate_grounded_state(self):
        self.reject(lambda: self.motion["initial"]["packet"].update(on_ground=True), "observed grounded source")
    def test_original_packet_cannot_be_replaced_by_teleport(self):
        self.reject(lambda: self.motion["initial"]["packet"].update(owner="ServerGamePacketListenerImpl.teleport"), "exact accepted original packet")
    def test_rejected_native_packet_never_counts_as_actual_movement(self):
        self.reject(lambda: self.motion["frames"][0]["packet"].update(accepted=False), "exact accepted original packet")
    def test_original_packet_must_retain_the_observed_native_result(self):
        self.reject(lambda: self.motion["frames"][0]["packet"]["position"].__setitem__(1, 97.0), "observed native result")
    def test_packet_grounded_bit_must_come_from_that_exact_post_tick(self):
        self.reject(lambda: self.motion["frames"][0]["packet"].update(on_ground=True), "observed grounded source")
    def test_helper_input_cannot_contain_a_downward_nudge(self):
        self.reject(lambda: self.motion["frames"][0]["body_move"]["request"].__setitem__(1, -.1), "invented a vertical displacement")
    def test_pending_landing_cannot_reuse_a_native_player_tick(self):
        self.reject(lambda: self.motion["frames"][1]["player_physics"].update(sequence=1), "stale native tick")
    def test_pending_landing_cannot_reuse_a_native_helper_tick(self):
        self.reject(lambda: self.motion["frames"][1]["body_physics"].update(sequence=1), "stale native tick")
    def test_changed_connection_teleport_retires_observations(self):
        self.reject(lambda: self.motion["frames"][1]["player_physics"].update(teleport=8), "replaced connection teleport")
    def test_native_tick_from_the_future_cannot_settle_this_move(self):
        self.reject(lambda: self.motion["frames"][0]["player_physics"].update(tick=1000), "stale native tick")
    def test_two_inputs_in_one_native_tick_are_rejected(self):
        self.reject(lambda: self.motion["frames"][1].update(tick=self.motion["frames"][0]["tick"]), "Repeated or unbounded")
    def test_unsupported_inflight_frame_cannot_be_terminal(self):
        self.reject(lambda: self.motion["frames"][0].update(terminal=True), "not-yet-landed")
    def test_pending_native_operation_cannot_claim_node_completion(self):
        self.reject(lambda: self.motion.update(complete=False), "in-flight or timed-out")
    def test_zero_native_ticks_cannot_stand_in_for_landing(self):
        self.reject(lambda: self.motion.update(started_tick=self.step["tick"]), "in-flight or timed-out")
    def test_fixed_pending_timeout_cannot_be_extended(self):
        self.reject(lambda: self.motion.update(max_ticks=100), "in-flight or timed-out")
    def test_actual_body_identity_cannot_be_substituted_mid_fall(self):
        self.reject(lambda: self.motion["frames"][0]["body_physics"]["after"].update(id=str(uuid.uuid4())), "another body or dimension")
    def test_unloaded_inflight_frame_cannot_reuse_initial_node_readiness(self):
        self.reject(lambda: self.motion["frames"][0]["player_physics"]["after"].update(position_ticking=False), "unticking or unloaded")
    def test_helper_must_really_land_in_its_original_tick(self):
        state = self.motion["frames"][-1]["body_physics"]["after"]
        self.reject(lambda: state.update(supported=False, support=landing_position_fixture(state["id"], state["position"], supported=False)["support"]),
                    "not-yet-landed")
    def test_terminal_support_requires_its_actual_shape_intersection(self):
        self.reject(lambda: self.motion["frames"][-1]["player"]["support"]["collision_shape"][0].__setitem__(4, 96.5),
                    "landing snapshot|does not intersect")
    def test_hypothetical_destination_cannot_be_presented_as_actual_post_tick(self):
        self.reject(lambda: self.motion["frames"][0]["player_physics"]["after"]["origin"].__setitem__(0, 2.5), "hypothetical placement")
    def test_native_tick_cannot_silently_replace_the_previous_accepted_player_position(self):
        frame = self.motion["frames"][0]
        for state in (frame["player_physics"]["before"], frame["packet"]["before"]):
            state.update(landing_position_fixture(state["id"], [6.5, 97.4, 2.5], supported=False, tick=state["entity_tick"]))
        with self.assertRaisesRegex(ValueError, "preceding actually accepted"):
            verifier.verify_transit(self.row)
    def test_recorded_helper_distance_cannot_hide_its_actual_native_motion(self):
        self.reject(lambda: self.motion["frames"][0].update(body_tick_distance=0), "total four-block bound")
    def test_observed_native_refusal_cannot_be_relabelled_as_complete(self):
        self.reject(lambda: self.motion.update(refusal="The original movement handler refused controlled input"), "in-flight or timed-out")
    def test_lower_node_support_must_use_the_captured_actual_body_origin(self):
        self.reject(lambda: self.motion["initial"]["target_player"].update(origin=[2.5, 97, 2.5]), "body context or footprint")
    def test_airborne_support_query_cannot_borrow_a_foreign_context_origin(self):
        self.reject(lambda: self.motion["initial"]["horizontal_body"].update(origin=[2.5, 97, 2.5]), "body context or footprint")
    def test_initial_native_ground_state_cannot_change_between_readonly_queries(self):
        self.reject(lambda: self.motion["initial"]["player_before"].update(on_ground=True), "Initial native body state differs")
    def test_lower_node_query_cannot_inflate_the_actual_body_footprint(self):
        query = self.motion["initial"]["target_player"]
        query["box"][0] -= .2; query["support"]["probe"][0] -= .2
        with self.assertRaisesRegex(ValueError, "body context or footprint"):
            verifier.verify_transit(self.row)


class DivinePlayerAlignmentReaderControls(unittest.TestCase):
    def setUp(self):
        self.row = settlement_fixture(); self.step = self.row["native_transit"]["steps"][1]; self.motion = self.step["motion"]
    def drift(self, index=0, dx=0.014596661908452487, dz=0.03821980499071153):
        # Actual first-run push magnitudes in a synthetic reader fixture. The original archived run still failed.
        frame = self.motion["frames"][index]; original = frame["player_physics"]["after"]
        destination = list(original["position"]); point = [destination[0] + dx, destination[1], destination[2] + dz]
        post = landing_position_fixture(original["id"], point, supported=original["supported"], grounded=original["on_ground"],
                                        tick=original["entity_tick"], velocity=[dx, original["velocity"][1], dz])
        frame["player_physics"]["after"] = post
        frame["packet"].update(position=point, after=deepcopy(post))
        frame["player_alignment"] = player_alignment_fixture(post, destination, supported=original["supported"],
                                                             native_grounded=post["on_ground"])
        frame["player"] = deepcopy(frame["player_alignment"]["after"])
        frame["player_tick_distance"] = math.dist(frame["player_physics"]["before"]["position"], point) + math.dist(point, destination)
        if index in (-1, len(self.motion["frames"]) - 1): self.motion["terminal"]["player"] = deepcopy(frame["player"])
        return frame
    def reject(self, change, message):
        change()
        with self.assertRaisesRegex(ValueError, message): verifier.verify_transit(self.row)
    def test_native_airborne_drift_is_preserved_before_separate_horizontal_input(self):
        frame = self.drift(); result = verifier.verify_transit(self.row)
        self.assertFalse(frame["player_alignment"]["on_ground"])
        self.assertNotEqual(frame["packet"]["position"], frame["player_alignment"]["packet"]["position"])
        self.assertEqual(1, result["measured_native_settlements"])
    def test_grounded_native_post_can_align_to_actual_supported_destination(self):
        frame = self.drift(-1); verifier.verify_transit(self.row)
        self.assertTrue(frame["player_physics"]["after"]["on_ground"])
        self.assertTrue(frame["player_alignment"]["on_ground"])
    def test_first_packet_cannot_hide_the_observed_native_drift(self):
        frame = self.drift()
        self.reject(lambda: frame["packet"].update(position=list(frame["player"]["position"])), "observed native result")
    def test_alignment_cannot_use_teleport_instead_of_original_movement_handler(self):
        frame = self.drift()
        self.reject(lambda: frame["player_alignment"]["packet"].update(owner="ServerGamePacketListenerImpl.teleport"), "exact accepted original packet")
    def test_alignment_cannot_supply_a_vertical_nudge(self):
        frame = self.drift()
        self.reject(lambda: frame["player_alignment"]["request"].__setitem__(1, -.01), "vertical correction")
    def test_alignment_cannot_promote_airborne_native_post_to_grounded(self):
        frame = self.drift()
        self.reject(lambda: frame["player_alignment"].update(on_ground=True), "promoted airborne")
    def test_grounded_native_post_does_not_prove_support_at_another_point(self):
        frame = self.drift(-1); query = frame["player_alignment"]["target"]
        query.update(supported=False, support=landing_position_fixture(query["id"], query["position"], supported=False)["support"])
        with self.assertRaisesRegex(ValueError, "promoted airborne physics or absent support"):
            verifier.verify_transit(self.row)
    def test_final_support_does_not_replace_actual_native_post_support(self):
        frame = self.drift(-1); post = frame["player_physics"]["after"]
        post.update(supported=False, support=landing_position_fixture(post["id"], post["position"], supported=False)["support"])
        frame["packet"]["after"] = deepcopy(post)
        frame["player_alignment"]["before"] = deepcopy(post)
        frame["player_alignment"]["packet"]["before"] = deepcopy(post)
        with self.assertRaisesRegex(ValueError, "not-yet-landed"):
            verifier.verify_transit(self.row)
    def test_combined_native_and_alignment_distance_cannot_be_underreported(self):
        frame = self.drift()
        self.reject(lambda: frame.update(player_tick_distance=0), "total four-block bound")
    def test_two_individually_bounded_packets_cannot_exceed_total_four_blocks(self):
        self.drift(dx=2.1, dz=0)
        with self.assertRaisesRegex(ValueError, "total four-block bound"):
            verifier.verify_transit(self.row)
    def test_alignment_packet_retains_the_same_teleport_session(self):
        frame = self.drift()
        self.reject(lambda: frame["player_alignment"]["packet"].update(teleport=8), "exact accepted original packet")
    def test_alignment_target_cannot_borrow_another_native_body_context(self):
        frame = self.drift()
        self.reject(lambda: frame["player_alignment"]["target"].update(origin=[2.5, 97, 2.5]), "supporting context")
    def test_alignment_support_cannot_inflate_the_native_footprint(self):
        frame = self.drift(); query = frame["player_alignment"]["target"]
        query["box"][0] -= .2; query["support"]["probe"][0] -= .2
        with self.assertRaisesRegex(ValueError, "native support footprint"):
            verifier.verify_transit(self.row)
    def test_unchanged_column_needs_no_fabricated_extra_packet(self):
        frame = self.motion["frames"][0]
        self.assertFalse(frame["player_alignment"]["called"]); verifier.verify_transit(self.row)
        self.reject(lambda: frame["player_alignment"]["after"]["velocity"].__setitem__(0, .1), "Uncalled player alignment")


def ascent_fixture():
    """Synthetic coarse chest node and actual-tick landing shape; not a native gameplay success."""
    row, _ = entry_fixture(); transit = row["native_transit"]; step = transit["steps"][1]
    player, body = transit["player"], transit["body"]; start = list(step["from"]); started = step["tick"]
    coarse, target = [6.5, 98, 2.5], [6.5, 97.875, 2.5]
    chest = [6.0625, 97, 2.0625, 6.9375, 97.875, 2.9375]
    surface = ground_fixture(body, coarse, height=target[1], block="minecraft:chest", shape=[chest])

    def position(identity, feet, *, supported, grounded=False, tick=200, origin=None, velocity=None):
        value = landing_position_fixture(identity, feet, supported=supported, grounded=grounded, tick=tick, origin=origin, velocity=velocity)
        if supported and feet[1] == target[1] and feet[0] == target[0]:
            value["support"].update(block="minecraft:chest", block_state="Block{minecraft:chest}", collision_shape=[list(chest)])
        return value
    def packet(before, after, basis):
        return dict(owner="net.minecraft.server.network.ServerGamePacketListenerImpl.handleMovePlayer", basis=basis,
                    before=deepcopy(before), position=list(after["position"]), on_ground=after["on_ground"], teleport=7,
                    called=True, returned=True, accepted=True, after=deepcopy(after))
    def body_move(before, after):
        request = [target[0] - before["position"][0], 0, target[2] - before["position"][2]]
        return dict(owner="net.minecraft.world.entity.Entity.move", mover="SELF", deferred_after_jump=False, before=deepcopy(before), request=request,
                    called=any(v != 0 for v in request), after=deepcopy(after),
                    reached_column=all(after["position"][i] == target[i] for i in (0, 2)))

    blocked = [chest[0] - .3, start[1], start[2]]
    collision = motion_fixture(player, body, start, blocked, coarse, target)
    collision.update(ground=deepcopy(surface), same_horizontal_node=False, within_original_step=False,
                     original_sturdy_floor=False, refusal="native_motion_short_of_node")
    for key in ("player", "body"):
        collision[key].update(raw_block_shapes=[list(chest)], raw_block_clear=False, raw_no_collision=False,
                              sweep_block_shapes=[list(chest)])
    before_player = position(player, start, supported=True, grounded=True)
    before_body = position(body, start, supported=True, grounded=True)
    initial = dict(tick=started, server_tick=started, teleport=7, player_before=before_player, body_before=before_body,
                   target_player=position(player, target, supported=True, grounded=True, origin=start),
                   target_body=position(body, target, supported=True, grounded=True, origin=start),
                   player_jump=dict(owner="net.minecraft.world.entity.player.Player.jumpFromGround", called=True,
                                    before=deepcopy(before_player), after=position(player, start, supported=True, grounded=True, velocity=[0, .42, 0]),
                                    jump_stat_before=0, jump_stat_after=1, exhaustion_before=0., exhaustion_after=.05),
                   body_jump=dict(owner="net.minecraft.world.entity.ai.control.JumpControl.jump", called=True,
                                  control_class="net.minecraft.world.entity.ai.control.JumpControl",
                                  before=deepcopy(before_body), after=deepcopy(before_body)))
    for key in ("player", "body"):
        initial[key + "_jump"].update(input_number=1, native_jump_delay_before=0, native_jump_delay_after=0,
                                      native_jumping_before=False, native_jumping_after=False)
    initial["player_after"] = deepcopy(initial["player_jump"]["after"])
    initial["body_after"] = deepcopy(initial["body_jump"]["after"])
    frames = []; previous = list(start); y, velocity = start[1], .42
    for index in range(1, 33):
        next_y = y + velocity; landed = velocity < 0 and next_y <= target[1]
        if landed: next_y = target[1]
        post_point = [previous[0], next_y, target[2]]
        destination = [target[0] if next_y >= target[1] else blocked[0], next_y, target[2]]
        desired = [target[0], next_y, target[2]]
        observations = {}
        for key, identity in (("player", player), ("body", body)):
            pre = position(identity, previous, supported=index == 1, grounded=index == 1, tick=200 + index, velocity=[0, velocity, 0])
            post = position(identity, post_point, supported=landed, grounded=landed, tick=200 + index,
                            velocity=[0, 0 if landed else (velocity - .08) * .98, 0])
            event_owner = "net.neoforged.neoforge.event.tick." + ("PlayerTickEvent.Post" if key == "player" else "EntityTickEvent.Post")
            observations[key] = dict(tick=started + index, server_tick=started + index, event_owner=event_owner,
                                     sequence=index, teleport=7, before=pre, after=post)
        post_player, post_body = observations["player"]["after"], observations["body"]["after"]
        alignment = player_alignment_fixture(post_player, destination, supported=landed, native_grounded=landed,
                                              desired=desired, obstruction=chest if next_y < target[1] else None)
        if landed:
            for label in ("target", "after"):
                alignment[label]["support"].update(block="minecraft:chest", block_state="Block{minecraft:chest}", collision_shape=[list(chest)])
            alignment["collision"]["support"] = deepcopy(alignment["target"]["support"])
            if alignment["called"]: alignment["packet"]["after"] = deepcopy(alignment["after"])
        body_after = position(body, destination, supported=landed, grounded=landed, tick=200 + index,
                              velocity=post_body["velocity"])
        distance = math.dist(previous, post_point) + math.dist(post_point, destination)
        frames.append(dict(tick=started + index, server_tick=started + index,
                           player_physics=observations["player"], body_physics=observations["body"],
                           packet=packet(observations["player"]["before"], post_player, "observed_native_player_tick"),
                           player_alignment=alignment, body_move=body_move(post_body, body_after),
                           player=deepcopy(alignment["after"]), body=deepcopy(body_after), terminal=landed,
                           player_arrived=landed, body_arrived=landed, jump_retries={},
                           player_tick_distance=distance, body_tick_distance=distance, ground_current=deepcopy(surface)))
        previous = list(destination); y = next_y; velocity = (velocity - .08) * .98
        if landed: break
    assert frames[-1]["terminal"]
    finished = frames[-1]["tick"]
    step.update(tick=finished, to=list(target), coarse_node=list(coarse), native_sturdy_floor=False,
                floor="minecraft:gold_block", feet="minecraft:chest")
    step["motion"] = dict(movement_scope="native_movement_then_tick_settlement", mode="ascent", body_modes=dict(player="ascent", body="ascent"),
                          max_jump_inputs_per_body=3, jump_input_counts=dict(player=1, body=1),
                          physical_target=list(target), coarse_node=list(coarse), started_tick=started, started_server_tick=started,
                          max_ticks=32, initial_collision=collision, initial=initial,
                          frames=frames, terminal=dict(tick=finished, server_tick=finished, physics_server_tick=finished,
                                                      player=deepcopy(frames[-1]["player"]), body=deepcopy(frames[-1]["body"])),
                          complete=True, waiting="landed", refusal="")
    step["candidate_search"] = dict(tick=started, path=0, cursor=2, selected=2,
                                    candidates=[dict(node=2, coarse_node=list(coarse), player=list(start), body=list(start), reason="none")])
    step["node_readiness"] = readiness_fixture(coarse, finished)
    path = transit["paths"][0]; path["nodes"][2] = list(coarse)
    later_coarse, later_target = [8.5, 98, 2.5], [8.5, 97.875, 2.5]
    path["nodes"][3] = list(later_coarse); path.update(target=list(later_coarse), native_target=[8, 98, 2])
    for observed_step in transit["steps"]:
        observed_step["retained_route_chunks"]["target"] = readiness_fixture(path["target"], observed_step["tick"])
    following = transit["steps"][2]
    following.update(tick=finished + 1, **{"from": list(target), "to": list(later_target)}, coarse_node=list(later_coarse))
    following["motion"] = motion_fixture(player, body, target, later_target, later_coarse, later_target)
    following["node_readiness"] = readiness_fixture(later_coarse, following["tick"])
    following["retained_route_chunks"]["target"] = readiness_fixture(path["target"], following["tick"])
    following["candidate_search"] = candidate_fixture(following)
    return row


class DivineNativeSurfaceAscentReaderControls(unittest.TestCase):
    def setUp(self):
        self.row = ascent_fixture(); self.step = self.row["native_transit"]["steps"][1]; self.motion = self.step["motion"]
        self.ground = self.motion["initial_collision"]["ground"]
    def reject(self, change, message):
        change()
        with self.assertRaisesRegex(ValueError, message): verifier.verify_transit(self.row)
    def test_original_fractional_floor_is_distinct_from_integer_native_path_node(self):
        result = verifier.verify_transit(self.row)
        self.assertEqual(98, self.step["coarse_node"][1]); self.assertEqual(97.875, self.step["to"][1])
        self.assertEqual(1, result["measured_native_settlements"])
    def test_partial_original_horizontal_result_remains_in_flight_until_native_landing(self):
        verifier.verify_transit(self.row)
        frame = self.motion["frames"][0]
        self.assertNotEqual(frame["player_alignment"]["desired"], frame["player"]["position"])
        self.assertFalse(frame["body_move"]["reached_column"]); self.assertFalse(frame["terminal"])
    def test_floor_height_requires_original_navigation_owner(self):
        self.reject(lambda: self.ground.update(owner="fixture.chooseFloor"), "original navigation owner")
    def test_floor_uses_original_below_cell(self):
        self.reject(lambda: self.ground["below"].__setitem__(0, 7), "another block cell")
    def test_floor_cannot_use_a_foreign_body_navigation(self):
        self.reject(lambda: self.ground.update(body=self.row["native_transit"]["player"]), "original navigation owner")
    def test_physical_floor_cannot_be_padded_to_integer_y(self):
        self.reject(lambda: self.ground.update(returned_y=98, target=[6.5, 98, 2.5]), "invented a Y adjustment")
    def test_floor_shape_cannot_omit_the_top_that_returns_the_height(self):
        self.reject(lambda: self.ground["collision_shape"][0].__setitem__(4, 97.75), "invented a Y adjustment")
    def test_chest_cannot_be_reported_as_native_air_fallback(self):
        self.reject(lambda: self.ground.update(below_air=True), "Native air fallback")
    def test_entity_context_cannot_replace_original_context_free_floor_query(self):
        self.reject(lambda: self.ground.update(shape_context="CollisionContext.of(otherEntity)"), "original navigation owner")
    def test_coarse_node_cannot_be_replaced_by_adjusted_feet(self):
        self.reject(lambda: self.step["coarse_node"].__setitem__(1, 97.875), "exact observed coarse")
    def test_physical_target_cannot_be_selected_independently_of_native_floor(self):
        self.reject(lambda: self.motion.update(physical_target=[6.5, 98, 2.5]), "changed its original physical target")
    def test_jump_cannot_supply_vertical_movement_in_the_initial_step_query(self):
        self.reject(lambda: self.motion["initial_collision"]["body"]["request"].__setitem__(1, .875), "physical target/input basis")
    def test_player_jump_requires_actual_grounded_input(self):
        self.reject(lambda: self.motion["initial"]["player_jump"]["before"].update(on_ground=False), "original grounded jump")
    def test_player_jump_requires_actual_native_statistic(self):
        self.reject(lambda: self.motion["initial"]["player_jump"].update(jump_stat_after=2), "statistic and positive motion")
    def test_player_jump_cannot_reset_original_exhaustion(self):
        self.reject(lambda: self.motion["initial"]["player_jump"].update(exhaustion_before=2, exhaustion_after=0), "exhaustion was reset")
    def test_player_jump_cannot_replace_original_owner_with_velocity_setter(self):
        self.reject(lambda: self.motion["initial"]["player_jump"].update(owner="Entity.setDeltaMovement"), "original grounded jump")
    def test_helper_jump_must_wait_for_native_physics(self):
        self.motion["initial"]["body_jump"]["after"]["velocity"][1] = .42
        self.motion["initial"]["body_after"]["velocity"][1] = .42
        with self.assertRaisesRegex(ValueError, "before its native tick"):
            verifier.verify_transit(self.row)
    def test_helper_jump_control_must_be_original_owner(self):
        self.reject(lambda: self.motion["initial"]["body_jump"].update(owner="Mob.setJumping"), "original grounded jump")
    def test_changed_native_floor_during_pending_jump_invalidates_it(self):
        self.reject(lambda: self.motion["frames"][0]["ground_current"].update(returned_y=98), "changed its captured original floor")
    def test_partial_horizontal_input_cannot_claim_full_native_column(self):
        self.reject(lambda: self.motion["frames"][0]["body_move"].update(reached_column=True), "falsely claimed")
    def test_partial_horizontal_packet_requires_actual_collision_result(self):
        self.reject(lambda: self.motion["frames"][0]["player_alignment"]["collision"]["allowed"].__setitem__(0, 2), "actual native displacement")
    def test_original_collision_query_cannot_borrow_another_footprint(self):
        def change():
            collision = self.motion["frames"][0]["player_alignment"]["collision"]
            collision["box"][0] -= .1; collision["support"]["probe"][0] -= .1
        self.reject(change, "actual original collision context")
    def test_original_horizontal_collision_cannot_hide_a_vertical_step(self):
        self.reject(lambda: self.motion["frames"][0]["player_alignment"].update(deferred_vertical_step=True), "artificial vertical input")
    def test_landing_needs_the_helpers_genuine_grounded_native_post(self):
        self.reject(lambda: self.motion["frames"][-1]["body_physics"]["after"].update(on_ground=False), "not-yet-landed")
    def test_supported_but_not_yet_landed_player_cannot_finish_the_jump(self):
        self.reject(lambda: self.motion["frames"][-1]["player_physics"]["after"].update(on_ground=False), "observed grounded source")
    def test_native_jump_timeout_is_not_extended(self):
        self.reject(lambda: self.motion.update(max_ticks=33), "timed-out operation")
    def test_jump_input_cannot_change_original_teleport_session(self):
        self.reject(lambda: self.motion["initial"].update(teleport=8), "replaced connection teleport")
    def test_airborne_sample_cannot_advance_a_native_node(self):
        self.reject(lambda: self.motion["frames"][0].update(terminal=True), "not-yet-landed")


class DivineClippedDescentReaderControls(unittest.TestCase):
    def test_full_block_clipped_fall_exceeding_up_step_waits_for_native_landing(self):
        row = settlement_fixture(full_block=True)
        motion = row["native_transit"]["steps"][1]["motion"]
        for key in ("player", "body"):
            body = motion["initial_collision"][key]
            self.assertEqual(0, body["allowed"][1])
            self.assertEqual(1, body["additional_step_height"])
            self.assertGreater(body["additional_step_height"], body["max_up_step"])
        result = verifier.verify_transit(row)
        self.assertEqual(1, result["measured_native_settlements"])
        self.assertEqual(5, len(motion["frames"]))

    def test_clipped_downward_distance_cannot_be_reported_as_an_upward_step_refusal(self):
        row = settlement_fixture(full_block=True)
        row["native_transit"]["steps"][1]["motion"]["initial_collision"].update(
            within_original_step=False, refusal="native_feet_exceed_original_step")
        with self.assertRaisesRegex(ValueError, "reason contradicts its original native calculation"):
            verifier.verify_transit(row)

    def test_real_upward_displacement_still_requires_both_original_step_limits(self):
        row = settlement_fixture(full_block=True)
        row["native_transit"]["steps"][0]["motion"]["body"]["max_up_step"] = .6
        with self.assertRaisesRegex(ValueError, "actual step limit"):
            verifier.verify_transit(row)

    def supported_higher_candidate(self):
        controls = DivineEntryScopeRejections(); controls.setUp()
        row = controls.later_supported_node_fixture()
        candidate = row["native_transit"]["steps"][1]["candidate_search"]["candidates"][0]
        motion = candidate["motion"]
        for key in ("player", "body"):
            body = motion[key]
            body["support"] = landing_position_fixture(body["id"], body["resolved"], supported=True)["support"]
        motion.update(original_supported=True, refusal="native_supported_feet_above_target")
        candidate["reason"] = motion["refusal"]
        return row, candidate

    def test_supported_higher_ledge_refuses_the_lower_node_before_later_valid_candidate(self):
        row, candidate = self.supported_higher_candidate()
        self.assertEqual(0, candidate["motion"]["body"]["allowed"][1])
        self.assertEqual(3, verifier.verify_transit(row)["measured_collide_steps"])

    def test_supported_higher_endpoint_cannot_directly_complete_a_lower_node(self):
        controls = DivineEntryScopeRejections(); controls.setUp(); row = controls.thin_support_fixture()
        transit = row["native_transit"]; step = transit["steps"][1]
        step["coarse_node"][1] = 97; transit["paths"][0]["nodes"][2][1] = 97
        step["motion"] = motion_fixture(transit["player"], transit["body"], step["from"], step["to"], step["coarse_node"])
        step["candidate_search"] = candidate_fixture(step)
        with self.assertRaisesRegex(ValueError, "supported higher endpoint cannot consume"):
            verifier.verify_transit(row)

    def test_supported_higher_ledge_cannot_impersonate_an_unsupported_fall(self):
        row, candidate = self.supported_higher_candidate()
        candidate["reason"] = "original_support_absent"
        candidate["motion"]["refusal"] = "original_support_absent"
        with self.assertRaisesRegex(ValueError, "reason contradicts its original native calculation"):
            verifier.verify_transit(row)

    def test_full_block_fall_still_requires_original_grounded_post_for_each_body(self):
        row = settlement_fixture(full_block=True)
        row["native_transit"]["steps"][1]["motion"]["frames"][-1]["body_physics"]["after"]["on_ground"] = False
        with self.assertRaisesRegex(ValueError, "not-yet-landed"):
            verifier.verify_transit(row)


class DivinePositiveStepFromHigherOriginControls(unittest.TestCase):
    def raised_origin(self, *, player_y=97, body_y=97.375):
        controls = DivineEntryScopeRejections(); controls.setUp(); row = controls.stepped_fixture()
        transit = row["native_transit"]; step = transit["steps"][0]
        # The original path has already advanced beyond its initial node. These
        # reader-only positions model independent actual heights at query time.
        transit["paths"][0]["native_next_node"] = 1
        step["from"][1] = player_y
        for key, height in (("player", player_y), ("body", body_y)):
            prior = step["motion"][key]
            start = [step["from"][0], height, step["from"][2]]
            observed = motion_fixture(transit["player"], transit["body"], start,
                                      step["to"], step["coarse_node"])[key]
            for field in ("raw_block_shapes", "sweep_block_shapes", "raw_no_collision", "raw_block_clear", "support"):
                observed[field] = deepcopy(prior[field])
            step["motion"][key] = observed
        step["candidate_search"] = candidate_fixture(step)
        return row

    def test_helper_above_floor_can_make_its_own_positive_native_step(self):
        row = self.raised_origin(); body = row["native_transit"]["steps"][0]["motion"]["body"]
        self.assertEqual(-.375, body["request"][1]); self.assertEqual(.0625, body["allowed"][1])
        self.assertEqual(.4375, body["additional_step_height"])
        self.assertEqual(3, verifier.verify_transit(row)["measured_collide_steps"])

    def test_player_above_floor_is_checked_by_its_own_positive_native_step(self):
        row = self.raised_origin(player_y=97.375, body_y=97)
        self.assertEqual(.0625, row["native_transit"]["steps"][0]["motion"]["player"]["allowed"][1])
        verifier.verify_transit(row)

    def test_different_higher_origins_can_share_one_native_supported_endpoint(self):
        row = self.raised_origin(player_y=97.25, body_y=97.375)
        self.assertEqual([.1875, .0625], [row["native_transit"]["steps"][0]["motion"][key]["allowed"][1]
                                       for key in ("player", "body")])
        verifier.verify_transit(row)

    def test_small_positive_step_still_cannot_exceed_that_bodys_native_limit(self):
        row = self.raised_origin(); row["native_transit"]["steps"][0]["motion"]["body"]["max_up_step"] = .05
        with self.assertRaisesRegex(ValueError, "actual step limit"):
            verifier.verify_transit(row)

    def test_zero_upward_displacement_still_refuses_the_higher_supported_ledge(self):
        with self.assertRaisesRegex(ValueError, "supported higher endpoint cannot consume"):
            verifier.verify_transit(self.raised_origin(body_y=97.4375))

    def test_actual_downward_motion_above_the_target_does_not_count_as_an_upward_step(self):
        with self.assertRaisesRegex(ValueError, "supported higher endpoint cannot consume"):
            verifier.verify_transit(self.raised_origin(body_y=97.5))

    def test_rounding_sized_rise_cannot_turn_a_higher_ledge_into_a_positive_step(self):
        with self.assertRaisesRegex(ValueError, "supported higher endpoint cannot consume"):
            verifier.verify_transit(self.raised_origin(body_y=97.4375 - 1.0e-8))

    def test_positive_step_still_requires_the_actual_collision_surface(self):
        row = self.raised_origin(); row["native_transit"]["steps"][0]["motion"]["body"]["sweep_block_shapes"] = []
        with self.assertRaisesRegex(ValueError, "collision-shape surface"):
            verifier.verify_transit(row)

    def test_successful_positive_step_cannot_be_recorded_as_a_higher_ledge_refusal(self):
        controls = DivineEntryScopeRejections(); controls.setUp(); row = controls.later_supported_node_fixture()
        transit = row["native_transit"]; step = transit["steps"][1]
        candidate = step["candidate_search"]["candidates"][0]
        observed = motion_fixture(transit["player"], transit["body"], step["from"],
                                  [5.5, 98.0625, 2.5], candidate["coarse_node"])
        for key in ("player", "body"):
            surface = deepcopy(observed[key]["support"]["collision_shape"])
            observed[key].update(raw_block_shapes=surface, sweep_block_shapes=deepcopy(surface),
                                 raw_block_clear=False, raw_no_collision=False)
        observed["refusal"] = "native_supported_feet_above_target"
        candidate.update(motion=observed, reason=observed["refusal"])
        with self.assertRaisesRegex(ValueError, "reason contradicts its original native calculation"):
            verifier.verify_transit(row)


class DivineCapturedInitialOccupancyControls(unittest.TestCase):
    def setUp(self):
        controls = DivineEntryScopeRejections(); controls.setUp(); self.row = deepcopy(controls.primary)
        self.transit = self.row["native_transit"]; self.path = self.transit["paths"][0]; self.step = self.transit["steps"][0]
        self.path["tick"] -= 4; self.path["chunk_readiness"]["tick"] = self.path["tick"]
        # Reader-only analogue of the preserved native wait: both bodies occupied
        # the original first node at capture; only the helper moved before input.
        self.body_start = [3.6, 97, 2.6]
        self.step["motion"]["body"] = motion_fixture(self.transit["player"], self.transit["body"],
                self.body_start, self.step["to"])["body"]
        self.step["candidate_search"] = candidate_fixture(self.step)

    def reject_occupancy(self):
        with self.assertRaisesRegex(ValueError, "without both bodies occupying them"):
            verifier.verify_transit(self.row)

    def test_same_path_initial_two_body_capture_survives_a_native_readiness_wait(self):
        self.assertNotEqual(self.path["body"], self.step["motion"]["body"]["before"])
        self.assertEqual(3, verifier.verify_transit(self.row)["measured_collide_steps"])

    def test_initial_capture_requires_the_actual_helper_at_the_consumed_node(self):
        self.path["body"] = list(self.body_start); self.reject_occupancy()

    def test_initial_capture_requires_the_actual_player_at_the_consumed_node(self):
        self.path["player"] = [3.5, 97, 2.5]; self.reject_occupancy()

    def test_same_tick_changed_positions_cannot_claim_an_earlier_readiness_wait(self):
        self.path["tick"] = self.step["tick"]; self.path["chunk_readiness"]["tick"] = self.path["tick"]
        self.reject_occupancy()

    def test_future_capture_cannot_authorize_an_earlier_consumed_node(self):
        self.path["tick"] = self.step["tick"] + 1; self.path["chunk_readiness"]["tick"] = self.path["tick"]
        with self.assertRaisesRegex(ValueError, "Movement did not select the exact observed"):
            verifier.verify_transit(self.row)

    def test_another_paths_old_occupancy_cannot_replace_current_capture(self):
        later = deepcopy(self.path); later.update(path=1, tick=self.path["tick"] + 1, body=list(self.body_start))
        later["chunk_readiness"]["tick"] = later["tick"]; self.transit["paths"].append(later)
        for step in self.transit["steps"]:
            step["path"] = 1; step["candidate_search"] = candidate_fixture(step)
        self.reject_occupancy()

    def test_initial_capture_cannot_consume_a_skipped_interior_node(self):
        self.path["nodes"].insert(2, list(self.path["nodes"][0]))
        for step in self.transit["steps"][1:]:
            step["node"] += 1; step["candidate_search"] = candidate_fixture(step)
        self.reject_occupancy()

    def test_capture_clock_remains_bound_to_its_original_readiness_observation(self):
        self.path["tick"] -= 1
        with self.assertRaisesRegex(ValueError, "readiness.*time|readiness.*tick|readiness.*source"):
            verifier.verify_transit(self.row)


class DivineTransitCompiledHelperControls(unittest.TestCase):
    def setUp(self):
        self.profile = "pack-no-cities-no-transport-society-no-tacz"
        self.helpers = ("NativeDivineTransitNavigation", "NativeDivineTransitMotion", "NativeDivineTransitGround", "NativeDivineTransitSettlement")
        self.manifest = dict(source_files={"addon/src/gameTest/java/com/huntersandgates/test/" + name + ".java": "a" * 64 for name in self.helpers},
                             compiled_files={"addon/build/classes/java/gameTest-" + self.profile + "/com/huntersandgates/test/" + name + ".class": "b" * 64
                                             for name in self.helpers})
    def reject_missing(self, helper, kind):
        prefix = "addon/src/gameTest/java/com/huntersandgates/test/" if kind == "source_files" else "addon/build/classes/java/gameTest-" + self.profile + "/com/huntersandgates/test/"
        suffix = ".java" if kind == "source_files" else ".class"
        self.manifest[kind].pop(prefix + helper + suffix)
        with self.assertRaisesRegex(ValueError, "absent from its compiled proof"):
            verifier.verify_transit_sources(self.manifest, self.profile)
    def test_all_four_actual_helpers_are_required_in_the_compiled_proof(self):
        verifier.verify_transit_sources(self.manifest, self.profile)
    def test_ground_source_cannot_be_omitted(self): self.reject_missing("NativeDivineTransitGround", "source_files")
    def test_ground_compiled_class_cannot_be_omitted(self): self.reject_missing("NativeDivineTransitGround", "compiled_files")
    def test_settlement_source_cannot_be_omitted(self): self.reject_missing("NativeDivineTransitSettlement", "source_files")
    def test_settlement_compiled_class_cannot_be_omitted(self): self.reject_missing("NativeDivineTransitSettlement", "compiled_files")


def asymmetric_settlement_fixture(waiting="body"):
    """Independent synthetic evidence controls; never a native asymmetric-completion claim."""
    row = settlement_fixture(); transit = row["native_transit"]; step = transit["steps"][1]; motion = step["motion"]
    target = list(motion["physical_target"]); identity = transit[waiting]; initial = motion["initial"]
    motion["body_modes"][waiting] = "level"
    original = landing_position_fixture(identity, target, supported=True, grounded=True)
    initial[waiting + "_before"] = deepcopy(original)
    initial[waiting + "_after"] = deepcopy(original)
    initial["target_" + waiting] = deepcopy(original)
    initial["horizontal_" + waiting] = deepcopy(original)
    calculation = motion_fixture(identity, identity, target, target)[waiting]
    calculation.update(on_ground=True, support=deepcopy(original["support"]))
    motion["initial_collision"][waiting] = deepcopy(calculation)
    motion["initial_collision"].update(same_resolved_feet=False, refusal="native_bodies_resolve_different_feet")
    calculation["request_basis"] = "horizontal_original_input"
    initial["horizontal_collision_" + waiting] = calculation
    def unmoved(state):
        return dict(owner="net.minecraft.world.entity.Entity.move", mover="SELF", deferred_after_jump=False, before=deepcopy(state),
                    request=[0, 0, 0], called=False, after=deepcopy(state), reached_column=True)
    if waiting == "body": initial["body_move"] = unmoved(original)
    else:
        initial["packet"] = {}; initial["player_initial_called"] = False; step["from"] = list(target)
    step["candidate_search"]["candidates"][0][waiting] = list(target)
    for index, frame in enumerate(motion["frames"], 1):
        current = landing_position_fixture(identity, target, supported=True, grounded=True, tick=200 + index)
        physics = frame[waiting + "_physics"]
        physics["before"] = deepcopy(current); physics["after"] = deepcopy(current)
        if waiting == "body": frame["body_move"] = unmoved(current)
        else:
            frame["packet"].update(before=deepcopy(current), position=list(target), on_ground=True, after=deepcopy(current))
            frame["player_alignment"] = player_alignment_fixture(current, target, supported=True, native_grounded=True)
        frame[waiting] = deepcopy(current); frame[waiting + "_tick_distance"] = 0.
        frame[waiting + "_arrived"] = True
    motion["terminal"][waiting] = deepcopy(motion["frames"][-1][waiting])
    return row


def different_resolved_feet_fixture():
    """Both need a fall, but their original combined collision results differ, as in the retained tick87 refusal."""
    row = settlement_fixture(); transit = row["native_transit"]; step = transit["steps"][1]; motion = step["motion"]
    initial = motion["initial"]; original = list(step["from"]); original[0] += .65
    target = list(motion["physical_target"]); airborne = [target[0], original[1], target[2]]; body = transit["body"]
    before = landing_position_fixture(body, original, supported=True)
    calculation = motion_fixture(body, body, original, target)["body"]; calculation["on_ground"] = False
    motion["initial_collision"]["body"] = calculation
    motion["initial_collision"].update(same_resolved_feet=False, refusal="native_bodies_resolve_different_feet")
    initial["body_before"] = before
    initial["target_body"] = landing_position_fixture(body, target, supported=True, origin=original)
    initial["horizontal_body"] = landing_position_fixture(body, airborne, supported=False, origin=original)
    horizontal = motion_fixture(body, body, original, airborne)["body"]
    horizontal.update(request_basis="horizontal_original_input", on_ground=False, support=deepcopy(initial["horizontal_body"]["support"]))
    initial["horizontal_collision_body"] = horizontal
    initial["body_move"].update(before=deepcopy(before), request=[target[0] - original[0], 0, target[2] - original[2]])
    step["candidate_search"]["candidates"][0]["body"] = list(original)
    return row


class DivinePerBodySettlementReaderControls(unittest.TestCase):
    def setUp(self):
        self.row = asymmetric_settlement_fixture(); self.step = self.row["native_transit"]["steps"][1]; self.motion = self.step["motion"]
    def reject(self, change, message):
        change()
        with self.assertRaisesRegex(ValueError, message): verifier.verify_transit(self.row)
    def test_already_supported_helper_waits_for_the_players_actual_fall(self):
        result = verifier.verify_transit(self.row)
        self.assertEqual(1, result["measured_asymmetric_native_settlements"])
        self.assertFalse(self.motion["initial"]["body_move"]["called"])
        self.assertTrue(all(f["body_arrived"] for f in self.motion["frames"]))
        self.assertFalse(self.motion["frames"][0]["player_arrived"])
    def test_already_supported_player_waits_without_inventing_player_movement(self):
        row = asymmetric_settlement_fixture("player"); motion = row["native_transit"]["steps"][1]["motion"]
        result = verifier.verify_transit(row)
        self.assertEqual(1, result["measured_helper_only_native_settlements"])
        self.assertEqual({}, motion["initial"]["packet"])
        self.assertTrue(all(f["player_tick_distance"] == 0 for f in motion["frames"]))
    def test_different_combined_collision_results_keep_separate_original_horizontal_inputs(self):
        row = different_resolved_feet_fixture(); motion = row["native_transit"]["steps"][1]["motion"]
        result = verifier.verify_transit(row)
        self.assertEqual(1, result["measured_asymmetric_native_settlements"])
        self.assertNotEqual(motion["initial_collision"]["player"]["resolved"], motion["initial_collision"]["body"]["resolved"])
        self.assertEqual(motion["initial"]["player_after"]["position"], motion["initial"]["body_after"]["position"])
    def test_body_must_not_borrow_the_players_direction(self):
        self.reject(lambda: self.motion["body_modes"].update(body="descent"), "borrowed another body's initial height")
    def test_already_arrived_helper_cannot_borrow_the_players_higher_input(self):
        initial = self.motion["initial"]; target = list(initial["horizontal_body"]["position"])
        target[1] = initial["player_before"]["position"][1]
        initial["horizontal_body"] = landing_position_fixture(initial["body_before"]["id"], target, supported=False,
                                                              origin=initial["body_before"]["position"])
        with self.assertRaisesRegex(ValueError, "own body height and original collision context"):
            verifier.verify_transit(self.row)
    def test_arrived_helper_cannot_invent_a_jump_input(self):
        self.reject(lambda: self.motion["initial"].update(body_jump={}), "fields")
    def test_arrived_player_cannot_invent_a_nonzero_initial_packet(self):
        row = asymmetric_settlement_fixture("player"); initial = row["native_transit"]["steps"][1]["motion"]["initial"]
        initial["player_initial_called"] = True
        with self.assertRaisesRegex(ValueError, "initially arrived player invented input"):
            verifier.verify_transit(row)
    def test_a_copied_player_post_is_not_a_helper_post(self):
        self.reject(lambda: self.motion["frames"][0].update(body_physics=deepcopy(self.motion["frames"][0]["player_physics"])),
                    "another body's event owner")
    def test_relabeling_the_event_owner_does_not_relabel_the_physical_body(self):
        frame = self.motion["frames"][0]
        frame["body_physics"] = deepcopy(frame["player_physics"])
        frame["body_physics"]["event_owner"] = "net.neoforged.neoforge.event.tick.EntityTickEvent.Post"
        with self.assertRaisesRegex(ValueError, "another body or dimension"):
            verifier.verify_transit(self.row)
    def test_a_missing_helper_post_cannot_use_current_support_as_a_substitute(self):
        self.reject(lambda: self.motion["frames"][0]["body_physics"].update(after={}), "fields")
    def test_an_arrived_helper_still_needs_a_later_real_native_tick(self):
        frame = self.motion["frames"][0]
        for key in ("before", "after"): frame["body_physics"][key]["entity_tick"] = 200
        with self.assertRaisesRegex(ValueError, "did not advance beyond its own previous"):
            verifier.verify_transit(self.row)
    def test_a_new_sequence_cannot_reuse_the_previous_entity_tick(self):
        frame = self.motion["frames"][1]
        for key in ("before", "after"): frame["body_physics"][key]["entity_tick"] = 201
        with self.assertRaisesRegex(ValueError, "did not advance beyond its own previous"):
            verifier.verify_transit(self.row)
    def test_pre_and_post_must_belong_to_the_same_actual_body_tick(self):
        self.reject(lambda: self.motion["frames"][0]["body_physics"]["after"].update(entity_tick=202),
                    "did not advance beyond its own previous")
    def test_supported_posts_from_different_server_ticks_cannot_form_one_arrival(self):
        frame = self.motion["frames"][0]; frame["body_physics"]["server_tick"] -= 1
        with self.assertRaisesRegex(ValueError, "different server ticks"):
            verifier.verify_transit(self.row)
    def test_reused_paired_server_tick_cannot_gain_a_new_sequence(self):
        frame = self.motion["frames"][1]
        for key in ("player", "body"): frame[key + "_physics"]["server_tick"] -= 1
        with self.assertRaisesRegex(ValueError, "stale or future native server"):
            verifier.verify_transit(self.row)
    def test_future_paired_native_posts_cannot_be_accepted_early(self):
        frame = self.motion["frames"][0]
        for key in ("player", "body"): frame[key + "_physics"]["server_tick"] += 1
        with self.assertRaisesRegex(ValueError, "stale or future native server"):
            verifier.verify_transit(self.row)
    def test_prior_support_cannot_keep_a_helper_arrived_after_support_is_lost(self):
        frame = self.motion["frames"][-1]
        replacement = landing_position_fixture(frame["body"]["id"], frame["body"]["position"], supported=False,
                                               tick=frame["body"]["entity_tick"])
        frame["body_physics"]["after"] = deepcopy(replacement)
        frame["body_move"]["before"] = deepcopy(replacement); frame["body_move"]["after"] = deepcopy(replacement)
        frame["body"] = deepcopy(replacement)
        with self.assertRaisesRegex(ValueError, "arrival is unsupported, stale or not-yet-landed"):
            verifier.verify_transit(self.row)
    def test_terminal_pair_must_be_the_actual_last_consumed_server_tick(self):
        self.reject(lambda: self.motion["terminal"].update(physics_server_tick=self.motion["started_server_tick"]),
                    "both original bodies' later supported landing")
    def test_waiting_for_one_body_cannot_reset_the_original_clock(self):
        self.reject(lambda: self.motion.update(started_server_tick=self.motion["started_server_tick"] + 1), "admission tick")
    def test_current_body_arrival_cannot_be_copied_from_the_player(self):
        self.reject(lambda: self.motion["frames"][0].update(body_arrived=False), "arrival is unsupported, stale or not-yet-landed")


def retry_settlement_fixture(*, failing=("body",), failed_arcs=1, observed_failed_heights=None):
    """Synthetic reader evidence for interrupted arcs; never a native gameplay claim."""
    row = ascent_fixture(); transit = row["native_transit"]; step = transit["steps"][1]; motion = step["motion"]
    initial = motion["initial"]; start = motion["started_tick"]; target = motion["physical_target"]
    chest = [6.0625, 97, 2.0625, 6.9375, 97.875, 2.9375]; blocked_x = chest[0] - .3
    failed_heights = [97.41999998688698, 97.53661998465896, 97.57250758317396,
                      97.5292774288773, 97.40851187531614, 97.2117616289969, 97.0]
    if observed_failed_heights is not None:
        assert len(observed_failed_heights) == 7
        failed_heights = list(observed_failed_heights)
    normal = []; y, velocity = 97., .42
    for _ in range(32):
        y += velocity; landed = velocity < 0 and y <= target[1]
        if landed: y = target[1]
        normal.append(y); velocity = (velocity - .08) * .98
        if landed: break
    heights = {key: failed_heights * failed_arcs + normal if key in failing else list(normal) for key in ("player", "body")}
    total = max(map(len, heights.values())); assert total <= 32
    def position(key, feet, *, supported, grounded, tick, velocity):
        state = landing_position_fixture(transit[key], feet, supported=supported, grounded=grounded, tick=tick, velocity=velocity)
        if supported and feet[1] == target[1] and feet[0] == target[0]:
            state["support"].update(block="minecraft:chest", block_state="Block{minecraft:chest}", collision_shape=[list(chest)])
        return state
    previous = {key: deepcopy(initial[key + "_after"]) for key in ("player", "body")}
    arcs = {key: dict(input_number=1, tick=start, server_tick=start, entity_tick=200,
                     origin=list(previous[key]["position"]), rise_sequence=1, rise_server_tick=start + 1) for key in ("player", "body")}
    counts = {"player": 1, "body": 1}; frames = []
    for index in range(1, total + 1):
        now = start + index; observations = {}; retry_keys = set(); endpoints = {}
        for key in ("player", "body"):
            series = heights[key]; y = series[min(index, len(series)) - 1]
            failed_landing = key in failing and index <= 7 * failed_arcs and index % 7 == 0
            landed = index >= len(series); grounded = failed_landing or landed or y == 97.
            pre = deepcopy(previous[key]); pre["entity_tick"] = 200 + index
            point = [pre["position"][0], y, target[2]]
            post_velocity = [0, -.0784000015258789 if grounded else (y - pre["position"][1] - .08) * .98, 0]
            post = position(key, point, supported=grounded, grounded=grounded, tick=200 + index, velocity=post_velocity)
            observations[key] = dict(tick=now, server_tick=now,
                event_owner="net.neoforged.neoforge.event.tick." + ("PlayerTickEvent.Post" if key == "player" else "EntityTickEvent.Post"),
                sequence=index, teleport=7, before=pre, after=post)
            endpoints[key] = [target[0] if y >= target[1] else blocked_x, y, target[2]]
            if failed_landing: retry_keys.add(key)
        player_post = observations["player"]["after"]
        rewound = deepcopy(observations["player"]["before"])
        rewound["on_ground"] = player_post["on_ground"]; rewound["velocity"] = list(player_post["velocity"])
        packet = dict(owner="net.minecraft.server.network.ServerGamePacketListenerImpl.handleMovePlayer",
                      basis="observed_native_player_tick", before=rewound, position=list(player_post["position"]),
                      on_ground=player_post["on_ground"], teleport=7, called=True, returned=True, accepted=True, after=deepcopy(player_post))
        retries = {}; after_jump = {key: deepcopy(observations[key]["after"]) for key in ("player", "body")}
        for key in sorted(retry_keys):
            before = observations[key]["after"]; after = deepcopy(before); old = counts[key]; counts[key] += 1
            prior = dict(arcs[key], landing_sequence=index, landing_server_tick=now)
            jump = dict(owner="net.minecraft.world.entity.player.Player.jumpFromGround" if key == "player" else "net.minecraft.world.entity.ai.control.JumpControl.jump",
                        input_number=counts[key], before=deepcopy(before), called=True, native_jump_delay_before=0, native_jump_delay_after=0,
                        native_jumping_before=False, native_jumping_after=False)
            if key == "player":
                after["velocity"] = [0, .42, 0]
                jump.update(jump_stat_before=old, jump_stat_after=counts[key], exhaustion_before=old * .05, exhaustion_after=counts[key] * .05)
            else: jump["control_class"] = "net.minecraft.world.entity.ai.control.JumpControl"
            jump["after"] = deepcopy(after); after_jump[key] = after
            retries[key] = dict(previous_arc=prior, current_physics_sequence=index, before=deepcopy(before), native_jump_delay=0,
                                native_jumping=False, jump_delay_owner="net.minecraft.world.entity.LivingEntity.noJumpDelay", jump=jump)
            arcs[key] = dict(input_number=counts[key], tick=now, server_tick=now, entity_tick=200 + index,
                             origin=list(before["position"]), rise_sequence=index + 1, rise_server_tick=now + 1)
            endpoints[key] = list(before["position"])
        before_player = after_jump["player"]; destination = endpoints["player"]
        player_supported = destination[1] == 97.0 or destination[1] == target[1]
        alignment = player_alignment_fixture(before_player, destination, supported=player_supported,
                    native_grounded=player_post["on_ground"], desired=[target[0], destination[1], target[2]],
                    obstruction=chest if destination[1] < target[1] else None)
        alignment["deferred_after_jump"] = "player" in retries
        if destination[1] == target[1]:
            for key in ("target", "after"):
                alignment[key]["support"].update(block="minecraft:chest", block_state="Block{minecraft:chest}", collision_shape=[list(chest)])
            alignment["collision"]["support"] = deepcopy(alignment["target"]["support"])
            if alignment["called"]: alignment["packet"]["after"] = deepcopy(alignment["after"])
        body_before = after_jump["body"]; body_end = endpoints["body"]
        request = [0, 0, 0] if "body" in retries else [target[0] - body_before["position"][0], 0, target[2] - body_before["position"][2]]
        called = any(v != 0 for v in request)
        body_after = (position("body", body_end, supported=body_end[1] in (97., target[1]),
                               grounded=body_before["on_ground"] and not called, tick=200 + index, velocity=body_before["velocity"])
                      if called else deepcopy(body_before))
        body_move = dict(owner="net.minecraft.world.entity.Entity.move", mover="SELF", deferred_after_jump="body" in retries,
                         before=deepcopy(body_before), request=request, called=called, after=deepcopy(body_after),
                         reached_column=all(body_after["position"][i] == target[i] for i in (0, 2)))
        player_after = alignment["after"]
        arrivals = {key: observations[key]["after"]["on_ground"] and observations[key]["after"]["supported"]
                    and observations[key]["after"]["position"][1] == target[1] for key in ("player", "body")}
        frames.append(dict(tick=now, server_tick=now, player_physics=observations["player"], body_physics=observations["body"],
                           packet=packet, jump_retries=retries, player_alignment=alignment, body_move=body_move,
                           player=deepcopy(player_after), body=deepcopy(body_after), player_arrived=arrivals["player"], body_arrived=arrivals["body"],
                           terminal=all(arrivals.values()), ground_current=deepcopy(motion["initial_collision"]["ground"]),
                           player_tick_distance=math.dist(previous["player"]["position"], player_post["position"]) + math.dist(player_post["position"], player_after["position"]),
                           body_tick_distance=math.dist(previous["body"]["position"], observations["body"]["after"]["position"])
                                              + math.dist(observations["body"]["after"]["position"], body_after["position"])))
        previous = {"player": deepcopy(player_after), "body": deepcopy(body_after)}
    assert frames[-1]["terminal"]
    finished = frames[-1]["tick"]; motion.update(frames=frames, jump_input_counts=counts,
        terminal=dict(tick=finished, server_tick=finished, physics_server_tick=finished,
                      player=deepcopy(frames[-1]["player"]), body=deepcopy(frames[-1]["body"])))
    step["tick"] = finished; step["node_readiness"] = readiness_fixture(step["coarse_node"], finished)
    step["retained_route_chunks"]["target"] = readiness_fixture(transit["paths"][0]["target"], finished)
    following = transit["steps"][2]; following["tick"] = finished + 1
    following["node_readiness"] = readiness_fixture(following["coarse_node"], finished + 1)
    following["retained_route_chunks"]["target"] = readiness_fixture(transit["paths"][0]["target"], finished + 1)
    following["candidate_search"] = candidate_fixture(following)
    return row


class DivineNativeJumpRetryReaderControls(unittest.TestCase):
    def setUp(self):
        self.row = retry_settlement_fixture(); self.motion = self.row["native_transit"]["steps"][1]["motion"]
        self.frame = next(f for f in self.motion["frames"] if f["jump_retries"]); self.retry = self.frame["jump_retries"]["body"]
    def reject(self, change, message):
        change()
        with self.assertRaisesRegex(ValueError, message): verifier.verify_transit(self.row)
    def test_original_helper_retry_consumes_one_ended_arc_then_later_lands(self):
        result = verifier.verify_transit(self.row)
        self.assertEqual(1, result["measured_native_jump_retries"])
        self.assertEqual(1, result["measured_native_retry_settlements"])
        self.assertEqual(1, result["measured_asymmetric_native_settlements"])
        self.assertFalse(self.frame["body_move"]["called"])
        self.assertTrue(self.frame["body_move"]["deferred_after_jump"])
    def test_original_player_retry_preserves_the_native_result_before_new_input(self):
        row = retry_settlement_fixture(failing=("player",)); result = verifier.verify_transit(row)
        self.assertEqual(1, result["measured_native_jump_retries"])
        frame = next(f for f in row["native_transit"]["steps"][1]["motion"]["frames"] if f["jump_retries"])
        self.assertEqual(frame["packet"]["after"], frame["jump_retries"]["player"]["before"])
        self.assertEqual(frame["jump_retries"]["player"]["jump"]["after"], frame["player_alignment"]["before"])
        self.assertNotEqual(frame["packet"]["after"]["velocity"], frame["player_alignment"]["before"]["velocity"])
    def test_three_total_inputs_per_body_still_fit_the_original_pending_bound(self):
        row = retry_settlement_fixture(failing=("player", "body"), failed_arcs=2)
        result = verifier.verify_transit(row)
        self.assertEqual(4, result["measured_native_jump_retries"])
        self.assertEqual(dict(player=3, body=3), row["native_transit"]["steps"][1]["motion"]["jump_input_counts"])
    def test_a_valid_ordinary_ascent_reports_zero_retry_coverage(self):
        result = verifier.verify_transit(ascent_fixture())
        self.assertEqual(0, result["measured_native_jump_retries"])
        self.assertEqual(0, result["measured_native_retry_settlements"])
    def test_a_claimed_arc_cannot_replace_missing_actual_upward_motion(self):
        row = retry_settlement_fixture(observed_failed_heights=[97.] * 7)
        frames = row["native_transit"]["steps"][1]["motion"]["frames"]
        self.assertTrue(all(frame["body_physics"]["after"]["position"][1] == 97. for frame in frames[:7]))
        with self.assertRaisesRegex(ValueError, "own unconsumed actual rise and later failed landing"):
            verifier.verify_transit(row)
    def test_actual_rise_without_a_later_native_landing_cannot_authorize_retry(self):
        first = self.motion["frames"][0]
        self.assertFalse(first["body_physics"]["after"]["on_ground"])
        first["jump_retries"]["body"] = deepcopy(self.retry)
        with self.assertRaisesRegex(ValueError, "own unconsumed actual rise and later failed landing"):
            verifier.verify_transit(self.row)
    def test_previously_arrived_body_cannot_retry_while_its_companion_finishes(self):
        row = retry_settlement_fixture(failed_arcs=2); frames = row["native_transit"]["steps"][1]["motion"]["frames"]
        later = [frame for frame in frames if frame["jump_retries"]][-1]
        self.assertTrue(any(frame["player_arrived"] for frame in frames if frame["tick"] < later["tick"]))
        later["jump_retries"]["player"] = deepcopy(later["jump_retries"]["body"])
        with self.assertRaisesRegex(ValueError, "already-arrived body"):
            verifier.verify_transit(row)
    def test_three_actual_failed_arcs_cannot_authorize_a_fourth_total_input(self):
        row = retry_settlement_fixture(failed_arcs=3)
        frames = row["native_transit"]["steps"][1]["motion"]["frames"]
        self.assertLessEqual(len(frames), 32)
        self.assertEqual([2, 3, 4], [frame["jump_retries"]["body"]["jump"]["input_number"]
                                   for frame in frames if frame["jump_retries"]])
        with self.assertRaisesRegex(ValueError, "exceeds the input cap"):
            verifier.verify_transit(row)
    def test_native_jump_delay_cannot_be_nonzero(self):
        self.reject(lambda: self.retry.update(native_jump_delay=1), "native jump-delay admission")
    def test_native_jump_delay_cannot_be_a_boolean(self):
        self.reject(lambda: self.retry.update(native_jump_delay=False), "integer")
    def test_missing_native_jump_delay_is_not_zero(self):
        self.reject(lambda: self.retry.pop("native_jump_delay"), "fields")
    def test_jump_delay_owner_cannot_be_a_fixture_counter(self):
        self.reject(lambda: self.retry.update(jump_delay_owner="fixture.retryReady"), "native jump-delay admission")
    def test_jump_call_cannot_reset_its_recorded_native_delay(self):
        self.reject(lambda: self.retry["jump"].update(native_jump_delay_before=3), "actually observed native delay")
    def test_previous_arc_cannot_belong_to_another_input(self):
        self.reject(lambda: self.retry["previous_arc"].update(input_number=2), "borrowed, replayed or replaced")
    def test_previous_arc_cannot_borrow_another_body_height(self):
        self.reject(lambda: self.retry["previous_arc"]["origin"].__setitem__(1, 96.), "borrowed, replayed or replaced")
    def test_a_claimed_rise_must_be_the_original_observed_event(self):
        self.reject(lambda: self.retry["previous_arc"].update(rise_sequence=2), "borrowed, replayed or replaced")
    def test_landing_cannot_be_the_same_event_as_the_rise(self):
        self.reject(lambda: self.retry["previous_arc"].update(landing_sequence=1), "borrowed, replayed or replaced")
    def test_retry_cannot_reuse_a_prior_body_post(self):
        self.reject(lambda: self.retry.update(current_physics_sequence=1), "borrowed, replayed or replaced")
    def test_retry_needs_its_current_body_grounded(self):
        self.reject(lambda: self.retry["before"].update(on_ground=False), "current genuine supported landing")
    def test_retry_needs_its_own_actual_current_support(self):
        before = self.retry["before"]
        replacement = landing_position_fixture(before["id"], before["position"], supported=False, grounded=True,
                                               tick=before["entity_tick"], velocity=before["velocity"])
        self.reject(lambda: self.retry.update(before=replacement), "current genuine supported landing")
    def test_current_supported_target_is_not_a_failed_landing(self):
        self.retry["before"] = deepcopy(self.motion["frames"][-1]["body"])
        self.retry["before"]["entity_tick"] = self.frame["body_physics"]["after"]["entity_tick"]
        self.retry["before"]["on_ground"] = True
        with self.assertRaisesRegex(ValueError, "current genuine supported landing"):
            verifier.verify_transit(self.row)
    def test_retry_does_not_authorize_an_extra_horizontal_move_that_clears_ground(self):
        self.reject(lambda: self.frame["body_move"].update(deferred_after_jump=False), "post-jump wait")
    def test_helper_alignment_must_start_after_its_exact_retry_input(self):
        replacement = deepcopy(self.frame["body_move"]["before"])
        replacement["velocity"][0] = .25
        self.frame["body_move"]["before"] = deepcopy(replacement)
        self.frame["body_move"]["after"] = deepcopy(replacement)
        self.frame["body"] = deepcopy(replacement)
        with self.assertRaisesRegex(ValueError, "own actually issued retry input"):
            verifier.verify_transit(self.row)
    def test_an_uncalled_original_jump_is_not_a_retry(self):
        self.reject(lambda: self.retry["jump"].update(called=False), "original grounded jump input")
    def test_retry_cannot_add_vertical_position_to_its_original_input(self):
        after = self.retry["jump"]["after"]; old = after["position"]
        replacement = landing_position_fixture(after["id"], [old[0], old[1] + .1, old[2]], supported=True, grounded=True,
                                               tick=after["entity_tick"], velocity=after["velocity"])
        self.reject(lambda: self.retry["jump"].update(after=replacement), "feet adjustment")
    def test_capped_input_number_cannot_be_four(self):
        self.reject(lambda: self.retry["jump"].update(input_number=4), "integer")
    def test_input_limit_cannot_be_extended(self):
        self.reject(lambda: self.motion.update(max_jump_inputs_per_body=4), "input cap cannot be extended")
    def test_a_retry_cannot_be_omitted_from_the_original_input_count(self):
        self.reject(lambda: self.motion["jump_input_counts"].update(body=1), "omit or duplicate")
    def test_consumed_arc_cannot_authorize_the_second_retry(self):
        row = retry_settlement_fixture(failed_arcs=2); motion = row["native_transit"]["steps"][1]["motion"]
        entries = [f["jump_retries"]["body"] for f in motion["frames"] if f["jump_retries"]]
        entries[1]["previous_arc"] = deepcopy(entries[0]["previous_arc"])
        with self.assertRaisesRegex(ValueError, "borrowed, replayed or replaced"):
            verifier.verify_transit(row)
    def test_player_retry_cannot_replace_the_original_native_result_packet(self):
        row = retry_settlement_fixture(failing=("player",)); motion = row["native_transit"]["steps"][1]["motion"]
        frame = next(f for f in motion["frames"] if f["jump_retries"])
        frame["packet"]["after"] = deepcopy(frame["jump_retries"]["player"]["jump"]["after"])
        with self.assertRaisesRegex(ValueError, "preceded or replaced"):
            verifier.verify_transit(row)
    def test_player_alignment_must_start_after_the_actual_retry_input(self):
        row = retry_settlement_fixture(failing=("player",)); motion = row["native_transit"]["steps"][1]["motion"]
        frame = next(f for f in motion["frames"] if f["jump_retries"])
        frame["player_alignment"]["before"] = deepcopy(frame["packet"]["after"])
        with self.assertRaisesRegex(ValueError, "actually accepted native result"):
            verifier.verify_transit(row)


class DivineHallPhaseRejections(unittest.TestCase):
    def setUp(self):
        self.row, self.controls = entry_fixture()
        self.row["native_entry_combat"] = hall_fixture(self.row, paid=True)
        self.phase = self.row["native_entry_combat"]
    def verify(self): return verifier.verify_entry_controls(self.row, self.controls)
    def reject(self, change):
        change()
        with self.assertRaises(ValueError): self.verify()
    def test_real_hall_payments_remain_distinct_from_nine_controlled_boss_payments(self):
        result = self.verify()
        self.assertEqual(9, result["distinct_paid_casts"])
        self.assertEqual(1, result["native_entry_combat_scope"]["marker"]["hall_paid_casts"])
        self.assertEqual(1, result["native_entry_combat_scope"]["marker"]["actual_hall_damage_events"])
    def test_layout_without_a_natural_hall_cast_is_not_fabricated_coverage(self):
        self.row["native_entry_combat"] = hall_fixture(self.row)
        self.assertEqual(0, self.verify()["native_entry_combat_scope"]["marker"]["hall_paid_casts"])
    def test_original_fatigue_recovery_is_retained_during_the_wait(self):
        self.phase["actors"][0]["at_hold"]["fatigue"] = 50
        self.phase["actors"][0]["at_drain"]["fatigue"] = 49
        self.verify()
    def companion_payment(self):
        actor = self.phase["actors"][1]; paid = deepcopy(self.phase["payments"][0]); at = self.phase["held_tick"]
        paid.update(id=str(uuid.uuid5(uuid.UUID(actor["body"]), "later_actual_cast")), body=actor["body"],
                    holder="NATIVE_HUNTER:" + actor["hunter"], cast_session=actor["cast_session"], tick=at,
                    authority="NONE", phase="residual_wait")
        after = paid["original_state_after"]
        after.update(tick=at, body=actor["body"], hunter=actor["hunter"], authority="NONE", no_ai=False,
                     power_hunter=actor["hunter"], native_ready=at + 10, power_ready=at + 10, cooldowns={"divine_energy_1": at + 100})
        after["observer_session"] = actor["cast_session"]
        after["runtime"].update(session=actor["cast_session"], hunter=actor["hunter"])
        actor["at_drain"].update(skills_used=1, native_ready=at + 10, power_ready=at + 10, cooldowns=after["cooldowns"].copy())
        self.phase["payments"].append(paid); return paid
    @staticmethod
    def later_binding(actor, paid, source="native_frame_audience"):
        before = deepcopy(paid["original_state_after"])
        before.update(observer_session="", skills_used=actor["initial"]["skills_used"], fatigue=0, last_skill="", last_skill_type=0,
                      native_ready=0, power_ready=0, cooldowns={})
        actor.update(session_bound=True, cast_session=paid["cast_session"], watch_started_tick=paid["tick"], watch_started_at=source)
        binding = dict(tick=paid["tick"], source=source, body=actor["body"], hunter=actor["hunter"], session=paid["cast_session"],
                       holder="NATIVE_HUNTER:" + actor["hunter"], native_owner_same=True,
                       runtime_owner_unchanged_after_watch=True, original_state=before)
        if source == "native_frame_audience":
            binding.update(frame_session=paid["cast_session"], frame_holder=binding["holder"], frame_owner_same=True)
        actor["session_binding"] = binding
    def test_eligible_companion_may_make_a_real_recorded_cast_during_residual_wait(self):
        self.companion_payment()
        self.assertEqual(2, self.verify()["native_entry_combat_scope"]["marker"]["hall_paid_casts"])
    def test_selected_held_actor_cannot_borrow_companions_residual_wait(self):
        self.reject(lambda: self.phase["payments"][0].update(phase="residual_wait", tick=self.phase["held_tick"]))
    def test_companion_payment_after_hold_cannot_be_mislabeled_as_navigation(self):
        paid = self.companion_payment()
        def change():
            paid["phase"] = "navigation"; paid["tick"] += 1; paid["original_state_after"]["tick"] += 1
        self.reject(change)
    def test_companion_new_cooldown_cannot_be_omitted_from_final_native_owner(self):
        self.companion_payment()
        self.reject(lambda: self.phase["actors"][1]["at_drain"].update(cooldowns={}))
    def test_missing_phase_is_not_silently_omitted(self):
        self.reject(lambda: self.row.pop("native_entry_combat"))
    def test_an_earlier_hall_payment_cannot_be_reused_as_boss_measurement(self):
        self.reject(lambda: self.phase["payments"][0].update(id=self.row["paid_casts"][0]["id"]))
    def test_hall_identity_cannot_cross_original_instances(self):
        self.reject(lambda: self.phase.update(instance=self.controls["gate"]["instance"]))
    def test_early_boss_hold_cannot_disable_original_hall_decisions(self):
        self.reject(lambda: self.phase["actors"][0]["at_hold"].update(native_ready=2**63 - 1))
    def test_initially_held_hunter_is_not_ordinary_hall_combat(self):
        self.reject(lambda: self.phase["actors"][0]["initial"].update(native_ready=2**63 - 1))
    def test_a_late_observer_cannot_reconstruct_first_native_tick(self):
        self.reject(lambda: self.phase["actors"][0].update(first_entity_tick=2))
    def test_hall_payment_cannot_cross_native_sessions(self):
        self.reject(lambda: self.phase["payments"][0].update(cast_session=self.phase["actors"][1]["cast_session"]))
    def test_foreign_hall_source_cannot_use_selected_native_profile(self):
        self.reject(lambda: self.phase["payments"][0].update(body=self.phase["actors"][1]["body"]))
    def test_original_cooldowns_cannot_be_reset_at_the_hold(self):
        def change():
            for state in ("at_hold", "at_drain"): self.phase["actors"][0][state]["cooldowns"] = {}
        self.reject(change)
    def test_original_cooldowns_cannot_be_reset_while_draining(self):
        self.reject(lambda: self.phase["actors"][0]["at_drain"].update(power_ready=0))
    def test_hall_receipt_cannot_borrow_future_policy_revision(self):
        self.reject(lambda: self.phase["payments"][0].update(policy_revision=self.row["paid_casts"][0]["policy_revision"] + 1))
    def test_effect_unload_is_not_natural_completion(self):
        self.reject(lambda: self.phase["effects"][0].update(removal="UNLOADED_TO_CHUNK"))
    def test_effect_still_alive_after_drain_is_not_completion(self):
        self.reject(lambda: self.phase["effects"][0].update(ended_tick=self.phase["drained_tick"] + 1))
    def test_original_effect_cannot_borrow_later_boss_receipt(self):
        self.reject(lambda: self.phase["effects"][0].update(cast=self.row["paid_casts"][0]["id"]))
    def test_duplicate_original_effect_is_rejected(self):
        self.reject(lambda: self.phase["effects"].append(deepcopy(self.phase["effects"][0])))
    def test_native_residual_owner_must_reach_zero(self):
        self.reject(lambda: self.phase["residuals"][-1]["counts"][0].update(timed=1))
    def test_no_party_member_can_be_omitted_from_residual_checks(self):
        self.reject(lambda: self.phase["residuals"][-1]["counts"].pop())
    def test_party_residuals_cannot_duplicate_a_different_owner(self):
        self.reject(lambda: self.phase["residuals"][-1]["counts"][1].update(body=self.phase["actors"][0]["body"]))
    def test_unobserved_dead_actor_is_not_an_actual_hall_outcome(self):
        self.reject(lambda: self.phase["outcomes"][0]["target"].update(current_loaded_object=False))
    def test_missing_native_provenance_is_not_a_typed_nonempty_value(self):
        self.reject(lambda: self.phase["payments"][0]["current_native_target"].update(slr_dungeon_instance_type=0))
    def test_death_cancellation_cannot_be_inferred_from_a_damage_label(self):
        def change():
            outcome = self.phase["outcomes"][0]; outcome["kind"] = "death"
        self.reject(change)
    def test_true_cancelled_death_is_not_counted_as_an_uncancelled_death(self):
        outcome = self.phase["outcomes"][0]; outcome.pop("damage"); outcome.update(kind="death", cancelled=True)
        self.assertEqual(0, self.verify()["native_entry_combat_scope"]["marker"]["actual_uncancelled_hall_death_events"])
    def test_native_counter_change_is_required_for_each_typed_payment(self):
        self.reject(lambda: self.phase["payments"][0]["original_state_after"].update(skills_used=0))
    def test_live_hall_phase_cannot_be_hidden_by_future_drain_tick(self):
        self.reject(lambda: self.phase.update(drained_tick=self.row["paid_casts"][0]["tick"] + 1))
    def test_earned_first_leg_cannot_borrow_later_complete_authority(self):
        row, _ = fixture()
        row["encounters"][0]["native_entry_combat"] = hall_fixture(row["encounters"][0], "COMPLETE", paid=True)
        with self.assertRaisesRegex(ValueError, "later Authority"):
            verifier.verify_evidence(row)

    @staticmethod
    def absent_power(state):
        state["power_present"] = False; state["authority"] = "NONE"
        state["runtime"] = dict(present=False); state["observer_session"] = ""
        for key in ("power_hunter", "power_family", "power_families", "power_ready", "cooldowns"):
            state.pop(key, None)

    def absent_companion(self):
        actor = self.phase["actors"][1]
        actor["admission"]["controlled_profile"] = False
        actor["watch_started_tick"] = -1; actor["watch_started_at"] = ""
        actor.update(cast_session="", session_bound=False, session_binding={})
        for key in ("initial", "at_hold", "at_drain"): self.absent_power(actor[key])
        return actor

    def test_original_roster_companion_may_be_outside_the_controlled_fixture_profiles(self):
        self.phase["actors"][1]["admission"]["controlled_profile"] = False
        self.assertEqual(1, self.verify()["native_entry_combat_scope"]["marker"]["native_unprepared_companions"])

    def test_original_companion_without_addon_powers_remains_explicitly_absent(self):
        self.absent_companion()
        proof = self.verify()["native_entry_combat_scope"]["marker"]
        self.assertEqual(1, proof["initially_absent_addon_power_companions"])
        self.assertEqual(1, proof["hall_paid_casts"])

    def test_original_no_power_companion_damage_is_not_an_addon_payment(self):
        actor = self.absent_companion()
        hit = deepcopy(self.phase["outcomes"][0]); hit.update(sequence=1, source=actor["body"])
        self.phase["outcomes"].append(hit)
        proof = self.verify()["native_entry_combat_scope"]["marker"]
        self.assertEqual(2, proof["actual_hall_damage_events"]); self.assertEqual(1, proof["hall_paid_casts"])

    def test_absent_power_cannot_be_reported_as_a_zero_cooldown_owner(self):
        actor = self.absent_companion()
        self.reject(lambda: actor["initial"].update(power_ready=0, cooldowns={}))

    def test_selected_divine_actor_cannot_use_companion_power_absence(self):
        self.reject(lambda: self.absent_power(self.phase["actors"][0]["initial"]))

    def test_canonical_native_companion_cannot_borrow_another_profiles_power(self):
        self.reject(lambda: self.phase["actors"][1]["initial"].update(power_hunter=self.row["hunter"]))

    def test_a_seeded_name_does_not_replace_the_canonical_native_owner_check(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(canonical_profile=False))

    def test_a_copied_body_profile_does_not_replace_actual_native_roster_membership(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(live_profile_rows=0))

    def test_duplicate_native_body_rows_do_not_authenticate_one_matching_profile(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(body_rows=2))

    def test_native_companion_cannot_borrow_a_different_active_party(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(party=self.controls["gate"]["instance"]))

    def test_original_first_tick_cannot_be_reconstructed_at_a_later_body_tick(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(body_tick=2))

    def test_native_tag_defaults_are_not_typed_helper_admission(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(raid_helper_type=0))

    def test_matching_text_cannot_replace_an_actual_native_owner_uuid(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(owner_uuid_present=False))

    def test_helper_admission_cannot_borrow_a_previous_native_instance(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(instance=self.controls["gate"]["instance"]))

    def test_native_roster_capture_count_cannot_be_reused_for_another_body(self):
        self.reject(lambda: self.phase["actors"][1]["admission"].update(capacity_before=0))

    def test_existing_addon_owner_requires_the_first_real_observation_watch(self):
        self.reject(lambda: self.phase["actors"][1].update(watch_started_tick=-1, watch_started_at=""))

    def test_first_native_managed_call_can_observe_original_later_family_assignment(self):
        paid = self.companion_payment(); actor = self.phase["actors"][1]
        self.absent_power(actor["initial"]); self.absent_power(actor["at_hold"])
        self.later_binding(actor, paid)
        actor["admission"]["controlled_profile"] = False
        self.assertEqual(2, self.verify()["native_entry_combat_scope"]["marker"]["hall_paid_casts"])

    def test_actual_managed_payment_cannot_precede_its_watch(self):
        paid = self.companion_payment(); actor = self.phase["actors"][1]
        self.absent_power(actor["initial"]); self.absent_power(actor["at_hold"])
        self.later_binding(actor, paid)
        def change():
            actor["watch_started_tick"] += 1; actor["session_binding"]["tick"] += 1
            actor["session_binding"]["original_state"]["tick"] += 1
        self.reject(change)

    def test_later_managed_watch_cannot_claim_the_first_entity_tick(self):
        paid = self.companion_payment(); actor = self.phase["actors"][1]
        self.absent_power(actor["initial"]); self.absent_power(actor["at_hold"])
        self.later_binding(actor, paid)
        def change():
            actor["watch_started_at"] = "first_entity_pre"; actor["session_binding"]["source"] = "first_entity_pre"
            for key in ("frame_session", "frame_holder", "frame_owner_same"): actor["session_binding"].pop(key)
        self.reject(change)

    def test_actual_companion_payment_requires_a_present_native_power_owner(self):
        paid = self.companion_payment()
        self.reject(lambda: self.absent_power(paid["original_state_after"]))

    def test_original_other_family_companion_payment_is_separate_from_divine_measurements(self):
        paid = self.companion_payment(); actor = self.phase["actors"][1]
        paid.update(ability="fire_1", ability_family="fire")
        for state in (actor["initial"], actor["session_binding"]["original_state"], actor["at_hold"], actor["at_drain"], paid["original_state_after"]):
            state.update(power_family="fire", power_families=["fire"])
            state["runtime"]["family"] = "fire"
            if state["cooldowns"]: state["cooldowns"] = {"fire_1": next(iter(state["cooldowns"].values()))}
        proof = self.verify()
        self.assertEqual(9, proof["distinct_paid_casts"])
        self.assertEqual(2, proof["native_entry_combat_scope"]["marker"]["hall_paid_casts"])

    def test_other_family_companion_cannot_borrow_an_unowned_portfolio(self):
        paid = self.companion_payment()
        self.reject(lambda: paid.update(ability="fire_1", ability_family="fire"))

    def test_selected_divine_measurement_owner_cannot_use_other_family_hall_payments(self):
        self.reject(lambda: self.phase["payments"][0].update(ability="fire_1", ability_family="fire"))

    def test_a_companion_cannot_reuse_the_selected_actors_payment_identity(self):
        paid = self.companion_payment()
        self.reject(lambda: paid.update(id=self.phase["payments"][0]["id"]))


class DivineHallSessionRejections(unittest.TestCase):
    """Observer binding controls only; these do not establish a native runtime or gameplay receipt."""
    setUp = DivineHallPhaseRejections.setUp
    verify = DivineHallPhaseRejections.verify
    reject = DivineHallPhaseRejections.reject
    companion_payment = DivineHallPhaseRejections.companion_payment
    absent_power = staticmethod(DivineHallPhaseRejections.absent_power)
    absent_companion = DivineHallPhaseRejections.absent_companion
    later_binding = staticmethod(DivineHallPhaseRejections.later_binding)

    def unbound_power_owner(self, *, no_ai=True):
        actor = self.phase["actors"][1]
        actor.update(cast_session="", session_bound=False, session_binding={}, watch_started_tick=-1, watch_started_at="")
        for key in ("initial", "at_hold", "at_drain"):
            actor[key].update(no_ai=no_ai, observer_session="", runtime=dict(present=False))
        return actor

    def later_frame(self):
        paid = self.companion_payment(); actor = self.phase["actors"][1]
        self.absent_power(actor["initial"]); self.absent_power(actor["at_hold"])
        self.later_binding(actor, paid)
        return actor, paid

    def test_two_absent_companions_have_no_duplicate_or_manufactured_session(self):
        self.absent_companion(); actor = self.phase["actors"][2]
        actor.update(cast_session="", session_bound=False, session_binding={}, watch_started_tick=-1, watch_started_at="")
        for key in ("initial", "at_hold", "at_drain"): self.absent_power(actor[key])
        proof = self.verify()["native_entry_combat_scope"]["marker"]
        self.assertEqual(2, proof["unbound_native_companions"])
        self.assertEqual(2, proof["initially_absent_addon_power_companions"])

    def test_present_power_with_native_no_ai_does_not_create_a_runtime(self):
        self.unbound_power_owner()
        self.assertEqual(1, self.verify()["native_entry_combat_scope"]["marker"]["unbound_native_companions"])

    def test_eligible_body_without_native_state_remains_unbound(self):
        self.unbound_power_owner(no_ai=False)
        self.assertEqual(1, self.verify()["native_entry_combat_scope"]["marker"]["unbound_native_companions"])

    def test_existing_ineligible_state_is_observed_without_adopting_it(self):
        actor = self.unbound_power_owner()
        raw = dict(present=True, session=str(uuid.uuid4()), family=verifier.FAMILY, hunter=actor["hunter"],
                   current=True, retiring=False, eligible=False)
        for key in ("initial", "at_hold", "at_drain"): actor[key]["runtime"] = deepcopy(raw)
        self.assertEqual(1, self.verify()["native_entry_combat_scope"]["marker"]["unbound_native_companions"])

    def test_initial_absence_cannot_contain_a_generated_uuid(self):
        actor = self.absent_companion()
        self.reject(lambda: actor.update(cast_session=str(uuid.uuid4())))

    def test_unbound_actor_cannot_keep_a_watch(self):
        actor = self.absent_companion()
        self.reject(lambda: actor.update(watch_started_tick=actor["first_tick"], watch_started_at="first_entity_pre"))

    def test_unbound_actor_cannot_keep_a_binding_record(self):
        binding = deepcopy(self.phase["actors"][1]["session_binding"]); actor = self.absent_companion()
        self.reject(lambda: actor.update(session_binding=binding))

    def test_unbound_is_not_a_numeric_flag(self):
        actor = self.absent_companion()
        self.reject(lambda: actor.update(session_bound=0))

    def test_absent_runtime_cannot_be_a_zero_value_state(self):
        actor = self.absent_companion()
        self.reject(lambda: actor["initial"]["runtime"].update(session="", family="", hunter="", current=False, retiring=False, eligible=False))

    def test_initial_capture_does_not_already_own_the_watch(self):
        actor = self.phase["actors"][1]
        self.reject(lambda: actor["initial"].update(observer_session=actor["cast_session"]))

    def test_first_pre_watch_cannot_create_its_missing_runtime(self):
        actor = self.phase["actors"][1]
        def change():
            actor["initial"]["runtime"] = dict(present=False)
            actor["session_binding"]["original_state"] = deepcopy(actor["initial"])
        self.reject(change)

    def test_watch_must_leave_the_exact_runtime_owner_unchanged(self):
        self.reject(lambda: self.phase["actors"][1]["session_binding"].update(runtime_owner_unchanged_after_watch=False))

    def test_binding_cannot_borrow_another_native_profile(self):
        self.reject(lambda: self.phase["actors"][1]["session_binding"].update(hunter=self.row["hunter"]))

    def test_binding_cannot_use_the_body_as_the_native_holder(self):
        actor = self.phase["actors"][1]
        self.reject(lambda: actor["session_binding"].update(holder="ENTITY_HUNTER:" + actor["body"]))

    def test_no_ai_runtime_cannot_be_labeled_eligible_for_a_watch(self):
        actor = self.phase["actors"][1]
        def change():
            actor["initial"]["no_ai"] = True
            actor["session_binding"]["original_state"] = deepcopy(actor["initial"])
        self.reject(change)

    def test_nonselected_no_ai_revocation_before_hold_is_not_hall_acceptance(self):
        actor = self.phase["actors"][1]
        def change():
            actor["at_hold"]["no_ai"] = True
            actor["at_hold"]["runtime"]["eligible"] = False
        with self.assertRaisesRegex(ValueError, "observed bound session lost"):
            change()
            self.verify()

    def test_nonselected_no_ai_revocation_before_drain_is_not_hall_acceptance(self):
        actor = self.phase["actors"][1]
        def change():
            actor["at_drain"]["no_ai"] = True
            actor["at_drain"]["runtime"]["eligible"] = False
        with self.assertRaisesRegex(ValueError, "observed bound session lost"):
            change()
            self.verify()

    def test_retiring_runtime_cannot_be_labeled_current(self):
        self.reject(lambda: self.phase["actors"][1]["at_drain"]["runtime"].update(retiring=True))

    def test_current_runtime_cannot_belong_to_another_hunter(self):
        self.reject(lambda: self.phase["actors"][1]["at_drain"]["runtime"].update(hunter=self.row["hunter"]))

    def test_bound_session_cannot_rebind_after_original_retirement(self):
        self.reject(lambda: self.phase["actors"][1]["at_drain"]["runtime"].update(session=str(uuid.uuid4())))

    def test_bound_runtime_cannot_be_erased_at_drain(self):
        self.reject(lambda: self.phase["actors"][1]["at_drain"].update(runtime=dict(present=False)))

    def test_bound_runtime_cannot_become_unbound_again(self):
        self.reject(lambda: self.phase["actors"][1]["at_drain"].update(observer_session=""))

    def test_bound_native_owner_cannot_lose_eligibility_then_claim_completion(self):
        self.reject(lambda: self.phase["actors"][1]["at_drain"]["runtime"].update(eligible=False))

    def test_bound_original_state_family_cannot_change_in_place(self):
        actor = self.phase["actors"][1]
        def change():
            actor["at_drain"].update(power_family="fire", power_families=["fire"])
            actor["at_drain"]["runtime"]["family"] = "fire"
        self.reject(change)

    def test_actual_frame_can_bind_a_genuinely_later_runtime_once(self):
        self.later_frame()
        proof = self.verify()["native_entry_combat_scope"]["marker"]
        self.assertEqual(1, proof["later_native_runtime_bindings"])
        self.assertEqual(2, proof["hall_paid_casts"])

    def test_later_pre_can_observe_a_runtime_created_by_an_original_owner(self):
        actor, paid = self.later_frame()
        self.later_binding(actor, paid, "entity_tick_pre")
        self.assertEqual(1, self.verify()["native_entry_combat_scope"]["marker"]["later_native_runtime_bindings"])

    def test_actual_frame_session_cannot_be_substituted(self):
        actor, _ = self.later_frame()
        self.reject(lambda: actor["session_binding"].update(frame_session=str(uuid.uuid4())))

    def test_actual_frame_holder_cannot_be_substituted(self):
        actor, _ = self.later_frame()
        self.reject(lambda: actor["session_binding"].update(frame_holder="NATIVE_HUNTER:" + self.row["hunter"]))

    def test_actual_frame_native_owner_must_be_the_captured_object(self):
        actor, _ = self.later_frame()
        self.reject(lambda: actor["session_binding"].update(frame_owner_same=False))

    def test_managed_head_before_session_acquisition_is_not_the_new_frame_seam(self):
        actor, _ = self.later_frame()
        self.reject(lambda: actor.update(watch_started_at="managed_cast_head"))

    def test_actual_frame_cannot_omit_its_passed_session(self):
        actor, _ = self.later_frame()
        self.reject(lambda: actor["session_binding"].pop("frame_session"))

    def test_a_pre_hook_cannot_claim_unobserved_frame_arguments(self):
        actor = self.phase["actors"][1]
        self.reject(lambda: actor["session_binding"].update(frame_session=actor["cast_session"], frame_holder=actor["session_binding"]["holder"], frame_owner_same=True))

    def test_a_payment_cannot_precede_actual_session_binding(self):
        actor, paid = self.later_frame()
        def change():
            paid["tick"] -= 1; paid["original_state_after"]["tick"] -= 1
            paid["phase"] = "navigation"
        self.reject(change)

    def test_a_paid_receipt_requires_the_bound_runtime_in_its_actual_after_state(self):
        _, paid = self.later_frame()
        self.reject(lambda: paid["original_state_after"].update(observer_session=""))

    def test_bound_payment_cannot_switch_its_original_runtime_family(self):
        actor, paid = self.later_frame()
        def change():
            paid.update(ability="fire_1", ability_family="fire")
            for state in (paid["original_state_after"], actor["at_drain"]):
                state.update(power_family="fire", power_families=["fire"], cooldowns={"fire_1": 999})
                state["runtime"]["family"] = "fire"
        self.reject(change)

    def test_supposedly_eligible_runtime_requires_actual_power_presence(self):
        actor = self.phase["actors"][1]
        def change():
            for key in ("power_hunter", "power_family", "power_families", "power_ready", "cooldowns"): actor["initial"].pop(key)
            actor["initial"]["power_present"] = False
        self.reject(change)

    def test_selected_actor_keeps_original_power_prerequisite_when_unbound(self):
        actor = self.phase["actors"][0]
        self.reject(lambda: self.absent_power(actor["initial"]))


def obstacle_hop_fixture():
    """Synthetic reader-only native arc between two real-path-shaped nodes; not gameplay or jump-height qualification."""
    row = ascent_fixture(); transit = row["native_transit"]; step = transit["steps"][1]
    player, body = transit["player"], transit["body"]; start = list(step["from"]); started = step["motion"]["started_tick"]
    raised, target = [5.5, 98, 2.5], [6.5, 97, 2.5]
    bar = [5.4375, 97, 2.4375, 5.5625, 98, 2.5625]; blocked = [bar[0] - .3, 97, 2.5]
    high_ground = ground_fixture(body, raised, block="minecraft:iron_bars", shape=[bar])
    ground = ground_fixture(body, target)
    precursor = motion_fixture(player, body, start, blocked, raised, raised)
    precursor.update(ground=deepcopy(high_ground), same_horizontal_node=False, within_original_step=False,
                     original_sturdy_floor=False, refusal="native_motion_short_of_node")
    collision = motion_fixture(player, body, start, blocked, target, target)
    collision.update(same_horizontal_node=False, refusal="native_motion_short_of_node")
    for key in ("player", "body"):
        precursor[key].update(raw_block_shapes=[list(bar)], raw_block_clear=False, raw_no_collision=False, sweep_block_shapes=[list(bar)])
        collision[key]["sweep_block_shapes"] = [list(bar)]
    initial = deepcopy(step["motion"]["initial"])
    for key, identity in (("player", player), ("body", body)):
        initial["target_" + key] = landing_position_fixture(identity, target, supported=True, grounded=True, origin=start)
    raised_queries = {}
    for key, identity in (("player", player), ("body", body)):
        query = landing_position_fixture(identity, raised, supported=True, grounded=True, origin=start)
        query["support"].update(block="minecraft:iron_bars", block_state="Block{minecraft:iron_bars}", collision_shape=[list(bar)])
        raised_queries[key] = query
    hop = dict(path=0, window_cursor=2, max_candidates=4, intermediate_node=2, landing_node=3,
               intermediate_coarse=list(raised), intermediate_collision=precursor, intermediate_targets=raised_queries,
               landing_targets={key: deepcopy(initial["target_" + key]) for key in ("player", "body")})
    frames = []; previous = list(start); y, velocity = start[1], .42
    for index in range(1, 33):
        next_y = y + velocity; landed = velocity < 0 and next_y <= target[1]
        if landed: next_y = target[1]
        post_point = [previous[0], next_y, target[2]]
        clipped = next_y < bar[4] and previous[0] < bar[0]
        destination = [blocked[0] if clipped else target[0], next_y, target[2]]
        desired = [target[0], next_y, target[2]]
        observations = {}
        for key, identity in (("player", player), ("body", body)):
            pre = landing_position_fixture(identity, previous, supported=index == 1, grounded=index == 1,
                                           tick=200 + index, velocity=[0, velocity, 0])
            post = landing_position_fixture(identity, post_point, supported=landed, grounded=landed,
                                            tick=200 + index, velocity=[0, 0 if landed else (velocity - .08) * .98, 0])
            observations[key] = dict(tick=started + index, server_tick=started + index,
                event_owner="net.neoforged.neoforge.event.tick." + ("PlayerTickEvent.Post" if key == "player" else "EntityTickEvent.Post"),
                sequence=index, teleport=7, before=pre, after=post)
        post_player, post_body = observations["player"]["after"], observations["body"]["after"]
        alignment = player_alignment_fixture(post_player, destination, supported=landed, native_grounded=landed, desired=desired)
        if clipped: alignment["collision"]["sweep_block_shapes"] = [list(bar)]
        body_after = landing_position_fixture(body, destination, supported=landed, grounded=landed,
                                              tick=200 + index, velocity=post_body["velocity"])
        request = [target[0] - post_body["position"][0], 0, target[2] - post_body["position"][2]]
        moved = dict(owner="net.minecraft.world.entity.Entity.move", mover="SELF", deferred_after_jump=False,
                     before=deepcopy(post_body), request=request, called=any(v != 0 for v in request),
                     after=deepcopy(body_after), reached_column=destination[0] == target[0])
        packet = dict(owner="net.minecraft.server.network.ServerGamePacketListenerImpl.handleMovePlayer",
                      basis="observed_native_player_tick", before=deepcopy(observations["player"]["before"]),
                      position=list(post_point), on_ground=landed, teleport=7, called=True, returned=True, accepted=True, after=deepcopy(post_player))
        distance = math.dist(previous, post_point) + math.dist(post_point, destination)
        frames.append(dict(tick=started + index, server_tick=started + index, player_physics=observations["player"], body_physics=observations["body"],
                           packet=packet, player_alignment=alignment, body_move=moved, player=deepcopy(alignment["after"]), body=deepcopy(body_after),
                           terminal=landed, player_arrived=landed, body_arrived=landed, jump_retries={},
                           player_tick_distance=distance, body_tick_distance=distance, ground_current=deepcopy(ground)))
        previous = list(destination); y = next_y; velocity = (velocity - .08) * .98
        if landed: break
    assert frames[-1]["terminal"]
    finish = frames[-1]["tick"]
    step.update(tick=finish, to=list(target), coarse_node=list(target), node=3, native_sturdy_floor=True,
                floor="minecraft:stone", feet="minecraft:air")
    step["motion"] = dict(movement_scope="native_movement_then_tick_settlement", mode="obstacle_hop", body_modes=dict(player="hop", body="hop"),
                          obstacle_hop=hop, max_jump_inputs_per_body=3, jump_input_counts=dict(player=1, body=1),
                          physical_target=list(target), coarse_node=list(target), started_tick=started, started_server_tick=started,
                          max_ticks=32, initial_collision=collision, initial=initial, frames=frames,
                          terminal=dict(tick=finish, server_tick=finish, physics_server_tick=finish,
                                        player=deepcopy(frames[-1]["player"]), body=deepcopy(frames[-1]["body"])),
                          complete=True, waiting="landed", refusal="")
    step["candidate_search"] = dict(tick=started, path=0, cursor=2, selected=3, candidates=[
        dict(node=2, coarse_node=list(raised), player=list(start), body=list(start), reason="native_motion_short_of_node",
             node_readiness=readiness_fixture(raised, started), motion=deepcopy(precursor)),
        dict(node=3, coarse_node=list(target), player=list(start), body=list(start), reason="none")])
    step["node_readiness"] = readiness_fixture(target, finish)
    path = transit["paths"][0]; path["nodes"] = [[2.5, 97, 2.5], [4.5, 97, 2.5], list(raised), list(target), [8.5, 97, 2.5]]
    path.update(target=[8.5, 97, 2.5], native_target=[8, 97, 2])
    following = transit["steps"][2]; following.update(tick=finish + 1, node=4, **{"from": list(target), "to": [8.5, 97, 2.5]}, coarse_node=[8.5, 97, 2.5])
    following["motion"] = motion_fixture(player, body, target, following["to"])
    following["node_readiness"] = readiness_fixture(following["coarse_node"], following["tick"])
    following["candidate_search"] = candidate_fixture(following)
    for actual in transit["steps"]: actual["retained_route_chunks"]["target"] = readiness_fixture(path["target"], actual["tick"])
    return row


class DivineOriginalObstacleHopReaderControls(unittest.TestCase):
    def setUp(self):
        self.row = obstacle_hop_fixture(); self.transit = self.row["native_transit"]; self.step = self.transit["steps"][1]
        self.motion = self.step["motion"]; self.hop = self.motion["obstacle_hop"]
    def reject(self, action, message=None):
        action()
        with self.assertRaisesRegex(ValueError, message) if message else self.assertRaises((ValueError, KeyError, TypeError, IndexError)):
            verifier.verify_transit(self.row)
    def test_same_height_hop_keeps_actual_arc_separate_from_true_ascent(self):
        result = verifier.verify_transit(self.row)
        self.assertEqual(1, result["measured_native_obstacle_hops"])
        self.assertEqual(0, result["measured_native_ascent_settlements"])
        self.assertEqual(0, result["measured_native_descent_settlements"])
        self.assertEqual(0, result["measured_native_jump_retries"])
    def test_existing_true_ascent_is_not_counted_as_a_hop(self):
        result = verifier.verify_transit(ascent_fixture())
        self.assertEqual(1, result["measured_native_ascent_settlements"])
        self.assertEqual(0, result["measured_native_obstacle_hops"])
    def test_hop_requires_intermediate_provenance(self): self.reject(lambda: self.motion.pop("obstacle_hop"))
    def test_hop_cannot_relabel_net_ascent(self): self.reject(lambda: self.motion.update(mode="ascent"))
    def test_hop_cannot_borrow_another_path(self): self.reject(lambda: self.hop.update(path=1), "immutable path")
    def test_hop_cannot_reorder_intermediate_and_landing(self): self.reject(lambda: self.hop.update(intermediate_node=3), "node order")
    def test_hop_cannot_enlarge_candidate_window(self): self.reject(lambda: self.hop.update(max_candidates=5), "four-candidate")
    def test_hop_window_is_bound_to_actual_cursor(self): self.reject(lambda: self.hop.update(window_cursor=1), "four-candidate")
    def test_hop_landing_is_bound_to_actual_chosen_node(self): self.reject(lambda: self.hop.update(landing_node=4), "node order")
    def test_hop_cannot_invent_an_intermediate_coordinate(self): self.reject(lambda: self.hop["intermediate_coarse"].__setitem__(0, 5.6), "invented intermediate")
    def test_hop_cannot_copy_a_different_collision_observation(self): self.reject(lambda: self.hop["intermediate_collision"].update(original_sturdy_floor=True), "different node")
    def test_hop_cannot_omit_original_intermediate_refusal(self): self.reject(lambda: self.step["candidate_search"]["candidates"].pop(0))
    def test_hop_cannot_substitute_player_support_for_helper(self):
        self.reject(lambda: self.hop["landing_targets"].update(body=deepcopy(self.hop["landing_targets"]["player"])), "another body")
    def test_hop_rejects_unknown_raw_support_field(self): self.reject(lambda: self.hop["intermediate_targets"]["body"].update(future=True))
    def test_hop_cannot_use_stale_body_query(self): self.reject(lambda: self.hop["intermediate_targets"]["body"].update(entity_tick=199), "stale or foreign")
    def test_hop_cannot_borrow_later_velocity_context(self):
        self.reject(lambda: self.hop["intermediate_targets"]["body"]["velocity"].__setitem__(0, .1), "stale or foreign")
    def test_hop_support_cannot_relax_original_step_allowance(self):
        self.reject(lambda: self.hop["intermediate_targets"]["body"].update(max_up_step=1.0), "stale or foreign")
    def test_hop_cannot_query_from_another_origin(self): self.reject(lambda: self.hop["intermediate_targets"]["body"].update(origin=[4.4, 97, 2.5]), "stale or foreign")
    def test_hop_cannot_inflate_intermediate_footprint(self):
        def change():
            query = self.hop["intermediate_targets"]["body"]
            query["box"][0] -= .2; query["support"]["probe"][0] -= .2
        self.reject(change, "full body footprint")
    def test_thin_intersection_is_not_whole_landing_support(self):
        def change():
            for key in ("player", "body"):
                query = self.motion["initial"]["target_" + key]
                query["support"]["collision_shape"] = [[6.45, 96, 2.45, 6.55, 97, 2.55]]
                self.hop["landing_targets"][key] = deepcopy(query)
        self.reject(change, "whole-footprint")
    def test_hop_landing_support_cannot_have_a_small_uncovered_gap(self):
        def change():
            query = self.motion["initial"]["target_body"]
            query["support"]["collision_shape"] = [[6.0, 96, 2.0, 6.49, 97, 3.0], [6.51, 96, 2.0, 7.0, 97, 3.0]]
            self.hop["landing_targets"]["body"] = deepcopy(query)
        self.reject(change, "whole-footprint")
    def test_adjacent_original_shape_parts_may_cover_whole_landing(self):
        query = self.motion["initial"]["target_body"]
        query["support"]["collision_shape"] = [[6.0, 96, 2.0, 6.5, 97, 3.0], [6.5, 96, 2.0, 7.0, 97, 3.0]]
        self.hop["landing_targets"]["body"] = deepcopy(query)
        verifier.verify_transit(self.row)
    def test_hop_cannot_use_an_unsupported_target_with_forged_full_flag(self):
        self.reject(lambda: self.hop["landing_targets"]["body"].update(supported=False), "support flag")
    def test_full_original_intermediate_cannot_be_relabeled_as_decoration(self):
        def change():
            for key in ("player", "body"):
                self.hop["intermediate_targets"][key]["support"]["collision_shape"] = [[5, 97, 2, 6, 98, 3]]
        self.reject(change, "full-surface ascent")
    def test_hop_cannot_claim_helper_rise_from_player_event(self):
        self.reject(lambda: self.motion["frames"][0]["body_physics"].update(event_owner="net.neoforged.neoforge.event.tick.PlayerTickEvent.Post"), "event owner")
    def test_hop_requires_two_current_paired_landing_events(self):
        self.reject(lambda: self.motion["frames"][-1]["body_physics"].update(server_tick=self.motion["frames"][-1]["server_tick"] - 1))
    def test_hop_cannot_complete_on_unsupported_native_post(self):
        def change():
            post = self.motion["frames"][-1]["body_physics"]["after"]
            post.update(supported=False, support=landing_position_fixture(post["id"], post["position"], supported=False)["support"])
        self.reject(change, "not-yet-landed")
    def test_hop_cannot_extend_native_clock(self): self.reject(lambda: self.motion.update(max_ticks=33), "timed-out")
    def test_hop_cannot_invent_a_second_input(self): self.reject(lambda: self.motion["jump_input_counts"].update(body=2), "jump counts")
    def test_hop_cannot_turn_velocity_into_native_rise(self):
        # Removing all earlier events leaves a supported final position but no own observed airborne arc.
        def change():
            self.motion["frames"] = [self.motion["frames"][-1]]
            frame = self.motion["frames"][0]
            for key in ("player", "body"):
                frame[key + "_physics"]["before"] = deepcopy(self.motion["initial"][key + "_before"])
                frame[key + "_physics"]["before"]["entity_tick"] = frame[key + "_physics"]["after"]["entity_tick"]
            frame["packet"]["before"] = deepcopy(frame["player_physics"]["before"])
            frame["player_tick_distance"] = math.dist(self.step["from"], self.step["to"])
            frame["body_tick_distance"] = math.dist(self.step["from"], self.step["to"])
        self.reject(change, "not-yet-landed")

class DivineExactPathQueryControls(unittest.TestCase):
    def setUp(self):
        self.row, _ = entry_fixture()
        self.path = self.row["native_transit"]["paths"][0]

    def test_original_query_target_uses_the_actual_block_of_fractional_waypoint(self):
        self.path["target"] = [8.99, 97.25, 2.01]
        self.assertEqual(3, verifier.verify_transit(self.row)["measured_collide_steps"])

    def test_same_requested_target_does_not_require_a_claim_of_complete_native_path(self):
        self.path["can_reach"] = False
        self.assertEqual(3, verifier.verify_transit(self.row)["measured_collide_steps"])

    def assert_foreign(self):
        with self.assertRaisesRegex(ValueError, "different block from the actual requested waypoint"):
            verifier.verify_transit(self.row)

    def test_cached_combat_path_cannot_replace_the_actual_waypoint_with_same_chunk_target(self):
        self.path["native_target"][0] = 9
        self.assert_foreign()

    def test_same_horizontal_target_cannot_silently_replace_the_original_requested_height(self):
        self.path["native_target"][1] = 98
        self.assert_foreign()

    def test_changed_requested_waypoint_cannot_reuse_old_path_target(self):
        self.path["target"][2] = 3.5
        self.assert_foreign()

    def test_negative_fractional_request_is_floored_instead_of_truncated(self):
        self.path["target"][0] = -.25
        self.path["native_target"][0] = 0
        self.assert_foreign()


if __name__ == "__main__": unittest.main()
