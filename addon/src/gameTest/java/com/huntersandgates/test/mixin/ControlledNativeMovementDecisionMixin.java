package com.huntersandgates.test.mixin;

import com.huntersandgates.test.ControlledNativeDecisionScope;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.combat.HunterCombatMovementManager",remap=false,priority=2000)
public abstract class ControlledNativeMovementDecisionMixin {
    @Inject(method="tick(Lnet/solocraft/entity/HunterEntity;)V",at=@At("HEAD"),cancellable=true,require=1)
    private static void hg$controlledEffect(HunterEntity actor,CallbackInfo callback){
        if(ControlledNativeDecisionScope.held(actor))callback.cancel();
    }
}
