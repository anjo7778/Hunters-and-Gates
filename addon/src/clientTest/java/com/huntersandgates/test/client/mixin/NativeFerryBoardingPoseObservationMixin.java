package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeFerryBoardingPoseObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleCar;
import org.mtr.data.VehicleExtension;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectObjectImmutablePair;
import org.mtr.render.RenderVehicles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observes exactly one original call; the returned sample and elapsed argument are unchanged. */
@Mixin(value=RenderVehicles.class,remap=false)
public abstract class NativeFerryBoardingPoseObservationMixin {
    @WrapOperation(method="lambda$render$13",at=@At(value="INVOKE",
            target="Lorg/mtr/data/VehicleExtension;getSmoothedVehicleCarsAndPositions(J)Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;"),
            require=1,allow=1)
    private static ObjectArrayList<ObjectObjectImmutablePair<VehicleCar,ObjectArrayList<Vehicle.BogiePosition>>>
            hg$observeOriginalFerryPose(VehicleExtension vehicle,long elapsedMillis,
            Operation<ObjectArrayList<ObjectObjectImmutablePair<VehicleCar,ObjectArrayList<Vehicle.BogiePosition>>>> original) {
        var result=original.call(vehicle,elapsedMillis);
        NativeFerryBoardingPoseObservation.capture(vehicle,elapsedMillis,result);
        return result;
    }
}
