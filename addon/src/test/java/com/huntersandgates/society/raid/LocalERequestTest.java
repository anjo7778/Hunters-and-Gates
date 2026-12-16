package com.huntersandgates.society.raid;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.raid.GateRaidRoster.Hunter;
import com.huntersandgates.society.raid.GateRaidRoster.Rank;
import com.huntersandgates.society.raid.LocalERequest.*;
import com.huntersandgates.society.raid.TacticalRaidAssessment.Role;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Independent controlled offers. These NPCs are not additions to a recorded mortality run. */
class LocalERequestTest implements Owner, RestoredOwner {
    private final CountryState region = new CountryState(56, new CountryConfig(1, 4096, 3));
    private final CivicState civic = new CivicState();
    private final Map<UUID, RankOneParty.Candidate> stats = new HashMap<>();
    private final Map<UUID, Role> roles = new HashMap<>();
    private final Hunter a = register(1, Role.FIGHTER, 500);
    private final Hunter b = register(2, Role.MAGE, 500);
    private final Hunter first = register(3, Role.HEALER, 200);
    private final Hunter other = register(4, Role.HEALER, 100);
    private final UUID id = new UUID(156, 5);
    private LocalERequest job = new LocalERequest(id, new UUID(156, 6), 0, 1,
            List.of(a.id(), b.id()), Optional.of(Role.HEALER), 1, 20);
    private Function<Invitation, Decision> answer = offer -> new Decision(offer, Reply.PENDING);
    private final List<UUID> asked = new ArrayList<>();
    private boolean permitted = true;
    private boolean proof = true;
    private Set<RaidRecruitment.Need> needs = Set.of();

    private Hunter register(int key, Role role, long power) {
        var hunter = new UUID(156, key);
        var site = region.country(0).cities().get(1);
        region.enroll(hunter, false, "Independent", site.x(), site.z(), true, null, 1);
        civic.observe(hunter, false, "Hunter", 0, "D", CivicState.LicenseStatus.ACTIVE, 1);
        stats.put(hunter, new RankOneParty.Candidate(hunter, 2, power));
        roles.put(hunter, role);
        return new Hunter(hunter, Rank.D, true, true, true, false);
    }

    public LocalERequest current(UUID request) { return job; }
    public RankOneParty.Candidate stats(UUID hunter) { return stats.get(hunter); }
    public Role role(UUID hunter) { return roles.get(hunter); }
    public Decision decision(Invitation offer) {
        asked.add(offer.volunteer());
        return answer.apply(offer);
    }
    public RaidRecruitment.Review review(List<Hunter> party) {
        if (!proof) return null;
        if (changeSiteDuringReview) site = new Site(site.key(), "reopened");
        assertEquals(job.pair(), party.subList(0, 2).stream().map(Hunter::id).toList());
        long sum = party.stream().mapToLong(h -> stats(h.id()).power()).sum();
        return new RaidRecruitment.Review(permitted, true,
                new RaidRecruitment.Combat(Math.max(0, 1100 - sum), needs));
    }

    private Optional<Decision> next(long tick, Hunter... pool) {
        asked.clear();
        var seekers = new ArrayList<>(List.of(b, a));
        seekers.addAll(List.of(pool));
        return LocalERequest.next(id, CountryState.restore(region.save()), CivicState.fromJson(civic.toJson()),
                4, tick, seekers, 1100, this);
    }

    @Test void declineLeavesTheSamePairFreeToInviteAnotherLocalWithoutAssumingConsent() {
        var changes = region.changes();
        var original = next(4, first, other).orElseThrow();
        assertEquals(new Decision(new Invitation(job, first.id()), Reply.PENDING), original);
        assertEquals(List.of(first.id()), asked);
        answer = offer -> new Decision(offer, offer.equals(original.invitation()) ? Reply.DECLINED : Reply.PENDING);
        var fallback = next(5, first, other).orElseThrow();
        assertEquals(List.of(first.id(), other.id()), asked);
        assertEquals(new Decision(new Invitation(job, other.id()), Reply.PENDING), fallback);
        answer = offer -> new Decision(offer, offer.equals(fallback.invitation()) ? Reply.ACCEPTED : Reply.DECLINED);
        var accepted = new Decision(fallback.invitation(), Reply.ACCEPTED);
        assertEquals(accepted, next(6, first, other).orElseThrow());
        assertEquals(accepted, next(7, first, other).orElseThrow());
        assertEquals(changes, region.changes());
        answer = offer -> new Decision(offer, Reply.DECLINED);
        assertTrue(next(8, first, other).isEmpty());
        answer = offer -> null;
        assertTrue(next(9, first, other).isEmpty());
    }

    @Test void competingTripSurvivesReloadAndTheFirstReplyCannotTransferToAnotherHunter() {
        var firstOffer = next(1, first, other).orElseThrow().invitation();
        var travel = new TransportState();
        var route = new Route("aid/local", "station/hall", "station/hospital", Mode.BUS, 0,
                128, 0, 10, 1, ServiceStatus.READY, "verified", List.of());
        travel.register(route);
        var ticket = new UUID(156, 7);
        travel.book(ticket, new Actor(ActorKind.HUNTER, first.id()), Purpose.EMERGENCY, List.of(route), 2, "");
        travel.advanceOffscreen(ticket, 4);
        var loaded = TransportCodec.decode(TransportCodec.encode(travel));
        var busy = EmergencyResponderPolicy.travelling(loaded);
        assertEquals(Set.of(first.id()), busy);
        var held = new Hunter(first.id(), first.rank(), true, true, true, busy.contains(first.id()));
        answer = offer -> new Decision(firstOffer, Reply.ACCEPTED);
        assertTrue(next(4, held, other).isEmpty());
        assertEquals(List.of(other.id()), asked);
        assertTrue(next(4, first, held).isEmpty());
        assertTrue(asked.isEmpty());
        answer = offer -> new Decision(offer, Reply.PENDING);
        var fresh = next(5, held, other).orElseThrow().invitation();
        assertEquals(other.id(), fresh.volunteer());
        answer = offer -> new Decision(fresh, Reply.ACCEPTED);
        assertEquals(Reply.ACCEPTED, next(6, held, other).orElseThrow().reply());
        evidence = recordedFor(first, 1, Reply.ACCEPTED);
        assertTrue(resume(6, held, other).isEmpty());
        assertEquals(busy, EmergencyResponderPolicy.travelling(loaded));
    }

    @Test void staleMissionRoleWindowAndLostPermissionBlockAcceptedReplies() {
        var old = next(1, first).orElseThrow().invitation();
        answer = offer -> new Decision(old, Reply.ACCEPTED);
        assertTrue(next(0, first).isEmpty());
        assertTrue(next(20, first).isEmpty());
        assertTrue(asked.isEmpty());
        assertEquals(Reply.ACCEPTED, next(19, first).orElseThrow().reply());
        var original = job;
        job = new LocalERequest(id, new UUID(156, 8), 0, 1, job.pair(), job.role(), 1, 20);
        assertTrue(next(8, first).isEmpty());
        job = new LocalERequest(id, original.gate(), 0, 1, job.pair(), Optional.empty(), 1, 20);
        assertTrue(next(8, first).isEmpty());
        answer = offer -> new Decision(offer, Reply.PENDING);
        assertTrue(next(8, first).isPresent());
        job = original;
        permitted = false;
        assertTrue(next(8, first).isEmpty());
        permitted = true;
        needs = Set.of(RaidRecruitment.Need.EQUIPMENT);
        assertTrue(next(8, first).isEmpty());
        assertTrue(asked.isEmpty());
        job = null;
        assertTrue(next(8, first).isEmpty());
    }

    @Test void withdrawnProofAndChangedPairCannotCarryForwardAnOldYes() {
        var old = next(4, first).orElseThrow().invitation();
        answer = offer -> new Decision(old, Reply.ACCEPTED);
        var original = job;
        var changed = register(14, Role.FIGHTER, 500);
        job = new LocalERequest(id, original.gate(), 0, 1,
                List.of(a.id(), changed.id()), original.role(), 1, 20);
        assertTrue(next(5, changed, first).isEmpty());
        assertEquals(List.of(first.id()), asked);
        job = original;
        proof = false;
        assertTrue(next(6, first).isEmpty());
        assertTrue(asked.isEmpty());
        proof = true;
        roles.put(first.id(), Role.MAGE);
        assertTrue(next(7, first).isEmpty());
        roles.put(first.id(), Role.HEALER);
        assertTrue(next(8, new Hunter(first.id(), Rank.C, true, true, true, false)).isEmpty());
        assertTrue(next(8, new Hunter(first.id(), Rank.D, false, true, true, false)).isEmpty());
        assertTrue(next(8, new Hunter(first.id(), Rank.D, true, false, true, false)).isEmpty());
        assertTrue(next(8, new Hunter(first.id(), Rank.D, true, true, false, false)).isEmpty());
        assertTrue(asked.isEmpty());
        assertEquals(Reply.ACCEPTED, next(9, first).orElseThrow().reply());
    }

    @Test void nonlocalsAndGuildMembersCannotTakeALocalIndependentSeat() {
        var site = region.country(0).cities().get(2);
        var visitor = new UUID(156, 12);
        region.enroll(visitor, false, "Independent", site.x(), site.z(), true, null, 1);
        civic.observe(visitor, false, "Hunter", 0, "D", CivicState.LicenseStatus.ACTIVE, 1);
        stats.put(visitor, new RankOneParty.Candidate(visitor, 2, 200));
        roles.put(visitor, Role.HEALER);
        region.observe(first.id(), new UUID(156, 13), true, true, 50, 0);
        assertTrue(next(4, first, new Hunter(visitor, Rank.D, true, true, true, false)).isEmpty());
        assertTrue(asked.isEmpty());
    }

    // Reconstruct the request-owner projections independently of the loaded civic, country and trip data.
    // No invitation codec exists here. A missing response must never trigger the fresh answer callback.
    private Site site = new Site(new GateKey(job.gate(), "minecraft:overworld"), "original");
    private Evidence evidence;
    private Evidence visitorEvidence;
    private boolean changeSiteDuringReview;
    public Site currentSite(UUID gate) { return site; }
    public Evidence recorded(UUID request, UUID volunteer) {
        assertEquals(job.request(), request);
        if (visitorEvidence != null && visitorEvidence.decision().invitation().volunteer().equals(volunteer))
            return visitorEvidence;
        return evidence;
    }

    private Optional<Decision> resume(long tick, Hunter... pool) {
        var seekers = new ArrayList<>(List.of(b, a));
        seekers.addAll(List.of(pool));
        answer = ignored -> fail("Never ask for another answer when restoring a request");
        return LocalERequest.resume(job.request(), CountryState.restore(region.save()),
                CivicState.fromJson(civic.toJson()), 4, tick, seekers, 1100, this,
                Optional.of(new RegionalERequest(job.gate(), 0, 1, 2)));
    }

    private Evidence recordedFor(Hunter hunter, int origin, Reply reply) {
        var copy = new LocalERequest(job.request(), job.gate(), 0, 1, job.pair(), job.role(), 1, 20);
        return new Evidence(new Decision(new Invitation(copy, hunter.id()), reply),
                new Site(new GateKey(copy.gate(), "minecraft:overworld"), "original"), origin, 3);
    }

    @Test void restoredRefusalIsSpecificToTheRequestAndNeverBecomesAnotherOffer() {
        evidence = recordedFor(first, 1, Reply.DECLINED);
        assertTrue(resume(4, first).isEmpty());
        assertTrue(resume(5, first).isEmpty());
        job = new LocalERequest(new UUID(159, 1), job.gate(), 0, 1, job.pair(), job.role(), 1, 20);
        assertTrue(resume(6, first).isEmpty());
        evidence = recordedFor(first, 1, Reply.PENDING);
        assertEquals(Reply.PENDING, resume(7, first).orElseThrow().reply());
        evidence = recordedFor(first, 1, Reply.ACCEPTED);
        assertEquals(evidence.decision(), resume(8, first).orElseThrow());
    }

    private Hunter visitor() {
        var visitor = new UUID(159, 2);
        var home = region.country(0).cities().get(2);
        region.enroll(visitor, false, "Independent", home.x(), home.z(), true, null, 1);
        civic.observe(visitor, false, "Hunter", 0, "D", CivicState.LicenseStatus.ACTIVE, 1);
        stats.put(visitor, new RankOneParty.Candidate(visitor, 2, 200));
        roles.put(visitor, Role.HEALER);
        return new Hunter(visitor, Rank.D, true, true, true, false);
    }

    @Test void oneVacancyNeverRetriesTheLocalRefusalThroughTheNeighborPath() {
        var visitor = visitor();
        evidence = recordedFor(first, 1, Reply.DECLINED);
        assertTrue(resume(4, first, visitor).isEmpty());
        visitorEvidence = recordedFor(visitor, 2, Reply.ACCEPTED);
        assertEquals(visitorEvidence.decision(), resume(5, first, visitor).orElseThrow());
        assertEquals(visitorEvidence.decision(), resume(6, visitor, first).orElseThrow());
        assertTrue(resume(7, first).isEmpty());
        // A separate open request with a pending local answer must wait.
        job = new LocalERequest(new UUID(159, 6), job.gate(), 0, 1, job.pair(), job.role(), 1, 20);
        evidence = recordedFor(first, 1, Reply.PENDING);
        assertEquals(evidence.decision(), resume(8, visitor, first).orElseThrow());
        assertTrue(asked.isEmpty());
    }

    @Test void regionalFallbackRequiresTheSameEvidenceAndCannotUpgradeARefusal() {
        var volunteer = visitor();
        assertTrue(resume(4, volunteer).isEmpty());
        evidence = recordedFor(volunteer, 2, Reply.DECLINED);
        assertTrue(resume(5, volunteer).isEmpty());
        assertTrue(resume(6, volunteer).isEmpty());
        job = new LocalERequest(new UUID(159, 3), job.gate(), 0, 1, job.pair(), job.role(), 1, 20);
        evidence = recordedFor(volunteer, 1, Reply.ACCEPTED);
        assertTrue(resume(6, volunteer).isEmpty());
        evidence = recordedFor(volunteer, 2, Reply.ACCEPTED);
        assertEquals(evidence.decision(), resume(7, volunteer).orElseThrow());
        roles.put(volunteer.id(), Role.FIGHTER);
        assertTrue(resume(8, volunteer).isEmpty());
    }

    @Test void savedPartyPermissionCannotReplaceAnAnswerOrBindAReopenedGate() {
        var rights = civic.gateRights();
        var rule = rights.configure(site.key(), 0, GateRightsState.Restriction.ASSOCIATION, 1);
        var grant = new GateRightsState.Grant(site.key(), first.id(), GateRightsState.Mode.PARTY,
                GateRightsState.Authority.ASSOCIATION, new UUID(159, 4), null, 0, rule.mandate(), 1, 8);
        assertTrue(rights.grant(grant, 1));
        var loaded = CivicState.fromJson(civic.toJson()).gateRights();
        assertTrue(loaded.hasAuthorityGrant(site.key(), first.id(), GateRightsState.Mode.PARTY, rule, 4));
        site = new Site(loaded.rule(site.key()).key(), "original");
        assertTrue(resume(4, first).isEmpty());
        evidence = recordedFor(first, 1, Reply.DECLINED);
        assertTrue(resume(4, first).isEmpty());
        job = new LocalERequest(new UUID(159, 5), job.gate(), 0, 1, job.pair(), job.role(), 1, 20);
        evidence = recordedFor(first, 1, Reply.ACCEPTED);
        assertTrue(resume(4, first).isPresent());
        changeSiteDuringReview = true;
        assertTrue(resume(4, first).isEmpty());
        assertTrue(loaded.hasAuthorityGrant(site.key(), first.id(), GateRightsState.Mode.PARTY, rule, 4));
    }

    @Test void matchingGateIdDoesNotCoverAnotherIncarnationDimensionPairOrTime() {
        evidence = recordedFor(first, 1, Reply.ACCEPTED);
        assertTrue(resume(2, first).isEmpty());
        assertEquals(evidence.decision(), resume(3, first).orElseThrow());
        assertTrue(resume(20, first).isEmpty());
        var original = site;
        site = new Site(original.key(), "reopened");
        assertTrue(resume(5, first).isEmpty());
        site = new Site(new GateKey(job.gate(), "minecraft:the_end"), "original");
        assertTrue(resume(5, first).isEmpty());
        site = new Site(original.key(), "");
        assertTrue(resume(5, first).isEmpty());
        site = original;
        var replacement = register(15, Role.MAGE, 500);
        job = new LocalERequest(id, job.gate(), 0, 1, List.of(a.id(), replacement.id()), job.role(), 1, 20);
        assertTrue(resume(5, replacement, first).isEmpty());
    }

    @Test void noEligibleVolunteerAndNoReplacementOfACommittedOrDeceasedMember() {
        assertTrue(next(4).isEmpty());
        var wrong = register(9, Role.RANGER, 500);
        var weak = register(10, Role.HEALER, 99);
        var overRank = register(11, Role.HEALER, 500);
        stats.put(overRank.id(), new RankOneParty.Candidate(overRank.id(), 4, 500));
        civic.observe(first.id(), false, "Hunter", 0, "D", CivicState.LicenseStatus.SUSPENDED, 3);
        assertTrue(next(4, wrong, weak, overRank, first).isEmpty());
        assertTrue(asked.isEmpty());
        var alternate = next(4, wrong, weak, overRank, first, other).orElseThrow();
        assertEquals(other.id(), alternate.invitation().volunteer());
        assertEquals(List.of(other.id()), asked);
        answer = offer -> new Decision(alternate.invitation(), Reply.ACCEPTED);
        assertTrue(next(5, new Hunter(b.id(), b.rank(), true, true, true, true), other).isEmpty());
        civic.observe(a.id(), false, "Hunter", 0, "D", CivicState.LicenseStatus.DECEASED, 3);
        assertTrue(next(6, other, wrong).isEmpty());
        assertTrue(asked.isEmpty());
    }
}
