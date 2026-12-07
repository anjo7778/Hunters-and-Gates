package com.huntersandgates.society.mixin;

import com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds verified private danger to the existing native retreat decision, without owning movement. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.combat.HunterCombatMovementManager",remap=false)
public abstract class HunterCombatMovementIntelligenceMixin {
    @Inject(method="shouldRetreat",at=@At("RETURN"),cancellable=true,require=1)
    private static void huntersgates$rememberDanger(HunterEntity hunter,SocietyHunterProfile profile,@Coerce Object team,
            CallbackInfoReturnable<Boolean> callback){
        if(!callback.getReturnValue()&&NativeHunterIntelligence.shouldWithdraw(hunter,profile))callback.setReturnValue(true);
    }
}
