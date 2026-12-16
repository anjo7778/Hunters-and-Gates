package com.huntersandgates.society.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.raid.GateRaidRoster.*;
import static org.junit.jupiter.api.Assertions.*;

class GateRaidRosterTest {
    static Hunter hunter(int id, Rank rank) {
        return new Hunter(new UUID(77, id), rank, true, true, true, false);
    }

    static List<Hunter> team(int total, int qualifying, Rank rank) {
        var result = new ArrayList<Hunter>();
        for (int i = 0; i < total; i++) result.add(hunter(i, i < qualifying ? rank : Rank.E));
        return result;
    }

    @Test void thresholdsAndIndependentShortages() {
        check(Gate.E, 3, 3, Rank.E);
        check(Gate.D, 5, 2, Rank.D);
        check(Gate.C, 8, 4, Rank.C);
        check(Gate.B, 10, 3, Rank.A);
        check(Gate.A, 15, 10, Rank.A);
        check(Gate.S, 2, 2, Rank.S);
        assertTrue(inspect(Gate.D, team(5, 2, Rank.S)).rosterMet());
        assertTrue(inspect(Gate.C, team(8, 4, Rank.A)).rosterMet());
        assertTrue(inspect(Gate.E, team(3, 3, Rank.B)).rosterMet());
    }

    private static void check(Gate gate, int total, int quota, Rank rank) {
        var exact = team(total, quota, rank);
        assertTrue(inspect(gate, exact).rosterMet(), gate.name());
        var shortTeam = inspect(gate, exact.subList(0, total - 1));
        assertFalse(shortTeam.rosterMet());
        assertEquals(1, shortTeam.minimumAdditions());
        assertEquals(gate == Gate.S ? 0 : 1, shortTeam.missingHunters());
        exact.set(0, hunter(0, gate == Gate.E ? Rank.UNKNOWN : Rank.E));
        var low = inspect(gate, exact);
        assertFalse(low.rosterMet());
        assertEquals(1, low.missingRank());
        assertEquals(gate == Gate.E ? 1 : 0, low.missingHunters());
    }

    @Test void anSSubstitutesOnlyForTheARankCondition() {
        var shortTeam = inspect(Gate.A, team(14, 1, Rank.S));
        assertEquals(0, shortTeam.missingRank());
        assertEquals(1, shortTeam.missingHunters());
        assertFalse(shortTeam.rosterMet());
        assertTrue(inspect(Gate.A, team(15, 1, Rank.S)).rosterMet());
        var lower = inspect(Gate.A, team(15, 2, Rank.A));
        assertEquals(8, lower.missingRank());
        assertTrue(lower.oneSInstead());
        assertEquals(1, lower.minimumAdditions());
        var b = team(10, 2, Rank.A);
        b.set(2, hunter(2, Rank.S));
        assertEquals(1, inspect(Gate.B, b).missingRank());
        assertFalse(inspect(Gate.B, team(10, 10, Rank.S)).rosterMet());
    }

    @SuppressWarnings("deprecation") // Legacy callers may still supply flags. They cannot grant authority.
    @Test void specialChecksAreIndependentEvenWithEnoughSHunters() {
        var report = inspect(Gate.S, team(2, 2, Rank.S));
        assertTrue(report.rosterMet());
        assertEquals(Set.of(Special.GUILD_COORDINATION, Special.ASSOCIATION_APPROVAL), report.missingSpecial(false,false));
        // Neither bare flag identifies a Gate, a member or a current authority.
        assertEquals(report.missingSpecial(false,false), report.missingSpecial(true,true));
        assertEquals(report.missingSpecial(false,false), report.missingSpecial(true,false));
        assertEquals(report.missingSpecial(false,false), report.missingSpecial(false,true));
        assertFalse(inspect(Gate.S, team(15, 1, Rank.S)).rosterMet());
        assertFalse(inspect(Gate.S, team(2, 2, Rank.SS)).rosterMet());
    }

    @Test void everyRowExcludesInvalidPeopleAndConflictingIdentities() {
        for (var gate : Gate.values()) {
            var roster = team(Math.max(gate.minimum, gate.quota), gate.quota, gate.quotaRank);
            var first = roster.getFirst();
            var id = first.id();
            roster.add(first);
            var duplicate = inspect(gate, roster);
            assertEquals(roster.size() - 1, duplicate.eligible());
            assertFalse(duplicate.rosterMet());
            assertEquals(Set.of(Issue.DUPLICATE), duplicate.issues().get(id));
            roster.removeLast();
            for (var invalid : List.of(
                    new Hunter(id, first.rank(), false, true, true, false),
                    new Hunter(id, first.rank(), true, false, true, false),
                    new Hunter(id, first.rank(), true, true, false, false),
                    new Hunter(id, first.rank(), true, true, true, true))) {
                roster.set(0, invalid);
                var report = inspect(gate, roster);
                assertEquals(roster.size() - 1, report.eligible());
                assertEquals(1, report.missingRank());
                assertFalse(report.rosterMet());
                roster.add(first);
                var conflict = inspect(gate, roster);
                assertTrue(conflict.issues().get(id).contains(Issue.CONFLICTING_RECORDS));
                assertEquals(report.eligible(), conflict.eligible());
                roster.removeLast();
            }
        }
    }

    @Test void unassessedRanksNeverBecomeEByDefault() {
        assertEquals(Rank.UNKNOWN, Rank.registered(null));
        assertEquals(Rank.UNKNOWN, Rank.registered("unverified"));
        assertEquals(Rank.C, Rank.registered("C"));
        assertThrows(IllegalArgumentException.class, () -> Gate.assessed(0));
        assertThrows(IllegalArgumentException.class, () -> Gate.assessed(7));
    }
}
