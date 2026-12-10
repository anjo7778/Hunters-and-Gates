package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeBoardingRejectionObservation;
import com.huntersandgates.transport.service.MtrTicketGuard;
import com.huntersandgates.transport.service.RailInfrastructurePlan;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.mtr.core.data.Vehicle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=MtrTicketGuard.class,remap=false)
public abstract class NativeBoardingGuardObservationMixin {
    @WrapMethod(method="allowPacket")
    private static boolean huntersgates$observeAdmission(ServerPlayer player,String content,Operation<Boolean> original){
        NativeBoardingRejectionObservation.guardBegin(player,content);
        try{
            boolean result=original.call(player,content);
            NativeBoardingRejectionObservation.guardReturn(result);
            return result;
        }finally{NativeBoardingRejectionObservation.guardEnd();}
    }
    @WrapMethod(method="reject")
    private static boolean huntersgates$observeReject(ServerPlayer player,long vehicle,String reason,Operation<Boolean> original){
        NativeBoardingRejectionObservation.reject(player,vehicle,reason);
        return original.call(player,vehicle,reason);
    }
    @WrapOperation(method="reject",at=@At(value="INVOKE",
            target="Lnet/minecraft/server/network/ServerGamePacketListenerImpl;teleport(DDDFF)V"),require=1,allow=1)
    private static void huntersgates$observeCurrentPosition(ServerGamePacketListenerImpl connection,
            double x,double y,double z,float yaw,float pitch,Operation<Void> original){
        NativeBoardingRejectionObservation.correction(connection,x,y,z,yaw,pitch);
        original.call(connection,x,y,z,yaw,pitch);
    }
    @WrapOperation(method="reject",at=@At(value="INVOKE",
            target="Lcom/huntersandgates/transport/service/MtrTicketGuard;exit(Lnet/minecraft/server/level/ServerPlayer;Lorg/mtr/core/data/Vehicle;Lcom/huntersandgates/transport/service/RailInfrastructurePlan$Stop;)Z"),require=1,allow=1)
    private static boolean huntersgates$observeExit(ServerPlayer player,Vehicle vehicle,RailInfrastructurePlan.Stop stop,Operation<Boolean> original){
        NativeBoardingRejectionObservation.exitCalled(player);
        return original.call(player,vehicle,stop);
    }
}
