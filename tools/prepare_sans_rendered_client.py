"""Prepare a NEW CI-only real-client copy of a completed native Sans journey.

Never edits the original evidence world, player UUID, native saved data,
settings, resources or actor journal. The client must load its actual original
profile using normal Minecraft --uuid/--username launch arguments.
"""
from pathlib import Path
import argparse,hashlib,json,os,re,stat,subprocess
import run_sans_native_journey as native
import world_backup

ROOT=Path(__file__).resolve().parents[1]

def require(value,reason):
    if not value:raise ValueError(reason)

def prepare(source,client):
    require(os.environ.get('CI')=='true','This preparation is for an isolated CI client, never a managed or user launcher profile')
    require(re.fullmatch('[0-9a-f]{40}',source) is not None and os.environ.get('GITHUB_SHA')==source,'Exact current CI source required')
    env=os.environ.copy()
    for key in ('GIT_DIR','GIT_WORK_TREE','GIT_INDEX_FILE'):env.pop(key,None)
    actual=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,env=env,text=True).strip()
    require(actual==source,'Client checkout differs from original native source')
    build=ROOT/'addon/build'
    require(stat.S_ISDIR(world_backup.checked_mode(build)),'Regular disposable addon build directory required')
    requested=Path(client)
    require(requested.name.startswith('sans-ranged-client-') and requested.parent.resolve(strict=True)==build.resolve(strict=True),
            'Client directory must be one explicitly named fresh child of this checkout addon/build')
    require(not os.path.lexists(requested),'Preserve the previous client run; choose a NEW disposable directory')
    output=build/'sans-ranged-journey'
    require(stat.S_ISDIR(world_backup.checked_mode(output)),'Original downloaded current native combat artifact required')
    host=native.read_json(output/'host-result.json')
    require(host['source']==source and host.get('scenario','combat')=='combat' and host['development']=='beginner',
            'Current ordinary beginner native journey required; no alternate fixture or later Authority')
    native.verify_manifest(output/'prepared-source.json',source)
    qualification=native.verify_results(output,host)
    require(qualification['status']=='passed','Original native world/log/player/process acceptance must pass before rendering')
    rows=[native.read_json(output/(stage+'-result.json')) for stage in native.STAGES]
    owner=rows[-1]['owner']
    world=output/'native-world'
    require(stat.S_ISDIR(world_backup.checked_mode(world)),'Original regular closed evidence world required')
    require((world/'playerdata'/(owner+'.dat')).is_file(),'Actual original owner file required; never manufacture another player identity')
    requested.mkdir()
    # The guarded backup writer creates saves/world and saves/manifest.json.
    # Before launch this is a verified input copy. After Minecraft writes it,
    # the copy is a disposable working world, NOT an immutable backup receipt.
    inventory=world_backup.create(world,requested/'saves')
    require(world_backup.verify(requested/'saves')==inventory,'Original copied native bytes must verify before launch')
    config=requested/'config';config.mkdir()
    (config/'fml.toml').write_text('earlyWindowControl = false\n',encoding='utf-8')
    (requested/'options.txt').write_text('version:3955\nonboardAccessibility:false\npauseOnLostFocus:false\nrenderDistance:4\nsimulationDistance:5\nmaxFps:30\nenableVsync:false\nguiScale:2\ntutorialStep:none\nlang:en_us\n',encoding='utf-8')
    marker={'schema':1,'source':source,'owner':owner,'username':'HG_Sans_Disk','world_folder':'world',
            'native_run':host['run'],'original_native_host_sha256':native.digest(output/'host-result.json'),
            'original_world_inventory_sha256':hashlib.sha256(json.dumps(inventory,sort_keys=True).encode()).hexdigest(),
            'copied_files':len(inventory['files']),'scope':'Original current-source ordinary native actor/world copied and byte-verified BEFORE real client launch. Controlled starting history; no earned new level/trial/Authority, rendered result or complete Sans claim. Original evidence unchanged; this client copy becomes writable after launch.'}
    with (requested/'sans-ranged-client.marker.json').open('x',encoding='utf-8') as f:json.dump(marker,f,indent=2);f.write('\n')
    print(json.dumps({'source':source,'owner':owner,'client':str(requested),'copied_files':marker['copied_files'],'status':'input_prepared_only'}))
    return marker

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--source',required=True);parser.add_argument('--client-dir',type=Path,required=True)
    args=parser.parse_args();prepare(args.source,args.client_dir)

if __name__=='__main__':main()
