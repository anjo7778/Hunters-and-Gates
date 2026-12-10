package com.huntersandgates.monarch;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The approved design roster. Entries group existing stable power identifiers;
 * listing an entry never registers a Vessel, grants its kit or certifies it ready.
 */
public final class MonarchRoster {
    public record Definition(String id, String name, String nativeVesselId, String familyId,
                             String authority, String legacyProgression, Set<String> supportedFamilies) {
        public Definition {
            if (id == null || !id.matches("[a-z][a-z0-9_]*") || name == null || name.isBlank()
                    || nativeVesselId == null || !nativeVesselId.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    || familyId == null || !familyId.isEmpty() && !familyId.matches("[a-z][a-z0-9_]*")
                    || authority == null || authority.isBlank() || legacyProgression == null || legacyProgression.isBlank()) {
                throw new IllegalArgumentException("Invalid Monarch roster entry");
            }
            supportedFamilies = Set.copyOf(supportedFamilies);
            if (!familyId.isEmpty() && !supportedFamilies.contains(familyId))
                throw new IllegalArgumentException("Missing stable primary family");
            for (String family : supportedFamilies) if (!family.matches("[a-z][a-z0-9_]*"))
                throw new IllegalArgumentException("Invalid supporting family");
        }
        /** The NPC adapter has its own earned prerequisite; native player Ashborn remains entirely upstream-owned. */
        public String npcFamilyId() { return id.equals("shadow") ? "necromancy" : familyId; }
    }

    private static final List<Definition> DEFINITIONS = List.of(
            new Definition("shadow", "Shadow Monarch", "sololeveling:ashborn", "",
                    "Death and shadows", "Develop the existing native shadow army and its generals", Set.of("necromancy", "darkness")),
            new Definition("destruction", "Monarch of Destruction", "sololeveling:antares", "destruction",
                    "Dragons and annihilation", "Develop a dragon heart and a finite dragon legion", Set.of("destruction", "dragon")),
            new Definition("judgment", "Monarch of Judgment", "huntersgates:soul_warden", "sans",
                    "Souls, bones and gravity", "Develop soul mastery, Osteoforge and Gaster formations", Set.of("sans")),
            new Definition("frost", "Monarch of Frost", "sololeveling:sillad", "ice",
                    "Ice and winter", "Develop a winter domain and ice guardians", Set.of("ice")),
            new Definition("evolution", "Monarch of Evolution", "sololeveling:rakan", "adaptation",
                    "Beasts and adaptation", "Earn traits, evolve forms and develop a beast lineage",
                    Set.of("adaptation", "beast_transformation", "beast_summoning")),
            new Definition("plague", "Monarch of Plague", "huntersgates:plague", "poison",
                    "Infection and living colonies", "Develop specialized organisms and bounded colonies",
                    Set.of("poison", "regeneration")),
            new Definition("iron_body", "Monarch of Iron Body", "huntersgates:iron_body", "super_strength",
                    "Physical supremacy", "Develop the body, defenses and native melee techniques",
                    Set.of("super_strength", "reinforcement")),
            new Definition("creation", "Monarch of Creation", "huntersgates:creation", "creation",
                    "Matter and construction", "Develop equipment, constructs and finite material workshops",
                    Set.of("creation", "weapon_projection", "spirit_arsenal")),
            new Definition("void", "Monarch of Void", "huntersgates:void", "dimensional_manipulation",
                    "Space and dimensions", "Develop spatial techniques and owned dimensional routes",
                    Set.of("dimensional_manipulation", "portals", "teleportation")));

    // Shared techniques are ordinary Hunter abilities, not additional Monarchs.
    // Existing catalogue readiness, resources and actor restrictions still apply.
    private static final Set<String> ORDINARY_TECHNIQUES = Set.of("fire", "ice", "lightning", "water", "wind",
            "healing", "purification", "barriers", "reinforcement", "regeneration", "super_strength",
            "super_speed", "kinetic", "spirit_arsenal");
    private static final Set<String> ACTIVE_FAMILIES = activeFamilies();

    private MonarchRoster() {}

    public static List<Definition> definitions() { return DEFINITIONS; }
    public static Optional<Definition> byId(String id) { return DEFINITIONS.stream().filter(d -> d.id().equals(id)).findFirst(); }
    public static Optional<Definition> byVesselId(String id) { return DEFINITIONS.stream().filter(d -> d.nativeVesselId().equals(id)).findFirst(); }
    public static boolean permitsNewFamily(String family) { return ACTIVE_FAMILIES.contains(family); }
    public static boolean ordinaryTechnique(String family) { return ORDINARY_TECHNIQUES.contains(family); }
    public static Set<String> activeFamilyIds() { return ACTIVE_FAMILIES; }

    private static Set<String> activeFamilies() {
        var result = new LinkedHashSet<>(ORDINARY_TECHNIQUES);
        var ids = new LinkedHashSet<String>();
        var vessels = new LinkedHashSet<String>();
        for (var definition : DEFINITIONS) {
            if (!ids.add(definition.id()) || !vessels.add(definition.nativeVesselId()))
                throw new IllegalStateException("Duplicate Monarch identity");
            result.addAll(definition.supportedFamilies());
        }
        return Set.copyOf(result);
    }
}
