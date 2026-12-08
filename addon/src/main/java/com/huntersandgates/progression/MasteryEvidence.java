package com.huntersandgates.progression;

import java.util.Objects;
import java.util.UUID;
import java.util.Set;

/** A server-observed useful outcome, never a client claim or a new XP balance. */
public record MasteryEvidence(UUID eventId,UUID encounterId,UUID targetId,String abilityId,
        Kind kind,long tick,double magnitude,boolean hostile,boolean temporary,boolean training,Set<Tactic> tactics){
    public enum Kind { HIT,CHAIN,BEAM,CONTROL,INTERCEPT,GUARD,HEAL,CLEANSE,REPAIR,TELEPORT,
        DODGE,SUMMON_ASSIST,ALLY_PROTECTION,COMBINATION,TRANSFORMATION,DOMAIN,PRECISION,TRIAL,
        INFECTION,INFECTION_SPREAD }
    public enum Tactic { UNDER_PRESSURE,MOVING_TARGET,ALLY_NEARBY,LOW_HEALTH,LONG_RANGE,COMBINATION,RECENT_DEFENSE,FORMATION,MULTIPLE_TARGETS,TRANSFORMED,OSTEOFORGE_SPEAR,OSTEOFORGE_STAFF,OSTEOFORGE_ECLIPSE,PAID_NATIVE_WEAPON,PAID_JUDGMENT_VERDICT }
    public MasteryEvidence(UUID eventId,UUID encounterId,UUID targetId,String abilityId,Kind kind,long tick,double magnitude,boolean hostile,boolean temporary,boolean training){
        this(eventId,encounterId,targetId,abilityId,kind,tick,magnitude,hostile,temporary,training,Set.of());
    }
    public MasteryEvidence{
        Objects.requireNonNull(eventId);Objects.requireNonNull(encounterId);Objects.requireNonNull(targetId);Objects.requireNonNull(kind);
        requireId(abilityId);
        Objects.requireNonNull(tactics);tactics=Set.copyOf(tactics);
        if(tick<0||!Double.isFinite(magnitude)||magnitude<=0||magnitude>1_000_000)throw new IllegalArgumentException("Invalid mastery observation");
    }
    static void requireId(String id){if(id==null||!id.matches("[a-z][a-z0-9_]{0,79}"))throw new IllegalArgumentException("Invalid mastery identifier");}
}
