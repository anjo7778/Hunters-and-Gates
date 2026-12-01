package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeSquadClientProbe;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test JAR only: observe committed native resources before a later tick can regenerate them. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.combat.HunterCombatAIManager",remap=false,priority=500)
public abstract class HunterCombatResourceObservationMixin {
    @Inject(method="tickEntity",at=@At("RETURN"),remap=false,require=1)
    private static void huntersgatesTest$nativeResources(HunterEntity hunter,CallbackInfo callback){
        NativeSquadClientProbe.nativeDecisionReturned(hunter);
    }
}
