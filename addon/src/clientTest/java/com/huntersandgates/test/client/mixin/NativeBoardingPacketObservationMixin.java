package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeBoardingRejectionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.packet.PacketRequestResponseBase;
import org.mtr.packet.PacketUpdateVehicleRidingEntities;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The real original native packet entry, enclosing the production admission injection. */
@Mixin(value=PacketRequestResponseBase.class,remap=false,priority=500)
public abstract class NativeBoardingPacketObservationMixin {
    @Shadow @Final private String content;
    @WrapMethod(method="runServer(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/server/level/ServerPlayer;)V")
    private void huntersgates$observePacket(MinecraftServer server,ServerPlayer player,Operation<Void> original){
        NativeBoardingRejectionObservation.packetBegin(player,content,(Object)this instanceof PacketUpdateVehicleRidingEntities);
        try{original.call(server,player);}finally{NativeBoardingRejectionObservation.packetEnd();}
    }
}
