package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.families.sans.JudgmentNativeAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Passive Job Change defense against Sans gravity and Verdict only.
 * No global damage hook, effect cancellation, attribute edit or stored flag.
 * Recheck the actual recipient at delivery, including each separate impulse. */
public final class RangedSovereignResistance {
    private RangedSovereignResistance(){}
    public static boolean active(LivingEntity body){
        return body instanceof ServerPlayer player&&RangedPlayerSessions.alreadyReady(player)
                &&!com.huntersandgates.platform.PowerOperations.suppressed(player)
                &&!com.huntersandgates.tournament.TournamentSuppression.limited(player)
                &&JudgmentNativeAccess.view(player).filter(view->view.ownsSans()&&view.soulWarden()
                        &&(view.nativeFinished()||JudgmentAwakening.awakened(player)
                            &&JudgmentDevelopment.current(player).ordinal()>=RangedDevelopmentLimits.MONARCH.ordinal())
                        &&!view.selectionPending()).isPresent();
    }
    // Provisional basic resistance. Apply once to the additional paid effect,
    // never to existing velocity, fall damage or the original mana receipt.
    static double soulReceived(LivingEntity body){
        if(!(body instanceof ServerPlayer player)||!active(player))return 1;
        return RangedManifestIntensity.soulReceived(RangedCombatRuntime.paidManifestIntensity(player));
    }
    static double receivedFraction(LivingEntity body){
        if(!(body instanceof ServerPlayer player)||!active(player))return 1;
        // One combined reduction, never a second multiplicative modifier.
        return RangedManifestIntensity.receivedFraction(RangedCombatRuntime.paidManifestIntensity(player));
    }
}
