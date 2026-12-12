package com.huntersandgates.policy;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Independent Authority policy; never changes family availability, native rank, or the player's System. */
public record AuthoritySettings(boolean npcFragmentOwnership, boolean npcTrading, boolean npcPartial,
                                boolean npcComplete, int discoveryChancePerMillion, Map<String, NpcRule> npcAccess) {
    public static final Set<String> IDENTITIES = Set.of("shadow", "destruction", "judgment", "frost", "evolution",
            "plague", "iron_body", "creation", "void");
    public record NpcRule(boolean fragments, boolean trading, boolean partial, boolean complete) {}

    public AuthoritySettings {
        if (discoveryChancePerMillion < 0 || discoveryChancePerMillion > 1_000_000 || npcAccess == null
                || !npcAccess.keySet().equals(IDENTITIES) || npcAccess.values().stream().anyMatch(java.util.Objects::isNull))
            throw new IllegalArgumentException("Invalid Authority settings");
        npcAccess = Map.copyOf(npcAccess);
    }

    public static AuthoritySettings defaults() {
        var rules = new LinkedHashMap<String, NpcRule>();
        IDENTITIES.stream().sorted().forEach(id -> rules.put(id, new NpcRule(true, true, true, true)));
        // Initial rarity is provisional; each actual discovery decision, including NONE, is durable.
        return new AuthoritySettings(true, true, true, false, 100, rules);
    }

    public boolean permits(PowerHolder holder, String monarch, AuthorityLedger.Stage stage) {
        if (holder == null || stage == null || !IDENTITIES.contains(monarch)
                || holder.kind() == PowerHolder.Kind.ENTITY_HUNTER) return false;
        if (holder.kind() == PowerHolder.Kind.PLAYER) return true;
        var rule = npcAccess.get(monarch);
        return switch (stage) {
            case ATTUNED -> npcFragmentOwnership && rule.fragments();
            case PARTIAL -> npcFragmentOwnership && rule.fragments() && npcPartial && rule.partial();
            case COMPLETE -> npcFragmentOwnership && rule.fragments() && npcComplete && rule.complete();
        };
    }
}
