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


def motion_fixture(player, body, start, end, coarse=None):
    """Reader-only data; this does not execute the native collision owner."""
    coarse = list(end if coarse is None else coarse)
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
                    request=[coarse[i] - start[i] for i in range(3)], on_ground=True, max_up_step=.6,
                    calculated=True, allowed=[end[i] - start[i] for i in range(3)], resolved=list(end),
                    coarse_vertical_delta=coarse[1] - start[1], additional_step_height=end[1] - coarse[1], support=support,
                    raw_block_shapes=[], raw_entity_shapes=[], resolved_block_shapes=[], resolved_entity_shapes=[],
                    sweep_block_shapes=[], sweep_entity_shapes=[], raw_no_collision=True, resolved_no_collision=True,
                    raw_block_clear=True, raw_entity_clear=True, resolved_block_clear=True, resolved_entity_clear=True, read_only=True)
    return dict(owner="net.minecraft.world.entity.Entity.collide", coarse_node=coarse, player=observed(player), body=observed(body),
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
        return dict(schema=7, instance=row["instance"], player=player, body=row["body"], rooms=[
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
            step["motion"][key]["on_ground"] = False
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
        self.assertLess(body["max_up_step"], body["coarse_vertical_delta"])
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
            observed.update(within_original_step=False, original_supported=False, refusal="native_feet_exceed_original_step")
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
        self.assertEqual("native_feet_exceed_original_step", search["candidates"][0]["reason"])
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
        row["native_transit"]["steps"][1]["candidate_search"]["candidates"][0]["reason"] = "original_support_absent"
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


if __name__ == "__main__": unittest.main()
