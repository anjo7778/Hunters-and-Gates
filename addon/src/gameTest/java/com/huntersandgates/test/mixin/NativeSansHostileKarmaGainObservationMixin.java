package com.huntersandgates.test.mixin;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.test.NativeSansRangedJourneyServer;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Return the one original ledger operation unchanged. Never queries a ledger,
 * reconstructs/consumes a fact or supplies an alternate amount/event. */
@Mixin(value=RangedCombatRuntime.class,remap=false)
abstract class NativeSansHostileKarmaGainObservationMixin {
    @WrapOperation(method="confirmedHostileKarma",at=@At(value="INVOKE",target="Lcom/huntersandgates/families/sans/ranged/RangedKarmaLedger;hostile(Ljava/lang/Object;Ljava/util/UUID;Ljava/util/UUID;DI)D"),remap=false,require=1,expect=1,allow=1)
    private static double huntersgatesTest$actualGain(@Coerce Object ledger,Object target,UUID invocation,UUID event,double lost,int tick,Operation<Double> original,
            @Local(argsOnly=true) RangedHostileDamageObservation.Fact fact){
        double gain=original.call(ledger,target,invocation,event,lost,tick);
        NativeSansRangedJourneyServer.originalHostileKarmaGain(fact,target,invocation,event,lost,tick,gain);return gain;
    }
}
