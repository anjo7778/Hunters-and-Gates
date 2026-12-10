package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.progression.MasteryEvidence.Kind;
import java.util.*;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.AuthorityLedger.*;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic journals validate rejection rules; these are not native earning evidence. */
class MonarchSoloProofTest {
    private static Attempt copy(Attempt a,Map<UUID,Fact> facts){return new Attempt(a.id(),a.holder(),a.monarch(),a.stage(),a.fragment(),a.startedAt(),facts,a.status(),a.endedAt(),a.qualifyingFacts(),a.consumedBy());}
    private static Attempt complete(String identity,Stage stage,PowerHolder holder){
        return complete(identity,stage,holder,MonarchAuthorityProof.soloHeader(identity,stage));
    }
    private static Attempt complete(String identity,Stage stage,PowerHolder holder,String header){
        var attempt=UUID.randomUUID();var instance=UUID.randomUUID();var body=holder.npc()?UUID.randomUUID():holder.id();
        var facts=new LinkedHashMap<UUID,Fact>();
        facts.put(attempt,new Fact(attempt,header,instance,body,null,100));
        var original=new Attempt(attempt,holder,identity,stage,UUID.randomUUID(),100,facts,AttemptStatus.ACTIVE,-1,Set.of(),null);
        var prior=new ArrayList<Fact>();long tick=110;
        for(var goal:MonarchAuthorityProof.goals(original)){
            UUID target=goal.kinds().contains(Kind.REPAIR)||goal.kinds().contains(Kind.HEAL)?body:
                    goal.targetReference()>=0&&goal.sameTarget()?prior.get(goal.targetReference()).target():UUID.randomUUID();
            UUID cast=goal.incoming()?null:goal.castReference()>=0&&goal.sameCast()?prior.get(goal.castReference()).nativeCast():UUID.randomUUID();
            var current=copy(original,facts);
            assertTrue(MonarchAuthorityProof.matches(current,goal,target,cast,goal.ability(),goal.kinds().iterator().next(),goal.minimum(),tick,goal.incoming()));
            if(cast!=null)facts.putIfAbsent(MonarchAuthorityProof.paymentEvent(cast),new Fact(MonarchAuthorityProof.paymentEvent(cast),MonarchAuthorityProof.paymentObjective(holder,goal.ability()),instance,body,cast,tick-1));
            var fact=new Fact(UUID.randomUUID(),MonarchAuthorityProof.objective(identity,stage,goal),instance,target,cast,tick);
            facts.put(fact.event(),fact);prior.add(fact);tick+=10;
        }
        facts.put(MonarchAuthorityProof.terminalEvent(holder,instance),new Fact(MonarchAuthorityProof.terminalEvent(holder,instance),MonarchAuthorityProof.terminal(identity,stage),instance,UUID.randomUUID(),null,tick+10));
        return copy(original,facts);
    }
    @Test void retainedV3JournalsUseTheirOriginalRequirementsAndCannotBeRelabeledV4(){
        for(String identity:List.of("iron_body","frost","creation")){
            var currentHeader=MonarchAuthorityProof.soloHeader(identity,Stage.COMPLETE);
            var old=complete(identity,Stage.COMPLETE,PowerHolder.nativeHunter(UUID.randomUUID()),currentHeader.replace("_v6","_v3"));
            assertFalse(MonarchAuthorityProof.qualifyingFacts(old).isEmpty(),"The original v3 proof remains valid: "+identity);
            var facts=new LinkedHashMap<>(old.facts());var header=MonarchAuthorityProof.headerFact(old);
            facts.put(header.event(),new Fact(header.event(),currentHeader,header.encounter(),header.target(),null,header.tick()));
            assertTrue(MonarchAuthorityProof.qualifyingFacts(copy(old,facts)).isEmpty(),"Changing the stored protocol cannot retrofit its old actions: "+identity);
        }
    }
    @Test void creationRebuildNeedsANewPaidCastAndRetainedV4CannotBeRelabeled(){
        var holder=PowerHolder.nativeHunter(UUID.randomUUID());
        var header=MonarchAuthorityProof.soloHeader("creation",Stage.COMPLETE);
        var old=complete("creation",Stage.COMPLETE,holder,header.replace("_v6","_v4"));
        assertFalse(MonarchAuthorityProof.qualifyingFacts(old).isEmpty());
        var facts=new LinkedHashMap<>(old.facts());var original=MonarchAuthorityProof.headerFact(old);
        facts.put(original.event(),new Fact(original.event(),header,original.encounter(),original.target(),null,original.tick()));
        assertTrue(MonarchAuthorityProof.qualifyingFacts(copy(old,facts)).isEmpty());
        var current=complete("creation",Stage.COMPLETE,holder);
        var goals=MonarchAuthorityProof.goals(current);
        assertEquals("construct_rebuilt",goals.getLast().name());
        assertEquals(0,goals.getLast().castReference());assertFalse(goals.getLast().sameCast());
        assertFalse(MonarchAuthorityProof.qualifyingFacts(current).isEmpty());
        var originalHeader=MonarchAuthorityProof.headerFact(current);
        var plan=MonarchAuthorityProof.npcCastPlan(copy(current,Map.of(originalHeader.event(),originalHeader)));
        assertEquals(List.of(MonarchTechniques.CREATION_CONSTRUCT,MonarchTechniques.CREATION_WORKSHOP),plan.sequenceAbilities());
        assertTrue(plan.allowsPreferredCast(20,21,21),"One following paid action remains fundable without reserving the whole four-action chain");
        assertFalse(plan.allowsOptionalCast(MonarchTechniques.CREATION_WORKSHOP,false));
        assertFalse(plan.allowsOptionalCast(MonarchTechniques.CREATION_MANIFESTATION,false));
    }
    @Test void judgmentResponseLeavesCapacityForItsGuardAcrossTheSamePaidHealingSource(){
        for(var stage:List.of(Stage.PARTIAL,Stage.COMPLETE)){
            var journal=complete("judgment",stage,PowerHolder.nativeHunter(UUID.randomUUID()));
            var header=MonarchAuthorityProof.headerFact(journal);var prefix=new LinkedHashMap<UUID,Fact>();prefix.put(header.event(),header);
            var incoming=journal.facts().values().stream().filter(f->f.objective().endsWith("/native_harm")).findFirst().orElseThrow();prefix.put(incoming.event(),incoming);
            var current=copy(journal,prefix);var original=Map.copyOf(current.facts());var plan=MonarchAuthorityProof.npcCastPlan(current);
            assertEquals(List.of(MonarchTechniques.JUDGMENT_DOMAIN,MonarchTechniques.JUDGMENT_MANIFESTATION),plan.sequenceAbilities());
            assertFalse(plan.allowsPreferredCast(71,21,25),"The observed 71-fatigue Verdict payment would strand its following guard");
            assertTrue(plan.allowsPreferredCast(54,21,25));
            assertFalse(plan.allowsOptionalCast(MonarchTechniques.JUDGMENT_MANIFESTATION,false),"Budgeting cannot cast the future guard early");
            assertEquals(original,current.facts(),"An advisory resource plan creates no proof or payment");
        }
    }
    @Test void waitingForRealSoloHarmFundsTheSameResponseAndGuardWithoutCastingEarly(){
        for(var stage:List.of(Stage.PARTIAL,Stage.COMPLETE)){
        var journal=complete("judgment",stage,PowerHolder.nativeHunter(UUID.randomUUID()));
        var header=MonarchAuthorityProof.headerFact(journal);
        var waiting=copy(journal,Map.of(header.event(),header));
        var plan=MonarchAuthorityProof.npcCastPlan(waiting);
        assertTrue(plan.preferredAbility().isEmpty());
        assertEquals(MonarchTechniques.JUDGMENT_DOMAIN,plan.budgetAbility().orElseThrow());
        assertEquals(List.of(MonarchTechniques.JUDGMENT_DOMAIN,MonarchTechniques.JUDGMENT_MANIFESTATION),plan.sequenceAbilities());
        assertFalse(plan.allowsOptionalCast(MonarchTechniques.JUDGMENT_DOMAIN,false));
        assertFalse(plan.allowsNativeOffense(70,12,21));
        assertTrue(plan.allowsOptionalCast("emergency_guard",true));
        assertEquals(1,waiting.facts().size());assertFalse(MonarchAuthorityProof.readyForBoss(waiting));
        var harm=journal.facts().values().stream().filter(f->f.objective().endsWith("/native_harm")).findFirst().orElseThrow();
        var response=MonarchAuthorityProof.npcCastPlan(copy(journal,Map.of(header.event(),header,harm.event(),harm)));
        assertEquals(plan.sequenceAbilities(),response.sequenceAbilities(),"A real wound must not suddenly increase the required reserve");
        assertEquals(MonarchTechniques.JUDGMENT_DOMAIN,response.preferredAbility().orElseThrow());
        assertTrue(plan.allowsNativeOffense(70,8,21),"The old first-response-only allowance could spend the later guard's capacity");
        assertFalse(plan.allowsNativeOffense(70,8,42));
        // A free basic attack never spends the reserved pool and remains
        // permitted even when a previous native action exhausted the actor.
        for(int fatigue=0;fatigue<=100;fatigue++)for(int optional=1;optional<=30;optional++)
            if(plan.allowsNativeOffense(fatigue,optional,42))
                assertTrue(response.allowsPreferredCast(fatigue+optional,21,21),"The original response and guard remain fundable after optional native movement");
        }
    }
    @Test void evolutionAndJudgmentPreserveTheOldSoloChoreography(){
        for(String identity:List.of("evolution","judgment")){
            var current=MonarchAuthorityProof.soloHeader(identity,Stage.COMPLETE);
            var old=complete(identity,Stage.COMPLETE,PowerHolder.nativeHunter(UUID.randomUUID()),current.replaceAll("_v[0-9]+$","_v5"));
            assertFalse(MonarchAuthorityProof.qualifyingFacts(old).isEmpty());
            var facts=new LinkedHashMap<>(old.facts());var header=MonarchAuthorityProof.headerFact(old);
            facts.put(header.event(),new Fact(header.event(),current,header.encounter(),header.target(),null,header.tick()));
            assertTrue(MonarchAuthorityProof.qualifyingFacts(copy(old,facts)).isEmpty());
        }
    }
    @Test void evolutionDefendsBeforeItsPackAndRetainsEarlierV6Proof(){
        var holder=PowerHolder.nativeHunter(UUID.randomUUID());var header=MonarchAuthorityProof.soloHeader("evolution",Stage.COMPLETE);
        var old=complete("evolution",Stage.COMPLETE,holder,header.replace("_v7","_v6"));
        assertFalse(MonarchAuthorityProof.qualifyingFacts(old).isEmpty());
        var facts=new LinkedHashMap<>(old.facts());var original=MonarchAuthorityProof.headerFact(old);
        facts.put(original.event(),new Fact(original.event(),header,original.encounter(),original.target(),null,original.tick()));
        assertTrue(MonarchAuthorityProof.qualifyingFacts(copy(old,facts)).isEmpty());
        var goals=MonarchAuthorityProof.soloGoals("evolution",Stage.COMPLETE);
        assertEquals("adaptation_1",goals.getFirst().ability());assertEquals(Set.of(Kind.GUARD),goals.getFirst().kinds());
        assertEquals(MonarchTechniques.EVOLUTION_PACK,goals.get(2).ability());
        assertEquals(2,goals.getLast().castReference());assertTrue(goals.getLast().sameCast());
        assertEquals(2,goals.getLast().targetReference());assertFalse(goals.getLast().sameTarget());
        assertFalse(MonarchAuthorityProof.qualifyingFacts(complete("evolution",Stage.COMPLETE,holder)).isEmpty());
    }
    @Test void allNinePersonalProtocolsRequireOwnedPaymentsAndRejectAnotherInstanceOrBody(){
        for(String identity:MonarchAuthorityProof.IDENTITIES)for(var holder:List.of(PowerHolder.player(UUID.randomUUID()),PowerHolder.nativeHunter(UUID.randomUUID())))
            for(Stage stage:List.of(Stage.PARTIAL,Stage.COMPLETE)){
                if(!MonarchAuthorityProof.supported(holder,identity))continue;
                var attempt=complete(identity,stage,holder);assertFalse(MonarchAuthorityProof.qualifyingFacts(attempt).isEmpty());
                var payment=attempt.facts().values().stream().filter(f->f.objective().startsWith("authority_payment/")).findFirst();
                // Payment prefixes are owned by the protocol, not caller-supplied receipt strings.
                var paid=attempt.facts().values().stream().filter(f->f.nativeCast()!=null&&f.event().equals(MonarchAuthorityProof.paymentEvent(f.nativeCast()))).findFirst().orElseThrow();
                var missing=new LinkedHashMap<>(attempt.facts());missing.remove(paid.event());
                assertTrue(MonarchAuthorityProof.qualifyingFacts(copy(attempt,missing)).isEmpty(),identity+" unpaid");
                var stolen=new LinkedHashMap<>(attempt.facts());stolen.put(paid.event(),new Fact(paid.event(),paid.objective(),paid.encounter(),UUID.randomUUID(),paid.nativeCast(),paid.tick()));
                assertTrue(MonarchAuthorityProof.qualifyingFacts(copy(attempt,stolen)).isEmpty(),identity+" foreign payer");
                var moved=new LinkedHashMap<>(attempt.facts());moved.put(paid.event(),new Fact(paid.event(),paid.objective(),UUID.randomUUID(),paid.target(),paid.nativeCast(),paid.tick()));
                assertTrue(MonarchAuthorityProof.qualifyingFacts(copy(attempt,moved)).isEmpty(),identity+" foreign instance");
            }
    }
    @Test void personalGoalsNeverRequireAnotherPatientAndDoNotRelabelPartyObjectives(){
        for(String identity:MonarchAuthorityProof.IDENTITIES)for(Stage stage:List.of(Stage.PARTIAL,Stage.COMPLETE))
            assertTrue(MonarchAuthorityProof.soloGoals(identity,stage).stream().noneMatch(MonarchAuthorityProof.Goal::otherPatient));
        assertEquals("rampart_endures_alone",MonarchAuthorityProof.soloGoals("iron_body",Stage.COMPLETE).getFirst().name());
        assertEquals(Set.of(Kind.GUARD),MonarchAuthorityProof.soloGoals("iron_body",Stage.COMPLETE).getFirst().kinds());
        assertEquals("own_equipment_restored",MonarchAuthorityProof.soloGoals("creation",Stage.COMPLETE).get(1).name());
        assertEquals("own_wounds_restored",MonarchAuthorityProof.soloGoals("judgment",Stage.COMPLETE).get(2).name());
        for(String identity:List.of("iron_body","creation","judgment")){
            var solo=complete(identity,Stage.COMPLETE,PowerHolder.nativeHunter(UUID.randomUUID()));
            var header=MonarchAuthorityProof.headerFact(solo);var legacy=new LinkedHashMap<>(solo.facts());
            legacy.put(header.event(),new Fact(header.event(),MonarchAuthorityProof.header(identity,Stage.COMPLETE),header.encounter(),header.target(),null,header.tick()));
            assertTrue(MonarchAuthorityProof.qualifyingFacts(copy(solo,legacy)).isEmpty(),"A solo award cannot be read as the old party protocol");
        }
    }
}
