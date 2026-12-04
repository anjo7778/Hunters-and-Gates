package com.huntersandgates.progression;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PowerMasteryCatalogTest {
    @Test void trainingEvidenceRequiresExplicitAuthoredPermission(){MasteryTrainingPolicyChecks.main(new String[0]);}
    @Test void everyFamilyHasAllFiveEarnableTransitionsWithoutAnAuthorityRequirement(){
        for(var family:PowerCatalog.get().families().keySet()){
            var challenges=PowerMasteryCatalog.challenges(family);assertTrue(challenges.size()>=5,family);
            assertEquals(EnumSet.complementOf(EnumSet.of(PowerMastery.BEGINNER)),EnumSet.copyOf(challenges.stream().map(MasteryChallenge::unlocks).toList()),family);
            for(var c:challenges)for(var id:c.abilities()){
                var ability=PowerCatalog.get().abilities().get(id);assertEquals(family,ability.family());
                assertNotEquals("authority",ability.tier(),"Authority must not be required to earn Transcendence");
                assertTrue(ability.requiredMastery().ordinal()<c.unlocks().ordinal()||ability.tier().equals("awakening"),"An unlock cannot require the move it is unlocking");
            }
        }
    }
    @Test void authoredTacticsRejectUnqualifiedHitsRatherThanJustCountingCasts(){
        var challenge=PowerMasteryCatalog.challenges("sans").stream().filter(c->c.unlocks()==PowerMastery.TRANSCENDENT).findFirst().orElseThrow();
        var event=new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),"sans_blaster_wall",MasteryEvidence.Kind.BEAM,100,5,true,false,false);
        assertEquals(ChallengeProgress.EMPTY,ChallengeProgress.EMPTY.observe(challenge,event));
        var valid=new MasteryEvidence(event.eventId(),event.encounterId(),event.targetId(),event.abilityId(),event.kind(),100,5,true,false,false,Set.of(MasteryEvidence.Tactic.FORMATION));
        assertEquals(1,ChallengeProgress.EMPTY.observe(challenge,valid).outcomes());
        var summoned=new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),event.abilityId(),event.kind(),200,5,true,true,false,valid.tactics());
        assertEquals(ChallengeProgress.EMPTY,ChallengeProgress.EMPTY.observe(challenge,summoned));
    }
}
