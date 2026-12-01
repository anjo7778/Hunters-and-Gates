package com.huntersandgates.society.mixin;

import com.huntersandgates.society.civic.CivicService;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same supported legal restrictions reach actual native NPC raid/contract selection. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.data.SocietyHunterProfile",remap=false)
public abstract class CivicHunterAuthorizationMixin {
    @Inject(method="isAvailable()Z",at=@At("RETURN"),cancellable=true)
    private void huntersgates$lawfulAvailability(CallbackInfoReturnable<Boolean> callback) {
        var server=ServerLifecycleHooks.getCurrentServer();
        if(callback.getReturnValueZ() && server!=null && server.isSameThread()
                && !CivicService.authorizeHunter(server,(SocietyHunterProfile)(Object)this)) callback.setReturnValue(false);
    }
    @Inject(method="isAvailableForPublicContract(J)Z",at=@At("RETURN"),cancellable=true)
    private void huntersgates$lawfulContract(long gameTime,CallbackInfoReturnable<Boolean> callback) {
        var server=ServerLifecycleHooks.getCurrentServer();
        if(callback.getReturnValueZ() && server!=null && server.isSameThread()
                && !CivicService.authorizeHunter(server,(SocietyHunterProfile)(Object)this)) callback.setReturnValue(false);
    }
}
