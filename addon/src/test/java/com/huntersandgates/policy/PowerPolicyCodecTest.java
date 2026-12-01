package com.huntersandgates.policy;

import com.google.gson.JsonParser;
import com.huntersandgates.platform.PowerCatalog;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.PowerPolicy.*;
import static org.junit.jupiter.api.Assertions.*;

final class PowerPolicyCodecTest {
    @Test void persistenceRoundTripPreservesIndependentSettingsAndRetiredFamilies() {
        var base = PowerPolicy.defaults();
        var families = new LinkedHashMap<>(base.families());
        families.put("sans", new FamilyRule(Availability.UNIQUE, Rarity.RESTRICTED, 0, 7, true, true,
                new MasteryRule(MasteryMode.RESTRICTED, PowerMastery.INTERMEDIATE)));
        families.put("retired_family", new FamilyRule(Availability.DISABLED, Rarity.RARE, 5, 0, false, false, null));
        var value = new PowerPolicy(families, pools(0, 0, 0, 0, 0), pools(5, 4, 3, 2, 1),
                new MasteryRule(MasteryMode.UNRESTRICTED, PowerMastery.MASTER),
                new PlayerStart(StartMode.FAMILY, Rarity.COMMON, "sans"));
        assertEquals(value, PowerPolicyCodec.read(PowerPolicyCodec.write(value)));
        assertEquals(value, value.withCatalogDefaults(PowerCatalog.get()));
        assertEquals(PowerMastery.INTERMEDIATE, value.npcMasteryFor("sans").effective(PowerMastery.TRANSCENDENT, 100));
        assertEquals(PowerMastery.ADVANCED, value.npcMasteryFor("lightning").effective(PowerMastery.ADVANCED, 1));
    }

    @Test void catalogGrowthAddsDefaultsWithoutReplacingPriorRules() {
        var base = PowerPolicy.defaults();
        var custom = new FamilyRule(Availability.DISABLED, Rarity.EPIC, 9, 3, false, false, null);
        var old = new PowerPolicy(Map.of("sans", custom, "retired_family", custom), base.playerPools(),
                base.npcPools(), base.npcMastery(), base.playerStart());
        var updated = old.withCatalogDefaults(PowerCatalog.get());
        assertEquals(75, updated.families().size());
        assertEquals(custom, updated.family("sans"));
        assertEquals(custom, updated.family("retired_family"));
        assertEquals(base.family("lightning"), updated.family("lightning"));
    }

    @Test void corruptNumericBooleanAndFutureSchemaFieldsAreRejected() {
        String valid = PowerPolicyCodec.write(PowerPolicy.defaults());
        for (String invalid : new String[]{"-1", "0.5", "100001", "1e100", "\"1\"",
                "100000.000000000000000001", "1.000000000000000000000001", "1e-9999"}) {
            var root = JsonParser.parseString(valid).getAsJsonObject();
            root.getAsJsonObject("families").getAsJsonObject("sans")
                    .add("player_weight", JsonParser.parseString(invalid));
            assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(root.toString()), invalid);
        }
        var flags = JsonParser.parseString(valid).getAsJsonObject();
        flags.getAsJsonObject("families").getAsJsonObject("sans").addProperty("npc_opt_in", "true");
        assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(flags.toString()));
        var future = JsonParser.parseString(valid).getAsJsonObject();
        future.addProperty("schema", 2);
        assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(future.toString()));
        future.add("schema", JsonParser.parseString("1.000000000000000000000001"));
        assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(future.toString()),
                "A fractional future schema must not round down to the current schema");
    }

    @Test void duplicateRootFamilyAndNestedNamesAreRejectedBeforeTreeNormalization() {
        String valid = PowerPolicyCodec.write(PowerPolicy.defaults());
        String sans = JsonParser.parseString(valid).getAsJsonObject().getAsJsonObject("families").get("sans").toString();
        String escapedSchema = "\\" + "u0073chema";
        for (String invalid : new String[]{
                valid.replace("\"schema\":1", "\"schema\":2,\"schema\":1"),
                valid.replace("\"schema\":1", "\"schema\":1,\"" + escapedSchema + "\":1"),
                valid.replace("\"families\":{", "\"families\":{\"sans\":" + sans + ","),
                valid.replace("\"npc_opt_in\":false", "\"npc_opt_in\":true,\"npc_opt_in\":false")}) {
            assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(invalid));
        }
    }

    @Test void strictJsonValidationBoundsDepthTokenCountAndNumericLiterals() {
        String valid = PowerPolicyCodec.write(PowerPolicy.defaults());
        String prefix = valid.substring(0, valid.length() - 1) + ",\"unused\":";
        for (String invalid : new String[]{
                valid.replace("\"schema\"", "schema"),
                valid.replace("\"schema\"", "'schema'"),
                "// comment\n" + valid,
                valid + "{}",
                prefix + "[".repeat(32) + "0" + "]".repeat(32) + "}",
                prefix + "[0" + ",0".repeat(10000) + "]}",
                prefix + "1".repeat(200) + "}"}) {
            assertThrows(IllegalArgumentException.class, () -> PowerPolicyCodec.read(invalid));
        }
    }

    @Test void mathematicallyExactIntegerNotationRemainsValid() {
        String valid = PowerPolicyCodec.write(PowerPolicy.defaults());
        for (var example : Map.of("1e2", 100, "100000.0000", 100000, "0e-9999", 0).entrySet()) {
            var root = JsonParser.parseString(valid).getAsJsonObject();
            root.getAsJsonObject("families").getAsJsonObject("sans")
                    .add("player_weight", JsonParser.parseString(example.getKey()));
            assertEquals(example.getValue(), PowerPolicyCodec.read(root.toString()).family("sans").playerWeight());
        }
    }

    @Test void settingsCannotGrantRestrictedTranscendenceOrImpossibleReservations() {
        assertThrows(IllegalArgumentException.class, () -> new MasteryRule(MasteryMode.RESTRICTED, PowerMastery.TRANSCENDENT));
        assertThrows(IllegalArgumentException.class, () -> new FamilyRule(Availability.SHARED, Rarity.COMMON, 1, 1, true, true, null));
        assertThrows(IllegalArgumentException.class, () -> new PlayerStart(StartMode.FAMILY, Rarity.COMMON, ""));
        assertThrows(IllegalArgumentException.class, () -> new PlayerStart(StartMode.FAMILY, Rarity.COMMON, "../sans"));
        assertThrows(UnsupportedOperationException.class, () -> PowerPolicy.defaults().families().clear());
    }
}
