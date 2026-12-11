package com.huntersandgates.progression;

import net.minecraft.world.entity.Entity;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.ManaRules;
import net.solocraft.util.TemporaryStatBonusManager;

/** Checks the existing MP capability; owns no resource or progression state. */
public final class NativePaymentGuard {
    private NativePaymentGuard(){}
    public static boolean safeAttempt(Entity actor,double amount,double tolerance){
        if(actor==null||!Double.isFinite(amount)||amount<0)return false;
        if(ManaRules.isFree(actor))return true;
        var state=actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null);
        return state!=null&&NativeStatProjectionConfig.validStat(state.Intelligence)
                &&NativeStatProjectionConfig.validStat(TemporaryStatBonusManager.effectiveIntelligence(actor))
                &&CheckedNativeMana.safeAttempt(state.MP,amount,tolerance);
    }
    public static boolean payable(Entity actor,int amount){
        if(actor==null||amount<0)return false;
        return safeAttempt(actor,amount,1e-6)&&(ManaRules.isFree(actor)
                ||CheckedNativeMana.payable(ManaRules.currentMana(actor),amount));
    }
}
