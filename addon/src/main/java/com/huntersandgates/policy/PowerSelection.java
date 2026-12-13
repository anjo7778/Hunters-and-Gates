package com.huntersandgates.policy;

import com.huntersandgates.platform.PowerCatalog;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Deterministic two-stage draws after availability/ownership filtering. Empty pools stay unassigned. */
public final class PowerSelection {
    private PowerSelection() {}

    public static boolean baseEligible(PowerPolicy policy, PowerCatalog.Snapshot catalog,
                                       String id, boolean npc) {
        if (npc && "sans".equals(id)) return false;
        var family = catalog.families().get(id);
        var rule = policy.families().get(id);
        if (family == null || rule == null || !family.enabled()
                || rule.availability() == PowerPolicy.Availability.DISABLED
                || !policy.monarchs().permitsNewFamily(id)) return false;
        if (!npc) return family.playerUse();
        return family.npcUse() && rule.availability() != PowerPolicy.Availability.PLAYER_EXCLUSIVE
                && (!(family.restricted() || rule.rarity() == PowerPolicy.Rarity.RESTRICTED) || rule.npcOptIn());
    }

    public static Optional<String> choose(PowerPolicy policy, PowerCatalog.Snapshot catalog,
                                          PowerHolder holder, long seed, PowerPolicy.PlayerStart selection,
                                          Predicate<String> extraEligibility) {
        if (selection.mode() == PowerPolicy.StartMode.FAMILY) {
            String id = selection.familyId();
            return baseEligible(policy, catalog, id, holder.npc()) && extraEligibility.test(id)
                    ? Optional.of(id) : Optional.empty();
        }
        var groups = groups(policy, catalog, holder.npc(), selection, extraEligibility);
        var pools = poolWeights(policy, holder.npc(), selection, groups);
        int total = pools.values().stream().mapToInt(Integer::intValue).sum();
        if (total == 0) return Optional.empty();
        long random = mix(seed ^ holder.id().getMostSignificantBits());
        random = mix(random ^ holder.id().getLeastSignificantBits() ^ (0x9E3779B97F4A7C15L * (holder.kind().ordinal() + 1)));
        int ticket = (int) Long.remainderUnsigned(random, total);
        for (var rarity : PowerPolicy.Rarity.values()) {
            int weight = pools.getOrDefault(rarity, 0);
            if (ticket >= weight) { ticket -= weight; continue; }
            var candidates = groups.get(rarity);
            int familyTotal = candidates.stream().mapToInt(id -> weight(policy, id, holder.npc())).sum();
            int familyTicket = (int) Long.remainderUnsigned(mix(random + rarity.ordinal() + 1L), familyTotal);
            for (String id : candidates) {
                int value = weight(policy, id, holder.npc());
                if (familyTicket < value) return Optional.of(id);
                familyTicket -= value;
            }
            throw new IllegalStateException("Invalid family distribution");
        }
        throw new IllegalStateException("Invalid rarity distribution");
    }

    /** Fractions for the same eligible distribution used by acquisition; no rank/potential inputs. */
    public static Map<String, Double> probabilities(PowerPolicy policy, PowerCatalog.Snapshot catalog,
                                                    boolean npc, PowerPolicy.PlayerStart selection,
                                                    Predicate<String> extraEligibility) {
        if (selection.mode() == PowerPolicy.StartMode.FAMILY) {
            return baseEligible(policy, catalog, selection.familyId(), npc) && extraEligibility.test(selection.familyId())
                    ? Map.of(selection.familyId(), 1.0) : Map.of();
        }
        var groups = groups(policy, catalog, npc, selection, extraEligibility);
        var pools = poolWeights(policy, npc, selection, groups);
        int total = pools.values().stream().mapToInt(Integer::intValue).sum();
        if (total == 0) return Map.of();
        var result = new LinkedHashMap<String, Double>();
        for (var rarity : PowerPolicy.Rarity.values()) {
            int pool = pools.getOrDefault(rarity, 0);
            if (pool == 0) continue;
            int familyTotal = groups.get(rarity).stream().mapToInt(id -> weight(policy, id, npc)).sum();
            for (String id : groups.get(rarity)) {
                result.put(id, (double) pool / total * weight(policy, id, npc) / familyTotal);
            }
        }
        return Map.copyOf(result);
    }

    public static Map<String, Double> probabilities(PowerPolicy policy, PowerCatalog.Snapshot catalog,
                                                    boolean npc, Predicate<String> extraEligibility) {
        return probabilities(policy, catalog, npc,
                new PowerPolicy.PlayerStart(PowerPolicy.StartMode.RANDOM, PowerPolicy.Rarity.COMMON, ""), extraEligibility);
    }

    private static Map<PowerPolicy.Rarity, List<String>> groups(PowerPolicy policy, PowerCatalog.Snapshot catalog,
                                                               boolean npc, PowerPolicy.PlayerStart selection,
                                                               Predicate<String> extraEligibility) {
        var groups = new EnumMap<PowerPolicy.Rarity, List<String>>(PowerPolicy.Rarity.class);
        catalog.families().keySet().stream().sorted().forEach(id -> {
            if (!baseEligible(policy, catalog, id, npc) || !extraEligibility.test(id) || weight(policy, id, npc) == 0) return;
            var rarity = policy.family(id).rarity();
            if (selection.mode() == PowerPolicy.StartMode.RARITY && rarity != selection.rarity()) return;
            groups.computeIfAbsent(rarity, ignored -> new ArrayList<>()).add(id);
        });
        return groups;
    }

    private static Map<PowerPolicy.Rarity, Integer> poolWeights(PowerPolicy policy, boolean npc,
                                                               PowerPolicy.PlayerStart selection,
                                                               Map<PowerPolicy.Rarity, List<String>> groups) {
        var result = new EnumMap<PowerPolicy.Rarity, Integer>(PowerPolicy.Rarity.class);
        var configured = npc ? policy.npcPools() : policy.playerPools();
        for (var rarity : groups.keySet()) {
            result.put(rarity, selection.mode() == PowerPolicy.StartMode.RARITY ? 1 : configured.get(rarity));
        }
        return result;
    }

    private static int weight(PowerPolicy policy, String family, boolean npc) {
        return npc ? policy.family(family).npcWeight() : policy.family(family).playerWeight();
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
