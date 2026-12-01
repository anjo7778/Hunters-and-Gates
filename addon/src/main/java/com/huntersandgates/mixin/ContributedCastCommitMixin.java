package com.huntersandgates.mixin;

import com.huntersandgates.HuntersGates;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.skill.AbilityExecutor;
import net.solocraft.api.skill.HunterAbilityRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** SLR 1.3.3 otherwise applies a cooldown even when a contributed executor explicitly reports no effect. */
@Mixin(value=HunterAbilityRegistry.class,remap=false)
public abstract class ContributedCastCommitMixin {
    @Inject(method="cast",at=@At(value="INVOKE",target="Lnet/solocraft/api/HunterMana;cost(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/api/AbilityCost;IID)I"),cancellable=true)
    private static void hg$skipRejectedCommit(Entity actor,String name,CallbackInfoReturnable<Boolean> callback,
                                              @Local AbilityExecutor.AbilityContext context){
        if(HuntersGates.ID.equals(context.ability().id().getNamespace())&&context.executionModifierUsed()==0)callback.setReturnValue(true);
    }
}
