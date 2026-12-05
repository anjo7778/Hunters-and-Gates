package com.huntersandgates.society;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.E;
import static org.junit.jupiter.api.Assertions.*;

final class NativeMedicalSupportCodecTest {
    private static UUID id(long value) { return new UUID(0, value); }
    private static NativeGrowthState adopted() {
        return NativeGrowthState.enroll(id(1), E, 100, 200, 50, 10, 4, 2, 0)
                .enableEvolution(100, 23, 105, 10, 4, 2);
    }
    private static NativeMedicalSupportReceipt proof() {
        return new NativeMedicalSupportReceipt(id(1), id(10), id(2), id(3), 5, 2_000);
    }

    @Test void existingContinuationKeepsItsAbsentReceiptAndOriginalEncoding() {
        var tag = NativeGrowthCodec.write(adopted());
        assertEquals(1, tag.getCompound("evolution").getInt("schema"));
        assertFalse(tag.getCompound("evolution").contains("medical_support"));
        var loaded = NativeGrowthCodec.read(tag);
        assertNull(loaded.evolution().medicalSupport());
        assertEquals(adopted(), loaded);
        assertEquals(tag, NativeGrowthCodec.write(loaded));
    }

    @Test void exactAwardAndItsOriginalSourceSurviveTheSameInlineCodec() {
        var earned = adopted().medicalSupport(proof(), true);
        var tag = NativeGrowthCodec.write(earned);
        assertEquals(2, tag.getCompound("evolution").getInt("schema"));
        var loaded = NativeGrowthCodec.read(tag);
        assertEquals(earned, loaded);
        assertEquals(tag, NativeGrowthCodec.write(loaded));
        assertSame(loaded, loaded.medicalSupport(proof(), true));
    }

    @Test void disabledConsumptionSurvivesReloadWithoutADeferredAward() {
        var disabled = adopted().medicalSupport(proof(), false);
        var loaded = NativeGrowthCodec.read(NativeGrowthCodec.write(disabled));
        assertEquals(adopted().evolution().progress(), loaded.evolution().progress());
        assertEquals(proof(), loaded.evolution().medicalSupport());
        assertSame(loaded, loaded.medicalSupport(proof(), true));
    }

    @Test void missingWrongTypedFutureAndMismatchedSourceDataAreRejected() {
        malformed(evolution -> evolution.remove("medical_support"));
        malformed(evolution -> evolution.putInt("schema", 3));
        malformed(evolution -> evolution.putInt("schema", 1));
        malformed(evolution -> evolution.getCompound("medical_support").putString("rule", "unreviewed"));
        malformed(evolution -> evolution.getCompound("medical_support").putInt("cycle", 5));
        malformed(evolution -> evolution.getCompound("medical_support").putInt("restored_milli_health", 2_001));
        malformed(evolution -> evolution.getCompound("medical_support").putString("event", id(999).toString()));
        malformed(evolution -> evolution.getCompound("medical_support").putString("patient", id(1).toString()));
        malformed(evolution -> {
            var foreign = new NativeMedicalSupportReceipt(id(4), id(10), id(2), id(3), 5, 2_000);
            evolution.getCompound("medical_support").putString("hunter", foreign.hunter().toString());
            evolution.getCompound("medical_support").putString("event", foreign.event().toString());
        });
    }

    @Test void unrecognizedAndMissingReceiptFieldsCannotBeSilentlyDiscarded() {
        malformed(evolution -> evolution.getCompound("medical_support").putString("future_rule", "unreviewed"));
        var receipt = NativeGrowthCodec.write(adopted().medicalSupport(proof(), true))
                .getCompound("evolution").getCompound("medical_support");
        for (String field : receipt.getAllKeys())
            malformed(evolution -> evolution.getCompound("medical_support").remove(field));
    }

    private static void malformed(Consumer<CompoundTag> edit) {
        var tag = NativeGrowthCodec.write(adopted().medicalSupport(proof(), true));
        edit.accept(tag.getCompound("evolution"));
        assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
    }
}
