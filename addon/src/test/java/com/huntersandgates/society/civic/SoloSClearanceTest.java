package com.huntersandgates.society.civic;

import com.google.gson.JsonParser;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.SoloSClearance.*;
import static org.junit.jupiter.api.Assertions.*;

class SoloSClearanceTest {
    private static final UUID PLAYER = new UUID(77,1), NPC = new UUID(77,2), OBSERVER = new UUID(77,3);
    private static final GateKey FIRST = new GateKey(new UUID(78,1), "minecraft:overworld");
    private static final GateKey OTHER = new GateKey(new UUID(78,2), "minecraft:overworld");

    private static CivicState registered() {
        var state = new CivicState();
        state.observe(PLAYER,true,"Hidden player",0,"GOD",CivicState.LicenseStatus.ACTIVE,0);
        state.observe(NPC,false,"Distant recruit",0,"E",CivicState.LicenseStatus.ACTIVE,0);
        state.conceal(PLAYER,true);
        state.conceal(NPC,true);
        return state;
    }

    private static Outcome clear(UUID hunter, int raid) {
        return new Outcome(hunter,new UUID(79,raid),FIRST,6,List.of(hunter),true,true,true);
    }

    @Test void eachDemonstrationWorksAloneAtZeroAndOnlyAnApplicationIsEvaluated() {
        var state = registered();
        state.observe(OBSERVER, false, "Official", 0, "A", CivicState.LicenseStatus.ACTIVE, 0);
        assertTrue(state.assignStaff(0, CivicState.Department.EVALUATION, OBSERVER));
        var before = state.toJson();
        for (UUID hunter : List.of(PLAYER,NPC)) {
            for (Evidence item : List.of(new Reevaluation(hunter,true,true,true),
                    new Achievement(hunter,Route.SOLO_A_CLEAR,true),
                    SoloMonsterDefeatTest.verified(hunter),
                    CombatWitnessTest.verified(state, hunter, OBSERVER, WitnessKind.HUNTER, Scene.RAID),
                    CombatWitnessTest.verified(state, hunter, OBSERVER, WitnessKind.OFFICIAL, Scene.DUNGEON_BREAK))) {
                var result = state.reviewSoloS(hunter,FIRST,6,List.of(item));
                assertEquals(Action.ELIGIBLE_ONCE,result.action());
                assertEquals(0,result.credited());
                assertEquals(hunter,result.hunter());
                assertEquals(FIRST,result.gate());
                assertNotEquals(OTHER,result.gate());
                assertEquals(List.of(new Considered(item.route(),Finding.ACCEPTED)),result.considered());
                assertFalse(result.toString().contains("GOD"));
                assertFalse(result.toString().contains(OBSERVER.toString()));
                assertEquals(Action.DENY,state.reviewSoloS(hunter,OTHER,6,List.of()).action());
                assertEquals(Reason.NOT_S_GATE,state.reviewSoloS(hunter,FIRST,5,List.of(item)).reason());
                assertTrue(state.registration(hunter).concealed());
            }
        }
        assertEquals(before,state.toJson());
    }

    @Test void aRoleAndThreeFlagsCannotStandInForAnObservedCombatAction() {
        var state = registered();
        state.observe(OBSERVER, false, "Official", 0, "S", CivicState.LicenseStatus.ACTIVE, 0);
        assertTrue(state.assignStaff(0, CivicState.Department.EVALUATION, OBSERVER));
        for (var actor : List.of(PLAYER, NPC)) {
            for (var role : List.of(WitnessKind.HUNTER, WitnessKind.OFFICIAL)) {
                var assertion = new Witness(actor, OBSERVER, role, Scene.RAID, true, true, true);
                var result = state.reviewSoloS(actor, FIRST, 6, List.of(assertion));
                assertEquals(Action.DENY, result.action());
                assertEquals(Finding.UNVERIFIED, result.considered().getFirst().finding());
            }
        }
    }

    @Test void aVerifiedFlagAloneCannotAssertAnSMonsterDefeat() {
        var state = registered();
        for (var hunter : List.of(PLAYER, NPC)) {
            var flag = new Achievement(hunter, Route.S_MONSTER_DEFEAT, true);
            var decision = state.reviewSoloS(hunter, FIRST, 6, List.of(flag));
            assertEquals(Action.DENY, decision.action());
            assertEquals(Finding.UNVERIFIED, decision.considered().getFirst().finding());
        }
    }

    @Test void privateIdentityOrAnInadequateClaimNeverReplacesEvidence() {
        var state = registered();
        assertEquals(Reason.INSUFFICIENT_EVIDENCE,state.reviewSoloS(PLAYER,FIRST,6,List.of()).reason());
        var invalid = List.<Evidence>of(
                new Reevaluation(PLAYER,false,true,true), new Reevaluation(PLAYER,true,false,true),
                new Reevaluation(PLAYER,true,true,false), new Achievement(NPC,Route.SOLO_A_CLEAR,true),
                new Achievement(PLAYER,Route.SOLO_A_CLEAR,false), new Achievement(PLAYER,Route.OTHER_ACHIEVEMENT,true),
                new Witness(PLAYER,PLAYER,WitnessKind.HUNTER,Scene.RAID,true,true,true),
                new Witness(PLAYER,OBSERVER,WitnessKind.OTHER,Scene.RAID,true,true,true),
                new Witness(PLAYER,OBSERVER,WitnessKind.HUNTER,Scene.OTHER,true,true,true),
                new Witness(PLAYER,OBSERVER,WitnessKind.HUNTER,Scene.RAID,false,true,true),
                new Witness(PLAYER,OBSERVER,WitnessKind.HUNTER,Scene.RAID,true,false,true),
                new Witness(PLAYER,OBSERVER,WitnessKind.OFFICIAL,Scene.DUNGEON_BREAK,true,true,false));
        var denied = state.reviewSoloS(PLAYER,FIRST,6,invalid);
        assertEquals(Action.DENY,denied.action());
        assertEquals(invalid.size(),denied.considered().size());
        assertTrue(denied.considered().stream().noneMatch(r -> r.finding() == Finding.ACCEPTED));
        var mixed = state.reviewSoloS(PLAYER,FIRST,6,List.of(invalid.getFirst(),SoloMonsterDefeatTest.verified(PLAYER)));
        assertEquals(Action.ELIGIBLE_ONCE,mixed.action());
        assertEquals(Finding.NOT_VOLUNTARY,mixed.considered().getFirst().finding());
        assertTrue(state.news().isEmpty());
    }

    @Test void failedFirstAttemptCanReapplyAndGroupOrUnverifiedClaimsCannotAdvance() {
        var state = registered();
        for (UUID id : List.of(PLAYER,NPC)) {
            var feat = List.of(new Achievement(id,Route.SOLO_A_CLEAR,true));
            assertEquals(Action.ELIGIBLE_ONCE,state.reviewSoloS(id,FIRST,6,feat).action());
            UUID raid = new UUID(80,1);
            String before = state.toJson();
            assertFalse(state.recordSoloS(new Outcome(id,raid,FIRST,6,List.of(id),true,false,true)));
            assertFalse(state.recordSoloS(new Outcome(id,raid,FIRST,6,List.of(id),false,true,true)));
            assertFalse(state.recordSoloS(new Outcome(id,raid,FIRST,6,List.of(PLAYER,NPC),true,true,true)));
            assertFalse(state.recordSoloS(new Outcome(id,raid,FIRST,6,List.of(OBSERVER),true,true,true)));
            assertFalse(state.recordSoloS(new Outcome(id,raid,FIRST,6,List.of(id),true,true,false)));
            assertFalse(state.recordSoloS(new Outcome(id,raid,FIRST,5,List.of(id),true,true,true)));
            assertEquals(before,state.toJson());
            state = CivicState.fromJson(before);
            assertEquals(Action.DENY,state.reviewSoloS(id,FIRST,6,List.of()).action());
            assertEquals(Action.ELIGIBLE_ONCE,state.reviewSoloS(id,OTHER,6,feat).action());
        }
    }

    @Test void uniqueSoloSuccessesProgressOncePerHunterAcrossReloadAndLicenseChanges() {
        for (UUID id : List.of(PLAYER,NPC)) {
            var state = registered();
            var other = id.equals(PLAYER) ? NPC : PLAYER;
            assertFalse(state.recordSoloS(clear(OBSERVER,1)));
            assertEquals(Action.DENY,state.reviewSoloS(id,FIRST,6,List.of()).action());
            for (int count = 1; count <= 3; count++) {
                var outcome = clear(id,count);
                long changes = state.changes();
                assertTrue(state.recordSoloS(outcome));
                assertEquals(changes + 1,state.changes());
                String saved = state.toJson();
                state = CivicState.fromJson(saved);
                for (int replay = 1; replay <= count; replay++) assertFalse(state.recordSoloS(clear(id,replay)));
                assertEquals(saved,state.toJson());
                var decision = state.reviewSoloS(id,OTHER,6,List.of());
                assertEquals(count,decision.credited());
                assertEquals(count < 3 ? Action.PROVISIONAL : Action.PERMANENT,decision.action());
                assertEquals(Action.DENY,state.reviewSoloS(other,OTHER,6,List.of()).action());
                assertEquals(0,state.registration(id).raids());
                assertTrue(state.registration(id).concealed());
                assertTrue(state.news().isEmpty());
            }
            assertFalse(state.recordSoloS(clear(id,4)));
            var person = state.registration(id);
            state.observe(id,person.player(),person.name(),0,person.rank(),CivicState.LicenseStatus.SUSPENDED,5);
            assertEquals(Reason.INACTIVE_LICENSE,state.reviewSoloS(id,OTHER,6,List.of()).reason());
            state.observe(id,person.player(),person.name(),0,person.rank(),CivicState.LicenseStatus.ACTIVE,6);
            assertEquals(Action.PERMANENT,state.reviewSoloS(id,OTHER,6,List.of()).action());
            state.observe(id,person.player(),person.name(),0,person.rank(),CivicState.LicenseStatus.DECEASED,7);
            assertEquals(Action.DENY,state.reviewSoloS(id,OTHER,6,List.of()).action());
        }
    }

    @Test void aVersionTwoSaveKeepsGateRestrictionsWithoutInferringAnySoloException() {
        var state = registered();
        state.gateRights().configure(FIRST,0,GateRightsState.Restriction.ASSOCIATION,2);
        var root = JsonParser.parseString(state.toJson()).getAsJsonObject();
        root.remove("soloS");
        root.remove("nationalAwards");
        root.addProperty("schema",2);
        var migrated = CivicState.fromJson(root.toString());
        assertEquals(state.gateRights().rule(FIRST),migrated.gateRights().rule(FIRST));
        assertEquals(Action.DENY,migrated.reviewSoloS(PLAYER,FIRST,6,List.of()).action());
        assertTrue(migrated.recordSoloS(clear(PLAYER,1)));
        assertTrue(migrated.recordSoloS(clear(NPC,2)));
        assertTrue(migrated.recordSoloS(clear(NPC,3)));
        var restored = CivicState.fromJson(migrated.toJson());
        assertEquals(1,restored.reviewSoloS(PLAYER,OTHER,6,List.of()).credited());
        assertEquals(2,restored.reviewSoloS(NPC,OTHER,6,List.of()).credited());
        assertEquals(state.gateRights().rule(FIRST),restored.gateRights().rule(FIRST));
        assertTrue(restored.gateRights().grants().isEmpty());
    }

    @Test void proofRecordsAreBoundedAndNotInterchangeableWithCredentials() {
        var state = registered();
        assertTrue(state.recordSoloS(clear(PLAYER,1)));
        assertTrue(state.recordSoloS(clear(PLAYER,2)));
        assertTrue(state.recordSoloS(clear(PLAYER,3)));
        var root = JsonParser.parseString(state.toJson()).getAsJsonObject();
        var proof = root.getAsJsonArray("soloS").get(0).getAsJsonObject();
        var ids = proof.getAsJsonArray("raids");
        ids.add(new UUID(79,4).toString());
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(root.toString()));
        ids.remove(3);
        proof.addProperty("permit",true);
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(root.toString()));
        proof.remove("permit");
        while (!ids.isEmpty()) ids.remove(0);
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(root.toString()));
        root.remove("soloS");
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(root.toString()));
    }

    @Test void legacyCountsNeverGrantProgressAndCorruptProofsFailClosed() {
        var state = registered();
        for (int i = 1; i <= 3; i++)
            assertTrue(state.achievement(new UUID(90,i),PLAYER,0,CivicState.Topic.RAID_SUCCESS,i,true));
        var root = JsonParser.parseString(state.toJson()).getAsJsonObject();
        root.remove("soloS");
        root.addProperty("schema",3);
        var migrated = CivicState.fromJson(root.toString());
        assertEquals(3,migrated.registration(PLAYER).raids());
        assertEquals(0,migrated.reviewSoloS(PLAYER,FIRST,6,List.of()).credited());
        assertTrue(migrated.recordSoloS(clear(PLAYER,1)));
        var saved = JsonParser.parseString(migrated.toJson()).getAsJsonObject();
        root.add("soloS",saved.get("soloS"));
        assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(root.toString()));
        var row = saved.getAsJsonArray("soloS").get(0).getAsJsonObject();
        row.addProperty("hunter",OBSERVER.toString());
        assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(saved.toString()));
        row.addProperty("hunter",PLAYER.toString());
        var raids = row.getAsJsonArray("raids");
        raids.add(raids.get(0));
        assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(saved.toString()));
        raids.remove(1);
        saved.getAsJsonArray("soloS").add(row.deepCopy());
        assertThrows(IllegalArgumentException.class,()->CivicState.fromJson(saved.toString()));
    }
}
