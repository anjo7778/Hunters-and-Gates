package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativePaymentGuard;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.solocraft.util.ArcaneMageSpellManager","net.solocraft.util.BarrierMageSpellManager","net.solocraft.util.CurseMageSpellManager","net.solocraft.util.FireMageSpellManager","net.solocraft.util.StormMageSpellManager"},remap=false)
public abstract class NativeMagePaymentMixin {
    @Inject(method="cast(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;Lnet/solocraft/util/QTEResult;)Z",
            at=@At(value="FIELD",target="Lnet/solocraft/network/SololevelingModVariables$PlayerVariables;MP:D",opcode=org.objectweb.asm.Opcodes.GETFIELD),
            cancellable=true,require=1,allow=1)
    private static void hg$checkedSpellPayment(Entity actor,String skill,net.solocraft.util.QTEResult qte,
            CallbackInfoReturnable<Boolean> result,@com.llamalad7.mixinextras.sugar.Local(name="cost")int cost){
        // The pinned native Flame Weaving basic attack deliberately costs zero
        // MP and still owns its cooldown/recovery delay. Zero is a valid quote;
        // -1 is the checked overflow sentinel. The same original-bank/stat
        // guard remains mandatory even when the native debit is zero.
        if(NativeStatProjectionConfig.enabled()&&(cost<0||!NativePaymentGuard.payable(actor,cost)))result.setReturnValue(false);
    }
}
