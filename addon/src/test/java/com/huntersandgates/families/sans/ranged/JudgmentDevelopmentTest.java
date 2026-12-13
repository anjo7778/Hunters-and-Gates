package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JudgmentDevelopmentTest {
    @Test void revealingAnIdentityNeverRevealsALaterTitle(){
        var stages=com.huntersandgates.families.sans.JudgmentTrialRules.Stage.values();
        for(var disclosed:stages)for(var current:stages) {
            String label=JudgmentControl.identity(disclosed);
            assertEquals(current==disclosed&&current!=com.huntersandgates.families.sans.JudgmentTrialRules.Stage.UNCLAIMED,
                    JudgmentControl.matches(current,disclosed.name(),label));
            assertFalse(JudgmentControl.matches(current,"",label));
            assertFalse(JudgmentControl.matches(current,disclosed.name(),label+"!"));
        }
    }
    @Test void onlyConfirmedUtilityMilestonesOpenEyeAndFlight(){
        for(var earned:com.huntersandgates.policy.PowerMastery.values()){
            var tier=RangedBaselineDevelopment.fromMastery(earned);
            assertEquals(earned!=PowerMastery.BEGINNER,RangedLearningEligibility.utilityTier(RangedUtilityRules.EYE,tier));
            assertEquals(earned.ordinal()>=PowerMastery.EXPERT.ordinal(),
                    RangedLearningEligibility.utilityTier(RangedFlightRules.ROOT,tier));
            assertFalse(RangedLearningEligibility.utilityTier(RangedUtilityRules.BREAK_FREE,tier));
            assertFalse(RangedLearningEligibility.utilityTier(RangedManifestationRules.ROOT,tier));
            assertFalse(RangedLearningEligibility.utilityTier("sans_dimensional_shortcut",tier));
        }
    }
    @Test void outputModesCycleWithoutRevealingConcealedManaOrChangingExplicitLowSelections(){
        var mode=JudgmentControl.Mode.AUTOMATIC;
        for(var expected:java.util.List.of(JudgmentControl.Mode.CONCEALED,JudgmentControl.Mode.RESTRAINED,
                JudgmentControl.Mode.UNRESTRICTED,JudgmentControl.Mode.AUTOMATIC)){
            mode=JudgmentControl.nextMode(mode);
            assertEquals(expected,mode);
            assertEquals(10,JudgmentControl.requested(mode,100,.1));
            assertEquals(switch(mode){case CONCEALED->25;case RESTRAINED->50;default->100;},
                    JudgmentControl.requested(mode,100,1));
            var presence=JudgmentControl.presence(mode);
            assertEquals(mode==JudgmentControl.Mode.CONCEALED,
                    RangedPresence.signal(presence,true)==com.huntersandgates.immersion.ManaPerceptionPolicy.Signal.NONE);
            assertEquals(mode!=JudgmentControl.Mode.UNRESTRICTED,
                    RangedPresence.signal(presence,false)==com.huntersandgates.immersion.ManaPerceptionPolicy.Signal.NONE);
        }
    }
    @Test void unreadableOutputIsDistinctFromTheOriginalReceiptWithoutAMode(){
        var row=new net.minecraft.nbt.CompoundTag();
        assertEquals(JudgmentControl.Mode.AUTOMATIC,JudgmentControl.read(row).orElseThrow());
        row.putInt("mode",1);
        assertTrue(JudgmentControl.read(row).isEmpty());
        row.putString("mode","FUTURE");
        assertTrue(JudgmentControl.read(row).isEmpty());
        assertEquals("FUTURE",row.getString("mode"));
    }
    @Test void hallProtectionDoesNotTurnTheAssociationMirrorIntoAJobCertificate() {
        for(int flags=0;flags<16;flags++){
            boolean owns=(flags&1)!=0,warden=(flags&2)!=0,pending=(flags&4)!=0,finished=(flags&8)!=0;
            var view=new com.huntersandgates.families.sans.JudgmentNativeAccess.View(
                    owns,false,false,pending,false,finished,warden,0,40);
            boolean holder=owns&&warden&&!pending;
            assertEquals(holder&&finished,RangedManifestationEligibility.contestsHall(view,false,false));
            assertEquals(holder&&finished,RangedManifestationEligibility.contestsHall(view,false,true));
            assertFalse(RangedManifestationEligibility.contestsHall(view,true,false));
            assertEquals(holder,RangedManifestationEligibility.contestsHall(view,true,true));
        }
    }

    @Test void manifestationAndResistanceBeginAtEarnedMonarchTier() {
        for(var tier:RangedDevelopmentLimits.values()) {
            boolean unlocked=switch(tier) {
                case BEGINNER,INTERMEDIATE,ADVANCED,MASTER->false;
                case MONARCH,PARTIAL_AUTHORITY,COMPLETE_AUTHORITY,TRANSCENDENT,DIVINE->true;
            };
            assertEquals(unlocked,RangedManifestationEligibility.naturalTier(tier),tier.name());
        }
        assertFalse(RangedManifestationEligibility.naturalTier(RangedBaselineDevelopment.fromMastery(PowerMastery.EXPERT)));
        assertTrue(RangedManifestationEligibility.naturalTier(RangedBaselineDevelopment.fromMastery(PowerMastery.MASTER)));
    }
    @Test void careerGateRangeIncludesExAndGodButNeverClampsInvalidRedRanks(){
        for(int rank=1;rank<=9;rank++){
            assertEquals(rank>=4,JudgmentDevelopment.eligibleGateRank(rank,false),"normal "+rank);
            assertTrue(JudgmentDevelopment.eligibleGateRank(rank,true),"red "+rank);
        }
        for(int invalid:new int[]{Integer.MIN_VALUE,-1,0,10,Integer.MAX_VALUE}){
            assertFalse(JudgmentDevelopment.eligibleGateRank(invalid,false));
            assertFalse(JudgmentDevelopment.eligibleGateRank(invalid,true));
        }
    }
    @Test void stagesRequireMasteryAndIndependentAchievements() {
        var stages=RangedDevelopmentLimits.values();
        int[] points={1,2,3,4,8,12,16,32,48};
        for(int i=0;i<stages.length;i++){
            assertEquals(points[i],stages[i].blasterPoints);
            assertFalse(stages[i].fitsBlasters(points[i]-1,0,1));
            assertEquals(points[i]>=3,stages[i].fitsBlasters(0,0,1));
        }
        var h=new JudgmentDevelopment.Record(64,64,64,64);
        for(int i=0;i<5;i++)assertEquals(stages[i],JudgmentDevelopment.earned(PowerMastery.values()[i],h));
        var top=PowerMastery.TRANSCENDENT;
        assertEquals(stages[4],JudgmentDevelopment.earned(top,new JudgmentDevelopment.Record(15,20,24,6)));
        assertEquals(stages[5],JudgmentDevelopment.earned(top,new JudgmentDevelopment.Record(16,2,3,0)));
        assertEquals(stages[6],JudgmentDevelopment.earned(top,new JudgmentDevelopment.Record(16,5,8,1)));
        assertEquals(stages[7],JudgmentDevelopment.earned(top,new JudgmentDevelopment.Record(16,10,16,3)));
        assertEquals(stages[8],JudgmentDevelopment.earned(top,new JudgmentDevelopment.Record(16,18,24,6)));
        assertEquals(48,JudgmentDevelopment.beyond(18,6,64));
        assertEquals(52,JudgmentDevelopment.beyond(64,64,52));
        assertTrue(JudgmentDevelopment.beyond(64,64,72)<72);
        int gates=JudgmentDevelopment.historyLimit("gates"),apex=JudgmentDevelopment.historyLimit("apex");
        assertEquals(71,JudgmentDevelopment.beyond(gates-1,apex,72));
        assertEquals(71,JudgmentDevelopment.beyond(gates,apex-1,72));
        for(int cap=48;cap<=72;cap++)
            assertEquals(cap,JudgmentDevelopment.beyond(gates,apex,cap));
        assertEquals(72,JudgmentDevelopment.beyond(gates,apex,1000));
        assertEquals(48,JudgmentDevelopment.beyond(gates,apex,1));
    }
    @Test void noNaturalMilestoneAdmitsHostileTraining() {
        var progress=FamilyProgress.BEGINNER;
        long tick=0;
        for(var goal:JudgmentDevelopment.NATURAL){
            for(int i=0;i<goal.outcomes();i++){
                var fake=new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
                        "bone_barrage",MasteryEvidence.Kind.HIT,tick+=20,4,true,false,true,
                        Set.of(MasteryEvidence.Tactic.COMBINATION));
                assertSame(progress,progress.observe(JudgmentDevelopment.NATURAL,fake),goal.id());
                var real=new MasteryEvidence(UUID.randomUUID(),fake.encounterId(),fake.targetId(),fake.abilityId(),
                        fake.kind(),fake.tick(),fake.magnitude(),true,false,false,fake.tactics());
                var next=progress.observe(JudgmentDevelopment.NATURAL,real);
                assertNotSame(progress,next,goal.id());
                progress=next;
            }
            assertEquals(goal.unlocks(),progress.earned());
        }
    }
    @Test void distinctUsefulOutcomesOnly(){
        var p=FamilyProgress.BEGINNER;
        var challenges=JudgmentDevelopment.NATURAL;
        var first=new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),"gaster_blaster",
                MasteryEvidence.Kind.BEAM,20,4,true,false,false);
        p=p.observe(challenges,first);assertNotSame(FamilyProgress.BEGINNER,p);
        assertSame(p,p.observe(challenges,first));
        assertSame(p,p.observe(challenges,new MasteryEvidence(first.eventId(),UUID.randomUUID(),UUID.randomUUID(),
                "gaster_blaster",MasteryEvidence.Kind.BEAM,40,4,true,false,false)));
        assertSame(p,p.observe(challenges,new MasteryEvidence(UUID.randomUUID(),first.encounterId(),first.targetId(),
                "gaster_blaster",MasteryEvidence.Kind.BEAM,60,4,true,false,false)));
        for(int i=0;i<3;i++)assertSame(p,p.observe(challenges,new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),
                UUID.randomUUID(),"gaster_blaster",MasteryEvidence.Kind.BEAM,80,4,i!=0,i==1,i==2)));
        var crowded=FamilyProgress.BEGINNER;
        var gate=UUID.randomUUID();
        var goal=challenges.getFirst();
        for(int i=0;i<80;i++){
            var shot=new MasteryEvidence(UUID.randomUUID(),gate,UUID.randomUUID(),"gaster_blaster",
                    MasteryEvidence.Kind.BEAM,20L*i,4,true,false,false);
            if(JudgmentDevelopment.advances(goal,crowded.evidence().get(goal.id()),shot))
                crowded=crowded.observe(challenges,shot);
        }
        assertEquals(PowerMastery.BEGINNER,crowded.earned());
        assertEquals(4,crowded.evidence().get(goal.id()).outcomes());
        var nextGate=new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),"gaster_blaster",
                MasteryEvidence.Kind.BEAM,1600,4,true,false,false);
        assertTrue(JudgmentDevelopment.advances(goal,crowded.evidence().get(goal.id()),nextGate));
        assertEquals(PowerMastery.INTERMEDIATE,crowded.observe(challenges,nextGate).earned());
        long tick=100;
        for(int i=1;i<=5;i++){
            var next=challenges.get(i-1);
            while(p.earned().ordinal()<i && tick<2000){
                p=p.observe(challenges,new MasteryEvidence(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
                        "bone_barrage",MasteryEvidence.Kind.HIT,tick,2,true,false,false,Set.of(MasteryEvidence.Tactic.COMBINATION)));
                tick+=20;
            }
            assertEquals(next.unlocks(),p.earned());
        }
    }
    @Test void naturalGateBeforeHallWithoutCreatingTrialReceipts(){
        for(var tier:RangedDevelopmentLimits.values()){
            boolean complete=switch(tier){case COMPLETE_AUTHORITY,TRANSCENDENT,DIVINE -> true; default -> false;};
            boolean partial=tier==RangedDevelopmentLimits.PARTIAL_AUTHORITY;
            assertEquals(partial||complete,RangedLastJudgmentQualification.permits(tier,RangedAuthorityRules.Mode.GATE),tier.name());
            assertEquals(complete,RangedLastJudgmentQualification.permits(tier,RangedAuthorityRules.Mode.DOMAIN),tier.name());
            assertEquals(partial||complete,RangedLastJudgmentQualification.authority(tier).isPresent(),tier.name());
            assertFalse(RangedLastJudgmentQualification.permits(tier,null));
        }
    }
    @Test void readoutUsesTheSameCumulativeRequirementsAsAdvancement(){
        var progress=com.huntersandgates.progression.ChallengeProgress.EMPTY;
        var h=new JudgmentDevelopment.Record(16,18,24,6);
        for(var goal:JudgmentDevelopment.NATURAL){
            var prior=PowerMastery.values()[goal.unlocks().ordinal()-1];
            var next=JudgmentDevelopment.objective(prior,progress,h);
            assertTrue(next.contains("0/"+goal.outcomes()+" outcomes"));
            assertTrue(next.contains("0/"+goal.distinctTargets()+" opponents"));
            assertTrue(next.contains("0/"+goal.distinctEncounters()+" encounters"));
            assertEquals(!goal.tactics().isEmpty(),next.contains("Combine different"));
        }
        assertTrue(JudgmentDevelopment.objective(PowerMastery.TRANSCENDENT,progress,h).contains("18/30 difficult Gates"));
        assertTrue(JudgmentDevelopment.objective(PowerMastery.TRANSCENDENT,progress,
                new JudgmentDevelopment.Record(16,30,40,12)).contains("God of Judgment earned"));
    }
    @Test void privateHintsMatchCareerAdmissionAndKeepSystemSeparateFromMastery(){
        var progress=com.huntersandgates.progression.ChallengeProgress.EMPTY;
        var message=JudgmentDevelopment.objective(PowerMastery.TRANSCENDENT,progress,new JudgmentDevelopment.Record(16,2,3,0));
        assertTrue(message.contains("B-rank or higher")&&message.contains("any Red Gate"));
        assertTrue(message.contains("100+ max HP")&&message.contains("500+ for apex"));
        for(int rank=0;rank<=10;rank++){
            assertEquals(rank>=4&&rank<=9,JudgmentDevelopment.eligibleGateRank(rank,false));
            assertEquals(rank>=1&&rank<=9,JudgmentDevelopment.eligibleGateRank(rank,true));
        }
        assertTrue(JudgmentDevelopment.progressionHint(false).contains("Authority XP requires System awakening"));
        assertTrue(JudgmentDevelopment.progressionHint(true).contains("pays once"));
        for(boolean system:new boolean[]{false,true})assertTrue(JudgmentDevelopment.progressionHint(system).contains("Igris is optional"));
    }
    @Test void divineIsSeparateFromGodOfJudgment(){
        var divine=RangedDevelopmentLimits.DIVINE;
        var mastery=PowerMastery.TRANSCENDENT;
        for(var h:java.util.List.of(new JudgmentDevelopment.Record(16,17,24,6),
                new JudgmentDevelopment.Record(16,18,23,6),new JudgmentDevelopment.Record(16,18,24,5)))
            assertEquals(RangedDevelopmentLimits.TRANSCENDENT,JudgmentDevelopment.earned(mastery,h));
        for(var h:java.util.List.of(new JudgmentDevelopment.Record(16,29,40,12),
                new JudgmentDevelopment.Record(16,30,39,12),new JudgmentDevelopment.Record(16,30,40,11))){
            assertEquals(divine,JudgmentDevelopment.earned(mastery,h));
            assertEquals(com.huntersandgates.families.sans.JudgmentTrialRules.Stage.ABSOLUTE_JUDGMENT,JudgmentDevelopment.divineTitle(h));
        }
        var complete=new JudgmentDevelopment.Record(16,30,40,12);
        assertEquals(divine,JudgmentDevelopment.earned(mastery,complete));
        assertEquals(com.huntersandgates.families.sans.JudgmentTrialRules.Stage.GOD_OF_JUDGMENT,JudgmentDevelopment.divineTitle(complete));
    }
}
