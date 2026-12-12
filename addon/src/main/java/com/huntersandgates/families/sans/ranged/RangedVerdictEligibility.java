package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.AuthorityLedger;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterSkills;

/** The completed original achievement portfolio is the entitlement. A saved
 * wheel selection, old ultimate or fragment stage cannot replace it. */
public final class RangedVerdictEligibility {
    private RangedVerdictEligibility(){}
    public static boolean available(ServerPlayer owner,PowerCatalog.Ability original){
        if(owner==null||owner.server==null||!owner.server.isSameThread()||!owner.isAlive()||owner.isRemoved()
                ||owner.isCreative()||owner.isSpectator()||owner.isInvulnerable()||owner.noPhysics||HunterMana.isFree(owner)
                ||original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original)return false;
        var route=RangedLegacyRoutes.route(original.id()).orElse(null);
        return route!=null&&route.destination()==RangedLegacyRoutes.Destination.FINAL_VERDICT
                &&(original.id().equals(route.destination().canonicalRoot)||HunterSkills.hasLearned(owner,original.name()))
                &&HunterAdvancements.permits(owner,original)
                &&RangedLastJudgmentQualification.earnedStage(owner).filter(s->s==AuthorityLedger.Stage.COMPLETE).isPresent();
    }
}
