package com.huntersandgates.history;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;
import static org.junit.jupiter.api.Assertions.*;

class HistoricalStoryTest {
    private static final UUID NORTH = new UUID(317, 1), SOUTH = new UUID(317, 2);
    private static final UUID A = new UUID(317, 3), B = new UUID(317, 4), GUILD = new UUID(317, 5);
    private static UUID id(long n) { return new UUID(320, n); }

    private static WorldChronicle history() {
        return WorldChronicle.newWorld(123, 10, Era.ESTABLISHED, List.of(NORTH, SOUTH));
    }
    private static Event record(long n, long cycle, UUID region, Kind kind, List<UUID> subjects,
                                List<UUID> causes) {
        return new Event(id(n), cycle, region, kind, Origin.COMMITTED, Visibility.PUBLIC, subjects, causes);
    }
    private static HistoricalRelations.View relation(WorldChronicle h) {
        return HistoricalRelations.between(h, NORTH, A, B, who -> true).orElseThrow();
    }

    @Test void voluntaryCompetitionIsNotAnAutomaticRivalry() {
        var h = history();
        h.observe(record(1, 11, NORTH, Kind.COMPETITION_COMPLETED, List.of(B, A), List.of()));
        assertEquals(HistoricalRelations.Status.UNKNOWN, relation(h).status());
        assertEquals(1, relation(h).completedCompetitions());
        h.observe(record(2, 12, NORTH, Kind.ALLIANCE, List.of(A, B), List.of()));
        assertEquals(HistoricalRelations.Status.ALLIED, relation(h).status());
        h.observe(record(3, 13, NORTH, Kind.RIVALRY, List.of(A, B), List.of(id(2))));
        assertEquals(HistoricalRelations.Status.RIVALS, relation(h).status());
        h.observe(record(4, 14, NORTH, Kind.CONFLICT_STARTED, List.of(A, B), List.of(id(3))));
        assertEquals(HistoricalRelations.Status.IN_CONFLICT, relation(h).status());
        h.observe(record(5, 15, NORTH, Kind.CONFLICT_ENDED, List.of(B, A), List.of(id(4))));
        assertEquals(HistoricalRelations.Status.NEUTRAL, relation(h).status());
        assertEquals(1, relation(h).completedCompetitions());
        assertTrue(HistoricalRelations.between(h, SOUTH, A, B, who -> true).isEmpty());
        assertTrue(HistoricalRelations.between(h, NORTH, A, B, who -> !who.equals(B)).isEmpty());
        assertEquals(relation(h), relation(ChronicleCodec.decode(ChronicleCodec.encode(h))));
    }

    @Test void sameCycleConflictsNeedCausalEvidenceInsteadOfUuidOrdering() {
        var h = history();
        h.observe(record(1, 11, NORTH, Kind.ALLIANCE, List.of(A, B), List.of()));
        h.observe(record(2, 11, NORTH, Kind.CONFLICT_STARTED, List.of(A, B), List.of()));
        assertEquals(HistoricalRelations.Status.UNRESOLVED, relation(h).status());
        h.observe(record(3, 11, NORTH, Kind.RELATION_NEUTRAL, List.of(A, B), List.of(id(1), id(2))));
        assertEquals(HistoricalRelations.Status.NEUTRAL, relation(h).status());
        assertEquals(List.of(id(3)), relation(h).currentEvidence());
    }

    @Test void successionUsesExplicitOrganizationAndLeaderRoles() {
        var h = history();
        h.observe(record(1, 11, NORTH, Kind.SUCCESSION, List.of(GUILD, A, B), List.of()));
        h.observe(record(2, 12, NORTH, Kind.SUCCESSION, List.of(GUILD, B, A), List.of(id(1))));
        h.observe(record(3, 13, NORTH, Kind.GUILD_LEADERSHIP_REPORTED, List.of(), List.of()));
        var records = HistoricalRelations.succession(h, GUILD, 10, who -> true);
        assertEquals(2, records.size());
        assertEquals(B, records.getFirst().outgoingLeader());
        assertEquals(A, records.getFirst().incomingLeader());
        assertTrue(HistoricalRelations.succession(h, GUILD, 10, who -> !who.equals(A)).isEmpty());
    }

    @Test void disasterStoryDevelopsOnlyFromLinkedCommittedChapters() {
        var h = history();
        h.observe(record(1, 11, NORTH, Kind.GATE_DISASTER, List.of(), List.of()));
        h.observe(record(2, 12, NORTH, Kind.CRISIS_RECOVERED, List.of(), List.of(id(1))));
        assertEquals(HistoricalArcs.Stage.INCIDENT, arcs(h).getFirst().stage());
        h.observe(record(3, 13, NORTH, Kind.RESPONSE_STARTED, List.of(), List.of(id(1))));
        h.observe(record(4, 14, NORTH, Kind.SUCCESSION, List.of(GUILD, A, B), List.of(id(1))));
        assertEquals(HistoricalArcs.Stage.RESPONSE, arcs(h).getFirst().stage());
        h.observe(record(5, 15, NORTH, Kind.RECOVERY_STARTED, List.of(), List.of(id(3))));
        assertEquals(HistoricalArcs.Stage.RECOVERY, arcs(h).getFirst().stage());
        h.observe(record(6, 16, SOUTH, Kind.CRISIS_RECOVERED, List.of(), List.of(id(5))));
        assertEquals(HistoricalArcs.Stage.RECOVERY, arcs(h).getFirst().stage());
        h.observe(record(7, 17, NORTH, Kind.CRISIS_RECOVERED, List.of(), List.of(id(5))));
        var resolved = arcs(h).getFirst();
        assertEquals(HistoricalArcs.Stage.RESOLVED, resolved.stage());
        assertEquals(5, resolved.chapterCount());
        assertEquals(resolved, arcs(ChronicleCodec.decode(ChronicleCodec.encode(h))).getFirst());
    }

    @Test void unrelatedIncidentsAndRumorsCannotManufactureARecovery() {
        var h = history();
        h.observe(record(1, 11, NORTH, Kind.GATE_DISASTER, List.of(), List.of()));
        h.observe(record(2, 12, NORTH, Kind.MONSTER_THREAT, List.of(), List.of()));
        h.observe(record(3, 13, NORTH, Kind.RESPONSE_STARTED, List.of(), List.of(id(1), id(2))));
        h.observe(record(4, 14, NORTH, Kind.MONSTER_CONFLICT, List.of(), List.of(id(1))));
        h.observe(new Event(id(5), 15, NORTH, Kind.RESPONSE_STARTED, Origin.RUMOR,
                Visibility.PUBLIC, List.of(), List.of(id(2))));
        h.observe(record(6, 16, NORTH, Kind.RECOVERY_STARTED, List.of(), List.of(id(4))));
        assertTrue(arcs(h).stream().allMatch(arc -> arc.stage() == HistoricalArcs.Stage.INCIDENT));
        h.observe(record(7, 17, NORTH, Kind.MONSTER_CONFLICT, List.of(), List.of(id(2))));
        h.observe(record(8, 18, NORTH, Kind.RECOVERY_STARTED, List.of(), List.of(id(7))));
        h.observe(record(9, 19, NORTH, Kind.MONSTER_RECOVERY, List.of(), List.of(id(8))));
        assertEquals(HistoricalArcs.Stage.RESOLVED, arcs(h).getFirst().stage());
        assertEquals(HistoricalArcs.Stage.INCIDENT, arcs(h).getLast().stage());
    }

    @Test void currentDisclosureRedactsActorLinkedRecordsAndCausalReferences() {
        var h = history();
        h.observe(record(1, 11, NORTH, Kind.GATE_DISASTER, List.of(A), List.of()));
        h.observe(record(2, 12, NORTH, Kind.RESPONSE_STARTED, List.of(B), List.of(id(1))));
        assertTrue(HistoricalArcs.crises(h, NORTH, 0, 10, who -> !who.equals(A)).isEmpty());
        var anonymous = h.publicPage(0, 10).stream().filter(e -> e.id().equals(id(2))).findFirst().orElseThrow();
        assertTrue(anonymous.subjects().isEmpty() && anonymous.causes().isEmpty());
        var redacted = h.publicPage(0, 10, who -> !who.equals(A)).stream()
                .filter(e -> e.id().equals(id(2))).findFirst().orElseThrow();
        assertEquals(List.of(B), redacted.subjects());
        assertTrue(redacted.causes().isEmpty());
        var disclosed = h.publicPage(0, 10, who -> true).stream()
                .filter(e -> e.id().equals(id(2))).findFirst().orElseThrow();
        assertEquals(List.of(id(1)), disclosed.causes());
    }

    private static List<HistoricalArcs.Arc> arcs(WorldChronicle h) {
        return HistoricalArcs.crises(h, NORTH, 0, 10, who -> true);
    }
}
