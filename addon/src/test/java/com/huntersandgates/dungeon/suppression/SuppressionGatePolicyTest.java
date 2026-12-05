package com.huntersandgates.dungeon.suppression;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

class SuppressionGatePolicyTest {
    private static CompoundTag canonical() {
        var root = new CompoundTag(); root.putInt("schema", 1); root.putLong("world_seed", 42);
        root.putLong("revision", 1); root.putByte("enabled", (byte) 1); return root;
    }
    private static byte[] bytes(CompoundTag root) throws Exception {
        var output = new ByteArrayOutputStream(); NbtIo.write(root, new DataOutputStream(output)); return output.toByteArray();
    }
    private static void quarantined(CompoundTag original) throws Exception {
        byte[] before = bytes(original); var loaded = SuppressionGateSavedData.load(original, null);
        assertFalse(loaded.healthy(42)); assertFalse(loaded.isDirty());
        assertThrows(IllegalStateException.class, loaded::policy);
        assertThrows(IllegalStateException.class, () -> loaded.change(SuppressionGatePolicy.adopt(42), true));
        assertArrayEquals(before, bytes(loaded.save(new CompoundTag(), null)));
        assertArrayEquals(before, bytes(original));
        original.putString("caller_mutation", "must not affect the preserved original copy");
        assertArrayEquals(before, bytes(loaded.save(new CompoundTag(), null)));
    }
    @Test void explicitAdoptionHasExactCanonicalBytesAndOrdinaryReadDoesNotDirtyThem() throws Exception {
        var adopted = SuppressionGateSavedData.adopt(42);
        assertTrue(adopted.isDirty()); assertTrue(adopted.healthy(42)); assertTrue(adopted.policy().enabled());
        assertArrayEquals(bytes(canonical()), bytes(adopted.save(new CompoundTag(), null)));
        var loaded = SuppressionGateSavedData.load(canonical(), null);
        assertFalse(loaded.isDirty()); assertEquals(1, loaded.policy().revision());
        assertArrayEquals(bytes(canonical()), bytes(loaded.save(new CompoundTag(), null)));
    }
    @Test void pauseAndResumeAreExplicitMonotoneChangesWithNoOpIdentityAndStaleOwnerDenial() {
        var loaded = SuppressionGateSavedData.load(canonical(), null); var first = loaded.policy();
        loaded.change(first, true); assertSame(first, loaded.policy()); assertFalse(loaded.isDirty());
        loaded.change(first, false); assertEquals(2, loaded.policy().revision()); assertFalse(loaded.policy().enabled());
        assertThrows(IllegalStateException.class, () -> loaded.change(first, true));
        assertThrows(IllegalStateException.class, () -> loaded.change(new SuppressionGatePolicy(42, 2, false), true));
        loaded.change(loaded.policy(), true); assertEquals(3, loaded.policy().revision()); assertTrue(loaded.policy().enabled());
    }
    @Test void revisionExhaustionCannotWrapOrDiscardTheLastAdoptedState() {
        var root = canonical(); root.putLong("revision", Long.MAX_VALUE);
        var loaded = SuppressionGateSavedData.load(root, null); var original = loaded.policy();
        loaded.change(original, true); assertSame(original, loaded.policy());
        assertThrows(IllegalStateException.class, () -> loaded.change(original, false));
        assertSame(original, loaded.policy()); assertFalse(loaded.isDirty());
        assertThrows(IllegalArgumentException.class, () -> new SuppressionGatePolicy(42, 0, false));
    }
    @Test void foreignSeedRemainsReadableOnlyForItsOwnWorldWithoutChangingSavedBytes() throws Exception {
        var original = canonical(); var loaded = SuppressionGateSavedData.load(original, null);
        assertFalse(loaded.healthy(41)); assertTrue(loaded.healthy(42));
        assertArrayEquals(bytes(original), bytes(loaded.save(new CompoundTag(), null)));
    }
    @Test void missingFutureUnknownAndMalformedRecordsRemainRawInsteadOfAdoptingDefaults() throws Exception {
        quarantined(new CompoundTag());
        for (Consumer<CompoundTag> change : List.<Consumer<CompoundTag>>of(
                root -> root.putInt("schema", 0), root -> root.putInt("schema", 2),
                root -> root.putString("future_field", "retained"), root -> root.remove("enabled"),
                root -> root.putLong("revision", 0), root -> root.putLong("revision", -1),
                root -> root.putByte("enabled", (byte) 2), root -> root.putByte("enabled", (byte) -1))) {
            var original = canonical(); change.accept(original); quarantined(original);
        }
    }
    @Test void identicalValuesInWrongNativeScalarTypesCannotAuthorizeEntry() throws Exception {
        for (Consumer<CompoundTag> change : List.<Consumer<CompoundTag>>of(
                root -> root.putLong("schema", 1), root -> root.putInt("world_seed", 42),
                root -> root.putInt("revision", 1), root -> root.putInt("enabled", 1),
                root -> root.putString("enabled", "true"))) {
            var original = canonical(); change.accept(original); quarantined(original);
        }
    }
    @Test void unreadablePhysicalFileCannotBeReplacedByASynthesizedEmptyPolicy() {
        var unreadable = SuppressionGateSavedData.unreadable(); assertFalse(unreadable.healthy(42));
        assertThrows(IllegalStateException.class, () -> unreadable.save(new CompoundTag(), null));
        assertThrows(IllegalStateException.class, () -> unreadable.change(SuppressionGatePolicy.adopt(42), true));
    }
}
