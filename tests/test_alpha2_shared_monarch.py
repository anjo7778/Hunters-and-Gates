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


class SharedMonarchEvidenceChecks(unittest.TestCase):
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
