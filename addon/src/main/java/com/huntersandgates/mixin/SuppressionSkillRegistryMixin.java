package com.huntersandgates.mixin;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.dungeon.suppression.SuppressionGateRuntime;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.vessel.VesselState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A known refused cast remains handled; native toggle deactivation/cleanup retains its original path. */
@Mixin(value = HunterAbilityRegistry.class, remap = false)
public abstract class SuppressionSkillRegistryMixin {
    @Inject(method = "cast", at = @At("HEAD"), cancellable = true)
    private static void hg$beforeContributedPayment(Entity actor, String name, CallbackInfoReturnable<Boolean> callback) {
        if (actor == null || actor.level().isClientSide || name == null) return;
        var ability = HunterAbilityRegistry.byName(name).orElse(null);
        if (ability == null || !HuntersGates.ID.equals(ability.id().getNamespace())
                || ability.isToggle() && VesselState.isFormActive(actor, ability.formId())
                || SuppressionGateRuntime.allowsAbility(actor, ability.id().getPath())) return;
        SuppressionGateRuntime.refused(actor); callback.setReturnValue(true);
    }
}
