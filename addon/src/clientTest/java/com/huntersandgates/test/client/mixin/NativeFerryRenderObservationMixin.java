package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeFerryBoardingObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.mtr.client.VehicleRidingMovement;
import org.mtr.data.VehicleExtension;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.render.PositionAndRotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Required pinned MTR caller observation, present only in the rendered-test JAR. */
@Pseudo
@Mixin(targets="org.mtr.render.RenderVehicles",remap=false)
public abstract class NativeFerryRenderObservationMixin {
    @Inject(method="render(JLnet/minecraft/world/phys/Vec3;)V",at=@At("HEAD"),require=1,allow=1)
    private static void hg$beginOriginalRenderPass(long elapsedMillis,Vec3 cameraOffset,CallbackInfo callback) {
        NativeFerryBoardingObservation.beginRenderPass();
    }
    // Pinned returns: missing world/player and the completed vehicle loop.
    @Inject(method="render(JLnet/minecraft/world/phys/Vec3;)V",at=@At("RETURN"),require=2,allow=2)
    private static void hg$finishOriginalRenderPass(long elapsedMillis,Vec3 cameraOffset,CallbackInfo callback) {
        NativeFerryBoardingObservation.finishRenderPass();
    }
    @WrapOperation(method="lambda$render$11",at=@At(value="INVOKE",
            target="Lorg/mtr/client/VehicleRidingMovement;startRiding(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;JJJIDDDD)V"),
            require=1,allow=1)
    private static void hg$observeOriginalBoarding(ObjectArrayList<AABB> boxes,long depot,long siding,long vehicle,
            int car,double x,double y,double z,double yaw,Operation<Void> original,
            @Local(argsOnly=true) VehicleExtension body,
            @Local(argsOnly=true,ordinal=1) PositionAndRotation actualCarPose,
            @Local(argsOnly=true) LocalPlayer nativePlayer) {
        boolean observing=NativeFerryBoardingObservation.active();
        boolean before=observing&&VehicleRidingMovement.isRiding(vehicle);
        // Pinned lambda reads this player's position for its local tuple and
        // does not move an unmounted player before this call. Copy it before
        // the original mount can change state; do not validate riding offsets.
        Vec3 worldBefore=observing?nativePlayer.position():null;
        boolean tupleApplicable=observing&&VehicleRidingMovement.isRiding(0)
                &&!nativePlayer.isPassenger()&&!nativePlayer.isSpectator();
        original.call(boxes,depot,siding,vehicle,car,x,y,z,yaw);
        if(observing)NativeFerryBoardingObservation.rendered(body,actualCarPose,boxes,vehicle,car,x,y,z,
                worldBefore,tupleApplicable,before,VehicleRidingMovement.isRiding(vehicle));
    }
}
