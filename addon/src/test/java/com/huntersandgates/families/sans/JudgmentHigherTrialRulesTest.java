package com.huntersandgates.families.sans;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;
import static com.huntersandgates.families.sans.JudgmentTrialRules.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pure witness/state checks. These do not claim a native paid encounter playthrough. */
final class JudgmentHigherTrialRulesTest {
    private static final class Run {
        final UUID owner=UUID.randomUUID(),id=UUID.randomUUID();
        Attempt proof;long tick;
        Run(Trial trial,int room){proof=Attempt.resume(owner,id,trial,room);}
        UUID emit(Kind kind,String detail){var source=UUID.randomUUID();emit(kind,source,detail);return source;}
        void emit(Kind kind,UUID source,String detail){tick+=21;assertTrue(proof.accept(new Witness(owner,id,proof.chamber(),kind,source,tick,detail)));}
        void combat(int count){for(int i=0;i<count;i++)assertTrue(proof.accept(new Witness(owner,id,proof.chamber(),Kind.ACTIVE_TICK,null,++tick,"")));}
        void next(){proof=proof.continueAfterCheckpoint();}
        void boss(){var boss=UUID.randomUUID();for(int phase=1;phase<=3;phase++)emit(Kind.BOSS_PHASE,boss,"phase_"+phase);emit(Kind.BOSS_DEFEAT,boss,"");}
    }

    @Test void authorityRestraintNeedsProtectedIntervalsTimeAndMixedDamageBeforeDefeat(){
        var r=new Run(Trial.AUTHORITY,0);
        r.emit(Kind.ROOT_OUTCOME,"sans_bone_lance:bone");r.emit(Kind.ROOT_OUTCOME,"gaster_blaster:blaster");
        for(int i=0;i<4;i++)r.emit(Kind.GUARDIAN_DEFEAT,"");
        r.combat(1200);
        assertEquals(Chamber.RESTRAINT,r.proof.chamber());
        r.emit(Kind.SANCTUARY,"protected_interval");
        assertEquals(Chamber.RESTRAINT,r.proof.chamber());
        r.emit(Kind.SANCTUARY,"protected_interval");
        assertEquals(Chamber.RESISTANCE,r.proof.chamber());
        assertTrue(r.proof.advancedFrom(0));
        assertEquals(4,chamberCount(Trial.AUTHORITY));
    }

    @Test void ascensionKeepsThreeAdvancedRootsAcrossRoomsAndDoesNotDemandFourInFinale(){
        var r=new Run(Trial.ASCENSION,0);
        UUID first=r.emit(Kind.ATTEMPT_ROOT,"sans_gaster_colossus:blaster");
        r.emit(Kind.ATTEMPT_ROOT,"sans_bone_storm:bone");
        for(int i=0;i<3;i++)r.emit(Kind.MELEE_HIT,"native_melee");
        for(int i=0;i<3;i++)r.emit(Kind.FORMATION_OUTCOME,"gaster_wall");
        var body=UUID.randomUUID();for(int i=0;i<3;i++)r.emit(Kind.COLOSSUS_OUTCOME,body.toString());
        r.combat(1200);
        for(int i=1;i<=3;i++)r.emit(Kind.WAVE_CLEAR,"wave_"+i);
        assertTrue(r.proof.advancedFrom(0));r.next();
        assertEquals(Chamber.RESISTANCE,r.proof.chamber());
        assertEquals(2,r.proof.attemptRootCount());assertEquals(2,r.proof.attemptBranchCount());
        assertFalse(r.proof.accept(new Witness(r.owner,r.id,Chamber.RESISTANCE,Kind.ATTEMPT_ROOT,first,r.tick+21,"sans_soul_drain:soul")),"Replayed source cannot become another root in a later room");
        r.emit(Kind.ATTEMPT_ROOT,"sans_soul_drain:soul");
        for(int i=0;i<3;i++)r.emit(Kind.SOUL_OUTCOME,"sans_soul_impact");
        for(int i=0;i<3;i++)r.emit(Kind.SAFE_EVASION,"shortcut");
        for(int i=0;i<2;i++)r.emit(Kind.WOUND_HEAL,"sans_soul_restoration");
        r.combat(1200);for(int i=0;i<3;i++)r.emit(Kind.GUARDIAN_DEFEAT,"");
        assertTrue(r.proof.advancedFrom(1));r.next();
        assertEquals(Chamber.COLOSSUS,r.proof.chamber());
        assertEquals(3,r.proof.attemptRootCount());assertEquals(0,r.proof.rootCount());
        r.combat(1200);r.boss();
        assertTrue(r.proof.complete(),"Three earned advanced roots across the continuous attempt satisfy the written design");
    }

    @Test void resumedFinalRoomCannotRecreateLostWholeAttemptEvidence(){
        var r=new Run(Trial.ASCENSION,2);r.combat(1200);r.boss();
        assertFalse(r.proof.complete());
        r.emit(Kind.ATTEMPT_ROOT,"sans_bone_storm:bone");r.emit(Kind.ATTEMPT_ROOT,"sans_bone_fortress:bone");
        r.emit(Kind.ATTEMPT_ROOT,"sans_bone_cage:bone");
        assertFalse(r.proof.complete(),"Three roots from only one branch are insufficient");
        r.emit(Kind.ATTEMPT_ROOT,"sans_gaster_colossus:blaster");assertTrue(r.proof.complete());
    }

    @Test void authorityResistanceAndAscensionResistanceHaveDistinctRequirements(){
        var authority=new Run(Trial.AUTHORITY,1);
        for(int i=0;i<3;i++)authority.emit(Kind.SOUL_OUTCOME,"sans_soul_impact");
        authority.combat(1200);for(int i=0;i<3;i++)authority.emit(Kind.GUARDIAN_DEFEAT,"");
        assertEquals(Chamber.RESISTANCE,authority.proof.chamber());
        assertFalse(authority.proof.accept(new Witness(authority.owner,authority.id,Chamber.RESISTANCE,Kind.ROOT_OUTCOME,
                UUID.randomUUID(),authority.tick+21,"sans_soul_crush:soul")),"A second soul hit cannot replace damage from another branch");
        for(int i=0;i<3;i++)authority.emit(Kind.ROOT_OUTCOME,"sans_bone_lance:bone");
        assertEquals(Chamber.COORDINATION,authority.proof.chamber());
        var ascension=new Run(Trial.ASCENSION,1);
        for(int i=0;i<3;i++)ascension.emit(Kind.SOUL_OUTCOME,"sans_soul_impact");
        for(int i=0;i<3;i++)ascension.emit(Kind.SAFE_EVASION,"shortcut");
        ascension.combat(1200);for(int i=0;i<3;i++)ascension.emit(Kind.GUARDIAN_DEFEAT,"");
        assertEquals(Chamber.RESISTANCE,ascension.proof.chamber());
        ascension.emit(Kind.WOUND_HEAL,"sans_soul_restoration");assertEquals(Chamber.RESISTANCE,ascension.proof.chamber());
        ascension.emit(Kind.WOUND_HEAL,"sans_soul_restoration");assertEquals(Chamber.COLOSSUS,ascension.proof.chamber());
    }

    @Test void tenMinuteDeadlineIncludesTransitionsAndRejectsClockRollback(){
        assertTrue(withinAttempt(Trial.ASCENSION,400,12399));
        assertFalse(withinAttempt(Trial.ASCENSION,400,12400));
        assertFalse(withinAttempt(Trial.ASCENSION,400,399));
        assertFalse(withinAttempt(Trial.AUTHORITY,400,399));
        assertTrue(withinAttempt(Trial.AUTHORITY,400,12400));
    }

    @Test void completionRetainsTheActualFinalWitnessTimeForDeadlineSettlement(){
        var r=new Run(Trial.ASCENSION,2);
        r.emit(Kind.ATTEMPT_ROOT,"sans_bone_storm:bone");r.emit(Kind.ATTEMPT_ROOT,"sans_blaster_wall:blaster");
        r.emit(Kind.ATTEMPT_ROOT,"sans_gaster_colossus:blaster");r.combat(1200);
        assertEquals(-1,r.proof.completedAt());
        r.tick=11915;r.boss();
        assertEquals(11999,r.proof.completedAt());
        assertTrue(withinAttempt(Trial.ASCENSION,0,r.proof.completedAt()),"A final native defeat before the deadline may settle on the next server tick");
    }

    @Test void interruptedContinuousAttemptsPreserveOnlyPreviouslyEarnedCertificates(){
        UUID owner=UUID.randomUUID(),attempt=UUID.randomUUID();
        for(var trial:new Trial[]{Trial.AUTHORITY,Trial.ASCENSION}){
            int prior=trial==Trial.AUTHORITY?3:7;
            var state=new JudgmentTrialProgress(owner,prior,trial,attempt,1);
            var restored=JudgmentTrialProgress.decode(owner,state.encode()).orElseThrow().afterInterruption();
            assertEquals(prior,restored.certificateMask());assertNull(restored.attempt());assertNull(restored.activeTrial());
            assertEquals(0,restored.chambers());assertFalse(restored.certified(trial));
        }
    }
}
