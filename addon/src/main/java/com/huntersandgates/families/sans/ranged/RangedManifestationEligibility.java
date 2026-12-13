package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.platform.PowerCatalog;
import net.minecraft.server.level.ServerPlayer;

/** Current Association combat history or the existing native Job certificate.
 * Neither route changes the other route's saved qualifications. */
public final class RangedManifestationEligibility {
    private RangedManifestationEligibility(){}
    static boolean naturalTier(RangedDevelopmentLimits tier) {
        return switch(tier) {
            case MONARCH,PARTIAL_AUTHORITY,COMPLETE_AUTHORITY,TRANSCENDENT,DIVINE -> true;
            default -> false;
        };
    }
    public static boolean qualified(ServerPlayer player) {
        if(player==null||!player.server.isSameThread())return false;
        if(!JudgmentAwakening.awakened(player))return RangedJobTrial.completedNativeJob(player);
        return !com.huntersandgates.platform.PowerOperations.suppressed(player)
                &&RangedLastJudgmentQualification.natural(player).filter(q->naturalTier(q.tier())).isPresent();
    }
    // The Hall loses its angle and mark bonuses against a qualified holder.
    // A native JOB mirror is also present on a fresh Association entrant.
    static boolean contestsHall(com.huntersandgates.families.sans.JudgmentNativeAccess.View view,
                                boolean association,boolean earned) {
        return view.ownsSans() && view.soulWarden() && !view.selectionPending()
                && (association ? earned : view.nativeFinished());
    }
    public static boolean contestsHall(ServerPlayer player) {
        if(player==null||player.server==null||!player.server.isSameThread()
                ||!RangedPlayerSessions.alreadyReady(player)
                ||com.huntersandgates.platform.PowerOperations.suppressed(player)
                ||com.huntersandgates.tournament.TournamentSuppression.limited(player))return false;
        var view=com.huntersandgates.families.sans.JudgmentNativeAccess.view(player).orElse(null);
        if(view==null)return false;
        boolean association=JudgmentAwakening.registered(player);
        return contestsHall(view,association,association&&JudgmentAwakening.awakened(player)&&qualified(player));
    }
    public static boolean available(ServerPlayer player,PowerCatalog.Ability original){
        return player!=null&&player.server.isSameThread()&&player.isAlive()&&!player.isRemoved()
                &&original!=null&&original.id().equals(RangedManifestationRules.ROOT)&&original.family().equals("sans")
                &&PowerCatalog.get().abilities().get(original.id())==original
                &&RangedJobTrial.adopted(player)&&HunterAdvancements.permits(player,original)
                &&qualified(player);
    }
}
