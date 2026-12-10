package com.huntersandgates.test.mixin;

import com.huntersandgates.test.CityFacilityNativeProbe;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Development fixture only. Never replaces, cancels or retries native admission. */
@Mixin(value=CityProviderServer.class,remap=false)
public abstract class CityFacilityPreparationTestMixin {
    @Inject(method="admit",at=@At("HEAD"),require=1)
    private static void hg$prepareNativeFixtureBeforeItsOwner(ServerLevel level,CallbackInfoReturnable<?> callback){
        CityFacilityNativeProbe.prepareBeforeAdmission(level);
    }
}
