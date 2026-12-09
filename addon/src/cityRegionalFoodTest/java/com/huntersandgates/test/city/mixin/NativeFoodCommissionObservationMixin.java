package com.huntersandgates.test.city.mixin;

import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.test.city.NativeRegionalFoodProof;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the original full-layout gate before legitimate native founders
 * occupy their assigned plots. It does not modify any approval or world. */
@Mixin(targets="com.huntersandgates.food.world.FoodDistrictBuilder",remap=false)
public abstract class NativeFoodCommissionObservationMixin {
    @Inject(method="commissioningReady",at=@At("RETURN"))
    private static void hg$observeOriginalApproval(ServerLevel level,FoodDistrictPlan plan,
            CallbackInfoReturnable<FoodDistrictBuilder.Approval> callback){
        NativeRegionalFoodProof.observeOriginalCommissioning(level,plan,callback.getReturnValue());
    }
}
