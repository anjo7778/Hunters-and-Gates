package com.huntersandgates.test.mixin;

import com.huntersandgates.families.sans.ranged.RangedHostileDamageObservation;
import com.huntersandgates.test.NativeSansRangedJourneyServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read-only original completion boundary; never changes the native result,
 * scope validity, damage, Karma or its one-use evidence. */
@Mixin(value=RangedHostileDamageObservation.class,remap=false)
abstract class NativeSansHostileKarmaScopeObservationMixin {
    @Inject(method="complete",at=@At("HEAD"),remap=false,require=1,expect=1,allow=1)
    private static void huntersgatesTest$nativeScope(RangedHostileDamageObservation.Scope scope,boolean accepted,CallbackInfo ci){
        NativeSansRangedJourneyServer.originalHostileKarmaScope(scope,accepted);
    }
}
