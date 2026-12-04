"""Read exact cached native files as bytes; never execute or load Java."""
import hashlib, importlib.util, json, re, subprocess, zipfile
from pathlib import Path

ROOT=Path(__file__).resolve().parent
CACHE=Path('/workspace/scratch/f4c6675a8493/hunters-and-gates/addon/.runtime-libs')
REPO=Path('/workspace/scratch/b14867117a1a/hunters-and-gates')
READER=Path('/dev/shm/phase6-native-core-collection-observation/pure_class_reader.py')
spec=importlib.util.spec_from_file_location('phase6_class_reader',READER)
reader=importlib.util.module_from_spec(spec);spec.loader.exec_module(reader)
def identity(b):
    return {'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),
            'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()}
inputs=[];methods=[];native={}
for jar,sha,member,selection in (
 ('slrdungeons-0.34.1-beta.jar','e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197',
  'fr/saruki/slrdungeons/compat/solocraft/GateOpener.class',
  ['/dev/shm/phase6-ranked-s-c278-diagnosis/GateOpener.claimSite.bytecode.txt',
   '/dev/shm/phase6-ranked-s-c278-diagnosis/GateOpener.openAt-releaseSite.bytecode.txt']),
 ('SLR1.3.3.jar','06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb',
  'net/solocraft/dungeon/runtime/DungeonSiteAllocator.class',
  ['/dev/shm/phase6-ranked-live-s-review/DungeonSiteAllocator.selected-bytecode.txt']),
 ('SLR1.3.3.jar','06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb',
  'net/solocraft/dungeon/runtime/DungeonInstanceSavedData.class',
  ['/dev/shm/phase6-ranked-s-c278-diagnosis/native-instance-prune.bytecode.txt']),
):
    jp=CACHE/jar;raw=jp.read_bytes();assert hashlib.sha256(raw).hexdigest()==sha
    with zipfile.ZipFile(jp) as z: b=z.read(member)
    owner,parsed,symbol=reader.parse(b);assert owner+'.class'==member
    native[owner]=(parsed,symbol)
    inputs.append({'jar_path':str(jp),'jar_bytes':len(raw),'jar_sha256':sha,'member':member,**identity(b)})
    for path in selection:
        content=Path(path).read_text()
        found=list(re.finditer(r'^'+re.escape(owner)+r'\.([^\s(]+)(\([^ ]+) code_sha256=([0-9a-f]{64}) bytes=(\d+)$',content,re.M))
        assert found
        for m in found:
            name,desc,code_sha,n=m.groups();code=parsed[(name,desc)]
            assert len(code)==int(n) and hashlib.sha256(code).hexdigest()==code_sha
            methods.append({'owner':owner,'name':name,'descriptor':desc,'code_bytes':len(code),'code_sha256':code_sha,'selection':path})
gate,sym=native['fr/saruki/slrdungeons/compat/solocraft/GateOpener']
claim=gate[('claimSite','(Lnet/solocraft/entity/DatapackGateEntity;Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/server/level/ServerLevel;)Z')]
release=gate[('releaseSite','(Lnet/solocraft/entity/DatapackGateEntity;Lnet/minecraft/server/level/ServerLevel;)V')]
assert claim[24]==0x13 and release[6]==0x13
claim_key=sym(int.from_bytes(claim[25:27],'big'));release_key=sym(int.from_bytes(release[7:9],'big'))
assert claim_key==release_key=='sololeveling:gates'
assert sym(int.from_bytes(claim[32:34],'big')).startswith('net/solocraft/dungeon/runtime/DungeonSiteAllocator.claim:')
source_path='addon/src/clientTest/java/com/huntersandgates/test/client/NativeOreTrialLiveProbe.java'
source=subprocess.check_output(['git','show','c2783825d644d3d75201b10a9beab3674e3159d4:'+source_path],cwd=REPO)
assert identity(source)['git_blob']=='9e542ff174fd0bc09107f6556adf427d44ec3901'
assert b'var key=ResourceKey.create(Registries.DIMENSION,trial.dimension());' in source
assert b'var site=DungeonSiteAllocator.claim(level,key,f.lease);' in source
out={'schema':1,'native_inputs':inputs,'selected_method_code_hashes_independently_checked':methods,
 'exact_namespace_constants':{'claim_bytecode_offset':24,'release_bytecode_offset':6,'value':claim_key},
 'fixture':{'source':'c2783825d644d3d75201b10a9beab3674e3159d4','path':source_path,**identity(source)},
 'findings':[
  'GateOpener claims and releases the sololeveling:gates map with its actual gate UUID. The live fixture uses the physical dimension key and its own lease UUID.',
  'DungeonSiteAllocator.get uses overworld SavedData; claimSlot selects the lowest free slot only in the supplied string-keyed inner map. Distinct namespace maps can therefore own equal physical coordinates.',
  'Allocator release only removes its lease records. Native completed-empty pruning only removes instance records and marks SavedData dirty. Neither operation proves physical block removal.',
  'The selected c278 live-site guard remains a mandatory block-entity refusal. Same-run automatic SS room geometry and held chest evidence are separately preserved in the original failure bundle.'
 ],
 'limits':['No runtime allocator/registry snapshot, individual chest placement/removal callback or cleanup cause is inferred.',
           'This is byte/static-source review only. No Java/native run, source/ref mutation or acceptance claim.']}
(ROOT/'namespace-source-binding.json').write_text(json.dumps(out,indent=2)+'\n')
print(json.dumps({'inputs':len(inputs),'methods_checked':len(methods),'result':str(ROOT/'namespace-source-binding.json')}))
