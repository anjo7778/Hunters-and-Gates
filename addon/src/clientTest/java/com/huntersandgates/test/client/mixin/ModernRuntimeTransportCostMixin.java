package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.ModernRuntimeCostProbe;
import com.huntersandgates.transport.service.TransportService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TransportService.class, remap = false)
public abstract class ModernRuntimeTransportCostMixin {
    @Inject(method = "advance", at = @At("HEAD"))
    private static void hg$beginRealAdvance(MinecraftServer server, HunterSocietySavedData data, long societyCycle, int budget, CallbackInfo ci) {
        ModernRuntimeCostProbe.beginAdvance(server, data, budget);
    }
    @Inject(method = "advance", at = @At("RETURN"))
    private static void hg$endRealAdvance(MinecraftServer server, HunterSocietySavedData data, long societyCycle, int budget, CallbackInfo ci) {
        ModernRuntimeCostProbe.endAdvance(server);
    }
}
