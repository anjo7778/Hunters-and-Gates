"""Independent read-only source/bytecode binding; never loads a Java class."""
from pathlib import Path
import hashlib, importlib.util, json, os, re, subprocess, zipfile

OUT=Path(__file__).resolve().parent
AUTHOR=Path('/dev/shm/phase6-rail-protocol-observer-candidate')
REPO='/workspace/scratch/b14867117a1a/hunters-and-gates'
ENV=dict(os.environ,GIT_NO_LAZY_FETCH='1')
def facts(b):
    return dict(bytes=len(b),sha256=hashlib.sha256(b).hexdigest(),sha=hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest())
def git(*args):
    return subprocess.check_output(['git',*args],cwd=REPO,env=ENV)
def tree(sha):
    return {p.decode():h.decode().split()[2] for r in git('ls-tree','-r','-z',sha).split(b'\0') if r for h,p in [r.split(b'\t',1)]}

manifest_bytes=(AUTHOR/'source-manifest.json').read_bytes()
manifest=json.loads(manifest_bytes)
patch_bytes=(AUTHOR/'candidate.patch').read_bytes()
assert facts(patch_bytes)==manifest['patch']
files={f['path']:f for f in manifest['files']}
base_tree=tree(manifest['base_tree'])
baseline={}
for path,f in files.items():
    b=(AUTHOR/'candidate'/path).read_bytes()
    assert facts(b)=={k:f[k] for k in ('bytes','sha256','sha')}
    assert path.startswith('addon/src/clientTest/')
    if f['before_blob'] is None:
        assert path not in base_tree
        baseline[path]=b''
    else:
        assert base_tree[path]==f['before_blob']
        baseline[path]=git('cat-file','blob',f['before_blob'])
        assert facts(baseline[path])['sha']==f['before_blob']

lines=patch_bytes.decode().splitlines(keepends=True)
i=0; patches={}
while i<len(lines):
    assert lines[i].startswith('--- ')
    oldpath=lines[i][4:].strip();i+=1
    assert lines[i].startswith('+++ b/')
    path=lines[i][6:].strip();i+=1
    assert path in files and path not in patches
    assert oldpath==('/dev/null' if files[path]['before_blob'] is None else 'a/'+path)
    hunks=[]
    while i<len(lines) and lines[i].startswith('@@ '):
        m=re.fullmatch(r'@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@[^\n]*\n',lines[i]);assert m
        a,ac,b,bc=[int(x) if x is not None else 1 for x in m.groups()];i+=1
        rows=[]
        while i<len(lines) and not lines[i].startswith(('--- ','@@ ')):
            assert lines[i][0] in ' +-';rows.append(lines[i]);i+=1
        assert sum(x[0] in ' -' for x in rows)==ac
        assert sum(x[0] in ' +' for x in rows)==bc
        hunks.append((a,ac,b,bc,rows))
    patches[path]=hunks
assert set(patches)==set(files)
def apply(data,hunks,reverse=False):
    old=data.decode().splitlines(keepends=True);result=[];at=0
    for a,ac,b,bc,rows in hunks:
        start,count=(b,bc) if reverse else (a,ac)
        target=start-1 if count else start
        assert target>=at
        result.extend(old[at:target]);at=target
        for row in rows:
            sign=row[0]
            if reverse:sign={'+':'-','-':'+',' ':' '}[sign]
            value=row[1:]
            if sign in ' -':assert at<len(old) and old[at]==value;at+=1
            if sign in ' +':result.append(value)
    result.extend(old[at:]);return ''.join(result).encode()
for path,hunks in patches.items():
    candidate=(AUTHOR/'candidate'/path).read_bytes()
    assert apply(baseline[path],hunks)==candidate
    assert apply(candidate,hunks,True)==baseline[path]

spec=importlib.util.spec_from_file_location('native_method_reader','/dev/shm/phase6-client-20261204/fa2-rail/read_mtr_methods.py')
reader=importlib.util.module_from_spec(spec);spec.loader.exec_module(reader)
from pure_class_reader import Reader
def fields(data):
    r=Reader(data);assert r.number(4)==0xcafebabe;r.take(4);n=r.number(2);cp=[None]*n;i=1
    while i<n:
        tag=r.number(1)
        if tag==1:cp[i]=r.take(r.number(2)).decode('utf8','replace')
        elif tag in (3,4):r.take(4)
        elif tag in (5,6):r.take(8);i+=1
        elif tag in (7,8,16,19,20):r.take(2)
        elif tag in (9,10,11,12,17,18):r.take(4)
        elif tag==15:r.take(3)
        else:raise AssertionError(tag)
        i+=1
    r.take(6);r.take(r.number(2)*2);out={}
    for _ in range(r.number(2)):
        flags,name,desc=r.number(2),cp[r.number(2)],cp[r.number(2)]
        out[name]={'descriptor':desc,'flags':flags}
        for _ in range(r.number(2)):r.take(2);r.take(r.number(4))
    return out

binding_bytes=(AUTHOR/'target-binding.json').read_bytes();binding=json.loads(binding_bytes)
native=Path('/workspace/scratch/f4c6675a8493/hunters-and-gates/addon/.runtime-libs/MTR-neoforge-4.1.0-beta.2+1.21.1.jar')
addon=Path('/dev/shm/phase6-native-core-collection-observation/original-addon.jar')
for p,key in [(native,'native_jar'),(addon,'compiled_addon_reference')]:
    with p.open('rb') as stream:digest=hashlib.file_digest(stream,'sha256').hexdigest()
    assert {'bytes':p.stat().st_size,'sha256':digest}==binding[key]
loaded={}
with zipfile.ZipFile(native) as zn,zipfile.ZipFile(addon) as za:
    assert 'version = "4.1.0-beta.2"' in zn.read('META-INF/neoforge.mods.toml').decode()
    for row in binding['classes']:
        raw=(zn if row['member'].startswith('org/mtr/') else za).read(row['member'])
        loaded[row['member']]=raw
        assert len(raw)==row['bytes'] and hashlib.sha256(raw).hexdigest()==row['sha256']
        owner,methods,_=reader.parse(raw)
        for method in row['methods']:
            code=methods[method['method'],method['descriptor']]
            assert owner==method['class'] and len(code)==method['code_bytes']
            assert hashlib.sha256(code).hexdigest()==method['code_sha256']
    actual_fields=fields(loaded['org/mtr/client/VehicleRidingMovement.class'])
    for name,expected in binding['native_shadow_fields'].items():assert actual_fields[name]==expected
    content_raw=zn.read('org/mtr/packet/PacketRequestResponseBase.class')
    assert fields(content_raw)['content']==binding['immutable_payload_field']
movement=reader.disassemble(loaded['org/mtr/client/VehicleRidingMovement.class'],{'movePlayer'})
registry=reader.disassemble(loaded['org/mtr/registry/RegistryClient.class'],{'sendPacketToServer'})
timer=[x for x in movement.splitlines() if ' putstatic ' in x and '.sendPositionUpdateTime:J' in x]
clears=[x for x in movement.splitlines() if ' putstatic ' in x and '.ridingVehicleId:J' in x]
sends=[x for x in registry.splitlines() if ' invokevirtual ' in x and 'PacketBufferSender.send:(Ljava/util/function/Consumer;Ljava/util/function/Consumer;)V' in x]
assert timer==binding['original_timer_write_sites'] and len(timer)==1
assert clears==binding['original_direct_clear_sites'] and len(clears)==2
assert sends==binding['original_send_operation_sites'] and len(sends)==1

prior=json.loads(Path('/dev/shm/phase6-mtr-hook-independent-review.json').read_text())
expected_production=prior['production_source_tree_comparison'][manifest['base_tree']]
old_tree=tree('3433c7a1faa079f1da73576db6866569741b94b0')
for path,sha in expected_production.items():assert old_tree[path]==base_tree[path]==sha
result={'schema':1,'reviewer':'merge_native_systems','manifest':facts(manifest_bytes),'patch':facts(patch_bytes),
 'base':manifest['base'],'base_tree':manifest['base_tree'],'files':manifest['files'],
 'all_paths_client_test_only':True,'replacements':3,'additions':8,'hunks':sum(map(len,patches.values())),
 'strict_forward_and_reverse_exact':True,'base_files_match_actual_git_tree':True,
 'target_binding':facts(binding_bytes),'actual_full_jar_hashes_rechecked':True,
 'native_jar':binding['native_jar'],'compiled_addon_reference':binding['compiled_addon_reference'],
 'actual_classes':len(loaded),'actual_method_descriptors_and_code_hashes':sum(len(x['methods']) for x in binding['classes']),
 'actual_native_field_descriptors':len(binding['native_shadow_fields']),'immutable_payload_field_exact':True,
 'actual_operation_counts':{'timer_putstatic':len(timer),'native_id_clear_putstatic':len(clears),'sender_invoke':len(sends)},
 'production_paths_unchanged_between_compiled_reference_tree_and_60b':expected_production,
 'execution':'Pure Python/class decoding and read-only Git object access; no JVM, native execution or shared index/ref mutation.'}
(OUT/'exact-byte-check.json').write_text(json.dumps(result,indent=2)+'\n')
print(json.dumps({k:v for k,v in result.items() if k not in ('files','production_paths_unchanged_between_compiled_reference_tree_and_60b')},indent=2))
