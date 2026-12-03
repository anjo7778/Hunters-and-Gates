package com.huntersandgates.test.client.mixin;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.test.client.NativeSquadClientProbe;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Read-only, test JAR only. Observe a paid action before native periodic recovery. */
@Mixin(value=NativeSocietyPowerBridge.class,remap=false)
public abstract class CustomPowerResourceObservationMixin {
    @Inject(method="performCast",at=@At("HEAD"),require=1)
    private static void huntersgatesTest$beforeCustom(HunterEntity hunter,PowerCatalog.Ability ability,CallbackInfoReturnable<Boolean> callback){
        NativeSquadClientProbe.customCastEntered(hunter,ability);
    }
    @Inject(method="performCast",at=@At("RETURN"),require=1)
    private static void huntersgatesTest$afterCustom(HunterEntity hunter,PowerCatalog.Ability ability,CallbackInfoReturnable<Boolean> callback){
        NativeSquadClientProbe.customCastReturned(hunter,ability,callback.getReturnValue());
    }
}
