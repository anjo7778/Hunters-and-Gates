"""Synthetic evidence controls; these do not produce runtime qualification."""
from pathlib import Path
from copy import deepcopy
import sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_shared_progression_journey as gate

class NativeProgressionJourneyEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.source='a'*40;self.host={'schema':1,'status':'passed','source':self.source,'source_mode':'exact_committed','scope':gate.SCOPE,'run':'933d00b5-3e27-480f-b461-03da956f58f1','processes':[]};self.reports={}
        for i,stage in enumerate(gate.STAGES):
            rows={}
            for n in gate.LEVELS:
                state={'level':n,'previous':0,'xp':.125,'max_xp':16*n+8,'points':7+3*n,'strength':10+n,'agility':20+n,
                       'perception':30+n,'vitality':40+n,'intelligence':50+n,'durability':60+n,'job':0,'rank':0,'system':True}
                row={'uuid':gate.identity(n),'raw_loaded':state,'raw_mp':123 if i<2 else 200}
                if i>0:row.update(after_login=deepcopy(state),after_login_mp=200,native_maximum_mp=300)
                if i==2:row.update(after_death=deepcopy(state),after_death_mp=300)
                rows[str(n)]=row
            self.reports[stage]={'schema':1,'status':'passed','stage':stage,'source':self.source,'run':'933d00b5-3e27-480f-b461-03da956f58f1','scope':gate.SCOPE,
                'world':'/disposable/native-world','os':'Linux','pid':i+1,'process_started':f'2026-12-09T23:00:0{i}Z','policy':0 if i==0 else 1,'boot_time':i*10,'finished_tick':(i+1)*10,'checkpoints':rows}
            self.host['processes'].append({'stage':stage,'pid':i+1,'exit_code':0,'timed_out':False,'wall_seconds':10})
    def test_complete_control(self):self.assertEqual(gate.validate(self.host,self.reports,self.source)['checkpoints'],8)
    def test_failed_missing_reordered_or_same_process_cannot_pass(self):
        for defect in ('failed','missing','order','same','policy','clock','source'):
            with self.subTest(defect=defect):
                h=deepcopy(self.host);r=deepcopy(self.reports)
                if defect=='failed':h['processes'][1]['exit_code']=1
                elif defect=='missing':r['adopted']['checkpoints'].pop('1000000')
                elif defect=='order':h['processes'].reverse()
                elif defect=='same':
                    for i,stage in enumerate(gate.STAGES):
                        r[stage]['pid']=1;r[stage]['process_started']='2026-12-09T23:00:00Z';h['processes'][i]['pid']=1
                elif defect=='policy':r['adopted']['policy']=0
                elif defect=='clock':r['reopened']['boot_time']=0
                else:h['source']='b'*40
                with self.assertRaises(ValueError):gate.validate(h,r,self.source)
    def test_free_points_rank_job_or_offline_mana_grants_are_rejected(self):
        for field,bad in [('points',100),('rank',1),('job',1),('xp',0),('strength',1)]:
            with self.subTest(field=field):
                r=deepcopy(self.reports);r['reopened']['checkpoints']['1000000']['after_death'][field]=bad
                with self.assertRaises(ValueError):gate.validate(self.host,r,self.source)
        r=deepcopy(self.reports);r['adopted']['checkpoints']['10']['raw_mp']=200
        with self.assertRaisesRegex(ValueError,'Offline adoption'):gate.validate(self.host,r,self.source)
    def test_native_login_may_refill_but_cannot_mint_or_lose_persisted_progression(self):
        for defect in ('negative','infinite','overdraw','changed_previous','changed_raw_mp'):
            with self.subTest(defect=defect):
                r=deepcopy(self.reports);row=r['reopened']['checkpoints']['10']
                if defect=='changed_previous':row['raw_loaded']['previous']=10
                elif defect=='changed_raw_mp':row['raw_mp']=123
                else:row['after_login_mp']={'negative':-1,'infinite':float('inf'),'overdraw':301}[defect]
                with self.assertRaises(ValueError):gate.validate(self.host,r,self.source)
    def test_linux_receipts_cannot_substitute_for_actual_windows_minecraft(self):
        self.assertEqual(gate.validate(self.host,self.reports,self.source,'Linux')['status'],'passed')
        with self.assertRaisesRegex(ValueError,'Actual Minecraft on Windows'):
            gate.validate(self.host,self.reports,self.source,'Windows')
        r=deepcopy(self.reports)
        for stage in gate.STAGES:r[stage]['os']='Windows 11'
        self.assertEqual(gate.validate(self.host,r,self.source,'Windows')['status'],'passed')
        with self.assertRaisesRegex(ValueError,'Actual Minecraft on Linux'):
            gate.validate(self.host,r,self.source,'Linux')

    def test_diagnostic_or_earned_combat_claim_cannot_replace_controlled_scope(self):
        for key,bad in [('source_mode','working_tree_diagnostic'),('scope','earned Sans combat'),('status','focused_passed')]:
            h=deepcopy(self.host);h[key]=bad
            with self.assertRaises(ValueError):gate.validate(h,self.reports,self.source)

if __name__=='__main__':unittest.main()
