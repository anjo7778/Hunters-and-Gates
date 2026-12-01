package com.huntersandgates.mixin;

import com.huntersandgates.platform.PowerOperations;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla resets noPhysics at tick entry; apply the short lease before travel. */
@Mixin(Player.class)
public abstract class PlayerPhaseMixin {
    @Inject(method="aiStep",at=@At("HEAD"))
    private void huntersgates$phaseBeforeTravel(CallbackInfo ci){
        Player player=(Player)(Object)this;
        if(PowerOperations.phasing(player))player.noPhysics=true;
    }
}
