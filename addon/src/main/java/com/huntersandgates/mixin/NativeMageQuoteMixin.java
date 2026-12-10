package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.ArcaneMageSpellManager","net.solocraft.util.BarrierMageSpellManager","net.solocraft.util.CurseMageSpellManager","net.solocraft.util.FireMageSpellManager","net.solocraft.util.StormMageSpellManager"},remap=false)
public abstract class NativeMageQuoteMixin {
    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method="manaCost(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;ILnet/solocraft/util/QTEResult;)I")
    private static int hg$checkedSpellQuote(Entity actor,String skill,int stage,net.solocraft.util.QTEResult qte,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Integer> original){
        return NativeStatProjectionConfig.enabled()?com.huntersandgates.progression.CheckedNativeMana.checkedQuote(()->original.call(actor,skill,stage,qte))
                :original.call(actor,skill,stage,qte);
    }
}
