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
            lines.add("Solo entry is unavailable. Check party options at the Gate.");
            if (flag(snapshot,"soloPermitAvailable") && snapshot.getBoolean("soloPermitAvailable")
                    && flag(snapshot,"soloPermitAffordable") && snapshot.contains("soloPermitCost",Tag.TAG_LONG)
                    && snapshot.getLong("soloPermitCost")>0) {
                lines.add("The listed solo permit costs "+snapshot.getLong("soloPermitCost")+" gold."
                        +(snapshot.getBoolean("soloPermitAffordable")?" Confirm eligibility at the Gate."
                                :" You cannot currently afford it."));
            }
        }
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

    private static boolean flag(CompoundTag tag,String key) {
        return tag.contains(key,Tag.TAG_BYTE) && (tag.getByte(key)==0 || tag.getByte(key)==1);
    }
}
