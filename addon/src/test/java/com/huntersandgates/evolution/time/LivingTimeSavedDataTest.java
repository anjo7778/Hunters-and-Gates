package com.huntersandgates.evolution.time;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LivingTimeSavedDataTest {
    private static LivingTimeState state() {
        var initial = LivingTimeState.create(42, 100, 17999, UUID.fromString("03000aaa-ea24-4110-b772-0a8b0fe89a99"));
        var enabled = initial.configure(0, initial.settings().withEnabled(true), 100, 17999,
                UUID.fromString("02e6d0cd-5ead-4e14-a7cf-41df6cfc38e4"));
        return enabled.tick(100, 17999, true, 101, 18000, true).state();
    }
    private static CompoundTag checkpoint() { return LivingTimeSavedData.create(state()).save(new CompoundTag(), null); }

    @Test void exactFractionEpochSettingsAndNativeAnchorsSurviveNbtRoundTrip() {
        var original = state();
        assertNotEquals(java.math.BigInteger.ONE, original.position().denominator());
        var saved = LivingTimeSavedData.load(checkpoint(), null);
        assertTrue(saved.healthy(42)); assertFalse(saved.healthy(43)); assertFalse(saved.isDirty());
        assertEquals(original, saved.state()); assertEquals(checkpoint(), saved.save(new CompoundTag(), null));
    }

    @Test void futureSchemaUnknownFieldsAndWrongTypesStayReadOnlyAndVerbatim() {
        for (int kind = 0; kind < 4; kind++) {
            var tag = checkpoint();
            if (kind == 0) tag.putInt("schema", 2);
            if (kind == 1) tag.putString("future_field", "preserve me");
            if (kind == 2) tag.putInt("last_game_time", 101);
            if (kind == 3) tag.getCompound("settings").putByte("enabled", (byte) 2);
            var original = tag.copy(); var saved = LivingTimeSavedData.load(tag, null);
            assertFalse(saved.healthy()); assertFalse(saved.isDirty());
            assertThrows(IllegalStateException.class, saved::state);
            tag.putString("changed_after_load", "not part of preserved original");
            assertEquals(original, saved.save(new CompoundTag(), null));
        }
    }

    @Test void malformedAndNoncanonicalFractionsAreNotResetToFreshProgress() {
        for (String value : new String[]{"-1", "0001", "not-a-number", "1".repeat(79)}) {
            var tag = checkpoint(); tag.getCompound("position").putString("numerator", value);
            var saved = LivingTimeSavedData.load(tag, null);
            assertFalse(saved.healthy()); assertEquals(tag, saved.save(new CompoundTag(), null));
        }
        var noncanonical = checkpoint();
        noncanonical.getCompound("position").putString("numerator", "2");
        noncanonical.getCompound("position").putString("denominator", "4");
        assertFalse(LivingTimeSavedData.load(noncanonical, null).healthy());
    }

    @Test void unreadableFileCannotBeOverwrittenAndStateReplacementRequiresTheOriginalSnapshot() {
        assertThrows(IllegalStateException.class, () -> LivingTimeSavedData.unreadableFile().save(new CompoundTag(), null));
        var saved = LivingTimeSavedData.create(state());
        var original = saved.state(); var paused = original.pause(LivingTimeState.PauseReason.SAVE_TIME_MISMATCH);
        saved.setDirty(false); saved.replace(original, original); assertFalse(saved.isDirty());
        saved.replace(original, paused); assertTrue(saved.isDirty()); assertEquals(paused, saved.state());
        assertThrows(IllegalStateException.class, () -> saved.replace(original, original));
    }

    @Test void invalidNativeProviderStateCannotReplaceTheOriginalCheckpoint() {
        for (float rate : new float[]{0, Float.NaN, Float.POSITIVE_INFINITY}) {
            var tag = checkpoint(); tag.getCompound("native_baseline").putFloat("rate", rate);
            var read = LivingTimeSavedData.load(tag, null);
            assertFalse(read.healthy()); assertEquals(tag, read.save(new CompoundTag(), null));
        }
        var tag = checkpoint(); tag.getCompound("native_baseline").putFloat("fraction", 1);
        assertFalse(LivingTimeSavedData.load(tag, null).healthy());
    }
}
