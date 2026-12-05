package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRewards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.solocraft.util.ShadowExperienceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Explicit pool zero alone is subject to a native shadow floor; deny this victim pool while keeping contribution cleanup. */
@Mixin(value = ShadowExperienceManager.class, remap = false)
public abstract class AdaptiveTrialShadowExperienceMixin {
    @Inject(method = "targetXpPool(Lnet/minecraft/world/entity/LivingEntity;)I", at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$noPracticeShadowXpFloor(LivingEntity victim, CallbackInfoReturnable<Integer> callback) {
        if (AdaptiveTrialRewards.practiceTarget(victim)) callback.setReturnValue(0);
    }

    /** An attackable paid summon need not carry native dungeon-spawn metadata; keep the settled ledger cleanup. */
    @WrapOperation(method = "awardContributions(Lnet/minecraft/world/entity/LivingEntity;)I",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/ShadowMonarchManager;grantCombatXp(Lnet/minecraft/world/entity/player/Player;Ljava/lang/String;Lnet/minecraft/world/entity/Entity;IDD)I", remap = false), remap = false)
    private static int hg$noPracticeOwnerShadowXp(Player owner, String shadowId, Entity shadow, int pool,
            double contribution, double totalDamage, Operation<Integer> original) {
        return owner instanceof ServerPlayer player && AdaptiveTrialRewards.practicePlayer(player) ? 0
                : original.call(owner, shadowId, shadow, pool, contribution, totalDamage);
    }
}
