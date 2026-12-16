package com.huntersandgates.society.gate;

import com.google.gson.JsonParser;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.SoloSClearance.*;
import com.huntersandgates.society.raid.GateRaidRoster.*;
import static com.huntersandgates.society.gate.GateClearance.*;
import static com.huntersandgates.society.gate.GateClearanceTest.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.io.*;
import net.minecraft.nbt.*;

class SoloApplicationTest {
    private Plan solo(boolean player,int site){
        return solo(id(1), player, site);
    }
    private Plan solo(UUID hunter, boolean player, int site) {
        var m = new Member(new Hunter(hunter, Rank.E, true, true, true, false), player, 0, 0, null);
        return new Plan(id(site), "minecraft:overworld", Gate.S, hunter, GateClearance.Route.SOLO, null, "public", List.of(m));
    }
    private static CompoundTag reload(CompoundTag tag) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, bytes);
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.create(65536));
    }

    /** Native player origin and session, with a controlled career delta supplied by the test. */
    private static Outcome playerClear(UUID hunter, UUID gate, UUID raid) throws IOException {
        var session = new CompoundTag();
        session.putUUID("hs_active_gate", gate);
        session.putInt("hs_active_gate_rank", 6);
        session.putBoolean("hs_active_gate_entered", true);
        session.putUUID("hs_active_gate_party_id", raid);
        session.putString("hs_active_gate_party_type", "SOLO");
        var occupancy = new CompoundTag();
        occupancy.putBoolean("hs_raid_occupied", true);
        occupancy.putBoolean("hs_raid_ever_multiplayer", false);
        occupancy.putString("hs_raid_party_type", "SOLO");
        occupancy.putUUID("hs_raid_party_id", raid);
        occupancy.putUUID("hs_raid_party_owner", hunter);
        var entrant = new CompoundTag();
        entrant.putUUID("id", hunter);
        entrant.putString("kind", "PLAYER");
        var members = new ListTag();
        members.add(entrant);
        occupancy.put("hs_raid_party_members", members);
        SoloEntryRecord.capture(hunter, gate, session, occupancy);
        var restored = reload(session);
        var stale = restored.copy();
        stale.putUUID("hs_active_gate_party_id", id(900));
        assertNull(SoloEntryRecord.outcome(hunter, gate, stale, true, 6));
        assertNull(SoloEntryRecord.outcome(hunter, gate, restored, false, 6));
        var incident = restored.copy();
        GateIncident.bind(incident, hunter, gate, 0, 1);
        assertNull(SoloEntryRecord.outcome(hunter, gate, reload(incident), true, 6));
        var result = SoloEntryRecord.outcome(hunter, gate, restored, true, 6);
        assertNotNull(result);
        SoloEntryRecord.clear(restored);
        assertNull(SoloEntryRecord.outcome(hunter, gate, reload(restored), true, 6));
        return result;
    }

    @Test void interruptedClearCannotBeReportedAgainForADifferentSoloEntrant() throws IOException {
        for (boolean playerFirst : List.of(true, false)) {
            var state = new CivicState();
            for (int index = 1; index <= 2; index++) {
                state.observe(id(index), index == 1, "Private", 0, "E", CivicState.LicenseStatus.ACTIVE, 0);
                state.conceal(id(index), true);
            }
            for (int step = 0; step < 2; step++) {
                boolean player = step == 0 ? playerFirst : !playerFirst;
                var hunter = id(player ? 1 : 2);
                var peer = id(player ? 2 : 1);
                for (int count = 0; count < 3; count++) {
                    int site = 10 + step * 3 + count;
                    var plan = solo(hunter, player, site);
                    var decision = SoloApplication.decide(state, plan, count == 0
                            ? List.of(new Reevaluation(hunter, true, true, true)) : List.of());
                    assertEquals(count, decision.credited());
                    assertEquals(count == 0 ? Action.ELIGIBLE_ONCE : Action.PROVISIONAL, decision.action());
                    var permit = SoloApplication.issue(plan, decision);
                    assertNull(permit.consume(solo(hunter, player, site + 1)));
                    var approval = permit.consume(plan);
                    assertNotNull(approval);
                    assertNull(permit.consume(plan));
                    assertTrue(inspect(plan, 1, "", "", approval, null).cleared());
                    state = CivicState.fromJson(state.toJson());
                    var interrupted = SoloApplication.decide(state, plan, List.of());
                    assertEquals(count, interrupted.credited());
                    if (count == 0) {
                        assertEquals(Action.DENY, interrupted.action());
                        assertNull(SoloApplication.issue(plan, interrupted));
                    }
                    var raid = id(100 + site);
                    // Distant results must come from the authoritative operation owner.
                    var result = player ? playerClear(hunter, plan.gate(), raid)
                            : new Outcome(hunter, raid, decision.gate(), 6, List.of(hunter), true, true, true);
                    assertFalse(state.recordSoloS(new Outcome(hunter, raid, decision.gate(), 6,
                            List.of(hunter), true, true, false)));
                    state = CivicState.fromJson(state.toJson());
                    assertEquals(count, SoloApplication.decide(state, plan, List.of()).credited());
                    assertTrue(state.recordSoloS(result));
                    var saved = state.toJson();
                    state = CivicState.fromJson(saved);
                    long before = state.changes();
                    assertFalse(state.recordSoloS(result));
                    // Replay in the opposite handler after restart, even with a different claimed Gate.
                    var disputed = new Outcome(peer, raid, new GateKey(id(600), plan.dimension()),
                            6, List.of(peer), true, true, true);
                    assertFalse(state.recordSoloS(disputed));
                    assertEquals(before, state.changes());
                    assertEquals(saved, state.toJson());
                    var review = SoloApplication.decide(state, solo(hunter, player, 50), List.of());
                    assertEquals(count + 1, review.credited());
                    assertEquals(count == 2 ? Action.PERMANENT : Action.PROVISIONAL, review.action());
                    assertEquals(step == 0 ? 0 : 3, state.reviewSoloS(peer, decision.gate(), 6, List.of()).credited());
                }
            }
            assertTrue(state.news().isEmpty());
            assertTrue(state.registration(id(1)).concealed());
            assertTrue(state.registration(id(2)).concealed());
        }
    }

    @Test void disputedThirdProofCannotCompletePermanentClearance() {
        for (boolean player : List.of(true, false)) {
            var state = new CivicState();
            var hunter = id(1);
            var other = id(2);
            state.observe(hunter, player, "First", 0, "S", CivicState.LicenseStatus.ACTIVE, 0);
            state.observe(other, !player, "Second", 0, "S", CivicState.LicenseStatus.ACTIVE, 0);
            var gate = new GateKey(id(9), "minecraft:overworld");
            for (int i = 1; i <= 3; i++) {
                var entrant = i == 3 ? other : hunter;
                assertTrue(state.recordSoloS(new Outcome(entrant, id(30 + i), gate, 6, List.of(entrant), true, true, true)));
            }
            state = CivicState.fromJson(state.toJson());
            assertFalse(state.recordSoloS(new Outcome(hunter, id(33), gate, 6, List.of(hunter), true, true, true)));
            assertEquals(Action.PROVISIONAL, state.reviewSoloS(hunter, gate, 6, List.of()).action());
            assertTrue(state.recordSoloS(new Outcome(hunter, id(34), gate, 6, List.of(hunter), true, true, true)));
            assertEquals(Action.PERMANENT, CivicState.fromJson(state.toJson()).reviewSoloS(hunter, gate, 6, List.of()).action());
        }
    }

    @Test void verifiedApplicationAndRestartForPlayerAndDistantHunter() {
        for(boolean player:List.of(true,false)) {
            var state=new CivicState();
            state.observe(id(1),player,"Private",0,"E",CivicState.LicenseStatus.ACTIVE,0);
            state.conceal(id(1),true);
            var first=solo(player,5);
            var evidence=List.of(new Achievement(id(1),com.huntersandgates.society.civic.SoloSClearance.Route.SOLO_A_CLEAR,true));
            var denied=SoloApplication.decide(state,first,List.of());
            assertNull(SoloApplication.issue(first,denied));
            var initial=SoloApplication.decide(state,first,evidence);
            assertEquals(Action.ELIGIBLE_ONCE,initial.action());
            assertTrue(SoloApplication.describe(initial).contains("solo a clear"));
            assertNull(SoloApplication.issue(solo(player,6),initial));
            var failed=SoloApplication.issue(first,initial);
            assertNull(failed.consume(solo(player,6)));
            var approval=failed.consume(first);
            assertNotNull(approval);
            assertNull(failed.consume(first));
            assertFalse(state.recordSoloS(new Outcome(id(1),id(80),initial.gate(),6,List.of(id(1)),true,false,true)));
            state=CivicState.fromJson(state.toJson());
            assertEquals(Action.DENY,SoloApplication.decide(state,first,List.of()).action());
            for(int i=0;i<3;i++) {
                var current=solo(player,5+i);
                var d=SoloApplication.decide(state,current,i==0?evidence:List.of());
                assertEquals(i==0?Action.ELIGIBLE_ONCE:Action.PROVISIONAL,d.action());
                assertEquals(i,d.credited());
                var one=SoloApplication.issue(current,d).consume(current);
                assertFalse(inspect(current,1,"Owner permission missing.","",one,null).cleared());
                assertFalse(inspect(current,1,"","Exhausted.",one,null).cleared());
                assertTrue(inspect(current,1,"","",one,null).cleared());
                var result=new Outcome(id(1),id(40+i),d.gate(),6,List.of(id(1)),true,true,true);
                assertTrue(state.recordSoloS(result));
                var saved=state.toJson();
                state=CivicState.fromJson(saved);
                assertFalse(state.recordSoloS(result));
                assertEquals(saved,state.toJson());
            }
            var perm=SoloApplication.decide(state,solo(player,8),List.of());
            assertEquals(Action.PERMANENT,perm.action());
            assertEquals(3,perm.credited());
            assertTrue(state.news().isEmpty());
            assertTrue(state.registration(id(1)).concealed());
        }
    }

}
