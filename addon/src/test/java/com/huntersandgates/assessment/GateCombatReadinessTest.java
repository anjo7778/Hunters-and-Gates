package com.huntersandgates.assessment;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GateCombatReadinessTest {
    private static final UUID KEY=UUID.fromString("e0cb33c8-00ff-4638-a4db-7cee58909137");
    private static CompoundTag observed(){
        var row=new CompoundTag();
        row.putString("gateKey",KEY.toString());
        row.putString("dungeonId","the_absolute_being");
        row.putString("soloState","SPECIAL_AUTHORIZATION_REQUIRED");
        row.putString("assessmentState","PROVISIONAL");
        row.putInt("gateRank",9);row.putInt("hunterRankScore",6);
        row.putLong("hunterPower",53704);row.putLong("playerGold",0);row.putLong("soloPermitCost",150000);
        for(String key:new String[]{"valid","dungeonExpansion","entryCompatibilityReady","soloPowerRequirement"})
            row.putBoolean(key,true);
        for(String key:new String[]{"soloAllowed","occupied","matchmaking","playerLobbyActive","playerLobbyMember","publicPartySelected"})
            row.putBoolean(key,false);
        return row;
    }
    @Test void originalAssessmentAndPermitAreUnchanged(){
        for(boolean national:new boolean[]{false,true}){
            var row=observed();row.putBoolean("nationalLevel",national);var copy=row.copy();
            assertTrue(GateCombatReadiness.candidate(row,KEY));assertEquals(copy,row);
            assertFalse(GateCombatReadiness.candidate(row,UUID.randomUUID()));
            assertFalse(GateCombatReadiness.candidate(row,null));
        }
    }
    @Test void malformedOrConflictingEvidenceFailsClosed(){
        for(var key:observed().getAllKeys()){
            if(java.util.Set.of("playerGold","soloPermitCost","assessmentState").contains(key))continue;
            var absent=observed();absent.remove(key);
            assertFalse(GateCombatReadiness.candidate(absent,KEY),key);
            var stale=observed();stale.putString(key,"");
            assertFalse(GateCombatReadiness.candidate(stale,KEY),key);
            var conflict=observed();
            if(conflict.contains(key,1)){
                conflict.putBoolean(key,!conflict.getBoolean(key));
                assertFalse(GateCombatReadiness.candidate(conflict,KEY),key);
                conflict.putByte(key,(byte)2);
                assertFalse(GateCombatReadiness.candidate(conflict,KEY),key);
            }
        }
        var lower=observed();lower.putInt("hunterRankScore",5);lower.putLong("hunterPower",Long.MAX_VALUE);
        assertFalse(GateCombatReadiness.candidate(lower,KEY));
        var other=observed();other.putString("soloState","BEYOND_S_RESTRICTED");
        assertFalse(GateCombatReadiness.candidate(other,KEY));
        var different=observed();different.putString("dungeonId","other");
        assertFalse(GateCombatReadiness.candidate(different,KEY));
    }
    @Test void conditionalAdviceCoversTheObservedDenialWithoutOfferingFreeEntry(){
        var row=observed();var copy=row.copy();
        for(int hp:new int[]{79,80})for(int mana:new int[]{0,49,50})for(int food:new int[]{17,18}){
            String message=GateCombatReadiness.advice(row,KEY,hp,100,mana,100,food);
            assertEquals(hp==80&&mana==50&&food==18,message.contains("/huntergates challenge confirm"));
            assertEquals(hp<80,message.contains("80% health"));
            assertEquals(mana<50,message.contains("50% mana"));
            assertEquals(food<18,message.contains("9 full hunger icons"));
        }
        assertEquals(copy,row);
        assertFalse(GateCombatReadiness.advice(row,KEY,Double.NaN,100,60,100,18).contains("confirm"));
        assertTrue(GateCombatReadiness.advice(row,UUID.randomUUID(),90,100,60,100,18).isEmpty());
        row.putBoolean("occupied",true);
        assertTrue(GateCombatReadiness.advice(row,KEY,90,100,60,100,18).isEmpty());
    }

    @Test void defenseCooldownsExplainRiskWithoutChangingTheNativeDecision(){
        String yes=GateCombatReadiness.advice(observed(),KEY,90,100,100,100,20);
        String no=GateCombatReadiness.advice(observed(),KEY,20,100,100,100,20);
        assertTrue(yes.contains("challenge confirm"));
        assertEquals("", GateCombatReadiness.withIronRecovery("",300,400));
        assertEquals(yes,GateCombatReadiness.withIronRecovery(yes,0,0));
        assertEquals(yes+" Consider waiting for Rebuke in 2s and Manifestation in 1s before entering.",
                GateCombatReadiness.withIronRecovery(yes,21,20));
        assertEquals(no+" Consider waiting for Manifestation in 1s before entering.",
                GateCombatReadiness.withIronRecovery(no,0,1));
        assertFalse(GateCombatReadiness.withIronRecovery(no,300,400).contains("challenge confirm"));
        assertTrue(GateCombatReadiness.withIronRecovery(yes,Integer.MAX_VALUE,0).contains("107374183s"));
    }

    @Test void privateSkillTimersNeverPromiseAnEntryOrACast(){
        assertEquals("",GateCombatReadiness.judgmentTimers(0,0,0,0,0));
        assertEquals("Skills cooling down · Gaster 12s · Gravity 1s · Shortcut 2s",
                GateCombatReadiness.judgmentTimers(240,0,1,21,0));
        assertEquals("Skills cooling down · Bones 1s · Evasion 107374183s",
                GateCombatReadiness.judgmentTimers(0,20,0,0,Integer.MAX_VALUE));
    }

    @Test void readinessUsesRealRecoveryBands(){
        assertTrue(GateCombatReadiness.prepared(80,100,50,100,18));
        for(double bad:new double[]{-1,0,Double.NaN,Double.POSITIVE_INFINITY,101}){
            assertFalse(GateCombatReadiness.prepared(bad,100,60,100,20));
            assertFalse(GateCombatReadiness.prepared(90,100,bad,100,20));
            if(bad!=101){
                assertFalse(GateCombatReadiness.prepared(90,bad,60,100,20));
                assertFalse(GateCombatReadiness.prepared(90,100,60,bad,20));
            }
        }
        assertFalse(GateCombatReadiness.prepared(79,100,60,100,18));
        assertFalse(GateCombatReadiness.prepared(80,100,49,100,18));
        assertFalse(GateCombatReadiness.prepared(80,100,50,100,17));
    }
}
