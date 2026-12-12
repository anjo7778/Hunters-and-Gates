"""Read actual native raw boundaries. Never normalize or write learned skills."""
import math

def require(value,reason):
    if not value:raise ValueError(reason)

def verify_raw_processes(rows):
    require(isinstance(rows,list) and len(rows)==3,'Three original melee processes required')
    saved_raw=None
    for stage,row in zip(('seed','adopted','reopened'),rows):
        require(row['stage']==stage,'Original native process order required')
        join=row['melee_original_join_serialization'];first=row['melee_native_before_join']
        owner=row['owner'];identity=first['body'];world=first['world']
        def sample(s):
            require(s['owner']==owner and s['body']==identity and s['world']==world,'Same original native skill body/world/owner required')
            require(s['level']==10 and s['job']==0 and s['points']==7,'Melee formatting cannot grant progression')
            require(all(type(s[k]) is int for k in ('body','nativeTick','playerTick','sources','revision')) and all(s[k]>=0 for k in ('nativeTick','playerTick','sources')),'Actual original bounded native snapshot required')
            require(all(type(s[k]) in (int,float) and math.isfinite(s[k]) for k in ('mana','maximum')) and 0<=s['mana']<=s['maximum'] and s['maximum']>0,'Actual original finite bank required')
            require(isinstance(s['learned'],str) and 0<len(s['learned'])<65536,'Exact bounded raw learned string required')
        sample(first)
        require(join['originalOwner']=='net.minecraft.server.players.PlayerList.placeNewPlayer' and join['before']==first,'Actual original load/join boundary required')
        a,b=join['before'],join['after'];sample(b)
        require(all(a[k]==b[k] for k in ('owner','body','world','nativeTick','playerTick','level','job','points')),'Original join changed identity/progression/clock')
        require(a['learned']==b['learned'] or not a['learned'].startswith('.') and b['learned']=='.'+a['learned'],'Actual native join may restore only one original sentinel')
        if saved_raw is not None:require(first['learned']==saved_raw,'Next actual process must load EXACT raw bytes saved by its predecessor')
        require(row['learned']==(b['learned'] if stage=='seed' else first['learned']),'Keep the original baseline, never substitute later native skills')
        before=row['melee_native_before_save'];after=row['melee_native_after_save_and_close'];sample(before);sample(after)
        require(b['nativeTick']<=before['nativeTick']<=after['nativeTick'] and b['playerTick']<=before['playerTick']<=after['playerTick'],'Original actual save cannot precede load/join')
        require(before['learned']==after['learned'],'Exact raw native skill bytes must survive actual save/close')
        transactions=row['melee_original_skill_serializations'];require(isinstance(transactions,list) and len(transactions)<=64,'Bounded original native formatter observations required')
        previous=None;removed=False
        for tx in transactions:
            require(tx['originalOwner']=='net.solocraft.util.JobSkillManager.syncJobSkills','Only pinned original native calls may explain sentinel removal')
            x,y=tx['before'],tx['after'];sample(x);sample(y)
            require(all(x[k]==y[k] for k in ('owner','body','world','nativeTick','playerTick','level','job','points','mana','maximum','sources','revision')),'Original formatter changed custody')
            require(b['nativeTick']<=x['nativeTick']<=before['nativeTick'] and b['playerTick']<x['playerTick']<=before['playerTick'] and x['playerTick']%40==0,'Original periodic formatter clock required')
            require(previous is None or x['nativeTick']>previous,'No repeated original formatter native clock')
            previous=x['nativeTick']
            removal=not y['learned'].startswith('.') and x['learned']=='.'+y['learned']
            require(x['learned']==y['learned'] or removal,'Original formatter may remove only its one leading sentinel')
            removed|=removal and x['learned']==b['learned'] and y['learned']==before['learned']
        require(before['learned']==b['learned'] or removed,'Changed final raw bytes require an actual matching original same-body formatter call')
        saved_raw=after['learned']
    return True
