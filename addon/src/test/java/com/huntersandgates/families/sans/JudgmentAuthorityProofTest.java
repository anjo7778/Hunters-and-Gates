package com.huntersandgates.families.sans;

import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class JudgmentAuthorityProofTest {
    private static final UUID OWNER=UUID.randomUUID(), ID=UUID.randomUUID(), FRAGMENT=UUID.randomUUID();
    private static AuthorityLedger.Attempt attempt(AuthorityLedger.Stage stage,Map<UUID,AuthorityLedger.Fact> facts){
        return new AuthorityLedger.Attempt(ID,PowerHolder.player(OWNER),"judgment",stage,FRAGMENT,100,facts,
                AuthorityLedger.AttemptStatus.ACTIVE,-1,Set.of(),null);
    }
    private static AuthorityLedger.Fact fact(String objective,long tick){
        return new AuthorityLedger.Fact(UUID.randomUUID(),objective,JudgmentAuthorityProof.encounter(ID,objective),
                objective.equals(JudgmentAuthorityProof.ATTUNEMENT)?FRAGMENT:UUID.randomUUID(),null,tick);
    }
    private static Map<UUID,AuthorityLedger.Fact> full(){
        var facts=new LinkedHashMap<UUID,AuthorityLedger.Fact>();long tick=100;
        for(String objective:JudgmentAuthorityProof.objectives(AuthorityLedger.Stage.COMPLETE)){
            tick+=objective.endsWith("finale")?1:1200;
            var fact=fact(objective,tick);facts.put(fact.event(),fact);
        }
        return facts;
    }
    @Test void fullAuthorityRequiresFourOrderedActualRoomJournals(){
        var facts=full();assertEquals(facts.keySet(),JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.COMPLETE,facts)));
        var missing=new LinkedHashMap<>(facts);missing.remove(missing.keySet().iterator().next());
        assertTrue(JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.COMPLETE,missing)).isEmpty());
        var extra=fact(JudgmentAuthorityProof.PARTIAL,3702);facts.put(extra.event(),extra);
        assertTrue(JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.COMPLETE,facts)).isEmpty());
    }
    @Test void impossibleRoomTimingOrDifferentEncounterDoesNotGrant(){
        for(int defect=0;defect<3;defect++){
            var facts=full();var first=facts.values().iterator().next();
            facts.put(first.event(),new AuthorityLedger.Fact(first.event(),first.objective(),
                    defect==1?UUID.randomUUID():first.encounter(),defect==2?OWNER:first.target(),null,defect==0?1299:first.tick()));
            assertTrue(JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.COMPLETE,facts)).isEmpty());
        }
        var facts=full();var ordered=facts.values().stream().toList();var second=ordered.get(1);
        facts.put(second.event(),new AuthorityLedger.Fact(second.event(),second.objective(),second.encounter(),second.target(),null,1300));
        assertTrue(JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.COMPLETE,facts)).isEmpty());
    }
    @Test void nativeCertificateOrTerminalStatusCannotReplaceMissingFacts(){
        var facts=full();var active=attempt(AuthorityLedger.Stage.COMPLETE,facts);
        var one=Set.of(facts.keySet().iterator().next());
        var forgedTerminal=new AuthorityLedger.Attempt(ID,active.holder(),"judgment",active.stage(),FRAGMENT,100,facts,
                AuthorityLedger.AttemptStatus.COMPLETED,3701,one,UUID.randomUUID());
        assertTrue(JudgmentAuthorityProof.qualifyingFacts(forgedTerminal).isEmpty());
        var completed=new AuthorityLedger.Attempt(ID,active.holder(),"judgment",active.stage(),FRAGMENT,100,facts,
                AuthorityLedger.AttemptStatus.COMPLETED,3701,facts.keySet(),UUID.randomUUID());
        assertEquals(facts.keySet(),JudgmentAuthorityProof.qualifyingFacts(completed));
        var abandoned=new AuthorityLedger.Attempt(ID,active.holder(),"judgment",active.stage(),FRAGMENT,100,facts,
                AuthorityLedger.AttemptStatus.ABANDONED,3701,Set.of(),null);
        assertTrue(JudgmentAuthorityProof.qualifyingFacts(abandoned).isEmpty());
    }
    @Test void partialConcordanceHasItsOwnDurationAndCannotStandInForFullAuthority(){
        var fact=fact(JudgmentAuthorityProof.PARTIAL,700);
        assertEquals(Set.of(fact.event()),JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.PARTIAL,Map.of(fact.event(),fact))));
        assertTrue(JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.COMPLETE,Map.of(fact.event(),fact))).isEmpty());
        var early=fact(JudgmentAuthorityProof.PARTIAL,699);
        assertTrue(JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.PARTIAL,Map.of(early.event(),early))).isEmpty());
    }
    @Test void attunementNamesTheExactPhysicalFragmentAndHasNoFabricatedCast(){
        var fact=fact(JudgmentAuthorityProof.ATTUNEMENT,100);
        assertEquals(Set.of(fact.event()),JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.ATTUNED,Map.of(fact.event(),fact))));
        for(boolean wrongTarget:new boolean[]{true,false}){
            var wrong=new AuthorityLedger.Fact(fact.event(),fact.objective(),fact.encounter(),
                    wrongTarget?UUID.randomUUID():FRAGMENT,wrongTarget?null:UUID.randomUUID(),100);
            assertTrue(JudgmentAuthorityProof.qualifyingFacts(attempt(AuthorityLedger.Stage.ATTUNED,Map.of(wrong.event(),wrong))).isEmpty());
        }
    }
    @Test void anotherMonarchCannotBorrowJudgmentRoomNames(){
        var facts=full();var foreign=new AuthorityLedger.Attempt(ID,PowerHolder.player(OWNER),"frost",AuthorityLedger.Stage.COMPLETE,
                FRAGMENT,100,facts,AuthorityLedger.AttemptStatus.ACTIVE,-1,Set.of(),null);
        assertTrue(JudgmentAuthorityProof.qualifyingFacts(foreign).isEmpty());
    }
}
