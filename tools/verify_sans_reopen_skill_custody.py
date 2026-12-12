"""Join actual native save/load/formatter observations without normalizing raw skills.

The client uses pinned native TagParser to validate each complete original SNBT
against its directly captured typed tag fields. This independent host check binds
those observations, exact whole-tag bytes, owner/body clocks and custody values.
"""
import hashlib,math,uuid

NEGATIVE_CONTROLS={'same_body','foreign_owner','inherited_source','changed_skill_bytes','changed_points','changed_preferences','missing_save_load','missing_load_return','reordered_boundaries','changed_whole_load_tag','changed_loaded_capability','missing_native_tag_projection','forged_native_tag_projection','missing_old_formatter','foreign_old_formatter','formatter_changed_mana','missing_new_formatter','future_body_formatter'}
FORMATTER='net.solocraft.util.JobSkillManager.syncJobSkills'
SAVED_RAW_CONTROLS=(NEGATIVE_CONTROLS-{'missing_old_formatter','foreign_old_formatter'})|{'foreign_new_formatter','extra_formatter_sentinel'}
def require(ok,reason):
    if not ok:raise ValueError('Original raw reopen custody: '+reason)
def number(n):return type(n) in (int,float) and math.isfinite(n)
def integer(n):return number(n) and n==math.trunc(n) and abs(n)<=2**53-1
def identifier(s):return isinstance(s,str) and str(uuid.UUID(s))==s

def formatter(rows,body,source,destination,after,before):
    require(isinstance(rows,list) and len(rows)<=64,'Bounded actual native formatter observations required');selected=None
    for row in rows:
        a,b=row['before'],row['after']
        if a['body']!=body['body'] or a['observation']<=after or b['observation']>=before:continue
        if a['learned']!=source or b['learned']!=destination:continue
        require(row['originalOwner']==FORMATTER and a['owner']==body['owner'] and a['world']==body['world'] and a['observation']<b['observation']
                and integer(a['playerTick']) and a['playerTick']%40==0 and not destination.startswith('.') and source=='.'+destination,'Only exact naturally scheduled native formatter may remove its sentinel')
        require({k:v for k,v in a.items() if k not in ('learned','observation')}=={k:v for k,v in b.items() if k not in ('learned','observation')},'Native formatter cannot change any other observed custody')
        require(all(a[k]==body[k] for k in ('level','job','points')),'Actual original formatter progression required')
        if selected is None or b['observation']>selected['after']['observation']:selected=row
    require(selected is not None,'Actual original matching formatter pair required');return selected

def boundary(row,body,tag,kind,listed):
    require(row['boundary']==kind and row['owner']==body['owner'] and row['body']==body['body'] and row['world']==body['world']
            and row['actual_current_player_list_body'] is listed,'Actual original boundary owner/body/world required')
    stack=row['original_stack'];require(isinstance(stack,list) and 1<=len(stack)<=16,'Actual bounded native stack required')
    entity='net.minecraft.world.entity.Entity.'+('saveWithoutId(' if kind=='save_return' else 'load(')
    player='net.minecraft.server.players.PlayerList.' if kind=='save_return' else 'net.minecraft.server.players.PlayerList.load('
    require(any(entity in s for s in stack) and any(player in s for s in stack),'Original Entity/PlayerList native boundary owners required')
    require(row['original_tag_fields']==tag and identifier(tag['owner']) and tag['owner']==body['owner'] and set(tag)=={'owner','learned','Level','JOB','SkillPoints','MP'}
            and isinstance(tag['learned'],str) and all(number(tag[k]) for k in ('Level','JOB','SkillPoints','MP')) and tag['MP']>=0,'Exact directly captured typed original tag projection required')
    snbt=row['original_native_tag_snbt'];require(isinstance(snbt,str) and 0<len(snbt)<=1024**2 and integer(row['actual_tag_bytes']) and 0<row['actual_tag_bytes']<=1024**2,'Complete bounded original native SNBT and original size required')
    if kind!='load_head':
        require(row['original_native_state_available'] is True and row['actual_raw_learned']==tag['learned']
                and all(row[a]==tag[b] for a,b in (('actual_level','Level'),('actual_job','JOB'),('actual_points','SkillPoints'))),'Actual native save/load-return capability must equal its original native tag')

def verify(result,old,current):
    if old['learned']==current['learned']:return True
    source,destination=old['learned'],current['learned'];require(isinstance(source,str) and isinstance(destination,str) and not destination.startswith('.') and source=='.'+destination,'No generic normalization, replacement or reordering allowed')
    require(identifier(old['owner']) and current['owner']==old['owner'] and current['body']!=old['body'] and current['world']==old['world']
            and old['sources']==1 and identifier(old['paidSource']) and current['sources']==0 and current.get('paidSource') is None,'Distinct actual original logout/clean reopened bodies required')
    require(all(old[k]==current[k] for k in ('level','job','points','revision','utility','preferenceStatus')) and old['preferenceStatus']=='HEALTHY','Original progression and available preferences required')
    require(result['reopened_original_logout_baseline']==old and result['reopened_actual_assertion_snapshot']==current,'Immutable original logout and actual current assertion snapshots required')
    require(result['reopened_original_paid_support'] is False,'Actual original reopened paid-support predicate must refuse')
    witness=result['reopened_original_raw_custody'];require(witness['mode'] in ('original_saved_load_tag_and_owned_formatter','original_saved_raw_then_owned_formatter'),'Native whole-tag formatter witness required')
    rows=result['original_native_save_load_boundaries'];require(isinstance(rows,list) and 3<=len(rows)<=32,'Bounded actual original save/load observations required')
    previous=-1
    for r in rows:
        require(integer(r['observation']) and r['observation']>previous,'Reordered/replayed native boundaries refused');previous=r['observation']
    heads=[r for r in rows if r['body']==current['body'] and r['boundary']=='load_head'];returns=[r for r in rows if r['body']==current['body'] and r['boundary']=='load_return']
    require(len(heads)==len(returns)==1,'Unique actual new-body native load pair required');head,loaded=heads[0],returns[0]
    require(head['observation']<loaded['observation']<current['observation'] and head['native_tick']==loaded['native_tick'] and head['player_tick']==loaded['player_tick']==0,'Same original new-body/native load clock required')
    saves=[r for r in rows if r['body']==old['body'] and r['boundary']=='save_return' and old['observation']<r['observation']<head['observation']]
    require(saves,'Actual old-body final native save after original baseline required');saved=saves[-1]
    require(saved['native_tick']>=old['nativeTick'] and saved['player_tick']>=old['playerTick'],'Old-body final save cannot precede original logout')
    tag=witness['original_tag'];boundary(saved,old,tag,'save_return',True);boundary(head,current,tag,'load_head',False);boundary(loaded,current,tag,'load_return',False)
    require(saved['original_native_tag_snbt']==head['original_native_tag_snbt']==loaded['original_native_tag_snbt']
            and hashlib.sha256(saved['original_native_tag_snbt'].encode('utf8')).hexdigest()==witness['original_snbt_sha256'],'EXACT complete original saved tag bytes must reach both real native load boundaries')
    require(tag['learned'] in (source,destination) and all(old[a]==tag[b] for a,b in (('level','Level'),('job','JOB'),('points','SkillPoints'))),'Original saved/load raw/progression must exactly equal the original logout or actual pre-save formatter bytes')
    formatted_before_save=tag['learned']==destination
    require(witness['mode']==('original_saved_load_tag_and_owned_formatter' if formatted_before_save else 'original_saved_raw_then_owned_formatter'),'Witness mode must follow the exact actual saved raw bytes')
    required_controls=NEGATIVE_CONTROLS if formatted_before_save else SAVED_RAW_CONTROLS
    controls=result['reopened_original_raw_negative_controls'];require(isinstance(controls,list) and len(controls)==len(required_controls) and set(controls)==required_controls,'All applicable original native diagnostic-copy negative controls required')
    first=formatter(result['native_serializations'],old,source,destination,old['observation'],saved['observation']) if formatted_before_save else None
    last=formatter(result['reopened_native_serializations'],current,source,destination,loaded['observation'],current['observation'])
    require((first is None or first['after']['nativeTick']<=saved['native_tick'] and first['after']['playerTick']<=saved['player_tick'])
            and last['after']['nativeTick']<=current['nativeTick'] and last['after']['playerTick']<=current['playerTick'],'No future original body formatter clock allowed')
    expected=(('saved_observation',saved['observation']),('load_head_observation',head['observation']),('load_return_observation',loaded['observation']),('old_formatter_after',first['after']['observation'] if first else -1),('new_formatter_after',last['after']['observation']))
    require(all(witness[k]==v for k,v in expected),'Native witness must select the independently joined actual original observations')
    return True
