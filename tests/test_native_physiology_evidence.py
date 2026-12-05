"""Synthetic independent-reader controls; these are not native gameplay evidence."""
from copy import deepcopy
from fractions import Fraction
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
import verify_native_physiology as reader


def uid(n): return str(uuid.UUID(int=n))
def exact(value):
    v = Fraction(value)
    return dict(numerator=str(v.numerator), denominator=str(v.denominator))


def legacy(hunter):
    return dict(schema=1, hunter_id=hunter, awakening="X", current="X", unlocked="X", potential="X", registered="X",
                training=0, base_awakening_power=900000, base_power_ceiling=1200000, native_mastery_potential=60,
                training_sessions=0, raids=0, wins=0, last_evaluation_cycle=0, sequence=0,
                curve=dict(id="native-society-v1", max_award=100000,
                           thresholds=dict(E=80,D=160,C=320,B=640,A=1280,S=2560,SS=5120,SSS=10240,EX=20480)))


def sample():
    report = dict(schema=1, status="passed", older=uid(1), younger=uid(2), interval_ticks=1200,
                  bodies=dict(older=uid(3), younger=uid(4),hostile=uid(9)), phases={}, native_rounding=[])
    policy = dict(schema=1, adoption=uid(5), civil_adoption=uid(6), adopted_cycle=0, enabled=True)
    starts = dict(epoch=uid(7), settings_revision=1, settings=dict(daylight=1, night=1, sunrise=1, sunset=1),
                  position=dict(solar_day=0, phase="DAYLIGHT", numerator="0", denominator="1"), game_time=100, native_cycle=0)
    policy["adopted_at"] = starts
    states = {}
    for index, (name, elapsed) in enumerate(zip(reader.PHASES, (0, 1200, 2400, 2400, 3600, 3600, 3600, 3640, 3640))):
        part = Fraction(elapsed, 1200); phase_index = int(part) % 4
        point = dict(solar_day=int(part) // 4, phase=list(reader.PHASE_MAP)[phase_index], **exact(part % 1))
        days = reader.solar(point)[0]
        first, final = Fraction(1, 730), Fraction(11, 4380)
        wear = Fraction(0) if index == 0 else first if index < 4 else final
        enabled = name in {"adopted", "resumed"}; p = dict(policy, enabled=enabled)
        observation = dict(starts, game_time=100 + elapsed, position=point)
        civil = dict(adoption=uid(6), enabled=True, continuous=True, exhausted=False, accepted_days=exact(days),
                     greatest_game_time=100 + elapsed, checkpoint=observation, ages=[])
        life = dict(schema=6, people=[], physiology=p, civilAging=civil)
        row = dict(game_time=100 + elapsed, native_cycle=0, native_files={}, older_condition=(.84 if name == "original-injury" else 1) * (1 - float(wear) / 200), younger_condition=1.0, life_sha256="")
        state = dict(row=row, life=life, policy=p, civil=civil,
                     clock=dict(schema=1, epoch=uid(7), settings_revision=1, last_game_time=100 + elapsed,
                                pause_reason="NONE", position=point, settings=dict(enabled=1, daylight_minutes=1, night_minutes=1, sunrise_minutes=1, sunset_minutes=1)))
        for label, age in (("older", 60), ("younger", 40)):
            w = wear if label == "older" else Fraction(0)
            record = dict(schema=1, hunter=report[label], adoption=uid(5), civil_adoption=uid(6), adopted_years=exact(age),
                          observed_years=exact(age + days / 365), wear_years=exact(w),
                          checkpoint={k: v for k, v in observation.items() if k != "position"}, adopted_cycle=0,
                          observed_cycle=0, availability="PRESENT", continuous=enabled)
            person = dict(id=report[label], canonical=False, physiology=record)
            life["people"].append(person)
            civil["ages"].append(dict(id=report[label], initial_years=exact(age), start_days=exact(0), dead_days=exact(0), known=True, legacy_capped=False))
            native = dict(hunterId=tuple(struct.unpack(">4i", uuid.UUID(report[label]).bytes)), rank="S", hunterClass="Fighter", canonical=0,
                          level=100, xp=0, potential=60, awakeningPower=900000, powerCeiling=1200000, equipmentPowerBonus=0,
                          trainingSessions=0, raids=0, wins=0, marketGold=500, combatFatigue=0, injuryDaysRemaining=0, totalInjuries=0,
                          status="ACTIVE", operationalState="IDLE", power=reader.rounded_power(972000, w))
            if name == "original-injury" and label == "older":
                native.update(injuryDaysRemaining=2, totalInjuries=1, status="INJURED", operationalState="RECOVERING", power=reader.rounded_power(972000, w, .84))
            state[label] = dict(person=person, record=record, wear=w, native=native)
            if name in reader.PHASES[-2:]:
                state[label]["body"] = dict(Health=9.0 if name == "original-injury" and label == "older" else 10.0)
        if name in reader.PHASES[-2:]:
            state["hostile"] = dict(body=dict(UUID=tuple(struct.unpack(">4i",uuid.UUID(uid(9)).bytes)),id="minecraft:zombie",Health=20.0,NoAI=1,Pos=[.5,1.,2.5]))
        states[name] = state; report["phases"][name] = row
    report["owner_reopen"] = dict(factory="HunterSocietySavedData.FACTORY", source_phase="second-paused", distinct_owner=True,
        distinct_profile=True, same_hunter=uid(1), stale_condition=1.0, current_condition=states["file-reopened"]["row"]["older_condition"], stale_unchanged=True)
    report["adoption_checks"] = [dict(hunter=report[label], same_native_profile=True, changed_native_fields=[], zero_wear=True,
        original_condition=True, same_legacy_growth=True, continued_evolution_absent=True, growth_quarantine_absent=True,
        growth_schema=-1) for label in ("older","younger")]
    for phase in ("first-paused", "resumed", "second-paused", "file-reopened"):
        s=states[phase];w=s["older"]["wear"]
        report["native_rounding"].append(dict(tick=s["row"]["game_time"], unconditioned_power=972000,
            wear_numerator=str(w.numerator), wear_denominator=str(w.denominator), factor=1-float(w)/200,
            rounded_without_wear=972000, rounded_with_wear=reader.rounded_power(972000,w), actual_power=reader.rounded_power(972000,w)))
    report["damage_source_prerequisites"] = dict(id=uid(9),type="minecraft:zombie",tick=3740,exact_registry=True,
        native_hostile=True,native_may_target=True,native_society_source=False,position=[.5,1.,2.5],scope="controlled_single_original_hurt_input_not_autonomous_attack")
    report["damage"] = dict(requested=1.0, accepted=True, observation_overflow=False, before_hp=10.0, after_hp=9.0,
        observations=[dict(target=uid(3),attacker=uid(9),source="minecraft:mob_attack",damage=1.0,health=9.0,tick=3740)])
    report["injury"] = dict(api="HunterStateManager.injure",days=2,severity="MINOR",native_base_condition=.84,before_hp=9.0,after_hp=9.0,total_before=0,total_after=1)
    return states, report


def native_payload(value, forced=None):
    if forced == 4: return 4, struct.pack(">q", value)
    if type(value) is bool: return 1, bytes([value])
    if type(value) is int: return 4, struct.pack(">q", value)
    if type(value) is float: return 6, struct.pack(">d", value)
    if type(value) is str:
        raw=value.encode();return 8, struct.pack(">H",len(raw))+raw
    if type(value) is bytes: return 7, struct.pack(">i",len(value))+value
    if type(value) is tuple: return 11,struct.pack(">i",len(value))+b"".join(struct.pack(">i",v) for v in value)
    if type(value) is list:
        children=[native_payload(v) for v in value];kind=children[0][0] if children else 10
        assert all(k==kind for k,_ in children)
        return 9,bytes([kind])+struct.pack(">i",len(children))+b"".join(v for _,v in children)
    if type(value) is dict:
        data=bytearray()
        for key,item in value.items():
            kind,raw=native_payload(item);data+=bytes([kind])+native_payload(key)[1]+raw
        return 10,bytes(data)+b"\0"
    raise AssertionError(type(value))


def write_adopted(root, states, report, mutate=lambda *_: None):
    state=states["adopted"]
    life=json.dumps(state["life"],separators=(",",":")).encode()
    data=dict(simulationCycle=0,hunters=[state[label]["native"] for label in ("older","younger")],
              huntersgates_society_services=dict(life=life))
    world=dict(Data=dict(Time=100));clock=dict(data=state["clock"])
    mutate(data,world,clock)
    row=report["phases"]["adopted"];row["life_sha256"]=hashlib.sha256(data[reader.SERVICES]["life"]).hexdigest()
    for name,value in (("level.dat",world),("data/hunter_society.dat",dict(data=data)),("data/huntersgates_living_time.dat",clock)):
        path=root/"adopted"/name;path.parent.mkdir(parents=True,exist_ok=True)
        path.write_bytes(gzip.compress(b"\x0a\0\0"+native_payload(value)[1]))
        row["native_files"][name]=hashlib.sha256(path.read_bytes()).hexdigest()


class NativePhysiologyReaderControls(unittest.TestCase):
    def assert_transition_rejected(self, change):
        states,report=sample();change(states,report)
        with self.assertRaises((ValueError,KeyError,TypeError,AssertionError)):reader.transitions(states,report)

    def assert_observation_rejected(self, change):
        states,report=sample();proof=reader.transitions(states,report);change(states,report)
        with self.assertRaises((ValueError,KeyError,TypeError,AssertionError)):reader.verify_observations(states,report,proof)

    def test_real_fraction_pause_reopen_model(self):
        states,report=sample();proof=reader.transitions(states,report);reader.verify_observations(states,report,proof)
        self.assertLess(proof["first_power"],proof["original_power"])

    def test_original_nonzero_equipment_enters_the_unchanged_power_formula(self):
        states,report=sample()
        for label,bonus in (("older",603),("younger",487)):
            for phase,state in states.items():
                native=state[label]["native"]; native["equipmentPowerBonus"]=bonus
                native["power"]=reader.rounded_power(972000+bonus,state[label]["wear"],.84 if phase=="original-injury" and label=="older" else 1)
        for row,phase in zip(report["native_rounding"],("first-paused","resumed","second-paused","file-reopened")):
            actual=states[phase]["older"]["native"]["power"]
            row.update(unconditioned_power=972603,rounded_without_wear=972603,rounded_with_wear=actual,actual_power=actual)
        proof=reader.transitions(states,report);reader.verify_observations(states,report,proof)
        self.assertEqual(proof["original_power"],972603)
        self.assertLess(proof["first_power"],proof["original_power"])

    def test_later_native_equipment_change_is_still_rejected(self):
        states,report=sample()
        states["first-paused"]["older"]["native"]["equipmentPowerBonus"]=603
        with self.assertRaisesRegex(ValueError,"Physiology changed original identity"):
            reader.transitions(states,report)

    def test_equipment_bonus_cannot_be_omitted_from_the_native_power_baseline(self):
        states,report=sample()
        for state in states.values():state["older"]["native"]["equipmentPowerBonus"]=603
        with self.assertRaisesRegex(ValueError,"representable original power change"):
            reader.transitions(states,report)

    def test_hostile_source_needs_each_original_admission_predicate(self):
        for key,value in (("exact_registry",False),("native_hostile",False),("native_may_target",False),("native_society_source",True)):
            with self.subTest(key=key):self.assert_observation_rejected(lambda s,r:r["damage_source_prerequisites"].__setitem__(key,value))

    def test_hostile_source_requires_original_entity_type_identity_and_position(self):
        for key,value in (("id","sololeveling:hunter"),("UUID",tuple(struct.unpack(">4i",uuid.UUID(uid(88)).bytes))),("Pos",[99.,1.,2.5]),("Health",0.0),("NoAI",0)):
            with self.subTest(key=key):self.assert_observation_rejected(lambda s,r:s["before-physical"]["hostile"]["body"].__setitem__(key,value))

    def test_copied_society_peer_cannot_supply_the_hostile_receipt(self):
        for tags in ({"hs_managed_presence":1},{"hs_raid_helper":1},{"hs_profile_id":uid(2)}):
            with self.subTest(tags=tags):self.assert_observation_rejected(lambda s,r:s["original-injury"]["hostile"]["body"].__setitem__("NeoForgeData",tags))

    def test_original_friendly_younger_body_cannot_replace_the_hostile_event(self):
        self.assert_observation_rejected(lambda s,r:r["damage"]["observations"][0].__setitem__("attacker",r["bodies"]["younger"]))

    def test_original_gson_float_spellings_match_exact_native_float_bits(self):
        states,report=sample(); before=struct.unpack(">f",bytes.fromhex("45059b33"))[0]; after=struct.unpack(">f",bytes.fromhex("4505999e"))[0]
        states["before-physical"]["older"]["body"]["Health"]=before
        states["original-injury"]["older"]["body"]["Health"]=after
        report["damage"].update(before_hp=2137.7,after_hp=2137.601)
        report["damage"]["observations"][0].update(health=2137.601,damage=.09876543)
        report["injury"].update(before_hp=2137.601,after_hp=2137.601)
        self.assertNotEqual(before,2137.7);self.assertNotEqual(after,2137.601)
        proof=reader.transitions(states,report);reader.verify_observations(states,report,proof)

    def test_one_float32_ulp_cannot_change_any_observed_hp_field(self):
        for section,key in (("damage","before_hp"),("damage","after_hp"),("event","health"),("injury","before_hp"),("injury","after_hp")):
            def mutate(states,report):
                row=report["damage"]["observations"][0] if section=="event" else report[section]
                bits=struct.unpack(">I",struct.pack(">f",row[key]))[0]
                row[key]=struct.unpack(">f",struct.pack(">I",bits+1))[0]
            with self.subTest(section=section,key=key):self.assert_observation_rejected(mutate)

    def test_missing_native_float_observation_remains_a_rejection(self):
        for section,key in (("damage","before_hp"),("damage","after_hp"),("injury","before_hp"),("injury","after_hp")):
            with self.subTest(section=section,key=key):self.assert_observation_rejected(lambda s,r:r[section].pop(key))
        self.assert_observation_rejected(lambda s,r:r["damage"]["observations"][0].pop("health"))

    def test_float32_rejects_nonfinite_bool_and_unrepresentable_range(self):
        for value in (float("nan"),float("inf"),-float("inf"),True,False,None,"9",1e100):
            with self.subTest(value=value),self.assertRaises(ValueError):reader.float32_bits(value)

    def test_native_hp_cannot_use_an_inexact_double_to_hide_a_difference(self):
        self.assert_observation_rejected(lambda s,r:s["before-physical"]["older"]["body"].__setitem__("Health",10.0000000001))

    def test_fraction_noncanonical_or_width(self):
        for value in [dict(numerator="01",denominator="2"),dict(numerator="1",denominator="0"),dict(numerator="2",denominator="4"),
                      dict(numerator=str(1<<512),denominator="1"),dict(numerator="1",denominator=str(1<<320)),dict(numerator=1,denominator="2")]:
            with self.subTest(value=value),self.assertRaises(ValueError):reader.fraction(value)

    def test_solar_phase_normalization(self):
        for point in [dict(solar_day=0,phase="DAWN",**exact(0)),dict(solar_day=0,phase="DAYLIGHT",**exact(1)),dict(solar_day=True,phase="DAYLIGHT",**exact(0))]:
            with self.subTest(point=point),self.assertRaises(ValueError):reader.solar(point)

    def test_original_adopted_file_decode(self):
        with tempfile.TemporaryDirectory() as directory:
            states,report=sample();root=Path(directory);write_adopted(root,states,report)
            actual=reader.read_phase(root,report,"adopted")
            self.assertEqual(actual["older"]["wear"],0);self.assertEqual(actual["older"]["native"]["power"],972000)

    def test_original_legacy_rank_record_is_not_continued_evolution(self):
        states,report=sample()
        for s in states.values():
            for label in ("older","younger"):s[label]["native"]["huntersgates_growth"]=legacy(report[label])
        for check in report["adoption_checks"]:check["growth_schema"]=1
        proof=reader.transitions(states,report);reader.verify_observations(states,report,proof)
        with tempfile.TemporaryDirectory() as directory:
            root=Path(directory);write_adopted(root,states,report)
            self.assertEqual(reader.read_phase(root,report,"adopted")["older"]["native"]["huntersgates_growth"]["schema"],1)

    def test_continued_growth_and_foreign_legacy_metadata_are_rejected(self):
        for key,value in (("evolution",{}),("schema",2),("hunter_id",uid(99)),("base_awakening_power",900001),("training",1)):
            states,report=sample();native=states["adopted"]["older"]["native"];native["huntersgates_growth"]=legacy(report["older"])
            native["huntersgates_growth"][key]=value
            with self.subTest(key=key),self.assertRaises(ValueError):reader.legacy_growth(native,report["older"],0)

    def test_the_existing_legacy_owner_cannot_be_deleted_for_acceptance(self):
        states,report=sample()
        for s in states.values():
            for label in ("older","younger"):s[label]["native"]["huntersgates_growth"]=legacy(report[label])
        states["resumed"]["older"]["native"].pop("huntersgates_growth")
        with self.assertRaisesRegex(ValueError,"rank record"):reader.transitions(states,report)

    def test_changed_original_profile_still_fails_adoption(self):
        for key,value in (("same_native_profile",False),("changed_native_fields",["marketGold"]),("same_legacy_growth",False),
                          ("continued_evolution_absent",False),("growth_quarantine_absent",False)):
            with self.subTest(key=key):self.assert_observation_rejected(lambda s,r:r["adoption_checks"][0].__setitem__(key,value))

    def test_original_files_refuse_clock_or_growth_substitution(self):
        mutations=[lambda d,w,c:c["data"].__setitem__("pause_reason","EXTERNAL_TIME_CHANGE"),
                   lambda d,w,c:w["Data"].__setitem__("Time",101),
                   lambda d,w,c:d["hunters"][0].__setitem__("huntersgates_growth",{}),
                   lambda d,w,c:d["hunters"].append(deepcopy(d["hunters"][0]))]
        for mutate in mutations:
            with self.subTest(mutate=mutate),tempfile.TemporaryDirectory() as directory:
                states,report=sample();root=Path(directory);write_adopted(root,states,report,mutate)
                with self.assertRaises(ValueError):reader.read_phase(root,report,"adopted")

    def test_changed_native_file_hash_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            states,report=sample();root=Path(directory);write_adopted(root,states,report)
            with (root/"adopted/level.dat").open("ab") as stream:stream.write(b"changed")
            with self.assertRaisesRegex(ValueError,"hash differs"):reader.read_phase(root,report,"adopted")

    def test_record_foreign_identity_and_unknown_fields(self):
        for key,value in [("hunter",uid(99)),("adoption",uid(99)),("civil_adoption",uid(99)),("schema",2),("schema",True),("extra",0)]:
            states,_=sample();s=states["first-paused"];s["older"]["record"][key]=value
            with self.subTest(key=key),self.assertRaises(ValueError):reader.validate_record(s["older"]["record"],s["policy"],s["civil"],s["older"]["person"],0)

    def test_every_record_field_required(self):
        for key in reader.RECORD_KEYS:
            states,_=sample();s=states["first-paused"];s["older"]["record"].pop(key)
            with self.subTest(key=key),self.assertRaises(ValueError):reader.validate_record(s["older"]["record"],s["policy"],s["civil"],s["older"]["person"],0)

    def test_future_wear_record_cannot_outpace_civil_age(self):
        states,_=sample();s=states["first-paused"];s["older"]["record"]["observed_years"]=exact(61)
        with self.assertRaisesRegex(ValueError,"ahead"):reader.validate_record(s["older"]["record"],s["policy"],s["civil"],s["older"]["person"],0)

    def test_ordinary_native_growth_name_is_not_an_addon_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            states,report=sample();root=Path(directory);write_adopted(root,states,report,lambda d,w,c:d["hunters"][0].__setitem__("ordinaryGrowthHint",1))
            reader.read_phase(root,report,"adopted")

    def test_no_retrospective_age_or_wear(self):
        self.assert_transition_rejected(lambda s,r:s["adopted"]["older"]["record"].__setitem__("adopted_years",exact(59)))

    def test_skipped_real_tick(self):
        self.assert_transition_rejected(lambda s,r:s["first-paused"]["row"].__setitem__("game_time",1299))

    def test_no_same_tick_reload_time_jump(self):
        self.assert_transition_rejected(lambda s,r:s["file-reopened"]["row"].__setitem__("game_time",3701))

    def test_disabled_interval_is_not_banked(self):
        self.assert_transition_rejected(lambda s,r:s["resumed"]["older"].__setitem__("wear",Fraction(13,8760)))

    def test_younger_native_profile_is_not_worn(self):
        self.assert_transition_rejected(lambda s,r:s["first-paused"]["younger"].__setitem__("wear",Fraction(1,730)))

    def test_policy_replacement_is_not_pause_resume(self):
        self.assert_transition_rejected(lambda s,r:s["resumed"].__setitem__("policy",dict(s["resumed"]["policy"],adoption=uid(99))))

    def test_original_clock_cannot_be_replaced(self):
        self.assert_transition_rejected(lambda s,r:s["resumed"]["clock"].__setitem__("epoch",uid(99)))

    def test_real_solar_speed_must_explain_elapsed_ticks(self):
        self.assert_transition_rejected(lambda s,r:s["first-paused"]["clock"].__setitem__("position",dict(solar_day=0,phase="NIGHT",**exact(0))))

    def test_original_integer_power_must_change(self):
        self.assert_transition_rejected(lambda s,r:s["first-paused"]["older"]["native"].__setitem__("power",972000))

    def test_native_awakened_power_calibration_is_checked(self):
        self.assert_transition_rejected(lambda s,r:s["adopted"]["older"]["native"].__setitem__("power",972001))

    def test_original_xp_and_wallet_remain_owned(self):
        for field in ("xp","marketGold","combatFatigue"):
            with self.subTest(field=field):self.assert_transition_rejected(lambda s,r:s["resumed"]["older"]["native"].__setitem__(field,999))

    def test_injury_control_does_not_excuse_resource_changes(self):
        self.assert_transition_rejected(lambda s,r:s["original-injury"]["older"]["native"].__setitem__("marketGold",999))

    def test_same_tick_full_life_reopen_equality(self):
        self.assert_transition_rejected(lambda s,r:s["file-reopened"]["life"].__setitem__("unexpected",1))

    def test_same_tick_full_profile_replay_equality(self):
        self.assert_transition_rejected(lambda s,r:s["same-tick-replay"]["older"]["native"].__setitem__("nativeHistory","changed"))

    def test_stale_owner_must_refuse_projection_without_mutation(self):
        for key,value in (("distinct_owner",False),("stale_condition",.99),("stale_unchanged",False)):
            with self.subTest(key=key):self.assert_observation_rejected(lambda s,r:r["owner_reopen"].__setitem__(key,value))

    def test_rounding_cannot_borrow_another_phase(self):
        self.assert_observation_rejected(lambda s,r:r["native_rounding"].__setitem__(1,deepcopy(r["native_rounding"][0])))

    def test_missing_or_forged_rounding_receipt(self):
        self.assert_observation_rejected(lambda s,r:r["native_rounding"].pop())
        self.assert_observation_rejected(lambda s,r:r["native_rounding"][0].__setitem__("actual_power",972000))

    def test_actual_native_damage_source_body_and_tick(self):
        for key,value in (("source","minecraft:generic"),("target",uid(99)),("attacker",uid(99)),("tick",3739)):
            with self.subTest(key=key):self.assert_observation_rejected(lambda s,r:r["damage"]["observations"][0].__setitem__(key,value))

    def test_no_fake_damage_or_event_overflow(self):
        for key,value in (("accepted",False),("after_hp",10.0),("observation_overflow",True)):
            with self.subTest(key=key):self.assert_observation_rejected(lambda s,r:r["damage"].__setitem__(key,value))

    def test_damage_event_is_not_reused(self):
        self.assert_observation_rejected(lambda s,r:r["damage"]["observations"].append(deepcopy(r["damage"]["observations"][0])))

    def test_injury_cannot_invent_hp_recovery_or_prior_counter(self):
        for key,value in (("after_hp",10.0),("total_before",1),("severity","SEVERE"),("days",1)):
            with self.subTest(key=key):self.assert_observation_rejected(lambda s,r:r["injury"].__setitem__(key,value))


if __name__ == "__main__":unittest.main()
