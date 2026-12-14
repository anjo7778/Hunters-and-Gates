import json
import sys
import tempfile
import unittest
import uuid
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools'))
import prepare_alpha21_judgment_client as prep
import run_alpha21_judgment_client as client
import prepare_sans_x11_keys as xkeys
import world_backup
import run_alpha21_judgment_association as association


def fresh():
    return str(uuid.uuid4())


class ClientReceipts(unittest.TestCase):
    def test_party_return_keeps_contact_deadline_and_distinct_payments(self):
        row = {k:fresh() for k in ("owner","entered_instance","reservation_gate","portal","commit","damage_event")}
        action = dict(age=252, root="bone_barrage", target=fresh(), event=fresh(), paid=57, before=100, after=43, cooldown=100)
        refusal = dict(age=280, root="gaster_blaster", target=fresh(), before=50, after=50, cooldown=0)
        row.update(entry_tick=120, shot_tick=220, contact_age=228, completed_tick=700, exit_tick=771, home_tick=772,
                   age=812, returned_owner=row["owner"], released=True, career_raids=1, raid_clear_qualified=False,
                   followup=[action,refusal])
        row.update(opening_automatic=False, paid=40, opening_casts=[dict(
            id=row["commit"], actor=row["owner"], ability="gaster_blaster", paid=40)])
        association.verify_party_return(row)
        original = row["opening_casts"][0]
        for altered in [dict(opening_automatic=True), dict(opening_casts=[]),
                        dict(opening_casts=[original, original]), dict(paid=20),
                        *(dict(opening_casts=[original | change]) for change in
                          [dict(actor=fresh()), dict(id=fresh()), dict(ability="sans_emergency_shortcut")])]:
            with self.assertRaises(ValueError):
                association.verify_party_return(row | altered)
        for change in [dict(contact_age=601,followup=[]),dict(age=6229),dict(shot_tick=120),dict(exit_tick=699),
                       dict(home_tick=771),dict(age=811),dict(released=False),dict(career_raids=2),
                       dict(raid_clear_qualified=True),dict(returned_owner=fresh()),dict(portal=row["entered_instance"]),
                       dict(followup=[action,dict(action,age=290)]),dict(followup=[dict(action,age=251)]),
                       dict(followup=[dict(action,after=42)]),dict(followup=[dict(refusal,cooldown=1)]),
                       dict(followup=[dict(action,event=row["commit"])]),dict(followup=[dict(refusal,after=40)])]:
            with self.subTest(change=change),self.assertRaises(ValueError):
                association.verify_party_return(row|change)

    def test_software_render_affinity_cap(self):
        for cpus, expected in ((1, 1), (2, 1), (3, 2), (4, 3), (16, 3)):
            self.assertEqual(client.software_render_workers(cpus), expected)

    def test_charging_then_dissipation_cannot_prove_firing(self):
        def capture(phase, age):
            node = dict(kind="STANDARD", charge=8, phase=phase, age=age)
            return dict(native_screen="none", original_render_admitted=True,
                        actual_frame=dict(nodes=[node]), actual_beam_width=1)
        rows = {"gaster-charging": capture("CHARGING", 6), "gaster-firing": capture("FIRING", 8)}
        result = dict(visual_variant="standard", captures=rows)
        self.assertTrue(client.verify_gaster_frames(result, {}))
        for phase, age in (("DISSIPATING", 14), ("CHARGING", 7), ("FIRING", 7)):
            with self.subTest(phase=phase, age=age), self.assertRaises(ValueError):
                rows["gaster-firing"] = capture(phase, age)
                client.verify_gaster_frames(result, {})

    def test_elite_replay_uses_three_process_baseline_and_separate_scaling_reader(self):
        # Dispatch the same call as --elite. A four-argument scaling verifier
        # used to shadow this function and only failed after four launches.
        with tempfile.TemporaryDirectory() as tmp:
            dest = Path(tmp)
            with self.assertRaisesRegex(ValueError, r"evidence\.json"):
                association.verify_elite(dest, "source", "run")
            baseline = dict(source="source", run="run", mastery="INTERMEDIATE", processes=[1,2,3],
                            sha256={stage + ".json": "0"*64 for stage in ("first","reopen","eye")})
            (dest / "first.json").write_text("{}", encoding="utf8")
            for override in (dict(source="other"), dict(run="other"), dict(processes=[1,2,2]),
                             dict(mastery="ADVANCED"), dict(sha256={}), dict(processes=[True,2,3])):
                (dest / "evidence.json").write_text(json.dumps(baseline | override), encoding="utf8")
                with self.subTest(override=override), self.assertRaisesRegex(ValueError, "prior Intermediate"):
                    association.verify_elite(dest, "source", "run")
            (dest / "evidence.json").write_text(json.dumps(baseline), encoding="utf8")
            with self.assertRaisesRegex(ValueError, "prior evidence changed"):
                association.verify_elite(dest, "source", "run")
            with self.assertRaisesRegex(ValueError, r"practice-policy\.dat"):
                association.verify_scaled_victory(dest, "practice", "titan", {})

    def test_reopened_elite_needs_the_same_victory_in_a_new_process(self):
        owner, receipt, victim, run = fresh(), fresh(), fresh(), fresh()
        old = dict(stage="elite", status="passed", pid=4, source="ci", run=run, owner=owner,
                   receipt=receipt, elite_target=victim)
        row = dict(pid=5, owner=owner, receipt=receipt, carried_elite=victim)
        prior = dict(source="ci", run=run, receipt=receipt, target=victim)
        def check(current=row, previous=old, proof=prior):
            return association.carried_victory(current, previous, proof, [1,2,3], "ci", run)
        self.assertEqual(victim, check())
        for bad in (dict(pid=4), dict(owner=fresh()), dict(receipt=fresh()), dict(carried_elite=fresh())):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                check(current=row | bad)
        for bad in (dict(pid=2), dict(status="failed"), dict(stage="scaling"), dict(elite_target=fresh())):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                check(previous=old | bad)
        for bad in (dict(source="other"), dict(run=fresh()), dict(receipt=fresh()), dict(target=fresh())):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                check(proof=prior | bad)

    def test_elite_requires_uninterrupted_original_health_and_separate_paid_casts(self):
        victim, event = fresh(), fresh()
        a = dict(target=victim, cast=event, age=22, impact=39, cooldown=240, before=100., after=55., loss=45.,
                 paid=19, mana_before=500., mana_after=481.)
        b = dict(a, cast=fresh(), age=262, impact=287, before=55., after=0., loss=55.)
        row = dict(elite_target=victim, elite_once=True, strikes=[a,b], age=287)
        self.assertEqual(victim, association.elite_strikes(row, []))
        for k,v in dict(target=fresh(), cast=event, age=261, impact=343, cooldown=239, before=54., after=1.,
                        loss=54., paid=0, mana_after=500.).items():
            with self.subTest(field=k), self.assertRaises(ValueError):
                association.elite_strikes(dict(row, strikes=[a,dict(b, **{k:v})]), [])
        for used in ([victim],[event],[b["cast"]]):
            with self.assertRaises(ValueError):association.elite_strikes(row, used)


    def test_original_target_window_before_arm_and_keydown(self):
        def rows(start):
            return [dict(renderFrame=start+i,clientTick=2*i+start,preToPostNanos=20_000_000,
                         postToPostNanos=80_000_000) for i in range(8)]
        result=dict(target_ready_frame=8,target_frames_before_arm=rows(9),
                    precast_frames_at_keydown=rows(16),visual_at_keydown=dict(server_ticks_since_armed=199))
        client.verify_target_window(result)
        for label,bad in [('target_ready_frame',9),('target_frames_before_arm',rows(10)[:7]),
                ('target_frames_before_arm',rows(17)),('precast_frames_at_keydown',rows(11)[:4]+rows(18)[4:]),
                ('precast_frames_at_keydown',rows(16)[:7]+[dict(rows(16)[7],postToPostNanos=80_000_001)]),
                ('visual_at_keydown',dict(server_ticks_since_armed=200))]:
            with self.assertRaises(ValueError):
                client.verify_target_window({**result,label:bad})

    def test_controlled_kill_is_unique_and_persists_earlier_history(self):
        from verify_native_parking_commission import NbtTag as T
        import struct
        def token(v):return T(11,list(struct.unpack('>4i',uuid.UUID(v).bytes)))
        def record(v):return T(10,{v:token(receipt)})
        owner,receipt,body,other=[str(uuid.uuid4()) for _ in range(4)]
        hit=dict(owner=owner,receipt=receipt,target=body,before_hp=100,after_hp=0)
        prior={'karma':record(other)}
        current=dict(prior,elite=record(body))
        association.check_victory(prior,current,hit)
        for bad in [prior,dict(current,karma=record(owner)),dict(current,elite=record(other)),
                    dict(current,elite=T(10,{body:token(owner)})),dict(current,gates=record(body)),
                    dict(current,elite=T(10,{body:token(receipt),other:token(receipt)}))]:
            with self.assertRaises(ValueError):association.check_victory(prior,bad,hit)
        for bad in [dict(hit,after_hp=1),dict(hit,before_hp=10),dict(hit,target=owner)]:
            with self.assertRaises(ValueError):association.check_victory(prior,current,bad)

    def test_two_new_paid_victims_keep_exact_original_elite_and_prior_marks(self):
        from verify_native_parking_commission import NbtTag as T
        import struct
        owner,receipt,original,one,two,other,mark=[fresh() for _ in range(7)]
        def record(*targets, stamp=receipt):
            return T(10,{v:T(11,list(struct.unpack('>4i',uuid.UUID(stamp).bytes))) for v in targets})
        hit=dict(owner=owner,receipt=receipt,target=original)
        prior=dict(elite=record(original),karma=record(mark))
        after=dict(prior,elite=record(original,one,two))
        def check(before=prior,current=after,second=two,loss=100):
            association.check_reopened_victories(before,current,hit,
                    [dict(target=one,loss=100),dict(target=second,loss=loss)])
        check()
        for changed in [record(one,two),record(original,one),record(original,one,other),
                        record(original,one,two,other),record(original,one,two,stamp=owner)]:
            with self.assertRaises(ValueError):check(current=dict(after,elite=changed))
        for changed in [dict(after,gates=record(one)),dict(after,karma=record(other)),
                        dict(after,karma=record(mark,stamp=owner))]:
            with self.assertRaises(ValueError):check(current=changed)
        for target in [original,one,mark,owner,receipt,str(uuid.UUID(int=0))]:
            with self.assertRaises(ValueError):check(current=dict(after,elite=record(original,one,target)),second=target)
        with self.assertRaises(ValueError):check(loss=99)
        with self.assertRaises(ValueError):check(before=dict(prior,elite=record(original,one)))
        with self.assertRaises(ValueError):check(before=dict(prior,elite=record(original,stamp=owner)))

    def test_manifestation_has_one_real_interval_and_exact_retirement(self):
        row=dict(owner=fresh(),receipt=fresh())
        proof=dict(source=fresh(),event=fresh(),session=fresh(),request_tick=10,entry_tick=11,
                   maintenance_tick=31,dismiss_tick=31,retired_tick=36,paid=20,cooldown=13,upkeep=17,before=80,after=63)
        association.verify_manifestation(dict(row,manifestation=proof))
        for key,value in [("source",row["owner"]),("event",proof["session"]),("entry_tick",12),
                          ("request_tick",12),("paid",True),("cooldown",0),("maintenance_tick",30),
                          ("dismiss_tick",30),("retired_tick",35),("upkeep",16),("before",float("inf")),("after",-1)]:
            with self.assertRaises(ValueError):
                association.verify_manifestation(dict(row,manifestation={**proof,key:value}))

    def setUp(self):
        self.marker = dict(victim=fresh(), source="a"*40, native_development="beginner",
                           visual_variant="association", owner=fresh())
        hits = [dict(target=fresh(), event=fresh(), tier=t, paid=20, age=17, loss=12.5)
                for t in ("BEGINNER", "BEGINNER", "INTERMEDIATE")]
        self.result = dict(client_mastery_hits=hits, receipts=[dict(event=fresh())],
                           second_encounter=dict(hits[-1]), second_encounter_receipt=hits[-1]["event"])

    def test_persistent_firing_needs_separate_paid_cycle(self):
        root, cycle = fresh(), fresh()
        debit = dict(event=cycle, tick=115, before=2000, after=1750, paid=250, volley=True)
        upkeep = dict(event=fresh(), tick=120, before=1750, after=1740, paid=10, volley=False)
        one = dict(target=fresh(), event=fresh(), funding=root, tick=108, loss=100)
        two = dict(target=fresh(), event=fresh(), funding=cycle, tick=123, loss=100)
        case = dict(controller=fresh(), root=root, owner=fresh(), receipt=fresh(), dismissed=True,
                    original_amounts=[2624]*2, applied_amounts=[2000]*2, start_tick=100, paid=500,
                    deploy_mana=2500, debits=[debit,upkeep], contacts=[one,two])
        case.update(stop_tick=126,projected=dict(tick=101,target=one["target"],damage=2624),
                    deployment_hud=dict(owner=case["owner"],session=fresh(),tick=105,maximum=2500,
                                        firing="VOLLEY",type="STANDARD",quantity=2,occupied=2,limit=2))
        for k,field,value in [("projected","damage",2048),("projected","target",two["target"]),
                              ("deployment_hud","owner",fresh()),("deployment_hud","tick",100),
                              ("deployment_hud","quantity",1),("deployment_hud","maximum",2400)]:
            with self.assertRaises(ValueError):
                association.verify_paid_cycles({**case,k:{**case[k],field:value}})
        association.verify_paid_cycles(case)
        for change in [dict(debits=[debit]), dict(debits=[dict(debit,paid=0),upkeep]),
                       dict(original_amounts=[2624,2048]), dict(dismissed=False),
                       dict(debits=[dict(debit,after=99,before=349),upkeep]),
                       dict(debits=[debit,dict(upkeep,tick=119)])]:
            with self.assertRaises(ValueError):
                association.verify_paid_cycles({**case, **change})
        for change in [dict(funding=root),dict(funding=upkeep["event"]),dict(loss=0),dict(tick=122),
                       dict(target=one["target"]),dict(event=one["event"])]:
            with self.assertRaises(ValueError):
                association.verify_paid_cycles(dict(case,contacts=[one,{**two, **change}]))

    def test_shutdown_needs_post_stop_chunk_flush(self):
        def log(lines):
            return "\n".join("[12:00:01] [Server thread/INFO] [minecraft/MinecraftServer]: " + x for x in lines)
        rows = ["Stopping server", "Saving players", "Saving worlds",
                "Saving chunks for level 'ServerLevel[native-world]'/minecraft:overworld",
                "ThreadedAnvilChunkStorage: All dimensions are saved"]
        association.verify_clean_shutdown(log(rows))
        for i in range(len(rows)):
            with self.assertRaises(ValueError):
                association.verify_clean_shutdown(log(rows[:i]+rows[i+1:]))
        for bad in [log(rows[-1:]+rows[:-1]),log(rows*2),log(rows)+"\nServerHangWatchdog",
                    log(rows)+"\n[Server thread/ERROR] failed",log(rows[:-1]+[rows[-1]+" incomplete"])]:
            with self.assertRaises(ValueError):
                association.verify_clean_shutdown(bad)

    def test_same_frame_slip(self):
        draw = dict(body=81, age=0, lean=-.225, x=.6, z=.8)
        def verify(pose, body=81, recorded=None):
            client.verify_slip(dict(paid_evasion_draw=pose),
                               dict(client_body=body, paid_evasion_draw=pose if recorded is None else recorded),
                               dict(x=12,z=-1), dict(x=15,z=3))
        verify(draw)
        with self.assertRaises(ValueError):
            verify(draw, body=82)
        with self.assertRaises(ValueError):
            verify(draw, recorded=dict(draw, age=1))
        for key, value in [('age',6),('age',-1),('lean',0),('lean',.225),('x',3),('z',-.8),
                           ('age',True),('x',float('nan')),('lean',float('inf'))]:
            with self.subTest(field=key,value=value),self.assertRaises(ValueError):
                verify(dict(draw, **{key:value}))

    def test_rotation_requires_three_distinct_earned_combinations(self):
        hits=[dict(age=t,cast=fresh(),target=fresh(),event=fresh() if i%3 else "",
                   root="gaster_blaster" if i%3==1 else "bone_barrage",
                   tier="EXPERT" if i==8 else "ADVANCED",capacity="MASTER" if i==8 else "ADVANCED",paid=40,mana_before=100,mana_after=60,loss=22)
              for i,t in enumerate([100,147,190,800,843,885,1500,1544,1588])]
        row=dict(rotation=hits,age=1588)
        association.rotation_contacts(row,[])
        for i,k,v in [(0,"event",fresh()),(2,"tier","EXPERT"),(8,"capacity","EXPERT"),(8,"tier","MASTER"),(4,"root","bone_barrage"),(1,"age",181),
                      (3,"age",790),(2,"target",hits[0]["target"]),(5,"event",hits[2]["event"]),
                      (7,"cast",hits[1]["cast"]),(8,"loss",0),(8,"paid",0)]:
            old,hits[i][k]=hits[i][k],v
            with self.subTest(index=i,key=k),self.assertRaises(ValueError):
                association.rotation_contacts(row,[])
            hits[i][k]=old

    def test_later_mastery_requires_all_six_separate_encounters(self):
        for phase,total,prior,final in [("pressure",16,"EXPERT","MASTER"),("synergy",18,"MASTER","TRANSCENDENT")]:
            hits=[dict(age=100+i//3*720+i%3*40,cast=fresh(),target=fresh(),
                       event="" if phase=="synergy" and i%3==0 else fresh(),
                       root="gaster_blaster" if i%3==1 else "bone_barrage",
                       capacity="MASTER" if phase=="pressure" and i<total-1 else "MONARCH",
                       tier=prior if i<total-1 else final,paid=40,mana_before=100,mana_after=60,loss=22)
                  for i in range(total)]
            row={phase:hits,"age":hits[-1]["age"]}
            association.study_contacts(row,phase,set())
            with self.assertRaises(ValueError):
                association.study_contacts(row,phase,{hits[-1]["target"]})
            for i,k,v in [(0,"tier",final),(4,"target",hits[1]["target"]),(3,"age",780),
                          (1,"event",""),(2,"cast",hits[1]["cast"]),(-1,"capacity","MASTER"),
                          (5,"loss",0),(7,"paid",0)]:
                old,hits[i][k]=hits[i][k],v
                with self.subTest(phase=phase,index=i,key=k),self.assertRaises(ValueError):
                    association.study_contacts(row,phase,set())
                hits[i][k]=old

    def test_paid_practice(self):
        ticks = [139, 382, 625, 1237, 1480, 1723, 2335, 2578]
        prior, original = fresh(), fresh()
        hits = [dict(target=fresh(), event=fresh(), age=t, cooldown=240, before_hp=100, after_hp=91, loss=9, mana_before=60, mana_after=40, paid=20,
                     tier="ADVANCED" if t == ticks[-1] else "INTERMEDIATE") for t in ticks]
        row = dict(owner=fresh(), receipt=fresh(), age=ticks[-1], practice=hits)
        check = lambda: association.practice_contacts(row, [prior], [original])
        self.assertEqual(check(), ([h["target"] for h in hits], hits[-1]["event"]))
        for index, key, value in [(0, "loss", 0), (3, "after_hp", 0), (5, "before_hp", 99), (2, "tier", "ADVANCED"), (3, "age", 1225), (1, "age", 378), (1, "cooldown", 239), (7, "age", 2701),
                                  (4, "paid", 0), (5, "mana_after", 20), (7, "target", prior),
                                  (6, "target", hits[0]["target"]), (0, "event", original),
                                  (7, "event", hits[0]["event"]), (7, "tier", "INTERMEDIATE")]:
            with self.subTest(field=key, i=index):
                old = hits[index][key]
                hits[index][key] = value
                with self.assertRaises(ValueError):
                    check()
                hits[index][key] = old

    def test_controlled_high_output_receipt_requires_actual_paid_combined_native_hit(self):
        row = dict(controlled_stat_fixture=True, repeat_blocked=True, intelligence=16_000_000, selected_fraction=.25,
                   original_amounts=[2624], applied_amounts=[2200], before_hp=100, after_hp=0, cooldown=45,
                   mana_before=10000, mana_after=7000, paid=3000, age=125, cast_tick=73)
        association.check_scaling(row)
        single = dict(row,original_amounts=[3280])
        association.check_scaling(single,titan=True)
        with self.assertRaises(ValueError):
            association.check_scaling(single)
        with self.assertRaises(ValueError):
            association.check_scaling(row,titan=True)
        for key, value in [("repeat_blocked",False), ("intelligence",4_000_000), ("selected_fraction",1),
                           ("original_amounts",[2048]), ("original_amounts",[1312,1312]), ("applied_amounts",[]),
                           ("applied_amounts",[float("inf")]), ("after_hp",100), ("mana_after",10000),
                           ("paid",0), ("cooldown",0), ("age",74), ("controlled_stat_fixture",False)]:
            with self.subTest(field=key),self.assertRaises(ValueError):
                association.check_scaling(dict(row, **{key:value}))

    def test_contacts(self):
        client.verify_earned_hits(self.result, self.marker)
        for field, value in [("loss", 0), ("loss", float("nan")), ("age", 100),
                             ("paid", False), ("tier", "INTERMEDIATE"),
                             ("event", self.result["receipts"][0]["event"]), ("target", self.marker["victim"])]:
            hit = self.result["client_mastery_hits"][1]
            old, hit[field] = hit[field], value
            with self.assertRaises(ValueError):
                client.verify_earned_hits(self.result, self.marker)
            hit[field] = old

    def test_isolated_command(self):
        command = ["./gradlew", "--no-daemon", "--max-workers=2", "-Dorg.gradle.jvmargs=-Xmx1536m",
                   "-Dorg.gradle.parallel=false", "-Palpha1Runtime=true",
                   "-PsansRangedClientOwner="+self.marker["owner"], "-PsansRangedClientVariant=association",
                   ":runSansRangedClient"]
        self.assertEqual(xkeys.client_command(command, self.marker, "a"*40, "association"), command)
        for invalid in [command+["runClient"], command[:5]+["-PfullPackRuntime=true"]+command[6:]]:
            with self.assertRaises(ValueError):
                xkeys.client_command(invalid, self.marker, "a"*40, "association")

    def test_first_process_only(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            run = fresh()
            record = root/"alpha2-association-evidence"/run
            backup = root/"alpha2-association"/run/"closed-beginner"
            world = backup/"world"
            record.mkdir(parents=True)
            (world/"playerdata").mkdir(parents=True)
            (world/"data").mkdir()
            player = world/"playerdata"/(self.marker["owner"]+".dat")
            policy = world/"data/huntersgates_world_powers.dat"
            player.write_bytes(b"original")
            policy.write_bytes(b"policy")
            (world/"level.dat").write_bytes(b"level")
            (record/"first-player.dat").write_bytes(player.read_bytes())
            (record/"first-policy.dat").write_bytes(policy.read_bytes())
            manifest = json.dumps(world_backup.describe(world))
            (backup/"manifest.json").write_text(manifest)
            (record/"closed-beginner.json").write_text(manifest)
            first = dict(self.marker, run=run, receipt=fresh(), outcome=fresh(), pid=11, status="passed")
            (record/"first.json").write_text(json.dumps(first))
            proof = dict(source="a"*40, run=run, paid_targets=4, processes=[11,12,13],
                         paid_eye=15, mastery="INTERMEDIATE", sha256={p.name: prep.digest(p) for p in record.iterdir()})
            (record/"evidence.json").write_text(json.dumps(proof))
            original, _, marker = prep.verified_input(root, "a"*40)
            self.assertEqual(original, backup)
            self.assertEqual(marker["association_receipt"], first["receipt"])
            with self.assertRaises(ValueError):
                prep.verified_input(root, "b"*40)
            player.write_bytes(b"later")
            with self.assertRaises(world_backup.BackupError):
                prep.verified_input(root, "a"*40)
