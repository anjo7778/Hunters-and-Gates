import hashlib
import json
from pathlib import Path
import re
import sys
import unittest
from unittest.mock import patch

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
import verify_progression_qualification as gate
from integration_acceptance import SCOPES,SLR_REQUIRED,SLR_REQUIRED_GROUPS,validate_jobs

class FullSlrProgressionTests(unittest.TestCase):
    def fixture(self):
        jobs=[{'id':i,'name':name,'run_id':42,'run_attempt':1,'head_sha':'a'*40,
            'status':'completed','conclusion':'success','steps':[{'name':step,'status':'completed','conclusion':'success'}
                for step in steps]} for i,(name,steps) in enumerate(SLR_REQUIRED.items(),1)]
        jobs.append({'id':1000,'name':'progression-slr-acceptance','run_id':42,'run_attempt':1,'head_sha':'a'*40,'status':'in_progress'})
        return [{'total_count':len(jobs),'jobs':jobs}],{name:{'result':'success'} for name in SLR_REQUIRED_GROUPS}
    def validate(self,pages,needs):return validate_jobs(pages,needs,'a'*40,42,1,scope='progression-slr')
    def test_all_original_eleven_leaves_and_seventy_seven_steps_are_identical(self):
        self.assertIs(SCOPES['progression-slr'][2],SCOPES['slr'][2]);self.assertIs(SCOPES['progression-slr'][3],SCOPES['slr'][3])
        self.assertEqual(len(SLR_REQUIRED),11);self.assertEqual(sum(map(len,SLR_REQUIRED.values())),77)
        self.assertEqual(self.validate(*self.fixture()),[])
    def test_missing_failed_skipped_wrong_source_and_mixed_attempts_cannot_pass(self):
        for name in SLR_REQUIRED:
            for mode in ['missing','failure','skipped','source','attempt']:
                with self.subTest(name=name,mode=mode):
                    pages,needs=self.fixture();job=next(j for j in pages[0]['jobs'] if j['name']==name)
                    if mode=='missing':pages[0]['jobs'].remove(job);pages[0]['total_count']-=1
                    elif mode=='source':job['head_sha']='b'*40
                    elif mode=='attempt':job['run_attempt']=2
                    else:job['conclusion']=mode
                    self.assertTrue(self.validate(pages,needs))
        for group in SLR_REQUIRED_GROUPS:
            pages,needs=self.fixture();needs[group]['result']='skipped';self.assertTrue(self.validate(pages,needs))
    def test_original_native_rendered_and_integration_step_bodies_are_unchanged(self):
        filename='.github/workflows/slr-gameplay-compatibility.yml'
        pins=json.loads((ROOT/'tests/fixtures/progression-original-workflow-steps.json').read_text())[filename]
        self.assertEqual(len(pins),5)
        text=(ROOT/filename).read_text(encoding='utf-8')
        for name,digest in pins.items():
            body=re.search(rf'(?ms)^  {re.escape(name)}:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)',text).group(1)
            self.assertEqual(hashlib.sha256(body[body.index('    steps:\n'):].encode()).hexdigest(),digest,name)
    def test_every_provider_group_keeps_old_routes_and_requires_exact_branch_dispatch(self):
        text=(ROOT/'.github/workflows/slr-gameplay-compatibility.yml').read_text(encoding='utf-8')
        self.assertRegex(text,r'qualify_progression:\n(?:.*\n){3}        default: false')
        for name in SLR_REQUIRED_GROUPS:
            body=re.search(rf'(?ms)^  {re.escape(name)}:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)',text).group(1)
            condition=re.search(r'^    if: (.+)$',body,re.M).group(1)
            self.assertIn("github.ref == 'refs/heads/checkpoint/slr-gameplay-compatibility-20261206'",condition)
            self.assertIn("github.event_name == 'pull_request'",condition)
            self.assertIn("github.ref == '"+gate.BRANCH+"' && inputs.qualify_progression",condition)
            self.assertIn("github.event_name == 'workflow_dispatch'",condition)
        self.assertIn('python tools/verify_progression_qualification.py --scope slr --jobs',text)
        self.assertIn('    needs: [native, monarch_aura, routing, rendered]',text)
        old=re.search(r'(?ms)^  integration-slr-acceptance:\n(.*?)(?=^  [A-Za-z0-9_-]+:\n|\Z)',text).group(1)
        self.assertIn("if: ${{ !cancelled() && github.event_name == 'pull_request' && github.base_ref == 'main'",old)
    def test_scope_cannot_relabel_another_workflow_as_optional_provider_qualification(self):
        env={'GITHUB_EVENT_NAME':'workflow_dispatch','GITHUB_WORKFLOW':'Hunter powers addon',
            'GITHUB_REPOSITORY':gate.REPOSITORY,'GITHUB_REF':gate.BRANCH,'GITHUB_SHA':'a'*40}
        event={'repository':{'full_name':gate.REPOSITORY},'inputs':{'qualify_progression':'true'}}
        with self.assertRaises(ValueError):gate.checkout_identity(ROOT,env,event,SCOPES['progression-slr'][0])
        env['GITHUB_WORKFLOW']='SLR gameplay compatibility'
        with self.assertRaises(ValueError):gate.checkout_identity(ROOT,env,event)
        def checked(repo,*args):
            if args==('rev-parse','HEAD'):return 'a'*40
            if args==('rev-parse','a'*40+'^{tree}'):return 'b'*40
            return ''
        with patch.object(gate,'checked',checked):
            self.assertEqual(gate.checkout_identity(ROOT,env,event,SCOPES['progression-slr'][0])['head'],'a'*40)

if __name__=='__main__':unittest.main()
