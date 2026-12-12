package com.huntersandgates.monarch;

import java.util.*;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import static com.huntersandgates.monarch.MonarchTechniques.*;

/** Versioned personal lessons adapted from the reviewed PR318 solo choreography.
 * Native resources, cooldowns, damage and AI are unchanged. This is no grant API. */
public final class MonarchAuthorityRules {
    public static final int BASELINE=1, MAX_TICKS=18_000, MAX_IDLE=2_400;
    public static final Set<String> IDENTITIES=Set.of("destruction","frost","evolution","plague","iron_body","creation","void");
    public enum Mechanic { HIT, BEAM, DOMAIN, GUARD, CONTROL, SUMMON_ASSIST, TRANSFORMATION, REPAIR, TELEPORT, INFECTION, INFECTION_SPREAD }
    public record Goal(String id,String ability,Mechanic mechanic,double minimum,int targetReference,boolean sameTarget,
                       int castReference,boolean sameCast,int maximumGap) {
        public Goal {
            if(id==null||!id.matches("[a-z][a-z0-9_]{0,63}")||ability==null||!ability.matches("[a-z][a-z0-9_]{0,79}")
                    ||mechanic==null||!Double.isFinite(minimum)||minimum<=0||targetReference < -1||castReference < -1
                    ||maximumGap<1||maximumGap>MAX_IDLE)throw new IllegalArgumentException("Invalid authored Monarch lesson");
        }
        Goal target(int previous,boolean same){return new Goal(id,ability,mechanic,minimum,previous,same,castReference,sameCast,maximumGap);}
        Goal cast(int previous,boolean same){return new Goal(id,ability,mechanic,minimum,targetReference,sameTarget,previous,same,maximumGap);}
        Goal within(int ticks){return new Goal(id,ability,mechanic,minimum,targetReference,sameTarget,castReference,sameCast,ticks);}
        Goal amount(double value){return new Goal(id,ability,mechanic,value,targetReference,sameTarget,castReference,sameCast,maximumGap);}
    }
    private static Goal g(String name,String ability,Mechanic kind){return new Goal(name,ability,kind,1,-1,false,-1,false,600);}
    private MonarchAuthorityRules(){}
    /** Pure timing facts from the session's private original damage/death maps.
     * These values cannot supply a native witness or publish an award. */
    record DeathTick(UUID original,Object body,Object trackedBody,Object deathBody,Object hitTarget,
                     Object damageSource,Object deathSource,
                     com.huntersandgates.policy.MonarchAuthorityJourney.Paid hit,
                     com.huntersandgates.policy.MonarchAuthorityJourney.Paid fatal,
                     long at,int nativeTick,int damageTick,boolean lethal,boolean canceled,boolean alive,boolean removed) {}
    static boolean sameFatalOutcome(com.huntersandgates.policy.MonarchAuthorityJourney.Paid hit,
                                    com.huntersandgates.policy.MonarchAuthorityJourney.Paid fatal){
        return hit!=null&&fatal!=null&&!hit.fatal()&&fatal.fatal()&&hit.mana()>0
                &&hit.event().equals(fatal.event())&&hit.target().equals(fatal.target())&&hit.cast().equals(fatal.cast())
                &&hit.ability().equals(fatal.ability())&&hit.mechanic()==fatal.mechanic()
                &&hit.magnitude()==fatal.magnitude()&&hit.mana()==fatal.mana()&&hit.at()==fatal.at();
    }
    static boolean waitingForDeathTick(DeathTick death,long now,int nativeTick,long armedAt){
        // The required next tick must still fit inside the original encounter bound.
        return death!=null&&armedAt>=0&&now>=armedAt&&now-armedAt<MAX_TICKS
                &&nativeTick>=0&&death.at()==now&&death.nativeTick()==nativeTick&&death.damageTick()==nativeTick
                &&death.original()!=null&&death.body()!=null&&death.body()==death.trackedBody()
                &&death.body()==death.deathBody()&&death.body()==death.hitTarget()
                &&death.damageSource()!=null&&death.damageSource()==death.deathSource()
                &&death.lethal()&&!death.canceled()&&!death.alive()&&!death.removed()
                &&sameFatalOutcome(death.hit(),death.fatal())&&death.hit().target().equals(death.original())
                &&death.hit().at()==death.at();
    }
    public static List<Goal> goals(String monarch,Kind stage){
        if(!IDENTITIES.contains(monarch)||stage==null||stage==Kind.ATTUNEMENT)return List.of();
        boolean partial=stage==Kind.PARTIAL||stage==Kind.DISCOVERY;
        var base=switch(monarch){
            case "destruction"->partial?List.of(g("ruin_front",DESTRUCTION_BREATH,Mechanic.BEAM),
                    g("ruin_sweep",DESTRUCTION_BREATH,Mechanic.BEAM).target(0,false).cast(0,true).within(60),
                    g("dragon_advance",DESTRUCTION_MANIFESTATION,Mechanic.TRANSFORMATION))
                :List.of(g("legion_marks",DESTRUCTION_MANIFESTATION,Mechanic.SUMMON_ASSIST),
                    g("ruin_follows",DESTRUCTION_BREATH,Mechanic.BEAM),
                    g("ruin_flank",DESTRUCTION_BREATH,Mechanic.BEAM).target(1,false).cast(1,true).within(60),
                    g("dragon_heart_strikes",DESTRUCTION_MANIFESTATION,Mechanic.TRANSFORMATION).cast(0,true));
            case "frost"->partial?List.of(g("winter_holds",FROST_DOMAIN,Mechanic.DOMAIN),
                    g("guardian_reaches",FROST_MANIFESTATION,Mechanic.SUMMON_ASSIST))
                :List.of(g("winter_front",FROST_DOMAIN,Mechanic.DOMAIN),
                    g("winter_second_front",FROST_DOMAIN,Mechanic.DOMAIN).target(0,false).cast(0,true).within(200),
                    g("guardian_advances",FROST_MANIFESTATION,Mechanic.SUMMON_ASSIST),
                    g("winter_mantle_strikes",FROST_MANIFESTATION,Mechanic.TRANSFORMATION).cast(2,true));
            case "evolution"->partial?List.of(g("carapace_reads","adaptation_1",Mechanic.GUARD),
                    g("predator_answers",EVOLUTION_MANIFESTATION,Mechanic.TRANSFORMATION).within(600))
                :List.of(g("carapace_reads_alone","adaptation_1",Mechanic.GUARD),
                    g("predator_leads",EVOLUTION_MANIFESTATION,Mechanic.TRANSFORMATION),
                    g("pack_follows",EVOLUTION_PACK,Mechanic.SUMMON_ASSIST),
                    g("pack_changes_front",EVOLUTION_PACK,Mechanic.SUMMON_ASSIST).target(2,false).cast(2,true));
            case "plague"->partial?List.of(g("colony_takes_hold",PLAGUE_DOMAIN,Mechanic.INFECTION),
                    g("brood_converges",PLAGUE_BROOD,Mechanic.SUMMON_ASSIST).target(0,true))
                :List.of(g("colony_origin",PLAGUE_DOMAIN,Mechanic.INFECTION),
                    g("colony_spreads",PLAGUE_DOMAIN,Mechanic.INFECTION_SPREAD).target(0,false).cast(0,true),
                    g("brood_reinforces",PLAGUE_BROOD,Mechanic.SUMMON_ASSIST),
                    g("living_colony_strikes",PLAGUE_MANIFESTATION,Mechanic.TRANSFORMATION));
            case "iron_body"->partial?List.of(g("rebuke_absorbs",IRON_REBUKE,Mechanic.GUARD),
                    g("iron_answers_alone",IRON_MANIFESTATION,Mechanic.TRANSFORMATION))
                :List.of(g("rampart_endures_alone",IRON_REBUKE,Mechanic.GUARD),
                    g("tempered_counter",IRON_REBUKE,Mechanic.CONTROL).target(0,true).cast(0,true).within(80),
                    g("iron_advance",IRON_MANIFESTATION,Mechanic.TRANSFORMATION));
            case "creation"->partial?List.of(g("construct_engages",CREATION_CONSTRUCT,Mechanic.SUMMON_ASSIST),
                    g("workshop_restores",CREATION_WORKSHOP,Mechanic.REPAIR).amount(2))
                :List.of(g("construct_engages_alone",CREATION_CONSTRUCT,Mechanic.SUMMON_ASSIST),
                    g("own_equipment_restored",CREATION_WORKSHOP,Mechanic.REPAIR).amount(2),
                    g("maker_answers",CREATION_MANIFESTATION,Mechanic.TRANSFORMATION),
                    g("construct_rebuilt",CREATION_CONSTRUCT,Mechanic.SUMMON_ASSIST).cast(0,false));
            case "void"->partial?List.of(g("spatial_evasion","dimensional_manipulation_2",Mechanic.TELEPORT).amount(4),
                    g("boundary_contains",VOID_DOMAIN,Mechanic.DOMAIN).target(0,true))
                :List.of(g("first_spatial_evasion","dimensional_manipulation_2",Mechanic.TELEPORT).amount(4),
                    g("first_boundary",VOID_DOMAIN,Mechanic.DOMAIN).target(0,true),
                    g("second_spatial_evasion","dimensional_manipulation_2",Mechanic.TELEPORT).amount(4).target(0,false).cast(0,false).within(1200),
                    g("second_boundary",VOID_DOMAIN,Mechanic.DOMAIN).target(2,true).cast(1,false));
            default->List.<Goal>of();
        };
        if(stage!=Kind.DIVINE)return base;
        // A distinct post-Complete native challenge: retain the full personal
        // combination, then rebuild its first source for another useful outcome.
        // Native source lifetimes and cooldowns still run; no copied old cast qualifies.
        var result=new ArrayList<>(base);var first=base.getFirst();
        result.add(new Goal("sovereign_source_renewed",first.ability(),first.mechanic(),first.minimum(),
                -1,false,0,false,MAX_IDLE));return List.copyOf(result);
    }
    /** Matches only the next authored lesson. A readout never authorizes a live award. */
    public static boolean accepts(String monarch,Kind kind,List<com.huntersandgates.policy.MonarchAuthorityJourney.Paid> prior,
            com.huntersandgates.policy.MonarchAuthorityJourney.Paid observed,long armedAt){
        var goals=goals(monarch,kind);if(prior==null||observed==null||armedAt<0||prior.size()>=goals.size())return false;
        var goal=goals.get(prior.size());long previous=prior.isEmpty()?armedAt:prior.getLast().at();
        return goal.ability().equals(observed.ability())&&goal.mechanic()==observed.mechanic()&&observed.magnitude()>=goal.minimum()
                &&observed.at()>=previous&&observed.at()-previous<=goal.maximumGap()&&prior.stream().noneMatch(p->p.event().equals(observed.event()))
                &&(goal.targetReference()<0||prior.get(goal.targetReference()).target().equals(observed.target())==goal.sameTarget())
                &&(goal.castReference()<0||prior.get(goal.castReference()).cast().equals(observed.cast())==goal.sameCast());
    }
    public static int nativeLevel(Kind stage){return switch(stage){case PARTIAL->75;case COMPLETE->100;case DIVINE->150;default->0;};}
    public static int opponents(Kind stage){return switch(stage){case PARTIAL->3;case COMPLETE->5;case DIVINE->6;default->0;};}
    public static boolean combat(Kind stage){return stage==Kind.PARTIAL||stage==Kind.COMPLETE||stage==Kind.DIVINE;}
}
