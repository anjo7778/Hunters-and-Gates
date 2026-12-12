package com.huntersandgates.test.mixin;

import com.huntersandgates.families.sans.ranged.RangedHostileDamageObservation;
import com.huntersandgates.test.NativeSansRangedJourneyServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Read-only original completion boundary; never changes the native result,
 * scope validity, damage, Karma or its one-use evidence. */
@Mixin(value=RangedHostileDamageObservation.class,remap=false)
abstract class NativeSansHostileKarmaScopeObservationMixin {
    @Inject(method="complete",at=@At("HEAD"),remap=false,require=1,expect=1,allow=1)
    private static void huntersgatesTest$nativeScope(RangedHostileDamageObservation.Scope scope,boolean accepted,CallbackInfo ci){
        NativeSansRangedJourneyServer.originalHostileKarmaScope(scope,accepted);
    }
    @Inject(method="beginNativeConversion",at=@At("HEAD"),remap=false,require=1,expect=1,allow=1)
    private static void huntersgatesTest$externalEntry(net.neoforged.bus.api.ICancellableEvent event,net.minecraft.world.level.LevelAccessor world,
            net.minecraft.world.damagesource.DamageSource source,net.minecraft.world.entity.Entity victim,net.minecraft.world.entity.Entity attacker,
            net.minecraft.world.damagesource.DamageSource converted,float amount,CallbackInfoReturnable<RangedHostileDamageObservation.Conversion> ci){
        NativeSansRangedJourneyServer.originalConversionExternalEntryProbe(event,world,source,victim,attacker,converted,amount);
    }
}
