package com.huntersandgates.society;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NativeDivineEvolutionStateTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Codec and quarantine tests, not a substitute for original producer-to-save native acceptance. */
final class NativeDivineEvolutionCodecTest {
    @Test void originalGlobalRevisionGapsRoundTripWithoutNormalizingTheNativeReceipts() throws Exception {
        var receipt = revisions(qualified().qualification(), 7, new long[]{7, 10, 14, 25}, new long[]{101, 102, 103, 104});
        var state = new NativeDivineEvolutionState(HUNTER, SEED, authority(), receipt, null);
        var original = NativeDivineEvolutionCodec.write(state); var restored = NativeDivineEvolutionCodec.read(original);
        assertEquals(state, restored); assertEquals(1, original.getInt("schema")); assertEquals(1, original.getInt("route_version"));
        assertArrayEquals(binary(original), binary(NativeDivineEvolutionCodec.write(restored)));
        assertEquals(25, restored.qualification().support().cast().policyRevision());
    }

    @Test void backwardsPaymentRevisionsAreQuarantinedWithoutDroppingTheirOriginalFields() {
        malformed(tag -> at(tag, "qualification/damage/1/cast").putLong("policy_revision", 6));
        malformed(tag -> at(tag, "qualification/damage/0/cast").putLong("policy_revision", 8));
        malformed(tag -> at(tag, "ascension/admission").putLong("power_policy_revision", 6));
    }

    @Test void bothTerminalFormsRetainEveryNativeIdentityAndTypedValue() throws Exception {
        for (var state : List.of(qualified(), ascended())) {
            var encoded = NativeDivineEvolutionCodec.write(state); var restored = NativeDivineEvolutionCodec.read(encoded);
            assertEquals(state, restored); assertEquals(encoded, NativeDivineEvolutionCodec.write(restored));
            assertArrayEquals(binary(encoded), binary(NativeDivineEvolutionCodec.write(restored)));
            var slot = NativeDivineEvolutionCodec.decode(HUNTER, encoded);
            assertTrue(slot.present()); assertFalse(slot.quarantined()); assertEquals(state, slot.state());
        }
    }

    @Test void absenceStaysAbsentAndDoesNotEnrollOrInventAnyTerminal() {
        var slot = NativeDivineEvolutionCodec.decode(HUNTER, null);
        assertFalse(slot.present()); assertFalse(slot.quarantined()); assertNull(slot.state()); assertNull(slot.encoded());
    }

    @Test void allUnknownNestedFieldsAreRejectedWithoutDroppingTheirData() {
        for (var path : paths()) malformed(tag -> at(tag, path).putLong("unknown_future_owner_field", 17));
        malformed(tag -> tag.putInt("schema", 2));
        malformed(tag -> tag.putInt("route_version", 2));
        malformed(tag -> tag.putString("family", "shadow_monarch"));
        malformed(tag -> tag.put("active_attempt", new CompoundTag()));
    }

    @Test void everyRequiredNestedFieldIsRequiredWithoutDefaultZeroOrEmptyFallbacks() {
        for (var path : paths()) {
            var original = at(NativeDivineEvolutionCodec.write(ascended()), path);
            for (var key : Set.copyOf(original.getAllKeys())) {
                if (path.isEmpty() && key.equals("ascension")) continue;
                malformed(tag -> at(tag, path).remove(key));
            }
        }
    }

    @Test void exactNbtTypesPreventNumericCoercionAndEmptyCompoundSubstitution() {
        malformed(tag -> tag.putLong("schema", 1));
        malformed(tag -> tag.putInt("world_seed", (int) SEED));
        malformed(tag -> tag.putString("authority", "unchanged"));
        malformed(tag -> at(tag, "authority").putInt("complete_certified_at", 40));
        malformed(tag -> at(tag, "qualification/admission").putInt("admitted_at", 100));
        malformed(tag -> at(tag, "qualification/damage/0/cast").putLong("paid_fatigue", 7));
        malformed(tag -> at(tag, "qualification/damage/0").putFloat("health_before", 99));
        malformed(tag -> at(tag, "qualification/damage/0").putInt("altar_window_ticks", 40));
        malformed(tag -> at(tag, "qualification/support").putFloat("contributed", 2));
        malformed(tag -> at(tag, "ascension").put("support", new ListTag()));
    }

    @Test void originalLongAltarWindowIsRetainedWithoutNarrowingItsNativeClock() {
        var encoded = NativeDivineEvolutionCodec.write(qualified());
        long remaining = (long) Integer.MAX_VALUE + 123;
        at(encoded, "qualification/damage/0").putLong("altar_window_ticks", remaining);
        var restored = NativeDivineEvolutionCodec.read(encoded);
        assertEquals(remaining, restored.qualification().damage().getFirst().altarWindowTicks());
        assertEquals(encoded, NativeDivineEvolutionCodec.write(restored));
    }

    @Test void originalTemplateMustMatchItsExactDungeonRoomAndBossInsteadOfASharedCarrier() {
        malformed(tag -> at(tag, "qualification/admission").putString("dungeon", "slrdungeons:the_rulers_vigil"));
        malformed(tag -> at(tag, "qualification/admission").putString("room", "slrdungeons:the_rulers_vigil_lair"));
        malformed(tag -> at(tag, "qualification/admission").putString("boss_type", "slrdungeons:ashkariel_last_of_the_rulers"));
        malformed(tag -> at(tag, "qualification/admission").putString("template", "GOD"));
        malformed(tag -> at(tag, "qualification/admission").putString("dimension", "dungeon_dimension_s"));
        malformed(tag -> at(tag, "qualification/admission").putString("dimension", "minecraft:overworld"));
        malformed(tag -> at(tag, "ascension/admission").putString("dimension", "sololeveling:dungeon_dimension_a"));
    }

    @Test void aWholeValidRecordCopiedToAnotherOriginalHunterIsQuarantined() throws Exception {
        var encoded = NativeDivineEvolutionCodec.write(ascended());
        var slot = NativeDivineEvolutionCodec.decode(id(999), encoded);
        assertTrue(slot.present()); assertTrue(slot.quarantined()); assertNull(slot.state());
        assertArrayEquals(binary(encoded), binary(slot.encoded()));
        malformed(tag -> tag.putString("hunter", id(999).toString()));
        malformed(tag -> at(tag, "ascension/admission").putString("hunter", id(999).toString()));
    }

    @Test void shortenedUppercaseZeroAndOversizedIdentifiersAreNotNormalized() {
        malformed(tag -> tag.putString("hunter", "1-1-1-1-1"));
        malformed(tag -> tag.putString("hunter", "ABCDEFAB-1234-5678-90AB-ABCDEFABCDEF"));
        malformed(tag -> at(tag, "qualification/damage/0/cast").putString("identity", "00000000-0000-0000-0000-000000000000"));
        malformed(tag -> at(tag, "qualification/admission").putString("marker", "x".repeat(161)));
        malformed(tag -> at(tag, "qualification/admission").putString("catalogue_fingerprint", "A".repeat(64)));
    }

    @Test void listShapeAndCardinalityAreCheckedBeforeAnyOutcomeIsExposed() {
        malformed(tag -> at(tag, "qualification").put("damage", new ListTag()));
        malformed(tag -> {
            var list = at(tag, "qualification").getList("damage", Tag.TAG_COMPOUND); list.remove(0);
        });
        malformed(tag -> {
            var list = at(tag, "qualification").getList("damage", Tag.TAG_COMPOUND); list.add(list.getCompound(0).copy());
        });
        malformed(tag -> {
            var wrong = new ListTag(); for (int i = 0; i < 3; i++) wrong.add(StringTag.valueOf("cast"));
            at(tag, "qualification").put("damage", wrong);
        });
    }

    @Test void replayedCastBodySessionAndPaidContextAreRejectedAcrossTheSavedGraph() {
        malformed(tag -> at(tag, "qualification/damage/1/cast").putString("identity", at(tag, "qualification/damage/0/cast").getString("identity")));
        malformed(tag -> at(tag, "qualification/damage/0/cast").putString("body", id(999).toString()));
        malformed(tag -> at(tag, "qualification/damage/0/cast").putString("session", id(999).toString()));
        malformed(tag -> at(tag, "qualification/damage/0/cast").putLong("policy_revision", 8));
        malformed(tag -> at(tag, "qualification/damage/0/cast").putLong("paid_at", 99));
        malformed(tag -> at(tag, "qualification/damage/0/cast").putString("catalogue_fingerprint", "b".repeat(64)));
        malformed(tag -> at(tag, "ascension/damage/0/cast").putString("identity", at(tag, "qualification/damage/0/cast").getString("identity")));
    }

    @Test void zeroOrNonfiniteOutcomesAndEvidenceAfterNativeDeathAreUnusable() {
        malformed(tag -> at(tag, "qualification/damage/0").putDouble("health_after", 99));
        malformed(tag -> at(tag, "qualification/damage/0").putDouble("health_before", Double.POSITIVE_INFINITY));
        malformed(tag -> at(tag, "qualification/support").putDouble("contributed", 0));
        malformed(tag -> at(tag, "qualification/support").putDouble("available", Double.NaN));
        malformed(tag -> at(tag, "qualification/support").putDouble("contributed", 4));
        malformed(tag -> at(tag, "qualification/support").putString("recipient", id(999).toString()));
        malformed(tag -> at(tag, "qualification/support").putLong("tick", 121));
        malformed(tag -> at(tag, "qualification/damage/2").putLong("tick", 121));
        malformed(tag -> at(tag, "qualification").putLong("drops_tick", 121));
    }

    @Test void futureAndMalformedRawRecordsSurviveExactlyWithoutChangingGrowthOrPlayerFields() throws Exception {
        var future = NativeDivineEvolutionCodec.write(ascended()); future.putInt("schema", 91);
        future.putByteArray("opaque_bytes", new byte[]{0, 1, -128, 127}); future.putIntArray("opaque_ints", new int[]{1, -3, Integer.MAX_VALUE});
        future.putLongArray("opaque_longs", new long[]{Long.MIN_VALUE, Long.MAX_VALUE});
        var profile = new CompoundTag(); profile.put(NativeDivineEvolutionCodec.KEY, future);
        profile.putString("huntersgates_growth", "a separate pre-existing quarantine");
        var player = new CompoundTag(); player.putInt("native_campaign", 17); profile.put("Player", player);
        var before = binary(future);
        var decoded = NativeDivineEvolutionCodec.decode(HUNTER, profile.get(NativeDivineEvolutionCodec.KEY));
        assertTrue(decoded.quarantined()); assertNull(decoded.state());
        var roundTrip = profile.copy(); roundTrip.put(NativeDivineEvolutionCodec.KEY, decoded.encoded());
        assertEquals(profile, roundTrip);
        assertArrayEquals(before, binary(roundTrip.get(NativeDivineEvolutionCodec.KEY)));
        assertArrayEquals(before, binary(roundTrip.copy().get(NativeDivineEvolutionCodec.KEY)));
        for (Tag raw : List.of(StringTag.valueOf("future-format"), new ByteArrayTag(new byte[]{1, 2, 3}), new ListTag())) {
            var preserved = NativeDivineEvolutionCodec.decode(HUNTER, raw);
            assertTrue(preserved.quarantined()); assertNull(preserved.state()); assertArrayEquals(binary(raw), binary(preserved.encoded()));
        }
    }

    @Test void callersCannotMutateQuarantineOrValidatedStateThroughNbtAliases() {
        var original = NativeDivineEvolutionCodec.write(qualified()); original.putInt("schema", 3);
        var slot = NativeDivineEvolutionCodec.decode(HUNTER, original); var expected = original.copy();
        original.putLong("injected", 99);
        ((CompoundTag) slot.encoded()).putInt("schema", 1);
        assertEquals(expected, slot.encoded()); assertTrue(slot.quarantined()); assertNull(slot.state());
        var known = NativeDivineEvolutionCodec.write(qualified()); var valid = NativeDivineEvolutionCodec.decode(HUNTER, known);
        known.remove("qualification"); ((CompoundTag) valid.encoded()).remove("authority");
        assertEquals(qualified(), valid.state()); assertEquals(NativeDivineEvolutionCodec.write(qualified()), valid.encoded());
    }

    private static void malformed(Consumer<CompoundTag> mutation) {
        var tag = NativeDivineEvolutionCodec.write(ascended()); mutation.accept(tag);
        assertThrows(IllegalArgumentException.class, () -> NativeDivineEvolutionCodec.read(tag));
        var slot = NativeDivineEvolutionCodec.decode(HUNTER, tag);
        assertTrue(slot.quarantined()); assertNull(slot.state()); assertEquals(tag, slot.encoded());
    }
    private static List<String> paths() {
        var paths = new ArrayList<String>(List.of("", "authority"));
        for (var receipt : List.of("qualification", "ascension")) {
            paths.add(receipt); paths.add(receipt + "/admission"); paths.add(receipt + "/support"); paths.add(receipt + "/support/cast");
            for (int i = 0; i < 3; i++) { paths.add(receipt + "/damage/" + i); paths.add(receipt + "/damage/" + i + "/cast"); }
        }
        return paths;
    }
    private static CompoundTag at(CompoundTag root, String path) {
        Tag current = root;
        if (!path.isEmpty()) for (var key : path.split("/"))
            current = current instanceof ListTag list ? list.get(Integer.parseInt(key)) : ((CompoundTag) current).get(key);
        return (CompoundTag) current;
    }
    private static byte[] binary(Tag tag) throws Exception {
        var wrapper = new CompoundTag(); wrapper.put("original", tag);
        var bytes = new ByteArrayOutputStream(); try (var data = new DataOutputStream(bytes)) { NbtIo.write(wrapper, data); }
        return bytes.toByteArray();
    }
}
