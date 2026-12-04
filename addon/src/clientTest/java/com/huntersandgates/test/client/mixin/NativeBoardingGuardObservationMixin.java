package com.huntersandgates.test.client.mixin;
import com.huntersandgates.test.client.NativeBoardingComponentDiagnostic;
import com.huntersandgates.transport.service.MtrTicketGuard;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=MtrTicketGuard.class,remap=false)
public abstract class NativeBoardingGuardObservationMixin {
    @Inject(method="allowPacket",at=@At("RETURN"))
    private static void hg$observeOriginalResult(ServerPlayer player,String content,CallbackInfoReturnable<Boolean> ci){
        NativeBoardingComponentDiagnostic.guardResult(player,content,ci.getReturnValue());
    }
}
