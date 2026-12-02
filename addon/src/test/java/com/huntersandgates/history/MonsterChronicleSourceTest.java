package com.huntersandgates.history;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyState;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.history.WorldChronicle.*;

class MonsterChronicleSourceTest {
    private static final long SEED = 42;
    private static final UUID REGION = CivicChronicleSource.countryRegion(SEED, 0);
    private static final UUID INCIDENT = new UUID(317, 1);
    private static final UUID HUNTER = new UUID(317, 2);
    private static final MonsterDisasters.BlockAnchor ANCHOR = new MonsterDisasters.BlockAnchor(8, 64, 8);

    private static CountryState countries() { return new CountryState(SEED, new CountryConfig(1, 4096, 0)); }
    private static WorldChronicle history() { return WorldChronicle.existingWorld(SEED, 100, Era.ESTABLISHED, List.of(REGION)); }
    private static UUID creature(int n) { return new UUID(318, n); }
    private static MonsterSocietyState monsters(int count) {
        var state = new MonsterSocietyState(SEED, 0);
        for (int n = 1; n <= count; n++) assertTrue(state.disasters().observeEscape(INCIDENT, creature(n),
                MonsterSocietyState.Species.INSECTOID, 7, "Native breach", ANCHOR, 0));
        return state;
    }
    private static MonsterChronicleSource.Progress poll(WorldChronicle history, MonsterSocietyState monsters, long cycle) {
        return MonsterChronicleSource.advance(history, countries(), monsters, cycle, 0, 4);
    }
    private static List<Kind> kinds(WorldChronicle history) {
        return history.publicPage(0, 32).stream().map(Event::kind).toList();
    }
    private static void drain(WorldChronicle history) { history.drain(MAX_DRAIN_BUDGET); }

    @Test void concealedNativeDisasterIsNotPublishedBeforeWitness() {
        var monsters = monsters(100);
        monsters.disasters().refresh(monsters, 7);
        var history = history();
        assertFalse(poll(history, monsters, 100).changed());
        assertEquals(0, history.pendingCount());
        assertTrue(monsters.disasters().witness(INCIDENT, 7));
        assertTrue(poll(history, monsters, 101).changed());
        drain(history);
        assertEquals(2, history.archivedCount());
        assertTrue(kinds(history).contains(Kind.MONSTER_INCIDENT_OBSERVED));
        assertTrue(kinds(history).contains(Kind.MONSTER_DISASTER_OBSERVED));
        assertTrue(history.publicPage(0, 32).stream().allMatch(event ->
                event.cycle() == 101 && event.subjects().isEmpty()));
        assertFalse(poll(history, monsters, 102).changed());
        assertEquals(2, history.archivedCount());
    }

    @Test void nativeResponseAndConfirmedRecoveryProduceOneCausalStoryAcrossSaveReload() {
        var monsters = monsters(1);
        assertTrue(monsters.disasters().witness(INCIDENT, 0));
        var history = history();
        assertTrue(poll(history, monsters, 100).changed());
        assertTrue(monsters.disasters().response(INCIDENT, List.of(HUNTER), false, 1));
        assertTrue(poll(history, monsters, 101).changed());
        assertFalse(kinds(history).contains(Kind.MONSTER_RESOLUTION_OBSERVED));
        assertTrue(monsters.disasters().confirmDeath(INCIDENT, creature(1), 2));
        monsters.disasters().refresh(monsters, 2);
        assertEquals(MonsterDisasters.Phase.RECLAMATION, monsters.disasters().reportedPhase(INCIDENT));
        assertTrue(poll(history, monsters, 102).changed());
        assertTrue(monsters.disasters().response(INCIDENT, List.of(HUNTER), true, 2));
        monsters.disasters().refresh(monsters, 2);
        assertEquals(MonsterDisasters.Phase.RECOVERY, monsters.disasters().reportedPhase(INCIDENT));
        assertTrue(poll(history, monsters, 103).changed());
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        monsters = MonsterSocietyState.decode(monsters.encode());
        drain(history);
        assertFalse(poll(history, monsters, 104).changed());
        var before = HistoricalArcs.crises(history, REGION, 0, 10, who -> false).getFirst();
        assertEquals(HistoricalArcs.Stage.RECOVERY, before.stage());
        monsters.disasters().refresh(monsters, 5);
        assertEquals(MonsterDisasters.Phase.RESOLVED, monsters.disasters().reportedPhase(INCIDENT));
        assertTrue(poll(history, monsters, 105).changed());
        drain(history);
        var after = HistoricalArcs.crises(history, REGION, 0, 10, who -> false).getFirst();
        assertEquals(before.incident(), after.incident());
        assertEquals(HistoricalArcs.Stage.RESOLVED, after.stage());
        assertEquals(5, after.chapterCount());
        assertEquals(100, after.started());
        assertTrue(history.publicPage(0, 32).stream().allMatch(event -> event.subjects().isEmpty()));
        assertFalse(poll(history, monsters, 106).changed());
    }

    @Test void latePublicObservationDoesNotInventPriorStagesAndNewEpisodeHasSeparateRoot() {
        var monsters = monsters(1);
        var ledger = monsters.disasters();
        assertTrue(ledger.witness(INCIDENT, 0));
        assertTrue(ledger.confirmDeath(INCIDENT, creature(1), 1));
        ledger.refresh(monsters, 1);
        assertTrue(ledger.response(INCIDENT, List.of(), true, 1));
        ledger.refresh(monsters, 5);
        var history = history();
        assertTrue(poll(history, monsters, 100).changed());
        drain(history);
        var first = HistoricalArcs.crises(history, REGION, 0, 10, who -> false).getFirst();
        assertEquals(HistoricalArcs.Stage.RESOLVED, first.stage());
        assertEquals(2, first.chapterCount());
        assertFalse(kinds(history).contains(Kind.MONSTER_RECOVERY_OBSERVED));

        assertTrue(ledger.observeEscape(INCIDENT, creature(2), MonsterSocietyState.Species.INSECTOID,
                7, "Native breach", ANCHOR, 6));
        assertEquals(1, ledger.incident(INCIDENT).orElseThrow().civilEpisode());
        assertTrue(poll(history, monsters, 101).changed());
        drain(history);
        var arcs = HistoricalArcs.crises(history, REGION, 0, 10, who -> false);
        assertEquals(2, arcs.size());
        assertEquals(HistoricalArcs.Stage.INCIDENT, arcs.getFirst().stage());
        assertEquals(first, arcs.getLast());
        assertNotEquals(first.incident(), arcs.getFirst().incident());
    }

    @Test void unmappedPublicIncidentAndBoundedPollingDoNotInventCountries() {
        var monsters = monsters(1);
        monsters.disasters().witness(INCIDENT, 0);
        UUID outside = new UUID(317, 99);
        assertTrue(monsters.disasters().observeEscape(outside, creature(9),
                MonsterSocietyState.Species.INSECTOID, 5, "Outside", new MonsterDisasters.BlockAnchor(5000,64,5000),0));
        monsters.disasters().witness(outside, 0);
        var history = history();
        var pass = MonsterChronicleSource.advance(history, countries(), monsters, 100, 0, 1);
        assertEquals(1, pass.examined());
        var next = MonsterChronicleSource.advance(history, countries(), monsters, 100, pass.next(), 1);
        assertEquals(1, next.examined());
        assertEquals(1, pass.blocked() + next.blocked());
        drain(history);
        assertEquals(List.of(Kind.MONSTER_INCIDENT_OBSERVED), kinds(history));
        assertThrows(IllegalArgumentException.class, () -> MonsterChronicleSource.advance(history,
                countries(), monsters, 100, 0, MonsterChronicleSource.MAX_BUDGET + 1));
    }
}
