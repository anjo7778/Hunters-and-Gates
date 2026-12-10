"""Independent original FEATURES/chunk/depletion component reader.

No synthetic reader control qualifies material production or worker attendance.
"""
from pathlib import Path
import argparse, hashlib, json, re, subprocess, tarfile
from verify_confirmed_cargo_restart import nbt, region_chunk

ROOT=Path(__file__).resolve().parents[1]
SETS=('main','gameTest','cityProvider')
PROFILE='pack-cities-transport-society-city-provider-preview-tellus-terrain-native-civilization-native-construction-no-food-mods-no-currency-mod-builtin-baseline-no-tacz'
EXPECTED_OUTPUTS={'main':['classes/java/main','resources/main'],
    'cityProvider':['classes/java/cityProvider-construction','resources/cityProvider-construction'],
    'gameTest':['classes/java/gameTest-'+PROFILE,'resources/gameTest-'+PROFILE]}
POLICY='municipal_natural_features_v1'
QUARRY_POLICY='municipal_natural_quarry_features_v2'
STAIR_POLICY='municipal_natural_stair_access_v3'
STONE_STAIR_POLICY='municipal_natural_stone_access_v4'
SOILS={'minecraft:dirt','minecraft:grass_block','minecraft:rooted_dirt','minecraft:coarse_dirt'}
SCOPE='original_features_chunk_and_society_depletion_component'
BLOCKS={'minecraft:stone','minecraft:deepslate','minecraft:iron_ore','minecraft:deepslate_iron_ore',
        'minecraft:coal_ore','minecraft:deepslate_coal_ore','minecraft:copper_ore','minecraft:deepslate_copper_ore'}
def require(value,message):
    if not value:raise ValueError(message)
def sha(raw):return hashlib.sha256(raw).hexdigest()
def read(path):
    require(path.is_file() and not path.is_symlink() and path.stat().st_size<=32*1024*1024,'Missing or oversized original evidence')
    return json.loads(path.read_bytes())
def integer(value,lo,hi):return type(value) is int and lo<=value<=hi
def census(raw):
    require(type(raw) is str and 0<len(raw.encode())<=16384,'Invalid original census bytes')
    value=json.loads(raw)
    require(type(value) is dict,'Invalid original census object')
    fields={'schema','policy','seed','geometry','chunkX','chunkZ','cells','live'}
    if value.get('schema') in (3,4):fields|={'access','target'}
    require(set(value)==fields,'Changed original census fields')
    require(type(value['schema']) is int and (value['schema'],value['policy']) in ((1,POLICY),(2,QUARRY_POLICY),(3,STAIR_POLICY),(4,STONE_STAIR_POLICY)),'Unknown original census policy')
    allowed=BLOCKS if value['schema']==1 else BLOCKS|SOILS
    require(integer(value['seed'],-2**63,2**63-1) and re.fullmatch('[0-9a-f]{64}',value['geometry']) is not None,'Invalid original world binding')
    require(all(integer(value[k],-125000,125000) for k in ('chunkX','chunkZ')),'Invalid original chunk')
    cells=value['cells'];require(type(cells) is list and len(cells)<=32,'Expanded original cell budget')
    prior=-1
    for cell in cells:
        require(type(cell) is dict and set(cell)=={'x','y','z','block'} and integer(cell['x'],1,14)
                and integer(cell['z'],1,14) and integer(cell['y'],-64,319) and cell['block'] in allowed,'Invalid original cell')
        key=((cell['y']+64)<<8)|(cell['z']<<4)|cell['x'];require(key>prior,'Repeated or reordered original cells');prior=key
    if value['schema']==2:
        require(cells and any(c['block'] in BLOCKS for c in cells),'A quarry must contain original resource blocks')
        require(all(max(c[k] for c in cells)-min(c[k] for c in cells)<=limit for k,limit in (('x',1),('z',1),('y',7))),
                'Original quarry escaped its2x2x8 face')
    if value['schema'] in (3,4):
        def position(point):
            require(type(point) is dict and set(point)=={'x','y','z'} and integer(point['x'],1,14)
                    and integer(point['z'],1,14) and integer(point['y'],-64,319),'Invalid original stair position')
            return point['x'],point['y'],point['z']
        route=value['access'];require(type(route) is list and 1<=len(route)<=6,'Expanded original stair budget')
        points=[position(p) for p in route];target=position(value['target']);last=points[-1]
        dx,dz=target[0]-last[0],target[2]-last[2]
        require(abs(dx)+abs(dz)==1 and target[1]==last[1],'Original ore must adjoin the final actual floor')
        allowed={target,(target[0],target[1]+1,target[2])}
        for n,(x,y,z) in enumerate(points):
            require(-63<=y<=316,'Original stair lacks in-world support/headroom')
            if n:
                previous=points[n-1]
                require((x-previous[0],y-previous[1],z-previous[2])==(dx,-1,dz),'Original stair changed direction, width or native step height')
            allowed.update((x,y+rise,z) for rise in range(-1,4))
            require(any(c['x']==x and c['y']==y-1 and c['z']==z for c in cells),'Original stair support lacks its immutable witness')
        mouth=points[0]
        require(not any(c['x']==mouth[0] and c['z']==mouth[2] and mouth[1]<=c['y']<=mouth[1]+2 for c in cells),'Original access mouth is not three-high open terrain')
        require(any(position({k:c[k] for k in ('x','y','z')})==target and (c['block']=='minecraft:stone' if value['schema']==4 else c['block'].endswith(('iron_ore','coal_ore'))) for c in cells),
                'Original stair lacks its exact ordinary ore target')
        require(all((c['x'],c['y'],c['z']) in allowed and not c['block'].endswith('copper_ore') for c in cells),'Original stair escaped its finite original clearance/cap')
    require(integer(value['live'],0,(1<<len(cells))-1),'Expanded live mask')
    immutable={k:v for k,v in value.items() if k!='live'}
    return value,sha(json.dumps(immutable,separators=(',',':'),ensure_ascii=False).encode())
def mineable(value,cell):
    if value['schema'] not in (3,4):return True
    point=(cell['x'],cell['y'],cell['z']);target=value['target']
    return point==(target['x'],target['y'],target['z']) or any(
        cell['x']==p['x'] and cell['z']==p['z'] and p['y']<=cell['y']<=p['y']+2 for p in value['access'])

def source_inventory(source):
    paths=['addon/src','addon/build.gradle','addon/gradle.properties','addon/dependencies.lock.json',
           'addon/modern-city-dependencies.lock.json','pack.lock.json','tools/verify_native_natural_census.py']
    inventory={}
    with subprocess.Popen(['git','-C',str(ROOT),'archive','--format=tar',source,*paths],stdout=subprocess.PIPE,stderr=subprocess.PIPE) as process:
        try:
            with tarfile.open(fileobj=process.stdout,mode='r|') as archive:
                for member in archive:
                    if member.isdir():continue
                    require(member.isfile() and member.size<=64*1024*1024,'Linked or oversized original source')
                    inventory[member.name]=sha(archive.extractfile(member).read())
            require(process.wait()==0,'Original source commit unavailable')
        except BaseException:
            process.kill();process.wait();raise
    require(any('NativeNaturalCensusProbe.java' in name for name in inventory),'Original observer source missing')
    return inventory
def validate_profile_descriptor(descriptor):
    require(type(descriptor) is dict and set(descriptor)=={'schema','runtime_profile','output_directories','runtime_paths'}
            and type(descriptor['schema']) is int and descriptor['schema']==1,'Unknown original native profile descriptor')
    require(descriptor['runtime_profile']==PROFILE and descriptor['output_directories']==EXPECTED_OUTPUTS,
            'Original natural component requires its exact isolated full-construction outputs; stale stock aliases are forbidden')
    require(type(descriptor['runtime_paths']) is list and all(type(p) is str for p in descriptor['runtime_paths']),
            'Invalid actual runtime path list')
def compiled_outputs(build,descriptor):
    validate_profile_descriptor(descriptor);result={};build=build.resolve()
    for name,folders in descriptor['output_directories'].items():
        for relative in folders:
            folder=build/relative;require(folder.is_dir() and folder.resolve().is_relative_to(build),'Missing original compiled output directory')
            for node in (folder,*folder.parents):
                require(not node.is_symlink() and not (hasattr(node,'is_junction') and node.is_junction()),'Linked compiled output cannot substitute original bytes')
                if node==build:break
            for path in folder.rglob('*'):
                require(not path.is_symlink() and not (hasattr(path,'is_junction') and path.is_junction()),'Linked compiled output cannot substitute original bytes')
                if path.is_file():
                    key=name+'/'+path.relative_to(folder).as_posix();require(key not in result,'Duplicate original compiled/resource identity')
                    result[key]=sha(path.read_bytes())
    return result
def current_inputs(directory,build,source):
    descriptor=read(directory/'natural-census-runtime-paths.json');validate_profile_descriptor(descriptor)
    runtime=[]
    for name in descriptor['runtime_paths']:
        path=Path(name)
        require(path.is_absolute() and path.is_file() and path.stat().st_size<=512*1024*1024,'Invalid actual runtime classpath entry')
        runtime.append(dict(path=str(path),bytes=path.stat().st_size,sha256=sha(path.read_bytes())))
    require(len(runtime)>10 and len({r['path'] for r in runtime})==len(runtime),'Incomplete actual runtime path list')
    compiled=compiled_outputs(build,descriptor)
    require('main/com/huntersandgates/citylife/MunicipalNaturalDepositProvenance.class' in compiled
            and 'gameTest/com/huntersandgates/test/NativeNaturalCensusProbe.class' in compiled,'Original compiled census/profile missing')
    return dict(schema=1,source=source,source_files=source_inventory(source),compiled=compiled,runtime=runtime,
                scope=SCOPE,maximum_requested_chunks=6,profile_descriptor=descriptor)
def prepare(directory,build,source):
    require(subprocess.check_output(['git','-C',str(ROOT),'rev-parse','HEAD'],text=True).strip()==source,'Native preparation needs the exact source HEAD')
    require(not subprocess.check_output(['git','-C',str(ROOT),'status','--porcelain'],text=True).strip(),'Native source must be committed and clean')
    manifest=current_inputs(directory,build,source);path=directory/'natural-census-inputs.json'
    if path.exists():
        require(read(path)==manifest,'Original source, compiled outputs or runtime changed before reopen')
        fresh=read(directory/'natural-census-fresh.json');validate_report(fresh,source,sha(path.read_bytes()),'fresh')
        require(not (directory/'natural-census-reopen.json').exists(),'Preserve original reopened evidence')
    else:
        require(not (directory/'world').exists(),'Fresh original input binding must precede any native world')
        with path.open('x',encoding='utf-8') as stream:json.dump(manifest,stream,indent=2);stream.write('\n')
    return dict(status='prepared',source=source,compiled=len(manifest['compiled']),runtime=len(manifest['runtime']),scope=SCOPE)
def validate_report(report,source,inputs_hash,phase):
    require(type(report.get('schema')) is int and report['schema']==1 and report.get('status')=='passed'
            and report.get('source')==source and report.get('phase')==phase,'Failed or stale native component report')
    require(report.get('scope')==SCOPE and report.get('production_acceptance') is False,'Component cannot impersonate production acceptance')
    require(report.get('normal_stop_completed') is True and integer(report.get('elapsed_ms'),1,1200000),'Missing bounded successful original native stop')
    require(integer(report.get('process_id'),1,2**63-1) and type(report.get('session')) is str and len(report['session'])==36,'Missing original process identity')
    require(report.get('inputs_sha256')==inputs_hash,'Original source/class/runtime binding changed')
    chunks=report.get('chunks');require(type(chunks) is list and len(chunks)==6,'Original six-chunk cap changed')
    require(all(type(cp) is list and len(cp)==2 and all(integer(n,-125000,125000) for n in cp) for cp in chunks),'Invalid native chunk coordinates')
    require(len({tuple(cp) for cp in chunks})==6,'Duplicate original requested chunk')
    require(type(report.get('ticket_limit')) is int and report['ticket_limit']==6
            and type(report.get('remaining_owned_ticket_count')) is int and report['remaining_owned_ticket_count']==0,
            'Original fixture ticket limit or cleanup changed')
    tickets=report.get('owned_ticket_chunks');require(type(tickets) is list and len(tickets)<=6
            and all(type(cp) is list and cp in chunks for cp in tickets)
            and len({tuple(cp) for cp in tickets})==len(tickets),'Fixture acquired an undeclared or duplicate chunk ticket')
    observations=report.get('observations');require(type(observations) is list and len(observations)==6,'Missing actual original generated observations')
    for cp,row in zip(chunks,observations):
        require(row.get('chunk')==cp,'Original observation changed chunk order')
        first,_=census(row['initial_census']);final,_=census(row['final_census'])
        require([first['chunkX'],first['chunkZ']]==cp and [final['chunkX'],final['chunkZ']]==cp,'Original census belongs to another chunk')
        require({k:v for k,v in first.items() if k!='live'}=={k:v for k,v in final.items() if k!='live'},'Original immutable census changed')
        require(integer(row.get('matching_live_cells'),0,32) and row['matching_live_cells']==first['live'].bit_count(),'Actual live-cell observation missing')
        require(final['live']&~first['live']==0,'A retired original cell revived')
    mutation=report.get('mutation');require(type(mutation) is dict and mutation.get('source')=='fixture_external_native_mutation_no_material_credit'
            and mutation.get('economic_state_unchanged') is True,'Missing actual native retirement without economic credit')
    original,fingerprint=census(mutation['original_census']);index=mutation['index']
    require(integer(index,0,len(original['cells'])-1) and original['live']&(1<<index)!=0,'Mutation lacks an original live cell')
    require((mutation['x'],mutation['z'])==(original['chunkX'],original['chunkZ']) and [mutation['x'],mutation['z']] in chunks
            and fingerprint==mutation['immutable_sha256'],'Changed original mutation provenance')
    cell=original['cells'][index]
    require(mutation['block']==cell['block'] and mutation['position']==[(mutation['x']<<4)+cell['x'],cell['y'],(mutation['z']<<4)+cell['z']],'Actual mutation cell differs from its original witness')
    row=observations[chunks.index([mutation['x'],mutation['z']])];final,final_hash=census(row['final_census'])
    require(final_hash==fingerprint and final['live']&(1<<index)==0,'Original mutation was not durably retired')
def attachment(value):
    found=[]
    def visit(node):
        if type(node) is dict:
            for key,child in node.items():
                if key=='huntersgates:municipal_natural_deposit_census':found.append(child)
                else:visit(child)
        elif type(node) is list:
            for child in node:visit(child)
    visit(value);require(len(found)==1 and type(found[0]) is str,'Actual native chunk lacks one original census attachment');return found[0]
def saved_block(chunk,cell):
    sections=[s for s in chunk.get('sections',[]) if s.get('Y')==cell['y']//16]
    require(len(sections)==1,'Original ore section missing or duplicated')
    states=sections[0]['block_states'];palette=states['palette']
    require(type(palette) is list and 1<=len(palette)<=4096,'Invalid original block palette')
    if len(palette)==1:return palette[0]['Name']
    bits=max(4,(len(palette)-1).bit_length());per=64//bits
    index=((cell['y']&15)<<8)|(cell['z']<<4)|cell['x']
    data=states['data'];require(len(data)==(4096+per-1)//per,'Invalid original packed block array')
    value=((data[index//per]&((1<<64)-1))>>((index%per)*bits))&((1<<bits)-1)
    require(value<len(palette),'Original packed palette index is invalid')
    return palette[value]['Name']

def verify_ore_settings(level):
    generator=level['WorldGenSettings']['dimensions']['minecraft:overworld']['generator']
    require(generator.get('type')=='cityworld:hg_civilization','Ore qualification requires the original construction generator')
    delegate=generator['terrain_delegate']
    require(delegate.get('type')=='tellus:earth' and delegate['biome_source'].get('type')=='tellus:earth',
            'Ore qualification requires the original Tellus delegate')
    for settings in (delegate['settings'],delegate['biome_source']['settings']):
        require(type(settings.get('ore_distribution')) is int and settings['ore_distribution']==1,
                'The actual saved native generator has ore distribution disabled')
        require(type(settings.get('cave_generation')) is int and settings['cave_generation']==0,
                'Ore qualification changed the original thin-shell cave policy')

def original_ores(row,stored):
    original,_=census(row['initial_census']);final,_=census(row['final_census']);counts={'iron':0,'coal':0}
    for index,cell in enumerate(original['cells']):
        material=cell['block'];kind='iron' if material in ('minecraft:iron_ore','minecraft:deepslate_iron_ore') else 'coal' if material in ('minecraft:coal_ore','minecraft:deepslate_coal_ore') else None
        # Only surviving original live witnesses qualify. The external mutation
        # and its replaced block provide neither ore nor production credit.
        if kind and mineable(original,cell) and original['live']&(1<<index) and final['live']&(1<<index):
            require(saved_block(stored,cell)==material,'Original live ore witness differs from the actual saved block')
            counts[kind]+=1
    return counts

def original_quarry(row,stored):
    original,fingerprint=census(row['initial_census']);final,final_hash=census(row['final_census'])
    require(fingerprint==final_hash and final['live']&~original['live']==0,'Original quarry changed immutable authority or revived a bit')
    if original['schema'] not in (2,3,4):return {'faces':0,'resource_cells':0,'soil_cells':0}
    counts={'faces':1,'resource_cells':0,'soil_cells':0}
    for index,cell in enumerate(original['cells']):
        if not original['live']&(1<<index) or not final['live']&(1<<index):continue
        require(saved_block(stored,cell)==cell['block'],'Original live quarry block differs from the actual saved block')
        if mineable(original,cell):counts['soil_cells' if cell['block'] in SOILS else 'resource_cells']+=1
    return counts

def original_stair(row,stored):
    original,fingerprint=census(row['initial_census']);final,final_hash=census(row['final_census'])
    require(fingerprint==final_hash and final['live']&~original['live']==0,'Original stair changed immutable authority or revived a bit')
    if original['schema'] not in (3,4):return 0
    cells={(c['x'],c['y'],c['z']):(i,c) for i,c in enumerate(original['cells'])}
    positions=set()
    for point in original['access']:
        floor=dict(point,y=point['y']-1)
        index,cell=cells[(floor['x'],floor['y'],floor['z'])]
        if not original['live']&(1<<index) or not final['live']&(1<<index):return 0
        require(saved_block(stored,floor)==cell['block'] and cell['block'] in BLOCKS|SOILS,'Original stair support is not its actual retained full natural block')
        positions.update((point['x'],point['y']+rise,point['z']) for rise in range(4))
    target=original['target'];target_index=cells[(target['x'],target['y'],target['z'])][0]
    if not original['live']&(1<<target_index) or not final['live']&(1<<target_index):return 0
    positions.update((target['x'],target['y']+rise,target['z']) for rise in range(2))
    for x,y,z in positions:
        block=saved_block(stored,dict(x=x,y=y,z=z));entry=cells.get((x,y,z))
        if entry is None:require(block in ('minecraft:air','minecraft:cave_air','minecraft:void_air'),'Originally empty stair clearance was replaced')
        else:
            index,cell=entry
            if final['live']&(1<<index):require(block==cell['block'],'Original live stair witness differs from saved terrain')
            elif block not in ('minecraft:air','minecraft:cave_air','minecraft:void_air'):return 0  # Retired replacement never qualifies a usable route.
    return 1

def verify(directory,build,source,phase,require_ore=False,require_quarry=False,require_stair=False,require_stone=False):
    path=directory/'natural-census-inputs.json';manifest=read(path)
    require(manifest==current_inputs(directory,build,source),'Original frozen source, compiled classes or runtime differs')
    report=read(directory/f'natural-census-{phase}.json');validate_report(report,source,sha(path.read_bytes()),phase)
    world=directory/'world';require((world/'level.dat').is_file(),'Original native world missing')
    saved=report.get('saved_owner_sha256',{})
    require({'hunter_society.dat','huntersgates_infrastructure.dat','huntersgates_city_provider.dat','huntersgates_physical_cities.dat'}<=saved.keys(),'Missing original saved owners')
    for name,checksum in saved.items():
        require(re.fullmatch(r'(hunter_society|huntersgates_[a-z_]+)\.dat',name) and sha((world/'data'/name).read_bytes())==checksum,'Actual saved owner bytes changed')
    level=nbt(world/'level.dat')['Data'];require(level['WorldGenSettings']['seed']==9,'Original native world seed changed')
    stairs=0;stone_stairs=0;ores={'iron':0,'coal':0};quarries={'faces':0,'resource_cells':0,'soil_cells':0}
    if require_ore:verify_ore_settings(level)
    for cp,row in zip(report['chunks'],report['observations']):
        x,z=cp;stored=region_chunk(world/'region'/f'r.{x//32}.{z//32}.mca',x,z)
        require(stored is not None and stored.get('xPos')==x and stored.get('zPos')==z and stored.get('Status')=='minecraft:full','Missing actual original FULL chunk')
        require(attachment(stored)==row['final_census'],'Actual saved chunk witness differs from native observation')
        if require_stair or require_stone:
            count=original_stair(row,stored);stairs+=count
            if census(row['initial_census'])[0]['schema']==4:stone_stairs+=count
        if require_quarry:
            for kind,count in original_quarry(row,stored).items():quarries[kind]+=count
        if require_ore:
            for kind,count in original_ores(row,stored).items():ores[kind]+=count
    if require_ore:require(all(ores.values()),'The original six chunks lack surviving original iron and coal witnesses; no larger search is allowed')
    if require_stone:require(stone_stairs>0,'The original six chunks lack an actual surviving original stone-access route; no larger search is allowed')
    if require_stair:require(stairs>0,'The original six chunks lack a surviving bounded original stair route; no larger search is allowed')
    if require_quarry:require(all(quarries.values()),'The original six chunks lack a surviving original bounded quarry resource/soil face; no larger search is allowed')
    primary=nbt(world/'data/hunter_society.dat')['data']['huntersgates_society_services']
    require(primary['schema']>=2,'Original Society city owner absent')
    city=json.loads(primary['citylife'].decode('utf-8'));mutation=report['mutation']
    rows=[r for r in city['naturalDeposits']['chunks'] if r['x']==mutation['x'] and r['z']==mutation['z']]
    original,fingerprint=census(mutation['original_census'])
    require(len(rows)==1 and rows[0]['census']==fingerprint and rows[0]['cells']==len(original['cells'])
            and rows[0]['retired']&(1<<mutation['index'])!=0,'Actual original Society primary lacks the retired witness')
    if phase=='reopen':
        old_path=directory/'natural-census-fresh.json';old=read(old_path);validate_report(old,source,sha(path.read_bytes()),'fresh')
        require(report['previous_sha256']==sha(old_path.read_bytes()) and report['process_id']!=old['process_id'] and report['session']!=old['session'],'Reopen is not the distinct original process')
        require(report['chunks']==old['chunks'] and report['donor']==old['donor'] and report['mutation']==old['mutation'],'Reopen replaced original generated ownership')
        require([r['final_census'] for r in old['observations']]==[r['final_census'] for r in report['observations']],'Original native witnesses changed across reopen')
        require(report['total_gold']==old['total_gold'],'Original city money changed across this read-only component')
    return dict(status='passed',source=source,phase=phase,process_id=report['process_id'],requested_chunks=6,ore_required=require_ore,surviving_original_ores=ores if require_ore else None,quarry_required=require_quarry,original_quarries=quarries if require_quarry else None,stair_required=require_stair,original_stair_routes=stairs if require_stair else None,stone_access_required=require_stone,original_stone_access_routes=stone_stairs if require_stone else None,
                scope='Original FEATURES/chunk/depletion component only; worker mining, material production and freight remain unqualified.')
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--directory',type=Path,required=True)
    parser.add_argument('--build',type=Path,required=True);parser.add_argument('--source',required=True)
    parser.add_argument('--prepare',action='store_true');parser.add_argument('--phase',choices=('fresh','reopen'),default='fresh');parser.add_argument('--require-ore',action='store_true');parser.add_argument('--require-quarry',action='store_true');parser.add_argument('--require-stair-access',action='store_true');parser.add_argument('--require-stone-access',action='store_true');args=parser.parse_args()
    try:
        require(re.fullmatch('[0-9a-f]{40}',args.source) is not None,'Exact source commit required')
        result=prepare(args.directory,args.build,args.source) if args.prepare else verify(args.directory,args.build,args.source,args.phase,args.require_ore,args.require_quarry,args.require_stair_access,args.require_stone_access)
        print(json.dumps(result,sort_keys=True));return 0
    except (ValueError,OSError,KeyError,TypeError,subprocess.SubprocessError) as error:
        print(json.dumps(dict(status='rejected',reason=str(error)),sort_keys=True));return 1
if __name__=='__main__':raise SystemExit(main())
