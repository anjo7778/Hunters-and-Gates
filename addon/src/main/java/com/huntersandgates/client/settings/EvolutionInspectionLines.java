package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.EvolutionInspection;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fixed owner-card text, rendered through the existing paginated detail area. */
final class EvolutionInspectionLines {
    private EvolutionInspectionLines() {}

    static List<String> of(EvolutionInspection evolution) {
        var lines = new ArrayList<String>();
        lines.add("Owner inspection · Level " + evolution.level());
        lines.add("Earned levels since adoption: " + evolution.earnedLevels() + " · XP: " + evolution.xp());
        lines.add("Frozen base learning rate: ×" + evolution.efficiency());
        var disciplines = evolution.disciplines();
        if (disciplines != null) {
            lines.add(disciplines.active() ? "Discipline learning: active for eligible lessons and medical work."
                    : "Discipline learning paused · stored rates, currently not applied.");
            lines.add("Physical: ×" + rate(disciplines.physicalPermille()));
            lines.add("Weapon / technique: ×" + rate(disciplines.weaponTechniquePermille()));
            lines.add("Arcane: ×" + rate(disciplines.arcanePermille()));
            lines.add("Healing: ×" + rate(disciplines.healingPermille()));
            lines.add("Discipline rates include the frozen base; source eligibility still applies.");
        }
        lines.add("Innate strength: " + evolution.innateStrength() + " · Combat strength: " + evolution.combatStrength());
        lines.add("Progression: " + (evolution.growthActive() ? "active" : "paused") + " · Ordinary Hunter progression; no System granted.");
        lines.add("Registered rank is separate. Levels do not grant God qualification, Authority or Ascension.");
        return List.copyOf(lines);
    }

    private static String rate(int permille) { return String.format(Locale.ROOT, "%d.%03d", permille / 1_000, permille % 1_000); }
}
