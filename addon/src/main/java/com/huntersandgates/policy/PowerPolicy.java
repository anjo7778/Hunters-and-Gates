package com.huntersandgates.policy;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.monarch.MonarchRules;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/** Immutable world settings. Acquisition, probability and effective NPC mastery are independent. */
public record PowerPolicy(Map<String, FamilyRule> families,
                          Map<Rarity, Integer> playerPools, Map<Rarity, Integer> npcPools,
                          MasteryRule npcMastery, PlayerStart playerStart, MonarchRules monarchs) {
    public static final int MAX_FAMILIES = 256;
    public static final int MAX_WEIGHT = 100_000;
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]{0,79}");

    public enum Availability { SHARED, UNIQUE, PLAYER_EXCLUSIVE, DISABLED }
    public enum Rarity { COMMON, UNCOMMON, RARE, EPIC, RESTRICTED }
    public enum MasteryMode { RESTRICTED, BALANCED, UNRESTRICTED }
    public enum StartMode { RANDOM, RARITY, FAMILY }

    public record MasteryRule(MasteryMode mode, PowerMastery cap) {
        public MasteryRule {
            Objects.requireNonNull(mode); Objects.requireNonNull(cap);
            if (mode == MasteryMode.RESTRICTED && cap == PowerMastery.TRANSCENDENT) {
                throw new IllegalArgumentException("Restricted NPC mastery is capped at Master or below");
            }
        }
        public PowerMastery effective(PowerMastery earned, int aptitude) {
            return switch (mode) {
                case RESTRICTED -> PowerMastery.min(earned, cap);
                case BALANCED -> PowerMastery.min(earned, PowerMastery.naturalCap(aptitude));
                case UNRESTRICTED -> earned;
            };
        }
    }

    public record FamilyRule(Availability availability, Rarity rarity, int playerWeight, int npcWeight,
                             boolean npcOptIn, boolean reservePlayer, MasteryRule npcMastery) {
        public FamilyRule {
            Objects.requireNonNull(availability); Objects.requireNonNull(rarity);
            requireWeight(playerWeight); requireWeight(npcWeight);
            if (reservePlayer && availability != Availability.UNIQUE) {
                throw new IllegalArgumentException("Player reservation requires Worldwide Unique availability");
            }
        }
    }

    public record PlayerStart(StartMode mode, Rarity rarity, String familyId) {
        public PlayerStart {
            Objects.requireNonNull(mode); Objects.requireNonNull(rarity); Objects.requireNonNull(familyId);
            if (mode == StartMode.FAMILY || !familyId.isEmpty()) requireId(familyId);
        }
    }

    public PowerPolicy {
        if (families == null || families.size() > MAX_FAMILIES) throw new IllegalArgumentException("Too many family settings");
        var copied = new LinkedHashMap<String, FamilyRule>();
        families.forEach((id, rule) -> { requireId(id); copied.put(id, Objects.requireNonNull(rule)); });
        families = Map.copyOf(copied);
        playerPools = copyPools(playerPools);
        npcPools = copyPools(npcPools);
        Objects.requireNonNull(npcMastery); Objects.requireNonNull(playerStart); Objects.requireNonNull(monarchs);
    }

    /** Old saved policies and explicit compatibility fixtures retain their rules. */
    public PowerPolicy(Map<String, FamilyRule> families, Map<Rarity, Integer> playerPools,
                       Map<Rarity, Integer> npcPools, MasteryRule npcMastery, PlayerStart playerStart) {
        this(families, playerPools, npcPools, npcMastery, playerStart, MonarchRules.legacy());
    }

    public PowerPolicy withMonarchs(MonarchRules rules) {
        return new PowerPolicy(families, playerPools, npcPools, npcMastery, playerStart, rules);
    }

    public static PowerPolicy defaults() { return defaults(PowerCatalog.get()); }

    public static PowerPolicy defaults(PowerCatalog.Snapshot catalog) {
        var families = new LinkedHashMap<String, FamilyRule>();
        var playerPools=new EnumMap<Rarity,Integer>(Rarity.class);
        var npcPools=new EnumMap<Rarity,Integer>(Rarity.class);
        for(var rarity:Rarity.values()){playerPools.put(rarity,0);npcPools.put(rarity,0);}
        for (var family : catalog.families().values()) {
            boolean initial=family.enabled()&&family.automaticAwakening();
            boolean npcDefault = initial && family.npcUse() && !family.restricted()
                    && family.defaultAvailability() != Availability.PLAYER_EXCLUSIVE;
            int playerWeight=initial&&family.playerUse()?family.weight():0;
            int npcWeight=npcDefault?family.weight():0;
            families.put(family.id(), new FamilyRule(family.defaultAvailability(), family.rarity(),
                    playerWeight,npcWeight,false,false,null));
            playerPools.merge(family.rarity(),playerWeight,(a,b)->Math.min(MAX_WEIGHT,a+b));
            npcPools.merge(family.rarity(),npcWeight,(a,b)->Math.min(MAX_WEIGHT,a+b));
        }
        return new PowerPolicy(families, playerPools,npcPools,
                new MasteryRule(MasteryMode.BALANCED, PowerMastery.MASTER),
                new PlayerStart(StartMode.RANDOM, Rarity.COMMON, ""));
    }

    /** Catalog additions receive defaults; retired identifiers stay saved rather than being erased. */
    public PowerPolicy withCatalogDefaults(PowerCatalog.Snapshot catalog) {
        var merged = new LinkedHashMap<>(families);
        defaults(catalog).families.forEach(merged::putIfAbsent);
        return new PowerPolicy(merged, playerPools, npcPools, npcMastery, playerStart, monarchs);
    }

    public MasteryRule npcMasteryFor(String family) {
        var rule = families.get(family);
        return rule == null || rule.npcMastery == null ? npcMastery : rule.npcMastery;
    }

    public FamilyRule family(String id) { return families.get(id); }

    public static Map<Rarity, Integer> pools(int common, int uncommon, int rare, int epic, int restricted) {
        return Map.of(Rarity.COMMON, common, Rarity.UNCOMMON, uncommon, Rarity.RARE, rare,
                Rarity.EPIC, epic, Rarity.RESTRICTED, restricted);
    }

    private static Map<Rarity, Integer> copyPools(Map<Rarity, Integer> source) {
        if (source == null || source.size() != Rarity.values().length) throw new IllegalArgumentException("Missing rarity pools");
        var result = new EnumMap<Rarity, Integer>(Rarity.class);
        for (var rarity : Rarity.values()) {
            var weight = source.get(rarity);
            if (weight == null) throw new IllegalArgumentException("Missing rarity weight");
            requireWeight(weight); result.put(rarity, weight);
        }
        return Map.copyOf(result);
    }

    public static void requireWeight(int weight) {
        if (weight < 0 || weight > MAX_WEIGHT) throw new IllegalArgumentException("Weight must be between 0 and " + MAX_WEIGHT);
    }

    public static void requireId(String id) {
        if (id == null || !ID.matcher(id).matches()) throw new IllegalArgumentException("Invalid family identifier");
    }
}
