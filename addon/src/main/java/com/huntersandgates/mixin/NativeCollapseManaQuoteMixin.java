package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.BarrierMageSpellManager"},remap=false)
public abstract class NativeCollapseManaQuoteMixin {
    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method="collapseManaCost(Lnet/minecraft/world/entity/Entity;ILnet/solocraft/util/QTEResult;Lnet/solocraft/util/BarrierMageSpellManager$CollapseContext;)I")
    private static int hg$checkedCollapseQuote(Entity actor,int stage,net.solocraft.util.QTEResult qte,
            @org.spongepowered.asm.mixin.injection.Coerce Object context,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Integer> original){
        return NativeStatProjectionConfig.enabled()?com.huntersandgates.progression.CheckedNativeMana.checkedQuote(()->original.call(actor,stage,qte,context))
                :original.call(actor,stage,qte,context);
    }
}
