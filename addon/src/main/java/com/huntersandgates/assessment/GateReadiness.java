package com.huntersandgates.assessment;

import com.huntersandgates.monarch.MonarchTrialPreparationRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Personal advice for a nearby, accessible Gate. No writes to the Gate,
 * civic permissions or native snapshot. Never infer a hidden enemy rating. */
public final class GateReadiness {
    private GateReadiness() {}

    public static List<String> describe(CompoundTag snapshot, double hp, double maxHp,
                                        double mana, double maxMana, boolean returnedDivine) {
        return describe(snapshot,hp,maxHp,mana,maxMana,returnedDivine,false);
    }

    public static List<String> describe(CompoundTag snapshot, double hp, double maxHp,
                                        double mana, double maxMana, boolean returnedDivine,
                                        boolean partyAccess) {
        return describe(snapshot,hp,maxHp,mana,maxMana,returnedDivine,partyAccess,false);
    }

    public static List<String> describe(CompoundTag snapshot,double hp,double maxHp,double mana,
                                        double maxMana,boolean returnedDivine,boolean partyAccess,boolean association) {
        if (snapshot==null || !snapshot.contains("valid",Tag.TAG_BYTE) || snapshot.getByte("valid")!=1
                || !snapshot.contains("hunterPower",Tag.TAG_LONG) || snapshot.getLong("hunterPower")<0
                || !flag(snapshot,"soloAllowed") || !flag(snapshot,"soloPowerRequirement"))
            return List.of("No current solo assessment. Check the Gate menu.");
        long power=snapshot.getLong("hunterPower");
        String band=ComparativePower.of(power).possibleBands().stream().findFirst()
                .map(Enum::name).orElse("unrated");
        var lines=new ArrayList<String>();
        lines.add("Your native power is "+power+" (provisional band "+band+"). Your licence is separate.");
        if ("PROVISIONAL".equals(snapshot.getString("assessmentState")))
            lines.add("The Gate rating is provisional. Prepare for unseen threats.");
        if (snapshot.contains("entryCompatibilityReady") && (!flag(snapshot,"entryCompatibilityReady")
                || !snapshot.getBoolean("entryCompatibilityReady"))) {
            lines.add("Gate entry is unavailable. Check the Gate menu for compatibility.");
        } else if (snapshot.contains("occupied") && (!flag(snapshot,"occupied") || snapshot.getBoolean("occupied"))) {
            lines.add("Solo entry is unavailable. Check the current raid and its joining rules.");
        } else if (!snapshot.getBoolean("soloAllowed")) {
            lines.add("Standard solo entry is unavailable.");
            if (partyAccess) addPartyAdvice(snapshot,lines);
            if (!association && flag(snapshot,"soloPermitAvailable") && snapshot.getBoolean("soloPermitAvailable")
                    && flag(snapshot,"soloPermitAffordable") && snapshot.contains("soloPermitCost",Tag.TAG_LONG)
                    && snapshot.getLong("soloPermitCost")>0) {
                lines.add("The listed solo permit costs "+snapshot.getLong("soloPermitCost")+" gold."
                        +(snapshot.getBoolean("soloPermitAffordable")?" Confirm eligibility at the Gate."
                                :" You cannot currently afford it."));
            }
        }
        else if (association)
            lines.add(snapshot.getBoolean("soloPowerRequirement")?"Native combat check passed. Association approval is separate."
                    :"Native solo readiness cannot be verified while power checks are disabled.");
        else if (!snapshot.getBoolean("soloPowerRequirement"))
            lines.add("Solo power checks are disabled. Judge the encounter before entering.");
        else lines.add("The solo check passed. Confirm costs and entry at the Gate.");
        if (!Double.isFinite(hp) || !Double.isFinite(maxHp) || maxHp<=0 || hp<=0
                || !Double.isFinite(mana) || !Double.isFinite(maxMana) || maxMana<=0 || mana<0)
            lines.add("Your current combat condition is uncertain.");
        else {
            if (MonarchTrialPreparationRules.injured(hp,maxHp))
                lines.add("Recover health before committing.");
            if (MonarchTrialPreparationRules.lowMana(mana,maxMana))
                lines.add("Mana is below half. Allow recovery or prepare a cheaper opening.");
        }
        if (returnedDivine)
            lines.add("Your Divine qualification is current. Gate permission and victory are separate.");
        return List.copyOf(lines);
    }

    /** These are the Gate owner's independent-helper counts. A staffing
     * estimate is neither an invitation nor a reservation or combat guarantee. */
    private static void addPartyAdvice(CompoundTag snapshot, List<String> lines) {
        if (!flag(snapshot,"entryCompatibilityReady") || !snapshot.getBoolean("entryCompatibilityReady")
                || !flag(snapshot,"occupied") || snapshot.getBoolean("occupied")) return;
        if (flag(snapshot,"playerLobbyActive") && snapshot.getBoolean("playerLobbyActive")) {
            lines.add("A player lobby is active. Check its invitation and member requirements at the Gate.");
            return;
        }
        if (!flag(snapshot,"playerLobbyActive") || !snapshot.contains("publicMinimumHunters",Tag.TAG_INT)
                || !snapshot.contains("availableIndependentHunters",Tag.TAG_INT)) return;
        int required=snapshot.getInt("publicMinimumHunters");
        int available=snapshot.getInt("availableIndependentHunters");
        if (required<1 || available<0) return;
        lines.add("The Gate lists "+available+" independent Hunters available now and requires "+required+" helpers.");
        // Native availability counts the pool, not the strength of the
        // offered team. Do not expose its private roster or target rating.
        if (flag(snapshot,"publicPartySelected") && snapshot.getBoolean("publicPartySelected")) {
            lines.add("A team is reserved. Review the roster and entry conditions at the Gate.");
            return;
        }
        if (flag(snapshot,"matchmaking") && snapshot.getBoolean("matchmaking")) {
            lines.add("Raid Finder is searching. You can check progress or cancel on the Tablet.");
            return;
        }
        if (available<required) {
            int shortfall=required-available;
            lines.add("The public party needs "+shortfall+" more "+(shortfall==1?"helper":"helpers")
                    +". Check again later or form a player party at the Gate.");
        } else {
            if (flag(snapshot,"publicPartyReady") && !snapshot.getBoolean("publicPartyReady"))
                lines.add("No suitable team is ready yet. Try a lower Gate or form a player party. No helpers are reserved by this assessment.");
            else lines.add("Check matchmaking at the Gate. No helpers are reserved by this assessment.");
        }
    }

    private static boolean flag(CompoundTag tag,String key) {
        return tag.contains(key,Tag.TAG_BYTE) && (tag.getByte(key)==0 || tag.getByte(key)==1);
    }
}
