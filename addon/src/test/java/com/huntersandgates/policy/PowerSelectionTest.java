package com.huntersandgates.policy;

import com.huntersandgates.platform.PowerCatalog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.PowerPolicy.*;
import static org.junit.jupiter.api.Assertions.*;

final class PowerSelectionTest {
    private static final PlayerStart RANDOM = new PlayerStart(StartMode.RANDOM, Rarity.COMMON, "");
    private static final PowerHolder PLAYER = PowerHolder.player(new UUID(17, 29));

    @Test void defaultsProtectRestrictedFamiliesAndPreserveTheFourFamilyAcquisitionPool() {
        var policy = PowerPolicy.defaults();
        var catalog = PowerCatalog.get();
        assertEquals(74, policy.families().size());
        assertEquals(74, catalog.enabledFamilies().size());
        assertEquals(4, catalog.awakeningFamilies().size());
        assertEquals(Map.of("sans",1/12.0,"lightning",4/12.0,"spirit_arsenal",3/12.0,"kinetic",4/12.0),
                PowerSelection.probabilities(policy,catalog,false,id->true));
        for(var family:catalog.families().values())if(!family.automaticAwakening()){
            assertEquals(0,policy.family(family.id()).playerWeight());
            assertEquals(0,policy.family(family.id()).npcWeight());
        }
        assertEquals(Availability.PLAYER_EXCLUSIVE, policy.family("sans").availability());
        assertEquals(0, policy.family("sans").npcWeight());
        assertTrue(PowerSelection.baseEligible(policy, catalog, "sans", false));
        assertFalse(PowerSelection.baseEligible(policy, catalog, "sans", true));
        var chances = PowerSelection.probabilities(policy, catalog, false, id -> true);
        assertEquals(java.util.Set.of("sans", "lightning", "spirit_arsenal", "kinetic"), chances.keySet());
        for (var family : catalog.families().values()) {
            if (!family.automaticAwakening()) {
                assertEquals(0, policy.family(family.id()).playerWeight());
                assertEquals(0, policy.family(family.id()).npcWeight());
            }
        }
        var fire = new PlayerStart(StartMode.FAMILY, Rarity.COMMON, "fire");
        assertEquals("fire", PowerSelection.choose(policy, catalog, PLAYER, 1, fire, id -> true).orElseThrow());
    }

    @Test void settingsCannotActivateAnUnimplementedCatalogEntry() {
        var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(
                getClass().getResourceAsStream("/data/huntersgates/powers/catalog.json"))).getAsJsonObject();
        for (var item : json.getAsJsonArray("families")) {
            var family = item.getAsJsonObject();
            if (family.get("id").getAsString().equals("fire")) family.addProperty("enabled", false);
        }
        var catalog = PowerCatalog.parse(json);
        var policy = PowerPolicy.defaults(catalog);
        var rules = new LinkedHashMap<>(policy.families());
        rules.put("fire", new FamilyRule(Availability.SHARED, Rarity.COMMON, 1, 1, true, false, null));
        var customized = copy(policy, rules, policy.playerPools(), RANDOM);
        assertFalse(PowerSelection.baseEligible(customized, catalog, "fire", false));
        assertFalse(PowerSelection.baseEligible(customized, catalog, "fire", true));
    }

    @Test void probabilitiesUseTwoStagesAndRenormalizeOnlyEligibleBuckets() {
        var policy = weightedPolicy();
        var chances = PowerSelection.probabilities(policy, PowerCatalog.get(), false, id -> true);
        assertEquals(Map.of("lightning", .1875, "spirit_arsenal", .5625, "kinetic", .25), chances);
        assertEquals(Map.of("kinetic", 1.0), PowerSelection.probabilities(policy, PowerCatalog.get(), false,
                id -> id.equals("kinetic")));
        assertEquals(Map.of("lightning", .75, "kinetic", .25),
                PowerSelection.probabilities(policy, PowerCatalog.get(), false, id -> !id.equals("spirit_arsenal")));
    }

    @Test void drawsAreStableAcrossCatalogAndSettingsOrder() {
        var policy = weightedPolicy();
        var ids = new ArrayList<>(PowerCatalog.get().families().keySet());
        Collections.reverse(ids);
        var reversedFamilies = new LinkedHashMap<String, PowerCatalog.Family>();
        ids.forEach(id -> reversedFamilies.put(id, PowerCatalog.get().families().get(id)));
        var reordered = new PowerCatalog.Snapshot(reversedFamilies, PowerCatalog.get().abilities());
        var observed = new HashSet<String>();
        for (int i = 0; i < 512; i++) {
            var holder = PowerHolder.player(new UUID(i, ~i));
            var first = PowerSelection.choose(policy, PowerCatalog.get(), holder, 731, RANDOM, id -> true);
            assertEquals(first, PowerSelection.choose(policy, reordered, holder, 731, RANDOM, id -> true));
            observed.add(first.orElseThrow());
        }
        assertEquals(java.util.Set.of("lightning", "spirit_arsenal", "kinetic"), observed);
    }

    @Test void explicitStartsRespectAvailabilityButDoNotDependOnRandomPoolWeights() {
        var policy = weightedPolicy();
        var zero = copy(policy, policy.families(), pools(0, 0, 0, 0, 0), RANDOM);
        assertTrue(PowerSelection.choose(zero, PowerCatalog.get(), PLAYER, 1, RANDOM, id -> true).isEmpty());
        var rarity = new PlayerStart(StartMode.RARITY, Rarity.UNCOMMON, "");
        assertEquals("kinetic", PowerSelection.choose(zero, PowerCatalog.get(), PLAYER, 1, rarity, id -> true).orElseThrow());
        var family = new PlayerStart(StartMode.FAMILY, Rarity.COMMON, "lightning");
        var rules = new LinkedHashMap<>(zero.families());
        rules.put("lightning", new FamilyRule(Availability.SHARED, Rarity.COMMON, 0, 0, false, false, null));
        var direct = copy(zero, rules, zero.playerPools(), family);
        assertEquals(Map.of("lightning", 1.0), PowerSelection.probabilities(direct, PowerCatalog.get(), false, family, id -> true));
        assertEquals("lightning", PowerSelection.choose(direct, PowerCatalog.get(), PLAYER, 1, family, id -> true).orElseThrow());
        assertTrue(PowerSelection.choose(direct, PowerCatalog.get(), PLAYER, 1, family, id -> false).isEmpty());
        rules.put("lightning", new FamilyRule(Availability.DISABLED, Rarity.COMMON, 0, 0, false, false, null));
        assertTrue(PowerSelection.choose(copy(zero, rules, zero.playerPools(), family), PowerCatalog.get(), PLAYER, 1, family, id -> true).isEmpty());
    }

    @Test void restrictedNpcOptInRemainsRequiredAfterRarityOrAvailabilityChanges() {
        var policy = PowerPolicy.defaults();
        var rules = new LinkedHashMap<>(policy.families());
        rules.put("sans", new FamilyRule(Availability.SHARED, Rarity.COMMON, 1, 1, false, false, null));
        assertFalse(PowerSelection.baseEligible(copy(policy, rules, policy.playerPools(), RANDOM), PowerCatalog.get(), "sans", true));
        rules.put("sans", new FamilyRule(Availability.SHARED, Rarity.COMMON, 1, 1, true, false, null));
        assertTrue(PowerSelection.baseEligible(copy(policy, rules, policy.playerPools(), RANDOM), PowerCatalog.get(), "sans", true));
        rules.put("sans", new FamilyRule(Availability.PLAYER_EXCLUSIVE, Rarity.COMMON, 1, 1, true, false, null));
        assertFalse(PowerSelection.baseEligible(copy(policy, rules, policy.playerPools(), RANDOM), PowerCatalog.get(), "sans", true));
        rules.put("lightning", new FamilyRule(Availability.SHARED, Rarity.RESTRICTED, 1, 1, false, false, null));
        assertFalse(PowerSelection.baseEligible(copy(policy, rules, policy.playerPools(), RANDOM), PowerCatalog.get(), "lightning", true));
    }

    private static PowerPolicy weightedPolicy() {
        var base = PowerPolicy.defaults();
        var families = new LinkedHashMap<String, FamilyRule>();
        base.families().forEach((id, value) -> families.put(id,
                new FamilyRule(Availability.DISABLED, Rarity.RESTRICTED, 100000, 100000, true, false, null)));
        families.put("lightning", new FamilyRule(Availability.SHARED, Rarity.COMMON, 1, 1, false, false, null));
        families.put("spirit_arsenal", new FamilyRule(Availability.SHARED, Rarity.COMMON, 3, 3, false, false, null));
        families.put("kinetic", new FamilyRule(Availability.SHARED, Rarity.UNCOMMON, 100000, 100000, false, false, null));
        return copy(base, families, pools(3, 1, 100, 100, 100), RANDOM);
    }

    private static PowerPolicy copy(PowerPolicy base, Map<String, FamilyRule> families,
                                    Map<Rarity, Integer> playerPools, PlayerStart start) {
        return new PowerPolicy(families, playerPools, base.npcPools(), base.npcMastery(), start);
    }
}
