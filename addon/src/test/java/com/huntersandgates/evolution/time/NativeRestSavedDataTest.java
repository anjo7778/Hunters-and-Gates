package com.huntersandgates.evolution.time;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeRestSavedDataTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static ManualWaitState state(ManualWaitActivity activity) {
        return ManualWaitState.start(42, ID, ID, ID, 2, 800, 1_200, activity).observe(801);
    }
    private static byte[] bytes(CompoundTag value) throws Exception {
        var output = new ByteArrayOutputStream(); NbtIo.write(value, new DataOutputStream(output)); return output.toByteArray();
    }
    @Test void originalWaitConstructorAndCanonicalSchemaOneBytesAreUnchanged() throws Exception {
        var legacy = new ManualWaitState(42, ID, ID, ID, 2, 800, 1_200, 1,
                ManualWaitState.Status.RUNNING, ManualWaitState.Reason.NONE);
        var original = new CompoundTag(); original.putInt("schema", 1); original.putLong("seed", 42);
        original.putString("id", ID.toString()); original.putString("owner", ID.toString()); original.putString("epoch", ID.toString());
        original.putLong("settings_revision", 2); original.putLong("started_game_time", 800);
        original.putInt("requested_ticks", 1_200); original.putInt("reached_ticks", 1);
        original.putString("status", "RUNNING"); original.putString("reason", "NONE");
        assertEquals(legacy, state(ManualWaitActivity.waiting()));
        assertArrayEquals(bytes(original), bytes(ManualWaitSavedData.create(legacy).save(new CompoundTag(), null)));
        assertArrayEquals(bytes(original), bytes(ManualWaitSavedData.load(original, null).save(new CompoundTag(), null)));
    }
    @Test void sleepAndNativeFoodRecoveryRoundTripWithoutInventingCompletionOrReplay() {
        for (var current : new ManualWaitState[]{state(ManualWaitActivity.sleeping(123)).completeNativeActivity(802, ManualWaitState.Reason.NATIVE_MORNING_WAKE),
                state(ManualWaitActivity.resting(20)).observeActivity(802, 0.5f, ManualWaitState.Reason.NATIVE_FOOD_RECOVERED),
                state(ManualWaitActivity.resting(20)).observeActivity(802, 0.5f, ManualWaitState.Reason.NONE).interrupt(ManualWaitState.Reason.SERVER_RESTART)}) {
            var encoded = ManualWaitSavedData.create(current).save(new CompoundTag(), null);
            assertEquals(2, encoded.getInt("schema"));
            var loaded = ManualWaitSavedData.load(encoded, null);
            assertTrue(loaded.healthy(42)); assertFalse(loaded.isDirty()); assertEquals(current, loaded.state());
            assertSame(loaded.state(), loaded.state().observe(99_999));
        }
    }
    @Test void unknownActivityEvidenceAndImpossibleNativeSuccessRemainVerbatimReadOnly() {
        for (int kind = 0; kind < 9; kind++) {
            var tag = ManualWaitSavedData.create(state(ManualWaitActivity.resting(20))).save(new CompoundTag(), null);
            if (kind == 0) tag.putInt("schema", 3);
            if (kind == 1) tag.putString("activity", "HOSPITAL");
            if (kind == 2) tag.putString("activity", "WAIT");
            if (kind == 3) tag.putLong("bed", 1);
            if (kind == 4) tag.putDouble("health_target", 20);
            if (kind == 5) tag.putFloat("native_food_healing", Float.NaN);
            if (kind == 6) tag.putFloat("native_food_healing", -1);
            if (kind == 7) { tag.putString("status", "COMPLETED"); tag.putString("reason", "NATIVE_FOOD_RECOVERED"); }
            if (kind == 8) { tag.putString("status", "COMPLETED"); tag.putString("reason", "NATIVE_MORNING_WAKE"); }
            var read = ManualWaitSavedData.load(tag, null);
            assertFalse(read.healthy(), "invalid variant " + kind); assertEquals(tag, read.save(new CompoundTag(), null));
            assertThrows(IllegalStateException.class, read::state);
        }
    }
}
