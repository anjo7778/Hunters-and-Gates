package com.huntersandgates.mixin;

import com.huntersandgates.integration.NativeEncounterRollback;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fr.saruki.slrdungeons.entity.mob.DungeonMobEntity", remap = false)
public abstract class NativePendingDungeonMobRemovalMixin {
    // Preserve the native rule everywhere except the exact pending object in
    // SLR's own active rollback consumer. The original remove method performs
    // its own unchanged super.remove call; this mixin never removes an entity.
    @ModifyExpressionValue(method = "remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V",
            at = @At(value = "INVOKE", target = "Lfr/saruki/slrdungeons/config/SlrGameRules;enabled("
                    + "Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/GameRules$Key;Z)Z",
                    remap = false), remap = false, require = 1, expect = 1, allow = 1)
    private boolean huntersgates$preserveCommittedFloor(boolean keepFloor, Entity.RemovalReason reason) {
        return keepFloor && !NativeEncounterRollback.permits((Entity) (Object) this, reason);
    }
}
