package com.huntersandgates.society;

import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeShadowCodecTest {
    private static final UUID OWNER = new UUID(1, 1), RETAINER = new UUID(2, 1);

    @Test void schemaThreeRoundtripPreservesServiceGeneralRecoveryAndTheOriginalCareer() {
        var state = sovereign();
        var army = NativeShadowArmy.EMPTY;
        long now = 100;
        for (int encounter = 0; encounter < 6; encounter++) {
            for (int target = 0; target < 4; target++)
                army = army.observe(RETAINER, new UUID(3, encounter * 4 + target + 1), new UUID(4, encounter + 1), now++, state.retainers());
            now += 601;
        }
        state = state.withArmy(army.defeated(RETAINER, now));
        var saved = NativeMonarchCodec.write(state);
        assertEquals(3, saved.getInt("schema")); assertEquals(state, NativeMonarchCodec.read(saved));
        assertEquals(24, saved.getCompound("shadow_army").getList("battles", 10).size());
        assertEquals(OWNER, NativeMonarchCodec.read(saved).hunterId());
    }

    @Test void oldSchemasRetainEarnedHistoryAndNeverGrantCommandOrAdditionalRetainers() {
        var old = NativeMonarchCodec.write(sovereign()); old.putInt("schema", 2); old.remove("shadow_army");
        var restored = NativeMonarchCodec.read(old);
        assertEquals(sovereign(), restored); assertEquals(NativeShadowArmy.EMPTY, restored.army());
        assertEquals(6, restored.army().rosterCapacity()); assertEquals(3, restored.army().activeLimit());
        var one = NativeMonarchCodec.write(NativeMonarchState.candidate(OWNER, "frost", 12, 6, 5));
        one.putInt("schema", 1); one.remove("retainers"); one.remove("waypoints"); one.remove("shadow_army");
        assertEquals(NativeShadowArmy.EMPTY, NativeMonarchCodec.read(one).army());
        var oversized = old.copy(); var records = oversized.getList("retainers", 10);
        for (int i = 0; i < 6; i++) {
            var record = records.getCompound(0).copy(); record.putString("id", new UUID(2, i + 2).toString()); records.add(record);
        }
        assertThrows(IllegalArgumentException.class, () -> NativeMonarchCodec.read(oversized));
    }

    @Test void futureMalformedForeignAndOversizedArmyRecordsAreRejectedWithoutMutatingInput() {
        var saved = NativeMonarchCodec.write(sovereign());
        var future = saved.copy(); future.putInt("schema", 4); var snapshot = future.copy();
        assertThrows(IllegalArgumentException.class, () -> NativeMonarchCodec.read(future)); assertEquals(snapshot, future);
        var invalid = saved.copy(); invalid.getCompound("shadow_army").putByte("command", (byte) 2);
        assertThrows(IllegalArgumentException.class, () -> NativeMonarchCodec.read(invalid));
        var foreign = saved.copy(); var entry = new CompoundTag(); entry.putString("retainer", new UUID(9, 9).toString()); entry.putLong("until", 1000);
        var recovery = new ListTag(); recovery.add(entry); foreign.getCompound("shadow_army").put("recovery", recovery);
        assertThrows(IllegalArgumentException.class, () -> NativeMonarchCodec.read(foreign));
        var missing = saved.copy(); missing.remove("shadow_army");
        assertThrows(IllegalArgumentException.class, () -> NativeMonarchCodec.read(missing));
    }

    private static NativeMonarchState sovereign() {
        return NativeMonarchState.candidate(OWNER, "shadow", 0, 0, 0)
                .withRetainer(new NativeMonarchState.Retainer(RETAINER, "minecraft:husk", "Shadow Guard", NativeMonarchState.RetainerKind.GUARD, 10))
                .observe(12, 6, 5).ascend();
    }
}
