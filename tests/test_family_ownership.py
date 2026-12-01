"""Exercise immutable PR source diffs against a real, disposable Git merge checkout."""
from pathlib import Path
import importlib.util
import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
spec=importlib.util.spec_from_file_location('family_ownership_content',ROOT/'tools/family_content.py')
content=importlib.util.module_from_spec(spec);spec.loader.exec_module(content)


class FamilyOwnershipTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(prefix='hg-pr-ownership-');self.root=Path(self.temp.name)
        self.addCleanup(self.temp.cleanup)
        self.environment=dict(os.environ,GIT_CONFIG_NOSYSTEM='1',GIT_CONFIG_GLOBAL=os.devnull)
        self.hooks=self.root/'empty-hooks';self.hooks.mkdir()
        # The path validator needs only the ownership manifests, not gameplay/assets.
        for path in('powers/baseline.json','powers/lanes.json'):
            target=self.root/path;target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(ROOT/path,target)
        self.gate='powers/families/portals/status.md'
        self.shared='addon/src/main/java/com/huntersandgates/platform/PowerEngine.java'
        self.write(self.gate,'Original Gate status\n');self.write(self.shared,'Original shared fixture\n')
        self.git('init','--initial-branch=target','--template='+str(self.hooks))
        self.commit('Event base');self.base=self.git('rev-parse','HEAD')
        self.git('branch','power/spatial-field')
        self.write(self.shared,'Lead advances the shared engine after the event base\n')
        self.commit('Lead shared change')
        self.git('switch','power/spatial-field');self.write(self.gate,'Worker Gate contribution\n')
        self.commit('Worker family change');self.head=self.git('rev-parse','HEAD')
        self.git('switch','target');self.git('merge','--no-ff','--no-edit',self.head)
        self.merge=self.git('rev-parse','HEAD')

    def write(self,path,text):
        target=self.root/path;target.parent.mkdir(parents=True,exist_ok=True);target.write_text(text,encoding='utf-8')

    def git(self,*arguments):
        result=subprocess.run(['git','-c','user.name=Ownership regression','-c','user.email=ownership@example.invalid',
            '-c','commit.gpgsign=false','-c','core.autocrlf=false','-c','core.hooksPath='+str(self.hooks),*arguments],
            cwd=self.root,env=self.environment,capture_output=True,text=True)
        self.assertEqual(result.returncode,0,result.stderr);return result.stdout.strip()

    def commit(self,message):
        self.git('add','--all');self.git('commit','-m',message)

    def cli(self,*arguments):
        return subprocess.run([sys.executable,str(ROOT/'tools/family_content.py'),'--root',str(self.root),
            'owners','--lane','spatial-field',*arguments],cwd=self.root,env=self.environment,capture_output=True,text=True)

    def test_merge_checkout_reproduces_old_false_positive_but_source_head_passes(self):
        merged=content.ownership_paths(self.root,base=self.base)
        self.assertEqual(set(merged),{self.gate,self.shared})
        with self.assertRaisesRegex(content.ContentError,'outside spatial-field family ownership'):
            content.allowed_paths(self.root,'spatial-field',merged)
        source=content.ownership_paths(self.root,base=self.base,head=self.head)
        self.assertEqual(source,[self.gate])
        self.assertEqual(content.allowed_paths(self.root,'spatial-field',source)['status'],'passed')
        self.assertEqual(self.git('rev-parse','HEAD'),self.merge,'Ownership is read-only')

    def test_cli_explicit_event_head_passes_while_default_head_retains_old_behavior(self):
        previous=self.cli('--base',self.base)
        self.assertNotEqual(previous.returncode,0);self.assertIn(self.shared,previous.stderr)
        selected=self.cli('--base',self.base,'--head',self.head)
        self.assertEqual(selected.returncode,0,selected.stderr)
        self.assertEqual(json.loads(selected.stdout)['paths'],1)

    def test_real_shared_worker_edit_is_still_rejected_with_explicit_head(self):
        self.git('switch','-c','worker-shared-edit',self.head)
        shared_worker='tools/worker_shared_change.py';self.write(shared_worker,'Forbidden worker shared edit\n')
        self.commit('Worker edits a shared path');bad=self.git('rev-parse','HEAD')
        self.git('switch','target')
        selected=self.cli('--base',self.base,'--head',bad)
        self.assertNotEqual(selected.returncode,0);self.assertIn(shared_worker,selected.stderr)
        self.assertNotIn(self.shared,selected.stderr,'Lead-only changes must stay outside the worker diff')


if __name__=='__main__':unittest.main()
