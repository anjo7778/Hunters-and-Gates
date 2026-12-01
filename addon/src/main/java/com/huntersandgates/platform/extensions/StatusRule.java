package com.huntersandgates.platform.extensions;

import java.util.*;
import java.util.regex.Pattern;

/** Pure reviewed capability data. No registry, entity, resource or progression owner. */
public record StatusRule(String effectId,Relation relation,int maxAmplifier,int maxDurationTicks) {
    public enum Relation { SELF,ALLY_OR_SELF,HOSTILE }
    public enum Target { SELF,ALLY,HOSTILE,OTHER }
    private static final Pattern EFFECT=Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");
    public StatusRule {
        if(effectId==null||effectId.length()>256||!EFFECT.matcher(effectId).matches()||relation==null
                ||maxAmplifier<0||maxAmplifier>4||maxDurationTicks<1||maxDurationTicks>1200)
            throw new IllegalArgumentException("Invalid reviewed owned status rule");
    }
    public boolean permits(String effect,Target target,int amplifier,int durationTicks){
        return effectId.equals(effect)&&target!=null&&amplifier>=0&&amplifier<=maxAmplifier
                &&durationTicks>=1&&durationTicks<=maxDurationTicks&&switch(relation){
                    case SELF->target==Target.SELF;
                    case ALLY_OR_SELF->target==Target.SELF||target==Target.ALLY;
                    case HOSTILE->target==Target.HOSTILE;
                };
    }
    public static Set<StatusRule> reviewed(Collection<StatusRule> rules,int handlerDurationTicks){
        if(rules==null||rules.size()>8||handlerDurationTicks<1||handlerDurationTicks>1200)
            throw new IllegalArgumentException("Invalid reviewed owned status capabilities");
        var ids=new HashSet<String>();
        for(var rule:rules)if(rule==null||rule.maxDurationTicks()>handlerDurationTicks||!ids.add(rule.effectId()))
            throw new IllegalArgumentException("Duplicate or excessive owned status capability");
        return Set.copyOf(rules);
    }
}
