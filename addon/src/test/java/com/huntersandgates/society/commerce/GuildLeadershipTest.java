package com.huntersandgates.society.commerce;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.commerce.OrganizationsState.*;
import static org.junit.jupiter.api.Assertions.*;

class GuildLeadershipTest {
    private static final UUID GUILD = new UUID(47, 1), OWNER = new UUID(47, 2), MASTER = new UUID(47, 3);
    private static final UUID DEPUTY = new UUID(47, 4), OTHER = new UUID(47, 5);

    private static OrganizationsState established() {
        var state = new OrganizationsState();
        var row = new Organization(GUILD);
        row.observedOwner = OWNER;
        row.leader = MASTER;
        row.leaderSince = 7;
        row.lastCycle = 9;
        row.challenger = DEPUTY;
        row.resolveChallenge = 11;
        row.fiscal = row.fiscal.observe(9, 1200, 400);
        state.organizations.put(GUILD, row);
        return fromTag(state.toTag());
    }

    @Test void ownershipChangeCannotCarryOverAnOldNpcMasterBetweenReconciliations() {
        var state = established();
        var checkpoint = state.toTag();
        var members = Map.of(MASTER, "Same", DEPUTY, "Deputy");
        var row = state.organization(GUILD);
        assertEquals(MASTER, currentLeader(row, OWNER, "Same", members));
        assertNull(currentLeader(row, OTHER, "Same", members));
        assertNull(currentLeader(row, null, "Same", members));
        assertEquals(checkpoint, state.toTag());
        assertNull(currentLeader(fromTag(checkpoint).organization(GUILD), OTHER, "Deputy", members));
    }

    @Test void aVacancyCannotPromoteANameMatchOrThePendingChallengerOnRead() {
        var state = established();
        var checkpoint = state.toTag();
        var living = Map.of(DEPUTY, "Same", OTHER, "Officer");
        assertNull(currentLeader(state.organization(GUILD), OWNER, "Same", living));
        assertEquals(checkpoint, state.toTag());
        var restored = fromTag(checkpoint);
        var row = restored.organization(GUILD);
        assertEquals(DEPUTY, row.challengerId());
        assertNull(currentLeader(row, OWNER, "Same", living));
        row.leader = null;
        assertNull(currentLeader(row, OWNER, "Same", living));
        // Only the normal reconciliation writes a successor. A rename does not change their identity.
        row.leader = OTHER;
        assertEquals(OTHER, currentLeader(fromTag(restored.toTag()).organization(GUILD), OWNER, "Same", living));
        assertEquals(9, row.lastCycle());
        assertEquals(9, row.fiscal().observedCycle());
    }

    @Test void onlyUniqueUnreconciledNamesCanIdentifyFoundingLeadership() {
        var living = Map.of(MASTER, "Founding", DEPUTY, "Deputy");
        assertEquals(MASTER, currentLeader(null, OWNER, "Founding", living));
        assertNull(currentLeader(null, OWNER, "Founding", Map.of(MASTER, "Founding", DEPUTY, "Founding")));
        var pending = new Organization(GUILD);
        pending.observedOwner = OWNER;
        assertEquals(MASTER, currentLeader(pending, OWNER, "Founding", living));
        assertNull(currentLeader(pending, OTHER, "Founding", living));
    }
}
