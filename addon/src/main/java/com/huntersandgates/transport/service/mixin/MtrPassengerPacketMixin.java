package com.huntersandgates.transport.service.mixin;
import com.huntersandgates.transport.service.MtrTicketGuard;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.packet.PacketRequestResponseBase;
import org.mtr.packet.PacketUpdateVehicleRidingEntities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=PacketRequestResponseBase.class,remap=false)
public abstract class MtrPassengerPacketMixin {
    @Shadow @Final private String content;
    @Inject(method="runServer",at=@At("HEAD"),cancellable=true)
    private void huntersgates$authenticatePassenger(MinecraftServer server,ServerPlayer player,CallbackInfo callback){
        if((Object)this instanceof PacketUpdateVehicleRidingEntities&&!MtrTicketGuard.allowPacket(player,content))callback.cancel();
    }
}
