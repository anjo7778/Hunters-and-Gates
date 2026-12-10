package com.huntersandgates.monarch;

import com.google.gson.JsonParser;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerOwnership;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyCodec;
import com.huntersandgates.policy.PowerSelection;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchPolicyTest {
    @Test void rosterGroupsStableIdsWithoutInventingOwnershipOrDiscardingOrdinaryTechniques() {
        assertEquals(9, MonarchRoster.definitions().size());
        assertEquals("sans", MonarchRoster.byId("judgment").orElseThrow().familyId());
        assertEquals("huntersgates:soul_warden", MonarchRoster.byId("judgment").orElseThrow().nativeVesselId());
        assertEquals("shadow", MonarchRoster.byVesselId("sololeveling:ashborn").orElseThrow().id());
        assertTrue(MonarchRoster.ordinaryTechnique("healing"));
        assertTrue(MonarchRoster.permitsNewFamily("sans"));
        assertFalse(MonarchRoster.permitsNewFamily("saiyan"));
        assertTrue(MonarchRoster.byId("sans").isEmpty(), "A family is not a Monarch identity");
        assertThrows(UnsupportedOperationException.class, () -> MonarchRoster.definitions().clear());
    }

    @Test void legacyPoliciesRoundTripUnchangedAndAdoptionRetainsEveryRule() {
        var old = PowerPolicy.defaults();
        String encoded = PowerPolicyCodec.write(old);
        assertEquals(1, JsonParser.parseString(encoded).getAsJsonObject().get("schema").getAsInt());
        assertEquals(old, PowerPolicyCodec.read(encoded));
        var adopted = old.withMonarchs(MonarchRules.recommended());
        assertEquals(old.families(), adopted.families());
        assertEquals(old.playerPools(), adopted.playerPools());
        assertEquals(old.npcMastery(), adopted.npcMastery());
        assertEquals(adopted, PowerPolicyCodec.read(PowerPolicyCodec.write(adopted)));
        assertEquals(adopted, adopted.withCatalogDefaults(PowerCatalog.get()));
        assertEquals(old, adopted.withMonarchs(MonarchRules.legacy()));
    }

    @Test void retiredAcquisitionCannotBeRestoredByAWeightWhileExistingHoldingsRemain() {
        var original = PowerPolicy.defaults();
        var active = original.withMonarchs(MonarchRules.recommended());
        var holder = PowerHolder.player(UUID.fromString("e9c99791-d757-4d01-81d8-f2f136e91320"));
        var ownership = new PowerOwnership();
        ownership.observe(holder, "saiyan");
        assertTrue(ownership.families(holder).contains("saiyan"));
        assertFalse(PowerSelection.baseEligible(active, PowerCatalog.get(), "saiyan", false));
        assertTrue(PowerSelection.baseEligible(active, PowerCatalog.get(), "sans", false));
        assertEquals(original.family("saiyan"), active.family("saiyan"));
        assertTrue(ownership.families(holder).contains("saiyan"));
    }

    @Test void malformedOrFutureMonarchSettingsFailWithoutWeakeningLegacyLimits() {
        String valid = PowerPolicyCodec.write(PowerPolicy.defaults().withMonarchs(MonarchRules.recommended()));
        for (String bad : new String[]{"-1", "1000001", "0.5", "\"1000\"", "1e100"}) {
            var json = JsonParser.parseString(valid).getAsJsonObject();
            json.getAsJsonObject("monarchs").add("candidate_chance_per_million", JsonParser.parseString(bad));
            assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(json.toString()));
        }
        var unknown = JsonParser.parseString(valid).getAsJsonObject();
        unknown.getAsJsonObject("monarchs").addProperty("mode", "EVERYONE_IS_GOD");
        assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(unknown.toString()));
        unknown.addProperty("schema", 1);
        assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(unknown.toString()));
        assertEquals(1_000_000, PowerPolicyCodec.read(PowerPolicyCodec.write(PowerPolicy.defaults()
                .withMonarchs(MonarchRules.recommended().withCandidateChance(1_000_000)))).monarchs().candidateChancePerMillion());
    }

    @Test void populationModesAreDistinctAndNeverAlterMasteryPolicy() {
        assertFalse(MonarchRules.Mode.PLAYER_EXCLUSIVE.allowsNpcs());
        assertTrue(MonarchRules.Mode.UNIQUE.allowsNpcs());
        assertFalse(MonarchRules.Mode.UNIQUE.autonomousNpcs());
        assertTrue(MonarchRules.Mode.LIVING_WORLD.autonomousNpcs());
        assertTrue(MonarchRules.Mode.LIVING_WORLD.unique());
        assertFalse(MonarchRules.Mode.UNRESTRICTED.unique());
        assertFalse(MonarchRules.legacy().active());
        assertFalse(MonarchRules.recommended().exceptionalAwakenings());
        assertThrows(IllegalArgumentException.class, () -> MonarchRules.recommended().withCandidateChance(-1));
    }

    @Test void explicitFirstAdoptionMakesTheReducedDefaultRosterReachableWithoutRerollingSettings() {
        var original = PowerPolicy.defaults();
        assertEquals(0, original.family("ice").npcWeight());
        assertEquals(0, original.family("super_strength").npcWeight());
        var adopted = MonarchPolicyPresets.adopt(original, MonarchRules.recommended(), PowerCatalog.get());
        for (String family : new String[]{"ice", "super_strength"}) {
            assertTrue(adopted.family(family).playerWeight() > 0);
            assertTrue(adopted.family(family).npcWeight() > 0);
            assertTrue(adopted.npcPools().get(adopted.family(family).rarity()) > 0);
        }
        assertEquals(original.playerStart(), adopted.playerStart());
        assertEquals(original.npcMastery(), adopted.npcMastery());
        assertEquals(original.family("saiyan"), adopted.family("saiyan"));
        assertEquals(adopted, MonarchPolicyPresets.adopt(adopted, adopted.monarchs(), PowerCatalog.get()));
    }

    @Test void explicitAdoptionPreservesCustomizedAcquisitionIncludingZeroOddsAndReservations() {
        var original = PowerPolicy.defaults();
        var families = new java.util.LinkedHashMap<>(original.families());
        var old = families.get("ice");
        families.put("ice", new PowerPolicy.FamilyRule(PowerPolicy.Availability.UNIQUE, old.rarity(), 0, 0,
                old.npcOptIn(), true, old.npcMastery()));
        var custom = new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(), original.playerStart());
        var adopted = MonarchPolicyPresets.adopt(custom, MonarchRules.recommended(), PowerCatalog.get());
        assertEquals(custom.families(), adopted.families());
        assertEquals(custom.playerPools(), adopted.playerPools());
        assertEquals(custom.npcPools(), adopted.npcPools());
        assertEquals(0, adopted.family("ice").npcWeight());
    }
}
