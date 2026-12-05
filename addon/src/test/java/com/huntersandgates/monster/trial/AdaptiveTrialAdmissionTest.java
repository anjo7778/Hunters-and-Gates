package com.huntersandgates.monster.trial;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class AdaptiveTrialAdmissionTest {
    private static final UUID INSTANCE = new UUID(-17, 41), GATE = new UUID(1, 3);
    private static final UUID FIRST = new UUID(0, 1), SECOND = new UUID(0, 2);
    private static final String HASH = "a".repeat(64);
    private static List<AdaptiveTrialAdmission.Member> roster(double first, double second) {
        return List.of(new AdaptiveTrialAdmission.Member(FIRST, first), new AdaptiveTrialAdmission.Member(SECOND, second));
    }
    private static AdaptiveTrialAdmission sample() {
        return new AdaptiveTrialAdmission(INSTANCE, GATE, -45, 100, 31, HASH, roster(10, 30.5));
    }

    @Test void exactNativeIdentityAndLevelInputsRoundTrip() {
        var value = sample(); assertEquals(value, AdaptiveTrialAdmission.decode(value.encode()));
        assertEquals(value.encode(), AdaptiveTrialAdmission.decode(value.encode()).encode());
        assertTrue(value.matchesNative(INSTANCE, AdaptiveTrialAdmission.DUNGEON, AdaptiveTrialAdmission.DIMENSION, -45, 100, 31));
        assertTrue(value.admits(FIRST)); assertFalse(value.admits(new UUID(0, 9)));
    }

    @Test void frozenInputsUseOriginalRoundingAndFiniteClamp() {
        assertEquals(1, AdaptiveTrialAdmission.expectedNativeLevel(roster(0, 0)));
        assertEquals(30, AdaptiveTrialAdmission.expectedNativeLevel(roster(29.5, 30.49)));
        assertEquals(31, AdaptiveTrialAdmission.expectedNativeLevel(roster(30.5, 30)));
        assertEquals(1_000, AdaptiveTrialAdmission.expectedNativeLevel(roster(Double.MAX_VALUE, 10)));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialAdmission(INSTANCE, GATE, -45, 100, 32, HASH, roster(10, 30.5)));
    }

    @Test void allNativeIdentityComponentsAreBound() {
        var value = sample();
        assertFalse(value.matchesNative(GATE, AdaptiveTrialAdmission.DUNGEON, AdaptiveTrialAdmission.DIMENSION, -45, 100, 31));
        assertFalse(value.matchesNative(INSTANCE, "huntersgates:ore_gallery_trial", AdaptiveTrialAdmission.DIMENSION, -45, 100, 31));
        assertFalse(value.matchesNative(INSTANCE, AdaptiveTrialAdmission.DUNGEON, "minecraft:overworld", -45, 100, 31));
        assertFalse(value.matchesNative(INSTANCE, AdaptiveTrialAdmission.DUNGEON, AdaptiveTrialAdmission.DIMENSION, 45, 100, 31));
        assertFalse(value.matchesNative(INSTANCE, AdaptiveTrialAdmission.DUNGEON, AdaptiveTrialAdmission.DIMENSION, -45, 101, 31));
        assertFalse(value.matchesNative(INSTANCE, AdaptiveTrialAdmission.DUNGEON, AdaptiveTrialAdmission.DIMENSION, -45, 100, 30));
    }

    @Test void unknownVersionAndFieldsAreRejectedWithoutRewritingOriginalTag() {
        var version = sample().encode(); version.putInt("version", 2); var before = version.copy();
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(version)); assertEquals(before, version);
        var extension = sample().encode(); extension.putLong("future_reward", 99); before = extension.copy();
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(extension)); assertEquals(before, extension);
    }

    @Test void exactNbtTypesRejectCoercionAndMalformedUuidArrays() {
        var revision = sample().encode(); revision.putLong("version", 1);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(revision));
        var time = sample().encode(); time.putInt("created_game_time", 100);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(time));
        var id = sample().encode(); id.putIntArray("instance", new int[]{1, 2, 3});
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(id));
        var input = sample().encode(); input.getList("members", 10).getCompound(0).putInt("native_level", 10);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(input));
    }

    @Test void arbitraryListElementTypesCannotBecomeAnEmptyRoster() {
        var value = sample().encode(); var wrong = new ListTag(); wrong.add(IntTag.valueOf(1)); value.put("members", wrong);
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(value));
        value.put("members", new ListTag()); assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(value));
    }

    @Test void boundedRosterRejectsDuplicatesOverflowAndNoncanonicalOrder() {
        var duplicate = sample().encode(); var list = duplicate.getList("members", 10); list.add(list.getCompound(0).copy());
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(duplicate));
        var oversized = sample().encode(); list = oversized.getList("members", 10);
        for (int index = 0; index < 4; index++) list.add(list.getCompound(0).copy());
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(oversized));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialAdmission(INSTANCE, GATE, 1, 1, 31, HASH,
                List.of(new AdaptiveTrialAdmission.Member(SECOND, 30.5), new AdaptiveTrialAdmission.Member(FIRST, 10))));
    }

    @Test void invalidNativeInputsCannotProduceReplacementLevels() {
        for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -1, -0.0})
            assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialAdmission.Member(FIRST, value));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialAdmission(INSTANCE, GATE, 1, -1, 31, HASH, roster(10, 30.5)));
        assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialAdmission(INSTANCE, INSTANCE, 1, 1, 31, HASH, roster(10, 30.5)));
    }

    @Test void fingerprintHasAClosedCanonicalEncoding() {
        for (String value : List.of("", "a".repeat(63), "A".repeat(64), "g".repeat(64), "a".repeat(65)))
            assertThrows(IllegalArgumentException.class, () -> new AdaptiveTrialAdmission(INSTANCE, GATE, 1, 1, 31, value, roster(10, 30.5)));
    }

    @Test void immutableRosterCannotBeChangedByCallerOrDecoder() {
        var mutable = new ArrayList<>(roster(10, 30.5));
        var value = new AdaptiveTrialAdmission(INSTANCE, GATE, 1, 1, 31, HASH, mutable); mutable.clear();
        assertEquals(2, value.members().size()); assertThrows(UnsupportedOperationException.class, () -> value.members().clear());
        var encoded = value.encode(); encoded.getList("members", 10).clear(); assertEquals(2, value.members().size());
    }

    @Test void foreignIdentityAndMissingFieldsAreNotMigrated() {
        var id = sample().encode(); id.putString("dungeon", "huntersgates:adaptive_practice_v2");
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(id));
        var missing = sample().encode(); missing.remove("profile_sha256");
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(missing));
        assertThrows(IllegalArgumentException.class, () -> AdaptiveTrialAdmission.decode(new CompoundTag()));
    }
}
