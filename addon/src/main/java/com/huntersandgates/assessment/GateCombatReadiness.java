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
    /** Explain a fresh restricted decision privately. Never a permit or reservation. */
    public static String advice(CompoundTag view, UUID gate, double hp, double maxHp,
                                double mana, double maxMana, int food) {
        if (!candidate(view, gate)) return "";
        if (prepared(hp,maxHp,mana,maxMana,food))
            return "Your earned Divine counter allows a separate solo challenge request. "
                    + "The Absolute Being can still kill you. To request entry, use /huntergates challenge confirm";
        if (!Double.isFinite(maxHp) || !(hp>0 && hp<=maxHp) || !Double.isFinite(maxMana)
                || !(mana>=0 && mana<=maxMana) || maxMana<=0 || food<0 || food>20)
            return "Your current condition could not be verified for a solo challenge.";
        var missing = new java.util.ArrayList<String>();
        if (com.huntersandgates.monarch.MonarchTrialPreparationRules.injured(hp,maxHp))
            missing.add("80% health");
        if (com.huntersandgates.monarch.MonarchTrialPreparationRules.lowMana(mana,maxMana))
            missing.add("50% mana");
        if (food<18) missing.add("9 full hunger icons");
        return "Before requesting a solo challenge, recover to at least " + String.join(", ",missing)
                + ". Then check /huntergates readiness again.";
    }

    /** Private guidance only. A cooldown is neither a permit nor a new lock. */
    public static String withIronRecovery(String assessment, int rebukeTicks, int formTicks) {
        if (assessment.isBlank() || rebukeTicks<=0 && formTicks<=0) return assessment;
        var timers = new java.util.ArrayList<String>();
        if (rebukeTicks>0) timers.add("Rebuke in " + ((rebukeTicks+19L)/20) + "s");
        if (formTicks>0) timers.add("Manifestation in " + ((formTicks+19L)/20) + "s");
        return assessment + " Consider waiting for " + String.join(" and ", timers) + " before entering.";
    }

    /** Private estimate at normal tick speed. No effect on entry or combat rights. */
    public static String judgmentTimers(int gaster,int bones,int gravity,int shortcut,int evasion){
        var timers=new java.util.ArrayList<String>();
        timer(timers,"Gaster",gaster);
        timer(timers,"Bones",bones);
        timer(timers,"Gravity",gravity);
        timer(timers,"Shortcut",shortcut);
        timer(timers,"Evasion",evasion);
        return timers.isEmpty()?"":"Skills cooling down · "+String.join(" · ",timers);
    }
    private static void timer(java.util.List<String> timers,String name,int ticks){
        if(ticks>0)timers.add(name+" "+((ticks+19L)/20)+"s");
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
