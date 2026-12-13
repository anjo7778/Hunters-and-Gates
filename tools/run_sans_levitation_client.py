"""Third CI-only real client. Preserve original native input and every failure."""
from pathlib import Path
import argparse,hashlib,json,math,os,signal,subprocess,sys,time,uuid
import prepare_sans_rendered_client as prepare
import run_sans_native_journey as native
import verify_sans_class_skill_format as class_format
import verify_sans_reopen_skill_custody as reopen_custody

ROOT=Path(__file__).resolve().parents[1]
def require(value,reason):native.require(value,reason)
def number(value):return type(value) in (int,float) and math.isfinite(value)
def vector(v):
    require(isinstance(v,dict) and set(v)=={'x','y','z'} and all(number(x) and abs(x)<30_000_000 for x in v.values()),'Actual finite original body vector required')
    return v
def body(b,owner,identity,baseline=None):
    require(b['owner']==owner and type(b['body']) is int and b['body']==identity,'Same original native owner/body required')
    require(all(type(b[k]) is int and b[k]>=0 for k in ('nativeTick','playerTick')),'Original native/player clocks required')
    require(all(b[k] is False for k in ('noGravity','noPhysics','flying','mayFly','invulnerable','passenger')) and number(b['gravity']) and 0<b['gravity']<=1,'Ordinary original native unmounted physics/flight/damage required')
    require(b['level']==80 and b['job']==0 and b['points']==7 and b['utility']=='LEVITATION','Controlled original utility cannot claim earned progression, Authority or a Job')
    require(number(b['mana']) and number(b['maximum']) and 0<=b['mana']<=b['maximum'] and number(b['health']) and b['health']>0,'Actual finite native resources required')
    vector(b['position']);vector(b['velocity'])
    if baseline:
        require(all(b[k]==baseline[k] for k in ('owner','world','gravity','maximum','level','job','points','revision','utility','health')),'Personal utility changed original custody/native resources/physics')

def verify_raw(result,first,last):
    transactions=result['native_serializations'];require(isinstance(transactions,list) and 1<=len(transactions)<=64,'Bounded actual original serializer observations required')
    observed=False;previous=-1
    for tx in transactions:
        require(tx['originalOwner']=='net.solocraft.util.JobSkillManager.syncJobSkills','Only original native serializer may explain raw custody')
        a,b=tx['before'],tx['after']
        body(a,first['owner'],first['body'],first);body(b,first['owner'],first['body'],first)
        for k in ('owner','body','nativeTick','playerTick','world','mana','maximum','sources','level','job','points','revision','utility'):
            require(a[k]==b[k],'Actual native formatter changed custody: '+k)
        require(a['playerTick']%40==0 and a['playerTick']>previous and a['owner']==first['owner'] and a['body']==first['body'],'Original same-body naturally scheduled ordered formatter required');previous=a['playerTick']
        require(a['learned']==b['learned'] or (not b['learned'].startswith('.') and a['learned']=='.'+b['learned']),'Native formatter can only remove its one leading sentinel')
        if first['playerTick']<a['playerTick']<=last['playerTick']:
            observed|=a['learned']==first['learned'] and b['learned']==last['learned'] and not b['learned'].startswith('.') and a['learned']=='.'+b['learned']
    class_rows=result.get('native_class_serializations',[])
    for tx in class_rows:
        body(tx['before'],first['owner'],first['body'],first);body(tx['after'],first['owner'],first['body'],first)
    restored=class_format.verify_restoration(class_rows,first,last,'playerTick')
    require(first['learned']==last['learned'] or observed or restored,'Different utility raw endpoints require the exact original removal/restoration; unchanged bytes are not a skill rewrite')

def verify_proof(result,marker):
    require(result['source']==marker['source'] and result['owner']==marker['owner'] and result['status']=='passed','Original exact-source utility client must actually pass')
    owner=marker['owner'];uuid.UUID(owner)
    require(marker['visual_variant']=='levitation' and marker['native_development']=='master','Original separately qualified controlled Master fixture required')
    initial=result['initial'];identity=initial['body'];body(initial,owner,identity)
    require(initial['onGround'] is True and initial['sources']==0 and initial.get('paidSource') is None,'Start with the original grounded owner and no source')
    ground=result['ground_y'];require(number(ground) and initial['position']['y']==ground,'Original native floor required')
    stages=('after_root','ascent','hover_first','hover_last','descent','landed','logout_active')
    prior=initial['nativeTick']
    for name in stages:
        b=result[name];body(b,owner,identity,initial);require(b['nativeTick']>=prior,'Actual native utility sequence cannot replay earlier ticks');prior=b['nativeTick']
    paid=result['after_root']['paidSource'];uuid.UUID(paid)
    roots=result['roots'];require(len(roots)==2 and len({r['event'] for r in roots})==2,'Two distinct actual original native root events required')
    for r in roots:
        uuid.UUID(r['event']);require(r['owner']==owner and r['ability']=='sans_soul_levitation' and type(r['paid']) is int and r['paid']>0
            and number(r['bank_before']) and number(r['bank_after']) and r['bank_before']-r['bank_after']==r['paid'] and r['bank_after']>=0,'Original positive native root debit must match its exact observed bank')
    require(roots[0]['native_tick']<=result['after_root']['nativeTick'] and roots[0]['bank_before']==initial['mana']
            and roots[1]['native_tick']>result['landed']['nativeTick'] and roots[1]['native_tick']<=result['logout_active']['nativeTick'],'Root payment must precede its own real source and follow dismissal for the second root')
    for label in ('activate','dismiss','reactivate_for_logout'):
        intent=result[label+'_actual_glfw_intent'];require(intent['action']=='UTILITY' and intent['key']=='F22' and 0<=intent['client_tick']-intent['press_client_tick']<5,'Actual original physical F22 utility tap required, never a wheel/packet replacement')
    ascent=result['ascent'];direction=ascent['accepted'];force=ascent['force']
    require(ascent['paidSource']==paid and ascent['position']['y']>=ground+2 and sum((ascent['position'][k]-initial['position'][k])**2 for k in ('x','z'))>=1
            and direction['jumping'] is True and direction['forward']>0 and force['input']['jumping'] is True and force['input']['forward']>0
            and force['desired']['y']>0 and sum(force['desired'][k]**2 for k in ('x','z'))>0,'Actual native source must apply original physical forward/up input and translate the unmounted body')
    require(direction['sequence']>0 and force['input']['sequence']>0,'Actual accepted source-bound physical intent required')
    start,end=result['hover_first'],result['hover_last'];require(end['nativeTick']-start['nativeTick']>=100,'At least100actual native hover ticks required')
    settled=start['force'];neutral=settled['input']
    require(abs(settled['desired']['y'])<=.04 and neutral['jumping'] is False and neutral['descending'] is False
            and neutral['forward']==neutral['strafe']==0,'Hover must start on actual neutral support after the ascent transition')
    observations=result['native_bodies'];require(isinstance(observations,list) and len(observations)<=512,'Bounded original native body observations required')
    trace=[b for b in observations if start['nativeTick']<=b['nativeTick']<=end['nativeTick']]
    require(len(trace)>=100 and result['hover_native_ticks']==len(trace),'Every actual consecutive hover body must be retained')
    previous=None;heights=[]
    for b in trace:
        body(b,owner,identity,initial)
        require(previous is None or b['nativeTick']==previous+1,'Missing/replayed native hover tick');previous=b['nativeTick']
        sample=b['accepted'];motion=b['force']
        require(b['paidSource']==paid and b['sources']==1 and b['onGround'] is False and b['position']['y']>ground+.5
                and sample['jumping'] is False and sample['descending'] is False and sample['strafe']==sample['forward']==0,'Same actual neutral airborne owner/source required throughout hover')
        require(motion['owner']==owner and motion['body']==identity and 0<=b['nativeTick']-motion['nativeTick']<=1
                and all(motion[k] is False for k in ('noGravity','flying','noPhysics')) and motion['gravity']==initial['gravity'],'Same current original paid source force and unchanged native physics required')
        heights.append(b['position']['y'])
    require(max(heights)-min(heights)<=.5 and abs(end['position']['y']-start['position']['y'])<=.25 and end['mana']<start['mana'],'Sustained real hover must remain bounded and spend original native upkeep')
    upkeep=result['upkeep'];require(isinstance(upkeep,list) and 0<len(upkeep)<=64 and len({d['event'] for d in upkeep})==len(upkeep),'Unique actual opaque native upkeep evidence required')
    for d in upkeep:
        uuid.UUID(d['event']);require(d['owner']==owner and d['source']==paid and type(d['paid']) is int and d['paid']>0 and d['before']-d['after']==d['paid'] and d['after']>=0,'Original positive native upkeep bank/owner/source required')
    for b in trace:
        force_tick=b['force']['nativeTick'];require(0<=force_tick-roots[0]['native_tick']<20 or any(0<=force_tick-d['nativeTick']<20 for d in upkeep),'Actual source force must be inside a current root/upkeep paid interval')
    clients=result['client_bodies'];require(isinstance(clients,list) and len(clients)<=512,'Bounded actual rendered client-body observations required')
    hover=[b for b in clients if start['nativeTick']<=b['observed_native_tick']<=end['nativeTick']]
    require(len(hover)>=20 and hover[-1]['client_tick']-hover[0]['client_tick']>=80 and hover[-1]['observed_native_tick']-hover[0]['observed_native_tick']>=80,'A sleeping/stale client body cannot qualify100native hover ticks')
    for c in hover:
        vector(c['position']);vector(c['velocity']);require(all(c[k] is False for k in ('no_gravity','no_physics','flying','passenger','on_ground')) and c['gravity']==initial['gravity'] and c['screen']=='none'
            and c['position']['y']>ground+.4,'Actual unobstructed original client must physically remain airborne with ordinary physics')
    require(max(c['position']['y'] for c in hover)-min(c['position']['y'] for c in hover)<=.75,'Native host snapshots cannot replace physically stable real-client hover')
    require(any(c['original_jump_key_down'] is True and c['sans_owns_jump_input'] is True and c['jumping'] is False and c['forward']>0 for c in clients)
            and any(c['descending'] is True for c in clients),'Actual rebound jump key must be held for Sans ascent while its shared vanilla jump is consumed; actual crouch remains required')
    descent=result['descent'];require(descent['paidSource']==paid and descent['crouching'] is True and descent['accepted']['descending'] is True
            and end['position']['y']-descent['position']['y']>.5 and descent['position']['y']<=ground+.6,'Original native crouch must cause real descent')
    landed=result['landed'];require(landed['onGround'] is True and abs(landed['position']['y']-ground)<.001 and landed['sources']==0 and landed.get('paidSource') is None,'Actual dismissal must release source and naturally land the unharmed owner')
    logout=result['logout_active'];uuid.UUID(logout['paidSource']);require(logout['paidSource']!=paid and logout['sources']==1,'Real logout must start with its own separately paid new source')
    reopened=result['reopened'];body(reopened,owner,reopened['body'],initial)
    require(reopened['body']!=identity and reopened['playerTick']>=80 and reopened['sources']==0 and reopened.get('paidSource') is None
            and result['first_nonce']!=result['reopened_nonce'],'Actual new native body/epoch cannot inherit source or change exact raw custody')
    require(reopen_custody.verify(result,logout,reopened),'Original exact raw custody or complete native saved/load/formatter bridge required')
    uuid.UUID(result['first_nonce']);uuid.UUID(result['reopened_nonce']);verify_raw(result,initial,landed);verify_raw(result,initial,logout)
    return dict(status='passed',scope='Controlled original real-client Sans utility physical component only; original Job/trials/earned progression/visual/integration/remaining cleanup checks still mandatory.',hover_native_ticks=len(trace),actual_client_hover_frames=len(hover),actual_native_roots=2,actual_native_upkeep=len(upkeep))

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--source',required=True);args=parser.parse_args()
    require(os.environ.get('CI')=='true' and os.name=='posix','Dedicated Linux CI only; never a local/user launcher')
    native.exact_source(args.source);build=ROOT/'addon/build';preflight=build/'sans-ranged-client-levitation-preflight.json'
    require(not preflight.exists(),'Preserve every previous utility preflight')
    native.write(preflight,dict(source=args.source,status='running'))
    try:
        native.reserve(build)
        available=next(int(line.split()[1])*1024 for line in Path('/proc/meminfo').read_text().splitlines() if line.startswith('MemAvailable:'))
        require(available>=5*1024**3,'Original five GiB available-memory guard required')
        import shutil
        for tool in ('Xvfb','xvfb-run','xdotool','xmodmap'):require(shutil.which(tool),'Original native CI display/input tool missing: '+tool)
        directory=build/'sans-ranged-client-levitation-ci';marker=prepare.prepare(args.source,directory,'levitation');native.reserve(build)
    except BaseException as failure:
        native.write(preflight,dict(source=args.source,status='failed',failure=str(failure),scope='Stopped before utility client launch; no physical acceptance.'));raise
    native.write(preflight,dict(source=args.source,status='input_verified_only',input=marker))
    original=build/'sans-ranged-journey-levitation/native-world';before=native.tree_hashes(original)
    receipt=dict(source=args.source,status='running',input=marker,original_native_world_files=len(before));native.write(directory/'launch-result.json',receipt)
    command=['xvfb-run','--auto-servernum','--server-args=-screen 0 1280x720x24 -noreset',sys.executable,str(ROOT/'tools/prepare_sans_x11_keys.py'),'--source',args.source,'--variant','levitation','--','./gradlew','--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true','-PsansRangedClientOwner='+marker['owner'],'-PsansRangedClientVariant=levitation',':runSansRangedClient']
    env=os.environ.copy();env.update(LIBGL_ALWAYS_SOFTWARE='1',ALSOFT_DRIVERS='null');started=time.monotonic()
    try:
        with (directory/'original-client-console.log').open('x') as log:
            process=subprocess.Popen(command,cwd=ROOT/'addon',env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=True)
            try:code=process.wait(timeout=900)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid,signal.SIGTERM)
                try:process.wait(timeout=10)
                except subprocess.TimeoutExpired:os.killpg(process.pid,signal.SIGKILL);process.wait(timeout=10)
                raise
        receipt.update(exit_code=code,elapsed_seconds=time.monotonic()-started)
        require(code==0,'Original utility Gradle/client failed; preserve console/world/results')
        require(native.tree_hashes(original)==before,'Original utility evidence world changed during client copy run');native.exact_source(args.source)
        result=native.read_json(directory/'sans-ranged-client-evidence/result.json');receipt.update(verify_proof(result,marker))
        import prepare_sans_x11_keys as keys
        layout=native.read_json(directory/'x11-function-key-layout.json');require(layout['source']==args.source and layout['visual_variant']=='levitation' and layout['status']=='configured_only' and layout['verified']==keys.verify(layout['after']),'Original actual disposable X layout required')
        files={}
        for folder in ('addon/src/main','addon/src/clientTest'):
            for p in sorted((ROOT/folder).rglob('*')):
                if p.is_file():
                    name=p.relative_to(ROOT).as_posix();digest=native.digest(p);require(hashlib.sha256(native.git('show',args.source+':'+name)).hexdigest()==digest,'Utility client source differs from exact original Git blob: '+name);files[name]=digest
        compiled={p.relative_to(ROOT).as_posix():native.digest(p) for p in sorted((build/'classes/java/clientTest').rglob('*.class'))}
        require(any(p.endswith('/SansLevitationClientProof.class') for p in compiled),'Actual separate utility client fixture was not compiled')
        receipt.update(source_files=files,compiled_client_files=compiled,original_native_input_preserved=True)
    except BaseException as failure:receipt.update(status='failed',failure=str(failure),elapsed_seconds=time.monotonic()-started);raise
    finally:native.write(directory/'launch-result.json',receipt)
    print(json.dumps({k:v for k,v in receipt.items() if k not in ('source_files','compiled_client_files')},indent=2))

if __name__=='__main__':main()
