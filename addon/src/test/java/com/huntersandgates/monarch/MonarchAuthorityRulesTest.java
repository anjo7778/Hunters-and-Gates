package com.huntersandgates.monarch;

import com.huntersandgates.policy.MonarchAuthorityJourney;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import com.huntersandgates.policy.MonarchAuthorityJourney.Paid;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.monarch.MonarchAuthorityRules.Mechanic.*;
import static com.huntersandgates.monarch.MonarchTechniques.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pure authored-lesson tests. The example observations describe rule inputs;
 * they are never native outcome witnesses or a way to earn live Authority. */
final class MonarchAuthorityRulesTest {
    private static final long ARMED=1_000;
    private static final List<String> IDENTITIES=List.of("destruction","frost","evolution","plague","iron_body","creation","void");

    @Test void eachIdentityKeepsItsOwnOrderedCombinationAndDiscoveryUsesThePartialLesson() {
        assertEquals(Set.copyOf(IDENTITIES),MonarchAuthorityRules.IDENTITIES);
        var signatures=new java.util.HashSet<List<String>>();
        for(var monarch:IDENTITIES){
            var partial=partial(monarch);var complete=complete(monarch);
            assertSequence(monarch,Kind.DISCOVERY,partial);
            assertSequence(monarch,Kind.PARTIAL,partial);
            assertSequence(monarch,Kind.COMPLETE,complete);
            assertEquals(MonarchAuthorityRules.goals(monarch,Kind.PARTIAL),MonarchAuthorityRules.goals(monarch,Kind.DISCOVERY));
            assertTrue(MonarchAuthorityRules.goals(monarch,Kind.ATTUNEMENT).isEmpty());
            assertTrue(signatures.add(complete.stream().map(p->p.ability()+":"+p.mechanic()).toList()),
                    "Every Monarch retains a distinct personal combination: "+monarch);
        }
        assertTrue(MonarchAuthorityRules.goals("shadow",Kind.COMPLETE).isEmpty());
        assertTrue(MonarchAuthorityRules.goals("judgment",Kind.COMPLETE).isEmpty());
        assertTrue(MonarchAuthorityRules.goals("unknown",Kind.DIVINE).isEmpty());
        assertTrue(MonarchAuthorityRules.goals("frost",null).isEmpty());
        assertEquals(Map.of(Kind.PARTIAL,75,Kind.COMPLETE,100,Kind.DIVINE,150),Map.of(
                Kind.PARTIAL,MonarchAuthorityRules.nativeLevel(Kind.PARTIAL),
                Kind.COMPLETE,MonarchAuthorityRules.nativeLevel(Kind.COMPLETE),
                Kind.DIVINE,MonarchAuthorityRules.nativeLevel(Kind.DIVINE)));
        assertEquals(List.of(3,5,6),List.of(MonarchAuthorityRules.opponents(Kind.PARTIAL),
                MonarchAuthorityRules.opponents(Kind.COMPLETE),MonarchAuthorityRules.opponents(Kind.DIVINE)));
    }

    @Test void onlyTheNextOriginalMechanicCanAdvanceAndNoObservationCanBeReplayed() {
        for(var monarch:IDENTITIES)for(var stage:List.of(Kind.PARTIAL,Kind.COMPLETE)){
            var trace=stage==Kind.PARTIAL?partial(monarch):complete(monarch);
            for(int i=0;i<trace.size();i++){
                var prior=trace.subList(0,i);var actual=trace.get(i);
                assertFalse(MonarchAuthorityRules.accepts(monarch,stage,prior,
                        changed(actual,actual.event(),actual.target(),actual.cast(),"foreign_authority",actual.mechanic(),actual.magnitude(),actual.at()),ARMED));
                assertFalse(MonarchAuthorityRules.accepts(monarch,stage,prior,
                        changed(actual,actual.event(),actual.target(),actual.cast(),actual.ability(),HIT,actual.magnitude(),actual.at()),ARMED));
                var minimum=MonarchAuthorityRules.goals(monarch,stage).get(i).minimum();
                assertFalse(MonarchAuthorityRules.accepts(monarch,stage,prior,
                        changed(actual,actual.event(),actual.target(),actual.cast(),actual.ability(),actual.mechanic(),minimum/2,actual.at()),ARMED));
                if(i>0){
                    var replay=changed(actual,trace.getFirst().event(),actual.target(),actual.cast(),actual.ability(),actual.mechanic(),actual.magnitude(),actual.at());
                    assertFalse(MonarchAuthorityRules.accepts(monarch,stage,prior,replay,ARMED));
                    var repeated=new ArrayList<>(trace);repeated.set(i,replay);
                    assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,stage,repeated,ARMED,2_000));
                }
            }
            assertFalse(MonarchAuthorityRules.accepts(monarch,stage,trace,trace.getLast(),ARMED));
            assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,stage,
                    trace.subList(0,trace.size()-1),ARMED,2_000));
            var unordered=new ArrayList<>(trace);java.util.Collections.swap(unordered,0,1);
            assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,stage,unordered,ARMED,2_000));
        }
    }

    @Test void originalCastAndTargetRelationsRejectBothCopiesAndWrongFronts() {
        int sameTargets=0,differentTargets=0,sameCasts=0,differentCasts=0;
        for(var monarch:IDENTITIES)for(var stage:List.of(Kind.PARTIAL,Kind.COMPLETE)){
            var trace=stage==Kind.PARTIAL?partial(monarch):complete(monarch);
            var goals=MonarchAuthorityRules.goals(monarch,stage);
            for(int i=0;i<trace.size();i++){
                var goal=goals.get(i);var actual=trace.get(i);var prior=trace.subList(0,i);
                if(goal.targetReference()>=0){
                    assertTrue(goal.targetReference()<i,"An authored target reference must refer to an earlier lesson");
                    if(goal.sameTarget())sameTargets++;else differentTargets++;
                    var wrong=goal.sameTarget()?id(99_001):trace.get(goal.targetReference()).target();
                    var changed=changed(actual,actual.event(),wrong,actual.cast(),actual.ability(),actual.mechanic(),actual.magnitude(),actual.at());
                    assertFalse(MonarchAuthorityRules.accepts(monarch,stage,prior,changed,ARMED),monarch+" target step "+i);
                    var invalid=new ArrayList<>(trace);invalid.set(i,changed);
                    assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,stage,invalid,ARMED,2_000));
                }
                if(goal.castReference()>=0){
                    assertTrue(goal.castReference()<i,"An authored cast reference must refer to an earlier source");
                    if(goal.sameCast())sameCasts++;else differentCasts++;
                    var wrong=goal.sameCast()?id(99_002):trace.get(goal.castReference()).cast();
                    var changed=changed(actual,actual.event(),actual.target(),wrong,actual.ability(),actual.mechanic(),actual.magnitude(),actual.at());
                    assertFalse(MonarchAuthorityRules.accepts(monarch,stage,prior,changed,ARMED),monarch+" cast step "+i);
                    var invalid=new ArrayList<>(trace);invalid.set(i,changed);
                    assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,stage,invalid,ARMED,2_000));
                }
            }
        }
        assertTrue(sameTargets>0&&differentTargets>0&&sameCasts>0&&differentCasts>0,
                "The suite exercises both equality and freshness for original targets and casts");
    }

    @Test void nativeTimingAdmitsTheAuthoredBoundaryAndRejectsEarlyLateAndFutureOutcomes() {
        for(var monarch:IDENTITIES){
            var trace=complete(monarch);var goals=MonarchAuthorityRules.goals(monarch,Kind.COMPLETE);
            for(int i=0;i<trace.size();i++){
                var actual=trace.get(i);var prior=trace.subList(0,i);long previous=i==0?ARMED:trace.get(i-1).at();
                assertTrue(MonarchAuthorityRules.accepts(monarch,Kind.COMPLETE,prior,at(actual,previous+goals.get(i).maximumGap()),ARMED));
                assertFalse(MonarchAuthorityRules.accepts(monarch,Kind.COMPLETE,prior,at(actual,previous+goals.get(i).maximumGap()+1),ARMED));
                assertFalse(MonarchAuthorityRules.accepts(monarch,Kind.COMPLETE,prior,at(actual,previous-1),ARMED));
            }
            assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,Kind.COMPLETE,trace,ARMED,trace.getLast().at()-1));
            assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,Kind.COMPLETE,trace,trace.getFirst().at()+1,2_000));
        }
    }

    @Test void divineRequiresTheCompleteCombinationThenAFreshPaidCastOfItsFirstSource() {
        for(var monarch:IDENTITIES){
            var prior=complete(monarch);var first=prior.getFirst();var trace=new ArrayList<>(prior);
            var fresh=changed(first,id(900),id(901),id(902),first.ability(),first.mechanic(),first.magnitude(),prior.getLast().at()+40);
            trace.add(fresh);assertSequence(monarch,Kind.DIVINE,trace);
            var goals=MonarchAuthorityRules.goals(monarch,Kind.DIVINE);
            assertEquals(MonarchAuthorityRules.goals(monarch,Kind.COMPLETE),goals.subList(0,goals.size()-1));
            assertEquals(MonarchAuthorityRules.MAX_IDLE,goals.getLast().maximumGap());
            assertFalse(MonarchAuthorityRules.accepts(monarch,Kind.DIVINE,prior,
                    changed(fresh,fresh.event(),fresh.target(),first.cast(),fresh.ability(),fresh.mechanic(),fresh.magnitude(),fresh.at()),ARMED));
            trace.set(trace.size()-1,changed(fresh,fresh.event(),fresh.target(),first.cast(),fresh.ability(),fresh.mechanic(),fresh.magnitude(),fresh.at()));
            assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,Kind.DIVINE,trace,ARMED,2_000));
            assertThrows(IllegalArgumentException.class,()->MonarchAuthorityJourney.validateGoals(monarch,Kind.DIVINE,prior,ARMED,2_000));
        }
    }

    private static void assertSequence(String monarch,Kind kind,List<Paid> trace){
        var goals=MonarchAuthorityRules.goals(monarch,kind);assertEquals(goals.size(),trace.size(),monarch+" "+kind);
        for(int i=0;i<trace.size();i++)assertTrue(MonarchAuthorityRules.accepts(monarch,kind,trace.subList(0,i),trace.get(i),ARMED),monarch+" "+kind+" step "+i);
        assertDoesNotThrow(()->MonarchAuthorityJourney.validateGoals(monarch,kind,trace,ARMED,2_000));
    }
    private static List<Paid> partial(String monarch){return switch(monarch){
        case "destruction"->List.of(p(1,DESTRUCTION_BREATH,BEAM,1,1,1),p(2,DESTRUCTION_BREATH,BEAM,2,1,1),p(3,DESTRUCTION_MANIFESTATION,TRANSFORMATION,2,2,1));
        case "frost"->List.of(p(1,FROST_DOMAIN,DOMAIN,1,1,1),p(2,FROST_MANIFESTATION,SUMMON_ASSIST,2,2,1));
        case "evolution"->List.of(p(1,"adaptation_1",GUARD,1,1,1),p(2,EVOLUTION_MANIFESTATION,TRANSFORMATION,2,2,1));
        case "plague"->List.of(p(1,PLAGUE_DOMAIN,INFECTION,1,1,1),p(2,PLAGUE_BROOD,SUMMON_ASSIST,1,2,1));
        case "iron_body"->List.of(p(1,IRON_REBUKE,GUARD,1,1,1),p(2,IRON_MANIFESTATION,TRANSFORMATION,2,2,1));
        case "creation"->List.of(p(1,CREATION_CONSTRUCT,SUMMON_ASSIST,1,1,1),p(2,CREATION_WORKSHOP,REPAIR,2,2,2));
        case "void"->List.of(p(1,"dimensional_manipulation_2",TELEPORT,1,1,4),p(2,VOID_DOMAIN,DOMAIN,1,2,1));
        default->throw new AssertionError(monarch);
    };}
    private static List<Paid> complete(String monarch){return switch(monarch){
        case "destruction"->List.of(p(1,DESTRUCTION_MANIFESTATION,SUMMON_ASSIST,1,1,1),p(2,DESTRUCTION_BREATH,BEAM,2,2,1),
                p(3,DESTRUCTION_BREATH,BEAM,3,2,1),p(4,DESTRUCTION_MANIFESTATION,TRANSFORMATION,3,1,1));
        case "frost"->List.of(p(1,FROST_DOMAIN,DOMAIN,1,1,1),p(2,FROST_DOMAIN,DOMAIN,2,1,1),
                p(3,FROST_MANIFESTATION,SUMMON_ASSIST,3,2,1),p(4,FROST_MANIFESTATION,TRANSFORMATION,3,2,1));
        case "evolution"->List.of(p(1,"adaptation_1",GUARD,1,1,1),p(2,EVOLUTION_MANIFESTATION,TRANSFORMATION,1,2,1),
                p(3,EVOLUTION_PACK,SUMMON_ASSIST,2,3,1),p(4,EVOLUTION_PACK,SUMMON_ASSIST,3,3,1));
        case "plague"->List.of(p(1,PLAGUE_DOMAIN,INFECTION,1,1,1),p(2,PLAGUE_DOMAIN,INFECTION_SPREAD,2,1,1),
                p(3,PLAGUE_BROOD,SUMMON_ASSIST,2,2,1),p(4,PLAGUE_MANIFESTATION,TRANSFORMATION,3,3,1));
        case "iron_body"->List.of(p(1,IRON_REBUKE,GUARD,1,1,1),p(2,IRON_REBUKE,CONTROL,1,1,1),p(3,IRON_MANIFESTATION,TRANSFORMATION,2,2,1));
        case "creation"->List.of(p(1,CREATION_CONSTRUCT,SUMMON_ASSIST,1,1,1),p(2,CREATION_WORKSHOP,REPAIR,2,2,2),
                p(3,CREATION_MANIFESTATION,TRANSFORMATION,3,3,1),p(4,CREATION_CONSTRUCT,SUMMON_ASSIST,3,4,1));
        case "void"->List.of(p(1,"dimensional_manipulation_2",TELEPORT,1,1,4),p(2,VOID_DOMAIN,DOMAIN,1,2,1),
                p(3,"dimensional_manipulation_2",TELEPORT,2,3,4),p(4,VOID_DOMAIN,DOMAIN,2,4,1));
        default->throw new AssertionError(monarch);
    };}
    private static Paid p(int index,String ability,MonarchAuthorityRules.Mechanic mechanic,int target,int cast,double magnitude){
        return new Paid(id(index),id(100+target),id(200+cast),ability,mechanic,magnitude,10,ARMED+index*20,false);
    }
    private static Paid at(Paid p,long at){return changed(p,p.event(),p.target(),p.cast(),p.ability(),p.mechanic(),p.magnitude(),at);}
    private static Paid changed(Paid p,UUID event,UUID target,UUID cast,String ability,MonarchAuthorityRules.Mechanic mechanic,double magnitude,long at){
        return new Paid(event,target,cast,ability,mechanic,magnitude,p.mana(),at,p.fatal());
    }
    private static UUID id(long value){return new UUID(27,value);}
}
