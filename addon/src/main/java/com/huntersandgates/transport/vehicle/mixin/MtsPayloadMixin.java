package com.huntersandgates.transport.vehicle.mixin;

import com.huntersandgates.transport.vehicle.MtsPacketGuard;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserve the real connection sender before native MTS dispatch drops that identity. */
@Mixin(targets="mcinterface1211.InterfacePacket$WrapperPayload",remap=false)
public abstract class MtsPayloadMixin {
    @Inject(method="handle(Lmcinterface1211/InterfacePacket$WrapperPayload;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",
            at=@At("HEAD"),cancellable=true)
    private static void hg$authenticate(@Coerce Object payload,IPayloadContext context,CallbackInfo callback){
        if(!context.flow().isServerbound())return;
        var packet=((MtsPayloadAccess)payload).hg$packet();
        if(!MtsPacketGuard.guards(packet))return;
        callback.cancel();
        if(context.player() instanceof ServerPlayer sender)
            context.enqueueWork(()->MtsPacketGuard.handle(sender,packet));
    }
}
