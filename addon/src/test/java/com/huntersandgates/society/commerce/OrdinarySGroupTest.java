package com.huntersandgates.society.commerce;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.SoloSClearance;
import com.huntersandgates.society.raid.OrdinarySGroup;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.GateRightsState.*;
import static com.huntersandgates.society.raid.GateRaidRoster.*;
import static com.huntersandgates.society.raid.OrdinarySGroup.*;
import static com.huntersandgates.society.raid.OrdinarySGroup.Result.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual civic permissions and NPC succession. The two explicit native decisions are fixture inputs. */
class OrdinarySGroupTest {
    private static UUID id(int n) { return new UUID(933, n); }
    private static final UUID PLAYER = id(1), DEPUTY = id(2), MASTER = id(3), NEXT = id(4), EXTRA = id(5);
    private static final UUID GUILD = id(6), OWNER = id(7), ORDER = id(8), APPROVAL = id(9);
    private static final GateKey GATE = new GateKey(id(10), "minecraft:overworld");
    private static final Entrant ONE = member(PLAYER, null, Rank.S);
    private static final Entrant TWO = member(DEPUTY, GUILD, Rank.S);

    private static Entrant member(UUID id, UUID guild, Rank rank) {
        return new Entrant(new Hunter(id, rank, true, true, true, false), guild);
    }

    private static final class Fixture implements Records {
        CivicState civic = new CivicState();
        OrganizationsState organizations = new OrganizationsState();
        Party party = new Party(GATE, 6, PLAYER, List.of(ONE, TWO), null);
        long cycle = 10;
        Command authority = new Command(GUILD, MASTER, DEPUTY, id(11), 5, 18);
        Coordination order;
        Approval approval;
        int approvalReads;

        Fixture() {
            for (var person : List.of(PLAYER, DEPUTY, MASTER, NEXT, EXTRA))
                civic.observe(person, person.equals(PLAYER), "Private", 0, person.equals(EXTRA) ? "E" : "S",
                        CivicState.LicenseStatus.ACTIVE, 1);
            civic.conceal(DEPUTY, true);
            var org = new OrganizationsState.Organization(GUILD);
            org.leader = MASTER;
            org.observedOwner = OWNER;
            org.leaderSince = 4;
            org.lastCycle = 9;
            organizations.organizations.put(GUILD, org);
            endorse();
        }

        void endorse() {
            order = new Coordination(ORDER, bind(civic, party), authority, 7, 20);
            approval = new Approval(APPROVAL, order, 8, 15);
        }

        void reload() {
            civic = CivicState.fromJson(civic.toJson());
            organizations = OrganizationsState.fromTag(organizations.toTag());
        }

        public CivicState civic() { return civic; }
        public long currentCycle() { return cycle; }
        public Party currentParty() { return party; }
        public Coordination coordination(UUID id) { return order; }
        public Approval approval(UUID id) { approvalReads++; return approval; }
        public Command command(UUID guild, UUID operator) {
            if (authority == null || !GUILD.equals(guild) || !authority.operator().equals(operator)) return null;
            var current = OrganizationsState.currentLeader(organizations.organization(guild), OWNER, "Founding",
                    Map.of(MASTER, "Old", NEXT, "Successor", DEPUTY, "Deputy"));
            return authority.principal().equals(current) ? authority : null;
        }

        Result check() { return OrdinarySGroup.review(this, ORDER, APPROVAL); }
    }

    @Test void twoDistinctSHuntersAndMixedLargerGroupRequireBothDecisions() {
        var f = new Fixture();
        var before = f.civic.toJson();
        assertEquals(VERIFIED, f.check());
        f.reload();
        f.party = new Party(GATE, 6, PLAYER, List.of(TWO, ONE), null);
        assertEquals(VERIFIED, f.check());
        assertEquals(before, f.civic.toJson());
        assertTrue(f.civic.registration(DEPUTY).concealed());
        assertTrue(f.civic.news().isEmpty());
        f.party = new Party(GATE, 6, PLAYER, List.of(ONE, TWO, member(EXTRA, null, Rank.E)), null);
        assertEquals(NO_COORDINATION, f.check());
        f.endorse();
        assertEquals(VERIFIED, f.check());
        assertEquals(NO_COORDINATION, OrdinarySGroup.review(f, null, APPROVAL));
        assertEquals(NO_ASSOCIATION_APPROVAL, OrdinarySGroup.review(f, ORDER, null));
    }

    @Test void rejectDuplicateDeadReservedAndMisrepresentedHuntersBeforeApproval() {
        var f = new Fixture();
        for (var bad : List.of(ONE, member(EXTRA, null, Rank.S),
                new Entrant(new Hunter(DEPUTY, Rank.S, false, true, true, false), GUILD),
                new Entrant(new Hunter(DEPUTY, Rank.S, true, true, true, true), GUILD))) {
            f.party = new Party(GATE, 6, PLAYER, List.of(ONE, bad), null);
            assertEquals(INELIGIBLE_PARTY, f.check());
        }
        f.party = new Party(GATE, 6, PLAYER, List.of(ONE, TWO, ONE), null);
        assertEquals(INELIGIBLE_PARTY, f.check());
        f.party = new Party(GATE, 6, PLAYER, List.of(ONE, TWO), null);
        f.civic.observe(DEPUTY, false, "Private", 0, "S", CivicState.LicenseStatus.DECEASED, 10);
        f.reload();
        assertEquals(INELIGIBLE_PARTY, f.check());
        assertEquals(0, f.approvalReads);
    }

    @Test void changedGateDimensionLeaderMembershipAndOwnershipInvalidateCoordination() {
        var f = new Fixture();
        for (var key : List.of(new GateKey(id(12), GATE.dimension()), new GateKey(GATE.gateId(), "minecraft:the_end"))) {
            f.party = new Party(key, 6, PLAYER, List.of(ONE, TWO), null);
            assertEquals(NO_COORDINATION, f.check());
        }
        f.party = new Party(GATE, 5, PLAYER, List.of(ONE, TWO), null);
        assertEquals(INELIGIBLE_PARTY, f.check());
        f.party = new Party(GATE, 6, DEPUTY, List.of(ONE, TWO), null);
        assertEquals(NO_COORDINATION, f.check());
        for (var changed : List.of(member(NEXT, GUILD, Rank.S), member(DEPUTY, id(13), Rank.S))) {
            f.party = new Party(GATE, 6, PLAYER, List.of(ONE, changed), null);
            assertEquals(NO_COORDINATION, f.check());
        }
        f.party = new Party(GATE, 6, PLAYER, List.of(ONE, TWO), new Ownership(GUILD, OWNER, 100));
        f.endorse();
        f.reload();
        f.party = new Party(GATE, 6, PLAYER, List.of(ONE, TWO), new Ownership(GUILD, OWNER, 101));
        assertEquals(NO_COORDINATION, f.check());
    }

    @Test void deputyTitleAndOldOrdersCannotSurviveReassignmentOrSuccession() {
        var f = new Fixture();
        f.authority = null;
        assertEquals(NO_COORDINATION, f.check());
        f.authority = new Command(GUILD, MASTER, NEXT, id(15), 6, 18);
        assertEquals(NO_COORDINATION, f.check());
        f.authority = new Command(GUILD, MASTER, DEPUTY, id(16), 6, 18);
        assertEquals(NO_COORDINATION, f.check());
        var old = f.approval;
        f.endorse();
        f.approval = old;
        assertEquals(NO_ASSOCIATION_APPROVAL, f.check());
        f.endorse();
        assertEquals(VERIFIED, f.check());
        var org = f.organizations.organization(GUILD);
        org.leader = NEXT;
        org.leaderSince = 10;
        org.lastCycle = 10;
        f.reload();
        assertEquals(NO_COORDINATION, f.check());
    }

    @Test void expiredOrStaleApprovalsAndEarlyOrExpiredAuthorityFailClosed() {
        var f = new Fixture();
        f.cycle = 6;
        assertEquals(NO_COORDINATION, f.check());
        f.cycle = 7;
        assertEquals(NO_ASSOCIATION_APPROVAL, f.check());
        f.cycle = 8;
        assertEquals(VERIFIED, f.check());
        f.cycle = 15;
        assertEquals(NO_ASSOCIATION_APPROVAL, f.check());
        f.cycle = 18;
        assertEquals(NO_COORDINATION, f.check());
        f.cycle = 10;
        assertEquals(NO_COORDINATION, OrdinarySGroup.review(f, id(22), APPROVAL));
        assertEquals(NO_ASSOCIATION_APPROVAL, OrdinarySGroup.review(f, ORDER, id(23)));
        var old = f.approval;
        f.party = new Party(GATE, 6, PLAYER, List.of(ONE, member(NEXT, GUILD, Rank.S)), null);
        f.endorse();
        f.approval = old;
        f.reload();
        assertEquals(NO_ASSOCIATION_APPROVAL, f.check());
    }

    @Test void confirmedDeathOverridesAnOtherwiseUnchangedCommandProjection() {
        for (var lost : List.of(MASTER, DEPUTY)) {
            var f = new Fixture();
            // The guild can coordinate externally. Neither commanding officer is in this party.
            f.party = new Party(GATE, 6, PLAYER, List.of(ONE, member(NEXT, GUILD, Rank.S)), null);
            f.endorse();
            assertEquals(VERIFIED, f.check());
            f.civic.observe(lost, false, "Private", 0, "S", CivicState.LicenseStatus.DECEASED, 10);
            f.reload();
            assertNotNull(f.command(GUILD, DEPUTY)); // The independent projection has not caught up.
            assertEquals(NO_COORDINATION, f.check());
        }
    }

    @Test void aReplayedOrderIsNotAnIndependentApproval() {
        var f = new Fixture();
        f.approval = new Approval(ORDER, f.order, 8, 14);
        assertEquals(NO_ASSOCIATION_APPROVAL, OrdinarySGroup.review(f, ORDER, ORDER));
    }

    @Test void evenAnEndorsedOrderCannotOutlastItsOwnWindowOrMoveToAnotherGate() {
        var f = new Fixture();
        f.order = new Coordination(ORDER, f.order.party(), f.authority, 7, 11);
        f.approval = new Approval(APPROVAL, f.order, 8, 15);
        assertEquals(VERIFIED, f.check());
        f.cycle = 11;
        assertEquals(NO_COORDINATION, f.check());
        f.cycle = 10;
        var previous = f.approval;
        f.party = new Party(new GateKey(id(77), GATE.dimension()), 6, PLAYER, List.of(ONE, TWO), null);
        f.endorse();
        f.approval = previous;
        assertEquals(NO_ASSOCIATION_APPROVAL, f.check());
    }

    @Test void partyEntryAndPermanentSoloClearanceCannotStandInForSpecialGroupApproval() {
        var f = new Fixture();
        var rule = f.civic.gateRights().configure(GATE, 0, Restriction.ASSOCIATION, 3);
        assertTrue(f.civic.gateRights().grant(new Grant(GATE, PLAYER, Mode.BOTH, Authority.ASSOCIATION,
                rule.mandate(), null, 0, rule.mandate(), 4, 15), 4));
        for (int i = 0; i < 3; i++)
            assertTrue(f.civic.recordSoloS(new SoloSClearance.Outcome(PLAYER, id(50 + i), GATE, 6,
                    List.of(PLAYER), true, true, true)));
        f.endorse();
        var explicit = f.approval;
        f.approval = null;
        f.reload();
        assertTrue(f.civic.gateRights().hasAuthorityGrant(GATE, PLAYER, Mode.PARTY, rule, 10));
        assertEquals(SoloSClearance.Action.PERMANENT, f.civic.reviewSoloS(PLAYER, GATE, 6, List.of()).action());
        assertEquals(NO_ASSOCIATION_APPROVAL, f.check());
        f.approval = explicit;
        assertEquals(VERIFIED, f.check());
        f.civic.gateRights().configure(GATE, 0, Restriction.GOVERNMENT, 10);
        f.reload();
        assertEquals(NO_COORDINATION, f.check());
    }
}
