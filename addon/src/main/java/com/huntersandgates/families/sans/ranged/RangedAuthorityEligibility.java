package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.platform.PowerCatalog;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.skill.HunterSkills;

/** Original class/Job plus the private returned Last Judge inheritance. A
 * saved wheel choice, old alias, level or fragment is never that certificate. */
public final class RangedAuthorityEligibility {
    private RangedAuthorityEligibility(){}
    public static boolean available(ServerPlayer player,PowerCatalog.Ability original){
        if(player==null||!player.server.isSameThread()||!player.isAlive()||player.isRemoved()
                ||original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original)
            return false;
        var mode=RangedAuthorityRules.mode(original.id()).orElse(null);
        return mode!=null&&(original.id().equals(mode.destination.canonicalRoot)||HunterSkills.hasLearned(player,original.name()))
                &&HunterAdvancements.permits(player,original)&&RangedLastJudgmentQualification.hasInitialAuthority(player);
    }
}
