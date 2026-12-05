package com.huntersandgates.country;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.country.CountryModel.*;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CountryRoadPolicyTest {
    @Test void absentWholeExtensionMigratesWithoutChoosingTrafficSideOrRerollingGeography() {
        var original = new CountryState(9173, new CountryConfig(4, 1024, 1));
        var checkpoint = JsonParser.parseString(CountryCodec.write(original)).getAsJsonObject();
        for (var raw : checkpoint.getAsJsonArray("countries")) raw.getAsJsonObject().getAsJsonObject("policy").remove("roadPolicy");
        var restored = CountryCodec.read(checkpoint.toString());
        assertEquals(original.save(), restored.save());
        assertTrue(restored.countries().stream().allMatch(country -> country.policy().road().equals(RoadPolicy.defaults())));
        assertEquals(RoadPolicy.defaults(), new Policy(BorderPolicy.RESIDENTS, false, false).road());
        assertTrue(CountryCodec.write(restored).contains("\"roadPolicy\""));
    }

    @Test void roadPolicyPersistsAndOrdinaryNameOrLawEditsCannotResetIt() {
        var state = new CountryState(91, new CountryConfig(2, 4096, 1));
        var old = state.country(0); var other = state.country(1);
        var road = new RoadPolicy(TrafficSide.LEFT, SupplyRegion.EAST_ASIA, false);
        assertTrue(state.editRoad(0, road, false));
        assertTrue(state.edit(0, "Canada", "New Capital", new Policy(BorderPolicy.ALLIES, false, false)));
        assertEquals(road, state.country(0).policy().road());
        assertEquals(old.id(), state.country(0).id()); assertEquals(old.bounds(), state.country(0).bounds());
        assertEquals(old.cities().get(1), state.country(0).cities().get(1));
        assertEquals(other, state.country(1));
        assertEquals(2, state.revision());
        assertEquals(state.save(), CountryCodec.read(CountryCodec.write(state)).save());
    }

    @Test void activeTripDenialPreservesTheCompleteCheckpointAndUnchangedRoadPolicyIsIdempotent() {
        var state = new CountryState(91, new CountryConfig(2, 4096, 1));
        String before = CountryCodec.write(state);
        assertThrows(IllegalStateException.class, () -> state.editRoad(0,
                new RoadPolicy(TrafficSide.RIGHT, SupplyRegion.NORTH_AMERICA, true), true));
        assertEquals(before, CountryCodec.write(state));
        assertFalse(state.editRoad(0, RoadPolicy.defaults(), true));
        assertEquals(before, CountryCodec.write(state));
        assertTrue(state.editRoad(0, new RoadPolicy(TrafficSide.RIGHT, SupplyRegion.NORTH_AMERICA, true), false));
        assertEquals(1, state.revision());
    }

    @Test void explicitSupplierAndImportChangesPreserveTheExistingOtherCountryLaws() {
        var state = new CountryState(16, new CountryConfig(2, 4096, 1));
        var original = state.country(0);
        state.edit(0, original.name(), original.cities().getFirst().name(), new Policy(BorderPolicy.RESIDENTS, false, true));
        var before = state.country(0);
        var road = new RoadPolicy(TrafficSide.RIGHT, SupplyRegion.EUROPE, false);
        assertTrue(state.editRoad(0, road, false));
        var after = state.country(0);
        assertEquals(before.name(), after.name()); assertEquals(before.government(), after.government());
        assertEquals(before.association(), after.association()); assertEquals(before.cities(), after.cities());
        assertEquals(BorderPolicy.RESIDENTS, after.policy().border());
        assertFalse(after.policy().migrationAllowed()); assertTrue(after.policy().internationalAid());
        assertEquals(road, after.policy().road());
    }

    @Test void presentPartialNullAndMalformedRoadPolicyNeverBecomeLegacyDefaults() {
        var state = new CountryState(42, new CountryConfig(1, 4096, 0));
        String valid = CountryCodec.write(state);
        List<Consumer<JsonObject>> mutations = List.of(
                policy -> policy.add("roadPolicy", JsonParser.parseString("null")),
                policy -> policy.add("roadPolicy", JsonParser.parseString("true")),
                policy -> policy.add("roadPolicy", new JsonObject()),
                policy -> policy.getAsJsonObject("roadPolicy").remove("trafficSide"),
                policy -> policy.getAsJsonObject("roadPolicy").remove("supplyRegion"),
                policy -> policy.getAsJsonObject("roadPolicy").remove("importsAllowed"),
                policy -> policy.getAsJsonObject("roadPolicy").addProperty("trafficSide", "AUTO"),
                policy -> policy.getAsJsonObject("roadPolicy").addProperty("supplyRegion", "JAPAN"),
                policy -> policy.getAsJsonObject("roadPolicy").addProperty("importsAllowed", "false"),
                policy -> policy.getAsJsonObject("roadPolicy").add("trafficSide", JsonParser.parseString("null")));
        for (var mutation : mutations) {
            var raw = JsonParser.parseString(valid).getAsJsonObject();
            mutation.accept(raw.getAsJsonArray("countries").get(0).getAsJsonObject().getAsJsonObject("policy"));
            assertThrows(IllegalArgumentException.class, () -> CountryCodec.read(raw.toString()), raw.toString());
        }
    }
}
