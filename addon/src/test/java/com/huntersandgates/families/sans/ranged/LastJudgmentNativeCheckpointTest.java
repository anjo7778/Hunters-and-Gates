package com.huntersandgates.families.sans.ranged;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LastJudgmentNativeCheckpointTest {
    private static CompoundTag nativePlayer() {
        var t = new CompoundTag(); t.putUUID("UUID", new UUID(12, 34)); t.putString("Dimension", "minecraft:overworld");
        var position = new ListTag(); position.add(DoubleTag.valueOf(10.5)); position.add(DoubleTag.valueOf(64)); position.add(DoubleTag.valueOf(-2.5));
        t.put("Pos", position); t.put("Inventory", new ListTag());
        var nativeOwner = new CompoundTag(); nativeOwner.putDouble("MP", 173); nativeOwner.putString("vesselIdentity", "huntersgates:soul_warden");
        var attachments = new CompoundTag(); attachments.put("sololeveling:player_variables", nativeOwner); t.put("neoforge:attachments", attachments);
        var receipt = new CompoundTag(); receipt.putUUID("attempt", new UUID(56, 78)); receipt.putUUID("receipt", new UUID(90, 12));
        var persisted = new CompoundTag(); persisted.put("huntersgates:last_judgment_return", receipt);
        var extra = new CompoundTag(); extra.put("PlayerPersisted", persisted); t.put("NeoForgeData", extra); return t;
    }

    @Test void nativeCheckpointRequiresAllOriginalFieldsButAllowsVanillasDataVersion() {
        var original = nativePlayer(); var disk = original.copy(); disk.putInt("DataVersion", 3955);
        assertTrue(LastJudgmentNativeCheckpoint.matches(disk, original));
        assertEquals(nativePlayer(), original);
    }

    @Test void foreignIdentityDestinationInventoryResourceAndReturnReceiptCannotProveTheSave() {
        List<Consumer<CompoundTag>> mutations = List.of(
                t -> t.putUUID("UUID", UUID.randomUUID()), t -> t.putString("Dimension", "minecraft:the_nether"),
                t -> t.getList("Pos", 6).set(0, DoubleTag.valueOf(15.5)), t -> t.remove("Inventory"),
                t -> t.getCompound("neoforge:attachments").getCompound("sololeveling:player_variables").putDouble("MP", 999),
                t -> t.getCompound("NeoForgeData").getCompound("PlayerPersisted").getCompound("huntersgates:last_judgment_return").putUUID("receipt", UUID.randomUUID()),
                t -> t.remove("neoforge:attachments"));
        for (var mutation : mutations) {
            var expected = nativePlayer(); var original = expected.copy(); var disk = expected.copy(); mutation.accept(disk);
            assertFalse(LastJudgmentNativeCheckpoint.matches(disk, expected)); assertEquals(original, expected);
        }
    }

    @Test void incompleteNativeSnapshotNeverBecomesDurableReturnEvidence() {
        assertFalse(LastJudgmentNativeCheckpoint.matches(null, nativePlayer()));
        assertFalse(LastJudgmentNativeCheckpoint.matches(nativePlayer(), null));
        var absent = new CompoundTag(); absent.putUUID("UUID", new UUID(12, 34));
        assertFalse(LastJudgmentNativeCheckpoint.matches(absent, absent.copy()));
    }

    @Test void actualWriterAndBodyPermitsHaveNoPublicConstructors() {
        assertEquals(0, RangedLastJudgmentTrial.NativeChange.class.getConstructors().length);
        assertEquals(0, RangedLastJudgmentTrial.BossPermit.class.getConstructors().length);
        assertEquals(0, LastJudgmentNativeCheckpoint.ReturnProof.class.getConstructors().length);
    }
}
