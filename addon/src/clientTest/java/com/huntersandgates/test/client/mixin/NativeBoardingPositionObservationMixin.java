package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeBoardingRejectionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ClientPacketListener.class)
public abstract class NativeBoardingPositionObservationMixin {
    @WrapMethod(method="handleMovePlayer")
    private void huntersgates$observePosition(ClientboundPlayerPositionPacket packet,Operation<Void> original){
        original.call(packet);
        NativeBoardingRejectionObservation.clientPosition(packet.getId(),packet.getX(),packet.getY(),packet.getZ(),packet.getRelativeArguments().isEmpty());
    }
}
