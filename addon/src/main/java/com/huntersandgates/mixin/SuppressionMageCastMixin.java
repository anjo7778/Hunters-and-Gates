package com.huntersandgates.mixin;

import com.huntersandgates.dungeon.suppression.SuppressionGateRuntime;
import net.minecraft.world.entity.Entity;
import net.solocraft.util.FireMageSpellManager;
import net.solocraft.util.QTEResult;
import net.solocraft.util.StormMageSpellManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact two native mage owners: no broad manager reset or direct MP rewrite. */
@Mixin(value = {FireMageSpellManager.class, StormMageSpellManager.class}, remap = false)
public abstract class SuppressionMageCastMixin {
    @Inject(method = "cast(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;Lnet/solocraft/util/QTEResult;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void hg$beforeNativeMageCast(Entity actor, String skill, QTEResult result,
            CallbackInfoReturnable<Boolean> callback) {
        if (!SuppressionGateRuntime.allowsNativeSkill(actor, skill)) {
            SuppressionGateRuntime.refused(actor); callback.setReturnValue(false);
        }
    }
    @Inject(method = "castNpc(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void hg$beforeNativeNpcMageCast(Entity actor, String skill, CallbackInfoReturnable<Boolean> callback) {
        if (!SuppressionGateRuntime.allowsNativeSkill(actor, skill)) callback.setReturnValue(false);
    }
}
