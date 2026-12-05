package com.huntersandgates.families.fire;

import com.google.gson.JsonElement;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.NpcFireResearch;
import java.util.Map;

/** Version-one source shapes are explicit; an edited catalogue cannot silently widen earned permission. */
public final class FireResearchDefinition {
    private FireResearchDefinition() {}
    private static final Map<String, Object> MARK = Map.of("mode", "kindle", "range", 14, "duration_ticks", 140);
    private static final Map<String, Object> PILLAR = Map.ofEntries(
            Map.entry("mode", "pillar"), Map.entry("node_count", 1), Map.entry("formation", "pillar"),
            Map.entry("range", 16), Map.entry("radius", 1.7), Map.entry("height", 5), Map.entry("damage", 6),
            Map.entry("fire_ticks", 60), Map.entry("capacity", 8), Map.entry("charge_ticks", 12),
            Map.entry("duration_ticks", 80), Map.entry("pulse_ticks", 20));
    private static final Map<String, Object> FORK = Map.ofEntries(
            Map.entry("mode", "pillar"), Map.entry("node_count", 2), Map.entry("formation", "pillar"),
            Map.entry("range", 16), Map.entry("radius", 1.1), Map.entry("height", 5), Map.entry("damage", 6),
            Map.entry("fire_ticks", 60), Map.entry("capacity", 8), Map.entry("charge_ticks", 12),
            Map.entry("duration_ticks", 80), Map.entry("pulse_ticks", 20));

    public static boolean ready() {
        var definitions = PowerCatalog.get().abilities();
        return matches(definitions.get(NpcFireResearch.MARK)) && matches(definitions.get(NpcFireResearch.PILLAR))
                && matches(definitions.get(NpcFireResearch.VARIANT));
    }

    public static boolean matches(PowerCatalog.Ability ability) {
        if (ability == null || !ability.family().equals("fire") || !ability.tier().equals("mastery")
                || ability.requiredMastery() != PowerMastery.ADVANCED || ability.steps().size() != 1) return false;
        String name, cost; int cooldown; PowerCatalog.Operator operator; Map<String, Object> shape;
        switch (ability.id()) {
            case NpcFireResearch.MARK -> { name = "Hunter Kindled Mark"; cost = "LOW"; cooldown = 100;
                operator = PowerCatalog.Operator.FIELD_ACTION; shape = MARK; }
            case NpcFireResearch.PILLAR -> { name = "Hunter Flame Pillar"; cost = "MEDIUM"; cooldown = 180;
                operator = PowerCatalog.Operator.FIELD; shape = PILLAR; }
            case NpcFireResearch.VARIANT -> { name = "Hunter Forked Flame Pillar"; cost = "HIGH"; cooldown = 220;
                operator = PowerCatalog.Operator.FIELD; shape = FORK; }
            default -> { return false; }
        }
        var step = ability.steps().getFirst();
        return ability.name().equals(name) && ability.cost().equals(cost) && ability.cooldown() == cooldown
                && step.type() == operator && parameters(step.parameters(), shape);
    }

    private static boolean parameters(Map<String, JsonElement> actual, Map<String, Object> expected) {
        if (!actual.keySet().equals(expected.keySet())) return false;
        for (var entry : expected.entrySet()) {
            var value = actual.get(entry.getKey());
            if (value == null || !value.isJsonPrimitive()) return false;
            var primitive = value.getAsJsonPrimitive();
            if (entry.getValue() instanceof Number number) {
                if (!primitive.isNumber() || !Double.isFinite(primitive.getAsDouble())
                        || Double.doubleToRawLongBits(primitive.getAsDouble()) != Double.doubleToRawLongBits(number.doubleValue())) return false;
            } else if (!primitive.isString() || !entry.getValue().equals(primitive.getAsString())) return false;
        }
        return true;
    }
}
