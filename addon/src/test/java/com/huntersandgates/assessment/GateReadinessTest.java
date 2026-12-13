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
}
