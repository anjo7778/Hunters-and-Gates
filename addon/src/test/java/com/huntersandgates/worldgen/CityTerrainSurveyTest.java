package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryModel.Policy;
import com.huntersandgates.worldgen.CityTerrainSurvey.Decision;
import com.huntersandgates.worldgen.CityTerrainSurvey.Heights;
import com.huntersandgates.worldgen.CityTerrainSurvey.Outcome;
import com.huntersandgates.worldgen.CityTerrainSurvey.Reason;
import com.huntersandgates.worldgen.CityTerrainSurvey.Sample;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CityTerrainSurveyTest {
    @Test
    void dryOriginalsRemainInPlaceAndEachUsesNineCoordinatePairs() {
        var input = CountryModel.generate(613, new CountryConfig(3, 1024, 2));
        AtomicInteger calls = new AtomicInteger();
        var result = CityTerrainSurvey.survey(613, input, (x, z) -> { calls.incrementAndGet(); return dry(65); });
        assertEquals(input, result.countries());
        assertEquals(9, result.admittedSiteCount());
        assertEquals(81, calls.get());
        assertEquals(calls.get(), result.sampledCoordinates());
        for (Decision decision : result.decisions()) {
            assertEquals(Outcome.READY, decision.outcome());
            assertEquals(Reason.SUITABLE, decision.reason());
            assertEquals(0, decision.candidateIndex());
            assertEquals(9, decision.sampledCoordinates());
            assertTrue(result.admitted(decision.countryId(), decision.cityId()));
        }
        assertFalse(result.admitted(-1, 0)); assertFalse(result.admitted(32, 0)); assertFalse(result.admitted(0, 9));
    }

    @Test
    void aWetCornerRelocatesToFirstSuitableCandidateWithoutChangingIdentityOrRadius() {
        Country original = country(new Bounds(-512, -512, 512, 512), new City(0, "Capital", 0, 0, 96, true));
        var result = CityTerrainSurvey.survey(17, List.of(original), CityTerrainSurveyTest::wetNorthwestCorner);
        Decision decision = result.decisions().getFirst();
        assertEquals(Outcome.RELOCATED, decision.outcome());
        // North and west retain the wet northwestern corner. East is the first candidate that excludes it.
        assertEquals(3, decision.candidateIndex());
        assertEquals(96, decision.selectedX()); assertEquals(0, decision.selectedZ());
        assertEquals(18, decision.sampledCoordinates());
        assertTrue(CityTerrainSurvey.assess(decision.samples()).suitable());
        City relocated = result.countries().getFirst().cities().getFirst();
        assertEquals(new City(0, "Capital", 96, 0, 96, true), relocated);
        assertEquals(original.bounds(), result.countries().getFirst().bounds());
        assertEquals(original.policy(), result.countries().getFirst().policy());
        assertEquals(0, original.cities().getFirst().x(), "The input country was never mutated");
    }

    @Test
    void pendingRegionalSitesBlockCandidatesBeforeTerrainQueries() {
        Country original = country(new Bounds(-512, -512, 512, 512),
                new City(0, "Capital", 0, 0, 96, true), new City(1, "Regional", 250, 0, 64, false));
        Set<String> queried = new HashSet<>();
        var result = CityTerrainSurvey.survey(17, List.of(original), (x, z) -> {
            queried.add(x + ":" + z); return wetNorthwestCorner(x, z);
        });
        Decision capital = result.decisions().getFirst();
        assertEquals(4, capital.candidateIndex(), "The east candidate overlaps the pending regional site; south is valid");
        assertEquals(18, capital.sampledCoordinates());
        assertFalse(queried.contains("192:0"), "A rejected overlapping footprint must not ask for its new east samples");
        assertEquals(new City(0, "Capital", 0, 96, 96, true), result.countries().getFirst().cities().getFirst());
        assertEquals(original.cities().get(1), result.countries().getFirst().cities().get(1));
        assertEquals(Outcome.READY, result.decisions().get(1).outcome());
    }

    @Test
    void nationalBoundsRejectAllAlternativeCandidatesWithoutSamplingThem() {
        Country original = country(new Bounds(-128, -128, 129, 129), new City(0, "Capital", 0, 0, 96, true));
        AtomicInteger calls = new AtomicInteger();
        var result = CityTerrainSurvey.survey(1, List.of(original), (x, z) -> {
            calls.incrementAndGet(); assertTrue(original.bounds().contains(x, z)); return new Heights(60, 65);
        });
        assertEquals(9, calls.get()); assertEquals(9, result.sampledCoordinates());
        assertEquals(Outcome.UNSUITABLE, result.decisions().getFirst().outcome());
        assertEquals(List.of(original), result.countries());
        assertFalse(result.admitted(0, 0));
    }

    @Test
    void noSuitableCandidateRetainsOriginalLogicalSiteWithoutPhysicalFallback() {
        Country original = country(new Bounds(-512, -512, 512, 512), new City(0, "Capital", 0, 0, 96, true));
        Set<String> queried = new HashSet<>(); AtomicInteger calls = new AtomicInteger();
        var result = CityTerrainSurvey.survey(23, List.of(original), (x, z) -> {
            assertTrue(queried.add(x + ":" + z), "Each coordinate is sampled once within a site");
            calls.incrementAndGet(); return new Heights(60, 65);
        });
        Decision rejected = result.decisions().getFirst();
        assertEquals(25, calls.get()); assertEquals(25, result.sampledCoordinates());
        assertEquals(Outcome.UNSUITABLE, rejected.outcome());
        assertEquals(Reason.NO_SUITABLE_CANDIDATE, rejected.reason());
        assertEquals(Reason.WET, CityTerrainSurvey.assess(rejected.samples()).reason());
        assertEquals(-1, rejected.candidateIndex()); assertEquals(9, rejected.samples().size());
        assertEquals(List.of(original), result.countries()); assertEquals(0, result.admittedSiteCount());
        assertFalse(result.admitted(0, 0));
    }

    @Test
    void maximumConfigurationHasStrictlyBoundedSurveyWork() {
        var countries = CountryModel.generate(-517, new CountryConfig(32, 65536, 8));
        AtomicInteger calls = new AtomicInteger();
        var result = CityTerrainSurvey.survey(-517, countries, (x, z) -> { calls.incrementAndGet(); return new Heights(60, 65); });
        assertEquals(288, result.decisions().size());
        assertEquals(25 * 288, calls.get());
        assertEquals(calls.get(), result.sampledCoordinates());
        assertEquals(0, result.admittedSiteCount());
        assertEquals(countries, result.countries());
        assertTrue(result.decisions().stream().allMatch(decision -> decision.sampledCoordinates() == 25));
    }

    @Test
    void nativeGradeThresholdsAndFirstFreeHeightAreAppliedExactly() {
        int[] thresholds = {75, 83, 91, 99, 107, 115, 123, 131};
        for (int index = 0; index < thresholds.length; index++) {
            assertEquals(index, CityTerrainSurvey.nativeLevel(thresholds[index] - 1));
            assertEquals(index + 1, CityTerrainSurvey.nativeLevel(thresholds[index]));
        }
        assertEquals(0, CityTerrainSurvey.nativeLevel(Integer.MIN_VALUE));
        assertEquals(8, CityTerrainSurvey.nativeLevel(Integer.MAX_VALUE));
        var low = CityTerrainSurvey.assess(flatSamples(64));
        assertEquals(63, low.minimumSurfaceY()); assertEquals(8, low.maximumFill()); assertTrue(low.suitable());
        assertEquals(Reason.EXCESS_FILL, CityTerrainSurvey.assess(flatSamples(63)).reason());
        var high = CityTerrainSurvey.assess(flatSamples(104));
        assertEquals(103, high.maximumSurfaceY()); assertEquals(8, high.maximumCut()); assertTrue(high.suitable());
        assertEquals(Reason.EXCESS_CUT, CityTerrainSurvey.assess(flatSamples(105)).reason());
        assertEquals(Reason.EXCESS_CUT, CityTerrainSurvey.assess(flatSamples(180)).reason(),
                "A dry high plateau still exceeds the native capped elevation");
    }

    @Test
    void wetReliefAndNativeLevelSpanEachRejectOtherwisePlausibleTerrain() {
        var relief12 = flatSamples(65); relief12.set(0, new Sample(-96, -96, 64, 64)); relief12.set(8, new Sample(96, 96, 76, 76));
        assertTrue(CityTerrainSurvey.assess(relief12).suitable());
        relief12.set(8, new Sample(96, 96, 77, 77));
        assertEquals(Reason.EXCESS_RELIEF, CityTerrainSurvey.assess(relief12).reason());
        var twoLevels = flatSamples(75); twoLevels.set(0, new Sample(-96, -96, 74, 74)); twoLevels.set(8, new Sample(96, 96, 83, 83));
        assertEquals(Reason.LEVEL_SPAN, CityTerrainSurvey.assess(twoLevels).reason());
        var wet = flatSamples(65); wet.set(0, new Sample(-96, -96, 65, 66));
        assertEquals(Reason.WET, CityTerrainSurvey.assess(wet).reason());
        assertEquals(1, CityTerrainSurvey.assess(wet).wetSamples());
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.assess(List.of()));
    }

    @Test
    void orderingNamesPoliciesAndRestorationDoNotChangeFrozenDecisions() {
        var original = CountryModel.generate(8123, new CountryConfig(4, 1024, 1));
        var shuffled = new ArrayList<>(original); Collections.reverse(shuffled);
        var first = CityTerrainSurvey.survey(8123, original, (x, z) -> dry(65));
        var reordered = CityTerrainSurvey.survey(8123, shuffled, (x, z) -> dry(65));
        assertEquals(first.decisions(), reordered.decisions()); assertEquals(first.fingerprint(), reordered.fingerprint());
        List<Country> renamed = first.countries().stream().map(country -> country.edited("Renamed " + country.id(),
                "New capital " + country.id(), new Policy(CountryModel.BorderPolicy.RESIDENTS, false, false))).toList();
        var decisions = new ArrayList<>(first.decisions()); Collections.reverse(decisions);
        var restored = CityTerrainSurvey.restore(8123, renamed, decisions);
        assertEquals(first.fingerprint(), restored.fingerprint());
        assertEquals(first.decisions(), restored.decisions()); assertEquals(renamed, restored.countries());
        assertNotEquals(first.fingerprint(), CityTerrainSurvey.fingerprint(8124, first.decisions()));
        assertEquals(first.fingerprint(), CityTerrainSurvey.fingerprint(8123, decisions));
    }

    @Test
    void immutableResultsAndSamplerFailureCannotMutateInputCountries() {
        var input = new ArrayList<>(List.of(country(new Bounds(-512, -512, 512, 512), new City(0, "Capital", 0, 0, 96, true))));
        var original = List.copyOf(input);
        AtomicInteger calls = new AtomicInteger();
        assertThrows(IllegalStateException.class, () -> CityTerrainSurvey.survey(7, input, (x, z) -> {
            if (calls.incrementAndGet() > 9) throw new IllegalStateException("sample failed");
            return new Heights(60, 65);
        }));
        assertEquals(original, input);
        var result = CityTerrainSurvey.survey(7, input, (x, z) -> dry(65)); input.clear();
        assertEquals(original, result.countries());
        assertThrows(UnsupportedOperationException.class, () -> result.countries().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.decisions().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.decisions().getFirst().samples().clear());
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.survey(7, original, (x, z) -> null));
    }

    @Test
    void unsupportedIsExplicitUnsampledAndCannotBeMixedWithSurveyedSites() {
        var countries = CountryModel.generate(98, new CountryConfig(1, 1024, 1));
        var unsupported = CityTerrainSurvey.unsupported(98, countries);
        assertEquals(countries, unsupported.countries()); assertEquals(0, unsupported.sampledCoordinates());
        assertEquals(0, unsupported.admittedSiteCount());
        for (Decision decision : unsupported.decisions()) {
            assertEquals(Outcome.UNSUPPORTED, decision.outcome()); assertEquals(Reason.UNSUPPORTED_GENERATOR, decision.reason());
            assertEquals(-1, decision.candidateIndex()); assertTrue(decision.samples().isEmpty()); assertFalse(decision.admitted());
        }
        assertEquals(unsupported.fingerprint(), CityTerrainSurvey.restore(98, countries, unsupported.decisions()).fingerprint());
        var mixed = new ArrayList<>(unsupported.decisions());
        mixed.set(0, CityTerrainSurvey.survey(98, countries, (x, z) -> dry(65)).decisions().getFirst());
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.validateDecisions(mixed));
    }

    @Test
    void versionOneFingerprintSerializationRemainsStableForSavedCheckpoints() {
        Country original = country(new Bounds(-512, -512, 512, 512), new City(0, "Capital", 0, 0, 96, true));
        var result = CityTerrainSurvey.unsupported(17, List.of(original));
        assertEquals("2bff47a9473b5aede3093fffa1337fdc156df6a174e25868df3fa25afa3510b5", result.fingerprint(),
                "Changing the canonical checkpoint representation requires an explicit policy/schema compatibility decision");
    }

    @Test
    void decisionRestorationRejectsWrongSamplesOutcomesCountsAndHeightPairs() {
        var ready = CityTerrainSurvey.survey(5, List.of(country(new Bounds(-512, -512, 512, 512),
                new City(0, "Capital", 0, 0, 96, true))), (x, z) -> dry(65)).decisions().getFirst();
        assertThrows(IllegalArgumentException.class, () -> copy(ready, 0, 10, Outcome.READY, Reason.SUITABLE, ready.samples()));
        assertThrows(IllegalArgumentException.class, () -> copy(ready, 0, 9, Outcome.RELOCATED, Reason.SUITABLE, ready.samples()));
        assertThrows(IllegalArgumentException.class, () -> copy(ready, -1, 25, Outcome.UNSUITABLE, Reason.NO_SUITABLE_CANDIDATE, ready.samples()));
        assertThrows(IllegalArgumentException.class, () -> copy(ready, -1, 0, Outcome.UNSUPPORTED, Reason.UNSUPPORTED_GENERATOR, ready.samples()));
        var duplicates = new ArrayList<>(ready.samples()); duplicates.set(0, duplicates.get(1));
        assertThrows(IllegalArgumentException.class, () -> copy(ready, 0, 9, Outcome.READY, Reason.SUITABLE, duplicates));
        var wrongPoint = new ArrayList<>(ready.samples()); wrongPoint.set(0, new Sample(-95, -96, 65, 65));
        assertThrows(IllegalArgumentException.class, () -> copy(ready, 0, 9, Outcome.READY, Reason.SUITABLE, wrongPoint));
        var wet = new ArrayList<>(ready.samples()); wet.set(0, new Sample(-96, -96, 65, 66));
        assertThrows(IllegalArgumentException.class, () -> copy(ready, 0, 9, Outcome.READY, Reason.SUITABLE, wet));
        assertThrows(IllegalArgumentException.class, () -> new Heights(66, 65));
        assertThrows(IllegalArgumentException.class, () -> new Heights(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new Sample(Integer.MIN_VALUE, 0, 65, 65));
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.validateDecisions(List.of(ready, ready)));
        var missingFirst = new Decision(1, 0, 0, 0, 0, 0, 96, 0, 9, Outcome.READY, Reason.SUITABLE, ready.samples());
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.validateDecisions(List.of(missingFirst)));
    }

    @Test
    void structuralValidationPrecedesExactCountryBindingAndAccounting() {
        Country original = country(new Bounds(-512, -512, 512, 512), new City(0, "Capital", 0, 0, 96, true));
        var result = CityTerrainSurvey.survey(17, List.of(original), CityTerrainSurveyTest::wetNorthwestCorner);
        Decision relocated = result.decisions().getFirst();
        var undercount = copy(relocated, 3, 17, Outcome.RELOCATED, Reason.SUITABLE, relocated.samples());
        assertEquals(List.of(undercount), CityTerrainSurvey.validateDecisions(List.of(undercount)),
                "Structural loading cannot know which prior candidates passed national/topology checks");
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.restore(17, result.countries(), List.of(undercount)));
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.restore(17, List.of(original), result.decisions()));
        Country originalOutsideBounds = country(new Bounds(0, -512, 512, 512), result.countries().getFirst().cities().getFirst());
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.restore(17, List.of(originalOutsideBounds), result.decisions()));
        var reversedSamples = new ArrayList<>(relocated.samples()); Collections.reverse(reversedSamples);
        Decision canonical = copy(relocated, 3, 18, Outcome.RELOCATED, Reason.SUITABLE, reversedSamples);
        assertEquals(relocated, canonical);
        assertEquals(result.fingerprint(), CityTerrainSurvey.restore(17, result.countries(), List.of(canonical)).fingerprint());
    }

    @Test
    void invalidCountryIdentityOrOverlappingNationalBoundsFailBeforeSampling() {
        Country one = country(new Bounds(-512, -512, 512, 512), new City(0, "Capital", 0, 0, 96, true));
        Country two = new Country(1, "Other", "Council", "Other Association", one.bounds(),
                List.of(new City(0, "Other Capital", 0, 0, 96, true)), Policy.defaults());
        CityTerrainSurvey.Sampler mustNotRun = (x, z) -> { fail("Invalid input must precede terrain sampling"); return dry(65); };
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.survey(1, List.of(one, two), mustNotRun));
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.survey(1, List.of(two), mustNotRun));
        assertThrows(IllegalArgumentException.class, () -> CityTerrainSurvey.survey(1, List.of(one, one), mustNotRun));
    }

    private static Country country(Bounds bounds, City... cities) {
        return new Country(0, "Country", "Council", "Country Association", bounds, List.of(cities), Policy.defaults());
    }
    private static Heights dry(int height) { return new Heights(height, height); }
    private static Heights wetNorthwestCorner(int x, int z) { return x == -96 && z == -96 ? new Heights(60, 65) : dry(65); }
    private static ArrayList<Sample> flatSamples(int height) {
        var samples = new ArrayList<Sample>();
        for (int z : new int[]{-96, 0, 96}) for (int x : new int[]{-96, 0, 96}) samples.add(new Sample(x, z, height, height));
        return samples;
    }
    private static Decision copy(Decision value, int candidate, int sampled, Outcome outcome, Reason reason, List<Sample> samples) {
        return new Decision(value.countryId(), value.cityId(), value.originX(), value.originZ(), value.selectedX(), value.selectedZ(),
                value.radius(), candidate, sampled, outcome, reason, samples);
    }
}
