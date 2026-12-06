package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeFerryBoardingObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.phys.AABB;
import org.mtr.client.VehicleRidingMovement;
import org.mtr.data.VehicleExtension;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.render.PositionAndRotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Required pinned MTR caller observation, present only in the rendered-test JAR. */
@Pseudo
@Mixin(targets="org.mtr.render.RenderVehicles",remap=false)
public abstract class NativeFerryRenderObservationMixin {
    @WrapOperation(method="lambda$render$11",at=@At(value="INVOKE",
            target="Lorg/mtr/client/VehicleRidingMovement;startRiding(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;JJJIDDDD)V"),
            require=1,allow=1)
    private static void hg$observeOriginalBoarding(ObjectArrayList<AABB> boxes,long depot,long siding,long vehicle,
            int car,double x,double y,double z,double yaw,Operation<Void> original,
            @Local(argsOnly=true) VehicleExtension body,
            @Local(argsOnly=true,ordinal=1) PositionAndRotation actualCarPose) {
        boolean observing=NativeFerryBoardingObservation.active();
        boolean before=observing&&VehicleRidingMovement.isRiding(vehicle);
        original.call(boxes,depot,siding,vehicle,car,x,y,z,yaw);
        if(observing)NativeFerryBoardingObservation.rendered(body,actualCarPose,boxes,vehicle,car,x,y,z,
                before,VehicleRidingMovement.isRiding(vehicle));
    }
}
