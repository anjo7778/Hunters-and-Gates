package com.huntersandgates.test.client.mixin;
import com.huntersandgates.test.client.NativeBoardingComponentDiagnostic;
import net.minecraft.world.phys.AABB;
import org.mtr.client.GangwayMovementPositions;
import org.mtr.client.VehicleRidingMovement;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectBooleanImmutablePair;
import org.mtr.render.PositionAndRotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(value=VehicleRidingMovement.class,remap=false)
public abstract class NativeBoardingMovementObservationMixin {
    @Inject(method="startRiding",at=@At("HEAD")) private static void hg$mountBefore(CallbackInfo ci){NativeBoardingComponentDiagnostic.mountBefore();}
    @Inject(method="startRiding",at=@At("RETURN")) private static void hg$mountAfter(CallbackInfo ci){NativeBoardingComponentDiagnostic.mountAfter();}
    @Inject(method="movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V",at=@At("HEAD"))
    private static void hg$moveBefore(long elapsed,long vehicle,int car,ObjectArrayList<ObjectBooleanImmutablePair<AABB>> floors,
            GangwayMovementPositions first,GangwayMovementPositions middle,GangwayMovementPositions last,PositionAndRotation pose,CallbackInfo ci){
        NativeBoardingComponentDiagnostic.moveBefore(elapsed,vehicle,car);
    }
    @Inject(method="movePlayer(JJILorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/client/GangwayMovementPositions;Lorg/mtr/render/PositionAndRotation;)V",at=@At("RETURN")) private static void hg$moveAfter(CallbackInfo ci){NativeBoardingComponentDiagnostic.moveAfter();}
    @Inject(method="sendUpdate(Z)V",at=@At(value="INVOKE",target="Lorg/mtr/registry/RegistryClient;sendPacketToServer(Lorg/mtr/packet/PacketHandler;)V",shift=At.Shift.AFTER))
    private static void hg$originalPacketReturned(boolean dismount,CallbackInfo ci){NativeBoardingComponentDiagnostic.packetSent(dismount);}
}
