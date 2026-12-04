package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.ManaHeartItem;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/**
 * The native NPC combat resource is 0..100 fatigue, not the player's MP.
 * Restore 15% of that existing capacity, never invent player mana or reset skills.
 */
final class NpcArtifactResource {
    static final int RESTORE_POINTS=(int)Math.round(100*ManaHeartItem.FRACTION);
    private static int fatigue(HunterEntity actor,SocietyHunterProfile profile){
        if(actor==null||profile==null||!NpcArtifactUse.eligible(actor)||actor.isNoAi()
                ||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested
                ||!actor.getUUID().equals(profile.presenceEntityId))return -1;
        var data=HunterSocietySavedData.get(level.getServer().overworld());
        if(HunterPresenceManager.profileFor(data,actor)!=profile)return -1;
        var tag=actor.getPersistentData();
        if(!tag.getBoolean(HunterCombatAIManager.TAG_AI_INITIALIZED)
                ||!tag.contains(HunterCombatAIManager.TAG_FATIGUE,Tag.TAG_INT))return -1;
        int current=tag.getInt(HunterCombatAIManager.TAG_FATIGUE);
        // Native profile and physical value must agree. Do not overwrite an
        // unresolved initialization, save, native resource edit or mode change.
        return current>=0&&current<=100&&profile.combatFatigue==current?current:-1;
    }
    static boolean initialized(HunterEntity actor,SocietyHunterProfile profile){return fatigue(actor,profile)>=0;}
    static double urgency(HunterEntity actor,SocietyHunterProfile profile,LivingEntity target){
        int current=fatigue(actor,profile);
        return current>=60&&NpcArtifactCombat.validTarget(actor,target)?45+current/100D:0;
    }
    static boolean restore(HunterEntity actor,SocietyHunterProfile profile,LivingEntity target){
        if(urgency(actor,profile,target)<=0)return false;
        int current=fatigue(actor,profile);
        if(current<RESTORE_POINTS)return false;
        int next=current-RESTORE_POINTS;
        actor.getPersistentData().putInt(HunterCombatAIManager.TAG_FATIGUE,next);
        profile.combatFatigue=next;
        HunterSocietySavedData.get(actor.getServer().overworld()).setDirty();
        return true;
    }
    private NpcArtifactResource(){}
}
