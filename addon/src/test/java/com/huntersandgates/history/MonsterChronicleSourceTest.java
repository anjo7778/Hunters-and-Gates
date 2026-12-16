package com.huntersandgates.history;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.GateEmergencyAdvisory;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.WorldClassThreats;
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

    private static void witnessedBreach(MonsterSocietyState state, CountryState countries, int country,
                                         UUID incident, UUID member) {
        var city = countries.country(country).cities().getFirst();
        var anchor = new MonsterDisasters.BlockAnchor(city.x(), 64, city.z());
        assertEquals(country, countries.countryAt(anchor.x(), anchor.z()));
        assertTrue(state.disasters().observeEscape(incident, member, MonsterSocietyState.Species.INSECTOID,
                2, "Local breach", anchor, 0));
        assertTrue(state.disasters().witness(incident, 0));
    }

    private static void recover(MonsterSocietyState state, UUID incident, UUID member, long day) {
        var ledger = state.disasters();
        assertTrue(ledger.confirmDeath(incident, member, day));
        assertTrue(ledger.canResolve(state, incident));
        assertTrue(ledger.response(incident, List.of(), true, day));
        ledger.refresh(state, day);
        assertEquals(MonsterDisasters.Phase.RECOVERY, ledger.reportedPhase(incident));
    }

    private static void recordDevelopment(WorldChronicle history, UUID region) {
        assertEquals(Result.ADDED, history.observe(new Event(creature(80), 100, region, Kind.HUNTER_ACHIEVEMENT,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(HUNTER), List.of())));
        assertEquals(Result.ADDED, history.observe(new Event(creature(81), 101, region, Kind.LEGEND_RECOGNIZED,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(HUNTER), List.of(creature(80)))));
        assertEquals(Result.ADDED, history.observe(new Event(creature(82), 102, region, Kind.SUCCESSION,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of())));
    }

    @Test void simultaneousReportsRespectLocalDevelopmentAndIndependentRecoveryAcrossRestart() {
        var countries = new CountryState(SEED, new CountryConfig(2, 4096, 1));
        UUID other = CivicChronicleSource.countryRegion(SEED, 1), remote = new UUID(317, 3);
        var history = WorldChronicle.existingWorld(SEED, 100, Era.ESTABLISHED, List.of(REGION, other));
        recordDevelopment(history, REGION);
        var state = new MonsterSocietyState(SEED, 0);
        assertFalse(MonsterChronicleSource.advance(history, countries, state, 102, 0, 1).changed());
        assertTrue(state.disasters().incidents().isEmpty());
        witnessedBreach(state, countries, 0, INCIDENT, creature(1));
        witnessedBreach(state, countries, 1, remote, creature(2));
        var first = MonsterChronicleSource.advance(history, countries, state, 103, 0, 1);
        assertEquals(1, first.examined());
        assertEquals(1, history.pendingCount());
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        state = MonsterSocietyState.decode(state.encode());
        countries = CountryState.restore(countries.save());
        // The native poll cursor can restart at zero. A duplicate consumes work, never a second milestone.
        var duplicate = MonsterChronicleSource.advance(history, countries, state, 104, 0, 1);
        assertFalse(duplicate.changed());
        assertEquals(first.next(), duplicate.next());
        assertTrue(MonsterChronicleSource.advance(history, countries, state, 104, duplicate.next(), 1).changed());
        drain(history);
        assertEquals(103, history.milestone(REGION, Kind.MONSTER_INCIDENT_OBSERVED).orElseThrow().cycle());
        assertEquals(104, history.milestone(other, Kind.MONSTER_INCIDENT_OBSERVED).orElseThrow().cycle());

        recover(state, INCIDENT, creature(1), 2);
        assertTrue(MonsterChronicleSource.advance(history, countries, state, 105, 0, 4).changed());
        drain(history);
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        state = MonsterSocietyState.decode(state.encode());
        var ledger = state.disasters();
        long end = 2 + MonsterDisasters.RECOVERY_DAYS;
        ledger.refresh(state, end - 1);
        assertEquals(MonsterDisasters.Phase.RECOVERY, ledger.reportedPhase(INCIDENT));
        assertEquals(List.of(remote), GateEmergencyAdvisory.activeReports(state).stream()
                .map(GateEmergencyAdvisory.Report::id).toList());
        assertFalse(MonsterChronicleSource.advance(history, countries, state, 106, 0, 4).changed());
        assertEquals(Era.ESTABLISHED, history.recognizedEra(REGION, 106));
        ledger.refresh(state, end);
        assertEquals(MonsterDisasters.Phase.RESOLVED, ledger.reportedPhase(INCIDENT));
        assertTrue(MonsterChronicleSource.advance(history, countries, state, 107, 0, 4).changed());
        assertEquals(Era.ESTABLISHED, history.recognizedEra(REGION, 107));
        drain(history);
        assertEquals(Era.ESTABLISHED, history.recognizedEra(REGION, 106));
        assertEquals(Era.VETERAN, history.recognizedEra(REGION, 107));
        assertEquals(Era.ESTABLISHED, history.recognizedEra(other, 107));
        recover(state, remote, creature(2), end + 1);
        ledger.refresh(state, end + 1 + MonsterDisasters.RECOVERY_DAYS);
        assertTrue(MonsterChronicleSource.advance(history, countries, state, 109, 0, 4).changed());
        drain(history);
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        assertFalse(MonsterChronicleSource.advance(history, countries, state, 110, 0, 4).changed());
        assertEquals(109, history.milestone(other, Kind.MONSTER_RESOLUTION_OBSERVED).orElseThrow().cycle());
        assertEquals(Era.ESTABLISHED, history.recognizedEra(other, 110));
        assertEquals(2, kinds(history).stream().filter(k -> k == Kind.MONSTER_RESOLUTION_OBSERVED).count());
        assertEquals(2, ledger.incidents().size());
        assertTrue(GateEmergencyAdvisory.activeReports(state).isEmpty());
    }

    @Test void recoveryFromAnotherWorldCannotCompleteLocalReadiness() {
        var history = history();
        recordDevelopment(history, REGION);
        var foreign = new MonsterSocietyState(SEED + 1, 0);
        witnessedBreach(foreign, countries(), 0, INCIDENT, creature(1));
        recover(foreign, INCIDENT, creature(1), 2);
        foreign.disasters().refresh(foreign, 2 + MonsterDisasters.RECOVERY_DAYS);
        var rejected = poll(history, MonsterSocietyState.decode(foreign.encode()), 110);
        drain(history);
        assertEquals(Era.ESTABLISHED, history.recognizedEra(REGION, 110));
        assertFalse(rejected.changed());
        assertTrue(history.milestone(REGION, Kind.MONSTER_INCIDENT_OBSERVED).isEmpty());
    }

    @Test void aDelayedReclamationCannotReopenRecoveryOrBlockAnotherLocalObservation() {
        var state = monsters(1);
        var history = history();
        var ledger = state.disasters();
        assertTrue(ledger.witness(INCIDENT, 0));
        assertTrue(ledger.confirmDeath(INCIDENT, creature(1), 2));
        ledger.refresh(state, 2);
        assertEquals(MonsterDisasters.Phase.RECLAMATION, ledger.reportedPhase(INCIDENT));
        var delayed = MonsterSocietyState.decode(state.encode());
        assertTrue(ledger.response(INCIDENT, List.of(), true, 2));
        ledger.refresh(state, 2);
        assertTrue(poll(history, state, 105).changed());
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        witnessedBreach(delayed, countries(), 0, new UUID(317, 3), creature(2));
        var pass = poll(history, delayed, 106);
        assertEquals(2, pass.examined());
        assertEquals(1, pass.blocked());
        assertTrue(pass.changed());
        drain(history);
        assertTrue(history.milestone(REGION, Kind.MONSTER_RECLAMATION_OBSERVED).isEmpty());
        assertEquals(2, kinds(history).stream().filter(k -> k == Kind.MONSTER_INCIDENT_OBSERVED).count());
        assertEquals(0, poll(history, state, 107).blocked());
        ledger.refresh(state, 2 + MonsterDisasters.RECOVERY_DAYS);
        assertTrue(poll(history, state, 108).changed());
        drain(history);
        assertEquals(108, history.milestone(REGION, Kind.MONSTER_RESOLUTION_OBSERVED).orElseThrow().cycle());
    }

    @Test void anOlderRecoverySnapshotCannotPublishAfterItsEpisodeAlreadyResolved() {
        for (boolean archived : List.of(false, true)) {
            var history = history();
            var state = monsters(1);
            assertTrue(state.disasters().witness(INCIDENT, 0));
            recover(state, INCIDENT, creature(1), 2);
            var older = state.encode();
            state.disasters().refresh(state, 2 + MonsterDisasters.RECOVERY_DAYS);
            assertTrue(poll(history, state, 110).changed());
            if (archived) drain(history);
            history = ChronicleCodec.decode(ChronicleCodec.encode(history));
            var stale = poll(history, MonsterSocietyState.decode(older), 111);
            assertFalse(stale.changed());
            assertEquals(1, stale.blocked());
            drain(history);
            assertTrue(history.milestone(REGION, Kind.MONSTER_RECOVERY_OBSERVED).isEmpty());
            assertEquals(110, history.milestone(REGION, Kind.MONSTER_RESOLUTION_OBSERVED).orElseThrow().cycle());
            assertEquals(0, poll(history, state, 112).blocked());
            assertTrue(state.disasters().observeEscape(INCIDENT, creature(2), MonsterSocietyState.Species.INSECTOID,
                    7, "Native breach", ANCHOR, 10));
            assertTrue(poll(history, state, 113).changed());
            drain(history);
            assertEquals(2, kinds(history).stream().filter(k -> k == Kind.MONSTER_INCIDENT_OBSERVED).count());
        }
    }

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

    @Test void defenseRequiresExactNativeDeadMemberAndLossReceiptInAcceptedEpisode() {
        var monsters = monsters(2);
        var ledger = monsters.disasters();
        var incident = ledger.incident(INCIDENT).orElseThrow();
        assertFalse(MonsterChronicleSource.trackedEscape(incident, creature(1)));
        assertTrue(ledger.witness(INCIDENT, 0));
        assertTrue(MonsterChronicleSource.trackedEscape(incident, creature(1)));
        assertFalse(MonsterChronicleSource.confirmedEscape(incident, creature(1), 0));
        assertFalse(MonsterChronicleSource.confirmedEscape(incident, creature(99), 0));
        var history = history();
        poll(history, monsters, 100); drain(history);
        UUID root = MonsterChronicleSource.rootId(incident);
        assertEquals(StoryDefense.Action.RECORDED, StoryDefense.accept(history, HUNTER, root, 100));
        var claim = StoryDefense.prepare(history, HUNTER, root, creature(1)).orElseThrow();
        assertTrue(ledger.confirmDeath(INCIDENT, creature(1), 1));
        assertFalse(MonsterChronicleSource.trackedEscape(incident, creature(1)));
        assertTrue(MonsterChronicleSource.confirmedEscape(incident, creature(1), 0));
        assertFalse(MonsterChronicleSource.confirmedEscape(incident, creature(2), 0));
        assertEquals(StoryDefense.Action.QUEUED, StoryDefense.complete(history, claim, 101));
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        assertEquals(StoryDefense.Status.COMPLETED, StoryDefense.status(history, HUNTER, root));
        assertEquals(StoryDefense.Action.NOT_ACTIVE, StoryDefense.complete(history, claim, 102));
        assertTrue(ledger.confirmDeath(INCIDENT, creature(2), 2));
        ledger.refresh(monsters, 2);
        assertTrue(ledger.response(INCIDENT, List.of(), true, 2));
        ledger.refresh(monsters, 5);
        assertTrue(ledger.observeEscape(INCIDENT, creature(3), MonsterSocietyState.Species.INSECTOID,
                7, "Native breach", ANCHOR, 6));
        assertNotEquals(root, MonsterChronicleSource.rootId(incident));
        assertFalse(MonsterChronicleSource.confirmedEscape(incident, creature(1), 0));
        assertTrue(MonsterChronicleSource.trackedEscape(incident, creature(3)));
    }

    @Test void transferredEscapeIsNeverAnOriginalDefenseCasualty() {
        var monsters = monsters(1);
        var ledger = monsters.disasters();
        assertTrue(ledger.witness(INCIDENT, 0));
        var incident = ledger.incident(INCIDENT).orElseThrow();
        assertTrue(ledger.transfer(monsters, INCIDENT, creature(1), ANCHOR.region(), 2));
        assertFalse(MonsterChronicleSource.trackedEscape(incident, creature(1)));
        assertFalse(ledger.confirmDeath(INCIDENT, creature(1), 3));
        assertFalse(MonsterChronicleSource.confirmedEscape(incident, creature(1), 0));
    }

    @Test void delayedPollCannotBackdateResolutionAheadOfPendingOrArchivedRecovery() {
        for (boolean archived : List.of(false, true)) {
            var history = history();
            var monsters = monsters(1);
            var ledger = monsters.disasters();
            assertTrue(ledger.witness(INCIDENT, 0));
            assertTrue(poll(history, monsters, 100).changed());
            drain(history);
            assertTrue(ledger.confirmDeath(INCIDENT, creature(1), 2));
            assertTrue(ledger.response(INCIDENT, List.of(), true, 2));
            ledger.refresh(monsters, 2);
            assertTrue(poll(history, monsters, 110).changed());
            if (archived) drain(history);
            history = ChronicleCodec.decode(ChronicleCodec.encode(history));
            monsters = MonsterSocietyState.decode(monsters.encode());
            monsters.disasters().refresh(monsters, 2 + MonsterDisasters.RECOVERY_DAYS);
            var stale = poll(history, monsters, 105);
            assertEquals(1, stale.blocked());
            assertFalse(stale.changed());
            drain(history);
            assertFalse(kinds(history).contains(Kind.MONSTER_RESOLUTION_OBSERVED));
            assertTrue(poll(history, monsters, 111).changed());
            drain(history);
            var incident = monsters.disasters().incident(INCIDENT).orElseThrow();
            var result = history.archivedEvent(MonsterChronicleSource.recoveryEvidenceId(incident, true)).orElseThrow();
            assertEquals(111, result.cycle());
            assertFalse(poll(history, monsters, 112).changed());
        }
    }

    @Test void aNewBreachCannotBePublishedBeforeThePreviousEpisodeEvenIfAPollWasMissed() {
        var history = history();
        var monsters = monsters(1);
        var ledger = monsters.disasters();
        assertTrue(ledger.witness(INCIDENT, 0));
        assertTrue(poll(history, monsters, 100).changed());
        assertTrue(ledger.confirmDeath(INCIDENT, creature(1), 1));
        assertTrue(ledger.response(INCIDENT, List.of(), true, 1));
        ledger.refresh(monsters, 1);
        ledger.refresh(monsters, 1 + MonsterDisasters.RECOVERY_DAYS);
        assertTrue(poll(history, monsters, 110).changed());
        drain(history);
        // An intervening escape and reclamation happened entirely between public polls.
        assertTrue(ledger.observeEscape(INCIDENT, creature(2), MonsterSocietyState.Species.INSECTOID,
                7, "Native breach", ANCHOR, 5));
        assertTrue(ledger.confirmDeath(INCIDENT, creature(2), 6));
        ledger.refresh(monsters, 6);
        assertTrue(ledger.observeEscape(INCIDENT, creature(3), MonsterSocietyState.Species.INSECTOID,
                7, "Native breach", ANCHOR, 7));
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        monsters = MonsterSocietyState.decode(monsters.encode());
        assertEquals(2, monsters.disasters().incident(INCIDENT).orElseThrow().civilEpisode());
        assertEquals(1, poll(history, monsters, 105).blocked());
        assertEquals(0, history.pendingCount());
        assertTrue(poll(history, monsters, 110).changed());
        drain(history);
        assertFalse(poll(history, monsters, 111).changed());
        assertEquals(2, HistoricalArcs.crises(history, REGION, 0, 10, who -> false).size());
    }

    @Test void laterReportBlocksOnlyItsOwnIncidentInTheSamePoll() {
        var monsters = monsters(1);
        var ledger = monsters.disasters();
        var history = history();
        assertTrue(ledger.witness(INCIDENT, 0));
        assertTrue(poll(history, monsters, 100).changed());
        assertTrue(ledger.response(INCIDENT, List.of(HUNTER), false, 1));
        assertTrue(poll(history, monsters, 110).changed());
        UUID other = new UUID(317, 3);
        assertTrue(ledger.observeEscape(other, creature(2), MonsterSocietyState.Species.INSECTOID,
                2, "Separate breach", ANCHOR, 2));
        assertTrue(ledger.witness(other, 2));
        var progress = poll(history, monsters, 105);
        assertEquals(2, progress.examined());
        assertEquals(1, progress.blocked());
        assertTrue(progress.changed());
        UUID root = MonsterChronicleSource.rootId(ledger.incident(other).orElseThrow());
        assertEquals(105, history.retainedEvent(root).orElseThrow().cycle());
        assertFalse(poll(history, monsters, 110).changed());
    }

    @Test void ordinaryWarningsAndRegionalRecoveryFollowLocalFactsAcrossEras() {
        for (Era era : List.of(Era.FIRST_AWAKENING, Era.ESTABLISHED, Era.VETERAN)) {
            var history = WorldChronicle.existingWorld(SEED, 100, era, List.of(REGION));
            var monsters = new MonsterSocietyState(SEED, 0);
            var ledger = monsters.disasters();
            // Additional progression milestones alone cannot create any local warning.
            assertEquals(Result.ADDED, history.observe(new Event(creature(80), 100, REGION, Kind.HUNTER_ACHIEVEMENT,
                    Origin.COMMITTED, Visibility.PUBLIC, List.of(HUNTER), List.of())));
            assertEquals(Result.ADDED, history.observe(new Event(creature(81), 101, REGION, Kind.LEGEND_RECOGNIZED,
                    Origin.COMMITTED, Visibility.PUBLIC, List.of(HUNTER), List.of(creature(80)))));
            assertEquals(Result.ADDED, history.observe(new Event(creature(82), 102, REGION, Kind.SUCCESSION,
                    Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of())));
            assertFalse(poll(history, monsters, 102).changed());
            assertTrue(GateEmergencyAdvisory.activeReports(monsters).isEmpty());
            for (int n = 1; n <= 4; n++)
                assertTrue(ledger.observeEscape(INCIDENT, creature(n), MonsterSocietyState.Species.INSECTOID,
                        2, "Local breach", ANCHOR, 0));
            assertTrue(ledger.confirmDeath(INCIDENT, creature(1), 3));
            ledger.refresh(monsters, 3);
            assertTrue(GateEmergencyAdvisory.activeReports(monsters).isEmpty());
            assertTrue(ledger.witness(INCIDENT, 3));
            var reports = GateEmergencyAdvisory.activeReports(monsters);
            assertTrue(GateEmergencyAdvisory.nearest(reports, 8, 8, GateEmergencyAdvisory.RADIUS).isPresent());
            assertTrue(GateEmergencyAdvisory.nearest(reports, 8, 8 + 2 * GateEmergencyAdvisory.RADIUS,
                    GateEmergencyAdvisory.RADIUS).isEmpty());
            assertEquals(MonsterDisasters.Phase.BREACH, ledger.reportedPhase(INCIDENT));
            assertTrue(poll(history, monsters, 103).changed());
            assertTrue(ledger.response(INCIDENT, List.of(HUNTER), false, 3));
            ledger.refresh(monsters, 3);
            assertEquals(MonsterDisasters.Phase.CONTAINMENT, ledger.reportedPhase(INCIDENT));
            assertEquals(2, WorldClassThreats.responseRank(monsters, INCIDENT, 2));
            assertTrue(poll(history, monsters, 104).changed());
            for (int n = 2; n <= 4; n++) assertTrue(ledger.confirmDeath(INCIDENT, creature(n), 4));
            assertTrue(ledger.canResolve(monsters, INCIDENT));
            assertTrue(ledger.response(INCIDENT, List.of(HUNTER), true, 4));
            ledger.refresh(monsters, 4);
            assertTrue(poll(history, monsters, 105).changed());
            drain(history);
            history = ChronicleCodec.decode(ChronicleCodec.encode(history));
            monsters = MonsterSocietyState.decode(monsters.encode());
            ledger = monsters.disasters();
            ledger.refresh(monsters, 4 + MonsterDisasters.RECOVERY_DAYS - 1);
            assertEquals(MonsterDisasters.Phase.RECOVERY, ledger.reportedPhase(INCIDENT));
            assertFalse(poll(history, monsters, 106).changed());
            assertEquals(era, history.recognizedEra(REGION, 106));
            ledger.refresh(monsters, 4 + MonsterDisasters.RECOVERY_DAYS);
            assertTrue(poll(history, monsters, 107).changed());
            assertEquals(era, history.recognizedEra(REGION, 107));
            drain(history);
            history = ChronicleCodec.decode(ChronicleCodec.encode(history));
            assertEquals(era, history.recognizedEra(REGION, 106));
            assertEquals(era == Era.ESTABLISHED ? Era.VETERAN : era, history.recognizedEra(REGION, 107));
            assertFalse(poll(history, monsters, 108).changed());
            assertEquals(1, HistoricalArcs.crises(history, REGION, 0, 10, who -> false).size());
            assertTrue(GateEmergencyAdvisory.activeReports(monsters).isEmpty());
            assertEquals(2, ledger.incident(INCIDENT).orElseThrow().rank());
        }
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
