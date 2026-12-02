package com.huntersandgates.families.gravity;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GravityMasteryJourneyTest {
    @Test void fiveStableMilestonesAreReachableInOrderUsingPreviouslyAvailableMechanics() {
        var challenges=PowerMasteryCatalog.challenges("gravity");
        assertEquals(Set.of("gravity_intermediate","gravity_advanced","gravity_expert","gravity_master","gravity_transcendent"),
                challenges.stream().map(MasteryChallenge::id).collect(java.util.stream.Collectors.toSet()));
        var progress=FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.BEGINNER,List.of("gravity_authority"));
        long tick=100;
        for(var stage:PowerMastery.values()) {
            if(stage==PowerMastery.BEGINNER) continue;
            var challenge=challenges.stream().filter(c -> c.unlocks()==stage).findFirst().orElseThrow();
            String source=challenge.abilities().iterator().next(); var ability=PowerCatalog.get().abilities().get(source);
            assertEquals("gravity",ability.family()); assertNotEquals("authority",ability.tier());
            assertTrue(ability.requiredMastery().ordinal()<stage.ordinal() || ability.tier().equals("awakening"));
            for(int i=0;i<challenge.outcomes();i++) {
                tick+=challenge.minimumInterval();
                var receipt=receipt(challenge,source,tick,UUID.randomUUID(),UUID.randomUUID(),false,challenge.tactics());
                var next=progress.observe(challenges,receipt); assertNotSame(progress,next,challenge.id());
                if(i<challenge.outcomes()-1) assertEquals(PowerMastery.values()[stage.ordinal()-1],next.earned());
                progress=next; assertSame(progress,progress.observe(challenges,receipt));
            }
            assertEquals(stage,progress.earned()); assertTrue(progress.completed().contains(challenge.id()));
            assertTrue(progress.legacyAbilities().contains("gravity_authority")); assertTrue(progress.evidence().isEmpty());
        }
        var portfolio=PowerPortfolio.EMPTY.acquire("gravity").acquire("time").progress("gravity",progress);
        assertEquals(PowerMastery.BEGINNER,portfolio.families().get("time").earned());
    }
    @Test void coreDisciplineRejectsTemporaryVictimsMissingPressureAndRepeatedEncounterWitnesses() {
        var c=PowerMasteryCatalog.challenges("gravity").stream().filter(value -> value.unlocks()==PowerMastery.TRANSCENDENT).findFirst().orElseThrow();
        String source=c.abilities().iterator().next(); var target=UUID.randomUUID(); var encounter=UUID.randomUUID();
        var progress=FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.MASTER,List.of("gravity_authority"));
        assertSame(progress,progress.observe(List.of(c),receipt(c,source,1000,target,encounter,false,Set.of())));
        assertSame(progress,progress.observe(List.of(c),receipt(c,source,1000,target,encounter,true,c.tactics())));
        var first=progress.observe(List.of(c),receipt(c,source,1000,target,encounter,false,c.tactics())); assertNotSame(progress,first);
        assertSame(first,first.observe(List.of(c),receipt(c,source,2000,target,encounter,false,c.tactics())));
        assertSame(first,first.observe(List.of(c),receipt(c,source,999,UUID.randomUUID(),UUID.randomUUID(),false,c.tactics())));
        assertEquals(PowerMastery.MASTER,first.earned());
    }
    private static MasteryEvidence receipt(MasteryChallenge c,String source,long tick,UUID target,UUID encounter,
                                           boolean temporary,Set<MasteryEvidence.Tactic> tactics) {
        return new MasteryEvidence(UUID.randomUUID(),encounter,target,source,c.kinds().iterator().next(),tick,c.minimumMagnitude()+1,
                true,temporary,false,tactics);
    }
}
