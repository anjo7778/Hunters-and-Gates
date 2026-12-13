from copy import deepcopy
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
import uuid

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
import run_alpha2_shared_monarch as runner


def starting(identity='frost'):
    research={'destruction':['monarch_destruction_heart'],'frost':['monarch_frost_guardians'],
              'evolution':['monarch_evolution_predator'],'iron_body':['monarch_iron_tempered_counter']}.get(identity,[])
    return {'identity':identity,'alpha2':True,'fresh':True,'shared':1,'ranged':1,'mode':'LIVING_WORLD','seed':9,
            'start':{'scope':'historical_job_mastery_research_license_component','level':150,'intelligence':180,
                     'vitality':180,'initial_mana':19000,'remaining_skill_points':390,'license':'S','initial_credits':0,
                     'equipment':'ordinary_unenchanted_diamond','historical_family_mastery':'TRANSCENDENT',
                     'historical_research':research,'initial_iron':32 if identity=='creation' else 0,
                     'later_earned_records_supplied':False}}


def donor(row):
    identity=row['identity'];divine=row['returned_stages'][-1]
    routes=['NATIVE_MELEE','PAID_MANIFESTATION_MELEE' if identity=='iron_body' else 'PAID_MONARCH']
    if identity=='frost':routes.append('FROST_GUARDIAN')
    manifestation='monarch_'+('iron' if identity=='iron_body' else identity)+'_manifestation'
    abilities=list(dict.fromkeys((manifestation,runner.PAID_ATTACKS[identity])))
    return {'schema':1,'status':'passed','identity':identity,'actor':row['actor'],
            'scope':'actual_protected_donor_GOD_combat_routes_not_God_victory_or_loot',
            'divine_attempt':divine['attempt'],'divine_return':divine['return'],
            'gate':str(uuid.uuid4()),'instance':str(uuid.uuid4()),'boss':str(uuid.uuid4()),
            'original_factory_body':True,'native_god_protection':True,'native_shadow_identity':False,'native_divine_blade':False,
            'boss_defeated':False,'public_scope_rejected':True,'original_paid_lease_replay_rejected':True,
            'initial_boss_health':1000,'initial_boss_max':1000,'final_boss_health':900,'final_boss_max':1000,
            'native_ticks':200,'maximum_ticks':6000,'routes':{r:{'hits':1,'damage':20.0} for r in routes},'required_routes':routes,
            'paid_inputs':[{'ability':a,'receipt':str(uuid.uuid4()),'native_tick':100+i*24,'paid':10,
                            'mana_before':1000-i*10,'mana_after':990-i*10} for i,a in enumerate(abilities)]}


def s_admission(actor,identity='frost'):
    # Synthetic verifier input, never native qualification. The expected power
    # steps are fixed from the pinned S/150 formula rather than this verifier.
    powers=(40910,41067,41223,41378,41532,41686,41838,41989,42140)
    initial={'points':390,'stats':{'strength':150,'vitality':180,'intelligence':180,'speed':150,'perception':150,'durability':150},
             'resources':{'health':20,'max_health':20,'absorption':0,'level':150,'previous_level':150,'xp':0,
                          'mana_capacity':19000,'mana_balance':19000,'native_mana':19000,'gold':0,'food':20,'saturation':5},
             'power':40910,'solo_allowed':False,'target_power':21000,'gate_rank':6,'hunter_rank_score':6,
             'native_gate_rank':6,'native_gate_rank_source':'DungeonExpansionCompatibility.gateRank',
             'assessment_state':'PROVISIONAL','native_power_requirement':True,'national_level':False}
    final=deepcopy(initial);final.update({'points':310,'power':42140,'solo_allowed':True});final['stats']['strength']=230
    gate=str(uuid.uuid4())
    inputs=[{'sequence':i,'native_tick':100,'button':0,'amount':10,'loaded_position':[100,80,100],
             'points_before':390-10*i,'points_after':380-10*i,'strength_before':150+10*i,'strength_after':160+10*i,
             'power_before':powers[i],'power_after':powers[i+1],'solo_before':False,'solo_after':i==7,
             'other_native_state_and_owners_unchanged':True} for i in range(8)]
    return {'schema':2,'scope':'original_native_available_points_for_ordinary_s_entry','identity':identity,'actor':actor,
            'gate':gate,'maximum_inputs':39,'initial':initial,'inputs':inputs,'final':final,'active_gate_after_native_entry':gate}


class SharedMonarchEvidenceChecks(unittest.TestCase):
    def test_distinct_approach_receipts_cannot_qualify_boss_combat(self):
        uid=lambda:str(uuid.uuid4())
        actor,instance,boss,event=uid(),uid(),uid(),uid()
        example=dict(actor=actor,instance=instance,boss=boss,native_ticks=500,
                     paid_inputs=[dict(native_tick=300,receipt=event)])
        payment=dict(actor=actor,instance=instance,ability='monarch_iron_rebuke',receipt=uid(),target=uid(),
                     age=127,native_tick=210,paid=40,mana_before=200,mana_after=160,cooldown=300)
        def verify(rows,reported=None):
            runner.field_defense(dict(example,approach_inputs=rows),
                                 '\n'.join('HG_FIELD_PAID '+json.dumps(x) for x in (rows if reported is None else reported)))
        verify([payment])
        with self.assertRaises(ValueError):verify([payment],[])
        with self.assertRaises(ValueError):verify([payment,dict(payment,native_tick=255)])
        for key,value in [('receipt',event),('ability','monarch_iron_manifestation'),('target',boss),
                          ('actor',uid()),('instance',uid()),('native_tick',310),('mana_after',200),('cooldown',0)]:
            with self.subTest(field=key),self.assertRaises(ValueError):
                verify([dict(payment,**{key:value})])

    def test_contextual_panel_consumes_only_original_divine_bank(self):
        actor=str(uuid.uuid4())
        rows=[]
        points,strength,vitality=364,248,198
        while points:
            amount=10 if points>=10 else 1
            guard=len(rows)<18
            rows.append(dict(actor=actor,tick=6891+len(rows),amount=amount,button=3 if guard else 0,
                             before=points,after=points-amount,strength_before=strength,vitality_before=vitality,
                             strength_after=strength+(0 if guard else amount),vitality_after=vitality+(amount if guard else 0)))
            points,strength,vitality=points-amount,rows[-1]['strength_after'],rows[-1]['vitality_after']
        def observe(items):
            return runner.contextual_investment('\n'.join('HG_AUTHORITY_INVESTMENT '+json.dumps(r) for r in items),actor,364)
        self.assertEqual(observe(rows),dict(vitality=180,strength=184,actions=40))
        for change in (dict(actor=str(uuid.uuid4())),dict(amount=True),dict(strength_before=300,strength_after=310),
                       dict(vitality_after=500),dict(after=0),dict(button=3),dict(tick=6891)):
            with self.subTest(change=change),self.assertRaises(ValueError):
                observe(rows[:18]+[dict(rows[18],**change)]+rows[19:])
        for invalid in (rows[1:],rows[:-1],rows+[rows[-1]],[]):
            with self.assertRaises(ValueError):
                observe(invalid)

    def test_field_allocation_cannot_stand_in_for_initial_180_point_comparison(self):
        actor=str(uuid.uuid4())
        def log(budget):
            marks=[]
            points, strength, vitality=364,248,198
            while points:
                amount=10 if points>=10 else 1
                guard=364-points<budget
                row=dict(actor=actor,tick=7101+len(marks),amount=amount,button=3 if guard else 0,
                         before=points,after=points-amount,strength_before=strength,vitality_before=vitality,
                         strength_after=strength+(0 if guard else amount),vitality_after=vitality+(amount if guard else 0))
                marks.append("HG_AUTHORITY_INVESTMENT "+json.dumps(row))
                points,strength,vitality=row['after'],row['strength_after'],row['vitality_after']
            return "\n".join(marks)
        self.assertEqual(runner.contextual_investment(log(120),actor,364,field_balance=True),
                         dict(vitality=120,strength=244,actions=40))
        with self.assertRaises(ValueError):runner.contextual_investment(log(120),actor,364)
        for other in (110,130,180):
            with self.assertRaises(ValueError):runner.contextual_investment(log(other),actor,364,field_balance=True)

    def test_citadel_is_measured_separately_before_contextual_entry(self):
        actor,gate,instance=(str(uuid.uuid4()) for _ in range(3))
        settled=dict(kind="DIVINE",level=168,xp=123.5,points=190)
        bank=[]
        for tick in range(19):
            cash=190-tick*10
            row=dict(actor=actor,tick=tick+1,amount=10,button=3 if tick<18 else 0,before=cash,after=cash-10,
                     strength_before=248,strength_after=248 if tick<18 else 258,
                     vitality_before=198+10*tick,vitality_after=198+10*min(tick+1,18))
            bank.append("HG_AUTHORITY_INVESTMENT "+json.dumps(row))
        first=dict(actor=actor,identity="iron_body",age=1,gate=None,instance=None,step="before",health=124,
                   actual_contacts=0,walk_inputs=0,mana=1000,level=168,xp=123.5,points=0,cumulative_native_xp_delta=0)
        entered=dict(first,step="entered",age=10,gate=gate,instance=instance)
        defense=dict(entered,step="defense",age=25,mana=960,walk_inputs=7)
        final=dict(defense,step="returned",age=800,level=169,points=3,actual_contacts=11,cumulative_native_xp_delta=2696)
        payment=dict(receipt=str(uuid.uuid4()),mana_before=1000,mana_after=960,paid=40,actor=actor,
                     instance=instance,age=25,native_tick=200,ability="monarch_iron_rebuke",cooldown=120)
        controls=[dict(actor=actor,tick=820+i,button=0,amount=1,before=3-i,after=2-i,strength_before=258+i,
                       strength_after=259+i,vitality_before=378,vitality_after=378) for i in range(3)]
        def measure(last=final,cost=payment,inputs=controls):
            rows=bank+["HG_CITADEL_SPLIT health=124"]
            rows+=["HG_ALPHA21_CITADEL "+json.dumps(x) for x in (first,entered)]
            rows.append("HG_CITADEL_PAID "+json.dumps(cost))
            rows+=["HG_ALPHA21_CITADEL "+json.dumps(x) for x in (defense,last)]
            rows+=["HG_AUTHORITY_INVESTMENT "+json.dumps(x) for x in inputs]
            return runner.expedition_investment("\n".join(rows),actor,settled)
        self.assertEqual(measure()["expedition"]["gain"],2696)
        for mutation in (dict(points=6),dict(gate=actor),dict(instance=actor),dict(level=168),dict(xp=124),
                         dict(actor=gate),dict(health=0),dict(actual_contacts=0),dict(step="observed")):
            with self.subTest(change=mutation),self.assertRaises(ValueError):
                measure(last=dict(final,**mutation))
        for change in (dict(mana_after=961),dict(cooldown=0),dict(actor=gate),dict(instance=actor),
                       dict(ability="fake"),dict(age=24),dict(mana_before=999,mana_after=959)):
            with self.subTest(change=change),self.assertRaises(ValueError):
                measure(cost=dict(payment,**change))
        with self.assertRaises(ValueError):measure(inputs=controls[:-1])
        with self.assertRaises(ValueError):measure(inputs=[dict(controls[0],strength_after=270)]+controls[1:])

    def test_challenge_requires_one_matching_refusal_and_distinct_registration(self):
        gate=str(uuid.uuid4())
        actor=str(uuid.uuid4())
        observation=dict(case=runner.CHALLENGE,actor=actor,gate=gate,native_rank=9,
                         solo_state='SPECIAL_AUTHORIZATION_REQUIRED',ordinary_denied=True,
                         challenge_registered=True,power=53704,gold_before=0,gold_after=0)
        data=dict(identity='iron_body',actor=actor,gate=gate,contextual=observation)
        marker='HG_ALPHA21_CONTEXTUAL_ADMISSION '
        console=marker+json.dumps(observation)
        self.assertEqual(observation,runner.contextual_receipt(data,console))
        for invalid in ('',console+'\n'+console,marker+'{}'):
            with self.assertRaises(ValueError):
                runner.contextual_receipt(data,invalid)
        for k,v in dict(case='old',actor=gate,gate=actor,native_rank=8,solo_state='FREE_SOLO',
                        ordinary_denied=False,challenge_registered=False,power=0,gold_after=1).items():
            changed={**observation,k:v}
            with self.subTest(key=k),self.assertRaises(ValueError):
                runner.contextual_receipt(dict(data,contextual=changed),marker+json.dumps(changed))


    def test_native_clock_requires_one_original_normal_server_schedule(self):
        row={'schema':1,'scope':'shared_monarch_entire_native_process',
             'wait_owner':'net.minecraft.server.MinecraftServer#waitUntilNextTick',
             'tick_rate':20.0,'nanoseconds_per_tick':50_000_000}
        line=runner.CLOCK_PREFIX+json.dumps(row)
        self.assertEqual(row,runner.native_clock(line))
        for bad in ('',line+'\n'+line,line.replace('MinecraftServer#','GameTestServer#'),
                    line.replace('20.0','100.0'),line.replace('50000000','10000000'),
                    line.replace('entire_native_process','build_wait_only')):
            with self.subTest(observation=bad):
                with self.assertRaises(ValueError):runner.native_clock(bad)
        for key,value in [('schema',True),('schema',1.0),('nanoseconds_per_tick',50_000_000.0),
                          ('nanoseconds_per_tick',True),('tick_rate',True)]:
            changed=deepcopy(row);changed[key]=value
            with self.subTest(field=key,value=value):
                with self.assertRaises(ValueError):runner.native_clock(runner.CLOCK_PREFIX+json.dumps(changed))

    def test_original_source_inventory_binds_paid_brood_runtime_hook_and_registration(self):
        hook='addon/src/main/java/com/huntersandgates/mixin/NativePaidBroodPurityMixin.java'
        registration='addon/src/main/resources/huntersgates.mixins.json'
        self.assertEqual(len(runner.SUPPORTING),len(set(runner.SUPPORTING)))
        self.assertTrue({hook,registration,'addon/src/main/java/com/huntersandgates/platform/PowerRuntime.java'}
                        <=set(runner.SUPPORTING))
        self.assertTrue(all((ROOT/path).is_file() for path in runner.SUPPORTING))
        config=json.loads((ROOT/registration).read_bytes())
        self.assertEqual(1,config['mixins'].count('NativePaidBroodPurityMixin'))

    def test_every_identity_requires_both_negative_guard_and_actual_positive_journey(self):
        self.assertEqual({'destruction','frost','evolution','plague','iron_body','creation','void'},set(runner.IDENTITIES))
        all_cases=[case for identity in runner.IDENTITIES for case in runner.cases(identity)]
        self.assertEqual(16,len(all_cases));self.assertEqual(16,len(set(all_cases)))
        self.assertEqual(4,len(runner.cases('plague')))
        for identity in set(runner.IDENTITIES)-{'plague'}:self.assertEqual(2,len(runner.cases(identity)))
        for unknown in ('shadow','judgment','frost ',None):
            with self.assertRaises(ValueError):runner.cases(unknown)
        for identity in runner.IDENTITIES:
            required=runner.cases(identity)
            xml=('<testsuite>'+''.join('<testcase name="'+c+'"/>' for c in required)+'</testsuite>').encode()
            runner.validate_report(xml,required,0)
            for replacement in (required[:-1],required+required[:1],[required[0],'copied_campaign']):
                replaced=('<testsuite>'+''.join('<testcase name="'+c+'"/>' for c in replacement)+'</testsuite>').encode()
                with self.assertRaises(ValueError):runner.validate_report(replaced,required,0)
            with self.assertRaises(ValueError):runner.validate_report(xml,required,1)

    def test_profile_rejects_copied_world_scope_or_changed_resources(self):
        for identity in runner.IDENTITIES:
            row=starting(identity);line=runner.PREFIX+json.dumps(row)
            self.assertEqual(row,runner.profile(line,identity))
            for changed in ('',line+'\n'+line,line+'\n'+runner.PREFIX+'{}'):
                with self.assertRaises(ValueError):runner.profile(changed,identity)
            for key,value in [('alpha2',False),('fresh',False),('shared',0),('ranged',0),('mode','LEGACY'),('seed',0),('identity','shadow')]:
                bad=deepcopy(row);bad[key]=value
                with self.assertRaises(ValueError):runner.profile(runner.PREFIX+json.dumps(bad),identity)
            for key,value in [('initial_mana',19001),('later_earned_records_supplied',True),('level',500),
                              ('historical_research',['invented_research']),('initial_credits',1),('license','GOD')]:
                bad=deepcopy(row);bad['start'][key]=value
                with self.assertRaises(ValueError):runner.profile(runner.PREFIX+json.dumps(bad),identity)

    def test_native_s_entry_conserves_initial_bank_and_stops_at_first_real_qualification(self):
        actor=str(uuid.uuid4());row=s_admission(actor,'plague')
        self.assertEqual(row,runner.validate_s_admission(row,'plague',actor))
        self.assertEqual((310,230,42140),(row['final']['points'],row['final']['stats']['strength'],row['final']['power']))
        mutations=[lambda r:r.update({'scope':'fixture_stat_refill'}),lambda r:r.update({'actor':str(uuid.uuid4())}),
                   lambda r:r.update({'gate':actor}),lambda r:r.update({'active_gate_after_native_entry':str(uuid.uuid4())}),
                   lambda r:r.update({'maximum_inputs':40}),lambda r:r.update({'inputs':[]}),
                   lambda r:r['initial'].update({'points':400}),lambda r:r['initial']['stats'].update({'strength':230}),
                   lambda r:r['initial'].update({'native_power_requirement':False}),lambda r:r['initial'].update({'national_level':True}),
                   lambda r:r['initial'].update({'target_power':20000}),lambda r:r['final']['resources'].update({'mana_balance':19001}),
                   lambda r:r['final']['resources'].update({'health':21,'max_health':21}),
                   lambda r:r['final']['resources'].update({'xp':1}),lambda r:r['final']['stats'].update({'vitality':181}),
                   lambda r:r['inputs'][0].update({'points_after':390}),lambda r:r['inputs'][0].update({'strength_after':170}),
                   lambda r:r['inputs'][1].update({'sequence':0}),lambda r:r['inputs'][1].update({'native_tick':99}),
                   lambda r:r['inputs'][0].update({'button':4}),lambda r:r['inputs'][0].update({'amount':80}),
                   lambda r:r['inputs'][0].update({'other_native_state_and_owners_unchanged':False}),
                   lambda r:r['inputs'][0].update({'solo_after':True}),lambda r:r['inputs'][0].update({'power_after':42000}),
                   lambda r:r['inputs'][1].update({'loaded_position':[101,80,100]}),
                   lambda r:r['inputs'][1].update({'points_before':390}),lambda r:r['inputs'][0].update({'points_after':float('nan')}),
                   lambda r:r['final'].update({'points':390}),lambda r:r['final'].update({'solo_allowed':False})]
        for mutate in mutations:
            bad=deepcopy(row);mutate(bad)
            with self.assertRaises(ValueError):runner.validate_s_admission(bad,'plague',actor)
        # A ninth genuine-sized transaction is still invalid once input eight
        # already made native solo entry available. More spending is not proof.
        bad=deepcopy(row);extra=deepcopy(bad['inputs'][-1]);extra.update({'sequence':8,'points_before':310,'points_after':300,
                'strength_before':230,'strength_after':240,'power_before':42140,'power_after':42289,'solo_before':True})
        bad['inputs'].append(extra)
        with self.assertRaises(ValueError):runner.validate_s_admission(bad,'plague',actor)

    def test_positive_native_s_input_log_must_match_and_cannot_borrow_negative_input_evidence(self):
        row=s_admission(str(uuid.uuid4()),'plague');line=runner.ADMISSION_PREFIX+json.dumps(row)
        self.assertEqual(row,runner.admission_console(line,row))
        negative='HG_ALPHA2_SHARED_MONARCH_NEGATIVE_S_ADMISSION '+json.dumps(row)
        for console in ('',negative,line+'\n'+line,line.replace('42140','42141')):
            with self.assertRaises(ValueError):runner.admission_console(console,row)
        self.assertEqual(row,runner.admission_console(negative+'\n'+line,row))

    def test_native_s_identity_is_independent_of_the_original_provisional_display(self):
        actor=str(uuid.uuid4());row=s_admission(actor,'plague')
        for state in ('initial','final'):row[state]['gate_rank']=5
        before=deepcopy(row)
        self.assertEqual(row,runner.validate_s_admission(row,'plague',actor))
        self.assertEqual(before,row,'Validation cannot upgrade or reroll the public A estimate')
        for state in ('initial','final'):
            for native_rank in (1,5,7,9,6.0,'6',None):
                bad=s_admission(actor,'plague');bad[state]['native_gate_rank']=native_rank
                self.assertEqual(6,bad[state]['gate_rank'])
                with self.subTest(state=state,native_rank=native_rank):
                    with self.assertRaises(ValueError):runner.validate_s_admission(bad,'plague',actor)
            for key in ('native_gate_rank','native_gate_rank_source'):
                bad=s_admission(actor,'plague');bad[state].pop(key)
                with self.assertRaises(ValueError):runner.validate_s_admission(bad,'plague',actor)
            bad=s_admission(actor,'plague');bad[state]['native_gate_rank_source']='public_snapshot'
            with self.assertRaises(ValueError):runner.validate_s_admission(bad,'plague',actor)
        bad=deepcopy(row);bad['schema']=1
        with self.assertRaises(ValueError):runner.validate_s_admission(bad,'plague',actor)
        bad=deepcopy(row);bad['final']['gate_rank']=6
        with self.assertRaises(ValueError):runner.validate_s_admission(bad,'plague',actor)
        for state in ('initial','final'):
            bad=deepcopy(row);bad[state]['assessment_state']='FIELD_VERIFIED'
            with self.assertRaises(ValueError):runner.validate_s_admission(bad,'plague',actor)

    def test_earned_journey_requires_every_distinct_return_exact_native_files_and_same_actor_god_observation(self):
        # Example bytes exercise host rejection only. They cannot be used as
        # native passing evidence because an actual source-bound process/XML,
        # profile and native saved-policy validation are separately mandatory.
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp);identity='frost';directory=root/'shared-monarch-evidence'/identity;directory.mkdir(parents=True)
            stages=[]
            for kind in runner.KINDS:
                stage={'kind':kind,'attempt':str(uuid.uuid4()),'return':str(uuid.uuid4())}
                for source in ('player','world'):
                    path=directory/(kind.lower()+'-'+source+'.original.nbt');data=(kind+' '+source).encode();path.write_bytes(data)
                    stage[source+'_file']=str(path.relative_to(root));stage[source+'_sha256']=hashlib.sha256(data).hexdigest()
                stages.append(stage)
            row={'schema':1,'identity':identity,'status':'passed','starting':starting()['start'],'actor':str(uuid.uuid4()),
                 'original_paid_casts':10,'original_paid_mana':100,'native_ticks':2000,'returned_stages':stages,
                 'real_donor_god_continuation':True,'natural_first_job_qualified':False,'rendered_survival_qualified':False}
            row['ordinary_s_admission']=s_admission(row['actor'],identity)
            path=directory/'journey.original.json';god=directory/'god.original.json'
            native_god=donor(row);god.write_text(json.dumps(native_god))
            def check(value):
                path.write_text(json.dumps(value));return runner.evidence(root,identity,starting())
            self.assertEqual('passed',check(row)['journey']['status'])
            mutations=[lambda r:r['returned_stages'].pop(),
                       lambda r:r['returned_stages'].reverse(),
                       lambda r:r['returned_stages'][1].update({'attempt':r['returned_stages'][0]['attempt']}),
                       lambda r:r['returned_stages'][1].update({'return':r['returned_stages'][0]['return']}),
                       lambda r:r['returned_stages'][0].update({'return':r['returned_stages'][0]['attempt']}),
                       lambda r:r['returned_stages'][0].update({'player_file':'../foreign.nbt'}),
                       lambda r:r['returned_stages'][0].update({'player_file':r['returned_stages'][1]['player_file']}),
                       lambda r:r['returned_stages'][0].update({'world_sha256':'0'*64}),
                       lambda r:r.update({'original_paid_mana':0}),lambda r:r.update({'original_paid_casts':0}),
                       lambda r:r.update({'original_paid_casts':True}),lambda r:r.update({'actor':str(uuid.UUID(int=0))}),
                       lambda r:r.pop('ordinary_s_admission'),lambda r:r['ordinary_s_admission']['final'].update({'points':390}),
                       lambda r:r.update({'real_donor_god_continuation':False}),lambda r:r.update({'natural_first_job_qualified':True})]
            for mutate in mutations:
                bad=deepcopy(row);mutate(bad)
                with self.assertRaises(ValueError):check(bad)
            mutations=[lambda r:r.update({'actor':str(uuid.uuid4())}),lambda r:r.update({'scope':'god_victory'}),
                       lambda r:r.update({'divine_attempt':str(uuid.uuid4())}),lambda r:r.update({'divine_return':str(uuid.uuid4())}),
                       lambda r:r.update({'original_factory_body':False}),lambda r:r.update({'native_god_protection':False}),
                       lambda r:r.update({'native_shadow_identity':True}),lambda r:r.update({'native_divine_blade':True}),
                       lambda r:r.update({'original_paid_lease_replay_rejected':False}),lambda r:r.update({'public_scope_rejected':False}),
                       lambda r:r.update({'final_boss_max':1}),lambda r:r.update({'boss_defeated':True}),
                       lambda r:r.update({'native_ticks':6001}),lambda r:r.update({'boss':r['gate']}),
                       lambda r:r['routes']['PAID_MONARCH'].update({'hits':0}),
                       lambda r:r['routes']['FROST_GUARDIAN'].update({'damage':0}),
                       lambda r:r['required_routes'].remove('FROST_GUARDIAN'),
                       lambda r:r.update({'paid_inputs':[]}),
                       lambda r:r['paid_inputs'][0].update({'paid':0}),
                       lambda r:r['paid_inputs'][0].update({'mana_after':0}),
                       lambda r:r['paid_inputs'][1].update({'receipt':r['paid_inputs'][0]['receipt']}),
                       lambda r:r['paid_inputs'][1].update({'ability':'ice_1'})]
            for mutate in mutations:
                bad=deepcopy(native_god);mutate(bad);god.write_text(json.dumps(bad))
                with self.assertRaises(ValueError):check(row)
            god.unlink()
            with self.assertRaises(ValueError):check(row)


if __name__=='__main__':unittest.main()
