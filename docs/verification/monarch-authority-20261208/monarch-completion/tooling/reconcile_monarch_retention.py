"""Preserve older raw copies alongside their newly compressed representations."""
from pathlib import Path
import gzip,hashlib,json,shutil,subprocess
root=Path(__file__).resolve().parent.parent
relative='docs/verification/monarch-authority-20261208/monarch-completion'
out=root/relative
record=json.loads((out/'retention.json').read_text(encoding='utf8'))
previous=json.loads(subprocess.check_output(['git','show','HEAD:'+relative+'/retention.json'],cwd=root,text=True))
for name,meta in previous['files'].items():
    if name not in record['files'] and (out/name).is_file():
        stored=(out/name).read_bytes();raw=gzip.decompress(stored) if meta['gzip'] else stored
        assert hashlib.sha256(stored).hexdigest()==meta['stored_sha256'] and hashlib.sha256(raw).hexdigest()==meta['original_sha256']
        record['files'][name]=dict(meta,preserved_from_previous_snapshot=True)
stages=record['finished_stages'];interrupted=[];finished=[]
for stage in stages:
    launch=json.loads((root/'work'/stage/'launch.json').read_text())
    (interrupted if launch['exit_code'] is None else finished).append(stage)
record.update(retained_stages=stages,finished_stages=finished,interrupted_retained=interrupted)
actual={p.relative_to(out).as_posix() for p in (out/'runs').rglob('*') if p.is_file()}
assert actual==set(record['files']),'Every retained run file must be mapped'
(out/'retention.json').write_text(json.dumps(record,indent=2)+'\n',encoding='utf8')
for name in ('package_monarch_completion.py','index_finish_runs.py','finish-run-index.json','reconcile_monarch_retention.py'):
    shutil.copyfile(root/'work'/name,out/'tooling'/name)
print(json.dumps(dict(original_files=len(record['files']),retained_runs=len(stages),finished_runs=len(finished),interrupted_unaccepted=interrupted)))
