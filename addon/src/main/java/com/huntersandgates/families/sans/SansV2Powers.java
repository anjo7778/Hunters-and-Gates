package com.huntersandgates.families.sans;

import java.util.*;

/** Player-facing powers. Native IDs remain technique identities and never grant sibling entitlements. */
public enum SansV2Powers {
    BONE_MANIPULATION("Bone Manipulation", "bone_barrage", "sans_bone_lance", "sans_bone_spikes",
            "sans_bone_wave", "sans_bone_storm", "sans_bone_vortex", "sans_blue_bones",
            "sans_autonomous_bone_manipulation", "sans_skeletal_cataclysm", "sans_orange_bones"),
    BONE_CONSTRUCTION("Bone Construction", "sans_bone_wall", "sans_bone_cage", "sans_bone_prison",
            "sans_bone_platform", "sans_bone_armor", "sans_bone_fortress"),
    OSTEOFORGE("Osteoforge", "sans_osteoforge", "sans_battle_trance"),
    GASTER_BLASTER_MANIPULATION("Gaster Blaster Manipulation", "gaster_blaster", "sans_twin_blasters",
            "sans_quad_blasters", "sans_blaster_wall", "sans_crossfire", "sans_blaster_barrage",
            "sans_tracking_blasters", "sans_blaster_shield", "sans_counter_blaster", "sans_orbital_blasters",
            "sans_blaster_formation", "sans_concentrated_judgment", "sans_blaster_dome", "sans_blaster_tunnel",
            "sans_judgment_rain", "sans_blastermination", "sans_gaster_constellation"),
    BLUE_SOUL_MANIPULATION("Blue Soul Manipulation", "sans_blue_soul", "sans_soul_grip", "sans_soul_slam",
            "sans_soul_impact", "sans_soul_crush", "sans_gravity_reversal", "sans_soul_immobilization",
            "sans_soul_marionette", "sans_soul_dominion", "sans_soul_levitation"),
    SHORTCUT("Shortcut", "shortcut", "sans_chain_shortcut", "sans_emergency_shortcut", "sans_phantom_step",
            "sans_spatial_pursuit", "sans_spatial_exchange", "sans_shortcut_anchor", "sans_dimensional_shortcut",
            "sans_infinite_corridor"),
    SOUL_RESTORATION("Soul Restoration", "sans_soul_restoration", "sans_skeletal_reconstruction"),
    LAST_CORRIDOR("Last Corridor", "sans_last_corridor", "sans_judgment_domain", "sans_spatial_prison",
            "sans_absolute_dominion", "sans_absolute_judgment", "sans_authority", "sans_soul_overdrive",
            "sans_karmic_retribution", "sans_instinctive_dodge"),
    FINAL_JUDGMENT("Final Judgment", "sans_final_judgment"),
    GASTER_ARMAGEDDON("Gaster Armageddon", "sans_gaster_armageddon");

    private final String title;
    private final List<String> techniques;
    SansV2Powers(String title, String... techniques) { this.title=title;this.techniques=List.of(techniques); }
    public String id(){return name().toLowerCase(Locale.ROOT);}
    public String title(){return title;}
    public List<String> techniques(){return techniques;}
    public String baseline(){return techniques.getFirst();}
    public static Optional<SansV2Powers> parse(String id){
        return Arrays.stream(values()).filter(p->p.id().equals(id)).findFirst();
    }
    public static Optional<SansV2Powers> parent(String technique){
        return Arrays.stream(values()).filter(p->p.techniques.contains(technique)).findFirst();
    }
    public static boolean retired(String id){
        return Set.of("sans_gaster_colossus","sans_soul_drain","sans_causality_lock").contains(id);
    }
    public static boolean visible(String id){return !retired(id);}
}
