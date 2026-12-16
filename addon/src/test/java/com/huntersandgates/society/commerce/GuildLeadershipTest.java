package com.huntersandgates.society.commerce;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.commerce.OrganizationsState.*;
import static org.junit.jupiter.api.Assertions.*;

class GuildLeadershipTest {
    private static final UUID GUILD = new UUID(47, 1), OWNER = new UUID(47, 2), MASTER = new UUID(47, 3);
    private static final UUID DEPUTY = new UUID(47, 4), OTHER = new UUID(47, 5);

    @Test void deferredGuildsRetryAfterTheDailyPassWithoutBlockingOthersOrBackBilling() {
        var state = established();
        state.pendingCycle = 10;
        state.pending.addAll(java.util.List.of(GUILD, OTHER, DEPUTY));
        assertEquals(GUILD, state.nextGuild(10));
        assertTrue(state.finishGuild(true));
        state = fromTag(state.toTag());
        assertEquals(OTHER, state.nextGuild(10));
        assertTrue(state.finishGuild(false));
        assertEquals(DEPUTY, state.nextGuild(10));
        assertTrue(state.finishGuild(true));
        state = fromTag(state.toTag());
        assertEquals(GUILD, state.nextGuild(10));
        assertTrue(state.finishGuild(true));
        assertEquals(DEPUTY, state.nextGuild(10));
        assertTrue(state.finishGuild(false));
        state = fromTag(state.toTag());
        assertEquals(GUILD, state.nextGuild(10));
        assertFalse(state.finishGuild(true), "An unchanged wait should not dirty the queue");
        assertNull(state.nextGuild(11));
        assertTrue(state.finishGuild(false));
        assertTrue(state.pending.isEmpty());
        assertEquals(0, state.cursor);
        assertNull(state.nextGuild(10));
    }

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

    private static Organization delegated(OrganizationsState state) {
        var row = state.organization(GUILD);
        var grant = new GuildRaidMandate(new UUID(47, 6), GUILD, OWNER, DEPUTY,
                GuildRaidMandate.Mode.HYBRID, 8, 20, 17, 50);
        assertTrue(row.replaceRaidMandate(null, grant));
        return row;
    }

    @Test void confirmedOfficeLossRotatesTheGrantOnceAcrossRestart() {
        var state = established();
        var row = delegated(state);
        var grant = row.raidMandate();
        var fiscal = row.fiscal();
        assertFalse(row.reconcileRaidOffice(OTHER, false, 1, 8, 9));
        assertFalse(row.reconcileRaidOffice(DEPUTY, true, 1, 8, 9));
        assertFalse(row.reconcileRaidOffice(DEPUTY, false, 1, 10, 9));
        assertFalse(row.reconcileRaidOffice(DEPUTY, false, 1, 7, 7));
        assertEquals(grant, row.raidMandate());
        assertTrue(row.reconcileRaidOffice(DEPUTY, false, 1, 8, 9));
        var revision = row.raidPolicyRevision();
        assertNotNull(revision);
        assertNotEquals(grant.id(), revision);
        var restored = fromTag(state.toTag()).organization(GUILD);
        assertNull(restored.raidMandate());
        assertFalse(restored.reconcileRaidOffice(DEPUTY, false, 1, 8, 9));
        assertFalse(restored.replaceRaidMandate(grant.id(), grant));
        assertEquals(revision, restored.raidPolicyRevision());
        assertEquals(fiscal, restored.fiscal());
        assertEquals(MASTER, restored.leaderId());
    }

    @Test void laterReappointmentOrRejoinCannotCarryThePriorGrant() {
        assertTrue(delegated(established()).reconcileRaidOffice(DEPUTY, true, 9, 8, 9));
        assertTrue(delegated(established()).reconcileRaidOffice(DEPUTY, true, 1, 9, 9));
    }

    @Test void confirmedDeputyLossInvalidatesOnlyThatGrantAcrossRestart() {
        var state = established();
        var row = delegated(state);
        var old = row.raidMandate();
        var fiscal = row.fiscal();
        assertFalse(row.reconcileRaidMandate(OWNER, null));
        assertFalse(row.reconcileRaidMandate(OWNER, OTHER));
        assertEquals(old, row.raidMandate());
        assertTrue(row.reconcileRaidMandate(OWNER, DEPUTY));
        var token = row.raidPolicyRevision();
        assertNotNull(token);
        var restored = fromTag(state.toTag()).organization(GUILD);
        assertNull(restored.raidMandate());
        assertFalse(restored.reconcileRaidMandate(OWNER, DEPUTY));
        assertEquals(token, restored.raidPolicyRevision());
        var replay = new GuildRaidMandate(new UUID(47, 7), GUILD, OWNER, DEPUTY,
                GuildRaidMandate.Mode.HYBRID, 10, 20, 17, 50);
        assertFalse(restored.replaceRaidMandate(old.id(), replay));
        assertEquals(fiscal, restored.fiscal());
        assertEquals(MASTER, restored.leaderId());
    }

    @Test void successionCannotCarryViceMasterAuthorityIntoTheNewOffice() {
        var state = established();
        var row = delegated(state);
        row.leader = null;
        row.challenger = null;
        row.resolveChallenge = -1;
        assertFalse(row.reconcileRaidMandate(OWNER, MASTER));
        assertEquals(50, row.raidMandate().extraReserve());
        row.leader = DEPUTY;
        assertTrue(row.reconcileRaidMandate(OWNER, null));
        var restored = fromTag(state.toTag()).organization(GUILD);
        assertEquals(DEPUTY, restored.leaderId());
        assertNull(restored.raidMandate());
        assertEquals(row.raidPolicyRevision(), restored.raidPolicyRevision());
        assertTrue(delegated(established()).reconcileRaidMandate(OTHER, null));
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
