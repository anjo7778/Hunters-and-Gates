package com.huntersandgates.integration.hunterlife.mixin;

import com.huntersandgates.integration.hunterlife.HunterLifeDutyBridge;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.hunterbond.HunterBondSquad309", remap = false)
public abstract class HunterLifeSquadMixin {
    @Inject(method = "tick(Ljava/lang/Object;Ljava/lang/Object;)V", at = @At("HEAD"), cancellable = true, require = 1)
    private static void hg$dutyOwnsSquadMovement(Object entity, Object data, CallbackInfo ci) {
        if (entity instanceof Entity value && HunterLifeDutyBridge.committed(value)) ci.cancel();
    }
}
