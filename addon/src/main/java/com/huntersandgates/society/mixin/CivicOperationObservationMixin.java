package com.huntersandgates.society.mixin;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicService;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Public news consumes a committed native operation; it never resolves a raid itself. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.HunterSocietySavedData", remap = false)
public abstract class CivicOperationObservationMixin {
    @Inject(method = "recordOperation(Lcom/nexshey/huntersociety/data/GuildOperationRecord;)V", at = @At("RETURN"))
    private void huntersgates$observeCommittedOperation(GuildOperationRecord operation, CallbackInfo callback) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread() && (Object) this == SocietyServices.nativeData(server))
            CivicService.operationRecorded(server, operation);
    }
}
