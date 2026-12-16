package com.huntersandgates.society.commerce;

import com.huntersandgates.society.commerce.OrganizationsState.Branch;
import com.huntersandgates.society.commerce.OrganizationsState.Organization;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RegionalOfferTest {
    private static final UUID OFFICE = new UUID(31, 1), RIVAL = new UUID(31, 2);
    private static final UUID RECRUIT = new UUID(31, 3), OTHER = new UUID(31, 4);
    private static final UUID ID = new UUID(31, 5);
    private static final RegionalOffer OPEN = new RegionalOffer(ID, OFFICE, RECRUIT, 7, 16, true);

    private static Organization savedOffice() throws IOException {
        var state = new OrganizationsState();
        var org = new Organization(OFFICE);
        var office = new Branch(1, 6);
        office.offer = ID;
        office.lastOfferCycle = office.lastWorkCycle = org.lastCycle = 7;
        org.branches.put(1, office);
        state.organizations.put(OFFICE, org);
        state.ownedOffers.add(ID);
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(state.toTag(), new DataOutputStream(bytes));
        var restored = OrganizationsState.fromTag(NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
        assertEquals(state.toTag(), restored.toTag());
        return restored.organization(OFFICE);
    }

    @Test void changedAllegianceBlocksTheOriginalOfficeAfterReload() throws IOException {
        var office = savedOffice().branches().getFirst();
        assertTrue(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 9, 9));
        for (var newGuild : List.of(OFFICE, RIVAL)) {
            assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, newGuild, false, 9, 9));
            assertTrue(OPEN.shouldWithdraw(OFFICE, office, RECRUIT, newGuild, false, 9));
        }
        assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, null, true, 9, 9));
        assertTrue(OPEN.shouldWithdraw(OFFICE, office, RECRUIT, null, true, 9));
        assertFalse(OPEN.shouldWithdraw(OFFICE, office, RECRUIT, null, false, 9));
    }

    @Test void closedExpiredAndPredatedDecisionsCannotSettle() throws IOException {
        var office = savedOffice().branches().getFirst();
        assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 6, 6));
        assertTrue(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 16, 16));
        assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 17, 16));
        assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 16, 17));
        assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 9, 10));
        assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 9, -1));
        assertFalse(OPEN.shouldWithdraw(OFFICE, office, RECRUIT, null, false, 16));
        assertTrue(OPEN.shouldWithdraw(OFFICE, office, RECRUIT, null, false, 17));
        var closed = new RegionalOffer(ID, OFFICE, RECRUIT, 7, 16, false);
        assertFalse(closed.canConsider(OFFICE, office, RECRUIT, null, false, 9, 9));
        assertFalse(closed.shouldWithdraw(OFFICE, office, RECRUIT, OFFICE, true, 17));
    }

    @Test void foreignOrReplacedOfferCannotBeScoredOrWithdrawnByThisOffice() throws IOException {
        var office = savedOffice().branches().getFirst();
        assertFalse(OPEN.canConsider(RIVAL, office, RECRUIT, null, false, 9, 9));
        assertFalse(OPEN.shouldWithdraw(RIVAL, office, RECRUIT, OFFICE, false, 9));
        assertFalse(OPEN.canConsider(OFFICE, office, OTHER, null, false, 9, 9));
        assertFalse(OPEN.shouldWithdraw(OFFICE, office, OTHER, RIVAL, true, 9));
        var stale = new RegionalOffer(ID, OFFICE, RECRUIT, 5, 14, true);
        assertFalse(stale.belongsTo(OFFICE, office));
        office.offer = OTHER;
        assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 9, 9));
        assertFalse(OPEN.shouldWithdraw(OFFICE, office, RECRUIT, RIVAL, false, 9));
        office.offer = ID;
        office.funded = false;
        assertFalse(OPEN.canConsider(OFFICE, office, RECRUIT, null, false, 9, 9));
    }

    @Test void aWithdrawnOfferReleasesOnlyItsOwnShareOfTheSavedPayrollBudget() throws IOException {
        var org = savedOffice();
        var office = org.branches().getFirst();
        var policy = org.fiscal();
        var stale = new GuildFiscalRecovery.OpenOffer(ID, 16, 40, 10);
        var live = new GuildFiscalRecovery.OpenOffer(OTHER, 17, 60, 20);
        var both = List.of(stale, live);
        assertFalse(policy.permitsWithOffers(205, 100, 25, 9, both, null));
        assertTrue(OPEN.shouldWithdraw(OFFICE, office, RECRUIT, RIVAL, false, 9));
        // Native withdrawal leaves the other office's obligation intact.
        var remaining = List.of(live);
        assertTrue(policy.permitsWithOffers(205, 100, 25, 9, remaining, null));
        assertFalse(policy.permitsWithOffers(204, 100, 25, 9, remaining, null));
        assertFalse(policy.permitsWithOffers(205, 100, 50, 9, remaining, ID));
        assertTrue(policy.permitsWithOffers(180, 100, 80, 9, remaining, OTHER));
        // Once signed, the bonus has left the treasury and the new salary belongs to payroll.
        assertFalse(policy.permitsWithOffers(120, 120, 80, 9, List.of(), OTHER));
        assertFalse(policy.permitsWithOffers(120, 120, 1, 9, List.of(), null));
    }
}
