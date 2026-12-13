package com.huntersandgates.assessment;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class GateReadinessTest {
    private static CompoundTag snapshot(boolean allowed, long power) {
        var tag=new CompoundTag();
        tag.putBoolean("valid",true);
        tag.putLong("hunterPower",power);
        tag.putBoolean("soloAllowed",allowed);
        tag.putBoolean("soloPowerRequirement",true);
        tag.putString("soloReason","hidden test secret");
        return tag;
    }

    @Test void neitherAuthorityNorPowerOverridesDenial() {
        var tag=snapshot(false,Long.MAX_VALUE);
        var original=tag.copy();
        var advice=GateReadiness.describe(tag,20,100,10,100,true).toString();
        assertEquals(original,tag);
        assertTrue(advice.contains("unavailable") && advice.contains("band X") && advice.contains("Divine"));
        assertTrue(advice.contains("Recover health") && advice.contains("below half"));
        assertFalse(advice.contains("secret"));
    }

    @Test void aLowRatingCannotOverrideANativePass() {
        var tag=snapshot(true,1);
        assertTrue(GateReadiness.describe(tag,80,100,50,100,false).toString().contains("check passed"));
        tag.putBoolean("soloPowerRequirement",false);
        var result=GateReadiness.describe(tag,Double.NaN,100,0,0,false).toString();
        assertTrue(result.contains("disabled") && result.contains("uncertain"));
    }

    @Test void partialOrMalformedSnapshotNeverInventsAPass() {
        var tag=snapshot(true,42140);
        tag.putByte("soloAllowed",(byte)2);
        assertEquals(1,GateReadiness.describe(tag,80,100,50,100,false).size());
        tag.putBoolean("soloAllowed",true);
        tag.putDouble("hunterPower",42140);
        assertEquals(1,GateReadiness.describe(tag,80,100,50,100,false).size());
    }

    @Test void aProvisionalGodGateMustKeepCombatAndPermitEvidenceSeparate() {
        // Fields from 16677792600. Omit private roster, boss and numeric target.
        var tag=snapshot(false,53704);
        tag.putString("assessmentState","PROVISIONAL");
        tag.putBoolean("soloPermitAvailable",true);
        tag.putLong("soloPermitCost",150000);
        tag.putBoolean("soloPermitAffordable",false);
        tag.putString("bossTranslationKey","hidden boss");
        tag.putLong("targetPower",90000);
        var original=tag.copy();
        var result=GateReadiness.describe(tag,120,124,19000,20800,true).toString();
        assertEquals(original,tag);
        assertTrue(result.contains("provisional") && result.contains("unseen threats") && result.contains("unavailable"));
        assertTrue(result.contains("150000 gold") && result.contains("cannot currently afford"));
        assertFalse(result.contains("check passed") || result.contains("hidden") || result.contains("90000"));
        tag.putBoolean("soloPermitAffordable",true);
        result=GateReadiness.describe(tag,120,124,19000,20800,true).toString();
        assertTrue(result.contains("Confirm eligibility") && result.contains("unavailable"));
        tag.putByte("soloPermitAvailable",(byte)2);
        assertFalse(GateReadiness.describe(tag,120,124,19000,20800,true).toString().contains("150000"));
    }

    @Test void aSoloPowerPassCannotOverrideOccupancyOrProviderFailure() {
        var tag=snapshot(true,1000000);
        tag.putBoolean("occupied",true);
        var busy=GateReadiness.describe(tag,100,100,100,100,true).toString();
        assertTrue(busy.contains("joining rules") && !busy.contains("check passed"));
        tag.putBoolean("entryCompatibilityReady",false);
        var blocked=GateReadiness.describe(tag,100,100,100,100,true).toString();
        assertTrue(blocked.contains("compatibility") && !blocked.contains("check passed"));
        tag.putByte("entryCompatibilityReady",(byte)2);
        assertEquals(blocked,GateReadiness.describe(tag,100,100,100,100,true).toString());
    }
}
