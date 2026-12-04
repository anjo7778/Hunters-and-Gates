package com.huntersandgates.evolution.time;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManualWaitSavedDataTest {
    private static ManualWaitState state() {
        return ManualWaitState.start(42, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 2, 800, 1_200).observe(801);
    }
    @Test void ActualProgressAndTargetSurviveWithoutResumingOnLoad() {
        var original = state(); var encoded = ManualWaitSavedData.create(original).save(new CompoundTag(), null);
        var loaded = ManualWaitSavedData.load(encoded, null);
        assertTrue(loaded.healthy(42)); assertFalse(loaded.healthy(41)); assertFalse(loaded.isDirty());
        assertEquals(original, loaded.state());
        var stopped = loaded.state().interrupt(ManualWaitState.Reason.SERVER_RESTART);
        loaded.replace(loaded.state(), stopped);
        assertEquals(1, loaded.state().reachedTicks()); assertEquals(1_200, loaded.state().requestedTicks());
        assertEquals(stopped, ManualWaitSavedData.load(loaded.save(new CompoundTag(), null), null).state());
    }
    @Test void UnknownOrMalformedReceiptsArePreservedRatherThanCredited() {
        for (int kind = 0; kind < 5; kind++) {
            var tag = ManualWaitSavedData.create(state()).save(new CompoundTag(), null);
            if (kind == 0) tag.putInt("schema", 9);
            if (kind == 1) tag.putString("future", "unknown");
            if (kind == 2) tag.putLong("requested_ticks", 1_200);
            if (kind == 3) tag.putInt("reached_ticks", 1_201);
            if (kind == 4) tag.putString("status", "COMPLETED");
            var read = ManualWaitSavedData.load(tag, null);
            assertFalse(read.healthy()); assertEquals(tag, read.save(new CompoundTag(), null));
            assertThrows(IllegalStateException.class, read::state);
        }
    }
    @Test void CheckpointReplacementRejectsStaleSnapshotsAndForeignWorlds() {
        var saved = ManualWaitSavedData.create(state()); var old = saved.state();
        saved.replace(old, old.cancel());
        assertThrows(IllegalStateException.class, () -> saved.replace(old, old));
        assertThrows(IllegalStateException.class, () -> ManualWaitSavedData.unreadableFile().save(new CompoundTag(), null));
    }
}
