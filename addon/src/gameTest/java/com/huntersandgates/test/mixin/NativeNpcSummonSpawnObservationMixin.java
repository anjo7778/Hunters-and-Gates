package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeNpcAbilitySpawnObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.saruki.slrdungeons.combat.ability.MobAbility;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe the actual native caster and successful return; preserve spawning. */
@Mixin(targets = "fr.saruki.slrdungeons.combat.ability.common.SummonAbility", remap = false)
abstract class NativeNpcSummonSpawnObservationMixin {
    @WrapOperation(method = "onExecute(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z", remap = false),
            remap = false, require = 1, expect = 1, allow = 1)
    private boolean huntersgates$observeNativeSummon(ServerLevel level, Entity child, Operation<Boolean> original,
            @Local(argsOnly = true) DungeonMobEntity owner) {
        var call = NativeNpcAbilitySpawnObservation.before("SummonAbility.onExecute", (MobAbility) (Object) this, owner, level, child);
        boolean added = original.call(level, child);
        NativeNpcAbilitySpawnObservation.after(call, added);
        return added;
    }
}
