package com.huntersandgates.evolution.time;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LivingTimeSavedDataTest {
    /** Frozen schema-1 payload from original owner 2039177b, not the current writer. */
    private static CompoundTag originalCheckpoint() {
        var root = new CompoundTag();
        root.putInt("schema", 1); root.putLong("world_seed", 42);
        root.putString("epoch", "91968a8e-8a70-4f3f-ab06-b8a70fed08e7"); root.putLong("settings_revision", 1);
        var settings = new CompoundTag(); settings.putBoolean("enabled", true);
        settings.putInt("daylight_minutes", 60); settings.putInt("night_minutes", 35);
        settings.putInt("sunrise_minutes", 5); settings.putInt("sunset_minutes", 5); root.put("settings", settings);
        var position = new CompoundTag(); position.putLong("solar_day", 0); position.putString("phase", "NIGHT");
        position.putString("numerator", "13123"); position.putString("denominator", "26250"); root.put("position", position);
        root.putLong("last_game_time", 59_001); root.putLong("last_day_time", 17_999); root.putString("pause_reason", "NONE");
        var ecology = new CompoundTag(); ecology.putLong("day", 2); ecology.putLong("game_time", 59_000);
        ecology.putLong("civil_day", 0); ecology.putBoolean("calendar_driven", true); root.put("ecology", ecology);
        var baseline = new CompoundTag(); baseline.putFloat("rate", -1); baseline.putFloat("fraction", 0); root.put("native_baseline", baseline);
        return root;
    }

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

    @Test void originalSchemaOneCheckpointIsAcceptedWithoutMigratingItsEpochFractionOrEcologyHistory() {
        var original = originalCheckpoint();
        var loaded = LivingTimeSavedData.load(original, null);
        assertTrue(loaded.healthy(42)); assertFalse(loaded.isDirty());
        assertEquals(UUID.fromString("91968a8e-8a70-4f3f-ab06-b8a70fed08e7"), loaded.state().epoch());
        assertEquals(new java.math.BigInteger("13123"), loaded.state().position().numerator());
        assertEquals(new java.math.BigInteger("26250"), loaded.state().position().denominator());
        assertEquals(59_001, loaded.state().lastGameTime());
        assertEquals(17_999, loaded.state().lastDayTime());
        assertEquals(new EcologyDayAnchor(2, 59_000, 0, true), loaded.state().ecology());
        assertEquals(2, loaded.state().ecology().day(59_001, loaded.state().position().civilDay()));
        assertEquals(original, loaded.save(new CompoundTag(), null));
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
