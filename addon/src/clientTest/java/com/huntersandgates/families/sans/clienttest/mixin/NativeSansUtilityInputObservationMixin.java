package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.ranged.RangedPlayerControls;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test-only read observations. Original intent and feedback execute unchanged. */
@Mixin(value=RangedPlayerControls.class,remap=false)
public abstract class NativeSansUtilityInputObservationMixin {
    @Inject(method="intent",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgatesTest$intentBefore(ServerPlayer p,MonarchInputArbiter.Intent intent,CallbackInfo ci){
        com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalUtilityIntent(p,intent,true);
    }
    @Inject(method="intent",at=@At("RETURN"),remap=false,require=1)
    private static void huntersgatesTest$intentAfter(ServerPlayer p,MonarchInputArbiter.Intent intent,CallbackInfo ci){
        com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalUtilityIntent(p,intent,false);
    }
    @Inject(method="feedback",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgatesTest$feedback(ServerPlayer p,String reason,CallbackInfo ci){
        com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalUtilityFeedback(p,reason);
    }
}
