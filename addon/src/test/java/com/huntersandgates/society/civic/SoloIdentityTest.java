package com.huntersandgates.society.civic;

import com.google.gson.JsonParser;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.SoloSClearance.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SoloIdentityTest {
    private static final UUID NONE = new UUID(0, 0);
    private static final UUID PLAYER = new UUID(81, 1), NPC = new UUID(81, 2);
    private static final GateKey GATE = new GateKey(new UUID(82, 1), "minecraft:overworld");
    private static final GateKey MISSING = new GateKey(NONE, GATE.dimension());

    private static CivicState registered(UUID id) {
        var state = new CivicState();
        state.observe(id, PLAYER.equals(id), "Concealed", 0, PLAYER.equals(id) ? "GOD" : "E",
                CivicState.LicenseStatus.ACTIVE, 0);
        state.conceal(id, true);
        return state;
    }

    private static Outcome success(UUID hunter, UUID raid, GateKey gate) {
        return new Outcome(hunter, raid, gate, 6, List.of(hunter), true, true, true);
    }

    @Test void aMissingRaidCannotBecomeTheFirstOrThirdProof() {
        for (var id : List.of(PLAYER, NPC)) {
            var state = registered(id);
            for (int count = 0; count <= 3; count++) {
                var before = state.toJson();
                long changes = state.changes();
                assertFalse(state.recordSoloS(success(id, NONE, GATE)));
                assertFalse(state.recordSoloS(null));
                assertEquals(changes, state.changes());
                assertEquals(before, state.toJson());
                var decision = state.reviewSoloS(id, GATE, 6, List.of());
                assertEquals(count, decision.credited());
                assertEquals(count == 0 ? Action.DENY : count == 3 ? Action.PERMANENT : Action.PROVISIONAL,
                        decision.action());
                if (count == 3) break;
                var result = success(id, new UUID(83, count), GATE);
                assertTrue(state.recordSoloS(result));
                state = CivicState.fromJson(state.toJson());
                assertFalse(state.recordSoloS(result));
                assertTrue(state.registration(id).concealed());
                assertTrue(state.news().isEmpty());
            }
        }
    }

    @Test void placeholderGateCannotReceiveOrAdvanceClearance() {
        for (var id : List.of(PLAYER, NPC)) {
            var state = registered(id);
            var evidence = List.of(new Achievement(id, Route.SOLO_A_CLEAR, true));
            assertEquals(Action.ELIGIBLE_ONCE, state.reviewSoloS(id, GATE, 6, evidence).action());
            assertEquals(Action.DENY, state.reviewSoloS(id, MISSING, 6, evidence).action());
            assertFalse(state.recordSoloS(success(id, new UUID(84, 1), MISSING)));
            assertTrue(state.recordSoloS(success(id, new UUID(84, 1), GATE)));
            state = CivicState.fromJson(state.toJson());
            assertEquals(Action.DENY, state.reviewSoloS(id, MISSING, 6, evidence).action());
            assertEquals(Action.PROVISIONAL, state.reviewSoloS(id, GATE, 6, List.of()).action());
        }
    }

    @Test void emptyActorIsNeverARecipientEvenWithARegistration() {
        var state = registered(NONE);
        assertFalse(state.recordSoloS(success(NONE, new UUID(85, 1), GATE)));
        assertEquals(Action.DENY, state.reviewSoloS(NONE, GATE, 6,
                List.of(new Reevaluation(NONE, true, true, true))).action());
    }

    @Test void preserveOlderCheckpointUntilANewRealClearAndKeepAllValidIds() {
        for (var id : List.of(PLAYER, NPC)) {
            for (int valid = 0; valid <= 2; valid++) {
                var source = registered(id);
                for (int i = 0; i <= valid; i++)
                    assertTrue(source.recordSoloS(success(id, new UUID(86, i), GATE)));
                var root = JsonParser.parseString(source.toJson()).getAsJsonObject();
                var raids = root.getAsJsonArray("soloS").get(0).getAsJsonObject().getAsJsonArray("raids");
                raids.set(0, new com.google.gson.JsonPrimitive(NONE.toString()));
                var state = CivicState.fromJson(root.toString());
                var before = state.toJson();
                assertEquals(root, JsonParser.parseString(before));
                var decision = state.reviewSoloS(id, GATE, 6, List.of());
                assertEquals(valid, decision.credited());
                assertEquals(valid == 0 ? Action.DENY : Action.PROVISIONAL, decision.action());
                if (valid == 0) assertEquals(Action.ELIGIBLE_ONCE, state.reviewSoloS(id, GATE, 6,
                        List.of(new Reevaluation(id, true, true, true))).action());
                for (int i = 1; i <= valid; i++)
                    assertFalse(state.recordSoloS(success(id, new UUID(86, i), GATE)));
                assertEquals(before, state.toJson());
                assertTrue(state.recordSoloS(success(id, new UUID(86, 3), GATE)));
                state = CivicState.fromJson(state.toJson());
                assertFalse(state.recordSoloS(success(id, new UUID(86, 3), GATE)));
                assertEquals(valid + 1, state.reviewSoloS(id, GATE, 6, List.of()).credited());
                assertFalse(state.toJson().contains(NONE.toString()));
            }
        }
    }
}
