package com.huntersandgates.monarch;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicy;
import java.util.EnumMap;
import java.util.LinkedHashMap;

/** Explicit first adoption gives an untouched default world a reachable reduced power pool. */
public final class MonarchPolicyPresets {
    private MonarchPolicyPresets() {}

    public static PowerPolicy adopt(PowerPolicy previous, MonarchRules rules, PowerCatalog.Snapshot catalog) {
        var changed = previous.withMonarchs(rules);
        if (previous.monarchs().active() || !rules.active()) return changed;
        var original = PowerPolicy.defaults(catalog);
        // A customized acquisition policy remains the owner's decision, including intentionally zero odds.
        if (!previous.families().equals(original.families()) || !previous.playerPools().equals(original.playerPools())
                || !previous.npcPools().equals(original.npcPools())) return changed;
        var families = new LinkedHashMap<>(previous.families());
        for (String id : MonarchRoster.activeFamilyIds()) {
            var family = catalog.families().get(id);
            var rule = families.get(id);
            if (family == null || rule == null || !family.enabled() || family.restricted()
                    || rule.availability() == PowerPolicy.Availability.DISABLED) continue;
            int player = family.playerUse() ? Math.max(rule.playerWeight(), family.weight()) : rule.playerWeight();
            int npc = family.npcUse() && rule.availability() != PowerPolicy.Availability.PLAYER_EXCLUSIVE
                    && !rule.reservePlayer() ? Math.max(rule.npcWeight(), family.weight()) : rule.npcWeight();
            families.put(id, new PowerPolicy.FamilyRule(rule.availability(), rule.rarity(), player, npc,
                    rule.npcOptIn(), rule.reservePlayer(), rule.npcMastery()));
        }
        var playerPools = new EnumMap<PowerPolicy.Rarity, Integer>(PowerPolicy.Rarity.class);
        var npcPools = new EnumMap<PowerPolicy.Rarity, Integer>(PowerPolicy.Rarity.class);
        for (var rarity : PowerPolicy.Rarity.values()) { playerPools.put(rarity, 0); npcPools.put(rarity, 0); }
        for (var entry : families.entrySet()) {
            if (!MonarchRoster.permitsNewFamily(entry.getKey())) continue;
            var rule = entry.getValue();
            playerPools.merge(rule.rarity(), rule.playerWeight(), (a, b) -> Math.min(PowerPolicy.MAX_WEIGHT, a + b));
            npcPools.merge(rule.rarity(), rule.npcWeight(), (a, b) -> Math.min(PowerPolicy.MAX_WEIGHT, a + b));
        }
        return new PowerPolicy(families, playerPools, npcPools, previous.npcMastery(), previous.playerStart(), rules);
    }
}
