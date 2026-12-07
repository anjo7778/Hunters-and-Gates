"""Hash actual source/test/resource inputs without ignored runtime jars or generated build output."""
from pathlib import Path
import datetime,hashlib,json,subprocess,sys

ROOT=Path(__file__).resolve().parent.parent/'hunters-monarchs'


def capture():
    names=subprocess.check_output(['git','ls-files','-z','--cached','--others','--exclude-standard'],cwd=ROOT).decode().split('\0')
    files={};validators={}
    for name in sorted(set(names)):
        if not name:continue
        path=ROOT/name
        if not path.is_file():continue
        if name.startswith(('addon/','powers/')):files[name]=hashlib.sha256(path.read_bytes()).hexdigest()
        elif name.startswith(('tools/','tests/')):validators[name]=hashlib.sha256(path.read_bytes()).hexdigest()
    digest=lambda values:hashlib.sha256(json.dumps(values,sort_keys=True,separators=(',',':')).encode()).hexdigest()
    return {'captured_utc':datetime.datetime.now(datetime.UTC).isoformat(),
            'head':subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip(),
            'scope':'Git-owned/unignored addon and powers source, tests and resources; ignored runtime jars verified separately by locked dependency gate.',
            'source_digest':digest(files),'validation_digest':digest(validators),'files':files,'validation_files':validators}


def changes(before,after):
    a,b=before['files'],after['files']
    return {'added':sorted(b.keys()-a.keys()),'removed':sorted(a.keys()-b.keys()),
            'changed':sorted(key for key in a.keys()&b.keys() if a[key]!=b[key])}


if __name__=='__main__':
    result=capture();Path(sys.argv[1]).write_text(json.dumps(result,indent=2)+'\n')
    print(json.dumps({key:result[key] for key in ('source_digest','validation_digest','head')}|{'source_files':len(result['files'])}))
