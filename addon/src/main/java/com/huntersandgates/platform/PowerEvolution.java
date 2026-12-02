package com.huntersandgates.platform;

import com.huntersandgates.integration.NativeHunterAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.network.SololevelingModVariables;

/** Individual mastery unlocks techniques; legacy Authority retains its native System/level gate. */
public final class PowerEvolution {
    public static final int AUTHORITY_NATIVE_LEVEL=100;
    private PowerEvolution() {}
    public static boolean playerOnly(PowerCatalog.Ability ability){
        return ability!=null&&com.huntersandgates.families.sans.ColossusSkillRules.ID.equals(ability.id());
    }
    public static boolean canUse(LivingEntity actor,PowerCatalog.Ability ability){
        if(ability==null)return false;
        if(playerOnly(ability))return actor instanceof ServerPlayer
                &&com.huntersandgates.families.sans.ColossusSkillRules.eligible(true,NativeHunterAccess.level(actor),
                com.huntersandgates.progression.PowerProgression.earned(actor,"sans").ordinal()
                        >=com.huntersandgates.policy.PowerMastery.ADVANCED.ordinal());
        if(!ability.tier().equals("authority"))return ability.tier().equals("awakening")
                ||com.huntersandgates.progression.PowerProgression.effective(actor,ability.family()).ordinal()>=ability.requiredMastery().ordinal()
                ||com.huntersandgates.progression.PowerProgression.legacyAbility(actor,ability.id());
        if(!(actor instanceof ServerPlayer player)||!NativeHunterAccess.isSystemPlayer(player))return false;
        var state=player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        return state!=null&&state.isPresent()&&Double.isFinite(state.get().Level)&&state.get().Level>=AUTHORITY_NATIVE_LEVEL;
    }
}
