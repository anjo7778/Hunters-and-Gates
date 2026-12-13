package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.test.client.SansRangedClientProof;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.procedures.ManaRegenProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** CI only. Observe the original subscriber around base and passive recovery. */
@Mixin(value=ManaRegenProcedure.class,remap=false)
abstract class NativeSansRecoveryObservationMixin {
    @Inject(method="onPlayerTick",at=@At("HEAD"))
    private static void hg$begin(PlayerTickEvent.Post event,CallbackInfo callback){
        if(event.getEntity() instanceof ServerPlayer p)SansRangedClientProof.nativeRecovery(p,true);
    }
    @Inject(method="onPlayerTick",at=@At("RETURN"))
    private static void hg$end(PlayerTickEvent.Post event,CallbackInfo callback){
        if(event.getEntity() instanceof ServerPlayer p)SansRangedClientProof.nativeRecovery(p,false);
    }
}
