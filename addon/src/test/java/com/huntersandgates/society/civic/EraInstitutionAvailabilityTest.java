package com.huntersandgates.society.civic;

import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.generation.EraFoundingPolicy;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.history.WorldChronicle.*;
import static org.junit.jupiter.api.Assertions.*;

class EraInstitutionAvailabilityTest {
    private static final long SEED = 541L;
    private static final UUID NORTH = CivicChronicleSource.countryRegion(SEED, 0);
    private static final UUID SOUTH = CivicChronicleSource.countryRegion(SEED, 1);
    private static EraFoundingPolicy policy(SocietyGenerationPlan.Era era) { return EraFoundingPolicy.forEra(era); }
    private static EraFoundingPolicy first() { return policy(SocietyGenerationPlan.Era.FIRST_AWAKENING); }
    private static WorldChronicle world() { return WorldChronicle.newWorld(SEED, 100, Era.FIRST_AWAKENING, List.of(NORTH, SOUTH)); }
    private static Event event(long id, UUID region, Kind kind, Origin origin, Visibility visibility) {
        // Explicit committed-source fixture; public projections redact this internal receipt.
        var subjects = kind == Kind.HUNTER_INDUSTRY_OBSERVED ? List.of(new UUID(54, id)) : List.<UUID>of();
        return new Event(new UUID(5, id), 101 + id, region, kind, origin, visibility, subjects, List.of());
    }

    @Test void theFourFrozenStartingContextsHaveDifferentRealServiceBaselines() {
        var first = EraInstitutionAvailability.project(first(), null, 0);
        assertTrue(first.governed()); assertTrue(first.provisional());
        assertFalse(first.licensing()); assertFalse(first.academy()); assertFalse(first.advancedServices());
        var developing = EraInstitutionAvailability.project(policy(SocietyGenerationPlan.Era.DEVELOPING), null, 0);
        assertTrue(developing.licensing()); assertTrue(developing.academy()); assertFalse(developing.advancedServices());
        for (var era : List.of(SocietyGenerationPlan.Era.ESTABLISHED, SocietyGenerationPlan.Era.VETERAN)) {
            var mature = EraInstitutionAvailability.project(policy(era), null, 0);
            assertTrue(mature.licensing()); assertTrue(mature.academy()); assertTrue(mature.advancedServices());
        }
    }

    @Test void legacyOrVersionOneFoundingNeverAcquiresNewRestrictions() {
        for (int country : List.of(-1, 0, 31)) {
            var legacy = EraInstitutionAvailability.project(null, world(), country);
            assertFalse(legacy.governed()); assertFalse(legacy.provisional());
            assertTrue(legacy.licensing()); assertTrue(legacy.academy()); assertTrue(legacy.advancedServices());
        }
    }

    @Test void actualRegionalReceiptsUnlockWithoutPromotingOtherCountriesAndSurviveCodecReplay() {
        var history = world();
        var association = event(1, NORTH, Kind.ASSOCIATION_STAFFED_OBSERVED, Origin.COMMITTED, Visibility.PUBLIC);
        var field = event(2, NORTH, Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PUBLIC);
        assertEquals(Result.ADDED, history.observe(association));
        assertFalse(EraInstitutionAvailability.project(first(), history, 0).academy());
        assertEquals(Result.ADDED, history.observe(field));
        var ready = EraInstitutionAvailability.project(first(), history, 0);
        assertTrue(ready.licensing()); assertTrue(ready.academy()); assertFalse(ready.advancedServices());
        assertFalse(EraInstitutionAvailability.project(first(), history, 1).licensing());
        var industry = event(3, NORTH, Kind.HUNTER_INDUSTRY_OBSERVED, Origin.COMMITTED, Visibility.PUBLIC);
        history.observe(industry);
        var restored = ChronicleCodec.decode(ChronicleCodec.encode(history));
        assertEquals(Result.DUPLICATE, restored.observe(industry));
        assertTrue(EraInstitutionAvailability.project(first(), restored, 0).advancedServices());
        assertFalse(EraInstitutionAvailability.project(first(), restored, 1).advancedServices());
        assertEquals(3, restored.archivedCount());
    }

    @Test void rumorsPrivateReportsAndOrdinaryCivilianSalesCannotOpenHunterServices() {
        var history = world();
        history.observe(event(1, NORTH, Kind.ASSOCIATION_STAFFED_OBSERVED, Origin.RUMOR, Visibility.PUBLIC));
        history.observe(event(2, NORTH, Kind.HUNTER_RAID_CLEAR, Origin.COMMITTED, Visibility.PRIVATE));
        history.observe(event(3, NORTH, Kind.MARKET_TRADE_OBSERVED, Origin.COMMITTED, Visibility.PUBLIC));
        var first = EraInstitutionAvailability.project(first(), history, 0);
        assertFalse(first.licensing()); assertFalse(first.academy()); assertFalse(first.advancedServices());
        assertFalse(EraInstitutionAvailability.project(policy(SocietyGenerationPlan.Era.DEVELOPING), history, 0).advancedServices());
    }

    @Test void generatedBackstoryAndAwakeningAloneDoNotEstablishQualifiedInstitutions() {
        var history = WorldChronicle.newWorld(SEED, 100, Era.VETERAN, List.of(NORTH, SOUTH));
        history.observe(event(1, NORTH, Kind.AWAKENING, Origin.COMMITTED, Visibility.PUBLIC));
        var availability = EraInstitutionAvailability.project(first(), history, 0);
        assertTrue(availability.provisional()); assertFalse(availability.academy()); assertFalse(availability.advancedServices());
        assertTrue(availability.academyNotice().contains("Provisional registration"));
    }

    @Test void aFundedHunterIndustryEventDevelopsAnExistingEarlyIndustryWithoutSyntheticFieldHistory() {
        var history = world();
        history.observe(event(1, NORTH, Kind.HUNTER_INDUSTRY_OBSERVED, Origin.COMMITTED, Visibility.PUBLIC));
        assertTrue(EraInstitutionAvailability.project(policy(SocietyGenerationPlan.Era.DEVELOPING), history, 0).advancedServices());
        assertFalse(EraInstitutionAvailability.project(first(), history, 0).advancedServices());
        assertFalse(history.hasMilestone(NORTH, Kind.HUNTER_RAID_CLEAR));
    }

    @Test void initialAgeIsStableBoundedAndCanRepresentMoreGenerations() {
        for (var era : SocietyGenerationPlan.Era.values()) {
            var policy = policy(era);
            for (int n = 0; n < 500; n++) {
                UUID id = new UUID(n * 2137L, n * 4567L);
                int age = EraInstitutionAvailability.founderAge(policy, id);
                assertTrue(age >= policy.founderMinimumAge() && age <= policy.founderMaximumAge());
                assertEquals(age, EraInstitutionAvailability.founderAge(policy, id));
            }
        }
        assertTrue(policy(SocietyGenerationPlan.Era.VETERAN).founderMaximumAge() > first().founderMaximumAge());
    }
}
