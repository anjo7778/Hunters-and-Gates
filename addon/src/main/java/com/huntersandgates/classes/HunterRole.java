package com.huntersandgates.classes;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Presentation and contributed-skill selection for the existing native class, never another assignment. */
public enum HunterRole {
    FIGHTER("fighter", "Fighter", "Close combat and physical reinforcement.",
            List.of("reinforcement_1", "super_strength_1", "super_strength_2")),
    TANKER("tanker", "Tank", "Protect the party and hold the front line.",
            List.of("barriers_1", "barriers_2", "reinforcement_2")),
    MAGE("combat_mage", "Mage", "Ranged elemental spells and battlefield control.",
            List.of("fire_1", "fire_2", "ice_1", "ice_2", "wind_1", "earth_1")),
    ASSASSIN("assassin", "Assassin", "Mobile close combat and poisoned strikes.",
            List.of("poison_1", "super_speed_1", "super_speed_2")),
    RANGER("ranger", "Ranger", "Native ranged weapon skills and mobile positioning.",
            List.of("wind_2")),
    HEALER("support_mage", "Healer", "Restore allies and provide party support.",
            List.of("healing_1", "healing_2", "purification_1"));

    private final String nativePath;
    private final String displayName;
    private final String description;
    private final List<String> skills;

    HunterRole(String nativePath, String displayName, String description, List<String> skills) {
        this.nativePath = nativePath;
        this.displayName = displayName;
        this.description = description;
        this.skills = List.copyOf(skills);
    }

    public String nativeId() { return "sololeveling:" + nativePath; }
    public String displayName() { return displayName; }
    public String description() { return description; }
    public List<String> skills() { return skills; }
    public boolean permits(String ability) { return skills.contains(ability); }

    public static Optional<HunterRole> forSkill(String ability) {
        for(var role:values())if(role.permits(ability))return Optional.of(role);
        return Optional.empty();
    }

    /** Only the exact registered SLR ids establish a player's native role. */
    public static Optional<HunterRole> fromNativeId(String id) {
        if (id == null) return Optional.empty();
        for (var role : values()) if (role.nativeId().equals(id)) return Optional.of(role);
        return Optional.empty();
    }

    /** Society owns NPC class names separately from the player capability. */
    public static Optional<HunterRole> fromSocietyClass(String name) {
        if (name == null) return Optional.empty();
        return switch (name.strip().toLowerCase(Locale.ROOT)) {
            case "fighter" -> Optional.of(FIGHTER);
            case "tank", "tanker" -> Optional.of(TANKER);
            case "mage", "combat mage", "combat_mage" -> Optional.of(MAGE);
            case "assassin" -> Optional.of(ASSASSIN);
            case "ranger", "archer" -> Optional.of(RANGER);
            case "healer", "support mage", "support_mage" -> Optional.of(HEALER);
            default -> Optional.empty();
        };
    }
}
