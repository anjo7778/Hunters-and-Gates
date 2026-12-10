from pathlib import Path
import gzip, hashlib, json, shutil, subprocess

root=Path(__file__).resolve().parent.parent
out=root/'docs/verification/monarch-authority-20261208/plague-sequence-combat'
stages=['sequence-reserve-1','sequence-focus-1','plague-controls-2','plague-controls-3',
        'sequence-tuned-1','plague-controls-4','sequence-final-1','sequence-purity-1',
        'sequence-durable-1','plague-controls-final','sequence-durable-repeat',
        'sequence-reachable-1','sequence-reachable-repeat','sequence-catalogue-final','plague-controls-release']
out.mkdir(parents=True,exist_ok=False)
retained={}
for stage in stages:
    folder=root/'work'/stage
    subprocess.run(['python',str(root/'work/summarize_stage.py'),stage],cwd=root,check=True,stdout=subprocess.DEVNULL)
    launch=json.loads((folder/'launch.json').read_text(encoding='utf-8'))
    assert 'exit_code' in launch
    for p in sorted(folder.rglob('*')):
        if not p.is_file():continue
        relative=p.relative_to(folder)
        if 'jvm' in relative.parts and 'test' not in launch['command']:continue
        raw=p.read_bytes()
        zipped=p.suffix in ('.log','.dat','.bin') or len(raw)>40000
        dest=out/stage/(str(relative)+('.gz' if zipped else ''))
        dest.parent.mkdir(parents=True,exist_ok=True)
        data=gzip.compress(raw,mtime=0) if zipped else raw
        dest.write_bytes(data)
        retained[dest.relative_to(out).as_posix()]=dict(original_bytes=len(raw),original_sha256=hashlib.sha256(raw).hexdigest(),stored_bytes=len(data),stored_sha256=hashlib.sha256(data).hexdigest(),gzip=zipped)
(out/'.gitattributes').write_text('* -text whitespace=cr-at-eol\n**/binary/* binary\n',encoding='utf-8')
tooling=out/'tooling';tooling.mkdir()
for name in ('run_stage.py','run_controls.py','summarize_stage.py','audit_plague_prefix.py','package_plague_sequence.py'):
    shutil.copyfile(root/'work'/name,tooling/name)
runtime=[dict(filename=p.name,bytes=p.stat().st_size,sha256=hashlib.sha256(p.read_bytes()).hexdigest()) for p in sorted((root/'addon/.runtime-libs').glob('*.jar'))]
(out/'runtime.json').write_text(json.dumps(dict(scope='local-pinned-runtime-not-installed-pack',java=subprocess.check_output([r'E:\MinecraftTestStudio\prism-sandbox\java\java-runtime-delta\bin\java.exe','--version'],text=True),runtime=runtime),indent=2)+'\n',encoding='utf-8')
(out/'retention.json').write_text(json.dumps(dict(scope='lossless-local-originals-with-derived-observations',files=retained),indent=2)+'\n',encoding='utf-8')
for rel,meta in retained.items():
    data=(out/rel).read_bytes();raw=gzip.decompress(data) if meta['gzip'] else data
    assert hashlib.sha256(data).hexdigest()==meta['stored_sha256']
    assert hashlib.sha256(raw).hexdigest()==meta['original_sha256']
print(json.dumps(dict(files=len(retained),bytes=sum(v['stored_bytes'] for v in retained.values()),destination=str(out))))
