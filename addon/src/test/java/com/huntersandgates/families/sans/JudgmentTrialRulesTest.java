package com.huntersandgates.families.sans;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static com.huntersandgates.families.sans.JudgmentTrialRules.*;
import static org.junit.jupiter.api.Assertions.*;

final class JudgmentTrialRulesTest {
    @Test void nativeEntitlementAndAllTrialsAreIndependentRequirements(){
        assertTrue(mayRequestNativeJob(true,true,true,true,true,40,40,true));
        assertFalse(mayRequestNativeJob(true,true,false,true,true,100,40,true));
        assertFalse(mayRequestNativeJob(true,true,true,true,true,100,40,false));
        assertFalse(mayRequestNativeJob(true,true,true,false,true,100,40,true));
        assertFalse(mayRequestNativeJob(true,true,true,true,true,39,40,true));
        assertEquals(Stage.UNCLAIMED,stage(false,true,100,63,true,true,true,true));
        assertEquals(Stage.SOUL_WARDEN,stage(true,true,100,62,true,true,true,true));
        assertEquals(Stage.SOUL_WARDEN,stage(true,true,100,63,true,false,true,true));
        assertEquals(Stage.SOVEREIGN_OF_JUDGMENT,stage(true,true,100,63,true,true,false,true));
        assertEquals(Stage.SOVEREIGN_OF_JUDGMENT,stage(true,true,100,63,true,true,true,false));
        assertEquals(Stage.ABSOLUTE_JUDGMENT,stage(true,true,100,63,true,true,true,true));
    }
    @Test void orderedWitnessesRequireActualDistinctEvidenceAndCheckpoint(){
        UUID owner=UUID.randomUUID(),attempt=UUID.randomUUID();
        var run=new Attempt(owner,attempt);
        UUID source=UUID.randomUUID();
        assertFalse(run.accept(new Witness(owner,attempt,Chamber.COLOSSUS,Kind.BOSS_DEFEAT,source,0,"")));
        assertFalse(run.accept(new Witness(UUID.randomUUID(),attempt,Chamber.BONES,Kind.GUARDIAN_DEFEAT,source,0,"")));
        assertTrue(run.accept(new Witness(owner,attempt,Chamber.BONES,Kind.GUARDIAN_DEFEAT,source,0,"")));
        assertFalse(run.accept(new Witness(owner,attempt,Chamber.BONES,Kind.GUARDIAN_DEFEAT,source,1,"")));
        for(int i=0;i<7;i++)assertTrue(run.accept(new Witness(owner,attempt,Chamber.BONES,Kind.GUARDIAN_DEFEAT,UUID.randomUUID(),i,"")));
        for(String skill:new String[]{"bone_barrage","sans_bone_lance","sans_bone_spikes"})assertTrue(run.accept(new Witness(owner,attempt,Chamber.BONES,Kind.PAID_TECHNIQUE,UUID.randomUUID(),10,skill)));
        assertEquals(1,run.checkpoint());assertEquals(Chamber.ARSENAL,run.chamber());
        var resumed=Attempt.resume(owner,attempt,run.checkpoint());assertEquals(Chamber.ARSENAL,resumed.chamber());
        assertFalse(resumed.accept(new Witness(owner,UUID.randomUUID(),Chamber.ARSENAL,Kind.DUELIST_DEFEAT,source,20,"")));
        assertThrows(IllegalArgumentException.class,()->Attempt.resume(owner,attempt,7));
    }
}
