package com.huntersandgates.assessment;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** The first contextual evaluation covers only the original Absolute Being
 * Gate. It reads the reported assessment without revising any native value.
 * A match alone is never a ticket, a booking or a victory. */
public final class GateCombatReadiness {
    private GateCombatReadiness() {}

    public static boolean candidate(CompoundTag view,UUID gate){
        return view!=null&&gate!=null&&gate.toString().equals(view.getString("gateKey"))
                &&"the_absolute_being".equals(view.getString("dungeonId"))
                &&"SPECIAL_AUTHORIZATION_REQUIRED".equals(view.getString("soloState"))
                &&view.contains("gateRank",Tag.TAG_INT)&&view.getInt("gateRank")==9
                &&view.contains("hunterRankScore",Tag.TAG_INT)&&view.getInt("hunterRankScore")==6
                &&view.contains("hunterPower",Tag.TAG_LONG)&&view.getLong("hunterPower")>0
                &&flag(view,"valid",true)&&flag(view,"dungeonExpansion",true)
                &&flag(view,"entryCompatibilityReady",true)&&flag(view,"soloPowerRequirement",true)
                &&flag(view,"soloAllowed",false)&&flag(view,"occupied",false)
                &&flag(view,"matchmaking",false)&&flag(view,"playerLobbyActive",false)
                &&flag(view,"playerLobbyMember",false)&&flag(view,"publicPartySelected",false);
    }
    private static boolean flag(CompoundTag view,String key,boolean value){
        return view.contains(key,Tag.TAG_BYTE)&&view.getByte(key)==(value?1:0);
    }
    public static boolean prepared(double hp,double maxHp,double mana,double maxMana,int food){
        // Share the existing between-trial recovery thresholds. Missing, free
        // or inconsistent banks cannot be interpreted as preparedness.
        return Double.isFinite(maxHp)&&Double.isFinite(maxMana)&&hp>0&&hp<=maxHp&&mana>0&&mana<=maxMana
                &&!com.huntersandgates.monarch.MonarchTrialPreparationRules.injured(hp,maxHp)
                &&!com.huntersandgates.monarch.MonarchTrialPreparationRules.lowMana(mana,maxMana)
                &&food>=18&&food<=20;
    }
}
