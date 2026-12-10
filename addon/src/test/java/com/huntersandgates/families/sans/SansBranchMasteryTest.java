package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerMasteryCatalog;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SansBranchMasteryTest {
    @Test void postMasterCertificatesPreserveNativeFamilyProgression(){SansBranchMasteryChecks.main(new String[0]);}
    @Test void everyCertificateReferencesRegisteredSansAbilitiesAndUniqueIds(){
        var ids=new HashSet<>(PowerMasteryCatalog.challenges("sans").stream().map(c->c.id()).toList());
        for(var cert:SansBranchMastery.certificates()){
            assertTrue(ids.add(cert.challenge().id()));
            for(var id:cert.challenge().abilities()){
                var a=PowerCatalog.get().abilities().get(id);
                assertNotNull(a,id);assertEquals("sans",a.family(),id);
            }
        }
    }
    @Test void completedLegacySummonCertificateStillSatisfiesItsOriginalBranchWithoutMintingPersonalCredit(){
        var completed=Set.of("sans_cert_blaster_beams","sans_cert_blaster_colossus");
        var old=new FamilyProgress(PowerMastery.MASTER,completed,Map.of(),Set.of("sans_gaster_colossus"));
        assertEquals(SansBranchMastery.Branch.BLASTER.bit(),SansBranchMastery.mask(old));
        assertEquals(completed,old.completed());
        assertFalse(old.completed().contains("sans_cert_blaster_personal"));
        assertTrue(old.evidence().isEmpty());
        assertEquals(Set.of("sans_gaster_colossus"),old.legacyAbilities());
    }
    @Test void partialSummonEvidenceStaysHistoricalWhilePersonalCombatStartsFromItsFirstOutcome(){
        var events=new HashSet<UUID>();var targets=new HashSet<UUID>();var encounters=new HashSet<UUID>();var pairs=new HashSet<String>();
        for(int i=0;i<5;i++){
            var target=new UUID(1,10+i);var encounter=new UUID(2,1+i%3);
            events.add(new UUID(3,10+i));targets.add(target);encounters.add(encounter);pairs.add(encounter+":"+target);
        }
        var partial=new ChallengeProgress(5,1000,events,targets,encounters,pairs);
        var old=new FamilyProgress(PowerMastery.MASTER,Set.of("sans_cert_blaster_beams"),
                Map.of("sans_cert_blaster_colossus",partial),Set.of("sans_gaster_colossus"),1000);
        assertEquals(0, SansBranchMastery.mask(old));
        var goals=SansBranchMastery.withCertificates(old,List.of());
        assertTrue(goals.stream().noneMatch(goal->goal.id().equals("sans_cert_blaster_colossus")));
        var hit=new MasteryEvidence(new UUID(4,1),new UUID(5,1),new UUID(6,1),"sans_bone_lance",
                MasteryEvidence.Kind.HIT,1120,3,true,false,false,Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE));
        var next=old.observe(goals,hit);
        assertEquals(partial,next.evidence().get("sans_cert_blaster_colossus"));
        assertEquals(1,next.evidence().get("sans_cert_blaster_personal").outcomes());
        assertFalse(next.completed().contains("sans_cert_blaster_personal"));
        assertEquals(0, SansBranchMastery.mask(next));
        assertEquals(old.legacyAbilities(),next.legacyAbilities());
        assertEquals(PowerMastery.MASTER,next.earned());
    }
}
