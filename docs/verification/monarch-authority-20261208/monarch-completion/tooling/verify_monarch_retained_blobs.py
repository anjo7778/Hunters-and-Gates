"""Verify every retained original against its actual committed Git blob."""
import gzip,hashlib,json,subprocess
from pathlib import Path

root=Path(__file__).resolve().parent.parent
relative=Path('docs/verification/monarch-authority-20261208/monarch-completion')
meta=json.loads((root/relative/'retention.json').read_text(encoding='utf-8'))
head=subprocess.check_output(['git','rev-parse','HEAD'],cwd=root,encoding='utf-8').strip()
tree=subprocess.check_output(['git','ls-tree','-r','-z','HEAD','--',relative.as_posix()],cwd=root)
objects={}
for entry in tree.split(b'\0'):
    if not entry:continue
    header,path=entry.split(b'\t',1);mode,kind,oid=header.split()
    assert kind==b'blob'
    objects[path.decode('utf-8')]=oid.decode('ascii')
wanted={}
for name in meta['files']:
    path=(relative/name).as_posix();assert path in objects,path
    wanted[name]=objects[path]
ids=list(dict.fromkeys(wanted.values()))
raw=subprocess.run(['git','cat-file','--batch'],cwd=root,input=('\n'.join(ids)+'\n').encode('ascii'),
                   stdout=subprocess.PIPE,stderr=subprocess.PIPE,check=True).stdout
blobs={};at=0
for oid in ids:
    end=raw.index(b'\n',at);header=raw[at:end].split();at=end+1
    assert header[0].decode()==oid and header[1]==b'blob'
    size=int(header[2]);blobs[oid]=raw[at:at+size];at+=size
    assert raw[at:at+1]==b'\n';at+=1
assert at==len(raw)
for name,oid in wanted.items():
    stored=blobs[oid];record=meta['files'][name]
    assert len(stored)==record['stored_bytes'] and hashlib.sha256(stored).hexdigest()==record['stored_sha256'],name
    original=gzip.decompress(stored) if record['gzip'] else stored
    assert len(original)==record['original_bytes'] and hashlib.sha256(original).hexdigest()==record['original_sha256'],name
result=dict(status='pass',scope='committed_git_blobs_of_retained_originals',audited_git_commit=head,
            original_files=len(wanted),original_bytes=sum(r['original_bytes'] for r in meta['files'].values()),
            stored_bytes=sum(r['stored_bytes'] for r in meta['files'].values()),original_and_stored_sha256_verified=True)
(root/'work/monarch-completion-git-blob-audit.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8')
print(json.dumps(result))
