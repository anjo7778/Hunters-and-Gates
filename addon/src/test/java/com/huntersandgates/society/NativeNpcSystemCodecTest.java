package com.huntersandgates.society;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NativeNpcSystemStateTest.*;
import static org.junit.jupiter.api.Assertions.*;

final class NativeNpcSystemCodecTest {
    @Test void activeAndTerminalOriginalSourcesRoundTripExactly() {
        for (var settlement : NativeNpcSystemState.Settlement.values()) {
            var state = settlement == NativeNpcSystemState.Settlement.ACTIVE ? acquired()
                    : acquired().finish(source(13, 2, 2, 2_000), settlement);
            var encoded = NativeNpcSystemCodec.write(state); var loaded = NativeNpcSystemCodec.read(encoded);
            assertEquals(state, loaded); assertEquals(encoded, NativeNpcSystemCodec.write(loaded));
        }
    }
    @Test void disabledAndQuarantinedTerminalsCannotBecomePayableOnReload() {
        for (var outcome : java.util.List.of(NativeNpcSystemState.Settlement.DISABLED, NativeNpcSystemState.Settlement.QUARANTINED)) {
            var state = NativeNpcSystemCodec.read(NativeNpcSystemCodec.write(acquired().finish(source(13, 2, 2, 2_000), outcome)));
            assertSame(state, state.finish(source(13, 2, 2, 2_000), NativeNpcSystemState.Settlement.REWARDED));
            assertFalse(state.completes(source(14, 3, 3, 2_000)));
        }
    }
    @Test void unknownSchemasTemplatesAndFieldsAreNeverSilentlyReinterpreted() {
        malformed(tag -> tag.putInt("schema", 2));
        malformed(tag -> tag.putString("template", "clinical-v2"));
        malformed(tag -> tag.putBoolean("future_reward", true));
        malformed(tag -> tag.getCompound("acquisition").putLong("banked_xp", 99));
        malformed(tag -> tag.putString("settlement", "UNKNOWN"));
    }
    @Test void everyRequiredPrimitiveAndOwnerFieldIsStrictlyTyped() {
        malformed(tag -> tag.putInt("world_seed", (int) SEED));
        malformed(tag -> tag.getCompound("observed").putInt("cycle", 12));
        malformed(tag -> tag.getCompound("acquisition").putLong("restored_milli_health", 2_000));
        malformed(tag -> tag.putString("hunter", UUID.randomUUID().toString()));
        malformed(tag -> tag.getCompound("acquisition").putString("event", UUID.randomUUID().toString()));
        for (String key : NativeNpcSystemCodec.write(acquired()).getAllKeys()) malformed(tag -> tag.remove(key));
    }
    @Test void terminalStatusRequiresItsExactDifferentPatientReceipt() {
        malformed(tag -> tag.putString("settlement", "REWARDED"));
        malformed(tag -> tag.put("completion", tag.getCompound("acquisition").copy()));
        var encoded = NativeNpcSystemCodec.write(acquired().finish(source(13, 2, 2, 2_000), NativeNpcSystemState.Settlement.REWARDED));
        encoded.put("completion", encoded.getCompound("acquisition").copy());
        assertThrows(IllegalArgumentException.class, () -> NativeNpcSystemCodec.read(encoded));
    }
    private static void malformed(Consumer<CompoundTag> edit) {
        var tag = NativeNpcSystemCodec.write(acquired()); edit.accept(tag);
        assertThrows(IllegalArgumentException.class, () -> NativeNpcSystemCodec.read(tag));
    }
}
