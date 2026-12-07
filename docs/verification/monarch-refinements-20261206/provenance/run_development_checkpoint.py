"""Scoped Frost/Iron compilation or rendered acceptance with compressed source provenance."""
from pathlib import Path
import argparse, datetime, gzip, hashlib, json, os, re, shutil, subprocess, sys, tarfile, time
import xml.etree.ElementTree as ET
from source_checkpoint import capture, changes
from local_output_paths import ADDON_BUILD, paths, prepare_output_root, preflight

cache=Path(__file__).resolve().parent
repo=cache.parent/'hunters-monarchs'
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('profile',choices=['compile','build','gallery'])
parser.add_argument('--label',required=True)
args=parser.parse_args()
if not re.fullmatch(r'[A-Za-z0-9_-]+',args.label):parser.error('Unsafe label')
stamp=datetime.datetime.now(datetime.UTC).strftime('%Y%m%dT%H%M%S')
output=prepare_output_root()/(args.label+'-'+stamp);output.mkdir()
def write(name,value):
    (output/name).write_text(json.dumps(value,indent=2)+'\n')
def manifest(name,value):
    raw=(json.dumps(value,indent=2)+'\n').encode()
    with (output/(name+'.gz')).open('xb') as destination:
        with gzip.GzipFile(filename='',fileobj=destination,mode='wb',mtime=0) as compressed:compressed.write(raw)
    assert gzip.decompress((output/(name+'.gz')).read_bytes())==raw
    write(name+'.compression.json',{'uncompressed_name':name,'uncompressed_size':len(raw),
        'uncompressed_sha256':hashlib.sha256(raw).hexdigest(),'compressed_name':name+'.gz',
        'compressed_sha256':hashlib.sha256((output/(name+'.gz')).read_bytes()).hexdigest(),
        'verified_decompressed_bytes':True})
preflight(output)
selection=['monarch_frost_domain','monarch_frost_manifestation','monarch_iron_rebuke','monarch_iron_manifestation']
command=[sys.executable,str(cache/'run_gradle.py'),'-PfullPackRuntime=true']
if args.profile=='compile':command+=[':test',':compileGameTestJava',':compileClientTestJava']
elif args.profile=='build':command+=[':build',':compileClientTestJava']
else:command=[sys.executable,str(cache/'run_rendered_gallery.py'),','.join(selection)]
write('command.json',command)
before=capture();manifest('source-before.json',before)
(output/'working-tree.patch').write_bytes(subprocess.check_output(['git','diff','--binary','HEAD','--','addon','powers','tools','tests'],cwd=repo))
untracked=[name for name in subprocess.check_output(['git','ls-files','-z','--others','--exclude-standard','--','addon','powers','tools','tests'],cwd=repo).decode().split('\0') if name]
if untracked:
    with tarfile.open(output/'untracked-source.tar.gz','w:gz') as archive:
        for name in sorted(untracked):archive.add(repo/name,arcname=name,recursive=False)
    with tarfile.open(output/'untracked-source.tar.gz','r:gz') as archive:
        for name in untracked:
            assert hashlib.sha256(archive.extractfile(name).read()).hexdigest()==hashlib.sha256((repo/name).read_bytes()).hexdigest()
    write('untracked-source.json',{'files':{name:hashlib.sha256((repo/name).read_bytes()).hexdigest() for name in sorted(untracked)},'verified_archived_bytes':True})
limits={name:os.environ.get(name) for name in ('HG_NATIVE_HEAP_MIB','HG_GRADLE_HEAP_MIB','HG_NATIVE_PROCESSORS','HG_GRADLE_WORKERS')}
write('runtime-settings.json',{'requested_limits':limits,'scope':'Invocation-only resource settings; original native guards and test semantics remain unchanged.'})
os.environ['HG_NATIVE_GC_LOG']=str(output/'native-gc.log')
print('Running '+args.profile+'; evidence '+str(output),flush=True)
start=time.time_ns()
with (output/'gradle.log').open('w') as log:status=subprocess.call(command,stdout=log,stderr=subprocess.STDOUT)
after=capture();manifest('source-after.json',after)
summary={'profile':args.profile,'exit':status,'evidence':str(output),'source_commit':os.environ.get('GITHUB_SHA','local'),'output_paths':paths(),
         'actual_head':before['head'],'source_digest':before['source_digest'],'validation_digest':before['validation_digest'],
         'source_stable':before['source_digest']==after['source_digest'],'source_changes':changes(before,after),
         'validation_stable':before['validation_digest']==after['validation_digest'],'passed':status==0}
try:
    if args.profile=='gallery':
        world=ADDON_BUILD/'client-gallery-test-world'
        source=world/'client-evidence/result.json'
        if not source.is_file() or source.stat().st_mtime_ns<start:raise ValueError('No fresh actual client result')
        shutil.copytree(source.parent,output/'client-evidence')
        log=world/'logs/latest.log'
        if log.is_file() and log.stat().st_mtime_ns>=start:shutil.copy2(log,output/'latest.log')
        sys.path.insert(0,str(repo/'tools'))
        from verify_monarch_gallery import verify
        summary['gallery_validation']=verify(output/'client-evidence',os.environ.get('GITHUB_SHA','local'),selection)
        write('gallery-validation.json',summary['gallery_validation'])
        result=json.loads(source.read_text())
        summary.update(screenshots=len(result.get('screenshots',{})),checks=len(result.get('checks',[])),
                       world_frames=result.get('world_frames'),rendered_frames=result.get('rendered_frames'))
    else:
        tests=ADDON_BUILD/'test-results/test'
        (output/'junit').mkdir()
        cases=[]
        for path in sorted(tests.glob('TEST-*.xml')):
            shutil.copy2(path,output/'junit'/path.name)
            cases.extend(ET.parse(path).getroot().iter('testcase'))
        failures=[{'name':case.get('name'),'kind':bad.tag,'message':bad.get('message','')}
                  for case in cases for bad in case if bad.tag in {'failure','error','skipped'}]
        summary.update(jvm_tests=len(cases),jvm_failures=failures)
        summary['passed'] &= bool(cases) and not failures
        if args.profile=='build':
            (output/'artifacts').mkdir()
            artifacts=[]
            for jar in sorted((ADDON_BUILD/'libs').glob('*.jar')):
                shutil.copy2(jar,output/'artifacts'/jar.name)
                artifacts.append({'name':jar.name,'size':jar.stat().st_size,'sha256':hashlib.sha256(jar.read_bytes()).hexdigest()})
            summary['artifacts']=artifacts
except Exception as failure:summary.update(passed=False,verification_error=str(failure))
summary['passed'] &= summary['source_stable'] and summary['validation_stable']
write('summary.json',summary)
print(json.dumps(summary,indent=2),flush=True)
raise SystemExit(0 if summary['passed'] else 1)
