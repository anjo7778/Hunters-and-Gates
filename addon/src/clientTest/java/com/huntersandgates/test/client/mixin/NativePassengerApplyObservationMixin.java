package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativePassengerAdmissionObservation;
import org.mtr.core.generated.operation.UpdateVehicleRidingEntitiesSchema;
import org.mtr.core.operation.UpdateVehicleRidingEntities;
import org.mtr.core.simulation.Simulator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The simulator still runs its original update once and owns every passenger state change. */
@Mixin(value=UpdateVehicleRidingEntities.class,remap=false)
public abstract class NativePassengerApplyObservationMixin extends UpdateVehicleRidingEntitiesSchema {
    protected NativePassengerApplyObservationMixin(long siding,long vehicle){super(siding,vehicle);}

    @Inject(method="update",at=@At("HEAD"),require=1,allow=1)
    private void hg$beforeNativeApply(Simulator simulator,CallbackInfoReturnable<UpdateVehicleRidingEntities> callback){
        NativePassengerAdmissionObservation.nativeApply("native_apply_begin",simulator,sidingId,vehicleId,ridingEntities,false);
    }

    @Inject(method="update",at=@At("RETURN"),require=1,allow=2)
    private void hg$afterNativeApply(Simulator simulator,CallbackInfoReturnable<UpdateVehicleRidingEntities> callback){
        NativePassengerAdmissionObservation.nativeApply("native_apply_return",simulator,sidingId,vehicleId,ridingEntities,callback.getReturnValue()!=null);
    }
}
