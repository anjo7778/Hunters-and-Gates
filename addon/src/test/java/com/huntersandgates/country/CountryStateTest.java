package com.huntersandgates.country;

import com.google.gson.JsonParser;
import com.huntersandgates.country.CountryModel.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CountryStateTest {
    @Test void seedsProduceStableBoundedCountriesAndNonOverlappingCityFootprints() {
        for (int count : new int[]{1, 2, 7, 32}) for (int size : new int[]{1024, 65536}) {
            var config = new CountryConfig(count, size, 8);
            var state = new CountryState(48, config);
            assertEquals(state.countries(), new CountryState(48, config).countries());
            assertEquals(count, state.countries().stream().map(Country::name).distinct().count());
            for (var country : state.countries()) for (var city : country.cities()) {
                assertTrue(country.bounds().containsFootprint(city.x(), city.z(), city.radius()));
                assertEquals(country.id(), state.countryAt(city.x(), city.z()));
            }
            assertEquals(-1, state.countryAt(30_000_000, 30_000_000));
            assertEquals(-1, state.countryAt(Double.NaN, 0));
        }
        assertNotEquals(new CountryState(1, CountryConfig.defaults()).countries(), new CountryState(2, CountryConfig.defaults()).countries());
    }
    @Test void settingsNamesAndSitesCannotCorruptExistingGeography() {
        assertThrows(IllegalArgumentException.class, () -> new CountryConfig(0, 4096, 3));
        assertThrows(IllegalArgumentException.class, () -> new CountryConfig(8, Integer.MAX_VALUE, 3));
        var state = new CountryState(6, CountryConfig.defaults()); var before = state.country(0);
        assertTrue(state.edit(0, "Newland", "New City", new Policy(BorderPolicy.ALLIES, true, true)));
        assertEquals(before.bounds(), state.country(0).bounds());
        assertEquals(before.cities().get(1), state.country(0).cities().get(1));
        assertEquals(1, state.revision());
        assertThrows(IllegalArgumentException.class, () -> state.edit(0, "bad\nname", "Capital", Policy.defaults()));
        var capital = state.country(0).cities().getFirst();
        assertThrows(IllegalArgumentException.class, () -> state.relocateSite(0, new City(1, "Overlap", capital.x(), capital.z(), 64, false)));
        assertThrows(IllegalArgumentException.class, () -> state.relocateSite(0, new City(0, "Outside", Integer.MAX_VALUE, 0, 96, true)));
        assertEquals(1, state.revision());
    }
    @Test void nationalityOriginAndGuildSurviveMigrationAndReconciliation() {
        var state = new CountryState(4, new CountryConfig(2, 4096, 1)); UUID id = new UUID(1, 2), guild = new UUID(4, 5);
        var site = state.country(0).cities().getFirst();
        var citizen = state.enroll(id, true, "Legacy origin", site.x(), site.z(), true, guild, 3);
        state.migrate(id, 1, 1, 4);
        state.enroll(id, true, "Another origin", 99999, 99999, false, null, 8);
        assertEquals(0, state.citizen(id).nationality()); assertEquals(1, state.citizen(id).residence());
        assertEquals("Legacy origin", state.citizen(id).origin()); assertEquals(guild, state.citizen(id).guild());
        assertEquals(4, state.citizen(id).lastMigrationCycle());
        assertThrows(IllegalArgumentException.class, () -> state.enroll(id, false, "", 0, 0, false, null, 8));
        assertEquals(citizen.id(), state.citizen(id).id());
    }
    @Test void lawsGovernMigrationWithoutRequiringGuildsAndDoNotCreateHostility() {
        var state = new CountryState(4, new CountryConfig(2, 4096, 0)); UUID id = new UUID(1, 2);
        var site = state.country(0).cities().getFirst(); state.enroll(id, true, "", site.x(), site.z(), true, null, 0);
        var target = state.country(1);
        state.edit(1, target.name(), target.cities().getFirst().name(), new Policy(BorderPolicy.ALLIES, true, true));
        state.migrate(id, 1, 0, 1); assertEquals(0, state.citizen(id).residence());
        assertTrue(state.allowsCrossing(0, 1, true), "Neutral countries permit voluntary emergency aid by default");
        state.diplomacy(0, 1, Relation.COOPERATIVE);
        state.migrate(id, 1, 0, 2); assertEquals(1, state.citizen(id).residence());
        state.diplomacy(0, 1, Relation.CLOSED);
        assertFalse(state.allowsCrossing(0, 1, true));
        assertTrue(state.canEnter(state.citizen(id), 1, false), "Existing residents retain entry");
        assertTrue(state.canEnter(state.citizen(id), 0, false), "Citizens retain entry to their own country");
        assertNull(state.citizen(id).guild());
    }
    @Test void interruptedRegionalDaysResumeEveryCitizenOnceWithoutRerollingMigration() {
        var continuous = population(); var interrupted = CountryCodec.read(CountryCodec.write(continuous));
        continuous.advance(0, 16, Long.MAX_VALUE); interrupted.advance(0, 16, Long.MAX_VALUE);
        for (int cycle = 1; cycle <= 25; cycle++) {
            do { continuous.advance(cycle, 1024, Long.MAX_VALUE); } while (continuous.completedCycle() < cycle);
            int steps = 0;
            do {
                int used = interrupted.advance(cycle, 7, Long.MAX_VALUE); assertTrue(used <= 7);
                if (++steps % 3 == 0) interrupted = CountryCodec.read(CountryCodec.write(interrupted));
            } while (interrupted.completedCycle() < cycle);
        }
        assertEquals(continuous.save(), interrupted.save());
        String before = CountryCodec.write(interrupted);
        assertEquals(0, interrupted.advance(24, 16, Long.MAX_VALUE));
        assertEquals(before, CountryCodec.write(interrupted));
        assertTrue(interrupted.citizens().stream().anyMatch(citizen -> citizen.lastMigrationCycle() > 0));
        assertTrue(interrupted.citizens().stream().allMatch(citizen -> citizen.lastCycle() == 25));
    }
    @Test void busyAndGuildHuntersDoNotReceiveSecondAutonomousActivityDecisions() {
        var state = population(); UUID guild = new UUID(42, 2);
        for (var citizen : state.citizens()) state.observe(citizen.id(), guild, true, false, 100, -1);
        state.advance(0, 500, Long.MAX_VALUE);
        for (int day = 1; day <= 40; day++) state.advance(day, 500, Long.MAX_VALUE);
        assertTrue(state.citizens().stream().allMatch(citizen -> citizen.lastMigrationCycle() == -1 && citizen.guild().equals(guild)));
    }
    @Test void nativeOperationIdsPreventRepeatedAidAndSuccessfulAidDevelopsDiplomacy() {
        var state = new CountryState(5, new CountryConfig(2, 4096, 0));
        UUID first = new UUID(2, 3);
        assertTrue(state.recordResponse(first, 0, 1, 1, true));
        state = CountryCodec.read(CountryCodec.write(state));
        assertFalse(state.recordResponse(first, 0, 1, 1, true));
        assertEquals(1, state.aidSent(0)); assertEquals(1, state.aidReceived(1));
        state.recordResponse(new UUID(2, 4), 0, 1, 2, true);
        state.recordResponse(new UUID(2, 5), 1, 0, 3, true);
        assertEquals(Relation.COOPERATIVE, state.relation(0, 1));
        state.diplomacy(0, 1, Relation.CLOSED);
        state.recordResponse(new UUID(2, 6), 0, 1, 4, true);
        assertEquals(Relation.CLOSED, state.relation(0, 1), "A recorded historical result cannot silently reopen explicit closure");
    }
    @Test void malformedNumbersFlagsMissingFieldsAndDuplicateIdentityAreRejected() {
        String json = CountryCodec.write(population());
        for (String number : new String[]{"1.5", "\"8\"", "9223372036854775808", "1e-9999"}) {
            var raw = JsonParser.parseString(json).getAsJsonObject();
            raw.add("revision", JsonParser.parseString(number));
            assertThrows(IllegalArgumentException.class, () -> CountryCodec.read(raw.toString()));
        }
        var flags = JsonParser.parseString(json).getAsJsonObject();
        flags.getAsJsonArray("citizens").get(0).getAsJsonObject().addProperty("active", "true");
        assertThrows(IllegalArgumentException.class, () -> CountryCodec.read(flags.toString()));
        var missing = JsonParser.parseString(json).getAsJsonObject(); missing.remove("pending");
        assertThrows(IllegalArgumentException.class, () -> CountryCodec.read(missing.toString()));
        var duplicate = JsonParser.parseString(json).getAsJsonObject();
        duplicate.getAsJsonArray("citizens").add(duplicate.getAsJsonArray("citizens").get(0).deepCopy());
        assertThrows(IllegalArgumentException.class, () -> CountryCodec.read(duplicate.toString()));
    }
    @Test void invalidWorkCursorAndUnknownCitizenDoNotDiscardUnfinishedDay() {
        var state = population(); state.advance(0, 1, Long.MAX_VALUE); state.advance(1, 1, Long.MAX_VALUE);
        var root = JsonParser.parseString(CountryCodec.write(state)).getAsJsonObject();
        root.addProperty("cursor", 5000);
        assertThrows(IllegalArgumentException.class, () -> CountryCodec.read(root.toString()));
        root.addProperty("cursor", 2);
        assertThrows(IllegalArgumentException.class, () -> CountryCodec.read(root.toString()),
                "An in-range cursor cannot skip a citizen without a committed daily checkpoint");
        root.addProperty("cursor", 1); root.getAsJsonArray("pending").add(new UUID(999, 999).toString());
        assertThrows(IllegalArgumentException.class, () -> CountryCodec.read(root.toString()));
    }
    @Test void saturatedAidTotalsRejectBeforeAnyLedgerOrDiplomacyMutation() {
        var state = new CountryState(75, new CountryConfig(2, 1024, 0));
        var root = JsonParser.parseString(CountryCodec.write(state)).getAsJsonObject();
        root.getAsJsonArray("totals").get(0).getAsJsonObject().addProperty("sent", Long.MAX_VALUE);
        var saturated = CountryCodec.read(root.toString());
        String before = CountryCodec.write(saturated);
        assertThrows(ArithmeticException.class, () -> saturated.recordResponse(new UUID(7, 8), 0, 1, 1, true));
        assertEquals(before, CountryCodec.write(saturated));
    }
    private static CountryState population() {
        var state = new CountryState(92873, new CountryConfig(4, 1024, 2));
        for (int i = 0; i < 96; i++) {
            UUID id = new UUID(42, i + 1);
            state.enroll(id, false, "native", 0, 0, false, null, 0);
            state.observe(id, null, true, true, 100, -1);
        }
        return state;
    }
}
