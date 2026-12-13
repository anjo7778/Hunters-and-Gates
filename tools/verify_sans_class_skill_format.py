"""Strict observed ORIGINAL class formatter. Data parser only; no state writes."""
CLASS_OWNERS={
    'net.solocraft.util.MageSpellProgression.removeInvalidMageSkills',
    'net.solocraft.procedures.ClassProgressionHelper.reconcileAliases',
    'net.solocraft.procedures.ClassProgressionHelper.reconcileRankEntitlements',
}
def require(value,reason):
    if not value:raise ValueError(reason)

def verify_restoration(transactions,prior,after,tick_field):
    require(tick_field in ('tick','playerTick'),'Original declared snapshot shape required')
    require(isinstance(transactions,list) and len(transactions)<=64,'Bounded actual original changed class calls required')
    observed=False;previous=-1;previous_tick=-1
    for tx in transactions:
        require(tx['originalOwner'] in CLASS_OWNERS,'Only pinned original class reconciliation may supply this restoration')
        a,b=tx['before'],tx['after']
        require(type(a[tick_field]) is int and a[tick_field]>=0 and a[tick_field]==b[tick_field],'Original class callback must be inside one actual player tick')
        for sample in (prior,after,a,b):require(type(sample['observation']) is int and 0<sample['observation']<2**63,'Original diagnostic sample order required; not a replacement native clock')
        require(prior['observation']<=after['observation'] and a['observation']<b['observation'] and previous<b['observation'],'Original ordered HEAD/RETURN observations required')
        require(b[tick_field]>=previous_tick,'Original class observations cannot reverse the actual player clock')
        previous=b['observation'];previous_tick=b[tick_field]
        fields=('owner','body','mana','maximum','sources','level','job','points','revision')
        fields+=('quantity','blasterType','automaticDodge') if tick_field=='tick' else ('nativeTick','world','utility','gravity','noGravity','noPhysics','flying','mayFly','invulnerable','passenger','health')
        for key in fields:require(a[key]==b[key],'Native class callback changed custody: '+key)
        for key in ('owner','body','level','job','points'):require(a[key]==prior[key],'Original class callback changed actor/progression: '+key)
        restored=not a['learned'].startswith('.') and b['learned']=='.'+a['learned']
        require(a['learned']==b['learned'] or restored,'Class callback may restore only one leading sentinel; never grant/remove/reorder skills')
        observed|=restored and prior[tick_field]<=a[tick_field]<=b[tick_field]<=after[tick_field] and prior['observation']<a['observation'] and b['observation']<=after['observation'] and a['learned']==prior['learned'] and b['learned']==after['learned']
    return observed
