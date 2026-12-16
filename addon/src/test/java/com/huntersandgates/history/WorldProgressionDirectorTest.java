package com.huntersandgates.history;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.society.raid.EmergencyResponderPolicy.Candidate;
import com.huntersandgates.society.raid.EmergencyResponderPolicy.Readiness;
import static com.huntersandgates.history.WorldProgressionDirector.*;
import static com.huntersandgates.history.WorldProgressionDirector.ThreatAdvice.*;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.civic.SoloSClearance;
import com.huntersandgates.society.civic.NationalRecognitionRules;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.history.WorldChronicle.*;
import static com.huntersandgates.society.civic.CivicState.*;
import static org.junit.jupiter.api.Assertions.*;

class WorldProgressionDirectorTest {
    private static UUID id(long n) { return new UUID(47, n); }
    private static final UUID FIRST = id(1), SECOND = id(2), VOTER = id(3), OTHER = id(4);
    private static final List<UUID> ROSTER = List.of(FIRST, SECOND, VOTER, OTHER);
    private static final Set<UUID> PRESENT = Set.of(VOTER, OTHER);
    private static final long REVIEW = NationalRecognitionRules.MIN_SERVICE_DAYS;
    private static final long SEED = 316;
    private static final UUID LOCAL = CivicChronicleSource.countryRegion(SEED, 0);
    private static final UUID REMOTE = CivicChronicleSource.countryRegion(SEED, 1);

    private static Event fact(long key, long day, UUID region, Kind kind) {
        return new Event(id(key), day, region, kind, Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of());
    }

    private static final class Region {
        WorldChronicle history;
        CountryState countries = new CountryState(SEED, new CountryConfig(2, 4096, 1));
        CivicState civic = new CivicState();

        Region(Era era) { this(era, ROSTER); }

        Region(Era era, List<UUID> observedRoster) { this(era, observedRoster, null); }

        Region(Era era, List<UUID> observedRoster, UUID player) {
            history = WorldChronicle.newWorld(SEED, 0, era, List.of(LOCAL, REMOTE));
            var city = countries.country(0).cities().getFirst();
            for (UUID who : ROSTER) {
                civic.observe(who, who.equals(player), "Hunter " + who.getLeastSignificantBits(), 0, "S", LicenseStatus.ACTIVE, 0);
                countries.enroll(who, who.equals(player), "Test", city.x(), city.z(), true, null, 0);
            }
            assertTrue(civic.electCouncil(0, List.of(VOTER, OTHER), 1));
            assertTrue(civic.beginCycle(REVIEW, observedRoster));
        }

        void qualify(UUID who) { qualify(who, NationalRecognitionRules.MIN_RESCUES); }

        void qualify(UUID who, long rescues) {
            for (int i = 0; i < NationalRecognitionRules.MIN_CLEARS; i++)
                assertTrue(civic.achievement(new UUID(who.getLeastSignificantBits(), i), who, 0, Topic.RAID_SUCCESS, 2, true));
            for (int i = 0; i < rescues; i++)
                assertTrue(civic.achievement(new UUID(who.getLeastSignificantBits(), 100 + i), who, 0, Topic.RESCUE, 3, true));
        }

        void observed() {
            while (civic.nextPending() != null) civic.consumed();
        }

        void reload() {
            history = ChronicleCodec.decode(ChronicleCodec.encode(history));
            civic = CivicState.fromJson(civic.toJson());
            countries = CountryState.restore(countries.save());
        }

        boolean review(Set<UUID> eligible, Set<UUID> voters, long now) {
            return WorldProgressionDirector.reviewNationalService(history, countries, civic, 0, eligible, voters, now);
        }
    }

    private static final UUID PROPOSAL = id(800), RESPONDER = id(801);

    private static Proposal at(Region world, int country, int city, UUID id) {
        var location = world.countries.country(country).cities().get(city);
        return new Proposal(id, new MonsterDisasters.BlockAnchor(location.x(), 64, location.z()), 2);
    }

    private static ThreatReview review(Proposal request, long cycle, SiteReview site, Readiness ready,
                                       int regional, int world) {
        return new ThreatReview(request, SEED, cycle, Era.ESTABLISHED, site,
                new Candidate(RESPONDER, ready), regional, world);
    }

    private static ThreatAdvice advice(Region world, MonsterSocietyState monsters, long cycle,
                                       ThreatReview plan, ThreatReview current) {
        return reviewOptionalThreat(ChronicleStorage.Snapshot.configured(world.history), world.countries,
                monsters, cycle, plan, request -> current);
    }

    @Test void protectedDistrictAndResponseBudgetAreIndependentOfRegionalEra() {
        var world = new Region(Era.ESTABLISHED);
        var monsters = new MonsterSocietyState(SEED, 0);
        var local = at(world, 0, 0, PROPOSAL);
        var start = at(world, 0, 1, id(802));
        assertNotEquals(local.anchor(), start.anchor());
        var open = review(local, 7, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        var protectedSite = review(start, 7, SiteReview.PROTECTED_START, Readiness.READY, 1, 1);
        var optedOut = review(local, 7, SiteReview.UNAVAILABLE, Readiness.READY, 1, 1);
        assertEquals(DEFER, advice(world, monsters, 7, optedOut, optedOut));
        var before = ChronicleCodec.encode(world.history);
        var prior = monsters.encode();
        assertEquals(CONSIDER, advice(world, monsters, 7, open, open));
        assertEquals(DEFER, advice(world, monsters, 7, protectedSite, protectedSite));
        assertEquals(DEFER, advice(world, monsters, 7, open,
                review(local, 7, SiteReview.PROTECTED_START, Readiness.READY, 1, 1)));
        assertEquals(REASSESS, advice(world, monsters, 7, open,
                review(start, 7, SiteReview.ELIGIBLE, Readiness.READY, 1, 1)));
        for (var state : List.of(Readiness.BLOCKED, Readiness.HIGH_RISK, Readiness.UNAVAILABLE)) {
            var unsafe = review(local, 7, SiteReview.ELIGIBLE, state, 1, 1);
            assertEquals(DEFER, advice(world, monsters, 7, unsafe, unsafe));
            assertEquals(REASSESS, advice(world, monsters, 7, unsafe, open));
            assertEquals(REASSESS, advice(world, monsters, 7, open, unsafe));
        }
        var remote = at(world, 1, 0, id(803));
        var competing = review(remote, 7, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        assertEquals(CONSIDER, advice(world, monsters, 7, competing, competing));
        // Only the owner can reserve the last slot. A second check must see the new balance.
        assertEquals(DEFER, advice(world, monsters, 7, competing,
                review(remote, 7, SiteReview.ELIGIBLE, Readiness.READY, 1, 0)));
        assertEquals(DEFER, advice(world, monsters, 7, open,
                review(local, 7, SiteReview.ELIGIBLE, Readiness.READY, 0, 1)));
        assertArrayEquals(before, ChronicleCodec.encode(world.history));
        assertArrayEquals(prior, monsters.encode());
    }

    @Test void reloadRequiresFreshConsistentOwnerEvidenceAndDatedRegionalHistory() {
        var world = new Region(Era.DEVELOPING);
        assertEquals(Result.ADDED, world.history.observe(fact(810, 6, LOCAL, Kind.ACADEMY_OPENED)));
        assertEquals(Result.ADDED, world.history.observe(fact(811, 8, LOCAL, Kind.MARKET_ESTABLISHED)));
        world.reload();
        var monsters = MonsterSocietyState.decode(new MonsterSocietyState(SEED, 0).encode());
        var local = at(world, 0, 0, PROPOSAL);
        var old = review(local, 7, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        var fresh = review(local, 8, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        assertEquals(REASSESS, advice(world, monsters, 7, old, old));
        assertEquals(REASSESS, advice(world, monsters, 8, old, fresh));
        assertEquals(REASSESS, advice(world, monsters, 8, fresh, old));
        assertEquals(REASSESS, advice(world, monsters, 8, fresh, null));
        assertEquals(REASSESS, advice(world, monsters, 8, fresh,
                new ThreatReview(local, SEED, 8, Era.ESTABLISHED, SiteReview.ELIGIBLE,
                        new Candidate(OTHER, Readiness.READY), 1, 1)));
        assertEquals(REASSESS, advice(world, monsters, 8, fresh, review(new Proposal(PROPOSAL, local.anchor(), 3),
                8, SiteReview.ELIGIBLE, Readiness.READY, 1, 1)));
        var remote = review(at(world, 1, 0, id(812)), 8, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        assertEquals(REASSESS, advice(world, monsters, 8, remote, remote));
        assertEquals(REASSESS, advice(world, new MonsterSocietyState(SEED+1,0), 8, fresh, fresh));
        for (var unknown : List.of(review(local,8,SiteReview.UNKNOWN,Readiness.READY,1,1),
                review(local,8,SiteReview.ELIGIBLE,Readiness.UNKNOWN,1,1),
                review(local,8,SiteReview.ELIGIBLE,Readiness.READY,-1,1))) {
            assertEquals(REASSESS, advice(world, monsters, 8, unknown, unknown));
        }
        assertEquals(REASSESS, reviewOptionalThreat(ChronicleStorage.Snapshot.absent(), world.countries,
                monsters, 8, fresh, request -> fresh));
        assertEquals(REASSESS, reviewOptionalThreat(new ChronicleStorage.Snapshot(null, net.minecraft.nbt.IntTag.valueOf(1)),
                world.countries, monsters, 8, fresh, request -> fresh));
        assertEquals(CONSIDER, advice(world, monsters, 8, fresh, fresh));
        assertTrue(monsters.disasters().incidents().isEmpty());
    }

    @Test void recoveringSiteWaitsForNativeClearanceAndItsOwnReportAfterRestart() {
        var world = new Region(Era.ESTABLISHED);
        var monsters = new MonsterSocietyState(SEED, 0);
        var local = at(world, 0, 0, PROPOSAL);
        var old = id(820);
        var member = id(821);
        var ledger = monsters.disasters();
        assertTrue(ledger.observeEscape(old, member, MonsterSocietyState.Species.INSECTOID,
                2, "Local breach", local.anchor(), 0));
        assertTrue(ledger.witness(old, 0));
        assertTrue(ledger.confirmDeath(old, member, 2));
        assertTrue(ledger.response(old, List.of(), true, 2));
        ledger.refresh(monsters, 2);
        assertTrue(MonsterChronicleSource.advance(world.history, world.countries, monsters, 7, 0, 1).changed());
        world.reload();
        monsters = MonsterSocietyState.decode(monsters.encode());
        ledger = monsters.disasters();
        var plan = review(local, 8, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        var other = review(at(world, 0, 1, id(822)), 8, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        ledger.refresh(monsters, 2 + MonsterDisasters.RECOVERY_DAYS - 1);
        assertEquals(MonsterDisasters.Phase.RECOVERY, ledger.reportedPhase(old));
        assertEquals(DEFER, advice(world, monsters, 8, plan, plan));
        assertEquals(CONSIDER, advice(world, monsters, 8, other, other));
        ledger.refresh(monsters, 2 + MonsterDisasters.RECOVERY_DAYS);
        assertEquals(MonsterDisasters.Phase.RESOLVED, ledger.reportedPhase(old));
        assertEquals(REASSESS, advice(world, monsters, 8, plan, plan));
        assertTrue(MonsterChronicleSource.advance(world.history, world.countries, monsters, 9, 0, 1).changed());
        world.reload();
        assertEquals(REASSESS, advice(world, monsters, 8, plan, plan));
        var next = review(local, 9, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        var duplicate = review(at(world,0,0,old), 9, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        var saved = ChronicleCodec.encode(world.history);
        assertEquals(DEFER, advice(world, monsters, 9, duplicate, duplicate));
        assertEquals(CONSIDER, advice(world, monsters, 9, next, next));
        assertEquals(CONSIDER, advice(world, monsters, 9, next, next));
        assertArrayEquals(saved, ChronicleCodec.encode(world.history));
        assertEquals(1, ledger.incidents().size());

        var wrongRegion = new Region(Era.ESTABLISHED);
        var prior = ledger.incident(old).orElseThrow();
        var key = MonsterChronicleSource.rootId(prior);
        var end = MonsterChronicleSource.recoveryEvidenceId(prior, true);
        assertEquals(Result.ADDED, wrongRegion.history.observe(new Event(key, 7, REMOTE,
                Kind.MONSTER_INCIDENT_OBSERVED, Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of())));
        assertEquals(Result.ADDED, wrongRegion.history.observe(new Event(end, 9, REMOTE,
                Kind.MONSTER_RESOLUTION_OBSERVED, Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of(key))));
        wrongRegion.reload();
        assertEquals(REASSESS, advice(wrongRegion, monsters, 9, next, next));
    }

    @Test void olderIncidentSaveCannotReuseAnIdKnownOnlyFromALaterPublicEpisode() {
        var world = new Region(Era.ESTABLISHED);
        var monsters = new MonsterSocietyState(SEED, 0);
        var older = monsters.encode();
        var plan = review(at(world, 0, 0, PROPOSAL), 7, SiteReview.ELIGIBLE, Readiness.READY, 1, 1);
        var ledger = monsters.disasters();
        var site = plan.proposal().anchor();
        assertTrue(ledger.observeEscape(PROPOSAL, id(840), MonsterSocietyState.Species.INSECTOID,
                2, "Local breach", site, 0));
        assertTrue(ledger.confirmDeath(PROPOSAL, id(840), 1));
        ledger.refresh(monsters, 1);
        assertTrue(ledger.observeEscape(PROPOSAL, id(841), MonsterSocietyState.Species.INSECTOID,
                2, "Local breach", site, 2));
        assertEquals(1, ledger.incident(PROPOSAL).orElseThrow().civilEpisode());
        assertTrue(ledger.witness(PROPOSAL, 2));
        assertTrue(MonsterChronicleSource.advance(world.history, world.countries, monsters, 7, 0, 1).changed());
        var root = MonsterChronicleSource.rootId(ledger.incident(PROPOSAL).orElseThrow());
        world.reload();
        monsters = MonsterSocietyState.decode(older);
        assertTrue(monsters.disasters().incidents().isEmpty());
        assertTrue(world.history.retainedEvent(root).isPresent());
        assertEquals(REASSESS, advice(world, monsters, 7, plan, plan));
        world.history.drain(MAX_DRAIN_BUDGET);
        world.reload();
        assertEquals(REASSESS, advice(world, monsters, 7, plan, plan));
        assertEquals(7, world.history.archivedEvent(root).orElseThrow().cycle());
    }

    @Test void configuredAndQuarantinedArchivesNeverRetryTheUnconfiguredPath() {
        var r = new Region(Era.DEVELOPING);
        r.qualify(FIRST);
        r.observed();
        var invalid = new ChronicleStorage.Snapshot(null, net.minecraft.nbt.IntTag.valueOf(1));
        for (var snapshot : List.of(invalid, ChronicleStorage.Snapshot.configured(r.history))) {
            assertFalse(WorldProgressionDirector.reviewCouncil(snapshot, r.countries, r.civic,
                    0, Set.of(FIRST), PRESENT, REVIEW));
            assertNull(r.civic.nationalAward(FIRST));
        }
        assertFalse(WorldProgressionDirector.reviewCouncil(ChronicleStorage.Snapshot.absent(),
                r.countries, r.civic, 0, Set.of(FIRST), PRESENT, REVIEW + 1));
        assertTrue(WorldProgressionDirector.reviewCouncil(ChronicleStorage.Snapshot.absent(),
                r.countries, r.civic, 0, Set.of(FIRST), PRESENT, REVIEW));
    }

    private static boolean nominate(Region r, Registration verified, Set<UUID> npcs, Set<UUID> voters) {
        return reviewCouncil(ChronicleStorage.Snapshot.configured(r.history), r.countries, r.civic,
                0, npcs, voters, r.civic.workCycle(), Map.of(FIRST, verified));
    }

    @Test void playerRecognitionSurvivesRestartWithoutRankOfficeOrSoloClearance() {
        var r = new Region(Era.ESTABLISHED, ROSTER, FIRST);
        r.qualify(FIRST);
        var old = r.civic.observe(FIRST, true, "Hunter 1", 0, "S", LicenseStatus.ACTIVE, REVIEW);
        r.civic.consumed();
        assertFalse(nominate(r, old, Set.of(), PRESENT));
        r.reload();
        r.observed();
        var current = r.civic.registration(FIRST);
        var citizen = r.countries.citizen(FIRST);
        var council = r.civic.councils();
        var gate = new GateRightsState.GateKey(id(901), "minecraft:overworld");
        var denied = r.civic.reviewSoloS(FIRST, gate, 6, List.of());
        assertEquals(SoloSClearance.Reason.INSUFFICIENT_EVIDENCE, denied.reason());
        assertFalse(nominate(r, old, Set.of(), PRESENT));
        assertFalse(nominate(r, current, Set.of(), Set.of(VOTER, FIRST)));
        var early = WorldChronicle.newWorld(SEED, 0, Era.FIRST_AWAKENING, List.of(LOCAL, REMOTE));
        assertFalse(reviewCouncil(ChronicleStorage.Snapshot.configured(early), r.countries, r.civic,
                0, Set.of(), PRESENT, REVIEW, Map.of(FIRST, current)));
        assertFalse(nominate(r, current, Set.of(FIRST), PRESENT));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        assertTrue(nominate(r, current, Set.of(), PRESENT));
        var award = r.civic.nationalAward(FIRST);
        assertEquals(FIRST, award.hunter());
        assertEquals(PRESENT, Set.copyOf(award.voters()));
        assertEquals(current.raids(), award.clears());
        assertEquals(current.rescues(), award.rescues());
        r.reload();
        var before = r.civic.toJson();
        assertFalse(nominate(r, r.civic.registration(FIRST), Set.of(), PRESENT));
        assertEquals(before, r.civic.toJson());
        assertEquals(List.of(award), r.civic.nationalAwards());
        assertEquals(1, r.civic.news().stream().filter(n -> n.topic() == Topic.COUNCIL).count());
        assertEquals(current, r.civic.registration(FIRST));
        assertEquals(citizen, r.countries.citizen(FIRST));
        assertEquals(council, r.civic.councils());
        assertEquals(denied, r.civic.reviewSoloS(FIRST, gate, 6, List.of()));
        var profile = r.civic.publicProfile(FIRST).orElseThrow();
        assertEquals("S", profile.rank());
        assertEquals("National-level recognized Hunter", profile.title());
        assertTrue(r.civic.finishCycle());
        long next = REVIEW + NationalRecognitionRules.REVIEW_PERIOD;
        assertTrue(r.civic.beginCycle(next, ROSTER));
        var fresh = r.civic.observe(FIRST, true, "Hunter 1", 0, "S", LicenseStatus.ACTIVE, next);
        r.observed();
        assertFalse(nominate(r, fresh, Set.of(), PRESENT));
        assertTrue(r.civic.conceal(FIRST, true));
        r.reload();
        assertTrue(r.civic.publicProfile(FIRST).isEmpty());
        assertNotEquals(profile.title(), r.civic.title(fresh));
        assertEquals(List.of(award), r.civic.nationalAwards());
        assertTrue(r.civic.conceal(FIRST, false));
        assertEquals(profile, r.civic.publicProfile(FIRST).orElseThrow());
        var damaged = com.google.gson.JsonParser.parseString(r.civic.toJson()).getAsJsonObject();
        damaged.getAsJsonArray("nationalAwards").get(0).getAsJsonObject().addProperty("rescues", award.rescues() + 1);
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(damaged.toString()));
    }

    @Test void publicServiceMustBeCreditedToThisPlayerAndRevalidatedThisCycle() {
        var r = new Region(Era.ESTABLISHED, ROSTER, FIRST);
        r.qualify(FIRST, NationalRecognitionRules.MIN_RESCUES - 1);
        assertTrue(r.civic.achievement(id(909), FIRST, 0, Topic.RESCUE, 4, false));
        assertTrue(r.civic.achievement(id(910), SECOND, 0, Topic.RESCUE, 4, true));
        assertTrue(r.civic.publishOrganization(id(911), Topic.RESCUE, id(912), "Guild", 0, 4, "Response"));
        r.observed();
        r.reload();
        assertFalse(r.civic.achievement(id(909), FIRST, 0, Topic.RESCUE, REVIEW, true));
        var shortRecord = r.civic.observe(FIRST, true, "Hunter 1", 0, "S", LicenseStatus.ACTIVE, REVIEW);
        assertEquals(NationalRecognitionRules.MIN_RESCUES - 1, shortRecord.rescues());
        assertFalse(nominate(r, shortRecord, Set.of(), PRESENT));
        assertTrue(r.civic.achievement(id(913), FIRST, 0, Topic.RESCUE, REVIEW, true));
        assertFalse(nominate(r, shortRecord, Set.of(), PRESENT));
        assertTrue(r.civic.conceal(FIRST, true));
        assertFalse(nominate(r, r.civic.registration(FIRST), Set.of(), PRESENT));
        assertTrue(r.civic.conceal(FIRST, false));
        assertTrue(nominate(r, r.civic.registration(FIRST), Set.of(), PRESENT));
    }

    @Test void onlyCurrentObservedPlayersCompeteInTheSingleNationalSelection() {
        var r = new Region(Era.VETERAN, ROSTER, FIRST);
        r.qualify(FIRST);
        r.qualify(SECOND);
        r.observed();
        r.reload();
        assertFalse(nominate(r, r.civic.registration(FIRST), Set.of(), PRESENT));
        var current = r.civic.observe(FIRST, true, "Hunter 1", 0, "S", LicenseStatus.ACTIVE, REVIEW);
        assertTrue(r.civic.achievement(id(914), SECOND, 0, Topic.RESCUE, REVIEW, true));
        assertTrue(nominate(r, current, Set.of(SECOND), PRESENT));
        r.reload();
        assertNotNull(r.civic.nationalAward(SECOND));
        assertFalse(nominate(r, r.civic.registration(FIRST), Set.of(), PRESENT));
        assertNull(r.civic.nationalAward(FIRST));
        var invalid = com.google.gson.JsonParser.parseString(r.civic.toJson()).getAsJsonObject();
        invalid.getAsJsonArray("nationalAwards").get(0).getAsJsonObject().getAsJsonArray("voters")
                .set(0, new com.google.gson.JsonPrimitive(FIRST.toString()));
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(invalid.toString()));

        var missing = new Region(Era.ESTABLISHED, List.of(SECOND, VOTER, OTHER), FIRST);
        missing.qualify(FIRST);
        missing.observed();
        var late = missing.civic.observe(FIRST, true, "Hunter 1", 0, "S", LicenseStatus.ACTIVE, REVIEW);
        assertFalse(nominate(missing, late, Set.of(), PRESENT));
    }

    @Test void playerReviewRequiresMatchingIdentitiesActiveLicenseAndAnEligiblePublicRank() {
        var r = new Region(Era.ESTABLISHED, ROSTER, FIRST);
        r.qualify(FIRST);
        r.observed();
        for (String rank : List.of("A", "GOD")) {
            var changed = r.civic.observe(FIRST, true, "Hunter 1", 0, rank, LicenseStatus.ACTIVE, REVIEW);
            assertFalse(nominate(r, changed, Set.of(), PRESENT));
        }
        var current = r.civic.observe(FIRST, true, "Hunter 1", 0, "S", LicenseStatus.ACTIVE, REVIEW);
        var wrong = new Region(Era.ESTABLISHED);
        assertFalse(reviewCouncil(ChronicleStorage.Snapshot.configured(r.history), wrong.countries, r.civic,
                0, Set.of(), PRESENT, REVIEW, Map.of(FIRST, current)));
        assertFalse(nominate(r, wrong.civic.registration(FIRST), Set.of(), PRESENT));
        var suspended = r.civic.observe(FIRST, true, "Hunter 1", 0, "S", LicenseStatus.SUSPENDED, REVIEW);
        assertFalse(nominate(r, suspended, Set.of(), PRESENT));
        assertTrue(r.civic.nationalAwards().isEmpty());
    }

    @Test void aCurrentEstablishedCouncilCommitsOnceAcrossReload() {
        var r = new Region(Era.ESTABLISHED);
        r.qualify(FIRST);
        r.observed();
        assertTrue(WorldProgressionDirector.reviewCouncil(ChronicleStorage.Snapshot.configured(r.history),
                r.countries, r.civic, 0, Set.of(FIRST), PRESENT, REVIEW));
        r.reload();
        assertFalse(WorldProgressionDirector.reviewCouncil(ChronicleStorage.Snapshot.configured(r.history),
                r.countries, r.civic, 0, Set.of(FIRST), PRESENT, REVIEW));
        assertEquals(1, r.civic.nationalAwards().size());
    }

    @Test void futureOrForeignDevelopmentDoesNotMatureThisReview() {
        var r = new Region(Era.DEVELOPING);
        r.qualify(FIRST);
        r.observed();
        assertEquals(Result.ADDED, r.history.observe(fact(11, 5, LOCAL, Kind.ACADEMY_STAFFED_OBSERVED)));
        assertEquals(Result.ADDED, r.history.observe(fact(12, 5, REMOTE, Kind.ACADEMY_STAFFED_OBSERVED)));
        assertEquals(Result.ADDED, r.history.observe(fact(13, 6, REMOTE, Kind.MARKET_TRADE_OBSERVED)));
        assertEquals(Result.ADDED, r.history.observe(fact(14, REVIEW + 1, LOCAL, Kind.MARKET_TRADE_OBSERVED)));
        r.reload();
        assertEquals(Era.ESTABLISHED, r.history.recognizedEra(REMOTE, REVIEW));
        assertEquals(Era.ESTABLISHED, r.history.recognizedEra(LOCAL));
        assertEquals(Era.DEVELOPING, r.history.recognizedEra(LOCAL, REVIEW));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        assertNull(r.civic.nationalAward(FIRST));
        // An earlier observation can arrive out of order. The earliest committed date wins.
        var trade = fact(15, REVIEW, LOCAL, Kind.MARKET_TRADE_OBSERVED);
        assertEquals(Offer.QUEUED, r.history.enqueue(trade));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        assertEquals(1, r.history.drain(1).recorded());
        r.reload();
        assertEquals(Era.DEVELOPING, r.history.recognizedEra(LOCAL, REVIEW - 1));
        assertTrue(r.review(Set.of(FIRST), PRESENT, REVIEW));
        assertEquals(Result.DUPLICATE, r.history.observe(trade));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
    }

    @Test void privateAwakeningAndRumorNeverSupplyRegionalReadiness() {
        var r = new Region(Era.FIRST_AWAKENING);
        r.qualify(FIRST);
        r.observed();
        assertEquals(Result.ADDED, r.history.observe(new Event(id(16), 1, LOCAL, Kind.AWAKENING_WITNESSED_PRIVATE,
                Origin.COMMITTED, Visibility.PRIVATE, List.of(FIRST), List.of())));
        assertEquals(Result.ADDED, r.history.observe(new Event(id(17), 1, LOCAL, Kind.AWAKENING,
                Origin.RUMOR, Visibility.PUBLIC, List.of(), List.of())));
        for (var kind : List.of(Kind.GUILD_FUNCTIONAL_OBSERVED, Kind.ASSOCIATION_STAFFED_OBSERVED,
                Kind.ACADEMY_STAFFED_OBSERVED, Kind.MARKET_TRADE_OBSERVED))
            assertEquals(Result.ADDED, r.history.observe(fact(100 + kind.ordinal(), 2, LOCAL, kind)));
        r.reload();
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        assertEquals(Era.FIRST_AWAKENING, r.history.recognizedEra(LOCAL));
        assertTrue(r.history.publicPage(0, 16, who -> true).stream().noneMatch(e -> e.subjects().contains(FIRST)));
        assertEquals(Result.ADDED, r.history.observe(fact(18, 3, LOCAL, Kind.AWAKENING)));
        assertTrue(r.review(Set.of(FIRST), PRESENT, REVIEW));
    }

    @Test void lateStartCannotReplaceServiceQuorumOrCurrentRoster() {
        var r = new Region(Era.VETERAN);
        r.observed();
        var roster = r.civic.registrations();
        var countries = r.countries.save();
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        assertTrue(r.civic.nationalAwards().isEmpty());
        assertEquals(roster, r.civic.registrations());
        assertEquals(countries, r.countries.save());
        r.qualify(FIRST);
        assertFalse(r.review(Set.of(), PRESENT, REVIEW));
        assertFalse(r.review(Set.of(FIRST), Set.of(VOTER), REVIEW));
        r.civic.conceal(FIRST, true);
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        r.civic.conceal(FIRST, false);
        r.countries.observe(OTHER, null, true, false, 50, 0);
        r.reload();
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        r.countries.observe(OTHER, null, true, true, 50, 0);
        r.countries.observe(FIRST, null, false, false, 50, 0);
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        assertTrue(r.civic.nationalAwards().isEmpty());
    }

    @Test void unfinishedRosterOrMismatchedWorldCannotAuthorizeAReview() {
        var r = new Region(Era.ESTABLISHED);
        r.qualify(FIRST);
        r.civic.consumed();
        r.reload();
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        r.observed();
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW - 1));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW + 1));
        r.history = WorldChronicle.existingWorld(SEED + 1, 0, Era.VETERAN, List.of(LOCAL));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        r.history = WorldChronicle.existingWorld(SEED, 0, Era.VETERAN, List.of(REMOTE));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        r.history = WorldChronicle.existingWorld(SEED, REVIEW + 1, Era.VETERAN, List.of(LOCAL));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
        assertTrue(r.civic.nationalAwards().isEmpty());
    }

    @Test void savedRosterCannotBeOverriddenByStaleEligibilityOrPresence() {
        for (var missing : List.of(FIRST, OTHER)) {
            var r = new Region(Era.ESTABLISHED, ROSTER.stream().filter(id -> !id.equals(missing)).toList());
            r.qualify(FIRST);
            r.observed();
            r.reload();
            assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW), missing::toString);
            assertTrue(r.civic.nationalAwards().isEmpty());
        }
    }

    @Test void skippedStaleReviewCanSucceedOnTheNextRealCouncilDate() {
        var r = new Region(Era.DEVELOPING);
        r.qualify(FIRST);
        r.observed();
        assertEquals(Result.ADDED, r.history.observe(fact(11, 2, LOCAL, Kind.ACADEMY_STAFFED_OBSERVED)));
        assertEquals(Result.ADDED, r.history.observe(fact(12, REVIEW + 1, LOCAL, Kind.MARKET_TRADE_OBSERVED)));
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW + 1));
        assertTrue(r.civic.finishCycle());
        assertTrue(r.civic.beginCycle(REVIEW + 1, ROSTER));
        r.observed();
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW + 1));
        assertTrue(r.civic.finishCycle());
        long next = REVIEW + NationalRecognitionRules.REVIEW_PERIOD;
        assertTrue(r.civic.beginCycle(next, ROSTER));
        r.observed();
        r.reload();
        assertTrue(r.review(Set.of(FIRST), PRESENT, next));
        assertEquals(next, r.civic.nationalAward(FIRST).cycle());
        assertEquals(1, r.civic.nationalAwards().size());
    }

    @Test void adoptedEraDoesNotInventBackstoryOrRevokeEarnedService() {
        var r = new Region(Era.FIRST_AWAKENING);
        r.qualify(FIRST);
        r.observed();
        r.history = WorldChronicle.existingWorld(SEED, REVIEW, Era.ESTABLISHED, List.of(LOCAL));
        r.reload();
        assertTrue(r.history.migrated());
        assertThrows(IllegalArgumentException.class, () -> r.history.recognizedEra(LOCAL, REVIEW - 1));
        assertTrue(r.review(Set.of(FIRST), PRESENT, REVIEW));
        r.reload();
        assertEquals(0, r.history.archivedCount());
        assertEquals(1, r.civic.nationalAwards().size());
        assertFalse(r.review(Set.of(FIRST), PRESENT, REVIEW));
    }

    @Test void actualSelectionAndSinglePublicationSurviveRestart() {
        var r = new Region(Era.ESTABLISHED);
        r.qualify(FIRST);
        r.qualify(SECOND);
        r.observed();
        var before = r.civic.toJson();
        var archive = ChronicleCodec.encode(r.history);
        for (var order : List.of(List.of(SECOND, FIRST), List.of(FIRST, SECOND))) {
            r.civic = CivicState.fromJson(before);
            r.history = ChronicleCodec.decode(archive);
            assertTrue(r.review(new LinkedHashSet<>(order), PRESENT, REVIEW));
            r.reload();
            assertFalse(r.review(Set.of(SECOND, FIRST), PRESENT, REVIEW));
            assertEquals(1, r.civic.nationalAwards().size());
            assertEquals(FIRST, r.civic.nationalAwards().getFirst().hunter());
            assertEquals(1, r.civic.news().stream().filter(n -> n.topic() == Topic.COUNCIL).count());
            assertEquals("S", r.civic.registration(FIRST).rank());
            assertArrayEquals(archive, ChronicleCodec.encode(r.history));
            assertTrue(r.civic.finishCycle());
            assertFalse(r.review(Set.of(SECOND), PRESENT, REVIEW));
        }
    }
}
