package com.huntersandgates.transport.service.mixin;

import com.huntersandgates.transport.service.MtrRiderMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional exact-version MTR compatibility; apply before vanilla travel or packets. */
@Mixin(Player.class)
public abstract class MtrPlayerTickMixin {
    @Inject(method="tick", at=@At(value="FIELD", target="Lnet/minecraft/world/entity/player/Player;noPhysics:Z",
            opcode=Opcodes.PUTFIELD, ordinal=0, shift=At.Shift.AFTER), require=1)
    private void huntersgates$keepNativePassengerMode(CallbackInfo callback) {
        if ((Object)this instanceof ServerPlayer player) MtrRiderMode.afterVanillaReset(player);
    }
}
