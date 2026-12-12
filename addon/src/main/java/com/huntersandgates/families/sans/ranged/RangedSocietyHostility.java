package com.huntersandgates.families.sans.ranged;

import com.nexshey.huntersociety.combat.HunterCombatRelationManager;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Optional native implementation. The baseline facade calls this class only
 * after the real hunter_society presence check. Never open/confirm a native
 * attack countdown or manufacture self-defense from a target preference. */
final class RangedSocietyHostility {
    private RangedSocietyHostility(){}
    static boolean protectedNative(LivingEntity target){return HunterThreatRules.isProtectedSlrNpc(target);}
    static boolean playerMayTarget(ServerPlayer player,HunterEntity hunter){
        return HunterCombatRelationManager.isCombatActive(player,hunter)
                ||HunterCombatRelationManager.isHunterAggressiveToPlayer(player,hunter);
    }
}
