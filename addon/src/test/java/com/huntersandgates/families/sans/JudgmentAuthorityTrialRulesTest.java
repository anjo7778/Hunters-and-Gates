package com.huntersandgates.families.sans;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.families.sans.JudgmentTrialRules.*;
import static org.junit.jupiter.api.Assertions.*;

final class JudgmentAuthorityTrialRulesTest {
    private static boolean witness(Attempt proof,Kind kind,long tick,String detail,UUID target){
        return proof.accept(new Witness(proof.owner(),proof.id(),proof.chamber(),kind,UUID.randomUUID(),tick,detail,target));
    }
    private static void time(Attempt proof,int count){
        for(int i=0;i<count;i++)assertTrue(witness(proof,Kind.ACTIVE_TICK,i,"",null));
    }
    private static Attempt partial(){return Attempt.partial(UUID.randomUUID(),UUID.randomUUID());}
    private static void pairsAndGuards(Attempt proof,UUID[] targets){
        assertTrue(witness(proof,Kind.GUARD,600,"native_guard",targets[0]));
        assertTrue(witness(proof,Kind.GUARD,620,"native_guard",targets[1]));
        assertTrue(witness(proof,Kind.ATTUNED_STRIKE,640,"sans_soul_impact",targets[0]));
        assertTrue(witness(proof,Kind.ATTUNED_STRIKE,660,"sans_soul_crush",targets[1]));
        assertTrue(witness(proof,Kind.ATTUNED_STRIKE,680,"sans_soul_impact",targets[2]));
    }
    @Test void partialRequiresDistinctActualPairsGuardsCombatTimeAndTheFinalNativeDefeat(){
        var proof=partial();var targets=new UUID[]{UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID()};
        time(proof,600);pairsAndGuards(proof,targets);assertTrue(proof.objectivesBeforeDefeat());assertFalse(proof.complete());
        for(int i=0;i<2;i++)assertTrue(witness(proof,Kind.GUARDIAN_DEFEAT,700+i,"",targets[i]));
        assertFalse(proof.complete());
        UUID finalEvent=UUID.randomUUID();
        assertTrue(proof.accept(new Witness(proof.owner(),proof.id(),Chamber.ATTUNEMENT,Kind.GUARDIAN_DEFEAT,finalEvent,702,"",targets[2])));
        assertTrue(proof.complete());assertTrue(proof.advancedFrom(0));
        assertEquals(Chamber.ATTUNEMENT,proof.completion().chamber());assertEquals(Kind.GUARDIAN_DEFEAT,proof.completion().kind());
        assertEquals(finalEvent,proof.completion().source());assertEquals(targets[2],proof.completion().target());
        // Legacy AUTHORITY bit and four-room checkpoint cannot be projected from the one-room Partial proof.
        var old=new JudgmentTrialProgress(proof.owner(),3,JudgmentTrialProgress.Trial.AUTHORITY,proof.id(),0);
        assertTrue(old.advance(proof).isEmpty());assertEquals(4,JudgmentTrialProgress.Trial.AUTHORITY.bit());
    }
    @Test void idleTicksDuplicateTargetsDisplacementAndWrongAttemptCannotCompletePartial(){
        var proof=partial();UUID target=UUID.randomUUID();time(proof,599);
        assertFalse(proof.accept(new Witness(proof.owner(),UUID.randomUUID(),Chamber.ATTUNEMENT,Kind.GUARD,UUID.randomUUID(),600,"",target)));
        assertFalse(witness(proof,Kind.ATTUNED_STRIKE,600,"sans_soul_levitation",target));
        assertTrue(witness(proof,Kind.ATTUNED_STRIKE,600,"sans_soul_impact",target));
        assertFalse(witness(proof,Kind.ATTUNED_STRIKE,601,"sans_soul_crush",UUID.randomUUID()));
        assertFalse(witness(proof,Kind.ATTUNED_STRIKE,620,"sans_soul_crush",target));
        assertFalse(witness(proof,Kind.PAID_TECHNIQUE,621,"sans_bone_lance",target));
        assertFalse(proof.objectivesBeforeDefeat());assertFalse(proof.complete());
    }
    @Test void fullAuthorityKeepsItsOriginalFourDistinctRoomsAndSeparateObjectives(){
        var owner=UUID.randomUUID();var attempt=UUID.randomUUID();
        assertEquals(4,chamberCount(JudgmentTrialProgress.Trial.AUTHORITY));
        var restraint=Attempt.resume(owner,attempt,JudgmentTrialProgress.Trial.AUTHORITY,0);
        assertEquals(Chamber.RESTRAINT,restraint.chamber());time(restraint,1200);
        assertTrue(witness(restraint,Kind.ROOT_OUTCOME,1200,"sans_bone_lance:bone",UUID.randomUUID()));
        assertTrue(witness(restraint,Kind.ROOT_OUTCOME,1220,"sans_soul_impact:soul",UUID.randomUUID()));
        assertTrue(witness(restraint,Kind.SANCTUARY,1240,"native_protected_interval",UUID.randomUUID()));
        assertFalse(restraint.objectivesBeforeDefeat());
        assertTrue(witness(restraint,Kind.SANCTUARY,1260,"native_protected_interval",UUID.randomUUID()));
        assertTrue(restraint.objectivesBeforeDefeat());
        for(int i=0;i<4;i++)assertTrue(witness(restraint,Kind.GUARDIAN_DEFEAT,1261+i,"",UUID.randomUUID()));
        assertTrue(restraint.advancedFrom(0));assertFalse(restraint.complete());
        assertEquals(Chamber.RESISTANCE,restraint.chamber());
        assertEquals(Chamber.COORDINATION,Attempt.resume(owner,attempt,JudgmentTrialProgress.Trial.AUTHORITY,2).chamber());
        var finale=Attempt.resume(owner,attempt,JudgmentTrialProgress.Trial.AUTHORITY,3);
        assertEquals(Chamber.COLOSSUS,finale.chamber());
        assertFalse(witness(finale,Kind.BOSS_DEFEAT,2000,"",UUID.randomUUID()));
    }
}
