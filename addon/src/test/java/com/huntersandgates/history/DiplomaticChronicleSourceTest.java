package com.huntersandgates.history;

import com.google.gson.JsonParser;
import com.huntersandgates.country.CountryCodec;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.country.CountryModel.Relation;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiplomaticChronicleSourceTest {
    private static final long SEED = 42;
    private static CountryState countries() {
        return new CountryState(SEED, new CountryConfig(2, 4096, 0));
    }
    private static List<UUID> regions() {
        return List.of(CivicChronicleSource.countryRegion(SEED, 0),
                CivicChronicleSource.countryRegion(SEED, 1));
    }

    @Test void migrationUsesExactRevisionAndReplayRetainsSameDayChanges() {
        var state = countries();
        assertTrue(state.diplomacy(1, 0, Relation.COOPERATIVE, 10));
        var history = WorldChronicle.existingWorld(SEED, 10, WorldChronicle.Era.ESTABLISHED,
                regions(), state.revision());
        assertTrue(state.diplomacy(0, 1, Relation.CLOSED, 10));
        assertFalse(state.diplomacy(1, 0, Relation.CLOSED, 10));
        assertTrue(state.diplomacy(0, 1, Relation.NEUTRAL, 11));
        state = CountryCodec.read(CountryCodec.write(state));
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        assertEquals(1, history.countryRevisionFloor());
        var pass = DiplomaticChronicleSource.advance(history, state, 10, 0, 8);
        assertEquals(2, pass.next()); assertEquals(1, pass.accepted()); assertTrue(pass.blocked());
        var next = DiplomaticChronicleSource.advance(history, state, 11, pass.next(), 8);
        assertEquals(3, next.next()); assertEquals(1, next.accepted()); assertFalse(next.blocked());
        assertEquals(2, history.drain(8).recorded());
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        var replay = DiplomaticChronicleSource.advance(history, state, 11, 0, 8);
        assertEquals(3, replay.next()); assertFalse(replay.changed());
        assertEquals(2, history.archivedCount()); assertEquals(0, history.pendingCount());
        assertEquals(WorldChronicle.Kind.DIPLOMACY_CLOSED, history.publicPage(0, 8).getFirst().kind());
        assertEquals(WorldChronicle.Kind.DIPLOMACY_NEUTRAL, history.publicPage(0, 8).getLast().kind());
    }

    @Test void successfulNativeAidProducesPolicyHistoryNotFabricatedWar() {
        var state = countries();
        for (int n = 1; n <= 3; n++) assertTrue(state.recordResponse(new UUID(9, n), 0, 1, n, true));
        assertEquals(Relation.COOPERATIVE, state.relation(0, 1));
        assertEquals(1, state.diplomaticHistorySize());
        assertEquals(3, state.diplomaticHistoryAt(0).cycle());
        assertFalse(state.recordResponse(new UUID(9, 3), 0, 1, 3, true));
        var event = DiplomaticChronicleSource.project(SEED, state.diplomaticHistoryAt(0));
        assertEquals(WorldChronicle.Kind.DIPLOMACY_COOPERATIVE, event.kind());
        assertEquals(regions(), event.subjects());
    }

    @Test void legacyCountryCheckpointDoesNotInventPriorDiplomaticEvents() {
        var state = countries();
        assertTrue(state.diplomacy(0, 1, Relation.CLOSED));
        var json = JsonParser.parseString(CountryCodec.write(state)).getAsJsonObject();
        json.remove("diplomaticHistory"); json.remove("diplomaticHistoryOverflow");
        var restored = CountryCodec.read(json.toString());
        assertEquals(Relation.CLOSED, restored.relation(0, 1));
        assertEquals(0, restored.diplomaticHistorySize());
        assertTrue(restored.diplomacy(0, 1, Relation.NEUTRAL, 5));
        assertEquals(1, restored.diplomaticHistorySize());
    }

    @Test void finiteSourceJournalReportsOverflowWithoutPreventingPolicyChanges() {
        var state = countries();
        for (int n = 0; n <= CountryState.MAX_DIPLOMATIC_HISTORY; n++)
            assertTrue(state.diplomacy(0, 1, n % 2 == 0 ? Relation.CLOSED : Relation.COOPERATIVE, n));
        assertEquals(CountryState.MAX_DIPLOMATIC_HISTORY, state.diplomaticHistorySize());
        assertEquals(1, state.diplomaticHistoryOverflow());
        var restored = CountryCodec.read(CountryCodec.write(state));
        assertEquals(1, restored.diplomaticHistoryOverflow());
        assertEquals(Relation.CLOSED, restored.relation(0, 1));
    }
}
