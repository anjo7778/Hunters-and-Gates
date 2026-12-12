package com.huntersandgates.test.mixin;

import com.huntersandgates.families.sans.ranged.RangedGasterController;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.test.NativeSansRangedJourneyServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read-only observations of the original paid source call. No cancellation,
 * redirect, source tick invocation, native inputs or production registration. */
@Mixin(value=RangedGasterController.class,remap=false)
abstract class NativeSansGasterTickObservationMixin {
    @Inject(method="serverTick",at=@At("HEAD"),require=1,expect=1,allow=1)
    private void huntersgates$originalGasterBefore(FamilyExecution execution,int age,CallbackInfo callback){
        NativeSansRangedJourneyServer.originalJobGasterTick((RangedGasterController)(Object)this,true);
    }
    @Inject(method="serverTick",at=@At("RETURN"),require=1)
    private void huntersgates$originalGasterAfter(FamilyExecution execution,int age,CallbackInfo callback){
        NativeSansRangedJourneyServer.originalJobGasterTick((RangedGasterController)(Object)this,false);
    }
}
