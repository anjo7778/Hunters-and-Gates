"""Synthetic corruption controls only; these files are never native acceptance."""
from copy import deepcopy
import gzip
import hashlib
import json
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_suppression_gate import (DUNGEON, DIMENSION, STRUCTURE, INSTANCES, POLICY, PHASES, NATIVE_CASES,
                                     NATIVE_RULES, decode_nbt, instance, native_body_values, native_rules, native_victim,
                                     policy, verify_case, verify_paid, verify_xml)


def field(kind, value):
    if kind in (1, 3, 4, 5, 6): return struct.pack({1: ">b", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[kind], value)
    if kind == 8:
        raw = value.encode(); return struct.pack(">H", len(raw)) + raw
    if kind in (11, 12): return struct.pack(">i", len(value)) + b"".join(struct.pack(">i" if kind == 11 else ">q", x) for x in value)
    if kind == 9:
        child, rows = value; return bytes([child]) + struct.pack(">i", len(rows)) + b"".join(field(child, row) for row in rows)
    if kind == 10: return b"".join(bytes([child]) + field(8, key) + field(child, item) for key, (child, item) in value.items()) + b"\0"
    raise AssertionError(kind)


def nbt(root): return gzip.compress(b"\x0a\0\0" + field(10, root), mtime=0)
def ident(value): return 11, struct.unpack(">iiii", uuid.UUID(value).bytes)
def uid(n): return str(uuid.UUID(int=n))
def sha(raw): return hashlib.sha256(raw).hexdigest()
def vec(x, y, z): return 9, (6, [float(x), float(y), float(z)])
def bound(low, high): return {"Min": (11, low), "Max": (11, high)}
ACTOR, GATE, INSTANCE, MAGE, BODY = (uid(n) for n in range(1, 6))


def native_body(identity, entity, level, reward):
    role = "boss" if entity == "slrdungeons:kargan_the_red_fang" else "normal"
    return {"id": (8, entity), "UUID": ident(identity), "Health": (5, 20.),
            "NeoForgeData": (10, {"slr_dungeon_instance": (8, INSTANCE), "dungeon_tag": (8, GATE),
                                  "slr_dungeon_level": (3, level), "Level": (6, float(level)), "slr_dungeon_base_xp": (3, reward),
                                  "slrdungeons_level_spread": (1, 1), "slrdungeons_boss_level_raised": (1, 1),
                                  "slrdungeons_xp_scaled": (1, 1), "slrdungeons_tier": (8, role), "slr_dungeon_role": (8, role),
                                  "slrdungeons_dungeon": (8, "kobold_fortress"), "slr_procedural_mob_rank": (8, "D")})}


def native_instance(completed=False, escaped=False):
    origin = (26000, 80, 26000)
    waves = []
    for order in (0, 1):
        markers = [{"Id": (8, "warden#0" if order else "guard_" + str(n)), "Role": (8, "boss" if order else "normal"),
                    "Position": (11, (26010 if order else 26006 + n * 8, 81, 26019 if order else 26011))} for n in range(1 if order else 2)]
        waves.append({"Key": (8, "vault/" + str(order)), "Pool": (8, "slrdungeons:kobold_fortress_boss" if order else "slrdungeons:kobold_fortress_normal"),
                      "Boss": (1, order), "LevelOverride": (1, 0), "MinSpawnLevel": (3, 22), "MaxSpawnLevel": (3, 22),
                      "SequenceKey": (8, "vault"), "SequenceOrder": (3, order), "DelayTicks": (3, order * 20),
                      "Activated": (1, int(completed)), "Completed": (1, int(completed)),
                      "TriggerBounds": (10, bound((26001, 81, 26001), (26019, 86, 26021))),
                      "Markers": (9, (10, markers)), "TrackedMobs": (9, (10, []))})
    return {"Id": ident(INSTANCE), "DungeonId": (8, DUNGEON), "Dimension": (8, DIMENSION), "Seed": (4, 3),
            "EffectiveLevel": (3, 22), "CreatedGameTime": (4, 1001), "Completed": (1, int(completed)),
            "ReturnPortalDeferred": (1, 1), "ReturnPortalSuppressed": (1, 0), "Participants": (9, (10, [] if escaped else [{"Id": ident(ACTOR)}])),
            "PlayerStart": (11, (26010, 81, 26003)), "Exit": (11, (26010, 81, 26002)),
            "Rooms": (9, (10, [{"RoomId": (8, "preset"), "Structure": (8, STRUCTURE), "Rotation": (8, "NONE"),
                                "Bounds": (10, bound(origin, (26020, 87, 26022)))}])),
            "Connections": (9, (10, [])), "OccupiedVolumes": (9, (10, [bound((25999, 79, 25999), (26021, 88, 26023))])),
            "Encounters": (9, (10, waves))}


def native_policy(revision=1, enabled=True):
    return {"schema": (3, 1), "world_seed": (4, 42), "revision": (4, revision), "enabled": (1, int(enabled))}


def payment(phase, n, now, before):
    return {"phase": phase, "event": uid(50 + n), "session": uid(60 + n), "body": uid(70 + n), "actor": ACTOR,
            "ability": "fire_1", "tick": now, "mana_before": before, "mana_after": before - 5, "paid": 5, "cooldown": 100}


def fixture(directory, kind="clear"):
    report = {"schema": 1, "case": kind, "native_assertions_passed": True, "actor": ACTOR, "gate": GATE,
              "world_seed": 42, "dungeon": DUNGEON, "destination": DIMENSION, "initial_instances": [],
              "entry_action": "solo", "entry_fee": 0, "elapsed_native_ticks": 240, "phases": [], "controls": [],
              "payments": [], "victims": [], "attacks": 3 if kind == "clear" else 0, "complete_native_return": kind == "clear"}
    report["runestone_prerequisites"] = [
        {"item": item, "skill": skill, "provenance_key": key, "native_item_class": item_class,
         "tick": 920, "hand": "OFF_HAND", "native_use_result": "CONSUME", "fixture_item_endowment": True,
         "creative": False, "count_before": 1, "count_after": 0, "offhand_empty": True,
         "remaining_item_count": 0, "learned_after": True, "native_provenance": True}
        for item, skill, key, item_class in (
            ("sololeveling:runestone_flame_weaving", "Flame Weaving", "slr_runestone_skill_flame_weaving", "net.solocraft.item.FireMageRunestoneItem"),
            ("sololeveling:runestone_static_needle", "Static Needle", "slr_runestone_skill_static_needle", "net.solocraft.item.StormMageRunestoneItem"))]
    if kind != "boundary": report["instance"] = INSTANCE
    if kind == "clear": report["return_portal"] = uid(81)
    files = {}; extra = {}
    for name in PHASES[kind]:
        now = {"before-adoption": 1000, "adopted": 1000, "entered": 1005, "suppressed": 1005, "reopened": 1005,
               "completed-still-inside": 1100, "returned": 1150, "fresh-fire-restored": 1160,
               "paused-in-room": 1005, "npc-suppressed": 1050, "npc-restored": 1060, "escaped": 1080,
               "before-delayed-pause": 1000, "paused-during-native-queue": 1000, "delayed-native-refusal": 1040}[name]
        original = kind != "boundary" and name not in {"before-adoption", "adopted", "returned", "fresh-fire-restored"}
        if kind == "escape" and name == "fresh-fire-restored": original = True
        in_room = original and name not in {"escaped", "fresh-fire-restored", "npc-restored"}
        in_dimension = in_room or name == "npc-restored"
        complete = kind == "clear" and name == "completed-still-inside"
        gained = kind == "clear" and name in {"completed-still-inside", "returned", "fresh-fire-restored"}
        mana = 100. if kind != "escape" or name in PHASES[kind][:6] else 95.
        if name == "fresh-fire-restored": mana -= 5
        tags = {"PlayerPersisted": (10, {"slr_runestone_skill_flame_weaving": (1, 1),
                                         "slr_runestone_skill_static_needle": (1, 1)})}
        if in_dimension:
            tags["slr_dungeon_instance"] = (8, INSTANCE); tags["hs_active_gate"] = ident(GATE)
        if name == "paused-during-native-queue": tags["hs_active_gate"] = ident(GATE)
        person = {"UUID": ident(ACTOR), "Dimension": (8, DIMENSION if in_dimension else "minecraft:overworld"),
                  "Pos": vec(26005.5, 89, 26005.5) if name == "npc-restored" else vec(26010.5, 81, 26003.5) if in_room else vec(.5, 80, .5),
                  "SelectedItemSlot": (3, 0), "Inventory": (9, (10, [{"Slot": (1, 0), "id": (8, "minecraft:netherite_sword"), "count": (3, 1)}])),
                  "NeoForgeData": (10, tags), "neoforge:attachments": (10, {"sololeveling:player_variables": (10, {
                      "MP": (6, mana), "golds": (6, 1_000_000.), "Xp": (6, 350. if gained else 0.), "Level": (6, 6.),
                      "dungeoning": (1, int(in_dimension)), "BossKilled": (1, int(gained)),
                      "Plist": (8, "Hunter Cinder Lance, Flame Weaving, Static Needle")})})}
        phase = {"level.dat": {"Data": (10, {"Time": (4, now), "WorldGenSettings": (10, {"seed": (4, 42)}),
                                           "GameRules": (10, {key: (8, str(value)) for key, value in NATIVE_RULES.items()})})},
                 f"playerdata/{ACTOR}.dat": person}
        if original or name in {"returned", "fresh-fire-restored"} and kind == "clear":
            records = [native_instance(complete, name in {"escaped", "fresh-fire-restored"})] if original else []
            phase[INSTANCES] = {"data": (10, {"SchemaVersion": (3, 5), "Instances": (9, (10, records))})}
        if name != "before-adoption":
            revision = 3 if kind == "boundary" and name == "before-delayed-pause" else 4 if kind == "boundary" else 2 if kind == "escape" and name in PHASES[kind][5:] else 1
            enabled = revision in {1, 3}
            phase[POLICY] = {"data": (10, native_policy(revision, enabled))}
        if name not in {"returned", "fresh-fire-restored"} or kind != "clear":
            gate_tags = {"slr_datapack_gate_dungeon": (8, DUNGEON), "slr_datapack_gate_generating": (1, int(name == "paused-during-native-queue"))}
            if original: gate_tags.update(slr_datapack_gate_instance=(8, INSTANCE), slr_datapack_gate_generated=(1, 1))
            phase["gate.nbt"] = {"UUID": ident(GATE), "NeoForgeData": (10, gate_tags)}
        if name in {"npc-suppressed", "npc-restored"}:
            paid = name == "npc-restored"
            phase["npc-profile.nbt"] = {"hunterId": ident(MAGE), "presenceEntityId": ident(BODY), "combatSkillsUsed": (4, int(paid)), "combatFatigue": (3, 8 if paid else 0)}
            phase["npc-body.nbt"] = {"UUID": ident(BODY), "Pos": vec(26008.5, 89, 26005.5) if paid else vec(26003.5, 81, 26005.5),
                                     "NeoForgeData": (10, {"hs_ai_last_skill": (8, "Flame Weaving" if paid else "")})}
        files[name] = phase
        report["phases"].append({"phase": name, "tick": now, "mana": mana, "gold": 1_000_000., "xp": 350. if gained else 0., "level": 6.,
                                 "actual_dimension": DIMENSION if in_dimension else "minecraft:overworld", "instance_present": original, "files": {}})
    if kind == "boundary":
        for reason in ("absent", "foreign-world", "unknown-policy", "unreadable-file", "paused"):
            report["controls"].append({"mode": "entry-refusal", "reason": reason, "gold_before": 1_000_000., "gold_after": 1_000_000., "instances_before": 0, "instances_after": 0})
        report["controls"].append({"mode": "owner-command-refusal", "actor": uid(6), "canonical": True,
                                   "branch_allowed": False, "native_hidden_branch_denial": True, "cursor": 12})
        foreign = native_policy(); foreign["world_seed"] = (4, 43); unknown = deepcopy(foreign); unknown.update(schema=(3, 2), future=(8, "retain"))
        extra["foreign-policy-control.nbt"] = nbt(foreign); extra["unknown-policy-control.nbt"] = nbt(unknown); extra["unreadable-policy-control.bin"] = bytes((1, 2, 3, 4))
        for name in ("foreign", "unknown", "unreadable"):
            filename = name + "-policy-control." + ("bin" if name == "unreadable" else "nbt")
            report[name + "_policy_sha256"] = sha(extra[filename])
    else:
        report["controls"] = [{"mode": "player-cast-refusal", "mana_before": 100., "mana_after": 100., "receipts": 0,
                               "cooldown_before": 0, "cooldown_after": 0} for _ in range(2)]
        if kind == "clear":
            for n, entity in enumerate(("kobold_warrior", "kobold_spearman", "kargan_the_red_fang")):
                identity = uid(90 + n); file = "body-" + identity + ".nbt"
                data = native_body(identity, "slrdungeons:" + entity, (25, 19, 32)[n], (10, 12, 128)[n])
                extra[file] = nbt(data)
                report["victims"].append({"id": identity, "file": file, "sha256": sha(extra[file]), "native_activation": True, "damage": 20., "uncancelled_death": True})
        else:
            report["payments"].append(payment("same-dimension-roof-prerequisite", 0, 1005, 100.))
            report["controls"].append({"mode": "retained-source-denial", "source": uid(70), "session": uid(60), "same_session": True, "root_revived": False, "copy_revived": False})
            for mode, body in (("native-roof-prerequisite", ACTOR), ("native-roof-restored", ACTOR), ("native-roof-mage", BODY), ("native-roof-target", uid(6))):
                report["controls"].append({"mode": mode, "body": body, "room_max_y": 87, "shell_max_y": 88, "feet_y": 89.,
                                           "collision_free": True, "native_bedrock_support": True, "feet_block": "minecraft:air",
                                           "head_block": "minecraft:air", "occupancy": ""})
        report["payments"].append(payment("after-native-return", 1, 1160, 95. if kind == "escape" else 100.))
    write_fixture(directory, report, files, extra)
    return report, files, extra


def write_fixture(directory, report, files, extra):
    for row in report["phases"]:
        row["files"] = {}
        for relative, data in files[row["phase"]].items():
            path = directory / row["phase"] / relative; path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(nbt(data)); row["files"][relative] = sha(path.read_bytes())
    for relative, data in extra.items(): (directory / relative).write_bytes(data)
    (directory / "result.json").write_text(json.dumps(report))


def records(files, phase): return files[phase][INSTANCES]["data"][1]["Instances"][1][1]
def person(files, phase): return files[phase][f"playerdata/{ACTOR}.dat"]
def variables(files, phase): return person(files, phase)["neoforge:attachments"][1]["sololeveling:player_variables"][1]


class SuppressionEvidenceTests(unittest.TestCase):
    def altered(self, change, kind="clear"):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary); report, files, extra = fixture(root, kind); change(report, files, extra); write_fixture(root, report, files, extra)
            with self.assertRaises((ValueError, KeyError, TypeError)): verify_case(root)

    def test_all_three_complete_synthetic_shapes_are_reader_controls_only(self):
        for kind in PHASES:
            with self.subTest(kind=kind), tempfile.TemporaryDirectory() as temporary:
                root = Path(temporary); fixture(root, kind); self.assertEqual(kind, verify_case(root)["case"])

    def test_phase_omission_is_rejected(self): self.altered(lambda r, f, e: r["phases"].pop(3))
    def test_duplicate_native_identity_is_rejected(self): self.altered(lambda r, f, e: records(f, "entered").append(deepcopy(records(f, "entered")[0])))
    def test_other_authored_identity_cannot_inherit_rule(self): self.altered(lambda r, f, e: records(f, "entered")[0].update(DungeonId=(8, "slrdungeons:kobold_fortress")))
    def test_changed_room_cannot_reuse_original_owner(self): self.altered(lambda r, f, e: records(f, "entered")[0]["Rooms"][1][1][0].update(Structure=(8, "huntersgates:other")))
    def test_wrong_position_wire_type_is_rejected(self): self.altered(lambda r, f, e: records(f, "entered")[0].update(PlayerStart=(12, (26010, 81, 26003))))
    def test_wrong_policy_boolean_wire_type_is_rejected(self): self.altered(lambda r, f, e: f["adopted"][POLICY]["data"][1].update(enabled=(3, 1)))
    def test_foreign_policy_seed_is_rejected(self): self.altered(lambda r, f, e: f["adopted"][POLICY]["data"][1].update(world_seed=(4, 43)))
    def test_old_owner_reopen_change_is_rejected(self): self.altered(lambda r, f, e: records(f, "reopened")[0].update(Seed=(4, 9)))
    def test_actor_tag_without_original_participation_is_rejected(self): self.altered(lambda r, f, e: records(f, "entered")[0].update(Participants=(9, (10, []))))
    def test_coherent_outside_position_does_not_count_as_suppression(self): self.altered(lambda r, f, e: person(f, "suppressed").update(Pos=vec(26005, 88, 26005)))
    def test_different_gate_binding_is_rejected(self): self.altered(lambda r, f, e: f["entered"]["gate.nbt"]["NeoForgeData"][1].update(slr_datapack_gate_instance=(8, uid(999))))
    def test_native_false_death_observation_is_rejected(self): self.altered(lambda r, f, e: r["victims"][0].update(uncancelled_death=False))
    def test_native_zero_damage_is_rejected(self): self.altered(lambda r, f, e: r["victims"][0].update(damage=0))
    def test_completion_with_live_wave_is_rejected(self): self.altered(lambda r, f, e: records(f, "completed-still-inside")[0]["Encounters"][1][1][1].update(Completed=(1, 0)))
    def test_replaced_original_reward_pool_is_rejected(self): self.altered(lambda r, f, e: records(f, "entered")[0]["Encounters"][1][1][0].update(Pool=(8, "huntersgates:fake")))
    def test_reward_cannot_come_only_from_result_json(self): self.altered(lambda r, f, e: variables(f, "completed-still-inside").update(Xp=(6, 0.)))
    def test_completed_owner_must_really_prune_after_last_return(self): self.altered(lambda r, f, e: records(f, "returned").append(native_instance(True, True)))
    def test_permanent_learning_substitution_is_rejected(self): self.altered(lambda r, f, e: variables(f, "fresh-fire-restored").update(Plist=(8, "Hunter Cinder Lance,Flame Weaving,Static Needle,new gift")))
    def test_generic_learning_without_original_runestone_provenance_is_rejected(self):
        self.altered(lambda r, f, e: person(f, "before-adoption")["NeoForgeData"][1].pop("PlayerPersisted"))

    def test_native_runestone_provenance_requires_original_byte_type(self):
        self.altered(lambda r, f, e: person(f, "suppressed")["NeoForgeData"][1]["PlayerPersisted"][1]
                     .update(slr_runestone_skill_static_needle=(3, 1)))

    def test_native_runestone_provenance_must_survive_the_return(self):
        self.altered(lambda r, f, e: person(f, "returned")["NeoForgeData"][1]["PlayerPersisted"][1]
                     .update(slr_runestone_skill_flame_weaving=(1, 0)))

    def test_retained_native_consumable_cannot_prove_completed_item_use(self):
        self.altered(lambda r, f, e: person(f, "before-adoption")["Inventory"][1][1]
                     .append({"Slot": (1, -106), "id": (8, "sololeveling:runestone_flame_weaving"), "count": (3, 1)}))

    def test_missing_or_duplicated_native_item_use_is_rejected(self):
        self.altered(lambda r, f, e: r["runestone_prerequisites"].pop())
        self.altered(lambda r, f, e: r["runestone_prerequisites"].__setitem__(1, deepcopy(r["runestone_prerequisites"][0])))

    def test_unconsumed_or_creative_native_runestone_is_rejected(self):
        for changed in ({"count_after": 1}, {"remaining_item_count": 1}, {"count_before": 2}, {"creative": True}, {"offhand_empty": False}):
            with self.subTest(changed=changed):
                self.altered(lambda r, f, e: r["runestone_prerequisites"][0].update(changed))

    def test_native_item_use_cannot_replace_real_reconciliation_wait(self):
        self.altered(lambda r, f, e: r["runestone_prerequisites"][0].update(tick=921))

    def test_other_native_item_or_unhandled_use_cannot_supply_provenance(self):
        for changed in ({"native_item_class": "net.solocraft.item.StormMageRunestoneItem"},
                        {"native_use_result": "PASS"}, {"native_provenance": False},
                        {"provenance_key": "slr_runestone_skill_static_needle"}):
            with self.subTest(changed=changed):
                self.altered(lambda r, f, e: r["runestone_prerequisites"][0].update(changed))
    def test_other_equipped_item_is_rejected(self): self.altered(lambda r, f, e: person(f, "returned")["Inventory"][1][1][0].update(id=(8, "minecraft:stick")))
    def test_paid_cast_reuse_is_rejected(self): self.altered(lambda r, f, e: r["payments"][1].update(event=r["payments"][0]["event"]), "escape")
    def test_unpaid_restored_cast_is_rejected(self): self.altered(lambda r, f, e: r["payments"][0].update(mana_after=100.))
    def test_retained_lease_cannot_claim_a_different_session(self): self.altered(lambda r, f, e: r["controls"][2].update(session=uid(998)), "escape")
    def test_retained_copy_revival_is_rejected(self): self.altered(lambda r, f, e: r["controls"][2].update(copy_revived=True), "escape")
    def test_escape_cannot_erase_unfinished_original_owner(self): self.altered(lambda r, f, e: records(f, "escaped").clear(), "escape")
    def test_escape_cannot_award_xp(self): self.altered(lambda r, f, e: variables(f, "escaped").update(Xp=(6, 1.)), "escape")
    def test_npc_replacement_cannot_prove_restored_same_owner(self): self.altered(lambda r, f, e: f["npc-restored"]["npc-profile.nbt"].update(hunterId=ident(uid(777))), "escape")
    def test_npc_unpaid_action_is_rejected(self): self.altered(lambda r, f, e: f["npc-restored"]["npc-profile.nbt"].update(combatFatigue=(3, 0)), "escape")
    def test_npc_restriction_not_restored_inside_same_room(self): self.altered(lambda r, f, e: f["npc-restored"]["npc-body.nbt"].update(Pos=vec(26008.5, 81, 26005.5)), "escape")
    def test_missing_refusal_kind_is_rejected(self): self.altered(lambda r, f, e: r["controls"].pop(0), "boundary")
    def test_queued_pause_requires_real_pending_native_state(self): self.altered(lambda r, f, e: f["paused-during-native-queue"]["gate.nbt"]["NeoForgeData"][1].update(slr_datapack_gate_generating=(1, 0)), "boundary")
    def test_delayed_pause_cannot_generate_an_instance(self): self.altered(lambda r, f, e: f["delayed-native-refusal"].update({INSTANCES: {"data": (10, {"SchemaVersion": (3, 5), "Instances": (9, (10, [native_instance()]))})}}), "boundary")
    def test_delayed_refusal_cannot_debit_native_gold(self): self.altered(lambda r, f, e: variables(f, "delayed-native-refusal").update(golds=(6, 999999.)), "boundary")

    def test_identical_typed_policy_values_reject_wrong_wire_types(self):
        for key, substitute in {"schema": (4, 1), "world_seed": (3, 42), "revision": (3, 1), "enabled": (3, 1)}.items():
            value = native_policy(); value[key] = substitute
            with self.subTest(key=key), self.assertRaises(ValueError): policy(decode_nbt(nbt(value)), 42)

    def test_unchanged_original_false_noai_omission_is_supported_but_true_is_not(self):
        def change(r, f, extra):
            first = r["victims"][0]; body = native_body(first["id"], "slrdungeons:kobold_warrior", 25, 10); body["NoAI"] = (1, 1)
            extra[first["file"]] = nbt(body); first["sha256"] = sha(extra[first["file"]])
        self.altered(change)

    def test_original_signed_uuid_spread_and_scaled_rewards_have_exact_values(self):
        rows = ((uid(90), "slrdungeons:kobold_warrior", 25, 10),
                (uid(91), "slrdungeons:kobold_spearman", 19, 12),
                (uid(93), "slrdungeons:kobold_shaman", 21, 14),
                ("ffffffff-ffff-ffff-ffff-ffffffffffff", "slrdungeons:kobold_spearman", 25, 12),
                (uid(92), "slrdungeons:kargan_the_red_fang", 32, 128))
        for identity, entity, level, reward in rows:
            with self.subTest(identity=identity, entity=entity):
                self.assertEqual((level, reward), native_body_values(entity, identity, NATIVE_RULES))
                self.assertEqual(entity, native_victim(decode_nbt(nbt(native_body(identity, entity, level, reward))), identity, INSTANCE, GATE, NATIVE_RULES))

    def test_native_body_level_cannot_be_replaced_by_another_value_inside_the_rank_band(self):
        body = native_body(uid(90), "slrdungeons:kobold_warrior", 24, 10)
        with self.assertRaises(ValueError): native_victim(decode_nbt(nbt(body)), uid(90), INSTANCE, GATE, NATIVE_RULES)

    def test_literal_pool_xp_cannot_replace_the_original_scaled_reward(self):
        body = native_body(uid(91), "slrdungeons:kobold_spearman", 19, 30)
        with self.assertRaises(ValueError): native_victim(decode_nbt(nbt(body)), uid(91), INSTANCE, GATE, NATIVE_RULES)

    def test_coherent_uuid_replacement_cannot_reuse_another_original_spread(self):
        body = native_body(uid(91), "slrdungeons:kobold_warrior", 25, 10)
        with self.assertRaises(ValueError): native_victim(decode_nbt(nbt(body)), uid(91), INSTANCE, GATE, NATIVE_RULES)

    def test_native_scaling_witness_types_and_completion_are_required(self):
        for key in ("slrdungeons_level_spread", "slrdungeons_boss_level_raised", "slrdungeons_xp_scaled"):
            for replacement in ((1, 0), (3, 1)):
                with self.subTest(key=key, replacement=replacement):
                    body = native_body(uid(90), "slrdungeons:kobold_warrior", 25, 10); body["NeoForgeData"][1][key] = replacement
                    with self.assertRaises(ValueError): native_victim(decode_nbt(nbt(body)), uid(90), INSTANCE, GATE, NATIVE_RULES)

    def test_native_level_alias_must_match_with_its_original_double_type(self):
        for replacement in ((6, 24.), (3, 25)):
            body = native_body(uid(90), "slrdungeons:kobold_warrior", 25, 10); body["NeoForgeData"][1]["Level"] = replacement
            with self.subTest(replacement=replacement), self.assertRaises(ValueError):
                native_victim(decode_nbt(nbt(body)), uid(90), INSTANCE, GATE, NATIVE_RULES)

    def test_native_tuning_is_bound_to_actual_typed_original_game_rules(self):
        for key, value in NATIVE_RULES.items():
            for replacement in ((8, str(value + 1)), (3, value)):
                rules = {name: (8, str(number)) for name, number in NATIVE_RULES.items()}; rules[key] = replacement
                with self.subTest(key=key, replacement=replacement), self.assertRaises(ValueError):
                    native_rules(decode_nbt(nbt({"GameRules": (10, rules)})))

    def test_original_deferred_return_cannot_be_replaced_by_immediate_return(self):
        self.altered(lambda r, f, e: records(f, "entered")[0].update(ReturnPortalDeferred=(1, 0)))

    def test_native_return_suppression_is_still_rejected(self):
        self.altered(lambda r, f, e: records(f, "entered")[0].update(ReturnPortalSuppressed=(1, 1)))

    def test_room_bounds_cannot_be_substituted_for_the_original_external_shell(self):
        self.altered(lambda r, f, e: records(f, "entered")[0].update(OccupiedVolumes=(9, (10, [bound((26000, 80, 26000), (26020, 87, 26022))]))))

    def test_arbitrary_command_zero_is_not_the_native_hidden_branch_denial(self):
        self.altered(lambda r, f, e: r["controls"][-1].update(returned=0, native_hidden_branch_denial=False), "boundary")

    def test_world_owner_cannot_stand_in_for_the_distinct_denied_visitor(self):
        self.altered(lambda r, f, e: r["controls"][-1].update(actor=ACTOR), "boundary")

    def test_roof_inside_the_real_external_shell_is_rejected(self):
        self.altered(lambda r, f, e: r["controls"][3].update(feet_y=88., collision_free=False), "escape")

    def test_unsupported_roof_or_replaced_original_mage_is_rejected(self):
        for change in (dict(native_bedrock_support=False), dict(body=uid(777))):
            with self.subTest(change=change): self.altered(lambda r, f, e: r["controls"][5].update(**change), "escape")

    def test_native_xml_requires_all_real_unskipped_cases_once(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "original.xml"
            body = "".join('<testcase name="' + case + '"/>' for case in sorted(NATIVE_CASES))
            path.write_text("<testsuite>" + body + "</testsuite>"); verify_xml(path)
            for altered in (body.replace("/>", "><skipped/></testcase>", 1), body + body, body[:body.index("/>") + 2]):
                path.write_text("<testsuite>" + altered + "</testsuite>")
                with self.assertRaises(ValueError): verify_xml(path)


if __name__ == "__main__": unittest.main()
