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

def prepare(source,client,variant='standard'):
    require(variant in ('standard','titan','levitation','association'),'Known explicit visual profile required')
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
    output=build/('sans-ranged-journey-association' if variant=='association' else 'sans-ranged-journey-levitation' if variant=='levitation' else 'sans-ranged-journey-advanced' if variant=='titan' else 'sans-ranged-journey')
    require(stat.S_ISDIR(world_backup.checked_mode(output)),'Original downloaded current native combat artifact required')
    host=native.read_json(output/'host-result.json')
    development='master' if variant=='levitation' else 'advanced' if variant=='titan' else 'beginner'
    require(host['source']==source and host.get('scenario','combat')==(variant if variant in ('levitation','association') else 'combat') and host['development']==development,
            'Exact original native combat source/development required; no substitute actor or Authority')
    native.verify_manifest(output/'prepared-source.json',source)
    qualification=native.verify_results(output,host)
    require(qualification['status']=='passed','Original native world/log/player/process acceptance must pass before rendering')
    rows=[native.read_json(output/(stage+'-result.json')) for stage in native.STAGES]
    if variant=='titan':
        require(all(row['development']=='advanced' and row['controlled_mastery_fixture'] is True for row in rows),
                'Titan visual proof uses the original explicitly controlled Advanced fixture, never an earned mastery claim')
        require(rows[-1]['titan_actual_wide_hit_not_standard'] is True and rows[-1]['titan_native_width']==4
                and rows[-1]['titan_native_weighted_points']==3 and rows[-1]['paid_native_mana']>0,
                'Original paid native Titan and actual wide-body hit must qualify before rendering')
    if variant=='levitation':
        require(all(row['development']=='master' and row['qualification_scenario']=='levitation' for row in rows),
                'Only original controlled Master utility profile may supply the separate client')
        require(all(row['status']=='passed' for row in rows) and rows[-1]['levitation_original_cleanup_and_recovery'] is True,
                'Every original utility process and actual native cleanup must pass before client copy')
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
            'visual_variant':variant,'native_development':development,
            'native_run':host['run'],'original_native_host_sha256':native.digest(output/'host-result.json'),
            'original_world_inventory_sha256':hashlib.sha256(json.dumps(inventory,sort_keys=True).encode()).hexdigest(),
            'copied_files':len(inventory['files']),'scope':'Original current-source ordinary native actor/world copied and byte-verified BEFORE real client launch. Controlled starting history; no earned new level/trial/Authority, rendered result or complete Sans claim. Original evidence unchanged; this client copy becomes writable after launch.'}
    if variant=='association':
        marker['association_receipt']=rows[-1]['receipt']
        marker['scope']='Original Association owner from three independent native processes. No character, skill, rank, resource or cooldown edits for the client.'
    if variant=='titan':
        marker['original_native_titan_entry_price']=rows[-1]['paid_native_mana']
        marker['scope']='Original current-source controlled Advanced native actor/world copied and byte-verified before a separate actual Titan client. No new mastery, skills, resources, Job, trial or Authority are granted. Actual native Titan width/payment already qualified; graphical proof still required. Original evidence unchanged; this copy becomes writable after launch.'
    if variant=='levitation':
        marker['scope']='Original current-source separately qualified controlled Master personal Sans utility actor/world copied and byte-verified before a third actual client. No new mastery, skills, MP, Job, trial, Authority or native physics flag is granted. Physical keyboard/hover/cleanup proof still required. Original evidence unchanged; this copy becomes writable after launch.'
    with (requested/'sans-ranged-client.marker.json').open('x',encoding='utf-8') as f:json.dump(marker,f,indent=2);f.write('\n')
    print(json.dumps({'source':source,'owner':owner,'client':str(requested),'copied_files':marker['copied_files'],'status':'input_prepared_only'}))
    return marker

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--source',required=True);parser.add_argument('--client-dir',type=Path,required=True);parser.add_argument('--variant',choices=('standard','titan','levitation','association'),default='standard')
    args=parser.parse_args();prepare(args.source,args.client_dir,args.variant)

if __name__=='__main__':main()
