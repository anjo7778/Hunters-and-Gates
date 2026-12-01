package com.huntersandgates.society.mixin;

import com.huntersandgates.society.commerce.CommerceService;
import com.nexshey.huntersociety.combat.HunterCombatRelationManager;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A funded local security contract is an actual relationship, independent of the native ally-selection UI mode. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.combat.HunterCombatRelationManager",remap=false)
public abstract class CommerceSecurityRelationMixin {
    @Inject(method="isGameplayAlly",at=@At("RETURN"),cancellable=true,remap=false)
    private static void huntersgates$paidGuard(ServerPlayer player,HunterEntity hunter,CallbackInfoReturnable<Boolean> cir){
        if(!cir.getReturnValueZ()&&player!=null&&hunter!=null
                &&!HunterCombatRelationManager.isCombatActive(player,hunter)&&!HunterCombatRelationManager.isCountdownActive(player,hunter)
                &&!HunterCombatRelationManager.isHunterAggressiveToPlayer(player,hunter)&&CommerceService.isPaidGuard(player,hunter))cir.setReturnValue(true);
    }
}
