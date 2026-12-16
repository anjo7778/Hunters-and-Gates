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

    @Test void standardDenialAndOccupiedGateGiveDistinctAdvice() {
        var tag=snapshot(false,104);
        tag.putBoolean("entryCompatibilityReady",true);
        tag.putBoolean("occupied",false);
        var denied=GateReadiness.describe(tag,100,100,100,100,false);
        assertTrue(denied.contains("Your native power is 104 (provisional band E). Your licence is separate."));
        assertTrue(denied.contains("Standard solo entry is unavailable."));
        tag.putBoolean("occupied",true);
        var occupied=GateReadiness.describe(tag,100,100,100,100,false);
        assertFalse(occupied.contains("Standard solo entry is unavailable."));
        assertTrue(occupied.contains("Solo entry is unavailable. Check the current raid and its joining rules."));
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

    private static CompoundTag publicGroup() {
        // GateEntryManager fields in 16682196884, with the private roster omitted.
        var tag=snapshot(false,53704);
        tag.putBoolean("entryCompatibilityReady",true);
        tag.putBoolean("occupied",false);
        tag.putBoolean("playerLobbyActive",false);
        tag.putInt("publicMinimumHunters",8);
        tag.putInt("availableIndependentHunters",4);
        return tag;
    }

    @Test void publicPoolIsNotAReadyTeamOrAnEntryRight() {
        var tag=publicGroup();
        tag.putInt("publicMinimumHunters",2);
        tag.putInt("availableIndependentHunters",400);
        tag.putLong("partyPower",1510);
        tag.putLong("targetPower",2100);
        tag.putBoolean("publicPartyReady",false);
        tag.putBoolean("publicPartySelected",false);
        tag.putBoolean("matchmaking",false);
        var original=tag.copy();
        var result=GateReadiness.describe(tag,90,100,50,100,false,true).toString();
        assertEquals(original,tag);
        assertTrue(result.contains("No suitable team")&&result.contains("No helpers are reserved"));
        assertFalse(result.contains("1510")||result.contains("2100"));
        assertFalse(GateReadiness.describe(tag,90,100,50,100,false,false).toString().contains("suitable team"));
        tag.putBoolean("matchmaking",true);
        result=GateReadiness.describe(tag,90,100,50,100,false,true).toString();
        assertTrue(result.contains("is searching")&&!result.contains("Check matchmaking"));
        tag.putBoolean("matchmaking",false);
        tag.putBoolean("publicPartyReady",true);
        tag.putBoolean("publicPartySelected",true);
        result=GateReadiness.describe(tag,90,100,50,100,false,true).toString();
        assertTrue(result.contains("Review the roster")&&result.contains("unavailable"));
        assertFalse(result.contains("No helpers")||result.contains("check passed"));
        tag.putByte("publicPartySelected",(byte)2);
        assertFalse(GateReadiness.describe(tag,90,100,50,100,false,true).toString().contains("Review the roster"));
    }

    @Test void realStaffingGapDoesNotCreatePartyOrSoloAuthority() {
        var tag=publicGroup();
        var before=tag.copy();
        var report=GateReadiness.describe(tag,120,124,19000,20800,true,true).toString();
        assertEquals(before,tag);
        assertTrue(report.contains("4 more helpers") && report.contains("unavailable"));
        assertFalse(report.contains("check passed") || report.contains("hidden"));
        tag.putInt("availableIndependentHunters",7);
        assertTrue(GateReadiness.describe(tag,90,100,50,100,false,true).toString().contains("1 more helper."));
        tag.putInt("availableIndependentHunters",8);
        report=GateReadiness.describe(tag,120,124,19000,20800,true,true).toString();
        assertTrue(report.contains("No helpers are reserved") && report.contains("unavailable"));
        assertFalse(report.contains("check passed"));
    }

    @Test void partyCountsRequirePersonalPermissionAndACompatibleUnoccupiedGate() {
        var tag=publicGroup();
        assertFalse(GateReadiness.describe(tag,90,100,50,100,false,false).toString().contains("helpers"));
        for (String key : java.util.List.of("entryCompatibilityReady","occupied","playerLobbyActive",
                "availableIndependentHunters","publicMinimumHunters")) {
            var bad=tag.copy();
            bad.remove(key);
            assertFalse(GateReadiness.describe(bad,90,100,50,100,false,true).toString().contains("helpers"));
            bad.putLong(key,4);
            assertFalse(GateReadiness.describe(bad,90,100,50,100,false,true).toString().contains("helpers"));
        }
        tag.putBoolean("playerLobbyActive",true);
        var lobby=GateReadiness.describe(tag,90,100,50,100,false,true).toString();
        assertTrue(lobby.contains("player lobby") && !lobby.contains("helpers"));
        tag.putBoolean("occupied",true);
        assertFalse(GateReadiness.describe(tag,90,100,50,100,false,true).toString().contains("player lobby"));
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
    @Test void associationAdviceSeparatesPaidNativeChoiceFromExceptionalClearance() {
        var tag=snapshot(false,4000);
        tag.putBoolean("soloPermitAvailable",true);
        tag.putBoolean("soloPermitAffordable",true);
        tag.putLong("soloPermitCost",123L);
        assertTrue(GateReadiness.describe(tag,100,100,100,100,false,true).stream().anyMatch(s->s.contains("123 gold")));
        var lines=GateReadiness.describe(tag,100,100,100,100,false,true,true);
        assertFalse(lines.stream().anyMatch(s->s.contains("123 gold")));
        tag.putBoolean("soloAllowed",true);
        assertTrue(GateReadiness.describe(tag,100,100,100,100,false,true,true).stream()
                .anyMatch(s->s.contains("Association approval is separate")));
        tag.putBoolean("soloPowerRequirement",false);
        assertTrue(GateReadiness.describe(tag,100,100,100,100,false,true,true).stream()
                .anyMatch(s->s.contains("cannot be verified")));
    }
}
