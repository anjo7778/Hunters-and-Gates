package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeBoardingRejectionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class NativeBoardingTeleportAckObservationMixin {
    @WrapMethod(method="handleAcceptTeleportPacket")
    private void huntersgates$observeAck(ServerboundAcceptTeleportationPacket packet,Operation<Void> original){
        original.call(packet);
        NativeBoardingRejectionObservation.serverAck(((ServerGamePacketListenerImpl)(Object)this).player,packet.getId());
    }
}
