package com.huntersandgates.society.civic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.society.civic.GateRightsState.Authority;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.GateRightsState.Grant;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.huntersandgates.society.civic.GateRightsState.Ownership;
import com.huntersandgates.society.civic.GateRightsState.Restriction;
import com.huntersandgates.society.civic.GateRightsState.Rule;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GateRightsStateTest {
    private static final UUID GATE = new UUID(420, 1), VISITOR = new UUID(420, 2), MASTER = new UUID(420, 3);
    private static final UUID GUILD = new UUID(420, 4), OFFICIAL = new UUID(420, 5);
    private static final GateKey KEY = new GateKey(GATE, "minecraft:overworld");
    private static final Ownership OWNER = new Ownership(GUILD, MASTER, 48_000);

    @Test void defaultsAddNoRestrictionOrPermissionAndQueriesNeverConsumeOrCleanRecords() {
        var civic = new CivicState(); var state = civic.gateRights(); String original = civic.toJson();
        assertNull(state.rule(KEY)); assertTrue(state.rules().isEmpty()); assertTrue(state.grants().isEmpty());
        assertFalse(state.hasGuildGrant(KEY, VISITOR, null, OWNER, 0));
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, null, null, 0));
        assertEquals(0, state.changes()); assertEquals(original, civic.toJson());
        Grant grant = guild(KEY, VISITOR, Mode.SOLO, 1, 4);
        assertTrue(state.grant(grant, 1)); long changes = civic.changes(); String saved = civic.toJson();
        for (int i = 0; i < 5; i++) {
            assertTrue(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, 2));
            assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.PARTY, OWNER, 2));
            assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, 4));
        }
        assertEquals(changes, civic.changes()); assertEquals(saved, civic.toJson());
        assertEquals(List.of(grant), state.grants(), "Expired queries preserve the actual stored permission until an authorized mutation");
        assertThrows(UnsupportedOperationException.class, () -> state.grants().clear());
    }

    @Test void guildPermissionsBindGateDimensionRecipientModeOwnerAndExactWorldTime() {
        var state = new GateRightsState(); assertTrue(state.grant(guild(KEY, VISITOR, Mode.SOLO, 5, 8), 5));
        assertTrue(state.hasGuildGrant(KEY, VISITOR, null, OWNER, 5));
        assertTrue(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, 7));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.PARTY, OWNER, 7));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.BOTH, OWNER, 7));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, 4));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, 8));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, null, OWNER, -1));
        assertFalse(state.hasGuildGrant(new GateKey(GATE, "minecraft:the_nether"), VISITOR, Mode.SOLO, OWNER, 5));
        assertFalse(state.hasGuildGrant(new GateKey(new UUID(420, 8), KEY.dimension()), VISITOR, Mode.SOLO, OWNER, 5));
        assertFalse(state.hasGuildGrant(KEY, OFFICIAL, Mode.SOLO, OWNER, 5));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, new Ownership(GUILD, MASTER, OWNER.claimedAtTick() + 1), 5));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, new Ownership(GUILD, OFFICIAL, OWNER.claimedAtTick()), 5));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, new Ownership(OFFICIAL, MASTER, OWNER.claimedAtTick()), 5));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, null, 5));
    }

    @Test void regrantReplacesOnlyItsAuthorityAndCannotBackdateOverANewerGrant() {
        var state = new GateRightsState(); Rule rule = state.configure(KEY, 3, Restriction.ASSOCIATION, 1);
        Grant civic = authority(rule, VISITOR, Mode.PARTY, 2, 12);
        Grant first = guild(KEY, VISITOR, Mode.SOLO, 2, 12);
        assertTrue(state.grant(civic, 2)); assertTrue(state.grant(first, 2));
        assertFalse(state.grant(first, 2));
        Grant both = guild(KEY, VISITOR, Mode.BOTH, 3, 13);
        assertTrue(state.grant(both, 3)); assertEquals(2, state.grants().size());
        for (Mode mode : Mode.values()) assertTrue(state.hasGuildGrant(KEY, VISITOR, mode, OWNER, 3));
        assertFalse(state.grant(first, 3));
        assertTrue(state.hasGuildGrant(KEY, VISITOR, Mode.PARTY, OWNER, 3));
        assertTrue(state.revoke(KEY, VISITOR, Authority.GUILD)); assertFalse(state.revoke(KEY, VISITOR, Authority.GUILD));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, null, OWNER, 3));
        assertTrue(state.hasAuthorityGrant(KEY, VISITOR, Mode.PARTY, rule, 3));
        assertEquals(List.of(civic), state.grants());
    }

    @Test void civicRuleChangesRotateMandatesAndRemoveOnlyObsoleteCivicGrants() {
        var state = new GateRightsState(); Rule original = state.configure(KEY, 3, Restriction.ASSOCIATION, 5);
        assertTrue(state.grant(authority(original, VISITOR, Mode.BOTH, 5, 20), 5));
        assertTrue(state.grant(guild(KEY, VISITOR, Mode.SOLO, 5, 20), 5));
        long before = state.changes();
        assertEquals(original, state.configure(KEY, 3, Restriction.ASSOCIATION, 6));
        assertEquals(before, state.changes());
        assertTrue(state.hasAuthorityGrant(KEY, VISITOR, Mode.SOLO, original, 6));
        Rule changed = state.configure(KEY, 3, Restriction.GOVERNMENT, 6);
        assertNotEquals(original.mandate(), changed.mandate());
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, null, original, 6));
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, null, changed, 6));
        assertEquals(1, state.grants().size());
        assertTrue(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, 6));
        assertTrue(state.grant(authority(changed, VISITOR, Mode.PARTY, 6, 20), 6));
        Rule moved = state.configure(KEY, 4, Restriction.GOVERNMENT, 7);
        assertNotEquals(changed.mandate(), moved.mandate());
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, Mode.PARTY, changed, 7));
        assertTrue(state.grant(authority(moved, VISITOR, Mode.PARTY, 7, 20), 7));
        assertTrue(state.makePublic(KEY)); assertFalse(state.makePublic(KEY)); assertNull(state.rule(KEY));
        assertEquals(1, state.grants().size()); assertTrue(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, 7));
        Rule restoredRestriction = state.configure(KEY, 4, Restriction.GOVERNMENT, 8);
        assertNotEquals(moved.mandate(), restoredRestriction.mandate());
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, null, restoredRestriction, 8));
        assertThrows(IllegalArgumentException.class, () -> state.configure(KEY, 3, Restriction.ASSOCIATION, 7));
    }

    @Test void mandateAndOwnerFieldsCannotForgeCivicOrGuildAuthority() {
        var state = new GateRightsState(); Rule rule = state.configure(KEY, 3, Restriction.ASSOCIATION, 5);
        assertTrue(state.grant(authority(rule, VISITOR, Mode.SOLO, 5, 15), 5));
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, Mode.PARTY, rule, 5));
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, null, new Rule(KEY, 3, Restriction.ASSOCIATION, UUID.randomUUID(), 5), 5));
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, null, new Rule(KEY, 4, Restriction.ASSOCIATION, rule.mandate(), 5), 5));
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, null, new Rule(KEY, 3, Restriction.GOVERNMENT, rule.mandate(), 5), 5));
        assertFalse(state.hasAuthorityGrant(KEY, VISITOR, null, rule, 4));
        for (Grant wrong : List.of(
                new Grant(KEY, VISITOR, Mode.SOLO, Authority.GOVERNMENT, OFFICIAL, null, 3, rule.mandate(), 5, 15),
                new Grant(KEY, VISITOR, Mode.SOLO, Authority.ASSOCIATION, OFFICIAL, null, 4, rule.mandate(), 5, 15),
                new Grant(KEY, VISITOR, Mode.SOLO, Authority.ASSOCIATION, OFFICIAL, null, 3, UUID.randomUUID(), 5, 15),
                new Grant(KEY, VISITOR, Mode.SOLO, Authority.ASSOCIATION, OFFICIAL, null, 3, rule.mandate(), 4, 15))) {
            assertThrows(IllegalArgumentException.class, () -> state.grant(wrong, 5));
        }
        assertThrows(IllegalArgumentException.class, () -> new Grant(KEY, VISITOR, Mode.SOLO, Authority.GUILD, OFFICIAL, OWNER, -1, null, 5, 15));
        assertThrows(IllegalArgumentException.class, () -> new Grant(KEY, VISITOR, Mode.SOLO, Authority.GUILD, MASTER, OWNER, 3, null, 5, 15));
        assertThrows(IllegalArgumentException.class, () -> new Grant(KEY, VISITOR, Mode.SOLO, Authority.GUILD, MASTER, OWNER, -1, rule.mandate(), 5, 15));
        assertThrows(IllegalArgumentException.class, () -> new Grant(KEY, VISITOR, Mode.SOLO, Authority.ASSOCIATION, OFFICIAL, OWNER, 3, rule.mandate(), 5, 15));
        assertThrows(IllegalArgumentException.class, () -> new Grant(KEY, VISITOR, Mode.SOLO, Authority.ASSOCIATION, OFFICIAL, null, 3, null, 5, 15));
    }

    @Test void nativeOwnerTransitionInvalidationPreventsTransferBackReuse() {
        var state = new GateRightsState(); Rule rule = state.configure(KEY, 3, Restriction.GOVERNMENT, 0);
        assertTrue(state.grant(guild(KEY, VISITOR, Mode.BOTH, 0, 30), 0));
        assertTrue(state.grant(guild(KEY, OFFICIAL, Mode.BOTH, 0, 30), 0));
        assertTrue(state.grant(authority(rule, VISITOR, Mode.BOTH, 0, 30), 0));
        assertTrue(state.invalidateGuild(KEY)); assertFalse(state.invalidateGuild(KEY));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, null, OWNER, 1));
        assertFalse(state.hasGuildGrant(KEY, OFFICIAL, null, OWNER, 1));
        assertTrue(state.hasAuthorityGrant(KEY, VISITOR, null, rule, 1));
        assertEquals(1, state.grants().size());
    }

    @Test void dimensionsAndTimeBoundsAreStrictAndDoNotOverflow() {
        for (String dimension : new String[]{"", "overworld", "Minecraft:overworld", "minecraft:", ":overworld", "minecraft:a b", "minecraft:a\nb", "a:" + "b".repeat(159)})
            assertThrows(IllegalArgumentException.class, () -> new GateKey(GATE, dimension));
        assertEquals("custom:places/one", new GateKey(GATE, "custom:places/one").dimension());
        assertThrows(IllegalArgumentException.class, () -> new Ownership(GUILD, MASTER, -1));
        for (long[] times : List.of(new long[]{-1, 2}, new long[]{2, 2}, new long[]{2, 1}, new long[]{0, 31}, new long[]{0, Long.MAX_VALUE}))
            assertThrows(IllegalArgumentException.class, () -> guild(KEY, VISITOR, Mode.SOLO, times[0], times[1]));
        var state = new GateRightsState();
        assertFalse(state.grant(guild(KEY, VISITOR, Mode.SOLO, 4, 8), 3));
        assertFalse(state.grant(guild(KEY, VISITOR, Mode.SOLO, 4, 8), 8));
        assertThrows(IllegalArgumentException.class, () -> state.grant(guild(KEY, VISITOR, Mode.SOLO, 4, 8), -1));
        assertTrue(state.grants().isEmpty()); assertEquals(0, state.changes());
        assertTrue(state.grant(guild(KEY, VISITOR, Mode.BOTH, Long.MAX_VALUE - 30, Long.MAX_VALUE), Long.MAX_VALUE - 1));
        assertTrue(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, Long.MAX_VALUE - 1));
        assertFalse(state.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, Long.MAX_VALUE));
    }

    @Test void fullGrantBookRetainsLiveRightsAllowsReplacementAndReclaimsOnlyExpiredEntries() {
        var state = new GateRightsState();
        for (int i = 0; i < GateRightsState.MAX_GRANTS; i++)
            assertTrue(state.grant(guild(KEY, new UUID(421, i), Mode.SOLO, 1, i < 10 ? 2 : 31), 1));
        long before = state.changes();
        assertFalse(state.grant(guild(KEY, VISITOR, Mode.SOLO, 1, 31), 1)); assertEquals(before, state.changes());
        UUID retained = new UUID(421, 10);
        assertTrue(state.grant(guild(KEY, retained, Mode.BOTH, 1, 31), 1));
        assertEquals(GateRightsState.MAX_GRANTS, state.grants().size());
        assertTrue(state.grant(guild(KEY, VISITOR, Mode.SOLO, 2, 32), 2));
        assertEquals(GateRightsState.MAX_GRANTS - 9, state.grants().size());
        assertFalse(state.hasGuildGrant(KEY, new UUID(421, 0), null, OWNER, 2));
        assertTrue(state.hasGuildGrant(KEY, retained, Mode.PARTY, OWNER, 2));
        assertTrue(state.hasGuildGrant(KEY, new UUID(421, GateRightsState.MAX_GRANTS - 1), null, OWNER, 2));
    }

    @Test void fullRuleBookRejectsNewRestrictionsWithoutEvictingExistingAuthority() {
        var state = new GateRightsState();
        for (int i = 0; i < GateRightsState.MAX_RULES; i++)
            state.configure(new GateKey(new UUID(422, i), KEY.dimension()), i % 32, Restriction.ASSOCIATION, 0);
        GateKey retained = new GateKey(new UUID(422, 0), KEY.dimension()); Rule rule = state.rule(retained);
        long before = state.changes();
        assertThrows(IllegalStateException.class, () -> state.configure(KEY, 0, Restriction.ASSOCIATION, 1));
        assertEquals(before, state.changes()); assertEquals(rule, state.configure(retained, 0, Restriction.ASSOCIATION, 1));
        assertNotEquals(rule.mandate(), state.configure(retained, 0, Restriction.GOVERNMENT, 1).mandate());
        assertEquals(GateRightsState.MAX_RULES, state.rules().size());
        assertTrue(state.makePublic(retained)); assertNotNull(state.configure(KEY, 0, Restriction.ASSOCIATION, 1));
    }

    @Test void civicCheckpointPreservesBothGrantAuthoritiesWithoutInventingNativeOwnersOrRegisteredPeople() {
        var civic = new CivicState(); var state = civic.gateRights(); Rule rule = state.configure(KEY, 3, Restriction.ASSOCIATION, 4);
        assertTrue(state.grant(authority(rule, VISITOR, Mode.PARTY, 4, 12), 4));
        assertTrue(state.grant(guild(KEY, VISITOR, Mode.SOLO, 4, 12), 4));
        assertTrue(civic.changes() > 0); String json = civic.toJson();
        assertTrue(civic.registrations().isEmpty(), "Native identities need no fabricated Association record to hold supplemental rights");
        CivicState restored = CivicState.fromJson(json); var rights = restored.gateRights();
        assertEquals(json, restored.toJson()); assertEquals(0, rights.changes());
        assertTrue(rights.hasAuthorityGrant(KEY, VISITOR, Mode.PARTY, rights.rule(KEY), 5));
        assertTrue(rights.hasGuildGrant(KEY, VISITOR, Mode.SOLO, OWNER, 5));
        assertFalse(rights.hasAuthorityGrant(KEY, VISITOR, Mode.SOLO, rights.rule(KEY), 5));
        assertTrue(restored.registrations().isEmpty());
        assertFalse(json.contains("marketGold")); assertFalse(json.contains("potential"));
    }

    @Test void legacyCivicShapeMigratesOnlyToEmptyRightsWithoutChangingExistingRecords() {
        var civic = new CivicState();
        civic.observe(VISITOR, true, "Existing independent", 3, "C", CivicState.LicenseStatus.ACTIVE, 5);
        JsonObject old = object(civic.toJson()); old.remove("gateRights"); old.remove("nationalAwards"); old.addProperty("schema", 1);
        String serialized = old.toString(); CivicState restored = CivicState.fromJson(serialized);
        assertTrue(restored.gateRights().rules().isEmpty()); assertTrue(restored.gateRights().grants().isEmpty());
        JsonObject migrated = object(restored.toJson()); assertEquals(3, migrated.get("schema").getAsInt());
        migrated.remove("gateRights"); migrated.remove("nationalAwards"); migrated.addProperty("schema", 1); assertEquals(old, migrated);
        JsonObject smuggled = old.deepCopy(); smuggled.add("gateRights", object(civic.toJson()).get("gateRights"));
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(smuggled.toString()));
        JsonObject brokenOld = old.deepCopy(); brokenOld.remove("competitions");
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(brokenOld.toString()));
        JsonObject future = object(civic.toJson()); future.addProperty("schema", 4);
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(future.toString()));
        JsonObject incompleteNew = object(civic.toJson()); incompleteNew.remove("gateRights");
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(incompleteNew.toString()));
    }

    @Test void civicCodecRejectsDuplicateOrMismatchedGrantRuleReferences() {
        var civic = populatedRights(); String original = civic.toJson();
        List<Consumer<JsonObject>> corruptions = List.of(
                root -> rights(root).getAsJsonArray("rules").add(rights(root).getAsJsonArray("rules").get(0).deepCopy()),
                root -> rights(root).getAsJsonArray("grants").add(rights(root).getAsJsonArray("grants").get(0).deepCopy()),
                root -> rights(root).getAsJsonArray("rules").remove(0),
                root -> grantObject(root, 0).addProperty("country", 4),
                root -> grantObject(root, 0).addProperty("mandate", UUID.randomUUID().toString()),
                root -> grantObject(root, 0).addProperty("authority", "GOVERNMENT"),
                root -> grantObject(root, 0).addProperty("issuedCycle", 3),
                root -> {
                    JsonObject duplicateMandate = rights(root).getAsJsonArray("rules").get(0).deepCopy().getAsJsonObject();
                    duplicateMandate.getAsJsonObject("key").addProperty("gateId", UUID.randomUUID().toString());
                    rights(root).getAsJsonArray("rules").add(duplicateMandate);
                });
        for (Consumer<JsonObject> corrupt : corruptions) {
            JsonObject root = object(original); corrupt.accept(root);
            assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(root.toString()));
        }
        assertEquals(original, civic.toJson());
    }

    @Test void civicCodecRejectsMalformedRightsWithoutCoercingAuthorityModeIdentityOrTime() {
        String original = populatedRights().toJson();
        List<Consumer<JsonObject>> corruptions = List.of(
                root -> rights(root).addProperty("invented", true),
                root -> grantObject(root, 0).remove("ownership"),
                root -> grantObject(root, 0).addProperty("mode", "UNIVERSAL"),
                root -> grantObject(root, 0).addProperty("mode", true),
                root -> grantObject(root, 0).addProperty("authority", "GUILD"),
                root -> grantObject(root, 0).addProperty("expiresCycle", 40),
                root -> grantObject(root, 0).addProperty("expiresCycle", "12"),
                root -> grantObject(root, 0).addProperty("expiresCycle", 12.5),
                root -> grantObject(root, 0).addProperty("recipient", "0-0-0-0-1"),
                root -> grantObject(root, 0).getAsJsonObject("key").addProperty("dimension", "minecraft:Overworld"),
                root -> grantObject(root, 1).getAsJsonObject("ownership").addProperty("claimedAtTick", -1),
                root -> grantObject(root, 1).addProperty("issuerUUID", OFFICIAL.toString()));
        for (Consumer<JsonObject> corrupt : corruptions) {
            JsonObject root = object(original); corrupt.accept(root);
            assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(root.toString()));
        }
        assertThrows(IllegalArgumentException.class, () -> CivicState.fromJson(original.replace("\"gateRights\":", "\"gateRights\":{},\"gateRights\":")));
    }

    @Test void recordWidthsAndAllRightsCapsFitTheSharedStrictCheckpointBudget() {
        String dimension = "a:" + "b".repeat(GateRightsState.MAX_DIMENSION_LENGTH - 2);
        GateKey key = new GateKey(GATE, dimension);
        Ownership owner = new Ownership(GUILD, MASTER, Long.MAX_VALUE);
        Rule rule = new Rule(key, 31, Restriction.ASSOCIATION, OFFICIAL, Long.MAX_VALUE - 30);
        Grant guild = new Grant(key, VISITOR, Mode.PARTY, Authority.GUILD, MASTER, owner, -1, null, Long.MAX_VALUE - 30, Long.MAX_VALUE);
        Grant authority = authority(rule, VISITOR, Mode.PARTY, Long.MAX_VALUE - 30, Long.MAX_VALUE);
        assertTrue(encodedSize(rule) <= GateRightsState.RULE_RECORD_BYTES);
        assertTrue(encodedSize(guild) <= GateRightsState.GRANT_RECORD_BYTES);
        assertTrue(encodedSize(authority) <= GateRightsState.GRANT_RECORD_BYTES);
        assertEquals(9_437_312L, GateRightsState.maximumValidJsonBytes());
        // Schema 4 adds permanent Authority disclosure receipts. Verify their
        // maximum encoded width, the full cap and the combined checkpoint bound.
        var disclosure = new CivicState.AuthorityDisclosure(
                new UUID(-1L, -1L), new UUID(-1L, -2L), Long.MAX_VALUE);
        assertTrue(encodedSize(disclosure) <= 144L);
        assertEquals(4_096, CivicState.MAX_AUTHORITY_DISCLOSURES);
        assertEquals(51_100_352L, CivicState.maximumValidJsonBytes());
        assertEquals(50_510_528L + 4_096L * 144L, CivicState.maximumValidJsonBytes());
        assertTrue(CivicState.maximumValidJsonBytes() < CivicState.MAX_BYTES);
        var civic = new CivicState(); civic.gateRights().configure(key, 31, Restriction.ASSOCIATION, Long.MAX_VALUE - 30);
        assertTrue(civic.gateRights().grant(guild, Long.MAX_VALUE - 1));
        assertEquals(civic.toJson(), CivicState.fromJson(civic.toJson()).toJson());
    }

    private static Grant guild(GateKey key, UUID visitor, Mode mode, long issued, long expires) {
        return new Grant(key, visitor, mode, Authority.GUILD, MASTER, OWNER, -1, null, issued, expires);
    }
    private static Grant authority(Rule rule, UUID visitor, Mode mode, long issued, long expires) {
        return new Grant(rule.key(), visitor, mode, Authority.valueOf(rule.restriction().name()), OFFICIAL,
                null, rule.country(), rule.mandate(), issued, expires);
    }
    private static CivicState populatedRights() {
        var civic = new CivicState(); Rule rule = civic.gateRights().configure(KEY, 3, Restriction.ASSOCIATION, 4);
        civic.gateRights().grant(authority(rule, VISITOR, Mode.PARTY, 4, 12), 4);
        civic.gateRights().grant(guild(KEY, VISITOR, Mode.SOLO, 4, 12), 4);
        return civic;
    }
    private static JsonObject object(String json) { return JsonParser.parseString(json).getAsJsonObject(); }
    private static JsonObject rights(JsonObject root) { return root.getAsJsonObject("gateRights"); }
    private static JsonObject grantObject(JsonObject root, int index) { return rights(root).getAsJsonArray("grants").get(index).getAsJsonObject(); }
    private static int encodedSize(Object value) { return CivicState.JSON.toJson(value).getBytes(StandardCharsets.UTF_8).length + 1; }
}
