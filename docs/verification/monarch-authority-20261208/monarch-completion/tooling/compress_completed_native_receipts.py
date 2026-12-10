from pathlib import Path
import gzip,hashlib,json
root=Path(__file__).resolve().parent.parent
receipt=root/'work/storage-compression-receipt.json'
meta=json.loads(receipt.read_text(encoding='utf8'))
protected={'finish-monarch-solo-matrix-driver-7','finish-monarch-solo-plague-complete-4',
           'finish-monarch-solo-recovery-prepare-2','finish-monarch-solo-recovery-verify-1',
           'finish-monarch-privacy-client-2'}
freed=0;count=0
for folder in (root/'work').iterdir():
    launch=folder/'launch.json'
    if not launch.is_file() or folder.name in protected:continue
    if 'exit_code' not in json.loads(launch.read_text(encoding='utf8')):continue
    for source in folder.rglob('*'):
        if not source.is_file() or source.is_symlink():continue
        if source.suffix!='.log' and not (source.suffix=='.json' and ('native' in source.relative_to(folder).parts or source.name in ('summary.json','source-manifest.json'))):continue
        raw=source.read_bytes()
        if len(raw)<20000:continue
        target=source.with_name(source.name+'.gz')
        assert not target.exists(),target
        stored=gzip.compress(raw,mtime=0)
        if len(stored)>=len(raw):continue
        target.write_bytes(stored)
        assert gzip.decompress(target.read_bytes())==raw
        meta['files'][source.relative_to(root).as_posix()]=dict(compressed_path=target.relative_to(root).as_posix(),
            original_bytes=len(raw),original_sha256=hashlib.sha256(raw).hexdigest(),
            stored_bytes=len(stored),stored_sha256=hashlib.sha256(stored).hexdigest())
        receipt.write_text(json.dumps(meta,indent=2)+'\n',encoding='utf8')
        source.unlink();freed+=len(raw)-len(stored);count+=1
print(json.dumps(dict(losslessly_compressed=count,freed_bytes=freed)))
