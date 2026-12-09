"""Losslessly retain finished local Monarch runs; never accept a running launch."""
from pathlib import Path
import gzip,hashlib,json,shutil,subprocess

root=Path(__file__).resolve().parent.parent
out=root/'docs/verification/monarch-authority-20261208/monarch-completion'
out.mkdir(parents=True,exist_ok=True)
previous=json.loads((out/'retention.json').read_text(encoding='utf-8')).get('files',{}) if (out/'retention.json').exists() else {}
retained={};pending=[];stages=[]
for folder in sorted((root/'work').glob('finish-*')):
    launch=folder/'launch.json'
    if not folder.is_dir() or not launch.is_file():continue
    record=json.loads(launch.read_text(encoding='utf-8'))
    if 'exit_code' not in record:
        pending.append(folder.name);continue
    stages.append(folder.name)
    for source in sorted(folder.rglob('*')):
        if not source.is_file():continue
        assert not source.is_symlink(),source
        raw=source.read_bytes();compressed=source.suffix in ('.log','.dat','.nbt','.mca') or len(raw)>40000 and source.suffix!='.png'
        relative=source.relative_to(folder)
        target=out/'runs'/folder.name/(str(relative)+('.gz' if compressed else ''))
        target.parent.mkdir(parents=True,exist_ok=True)
        old=previous.get(target.relative_to(out).as_posix())
        original_sha=hashlib.sha256(raw).hexdigest()
        existing=target.read_bytes() if target.exists() else None
        reusable=old and old['original_sha256']==original_sha and old['gzip']==compressed and existing is not None and hashlib.sha256(existing).hexdigest()==old['stored_sha256']
        stored=existing if reusable else gzip.compress(raw,mtime=0) if compressed else raw
        if not target.exists() or target.read_bytes()!=stored:target.write_bytes(stored)
        retained[target.relative_to(out).as_posix()]=dict(original_path=source.relative_to(root).as_posix(),
            original_bytes=len(raw),original_sha256=hashlib.sha256(raw).hexdigest(),stored_bytes=len(stored),
            stored_sha256=hashlib.sha256(stored).hexdigest(),gzip=compressed)
tooling=out/'tooling';tooling.mkdir(exist_ok=True)
for name in ('run_stage.py','run_controls.py','run_monarch_checks.py','run_monarch_gallery.py',
             'run_current_validators.py','index_finish_runs.py','count_stage_jvm.py',
             'audit_embedded_plague_partial.py','verify_monarch_retained_blobs.py','package_monarch_completion.py'):
    shutil.copyfile(root/'work'/name,tooling/name)
for name in ('finish-run-index.json','finish-monarch-plan.json','finish-monarch-validators-latest.log',
             'finish-monarch-validators-93.log','monarch-development-plan.json','monarch-solo-design.json'):
    source=root/'work'/name
    if source.exists():shutil.copyfile(source,tooling/name)
runtime=[dict(filename=p.name,bytes=p.stat().st_size,sha256=hashlib.sha256(p.read_bytes()).hexdigest())
         for p in sorted((root/'addon/.runtime-libs').glob('*.jar'))]
(out/'runtime.json').write_text(json.dumps(dict(scope='local-pinned-runtime-not-installed-pack',
    runtime=runtime,total_bytes=sum(r['bytes'] for r in runtime)),indent=2)+'\n',encoding='utf-8')
(out/'.gitattributes').write_text('* -text whitespace=cr-at-eol\n',encoding='utf-8')
for relative,meta in retained.items():
    stored=(out/relative).read_bytes();raw=gzip.decompress(stored) if meta['gzip'] else stored
    assert hashlib.sha256(stored).hexdigest()==meta['stored_sha256']
    assert hashlib.sha256(raw).hexdigest()==meta['original_sha256']
(out/'retention.json').write_text(json.dumps(dict(scope='lossless-local-originals-and-explicitly-derived-audits',
    finished_stages=stages,pending_excluded=pending,files=retained),indent=2)+'\n',encoding='utf-8')
print(json.dumps(dict(finished_runs=len(stages),pending=pending,files=len(retained),
    stored_bytes=sum(v['stored_bytes'] for v in retained.values()),destination=str(out))))
