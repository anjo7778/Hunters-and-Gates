"""Dedicated CI Sans client; preserves native input and every failed output."""
from pathlib import Path
import argparse,hashlib,json,math,os,re,shutil,signal,struct,subprocess,sys,time,uuid,zlib
import prepare_alpha21_judgment_client as prepare
import run_sans_native_journey as native
import verify_sans_class_skill_format as class_format

ROOT=Path(__file__).resolve().parents[1]
CAPTURES={'settings-gaster','settings-bones','settings-gravity','settings-resources','settings-saved','gaster-charging','gaster-firing','aerial-dodge','settings-reopened','hud-editor','hud-combat'}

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

def verify_settings_native_format(result,prior,after):
    """Exact raw endpoints or the matching ORIGINAL naturally observed removal."""
    transactions=result['native_settings_serializer_samples']
    require(isinstance(transactions,list) and len(transactions)<=64,'Bounded actual native settings serializer observations required')
    observed=False;previous=-1
    for transaction in transactions:
        require(transaction['originalOwner']=='net.solocraft.util.JobSkillManager.syncJobSkills','Only original native serialization may explain settings formatting')
        first,last=transaction['before'],transaction['after']
        require(type(first['tick']) is int and first['tick']==last['tick'] and previous<first['tick'] and first['tick']%40==0,'Original scheduled same-tick ordered settings serializer required')
        previous=first['tick']
        for key in ('owner','body','mana','maximum','sources','level','job','points','revision','quantity','blasterType','automaticDodge'):
            require(first[key]==last[key],'Native serializer changed settings custody: '+key)
        for key in ('owner','body','level','job','points'):
            require(first[key]==prior[key],'Native serializer changed original settings actor/progression: '+key)
        require(first['learned']==last['learned'] or (not last['learned'].startswith('.') and first['learned']=='.'+last['learned']), 'Native serializer may only remove its one leading sentinel')
        if prior['tick']<first['tick']<=after['tick']:
            observed|=first['learned']==prior['learned'] and last['learned']==after['learned'] and not last['learned'].startswith('.') and first['learned']=='.'+last['learned']
    restored=class_format.verify_restoration(result.get('native_settings_class_serializer_samples',[]),prior,after,'tick')
    require(prior['learned']==after['learned'] or observed or restored,'Different raw endpoints require the matching original removal/restoration; unchanged bytes need no inferred intermediate rewrite')
    return True

def verify_inter_action_native_format(result,prior,before):
    """One-dot removal needs the original bounded HEAD/RETURN transaction."""
    transactions=result['native_between_actions_serializer_samples']
    require(isinstance(transactions,list) and len(transactions)<=64,'Bounded original inter-action serializer observations required')
    previous=prior['tick'];observed=False
    for transaction in transactions:
        require(transaction['originalOwner']=='net.solocraft.util.JobSkillManager.syncJobSkills','Only the pinned original native serializer can explain the inter-action formatting')
        first,last=transaction['before'],transaction['after']
        require(type(first['tick']) is int and type(last['tick']) is int and first['tick']==last['tick']
                and previous<first['tick']<=before['tick'] and first['tick']%40==0,'Original same-tick naturally scheduled serializer must be inside the actual action interval')
        previous=last['tick']
        for key in ('owner','body','mana','maximum','sources','level','job','points','revision','quantity','blasterType','automaticDodge'):
            require(first[key]==last[key],'Original native serializer changed custody: '+key)
        for key in ('owner','body','level','job','points','revision','quantity','blasterType','automaticDodge'):
            require(first[key]==prior[key],'Original inter-action serializer changed identity/progression/settings: '+key)
        require(native_skill_format_only(first['learned'],prior['learned']),'Original serializer cannot grant/remove/reorder skills')
        removed=not last['learned'].startswith('.') and first['learned']=='.'+last['learned']
        require(first['learned']==last['learned'] or removed,'Original serializer may remove only its one leading sentinel')
        observed|=removed and first['learned']==prior['learned'] and last['learned']==before['learned']
    require(before['learned'] in (prior['learned'],'.'+prior['learned']) or observed,
            'A removed leading sentinel requires the exact observed original serializer transaction; no raw skill rewrite/grant')
    return True

def verify_slip(result,frame,origin,actual):
    draw=result.get('paid_evasion_draw')
    require(isinstance(draw,dict) and draw==frame.get('paid_evasion_draw')
            and type(draw.get('body')) is int and type(frame.get('client_body')) is int
            and draw['body']==frame['client_body'],'Original same-frame local evasion pose required')
    require(all(type(draw.get(k)) in (int,float) and math.isfinite(draw[k]) for k in ('age','lean','x','z')),
            'Missing or nonfinite paid evasion draw')
    age=draw['age']
    require(0<=age<6 and 0<abs(draw['lean'])<=.225
            and abs(draw['lean']+.225*math.cos(age*.76)*(1-age/6))<1e-6,
            'Slip must match the actual six-tick lean curve')
    dx,dz=actual['x']-origin['x'],actual['z']-origin['z']
    length=math.hypot(dx,dz)
    require(length>0 and abs(math.hypot(draw['x'],draw['z'])-1)<1e-5
            and draw['x']*dx+draw['z']*dz>.999*length,
            'Rendered slip must follow the original paid horizontal movement')


def verify_aerial(result,owner):
    """Immutable original observations only. Synthetic controls cannot qualify gameplay."""
    def number(value):return type(value) in (int,float) and math.isfinite(value)
    def vector(value):
        require(isinstance(value,dict) and set(value)=={'x','y','z'} and all(number(v) and abs(v)<30_000_000 for v in value.values()),'Finite original native motion vector required')
        return value
    def distance(a,b):return sum((a[k]-b[k])**2 for k in ('x','y','z'))
    variant=result.get('visual_variant','standard');require(variant in ('standard','titan','association'),'Original declared visual variant required')
    root,name=('sans_instinctive_dodge','Hunter Instinctive Dodge') if variant=='titan' else ('sans_emergency_shortcut','Hunter Emergency Shortcut')
    learned=result['aerial_original_learned_root']
    require(learned==dict(id=root,native_name=name,actual_learned=True,actual_native_available=True),'Exact original variant learned and available native evasion root required')
    require(name in set(filter(None,result['before_aerial']['learned'].replace('.',',').split(','))),'Original raw learned list must actually contain this same native root; no granted canonical replacement')
    arrow=result['aerial_original_arrow'];uuid.UUID(arrow['uuid'])
    require(arrow['no_gravity'] is False and number(arrow['gravity']) and 0<arrow['gravity']<=1,'Original native arrow must retain ordinary gravity')
    vector(arrow['position']);vector(arrow['velocity'])
    moved=result['aerial_movement'];frame=result['captures']['aerial-dodge']
    require(frame['actual_movement']==moved and frame['original_arrow_uuid']==arrow['uuid'],'Rendered aerial image must retain the SAME original native movement/arrow')
    require(moved['kind']=='AERIAL_STEP' and moved['result']=='CURRENT' and moved['moved'] is True and arrow['uuid'] in moved['originalThreatSources'],'Actual paid completed aerial step must observe the real original arrow')
    require(arrow['native_tick']<=moved['nativeTick']<=arrow['native_tick']+8,'Actual bounded native arrow/movement chronology required')
    origin,destination,actual=(vector(moved[k]) for k in ('origin','destination','positionAfter'))
    require(origin['y']==destination['y'] and .0025<distance(origin,actual)<=64 and distance(destination,actual)<.0001,'Original native evasion must complete only horizontal movement inside its unchanged reach')
    verify_slip(result,frame,origin,actual)
    initial,final=(moved[k] for k in ('motionBefore','motionAfter'))
    for sample in (initial,final):
        vector(sample['velocity'])
        require(sample['grounded'] is False and sample['noGravity'] is False and sample['noPhysics'] is False and sample['invulnerable'] is False and number(sample['gravity']) and 0<sample['gravity']<=1,'Actual original airborne native gravity/collision/damage required at both movement boundaries')
    require(initial==final and abs(initial['velocity']['y'])<=4,'Actual native aerial movement must preserve all original motion and physics')
    receipts=result['aerial_receipts'];require(len(receipts)==1,'Exactly one separate actual native aerial receipt required')
    receipt=receipts[0];uuid.UUID(receipt['event'])
    require(receipt['event'] not in {r['event'] for r in result['receipts']},'The original Gaster receipt cannot be replayed as a second aerial debit')
    require(all(type(receipt[k]) is int and 0<=receipt[k]<2**63 for k in ('native_tick','native_server_tick','native_world_tick_at_commit'))
            and receipt['native_tick']==receipt['native_world_tick_at_commit'] and receipt['native_server_tick']==moved['nativeTick'],
            'Original receipt world-time must match its actual world clock; movement must match its SAME actual server tick, never compare unlike restart clocks')
    require(receipt['source_ability']==root and receipt['actor']==owner
            and all(number(receipt[k]) for k in ('paid','bank_before','bank_after')) and receipt['paid']>0 and receipt['bank_after']>=0
            and receipt['bank_before']-receipt['bank_after']==receipt['paid'],'Actual same-tick original learned player-mana Emergency debit required')
    require(vector(receipt['native_position_at_payment'])==origin and vector(receipt['native_velocity_at_payment'])==initial['velocity'],'Original native payment must precede this exact unchanged-motion displacement')
    require(result['aerial_actual_glfw_jump'] is True and result['aerial_jump_release_client_tick']>=result['aerial_jump_press_client_tick']
            and frame['client_tick']>=result['aerial_jump_release_client_tick'],'Actual GLFW/native Space jump and release must precede the real airborne frame')
    ground=result['aerial_ground_y'];require(number(ground),'Actual original ground height required')
    client=vector(frame['actual_client_position']);vector(frame['actual_client_velocity'])
    require(frame['actual_client_on_ground'] is False and ground+.05<client['y']<ground+4
            and sum((client[k]-actual[k])**2 for k in ('x','z'))<.01,'Actual rendered client must really be airborne AFTER native horizontal movement synchronization')
    require(frame['actual_client_no_gravity'] is False and frame['actual_client_no_physics'] is False and frame['actual_client_flying'] is False and frame['actual_client_invulnerable'] is False
            and frame['actual_client_gravity']==initial['gravity'] and frame['camera']=='THIRD_PERSON_BACK' and frame['native_screen']=='none','Actual unobstructed native client physics must remain unchanged')
    landing=result['aerial_natural_landing'];at=vector(landing['position']);vector(landing['velocity'])
    require(landing['native_tick']>moved['nativeTick'] and landing['on_ground'] is True and abs(at['y']-ground)<.001
            and landing['no_gravity'] is False and landing['no_physics'] is False and landing['flying'] is False and landing['invulnerable'] is False and landing['gravity']==initial['gravity']
            and number(landing['health']) and landing['health']==result['aerial_health_before']>0,'Original native gravity must naturally land the same unharmed owner without flight/hover')
    prior,before,saved=(result[k] for k in ('after_paid_visual_native_save_baseline','before_aerial','after_aerial_native_save_baseline'))
    for key in ('owner','body','level','job','points','revision','quantity','blasterType'):
        require(prior[key]==before[key],'Native custody changed between actual actions: '+key)
    verify_inter_action_native_format(result,prior,before)
    require(result['aerial_custody_actual_before']==before and result['aerial_custody_actual_after']==saved,'Preserve exact assertion-time aerial native samples, including failures')
    for key in ('owner','body','level','job','points','learned','revision','quantity','blasterType'):
        require(before[key]==saved[key],'Actual aerial evasion changed native custody: '+key)
    return {'native_receipts':1,'original_arrow':arrow['uuid'],'actual_paid_aerial_movement':True,'actual_natural_landing':True}

def verify_capture_io(result):
    require(result['pending_original_pngs']==[],'Every original framebuffer image must finish writing before success')
    captures=result['captures'];require(set(captures)==CAPTURES,'All nine original and both HUD images remain mandatory with asynchronous file encoding')
    for row in captures.values():
        require(row['capture_io']=='BOUNDED_ASYNC_PNG','Original framebuffer readback must remain separate from bounded file encoding')
        require(all(type(row[k]) is int and 0<=row[k]<90_000_000_000 for k in ('framebuffer_readback_nanos','png_write_nanos')),
                'Original readback/PNG timing must remain finite and inside the unchanged ninety-second step bound')
    return True

def verify_dodge_setting(result):
    """A normal preference edit cannot supply learned roots or native resources."""
    edit=result['automatic_dodge_setting_edit'];before,after=edit['actual_before'],edit['actual_after']
    require(type(before['automaticDodge']) is bool and after['automaticDodge'] is True,'Actual native saved dodge choice required')
    clicks=edit['actual_native_ui_clicks']
    preflight=result['automatic_dodge_choice_preflight']
    require(type(preflight['automaticDodge']) is bool and clicks==(0 if preflight['automaticDodge'] else 1)
            and edit['no_setting_edit'] is (clicks==0),'Original no-edit observation must be distinguished from an actual settings transaction')
    if clicks==0:
        require(before==after,'A no-edit receipt is one actual current sample, never a fabricated transition between different raw snapshots')
        for field in ('owner','body','mana','maximum','sources','level','job','points','revision','quantity','blasterType','automaticDodge'):
            require(preflight[field]==before[field],'Untouched preference preflight changed native custody: '+field)
        require(preflight['learned']==before['learned'] or preflight['learned']=='.'+before['learned'] or before['learned']=='.'+preflight['learned'],
                'Only native leading-sentinel formatting may differ between separate no-edit observations; no learned grant/removal')
    else:require(before==preflight,'A real setting edit must retain its exact original pre-edit sample')
    require(type(clicks) is int and clicks==(0 if before['automaticDodge'] else 1)
            and after['revision']==before['revision']+clicks,'Only one acknowledged original UI toggle when disabled is permitted')
    for field in ('owner','body','mana','maximum','sources','level','job','points','quantity','blasterType'):
        require(before[field]==after[field],'Dodge preference changed original native custody: '+field)
    verify_settings_native_format(result,before,after)
    for name in ('before_settings','after_settings','after_paid_visual_native_save_baseline','before_aerial','after_aerial_native_save_baseline','reopened'):
        require(result[name]['automaticDodge'] is True,'Original automatic dodge preference must survive all actual actions and native reopen')
    baseline=result.get('titan_type_edit',{}).get('actual_before',result['before_settings'])
    for field in ('owner','body','mana','maximum','sources','level','job','points','quantity','blasterType','revision','automaticDodge'):
        require(baseline[field]==after[field],'The actual pre-type/quantity baseline changed after the acknowledged dodge choice: '+field)
    verify_settings_native_format(result,after,baseline)
    return True

def native_skill_format_only(a,b):
    return a==b or a=='.'+b or b=='.'+a

def verify_native_save_boundary(result):
    action,saved,reopened=(result[k] for k in ('after_aerial_native_save_baseline','actual_native_before_save','reopened'))
    transactions=result['native_idle_before_save_samples'];poll=result['native_before_save_poll']
    require(1<=len(transactions)<=64 and transactions[-1]['after']==saved,'Retain bounded actual native serializer calls and exact original return snapshot')
    previous=action['tick']
    gains=result.get('native_association_recovery',[])
    require(len(gains)<=512 and (not gains or result.get('visual_variant')=='association'),'Only real Association recovery may affect idle balance')
    balance=action['mana']
    index=0
    if result.get('visual_variant')=='association':
        require(saved['mana']==saved['maximum'],'Wait for native full recovery before saving')
        previous_observation=action['observation']
    for transaction in transactions:
        require(transaction['originalOwner']=='net.solocraft.util.JobSkillManager.syncJobSkills','Only the pinned original native serializer can supply this observation')
        first,last=transaction['before'],transaction['after']
        require(type(first['tick']) is int and first['tick']==last['tick'] and first['tick']>previous,'Record the actual same-tick original native invocation')
        previous=last['tick']
        if result.get('visual_variant')=='association':
            while index<len(gains) and gains[index]['observation']<first['observation']:
                gain=gains[index]
                require(gain['owner']==action['owner'] and gain['body']==action['body']
                        and action['tick']<=gain['tick']<=first['tick'] and gain['observation']>previous_observation
                        and gain['before']==balance<gain['after']<=action['maximum'],'Foreign or discontinuous native recovery')
                index+=1
                balance=gain['after']
                previous_observation=gain['observation']
            require(previous_observation<first['observation']<last['observation'],'Original formatter and recovery order required')
            previous_observation=last['observation']
        for sample in (first,last):
            for key in ('owner','body','mana','maximum','sources','level','job','points','revision','quantity','blasterType','automaticDodge'):
                require(sample[key]==(balance if key=='mana' else action[key]),'Original native formatter changed custody: '+key)
            require(native_skill_format_only(sample['learned'],action['learned']),'Original idle formatter cannot grant, remove or reorder learned skills')
        require(first['learned'] in (last['learned'],'.'+last['learned']),'Pinned original serializer may only remove its one leading sentinel')
    require(index==len(gains),'Unconsumed native gain')
    require(saved['tick']>action['tick'] and saved['tick']%40==0 and not saved['learned'].startswith('.') and reopened['tick']>=80,
            'Observe the naturally scheduled original40tick native serializer, without invoking or rewriting it')
    require(0<=poll['tick']-saved['tick']<=4,'Actual pre-disconnect poll must follow the observed native return within four ticks')
    for key in ('owner','body','mana','maximum','sources','level','job','points','revision','quantity','blasterType','automaticDodge'):
        require(poll[key]==saved[key],'Original pre-disconnect state changed after its native observation: '+key)
    require(native_skill_format_only(poll['learned'],saved['learned']),'Keep original raw pre-disconnect poll without normalizing or replacing it')
    require(result['reopened_expected_before_save']==saved and result['reopened_actual_before_assertion']==reopened,'Keep exact real assertion/native-formatter samples')
    for key in ('owner','level','job','points','learned','revision','quantity','blasterType','automaticDodge'):
        require(saved[key]==reopened[key],'Exact raw original native save/reopen custody changed: '+key)
    require(saved['body']!=reopened['body'],'Save/reopen must create a different real original body')
    return True

def verify_hud(result,owner):
    edit=result['hud_layout_edit'];before,after=edit['before'],edit['after']
    for layout in (before,after):
        require(set(layout)=={'visible','autoHide','x','y','scale','opacity'} and type(layout['visible']) is bool and type(layout['autoHide']) is bool
                and all(type(layout[k]) in (int,float) and math.isfinite(layout[k]) for k in ('x','y','scale','opacity')),'Closed finite original local display layout required')
    require(edit['actual_native_drag'] is True and after['visible'] is True and before['autoHide']==after['autoHide'] is True
            and 0<=after['x']<before['x']<=1 and 0<=before['y']<after['y']<=1
            and .65<=after['scale']==before['scale']<=1.5 and .25<=after['opacity']==before['opacity']<=1,'Real native HUD drag may change only local position and explicit display enable')
    require(re.fullmatch('[a-f0-9]{64}',edit['saved_sha256']) is not None and result['hud_reopened_layout']==after
            and result['hud_reopened_sha256']==edit['saved_sha256'],'Exact original local display file must survive real save/reopen')
    first,last=result['hud_native_custody_before'],result['hud_native_custody_after']
    for key in ('owner','body','mana','maximum','sources','level','job','points','revision','quantity','blasterType','automaticDodge'):
        require(first[key]==last[key],'Local display changed native custody: '+key)
    verify_settings_native_format(result,first,last)
    idle,reopened=result['hud_idle_original_packet'],result['hud_reopened_original_packet']
    require(result['hud_idle_auto_hidden'] is True and idle['owner']==reopened['owner']==owner
            and idle['session']==result['first_nonce'] and reopened['session']==result['reopened_nonce']!=idle['session']
            and result['idle_activity'] is False,'HUD must really auto-hide at idle and accept only the actual new native owner epoch')
    frame=result['captures']['hud-combat'];draw=frame['actual_hud_draw'];points=3 if result['visual_variant']=='titan' else 1
    require(frame['native_screen']=='none' and draw['owner']==owner and draw['session']==result['first_nonce']
            and draw['blasters']==points and draw['activity'] is True and draw['autoHide'] is True
            and draw['scale']==after['scale'] and draw['opacity']==after['opacity'],'Actual unobstructed paid combat HUD must draw this same original owner and settings')
    require(all(type(draw[k]) is int for k in ('nativeTick','x','y','width','height','blasters','blasterLimit','bones','boneLimit'))
            and draw['nativeTick']>=0 and draw['blasterLimit']>=points and 0<=draw['bones']<=draw['boneLimit']<=384
            and 0<=draw['x']<draw['x']+draw['width']<=640 and 0<=draw['y']<draw['y']+draw['height']<=360,
            'Actual HUD must fit GUI2 with original earned capacities')
    require(frame['actual_paid_source']==result['captures']['gaster-firing']['actual_source_uuid']
            and len(frame['actual_original_frame']['nodes'])==1 and frame['actual_original_frame']['nodes'][0]['kind']==('TITAN' if points==3 else 'STANDARD'),
            'The combat display must accompany the same original paid Standard/Titan source')
    editor=result['captures']['hud-editor'];require(editor['actual_local_layout']==after and editor['saved_sha256']==edit['saved_sha256'],'Actual original HUD editor image must match the saved native-input layout')
    return True

def verify(directory,source,marker):
    result=native.read_json(directory/'sans-ranged-client-evidence/result.json')
    require(result['status']=='passed' and result['source']==source and result['owner']==marker['owner'],'Original exact-source client must actually pass')
    require(result['input']==marker and result['gui_scale']==2 and result['framebuffer']==[1280,720] and result['scaled']==[640,360],'Original input and GUI2 profile changed')
    verify_dodge_setting(result)
    verify_hud(result,marker['owner'])
    verify_native_save_boundary(result)
    require(result['first_nonce']!=result['reopened_nonce'],'Actual READY nonce must change after normal disconnect/reopen')
    require(result['input_release_client_tick']-result['input_press_client_tick']>=2,'Physical key must span actual client polls')
    require(result.get('input_press_native_screen')=='none','Actual native gameplay must be unobstructed before physical casting; menus cannot be bypassed')
    require(result.get('actual_glfw_primary_press_observed') is True and result.get('actual_native_primary_intent_observed') is True,'Real GLFW polling and original production arbiter must observe the physical primary key')
    layout=native.read_json(directory/'x11-function-key-layout.json')
    require(layout['source']==source and layout['status']=='configured_only' and layout['visual_variant']==marker['visual_variant'],'Original disposable native X layout receipt must match its exact visual variant')
    import prepare_sans_x11_keys as xkeys
    require(layout['verified']==xkeys.verify(layout['after']),'Original native F13-F24 mapping must verify from the retained actual X server table')
    before,after,saved,reopened=(result[key] for key in ('before_settings','after_settings','actual_native_before_save','reopened'))
    require(before['owner']==after['owner']==saved['owner']==reopened['owner']==marker['owner'] and before['body']==after['body']==saved['body']!=reopened['body'],'Actual original native owner/body epochs required')
    require(after['revision']==before['revision']+1==saved['revision']==reopened['revision'] and after['quantity']==saved['quantity']==reopened['quantity']==1,'Saved real quantity/revision must survive native reopen')
    require(before['mana']==before['maximum']==after['mana']==after['maximum'] and before['sources']==after['sources']==0,'Native settings edit cannot grant mana or sources')
    verify_settings_native_format(result,before,after)
    for field in ('level','job','points','blasterType'):
        require(before[field]==after[field],'Settings edit changed original progression: '+field)
    for field in ('level','job','points','learned','blasterType'):
        require(saved[field]==reopened[field],'Native save/reopen changed its actual post-combat state: '+field)
    require(saved['job']==after['job'] and set(filter(None,after['learned'].replace('.',',').split(','))).issubset(set(filter(None,saved['learned'].replace('.',',').split(',')))),
            'Paid controlled visual casting cannot erase original skills or claim a Job')
    receipts=result['receipts'];require(len(receipts)==1,'One actual physical cast must create exactly one native entry receipt')
    receipt=receipts[0]
    require(receipt['source_ability']=='gaster_blaster' and receipt['actor']==marker['owner'] and receipt['paid']>0
            and receipt['bank_before']-receipt['bank_after']==receipt['paid'],'Actual original player-mana debit/receipt required')
    verify_capture_io(result)
    captures=result['captures'];require(set(captures)==CAPTURES,'Every original GUI/charge/fire/reopen capture is mandatory')
    for name,row in captures.items():
        require(row['file']==name+'.png' and row['source']==source and row['width']==1280 and row['height']==720 and row['render_frame']>0,'Original capture metadata differs')
        require(png(directory/'sans-ranged-client-evidence'/row['file'])==row['sha256'],'Original screenshot digest differs')
    charge,fire=(captures[name] for name in ('gaster-charging','gaster-firing'))
    require(charge['actual_source_uuid']==fire['actual_source_uuid'] and charge['actual_visual_owner']==fire['actual_visual_owner']==marker['owner']
            and charge['actual_phase']=='CHARGING' and fire['actual_phase']=='FIRING' and charge['render_frame']<fire['render_frame']
            and charge['camera']==fire['camera']=='THIRD_PERSON_BACK','Same paid original source must actually render both phases')
    verify_target_window(result)
    verify_gaster_frames(result,marker)
    aerial=verify_aerial(result,marker['owner'])
    return {'status':'passed','source':source,'owner':marker['owner'],'actual_client_body_epochs':2,'captures':len(captures),'native_receipts':2,'aerial':aerial,
            'scope':result['scope'],'manual_image_review_required':True}

def verify_earned_hits(result,marker):
    hits=result['client_mastery_hits']
    require([h['tier'] for h in hits]==['BEGINNER','BEGINNER','INTERMEDIATE'],
            'Only the fourth actual hit may earn Intermediate')
    for key,prior in [('target',marker['victim']),('event',result['receipts'][0]['event'])]:
        values=[prior]+[h[key] for h in hits]
        require(len(set(values))==4 and all(str(uuid.UUID(v))==v for v in values),'Repeated or invalid '+key)
    for h in hits:
        require(type(h['age']) is int and 3<h['age']<100 and type(h['paid']) is int and h['paid']>0
                and type(h['loss']) in (float,int) and math.isfinite(h['loss']) and h['loss']>0,
                'Unpaid or ineffective hit')
    require(hits[-1]['event']==result['second_encounter_receipt']
            and all(hits[-1][k]==result['second_encounter'][k] for k in ('loss','paid','tier')),
            'Final receipt mismatch')

def verify_target_window(result):
    first=result.get('target_ready_frame')
    require(type(first) is int and first>=0,'Original tracked target frame required')
    windows=[]
    for label in ('target_frames_before_arm','precast_frames_at_keydown'):
        rows=result.get(label)
        require(type(rows) is list and len(rows)==8,'Eight actual frames with the original target')
        for i,row in enumerate(rows):
            require(type(row) is dict and all(type(row.get(k)) is int for k in
                    ('clientTick','renderFrame','preToPostNanos','postToPostNanos'))
                    and 0<row['preToPostNanos']<=100_000_000 and 0<row['postToPostNanos']<=120_000_000
                    and row['renderFrame']>first and row['clientTick']>=0 and
                    (i==0 or row['renderFrame']==rows[i-1]['renderFrame']+1
                     and row['clientTick']>=rows[i-1]['clientTick']),'Original target frame continuity and duration')
        require(sum(row['postToPostNanos'] for row in rows)<=8*80_000_000,'Original frame interval')
        windows.append(rows[-1]['renderFrame'])
    elapsed=result.get('visual_at_keydown',{}).get('server_ticks_since_armed')
    require(windows[0]<=windows[1] and type(elapsed) is int and 0<=elapsed<200,
            'Single unextended receipt observer through keydown')


def verify_gaster_frames(result,marker):
    """Actual frame/payment schema only; every original image still needs inspection."""
    variant=marker.get('visual_variant','standard');require(variant in ('standard','titan','association'),'Unknown actual visual variant')
    kind,chargeTicks,width=('TITAN',24,4) if variant=='titan' else ('STANDARD',8,1)
    require(result.get('visual_variant')==variant,'Client must execute its original declared visual profile')
    if variant=='association':
        token=marker['association_receipt']
        require(str(uuid.UUID(token))==token and result['association_before']==token==result['association_reopened'],
                'Original native Association receipt is required on both integrated bodies')
        verify_earned_hits(result,marker)
        evidence=result['second_encounter']
        require(result['association_mastery']==token and evidence['paid']>0 and evidence['loss']>0
                and evidence['before']==1 and evidence['after']==2 and evidence['tier']=='INTERMEDIATE'
                and str(uuid.UUID(result['second_encounter_receipt']))==result['second_encounter_receipt']
                and result['second_encounter_receipt']!=result['receipts'][0]['event'],
                'Distinct paid second encounter must advance this same original owner to Intermediate')
    if variant=='titan':
        require(marker['native_development']=='advanced' and len(result['receipts'])==1
                and type(marker['original_native_titan_entry_price']) is int and marker['original_native_titan_entry_price']>0
                and result['receipts'][0]['paid']==marker['original_native_titan_entry_price'],
                'The original native paid Titan price cannot be replaced by a Standard debit')
        edit=result['titan_type_edit'];before,after=edit['actual_before'],edit['actual_after']
        require(type(edit['actual_native_ui_clicks']) is int and 0<=edit['actual_native_ui_clicks']<=3 and after['revision']==before['revision']+edit['actual_native_ui_clicks'],
                'Every native Titan type edit must receive its real original revision')
        for field in ('owner','body','mana','maximum','sources','level','job','points','quantity','automaticDodge'):
            require(before[field]==after[field],'Native Titan type setting changed custody: '+field)
        verify_settings_native_format(result,before,after)
        require(edit['actual_native_type']=='TITAN' and after['blasterType']=='TITAN','Actual acknowledged native Titan selection required')
    for name,phase in (('gaster-charging','CHARGING'),('gaster-firing','FIRING')):
        row=result['captures'][name]
        require(row.get('native_screen')=='none' and row.get('original_render_admitted') is True,'Native rendered frame must be admitted and unobstructed by another menu')
        nodes=row['actual_frame']['nodes'];require(len(nodes)==1 and nodes[0]['kind']==kind and nodes[0]['phase']==phase
                and nodes[0]['charge']==chargeTicks,'Exact original paid type and complete native charge required')
        require(type(row['actual_beam_width']) in (int,float) and row['actual_beam_width']==width,'Actual native visual beam width must match its original paid type')
        require(0<=nodes[0]['age']<chargeTicks if phase=='CHARGING' else nodes[0]['age']>=chargeTicks,'Actual charge cannot fire early')
    return True

def software_render_workers(cpus):
    # CI uses Mesa software rendering. On a four-core runner two workers
    # missed the short firing phase between charge and dissipation. Allow
    # a third raster thread while keeping a core free for other work.
    return max(1, min(3, cpus - 1))


def main():
    parser=argparse.ArgumentParser();parser.add_argument('--source',required=True);parser.add_argument('--variant',choices=('association',),required=True);args=parser.parse_args()
    require(os.environ.get('CI')=='true' and os.name=='posix','Dedicated Linux CI only; never launch on the user desktop')
    native.exact_source(args.source);build=ROOT/'addon/build'
    suffix='' if args.variant=='standard' else '-'+args.variant
    preflight=build/('sans-ranged-client'+suffix+'-preflight.json');require(not preflight.exists(),'Preserve the earlier client preflight')
    native.write(preflight,{'source':args.source,'status':'running','scope':'Prelaunch input verification only; no actual client proof.'})
    try:
        native.reserve(build)
        available=next(int(line.split()[1])*1024 for line in Path('/proc/meminfo').read_text().splitlines() if line.startswith('MemAvailable:'))
        require(available>=5*1024**3,'Five GiB available memory required before the isolated Gradle/client launch')
        for tool in ('Xvfb','xvfb-run','xdotool','xmodmap'):require(shutil.which(tool),'Required real-client input/display tool missing: '+tool)
        directory=build/('sans-ranged-client'+suffix+'-ci');marker=prepare.prepare(args.source,directory,args.variant);native.reserve(build)
    except BaseException as failure:
        native.write(preflight,{'source':args.source,'status':'failed','failure':str(failure),'scope':'Stopped before client launch; not rendered acceptance.'});raise
    native.write(preflight,{'source':args.source,'status':'input_verified_only','input':marker})
    # Preserve every original native input byte across the actual writable copy.
    original=build/'alpha2-association'/marker['native_run']/'closed-beginner';before=native.tree_hashes(original)
    receipt={'source':args.source,'status':'running','input':marker,'original_native_world_files':len(before)}
    native.write(directory/'launch-result.json',receipt)
    command=['xvfb-run','--auto-servernum','--server-args=-screen 0 1280x720x24 -noreset',sys.executable,str(ROOT/'tools/prepare_sans_x11_keys.py'),'--source',args.source,'--variant',args.variant,'--','./gradlew','--no-daemon','--max-workers=2',
             '-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-Palpha1Runtime=true',
             '-PsansRangedClientOwner='+marker['owner'],'-PsansRangedClientVariant='+args.variant,':runSansRangedClient']
    # Preserve the original display, FPS limit, shaders and physical inputs.
    cpus=len(os.sched_getaffinity(0)) if hasattr(os,"sched_getaffinity") else (os.cpu_count() or 1)
    workers=software_render_workers(cpus)
    env=os.environ.copy();env.update(LIBGL_ALWAYS_SOFTWARE='1',ALSOFT_DRIVERS='null',LP_NUM_THREADS=str(workers))
    receipt.update(available_cpus=cpus,software_render_threads=workers)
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
                    source_files[name]=digest
        native.verify_source_blobs(args.source,source_files)
        compiled={path.relative_to(ROOT).as_posix():native.digest(path) for path in sorted((build/'classes/java/clientTest').rglob('*.class'))}
        require(any(name.endswith('/SansRangedClientProof.class') for name in compiled),'Original dedicated client fixture was not compiled')
        receipt.update(source_files=source_files,compiled_client_files=compiled,original_native_input_preserved=True)
    except BaseException as failure:
        receipt.update(status='failed',failure=str(failure),elapsed_seconds=time.monotonic()-started)
        raise
    finally:native.write(directory/'launch-result.json',receipt)
    print(json.dumps({k:v for k,v in receipt.items() if k not in ('source_files','compiled_client_files')},indent=2))

if __name__=='__main__':main()
