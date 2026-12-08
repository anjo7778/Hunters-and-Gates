package com.huntersandgates.mixin;

import com.huntersandgates.platform.PowerRuntime;
import net.minecraft.world.entity.monster.Monster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Legitimate finite summons are not natural vanilla intruders in a dungeon. */
@Pseudo
@Mixin(targets="fr.saruki.slrdungeons.dungeon.DungeonPurityHandler",remap=false)
public abstract class OwnedSummonPurityMixin {
    @Inject(method="trespasser",at=@At("HEAD"),cancellable=true)
    private static void huntersgates$ownedBody(Monster body,CallbackInfoReturnable<Boolean> callback) {
        if(PowerRuntime.isLiveOwnedSummon(body))callback.setReturnValue(false);
    }
}
