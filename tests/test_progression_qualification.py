import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
import verify_progression_qualification as gate
from integration_acceptance import REQUIRED,REQUIRED_GROUPS,SCOPES,validate_jobs

class DispatchIdentityTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(prefix='progression-gate-',dir=os.environ.get('HG_QUALIFICATION_TEMP'))
        self.addCleanup(self.temp.cleanup);self.repo=Path(self.temp.name)
        self.env=dict(os.environ)
        for key in ('GIT_DIR','GIT_WORK_TREE','GIT_INDEX_FILE'):self.env.pop(key,None)
        self.git('init','-q');self.git('config','user.name','Qualification control')
        self.git('config','user.email','qualification@example.invalid')
        (self.repo/'tracked.txt').write_text('reviewed\n');self.git('add','tracked.txt');self.git('commit','-qm','reviewed')
        self.base=self.git('rev-parse','HEAD')
        (self.repo/'tracked.txt').write_text('candidate\n');self.git('commit','-qam','candidate')
        self.head=self.git('rev-parse','HEAD')
        self.workflow={'GITHUB_EVENT_NAME':'workflow_dispatch','GITHUB_WORKFLOW':'Hunter powers addon',
            'GITHUB_REPOSITORY':gate.REPOSITORY,'GITHUB_REF':gate.BRANCH,'GITHUB_SHA':self.head}
        self.event={'repository':{'full_name':gate.REPOSITORY},'inputs':{'qualify_progression':'true'}}
        self.base_patch=patch.object(gate,'REVIEWED_BASE',self.base);self.base_patch.start();self.addCleanup(self.base_patch.stop)
    def git(self,*args):
        return subprocess.run(['git','-C',str(self.repo),*args],env=self.env,capture_output=True,text=True,check=True).stdout.strip()
    def identity(self):return gate.checkout_identity(self.repo,self.workflow,self.event)
    def test_real_clean_descendant_checkout_is_exact_dispatch_receipt(self):
        identity=self.identity()
        self.assertEqual(identity['checkout'],self.head);self.assertEqual(identity['head'],self.head)
        self.assertEqual(identity['reviewed_base'],self.base);self.assertEqual(identity['source_mode'],'exact_development_dispatch')
        self.assertNotIn('pull_request',identity)
    def test_wrong_event_workflow_repository_branch_and_sha_are_rejected(self):
        for key,value in [('GITHUB_EVENT_NAME','push'),('GITHUB_WORKFLOW','Other workflow'),
                ('GITHUB_REPOSITORY','fork/Hunters-and-Gates'),('GITHUB_REF','refs/heads/main'),
                ('GITHUB_REF','refs/heads/development/sans-redesign'),('GITHUB_SHA',self.base),('GITHUB_SHA','not-a-sha')]:
            with self.subTest(key=key,value=value):
                original=self.workflow[key];self.workflow[key]=value
                try:
                    with self.assertRaises((ValueError,subprocess.SubprocessError)):self.identity()
                finally:self.workflow[key]=original
    def test_missing_false_and_noncanonical_requests_cannot_enable_full_lane(self):
        for value in [None,False,0,1,'false','True','1','']:
            with self.subTest(value=value):
                self.event['inputs']['qualify_progression']=value
                with self.assertRaises(ValueError):self.identity()
        self.event['inputs']['qualify_progression']=True;self.assertEqual(self.identity()['checkout'],self.head)
    def test_event_repository_must_match_the_authorized_repository(self):
        self.event['repository']['full_name']='fork/Hunters-and-Gates'
        with self.assertRaises(ValueError):self.identity()
    def test_tracked_changes_and_wrong_reviewed_lineage_are_rejected(self):
        (self.repo/'tracked.txt').write_text('uncommitted\n')
        with self.assertRaises(ValueError):self.identity()
        self.git('checkout','--','tracked.txt')
        orphan=self.git('commit-tree',self.git('rev-parse','HEAD^{tree}'),'-m','unrelated')
        self.git('checkout','--detach',orphan);self.workflow['GITHUB_SHA']=orphan
        with self.assertRaises(ValueError):self.identity()

def workflow_job(text,name):
    match=re.search(rf'(?ms)^  {re.escape(name)}:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)',text)
    if match is None:raise AssertionError('Missing workflow job: '+name)
    return match.group(1)

class FullInventoryTests(unittest.TestCase):
    def fixture(self):
        jobs=[{'id':i,'name':name,'run_id':42,'run_attempt':1,'head_sha':'a'*40,
            'status':'completed','conclusion':'success','steps':[{'name':step,'status':'completed','conclusion':'success'}
                for step in steps]} for i,(name,steps) in enumerate(REQUIRED.items(),1)]
        jobs.append({'id':1000,'name':'progression-acceptance','run_id':42,'run_attempt':1,'head_sha':'a'*40,'status':'in_progress','conclusion':None})
        return [{'total_count':len(jobs),'jobs':jobs}],{name:{'result':'success'} for name in REQUIRED_GROUPS}
    def validate(self,pages,needs):return validate_jobs(pages,needs,'a'*40,42,1,scope='progression')
    def test_identical_original_thirty_seven_leaves_and_one_hundred_fifty_three_steps(self):
        self.assertIs(SCOPES['progression'][2],SCOPES['powers'][2]);self.assertIs(SCOPES['progression'][3],SCOPES['powers'][3])
        self.assertEqual(len(REQUIRED),37);self.assertEqual(sum(map(len,REQUIRED.values())),153)
        self.assertEqual(self.validate(*self.fixture()),[])
    def test_each_missing_failed_skipped_or_wrong_source_original_leaf_is_rejected(self):
        for name in REQUIRED:
            for mode in ('missing','failure','skipped','wrong_source'):
                with self.subTest(name=name,mode=mode):
                    pages,needs=self.fixture();job=next(j for j in pages[0]['jobs'] if j['name']==name)
                    if mode=='missing':pages[0]['jobs'].remove(job);pages[0]['total_count']-=1
                    elif mode=='wrong_source':job['head_sha']='b'*40
                    else:job['conclusion']=mode
                    self.assertTrue(self.validate(pages,needs))
    def test_missing_critical_step_wrong_attempt_and_incomplete_group_are_rejected(self):
        pages,needs=self.fixture();pages[0]['jobs'][0]['steps'].pop()
        self.assertTrue(self.validate(pages,needs))
        pages,needs=self.fixture();pages[0]['jobs'][0]['run_attempt']=2
        self.assertTrue(self.validate(pages,needs))
        pages,needs=self.fixture();needs['workshop-restart']['result']='skipped'
        self.assertTrue(self.validate(pages,needs))
    def test_every_original_native_rendered_and_publishing_step_body_is_unchanged(self):
        pins=json.loads((ROOT/'tests/fixtures/progression-original-workflow-steps.json').read_text())
        for filename,jobs in pins.items():
            text=(ROOT/filename).read_text(encoding='utf-8')
            for name,expected in jobs.items():
                with self.subTest(filename=filename,name=name):
                    job=workflow_job(text,name);steps=job[job.index('    steps:\n'):]
                    self.assertEqual(hashlib.sha256(steps.encode()).hexdigest(),expected)
    def test_parent_and_workshop_dispatch_are_narrow_opt_in_and_keep_original_pr_routes(self):
        powers=(ROOT/'.github/workflows/powers.yml').read_text(encoding='utf-8')
        self.assertIn("cancel-in-progress: ${{ !inputs.qualify_progression && !startsWith(github.ref, 'refs/heads/release/') && github.head_ref != 'feature/phase4-final-acceptance' }}",powers)
        self.assertRegex(powers,r'qualify_progression:\n(?:.*\n){3}        default: false')
        legacy="github.event_name == 'pull_request' && startsWith(github.head_ref, 'integration/system-stability-')"
        for name in ['native-city-smoke','workshop-preflight','workshop-restart']:
            job=workflow_job(powers,name)
            self.assertIn(legacy,job);self.assertIn("github.event_name == 'workflow_dispatch'",job)
            self.assertIn("github.ref == '"+gate.BRANCH+"'",job);self.assertIn('inputs.qualify_progression',job)
        for filename in ['phase6-workshop-preflight.yml','phase6-workshop-restart.yml']:
            text=(ROOT/'.github/workflows'/filename).read_text(encoding='utf-8')
            self.assertIn("inputs.progression_candidate && github.event_name == 'workflow_dispatch' && github.ref == '"+gate.BRANCH+"'",text)
            self.assertIn("github.event.pull_request.head.repo.full_name == github.repository",text)
            self.assertIn("startsWith(github.head_ref, 'integration/system-stability-')",text)
            self.assertIn("inputs.integration_candidate || inputs.progression_candidate",text)
        original=workflow_job(powers,'integration-acceptance')
        self.assertIn('if: ${{ !cancelled() && '+legacy+' }}',original)
        newer=workflow_job(powers,'progression-acceptance')
        expected=re.search(r'^    needs: (.+)$',original,re.M).group(1)
        self.assertIn('    needs: '+expected,newer)
        self.assertIn('contents: read',newer);self.assertIn('actions: read',newer)
    def test_authorized_branch_and_reviewed_base_are_pinned(self):
        self.assertEqual(gate.BRANCH,'refs/heads/development/shared-uncapped-progression-20261209')
        self.assertEqual(gate.REVIEWED_BASE,'65fd35aeec8200cf58aff5d9ad180e502e28e757')

if __name__=='__main__':unittest.main()
