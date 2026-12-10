"""Retain a complete disposable progression evidence tree, including empty dirs.

GitHub's directory artifact uploader omits empty directories. Upload this ZIP as
a regular file as well as the readable reports so full backups remain verifiable.
"""
from pathlib import Path
import argparse,hashlib,json,stat,zipfile
import world_backup

MAX_FILES=100_000
MAX_BYTES=512*1024*1024

def archive(directory,output):
    requested=Path(directory).absolute()
    for parent in (requested,*requested.parents):world_backup.checked_mode(parent)
    root=requested.resolve(strict=True);destination=Path(output).absolute()
    for parent in destination.parents:world_backup.checked_mode(parent)
    output=destination.parent.resolve(strict=True)/destination.name
    if output.exists() or output==root or root in output.parents:
        raise ValueError('Choose a new archive outside the evidence tree')
    expected=world_backup.describe(root)
    names=[*expected['directories'],*expected['files']]
    if len({name.casefold() for name in names})!=len(names) or any('\\' in name or ':' in name or '..' in Path(name).parts for name in names):
        raise ValueError('Evidence paths are not safely transferable across providers')
    if len(expected['files'])+len(expected['directories'])>MAX_FILES or sum(x['size'] for x in expected['files'].values())>MAX_BYTES:
        raise ValueError('Progression evidence exceeds archive bounds')
    # Exclusive creation retains failed partial output and never replaces evidence.
    with output.open('xb') as handle,zipfile.ZipFile(handle,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=6) as z:
        for name in expected['directories']:
            entry=zipfile.ZipInfo(name+'/');entry.external_attr=(stat.S_IFDIR|0o755)<<16
            z.writestr(entry,b'')
        for name in expected['files']:
            entry=zipfile.ZipInfo(name);entry.external_attr=(stat.S_IFREG|0o644)<<16;entry.compress_type=zipfile.ZIP_DEFLATED
            world_backup.checked_mode(root/name)
            with (root/name).open('rb') as source,z.open(entry,'w') as destination:
                remaining=expected['files'][name]['size']
                while remaining:
                    block=source.read(min(world_backup.CHUNK,remaining))
                    if not block:raise ValueError('Evidence shrank during archive: '+name)
                    destination.write(block);remaining-=len(block)
                if source.read(1):raise ValueError('Evidence grew during archive: '+name)
    # Verify the actual transferable bytes, not just a successful ZipFile.close.
    with zipfile.ZipFile(output) as z:
        expected_names=set(expected['files'])|{x+'/' for x in expected['directories']}
        if len(z.infolist())!=len(expected_names) or set(z.namelist())!=expected_names:
            raise ValueError('Incomplete evidence archive inventory')
        for name,row in expected['files'].items():
            with z.open(name) as stream:sha=hashlib.file_digest(stream,'sha256').hexdigest()
            if sha!=row['sha256'] or z.getinfo(name).file_size!=row['size']:
                raise ValueError('Changed evidence archive bytes: '+name)
    if world_backup.describe(root)!=expected:
        raise ValueError('Evidence changed while being archived')
    return {'schema':1,'status':'passed','sha256':world_backup.digest(output)['sha256'],
            'size':output.stat().st_size,'files':len(expected['files']),'directories':len(expected['directories']),
            'scope':'complete transferable evidence tree; not a gameplay acceptance result'}

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--directory',type=Path,required=True)
    p.add_argument('--output',type=Path,required=True);a=p.parse_args()
    print(json.dumps(archive(a.directory,a.output),indent=2))

if __name__=='__main__':main()
