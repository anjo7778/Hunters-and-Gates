package com.huntersandgates.mixin;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.NativeManaPayments;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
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
    @WrapMethod(method="cast(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;)Z")
    private static boolean hg$nativeScope(Entity actor,String name,Operation<Boolean> original){
        return NativeCastCommits.playerCast(actor,name,original);
    }
    @WrapOperation(method="cast(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;)Z",at=@At(value="INVOKE",target="Lnet/solocraft/api/HunterMana;cost(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/api/AbilityCost;IID)I"),require=1,expect=1,allow=1)
    private static int hg$exactPercentCost(Entity actor,net.solocraft.api.AbilityCost band,int stage,int targetCount,double modifier,Operation<Integer> original){
        return NativeCastCommits.playerManaCost(actor,NativeManaPayments.inspectQuote(actor,()->original.call(actor,band,stage,targetCount,modifier)));
    }
    @WrapOperation(method="cast(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;)Z",at=@At(value="INVOKE",target="Lnet/solocraft/api/HunterMana;cost(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/api/AbilityCost;)I"),require=1,expect=1,allow=1)
    private static int hg$exactPercentPrecheck(Entity actor,net.solocraft.api.AbilityCost band,Operation<Integer> original){
        return NativeCastCommits.playerManaCost(actor,NativeManaPayments.inspectQuote(actor,()->original.call(actor,band)));
    }
    @WrapOperation(method="cast(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;)Z",at=@At(value="INVOKE",target="Lnet/solocraft/api/HunterMana;spend(Lnet/minecraft/world/entity/Entity;I)Z"),require=1,expect=1,allow=1)
    private static boolean hg$observeSpend(Entity actor,int amount,Operation<Boolean> original,@Local AbilityExecutor.AbilityContext context){
        return NativeCastCommits.playerSpend(context,actor,amount,()->original.call(actor,amount));
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lnet/solocraft/api/AbilityCooldowns;set(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;Ljava/lang/String;I)V"))
    private static void hg$observeCooldown(Entity actor,String namespace,String path,int ticks,Operation<Void> original,@Local AbilityExecutor.AbilityContext context){
        if(!NativeCastCommits.playerMayCooldown(context))return;
        ticks=NativeCastCommits.playerCooldownTicks(context,actor,namespace,path,ticks);
        original.call(actor,namespace,path,ticks);NativeCastCommits.playerCooldown(context,namespace,path,ticks);
    }
    @Inject(method="cast",at=@At(value="INVOKE",target="Lnet/solocraft/api/HunterMana;cost(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/api/AbilityCost;IID)I"),cancellable=true)
    private static void hg$skipRejectedCommit(Entity actor,String name,CallbackInfoReturnable<Boolean> callback,
                                              @Local AbilityExecutor.AbilityContext context){
        if(HuntersGates.ID.equals(context.ability().id().getNamespace())
                &&(context.executionModifierUsed()==0||!NativeCastCommits.playerBeforePayment(context)))callback.setReturnValue(true);
    }
}
