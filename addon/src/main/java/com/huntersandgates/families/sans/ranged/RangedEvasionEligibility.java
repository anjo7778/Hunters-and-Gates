package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerCatalog;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.skill.HunterSkills;

/** The redesigned learned evasion starts at Beginner. The old alias's Expert
 * stance gate is not the new action's development gate. This read-only rule
 * grants no learning, payment, Authority, readiness, source or movement. */
public final class RangedEvasionEligibility {
    private RangedEvasionEligibility(){}
    public static boolean available(ServerPlayer owner,PowerCatalog.Ability original){
        if(owner==null||original==null||!original.family().equals("sans")||PowerCatalog.get().abilities().get(original.id())!=original)return false;
        var route=RangedLegacyRoutes.route(original.id()).orElse(null);
        if(route==null||route.destination()!=RangedLegacyRoutes.Destination.AUTOMATIC_EVASION)return false;
        return RangedPlayerSessions.ready(owner).filter(ready->ready.current(owner)).isPresent()&&HunterSkills.hasLearned(owner,original.name());
    }
}
