package com.huntersandgates.families.sans.ranged;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RangedAscensionCheckpointTest {
    private static final UUID OWNER = new UUID(41, 42);
    private static CompoundTag marker() {
        var tag = new CompoundTag(); tag.putInt("schema", 1); tag.putUUID("owner", OWNER);
        var beyond = new CompoundTag(); beyond.putUUID("attempt", new UUID(43, 44)); beyond.putUUID("receipt", new UUID(45, 46));
        tag.put("beyond", beyond); return tag;
    }
    @Test void separateDivineReceiptKeepsTheOriginalBeyondParentBytes() {
        var tag = marker(); var parent = tag.getCompound("beyond").copy();
        var divine = new CompoundTag(); divine.putUUID("attempt", new UUID(47, 48)); divine.putUUID("receipt", new UUID(49, 50));
        tag.put("divine", divine);
        assertTrue(RangedAscensionCheckpoint.validMarker(tag, OWNER)); assertEquals(parent, tag.getCompound("beyond"));
        assertTrue(RangedAscensionCheckpoint.validMarker(marker(), OWNER));
    }
    @Test void unknownSchemaFieldsOwnerOrMalformedNestedReceiptsFailClosedWithoutMutation() {
        List<Consumer<CompoundTag>> changes = List.of(t -> t.putInt("schema", 2), t -> t.putString("schema", "1"),
                t -> t.putUUID("owner", UUID.randomUUID()), t -> t.putBoolean("authority", true),
                t -> t.putString("divine", "copied"), t -> t.remove("beyond"),
                t -> t.getCompound("beyond").putInt("receipt", 4), t -> t.getCompound("beyond").putInt("free", 1),
                t -> t.getCompound("beyond").putUUID("attempt", new UUID(0, 0)));
        for (var change : changes) { var tag = marker(); change.accept(tag); var original = tag.copy();
            assertFalse(RangedAscensionCheckpoint.validMarker(tag, OWNER)); assertEquals(original, tag); }
        assertFalse(RangedAscensionCheckpoint.validMarker(null, OWNER));
        assertFalse(RangedAscensionCheckpoint.validMarker(marker(), new UUID(0, 0)));
    }
    @Test void replayedParentReceiptOrActorCannotBecomeAnotherStageMarker() {
        var tag = marker(); tag.put("divine", tag.getCompound("beyond").copy());
        assertFalse(RangedAscensionCheckpoint.validMarker(tag, OWNER));
        tag = marker(); tag.getCompound("beyond").putUUID("receipt", OWNER);
        assertFalse(RangedAscensionCheckpoint.validMarker(tag, OWNER));
    }
    @Test void originalWritersAndOpponentPermitsHaveNoPublicConstructor() {
        assertEquals(0, RangedAscensionTrials.NativeChange.class.getConstructors().length);
        assertEquals(0, RangedAscensionTrials.EnemyPermit.class.getConstructors().length);
        assertEquals(0, RangedAscensionCheckpoint.ReturnProof.class.getConstructors().length);
        assertEquals(0, RangedGravityController.AscensionMotion.class.getConstructors().length);
    }
}
