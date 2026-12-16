package com.huntersandgates.society.commerce;

import java.io.*;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.commerce.GuildRaidMandate.Mode.*;
import static com.huntersandgates.society.commerce.GuildRaidMandate.Notice.*;
import static org.junit.jupiter.api.Assertions.*;

class GuildRaidMandateTest {
    private static final UUID GUILD = new UUID(43, 1), OWNER = new UUID(43, 2), VICE = new UUID(43, 3);
    private static final UUID ORDER = new UUID(43, 4);
    private static final GuildRaidMandate LIMIT = new GuildRaidMandate(ORDER, GUILD, OWNER, VICE, HYBRID, 7, 11, 17, 50);

    private static CommerceState ledger(GuildRaidMandate instruction) {
        var state = new CommerceState();
        var org = new OrganizationsState.Organization(GUILD);
        org.observedOwner = OWNER;
        org.lastCycle = 7;
        if (instruction != null) assertTrue(org.replaceRaidMandate(null, instruction));
        state.organizations.organizations.put(GUILD, org);
        return state;
    }

    private static CommerceState restart(CommerceState state) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(state.toTag(), new DataOutputStream(bytes));
        var loaded = CommerceState.fromTag(NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
        assertEquals(state.toTag(), loaded.toTag());
        return loaded;
    }

    @Test void oldOrganizationsRemainManualAndRevocationDoesNotRestoreADelegation() throws IOException {
        var legacy = restart(ledger(null));
        var org = legacy.organizations.organization(GUILD);
        assertNull(org.raidMandate());
        assertNull(org.raidPolicyRevision());
        assertTrue(org.replaceRaidMandate(null, LIMIT));
        var loaded = restart(legacy);
        assertEquals(LIMIT, loaded.organizations.organization(GUILD).raidMandate());
        var active = loaded.organizations.organization(GUILD);
        assertTrue(active.replaceRaidMandate(ORDER, null));
        var revision = active.raidPolicyRevision();
        assertNotNull(revision);
        assertNotEquals(ORDER, revision);
        var manual = restart(loaded).organizations.organization(GUILD);
        assertNull(manual.raidMandate());
        assertEquals(revision, manual.raidPolicyRevision());
        assertFalse(manual.replaceRaidMandate(null, LIMIT));
        assertFalse(manual.replaceRaidMandate(ORDER, LIMIT));
        assertEquals(revision, manual.raidPolicyRevision());
        var renewed = new GuildRaidMandate(new UUID(43, 5), GUILD, OWNER, VICE, AUTONOMOUS, 8, 11, 17, 50);
        assertTrue(manual.replaceRaidMandate(revision, renewed));
        assertFalse(manual.replaceRaidMandate(revision, null));
        assertEquals(renewed.id(), manual.raidPolicyRevision());
    }

    @Test void aStricterRoleEscalatesOnlyCurrentQuotesAndCannotRestoreAnOldGrant() throws IOException {
        var state = ledger(LIMIT);
        var org = state.organizations.organization(GUILD);
        var updated = new GuildRaidMandate(new UUID(43, 5), GUILD, OWNER, VICE, AUTONOMOUS, 8, 11, 10, 50);
        assertTrue(org.replaceRaidMandate(ORDER, updated));
        var current = restart(state).organizations.organization(GUILD).raidMandate();
        assertEquals(GuildRaidMandate.Decision.REFUSED, current.review(ORDER, GUILD, OWNER, VICE, 9, 17));
        assertEquals(GuildRaidMandate.Decision.OWNER_REVIEW, current.review(updated.id(), GUILD, OWNER, VICE, 9, 17));
        assertFalse(current.permits(updated.id(), GUILD, OWNER, VICE, 9, 17));
        assertEquals(GuildRaidMandate.Decision.WITHIN_LIMITS, current.review(updated.id(), GUILD, OWNER, VICE, 9, 10));
        assertEquals(GuildRaidMandate.Decision.REFUSED, current.review(updated.id(), GUILD, OWNER, VICE, 11, 17));
        assertEquals(GuildRaidMandate.Decision.REFUSED, current.review(updated.id(), GUILD, OWNER, VICE, 9, Long.MAX_VALUE));
    }

    @Test void invalidationOutsideOwnerAdministrationAlsoPersists() throws IOException {
        var state = ledger(LIMIT);
        state.organizations.organization(GUILD).revokeRaidMandate();
        var manual = restart(state).organizations.organization(GUILD);
        assertNull(manual.raidMandate());
        assertNotNull(manual.raidPolicyRevision());
        assertFalse(manual.replaceRaidMandate(null, LIMIT));
        var tag = ledger(LIMIT).organizations.toTag();
        var row = tag.getList("organizations", Tag.TAG_COMPOUND).getCompound(0);
        row.putUUID("manual_raid_revision", ORDER);
        assertThrows(IllegalArgumentException.class, () -> OrganizationsState.fromTag(tag));
        row.remove("raid_mandate");
        row.putString("manual_raid_revision", "bad");
        assertThrows(IllegalArgumentException.class, () -> OrganizationsState.fromTag(tag));
    }

    private static GuildRaidMandate.Notice notice(OrganizationsState.Organization org, UUID revision,
                                                   long cost, long balance) {
        var open = List.of(new GuildFiscalRecovery.OpenOffer(new UUID(43, 6), 10, 20, 10));
        return GuildRaidMandate.notice(org, revision, GUILD, OWNER, VICE, 9, cost, issued -> true,
                amount -> org.fiscal().permitsWithOffers(balance, 50, amount, 9, open, null));
    }

    @Test void onlyAnAffordableRoutineQuoteCanPassTheFinancialCheck() {
        for (var reason : GuildRaidMandate.Notice.values()) {
            var expected = switch (reason) {
                case ROUTINE -> GuildRaidMandate.Decision.WITHIN_LIMITS;
                case ABOVE_LIMIT -> GuildRaidMandate.Decision.OWNER_REVIEW;
                default -> GuildRaidMandate.Decision.REFUSED;
            };
            assertEquals(expected, reason.decision);
            assertFalse(new GuildRaidMandate.Alert(reason, true).message().isBlank());
        }
        var blocked = new GuildRaidMandate.Alert(ROUTINE, true);
        assertTrue(blocked.message().contains("lacks permission"));
        assertFalse(new GuildRaidMandate.Alert(ROUTINE, false).message().contains("lacks permission"));
    }

    @Test void ownerCanDistinguishConsentFromAnUnfundedProposal() throws IOException {
        var state = restart(ledger(LIMIT));
        var org = state.organizations.organization(GUILD);
        var before = state.toTag();
        // Payroll 50, open bonus and salary 30, owner reserve 50.
        assertEquals(ROUTINE, notice(org, ORDER, 17, 147));
        assertEquals(ABOVE_LIMIT, notice(org, ORDER, 18, 148));
        assertEquals(RESERVE, notice(org, ORDER, 18, 147));
        assertEquals(RESERVE, notice(org, ORDER, 17, 146));
        assertEquals(BUDGET_BLOCKED, notice(org, ORDER, 17, 96));
        assertEquals(ROUTINE, notice(org, ORDER, 17, 147));
        assertEquals(before, state.toTag());
        for (long day = 7; day <= 9; day++) {
            org.lastCycle = day;
            org.fiscal = org.fiscal.observe(day, 0, 50);
        }
        var frozen = restart(state).organizations.organization(GUILD);
        assertEquals(BUDGET_BLOCKED, notice(frozen, ORDER, 18, 1000));
    }

    @Test void policyReplacementAndRevocationInvalidateEarlierAdvice() throws IOException {
        var state = restart(ledger(null));
        var org = state.organizations.organization(GUILD);
        assertEquals(MANUAL_REVIEW, notice(org, null, 17, 147));
        assertTrue(org.replaceRaidMandate(null, LIMIT));
        assertEquals(ROUTINE, notice(org, ORDER, 17, 147));
        var next = new GuildRaidMandate(new UUID(43, 5), GUILD, OWNER, VICE, AUTONOMOUS, 8, 11, 10, 60);
        assertTrue(org.replaceRaidMandate(ORDER, next));
        state = restart(state);
        org = state.organizations.organization(GUILD);
        assertEquals(STALE, notice(org, ORDER, 17, 157));
        assertEquals(ABOVE_LIMIT, notice(org, next.id(), 17, 157));
        assertEquals(RESERVE, notice(org, next.id(), 10, 149));
        assertEquals(ROUTINE, notice(org, next.id(), 10, 150));
        assertTrue(org.replaceRaidMandate(next.id(), null));
        org = restart(state).organizations.organization(GUILD);
        assertEquals(STALE, notice(org, next.id(), 10, 150));
        assertEquals(STALE, notice(org, null, 10, 150));
        assertEquals(MANUAL_REVIEW, notice(org, org.raidPolicyRevision(), 10, 150));
    }

    @Test void staleProposalsCannotTriggerAConsentRequestOrAccessTheBudget() throws IOException {
        var org = restart(ledger(LIMIT)).organizations.organization(GUILD);
        java.util.function.LongPredicate unread = value -> fail("Unexpected lookup");
        assertEquals(STALE, GuildRaidMandate.notice(org, ORDER, GUILD, OWNER, VICE, 11, 18, unread, unread));
        assertEquals(STALE, GuildRaidMandate.notice(org, ORDER, GUILD, VICE, OWNER, 9, 18, unread, unread));
        assertEquals(STALE, GuildRaidMandate.notice(org, ORDER, GUILD, OWNER, OWNER, 9, 18, unread, unread));
        assertEquals(STALE, GuildRaidMandate.notice(org, ORDER, OWNER, OWNER, VICE, 9, 18, unread, unread));
        assertEquals(STALE, GuildRaidMandate.notice(org, ORDER, GUILD, OWNER, VICE, 9, Long.MAX_VALUE, unread, unread));
        assertEquals(UNAVAILABLE, GuildRaidMandate.notice(org, ORDER, GUILD, OWNER, VICE, 9, 18, t -> false, unread));
    }

    @Test void authorityAndExactLimitsSurviveRestart() throws IOException {
        var mandate = restart(ledger(LIMIT)).organizations.organization(GUILD).raidMandate();
        assertTrue(mandate.permits(ORDER, GUILD, OWNER, VICE, 7, 17));
        assertFalse(mandate.permits(ORDER, GUILD, OWNER, VICE, 7, 18));
        assertFalse(mandate.permits(ORDER, GUILD, OWNER, VICE, 7, -1));
        assertFalse(mandate.permits(ORDER, GUILD, OWNER, VICE, 6, 0));
        assertFalse(mandate.permits(ORDER, GUILD, OWNER, VICE, 11, 0));
        assertFalse(mandate.permits(ORDER, OWNER, OWNER, VICE, 8, 17));
        assertFalse(mandate.permits(ORDER, GUILD, GUILD, VICE, 8, 17));
        assertFalse(mandate.permits(ORDER, GUILD, OWNER, OWNER, 8, 17));
        var renewed = new GuildRaidMandate(new UUID(43, 5), GUILD, OWNER, VICE, AUTONOMOUS, 7, 11, 17, 50);
        assertFalse(renewed.permits(ORDER, GUILD, OWNER, VICE, 8, 17));
        var huge = new GuildRaidMandate(ORDER, GUILD, OWNER, VICE, HYBRID, 7, 11, Long.MAX_VALUE, 1);
        assertFalse(huge.permits(ORDER, GUILD, OWNER, VICE, 8, Long.MAX_VALUE));
    }

    @Test void payrollOffersAndReserveAreProtectedBeforeAnyOptionalFee() throws IOException {
        var org = restart(ledger(LIMIT)).organizations.organization(GUILD);
        var open = List.of(new GuildFiscalRecovery.OpenOffer(new UUID(43, 6), 10, 20, 10));
        long required = 17 + org.raidMandate().extraReserve();
        assertTrue(org.fiscal().permitsWithOffers(147, 50, required, 9, open, null));
        assertFalse(org.fiscal().permitsWithOffers(146, 50, required, 9, open, null));
        assertFalse(org.fiscal().permitsWithOffers(147, 51, required, 9, open, null));
        var recovery = org.fiscal();
        for (long day = 7; day <= 9; day++) recovery = recovery.observe(day, 0, 50);
        assertFalse(recovery.permitsWithOffers(1000, 50, required, 9, open, null));
    }

    @Test void malformedOrTransplantedAuthorityCannotDefaultToFreeSpending() {
        var tag = LIMIT.save();
        assertThrows(IllegalArgumentException.class, () -> GuildRaidMandate.load(tag, OWNER, OWNER));
        assertThrows(IllegalArgumentException.class, () -> GuildRaidMandate.load(tag, GUILD, VICE));
        tag.remove("extra_reserve");
        assertThrows(IllegalArgumentException.class, () -> GuildRaidMandate.load(tag, GUILD, OWNER));
        assertThrows(IllegalArgumentException.class, () -> new GuildRaidMandate(ORDER, GUILD, OWNER, VICE, MANUAL, 7, 11, 17, 0));
    }
}
