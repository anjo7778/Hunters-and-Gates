package com.huntersandgates.test.mixin;

import com.huntersandgates.test.CreationFatigueObservation;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe the actual original eligibility result; never resync or spend a resource. */
@Pseudo
@Mixin(targets="com.huntersandgates.society.commerce.NpcArtifactResource",remap=false)
public abstract class CreationArtifactResourceObservationMixin {
    @Inject(method="fatigue",at=@At("RETURN"),require=1)
    private static void hg$observeResourceGate(HunterEntity actor,SocietyHunterProfile profile,CallbackInfoReturnable<Integer> result){
        if(actor!=null&&profile!=null)CreationFatigueObservation.artifactGate(actor,profile,result.getReturnValue());
    }
}
