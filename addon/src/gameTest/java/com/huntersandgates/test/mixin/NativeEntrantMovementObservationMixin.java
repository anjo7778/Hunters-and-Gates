package com.huntersandgates.test.mixin;
import com.huntersandgates.test.NativeEntrantMovementObservation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Two read-only observations; native tick and its position restore execute unchanged. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class NativeEntrantMovementObservationMixin {
    @Shadow public ServerPlayer player;
    @Inject(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;doTick()V"))
    private void hg$beforeOriginalMovement(CallbackInfo callback){NativeEntrantMovementObservation.beforeNativeTick(player);}
    @Inject(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;absMoveTo(DDDFF)V"))
    private void hg$afterOriginalMovement(CallbackInfo callback){NativeEntrantMovementObservation.afterNativeTick(player);}
}
