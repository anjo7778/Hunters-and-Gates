package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.FireMageSpellManager"},remap=false)
public abstract class NativeCremationManaQuoteMixin {
    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method="cremationManaCost(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;ILnet/solocraft/util/QTEResult;Ljava/util/List;)I")
    private static int hg$checkedCremationQuote(net.minecraft.server.level.ServerLevel level,Entity actor,int stage,
            net.solocraft.util.QTEResult qte,java.util.List<java.util.UUID> targets,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Integer> original){
        return NativeStatProjectionConfig.enabled()?com.huntersandgates.progression.CheckedNativeMana.checkedQuote(()->original.call(level,actor,stage,qte,targets))
                :original.call(level,actor,stage,qte,targets);
    }
}
