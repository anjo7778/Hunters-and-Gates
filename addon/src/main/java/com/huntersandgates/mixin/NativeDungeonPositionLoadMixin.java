package com.huntersandgates.mixin;

import net.minecraft.nbt.Tag;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** SLR 1.3.3 writes native BlockPos values as int arrays, but checks for a compound on load. */
@Mixin(value = DungeonInstanceSavedData.class, remap = false)
public abstract class NativeDungeonPositionLoadMixin {
    @ModifyArg(method = "readPosition(Lnet/minecraft/nbt/CompoundTag;Ljava/lang/String;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$LoadBudget;)Lnet/minecraft/core/BlockPos;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;contains(Ljava/lang/String;I)Z", remap = false),
            index = 1, remap = false, require = 1, allow = 1)
    private static int huntersgates$readTheOriginalPositionType(int nativeType) {
        if (nativeType != Tag.TAG_COMPOUND)
            throw new IllegalStateException("The pinned native dungeon position guard has changed");
        // Keep the original NbtUtils reader, exact array length and native coordinate bounds.
        return Tag.TAG_INT_ARRAY;
    }
}
