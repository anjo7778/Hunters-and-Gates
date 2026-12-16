package com.huntersandgates.society.civic;

import com.google.gson.JsonParser;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.SoloSClearance.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SMonsterDefeatTest {
    static UUID id(int n) { return new UUID(11,n); }
    static final GateKey gate = new GateKey(id(90),"minecraft:overworld");
    static final SMonsterDefeat proof = new SMonsterDefeat(id(1),id(2),id(3),0);
    private static MonsterDisasters ledger() {
        var ledger=new MonsterSocietyState(9,0).disasters();
        assertTrue(ledger.observeEscape(id(2),id(3),MonsterSocietyState.Species.INSECTOID,
                6,"Detected break",new MonsterDisasters.BlockAnchor(8,64,8),0));
        assertTrue(ledger.witness(id(2),0));
        return ledger;
    }
    private static MonsterDisasters.Incident casualty() {
        var ledger=ledger();
        assertTrue(ledger.confirmDeath(id(2),id(3),1));
        return ledger.incident(id(2)).orElseThrow();
    }
    private static CivicState state(boolean player) {
        var state=new CivicState();
        state.observe(id(1),player,"Hunter",0,"E",CivicState.LicenseStatus.ACTIVE,0);
        return state;
    }
    @Test void aReopenedBreakRequiresFreshEvidenceAndMustAllowANewDefeat() {
        var world=new MonsterSocietyState(9,0);
        var ledger=world.disasters();
        var anchor=new MonsterDisasters.BlockAnchor(8,64,8);
        var s=state(true);
        assertTrue(ledger.observeEscape(id(2),id(3),MonsterSocietyState.Species.INSECTOID,
                6,"Detected break",anchor,0));
        assertTrue(ledger.witness(id(2),0));
        assertTrue(ledger.confirmDeath(id(2),id(3),1));
        assertTrue(s.recordSDefeat(proof,true,ledger.incident(id(2)).orElseThrow()));
        assertEquals(Action.ELIGIBLE_ONCE,s.reviewSoloS(id(1),gate,6,List.of(),ledger).action());
        ledger.refresh(world,1);
        assertTrue(ledger.response(id(2),List.of(),true,1));
        ledger.refresh(world,4);
        assertTrue(ledger.observeEscape(id(2),id(5),MonsterSocietyState.Species.INSECTOID,
                6,"Detected break",anchor,5));
        ledger=MonsterSocietyState.decode(world.encode()).disasters();
        var current=ledger.incident(id(2)).orElseThrow();
        assertTrue(current.civilEpisode()>proof.episode());
        s=CivicState.fromJson(s.toJson());
        assertEquals(Action.DENY,s.reviewSoloS(id(1),gate,6,List.of(),ledger).action());
        var before=s.toJson();
        var fresh=new SMonsterDefeat(id(1),id(2),id(5),current.civilEpisode());
        assertFalse(s.recordSDefeat(fresh,true,current));
        assertTrue(ledger.confirmDeath(id(2),id(5),6));
        assertFalse(s.recordSDefeat(proof,true,current));
        assertFalse(s.recordSDefeat(fresh,false,current));
        assertEquals(before,s.toJson());
        assertTrue(s.recordSDefeat(fresh,true,current),"The new confirmed defeat must replace the expired episode.");
        var saved=s.toJson();
        s=CivicState.fromJson(saved);
        assertEquals(Action.ELIGIBLE_ONCE,s.reviewSoloS(id(1),gate,6,List.of(),ledger).action());
        assertFalse(s.recordSDefeat(fresh,true,current));
        assertFalse(s.recordSDefeat(proof,true,current));
        assertEquals(saved,s.toJson());
    }
    @Test void onlyACorroboratedExpiredEpisodeCanRotateTheNpcReceiptAcrossIncidents() {
        var ecology=new MonsterSocietyState(9,0);
        var ledger=ecology.disasters();
        var anchor=new MonsterDisasters.BlockAnchor(8,64,8);
        var s=state(false);
        var fresh=new SMonsterDefeat(id(1),id(10),id(11),0);
        for (var defeat:List.of(proof,fresh)) {
            assertTrue(ledger.observeEscape(defeat.incident(),defeat.creature(),MonsterSocietyState.Species.INSECTOID,
                    6,"Detected break",anchor,0));
            assertTrue(ledger.witness(defeat.incident(),0));
        }
        assertTrue(ledger.confirmDeath(id(2),id(3),1));
        assertTrue(s.recordLiveSDefeat(proof,false,ledger));
        String before=s.toJson();
        assertFalse(s.recordLiveSDefeat(fresh,false,ledger));
        assertTrue(ledger.confirmDeath(id(10),id(11),2));
        assertFalse(s.recordLiveSDefeat(fresh,false,ledger));
        assertEquals(before,s.toJson());
        ledger.refresh(ecology,2);
        assertTrue(ledger.response(id(2),List.of(),true,2));
        ledger.refresh(ecology,5);
        assertTrue(ledger.observeEscape(id(2),id(5),MonsterSocietyState.Species.INSECTOID,
                6,"Detected break",anchor,6));
        assertFalse(s.recordSDefeat(fresh,false,ledger.incident(id(10)).orElseThrow()));
        assertFalse(s.recordLiveSDefeat(fresh,false,null));
        assertFalse(s.recordLiveSDefeat(proof,false,ledger));
        assertEquals(before,s.toJson());
        assertTrue(ledger.observeEscape(id(10),id(12),MonsterSocietyState.Species.INSECTOID,
                6,"Detected break",anchor,7));
        assertTrue(ledger.confirmDeath(id(10),id(12),8));
        var next=new SMonsterDefeat(id(1),id(10),id(12),ledger.incident(id(10)).orElseThrow().civilEpisode());
        assertTrue(s.recordLiveSDefeat(next,false,ledger));
        s=CivicState.fromJson(s.toJson());
        assertEquals(1,JsonParser.parseString(s.toJson()).getAsJsonObject().getAsJsonArray("sDefeats").size());
        assertFalse(s.recordLiveSDefeat(next,false,ledger));
        assertFalse(s.recordLiveSDefeat(proof,false,ledger));
        var decision=s.reviewSoloS(id(1),gate,6,List.of(),ledger);
        assertEquals(Action.ELIGIBLE_ONCE,decision.action());
        assertEquals(0,decision.credited());
    }
    @Test void gateRankIsNotAnIndividualRank() {
        var tag=new CompoundTag();
        tag.putInt("hs_gate_break_rank",6);
        assertFalse(SMonsterDefeat.explicitS(tag));
        tag.putString("slr_procedural_rank","S");
        assertTrue(SMonsterDefeat.explicitS(tag));
        tag.putInt("slr_entity_rank",5);
        assertFalse(SMonsterDefeat.explicitS(tag));
        tag.putString("slr_entity_rank","SS");
        assertFalse(SMonsterDefeat.explicitS(tag));
        tag.putString("slr_entity_rank","S");
        assertTrue(SMonsterDefeat.explicitS(tag));
        tag.putDouble("slr_entity_rank",6.8);
        assertFalse(SMonsterDefeat.explicitS(tag));
        tag.putInt("slr_entity_rank",6);
        assertTrue(SMonsterDefeat.explicitS(tag));
    }
    @Test void playerAndNpcHaveSameFirstPermitAndNoUnplayedClear() {
        for (boolean player:List.of(true,false)) {
            var s=state(player);
            var old=s.toJson();
            assertEquals(Action.DENY,s.reviewSoloS(id(1),gate,6,List.of()).action());
            assertFalse(s.recordSDefeat(proof,!player,casualty()));
            assertEquals(old,s.toJson());
            assertTrue(s.recordSDefeat(proof,player,casualty()));
            var saved=s.toJson();
            var loaded=CivicState.fromJson(saved);
            assertEquals(saved,loaded.toJson());
            assertEquals(Action.DENY,loaded.reviewSoloS(id(1),gate,6,List.of()).action());
            var world=ledger();
            assertEquals(Action.DENY,loaded.reviewSoloS(id(1),gate,6,List.of(),world).action());
            assertTrue(world.confirmDeath(id(2),id(3),1));
            var d=loaded.reviewSoloS(id(1),gate,6,List.of(),world);
            assertEquals(Action.ELIGIBLE_ONCE,d.action());
            assertEquals(0,d.credited());
            assertEquals(List.of(new Considered(Route.S_MONSTER_DEFEAT,Finding.ACCEPTED)),d.considered());
            assertFalse(loaded.recordSDefeat(proof,player,casualty()));
            assertEquals(Action.DENY,loaded.reviewSoloS(id(1),gate,5,List.of()).action());
            assertEquals(saved,loaded.toJson());
            loaded.observe(id(1),player,"Hunter",0,"E",CivicState.LicenseStatus.SUSPENDED,1);
            assertEquals(Action.DENY,loaded.reviewSoloS(id(1),gate,6,List.of(),world).action());
        }
    }
    @Test void cannotReuseTheSameCasualtyForAnotherHunter() {
        var s=state(true);
        assertTrue(s.recordSDefeat(proof,true,casualty()));
        s=CivicState.fromJson(s.toJson());
        s.observe(id(4),false,"Other",0,"S",CivicState.LicenseStatus.ACTIVE,1);
        assertFalse(s.recordSDefeat(new SMonsterDefeat(id(4),id(2),id(3),0),false,casualty()));
        assertEquals(Action.DENY,s.reviewSoloS(id(4),gate,6,List.of()).action());
    }
    @Test void existingSoloHistorySurvivesWithoutAwardingAnyNewClear() {
        var s=state(true);
        var clear=new Outcome(id(1),id(77),gate,6,List.of(id(1)),true,true,true);
        assertTrue(s.recordSoloS(clear));
        var old=s.toJson();
        assertEquals(5,JsonParser.parseString(old).getAsJsonObject().get("schema").getAsInt());
        s=CivicState.fromJson(old);
        assertEquals(old,s.toJson());
        assertTrue(s.recordSDefeat(proof,true,casualty()));
        s=CivicState.fromJson(s.toJson());
        assertFalse(s.recordSoloS(clear));
        assertEquals(1,s.reviewSoloS(id(1),gate,6,List.of()).credited());
        assertEquals(Action.PROVISIONAL,s.reviewSoloS(id(1),gate,6,List.of()).action());
    }
    @Test void rejectsUnboundDuplicatedAndIncompleteRecords() {
        var s=state(true);
        assertTrue(s.recordSDefeat(proof,true,casualty()));
        var root=JsonParser.parseString(s.toJson()).getAsJsonObject();
        assertEquals(6,root.get("schema").getAsInt());
        var rows=root.getAsJsonArray("sDefeats");
        assertTrue(rows.get(0).toString().length()+1<=192);
        for(String name:List.of("hunter","incident","creature","episode")) {
            var bad=root.deepCopy();
            bad.getAsJsonArray("sDefeats").get(0).getAsJsonObject().remove(name);
            assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(bad.toString()));
        }
        var unknown=root.deepCopy();
        unknown.getAsJsonArray("sDefeats").get(0).getAsJsonObject().addProperty("hunter",id(40).toString());
        assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(unknown.toString()));
        rows.add(rows.get(0).deepCopy());
        assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(root.toString()));
    }
    @Test void trackedMobIsInsufficientUntilMatchingDeathAndEpisode() {
        var s=state(true);
        var old=s.toJson();
        var ledger=ledger();
        var incident=ledger.incident(id(2)).orElseThrow();
        assertFalse(s.recordSDefeat(proof,true,incident));
        assertTrue(ledger.confirmDeath(id(2),id(3),1));
        assertFalse(s.recordSDefeat(new SMonsterDefeat(id(1),id(2),id(3),1),true,incident));
        assertFalse(s.recordSDefeat(new SMonsterDefeat(id(1),id(8),id(3),0),true,incident));
        assertFalse(s.recordSDefeat(new SMonsterDefeat(id(1),id(2),id(8),0),true,incident));
        assertEquals(old,s.toJson());
        assertTrue(s.recordSDefeat(proof,true,incident));
        assertFalse(s.recordSDefeat(proof,true,incident));
    }
    @Test void aLostLedgerCannotBlockOtherEvidenceOrRecreateADeath() {
        var state=state(true);
        state.conceal(id(1),true);
        var world=ledger();
        assertTrue(world.confirmDeath(id(2),id(3),1));
        assertTrue(state.recordSDefeat(proof,true,world.incident(id(2)).orElseThrow()));
        var old=state.toJson();
        var approved=state.reviewSoloS(id(1),gate,6,List.of(new Achievement(id(1),Route.SOLO_A_CLEAR,true)),null);
        assertEquals(Action.ELIGIBLE_ONCE,approved.action());
        assertEquals(0,approved.credited());
        assertEquals(List.of(new Considered(Route.S_MONSTER_DEFEAT,Finding.UNVERIFIED),
                new Considered(Route.SOLO_A_CLEAR,Finding.ACCEPTED)),approved.considered());
        assertEquals(Action.DENY,state.reviewSoloS(id(1),gate,6,List.of(),ledger()).action());
        assertEquals(Action.ELIGIBLE_ONCE,state.reviewSoloS(id(1),gate,6,List.of(),world).action());
        assertEquals(old,state.toJson());
    }
}
