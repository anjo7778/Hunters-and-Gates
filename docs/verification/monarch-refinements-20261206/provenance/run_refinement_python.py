"""Run only the selected client/evidence contracts and preserve exact input identities."""
from pathlib import Path
import datetime, gzip, hashlib, json, os, re, subprocess, sys, time
from source_checkpoint import capture

repo = Path(__file__).resolve().parent.parent / 'hunters-monarchs'
head = subprocess.check_output(['git','rev-parse','HEAD'],cwd=repo,text=True).strip()
tree = subprocess.check_output(['git','rev-parse','HEAD^{tree}'],cwd=repo,text=True).strip()
stamp = datetime.datetime.now(datetime.UTC).strftime('%Y%m%dT%H%M%S')
output = Path('/tmp/hunters-monarchs-verification-20261206') / ('final-client-python-'+head[:8]+'-'+stamp)
output.mkdir(); (output/'temporary').mkdir()
modules = ['test_family_client_probes','test_client_evidence','test_monarch_gallery']
command = [sys.executable,'-B','-m','unittest','-v',*modules]
overrides = {'PYTHONDONTWRITEBYTECODE':'1','PYTHONPATH':str(repo/'tests')+':'+str(repo/'tools'),
             'TMPDIR':str(output/'temporary')}
def write(name,value): (output/name).write_text(json.dumps(value,indent=2)+'\n')
def save_manifest(name,value):
    raw = (json.dumps(value,indent=2)+'\n').encode()
    packed = gzip.compress(raw,mtime=0)
    assert gzip.decompress(packed)==raw
    (output/(name+'.json.gz')).write_bytes(packed)
write('command.json',{'argv':command,'cwd':str(repo),'environment_overrides':overrides,
                     'allowed_test_modules':modules,'python_version':sys.version})
before=capture(); save_manifest('source-before',before)
start=time.monotonic()
print('Selected Python verification: '+str(output),flush=True)
with (output/'unittest.log').open('w') as stream:
    status=subprocess.call(command,cwd=repo,env=dict(os.environ,**overrides),stdout=stream,stderr=subprocess.STDOUT)
after=capture(); save_manifest('source-after',after)
raw=(output/'unittest.log').read_bytes(); log=raw.decode()
run=re.search(r'^Ran (\d+) tests? in ([0-9.]+)s$',log,re.M)
counts={module:len(re.findall(r'^test\S+ \('+re.escape(module)+r'\.[^\n]+\) \.\.\. ok$',log,re.M)) for module in modules}
tests=int(run.group(1)) if run else 0
stable=before['head']==after['head']==head and before['files']==after['files'] and before['validation_files']==after['validation_files']
passed=status==0 and tests>0 and sum(counts.values())==tests and re.search(r'^OK$',log,re.M) is not None and stable
summary={'schema':2,'status':'passed' if passed else 'failed','returncode':status,'passed':passed,
         'tests_run':tests,'passed_by_module':counts,'source_commit':head,'source_tree':tree,
         'source_stable':stable,'source_digest':before['source_digest'],'validation_digest':before['validation_digest'],
         'unittest_seconds':float(run.group(2)) if run else None,'wall_seconds':time.monotonic()-start,
         'unittest_log_sha256':hashlib.sha256(raw).hexdigest(),'test_modules':modules,
         'scope':'Selected Python catalogue/evidence contracts, including strict native-forward-follow-up rejection cases; not Java gameplay or full-client acceptance.'}
write('summary.json',summary)
write('artifact-index.json',{'files':[{'path':str(p.relative_to(output)),'bytes':p.stat().st_size,
      'sha256':hashlib.sha256(p.read_bytes()).hexdigest()} for p in sorted(output.rglob('*')) if p.is_file()]})
print(json.dumps(summary,indent=2),flush=True)
raise SystemExit(0 if passed else 1)
