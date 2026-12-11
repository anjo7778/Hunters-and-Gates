"""Dedicated CI Sans client; preserves native input and every failed output."""
from pathlib import Path
import argparse,hashlib,json,os,re,shutil,signal,struct,subprocess,sys,time,zlib
import prepare_sans_rendered_client as prepare
import run_sans_native_journey as native

ROOT=Path(__file__).resolve().parents[1]
CAPTURES={'settings-gaster','settings-bones','settings-gravity','settings-resources','settings-saved','gaster-charging','gaster-firing','settings-reopened'}

def require(value,reason):native.require(value,reason)

def png(path):
    require(path.is_file() and not path.is_symlink() and 0<path.stat().st_size<=12*1024**2,'Bounded original rendered PNG required')
    data=path.read_bytes();require(data[:8]==b'\x89PNG\r\n\x1a\n','Original PNG signature required')
    offset=8;header=None;payload=bytearray();ended=False
    while offset<len(data):
        require(offset+12<=len(data),'Truncated PNG chunk')
        size=struct.unpack_from('>I',data,offset)[0];kind=data[offset+4:offset+8];end=offset+12+size
        require(end<=len(data) and size<=12*1024**2,'Unbounded PNG chunk')
        body=data[offset+8:offset+8+size]
        require(zlib.crc32(kind+body)&0xffffffff==struct.unpack_from('>I',data,end-4)[0],'Original PNG chunk CRC differs')
        if kind==b'IHDR':
            require(header is None and offset==8 and size==13,'Single first PNG header required');header=struct.unpack('>IIBBBBB',body)
        elif kind==b'IDAT':payload.extend(body)
        elif kind==b'IEND':require(size==0 and end==len(data),'PNG trailing content');ended=True
        offset=end
    require(ended and header is not None and header[:3]==(1280,720,8) and header[3] in (2,6) and header[4:]==(0,0,0),'Exact actual GUI2 framebuffer PNG required')
    expected=720*(1+1280*(3 if header[3]==2 else 4));decoder=zlib.decompressobj();raw=decoder.decompress(payload,expected+1)
    require(len(raw)==expected and decoder.eof and not decoder.unused_data and not decoder.unconsumed_tail,'Bounded complete native screenshot pixels required')
    require(len(set(raw))>8,'Uniform/empty framebuffer cannot qualify a rendered frame')
    return hashlib.sha256(data).hexdigest()

def verify(directory,source,marker):
    result=native.read_json(directory/'sans-ranged-client-evidence/result.json')
    require(result['status']=='passed' and result['source']==source and result['owner']==marker['owner'],'Original exact-source client must actually pass')
    require(result['input']==marker and result['gui_scale']==2 and result['framebuffer']==[1280,720] and result['scaled']==[640,360],'Original input and GUI2 profile changed')
    require(result['first_nonce']!=result['reopened_nonce'],'Actual READY nonce must change after normal disconnect/reopen')
    require(result['input_release_client_tick']-result['input_press_client_tick']>=2,'Physical key must span actual client polls')
    require(result.get('input_press_native_screen')=='none','Actual native gameplay must be unobstructed before physical casting; menus cannot be bypassed')
    require(result.get('actual_glfw_primary_press_observed') is True and result.get('actual_native_primary_intent_observed') is True,'Real GLFW polling and original production arbiter must observe the physical primary key')
    layout=native.read_json(directory/'x11-function-key-layout.json')
    require(layout['source']==source and layout['status']=='configured_only','Original disposable native X layout receipt required')
    import prepare_sans_x11_keys as xkeys
    require(layout['verified']==xkeys.verify(layout['after']),'Original native F13-F24 mapping must verify from the retained actual X server table')
    before,after,saved,reopened=(result[key] for key in ('before_settings','after_settings','after_paid_visual_native_save_baseline','reopened'))
    require(before['owner']==after['owner']==saved['owner']==reopened['owner']==marker['owner'] and before['body']==after['body']==saved['body']!=reopened['body'],'Actual original native owner/body epochs required')
    require(after['revision']==before['revision']+1==saved['revision']==reopened['revision'] and after['quantity']==saved['quantity']==reopened['quantity']==1,'Saved real quantity/revision must survive native reopen')
    require(before['mana']==before['maximum']==after['mana']==after['maximum'] and before['sources']==after['sources']==0,'Native settings edit cannot grant mana or sources')
    for field in ('level','job','points','learned'):
        require(before[field]==after[field],'Settings edit changed original progression: '+field)
        require(saved[field]==reopened[field],'Native save/reopen changed its actual post-combat state: '+field)
    require(saved['job']==after['job'] and set(filter(None,after['learned'].replace('.',',').split(','))).issubset(set(filter(None,saved['learned'].replace('.',',').split(',')))),
            'Paid controlled visual casting cannot erase original skills or claim a Job')
    receipts=result['receipts'];require(len(receipts)==1,'One actual physical cast must create exactly one native entry receipt')
    receipt=receipts[0]
    require(receipt['source_ability']=='gaster_blaster' and receipt['actor']==marker['owner'] and receipt['paid']>0
            and receipt['bank_before']-receipt['bank_after']==receipt['paid'],'Actual original player-mana debit/receipt required')
    captures=result['captures'];require(set(captures)==CAPTURES,'Every original GUI/charge/fire/reopen capture is mandatory')
    for name,row in captures.items():
        require(row['file']==name+'.png' and row['source']==source and row['width']==1280 and row['height']==720 and row['render_frame']>0,'Original capture metadata differs')
        require(png(directory/'sans-ranged-client-evidence'/row['file'])==row['sha256'],'Original screenshot digest differs')
    charge,fire=(captures[name] for name in ('gaster-charging','gaster-firing'))
    require(charge['actual_source_uuid']==fire['actual_source_uuid'] and charge['actual_visual_owner']==fire['actual_visual_owner']==marker['owner']
            and charge['actual_phase']=='CHARGING' and fire['actual_phase']=='FIRING' and charge['render_frame']<fire['render_frame']
            and charge['camera']==fire['camera']=='THIRD_PERSON_BACK','Same paid original source must actually render both phases')
    for row in (charge,fire):
        require(row.get('native_screen')=='none' and row.get('original_render_admitted') is True,'Native rendered frame must be admitted and unobstructed by another menu')
        nodes=row['actual_frame']['nodes'];require(len(nodes)==1 and nodes[0]['kind']=='STANDARD' and nodes[0]['phase']==row['actual_phase'],'One actual paid Standard source frame required')
    return {'status':'passed','source':source,'owner':marker['owner'],'actual_client_body_epochs':2,'captures':len(captures),'native_receipts':1,
            'scope':result['scope'],'manual_image_review_required':True}

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--source',required=True);args=parser.parse_args()
    require(os.environ.get('CI')=='true' and os.name=='posix','Dedicated Linux CI only; never launch on the user desktop')
    native.exact_source(args.source);build=ROOT/'addon/build'
    preflight=build/'sans-ranged-client-preflight.json';require(not preflight.exists(),'Preserve the earlier client preflight')
    native.write(preflight,{'source':args.source,'status':'running','scope':'Prelaunch input verification only; no actual client proof.'})
    try:
        native.reserve(build)
        available=next(int(line.split()[1])*1024 for line in Path('/proc/meminfo').read_text().splitlines() if line.startswith('MemAvailable:'))
        require(available>=5*1024**3,'Five GiB available memory required before the isolated Gradle/client launch')
        for tool in ('Xvfb','xvfb-run','xdotool','xmodmap'):require(shutil.which(tool),'Required real-client input/display tool missing: '+tool)
        directory=build/'sans-ranged-client-ci';marker=prepare.prepare(args.source,directory);native.reserve(build)
    except BaseException as failure:
        native.write(preflight,{'source':args.source,'status':'failed','failure':str(failure),'scope':'Stopped before client launch; not rendered acceptance.'});raise
    native.write(preflight,{'source':args.source,'status':'input_verified_only','input':marker})
    # Preserve every original native input byte across the actual writable copy.
    original=build/'sans-ranged-journey/native-world';before=native.tree_hashes(original)
    receipt={'source':args.source,'status':'running','input':marker,'original_native_world_files':len(before)}
    native.write(directory/'launch-result.json',receipt)
    command=['xvfb-run','--auto-servernum','--server-args=-screen 0 1280x720x24 -noreset',sys.executable,str(ROOT/'tools/prepare_sans_x11_keys.py'),'--source',args.source,'--','./gradlew','--no-daemon','--max-workers=2',
             '-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true',
             '-PsansRangedClientOwner='+marker['owner'],':runSansRangedClient']
    env=os.environ.copy();env.update(LIBGL_ALWAYS_SOFTWARE='1',ALSOFT_DRIVERS='null')
    started=time.monotonic()
    try:
        with (directory/'original-client-console.log').open('x') as log:
            process=subprocess.Popen(command,cwd=ROOT/'addon',env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=True)
            try:code=process.wait(timeout=900)
            except subprocess.TimeoutExpired:
                # Only this explicitly owned fresh CI process group, never a
                # user desktop or another chat/test process.
                os.killpg(process.pid,signal.SIGTERM)
                try:process.wait(timeout=10)
                except subprocess.TimeoutExpired:os.killpg(process.pid,signal.SIGKILL);process.wait(timeout=10)
                raise
        receipt.update(exit_code=code,elapsed_seconds=time.monotonic()-started)
        require(code==0,'Original client/Gradle process failed; preserve its console/world/evidence')
        require(native.tree_hashes(original)==before,'Original native evidence world changed during graphical copy test')
        native.exact_source(args.source)
        receipt.update(verify(directory,args.source,marker))
        source_files={}
        for folder in ('addon/src/main','addon/src/clientTest'):
            for path in sorted((ROOT/folder).rglob('*')):
                if path.is_file():
                    name=path.relative_to(ROOT).as_posix();digest=native.digest(path)
                    require(hashlib.sha256(native.git('show',args.source+':'+name)).hexdigest()==digest,'Client source differs from exact Git blob: '+name)
                    source_files[name]=digest
        compiled={path.relative_to(ROOT).as_posix():native.digest(path) for path in sorted((build/'classes/java/clientTest').rglob('*.class'))}
        require(any(name.endswith('/SansRangedClientProof.class') for name in compiled),'Original dedicated client fixture was not compiled')
        receipt.update(source_files=source_files,compiled_client_files=compiled,original_native_input_preserved=True)
    except BaseException as failure:
        receipt.update(status='failed',failure=str(failure),elapsed_seconds=time.monotonic()-started)
        raise
    finally:native.write(directory/'launch-result.json',receipt)
    print(json.dumps({k:v for k,v in receipt.items() if k not in ('source_files','compiled_client_files')},indent=2))

if __name__=='__main__':main()
