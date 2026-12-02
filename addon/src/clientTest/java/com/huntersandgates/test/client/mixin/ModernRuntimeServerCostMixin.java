package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.ModernRuntimeCostProbe;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class ModernRuntimeServerCostMixin {
    @Inject(method = "tickServer(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"))
    private void hg$beginNativeTick(BooleanSupplier available, CallbackInfo ci) {
        ModernRuntimeCostProbe.beginTick((MinecraftServer) (Object) this);
    }
    @Inject(method = "tickServer(Ljava/util/function/BooleanSupplier;)V", at = @At("RETURN"))
    private void hg$endNativeTick(BooleanSupplier available, CallbackInfo ci) {
        ModernRuntimeCostProbe.endTick((MinecraftServer) (Object) this);
    }
}
