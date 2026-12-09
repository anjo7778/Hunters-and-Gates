from pathlib import Path
import hashlib,json,shutil
root=Path(__file__).resolve().parent.parent.resolve()
parent=(root/'addon/build/gametest-without-society').resolve()
source=(parent/'world').resolve()
cache=Path('E:/CodexBuildCache/gradle/monarch-test-world-archives').resolve()
destination=(cache/'final-without-society-world-00b2061').resolve()
launch=json.loads((root/'work/finish-monarch-solo-final-without-society-1/launch.json').read_text())
count=json.loads((root/'work/finish-monarch-solo-final-without-society-1/independent-case-count.json').read_text())
assert launch['exit_code']==0 and launch['finished'] and launch['fresh_native_outputs'] and count['cases']==640 and count['failed']==0
assert source.parent==parent and parent.is_relative_to(root/'addon/build') and source.name=='world'
assert destination.parent==cache and not destination.exists() and (source/'level.dat').is_file()
assert not source.is_symlink() and not source.is_junction()
files=[]
for path in source.rglob('*'):
    assert not path.is_symlink() and not path.is_junction()
    if path.is_file():
        raw=path.read_bytes();files.append(dict(path=path.relative_to(source).as_posix(),bytes=len(raw),sha256=hashlib.sha256(raw).hexdigest()))
record=dict(scope='single completed disposable 640-case Society-absent world',original=str(source),retained=str(destination),files=files,status='original inventoried')
receipt=root/'work/storage-relocation-final-without-society.json'
receipt.write_text(json.dumps(record,indent=2)+'\n')
shutil.copytree(source,destination)
assert len([p for p in destination.rglob('*') if p.is_file()])==len(files)
for row in files:
    raw=(destination/row['path']).read_bytes()
    assert len(raw)==row['bytes'] and hashlib.sha256(raw).hexdigest()==row['sha256']
record['status']='all retained original bytes verified';receipt.write_text(json.dumps(record,indent=2)+'\n')
assert source.resolve()==parent/'world' and parent.is_relative_to(root/'addon/build')
shutil.rmtree(source)
record['status']='losslessly archived; original scratch world removed only after verification'
receipt.write_text(json.dumps(record,indent=2)+'\n')
print(json.dumps(dict(status=record['status'],files=len(files),bytes=sum(f['bytes'] for f in files),free=shutil.disk_usage(root).free)))
