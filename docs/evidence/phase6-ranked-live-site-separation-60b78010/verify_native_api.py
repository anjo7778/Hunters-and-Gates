"""Read pinned bytes and selected public APIs without loading Java classes."""
from pathlib import Path
import hashlib
import importlib.util
import json
import zipfile

ROOT=Path(__file__).resolve().parent
READER=ROOT/'pure_class_reader.py'
spec=importlib.util.spec_from_file_location('pure_reader',READER)
reader=importlib.util.module_from_spec(spec);spec.loader.exec_module(reader)
CACHE=Path('/workspace/scratch/f4c6675a8493/hunters-and-gates/addon/.runtime-libs')
JAR=CACHE/'SLR1.3.3.jar'
EXPECTED='06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb'
raw=JAR.read_bytes();assert hashlib.sha256(raw).hexdigest()==EXPECTED

def flags(data,symbol):
    r=reader.Reader(data);assert r.number(4)==0xcafebabe;r.take(4)
    n=r.number(2);i=1
    while i<n:
        tag=r.number(1)
        if tag==1:r.take(r.number(2))
        elif tag in (3,4):r.take(4)
        elif tag in (5,6):r.take(8);i+=1
        elif tag in (7,8,16,19,20):r.take(2)
        elif tag in (9,10,11,12,17,18):r.take(4)
        elif tag==15:r.take(3)
        else:raise AssertionError(tag)
        i+=1
    r.take(6);r.take(r.number(2)*2)
    def attrs():
        for _ in range(r.number(2)):r.take(2);r.take(r.number(4))
    for _ in range(r.number(2)):r.take(6);attrs()
    out={}
    for _ in range(r.number(2)):
        access=r.number(2);name=symbol(r.number(2));desc=symbol(r.number(2));attrs();out[(name,desc)]=access
    attrs();assert r.at==len(data)
    return out

classes=[]
with zipfile.ZipFile(JAR) as z:
    for member,names in (
        ('net/solocraft/dungeon/runtime/DungeonInstanceSavedData.class',{'get','listInstances'}),
        ('net/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance.class',{'id','dimension','rooms'}),
        ('net/solocraft/dungeon/runtime/DungeonSiteAllocator.class',{'claim','releaseAll'}),
    ):
        data=z.read(member);owner,methods,symbol=reader.parse(data);access=flags(data,symbol);selected=[]
        for (name,desc),code in methods.items():
            if name not in names:continue
            assert access[(name,desc)]&1,(member,name)
            selected.append({'name':name,'descriptor':desc,'access_flags':access[(name,desc)],
                'code_hex':code.hex(),'code_sha256':hashlib.sha256(code).hexdigest()})
        assert selected
        classes.append({'member':member,'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest(),'public_methods':selected})
SOURCE_ZIP=Path('/workspace/scratch/f4c6675a8493/gradle-cache/caches/neoformruntime/intermediate_results/sourcesWithNeoForge_c27764b7a30f2bf728484099f782a0465b572a3f_output.zip')
native=[]
with zipfile.ZipFile(SOURCE_ZIP) as z:
    for member,needle in (
        ('net/minecraft/server/MinecraftServer.java','public Path getWorldPath(LevelResource'),
        ('net/minecraft/server/level/ServerLevel.java','public long getSeed()'),
        ('net/minecraft/core/BlockPos.java','public BlockPos immutable()'),
    ):
        b=z.read(member);text=b.decode();start=text.index(needle);end=text.index('\n    }',start)+6
        native.append({'member':member,'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'selected_public_body':text[start:end]})
result={'schema':1,'jar':{'path':str(JAR),'bytes':len(raw),'sha256':EXPECTED},'class_and_method_bindings':classes,
 'neoforge_source_zip':{'path':str(SOURCE_ZIP),'sha256':hashlib.sha256(SOURCE_ZIP.read_bytes()).hexdigest()},'selected_source_members':native,
 'scope':['No class loaded or Java process executed. Public method flags/descriptors are checked on actual pinned class bytes.',
 'DungeonInstanceSavedData.get is the existing native overworld SavedData accessor and may initialize/read SavedData; it is not claimed to be a zero-side-effect scalar getter. It requests no chunk.',
 'Instance id/dimension are field returns; rooms/listInstances return existing metadata collections/copies. No world geometry, participant/authority, completion, or scheduling method is introduced.',
 'The world key contains normalized save-root, original smoke level name, and seed; retained room records contain only immutable values, not server or entity references.']}
(ROOT/'native-api-binding.json').write_text(json.dumps(result,indent=2)+'\n')
print(json.dumps({'classes':len(classes),'public_methods':sum(len(x['public_methods']) for x in classes),'native_source_members':len(native),'report':str(ROOT/'native-api-binding.json')}))
