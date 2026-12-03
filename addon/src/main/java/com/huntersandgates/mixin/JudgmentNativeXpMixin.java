package com.huntersandgates.mixin;

import com.huntersandgates.families.sans.JudgmentHall;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.ICancellableEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Authored trial combat cannot pay the native hunter XP owner, including direct native procedure calls. */
@Mixin(targets="net.solocraft.procedures.XPGainProcedure",remap=false)
public abstract class JudgmentNativeXpMixin {
    @Inject(method="execute(Lnet/neoforged/bus/api/ICancellableEvent;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$excludeTrial(ICancellableEvent event,LevelAccessor world,Entity victim,Entity source,CallbackInfo ci){
        if(JudgmentHall.isTrialEntity(victim))ci.cancel();
    }
}
