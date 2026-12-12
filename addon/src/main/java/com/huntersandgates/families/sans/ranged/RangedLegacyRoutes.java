package com.huntersandgates.families.sans.ranged;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Exact approved 71-root inventory. This data neither migrates a player nor
 * activates a route. Native custody, history, qualification and cooldown
 * migration must complete before the separate ranged dispatcher uses it.
 * Unknown roots are denied/quarantined; they never fall through to an old
 * defensive or otherwise retired gameplay route in adopted ranged mode. */
public final class RangedLegacyRoutes {
    public enum Destination {
        BONE_DOMINION("bone_barrage"),
        SHORTCUT("shortcut"),
        GASTER_DOMINION("gaster_blaster"),
        MANIFESTATION("sans_authority"),
        ARCHIVE(""),
        SOUL_GRAVITY("sans_soul_grip"),
        AUTOMATIC_EVASION("sans_emergency_shortcut"),
        KARMA("sans_karmic_retribution"),
        JUDGMENT_HALL("sans_judgment_domain"),
        FINAL_VERDICT("sans_final_judgment"),
        GATE_OF_JUDGMENT("sans_gaster_armageddon"),
        LEVITATION("sans_soul_levitation");
        public final String canonicalRoot;
        Destination(String root){canonicalRoot=root;}
        public boolean castRequest(){return this!=ARCHIVE&&this!=KARMA;}
    }
    public record Route(String legacyId,Destination destination,String preservationRule){}
    private static final Map<String,Route> ROUTES=Map.ofEntries(
            Map.entry("bone_barrage",new Route("bone_barrage",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("shortcut",new Route("shortcut",Destination.SHORTCUT,"Personal same-world mobility only; no added Void routes.")),
            Map.entry("gaster_blaster",new Route("gaster_blaster",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_authority",new Route("sans_authority",Destination.MANIFESTATION,"Existing identity preserved; stage-specific buffs require original qualification.")),
            Map.entry("sans_blaster_wall",new Route("sans_blaster_wall",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_twin_blasters",new Route("sans_twin_blasters",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_quad_blasters",new Route("sans_quad_blasters",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_crossfire",new Route("sans_crossfire",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_blaster_barrage",new Route("sans_blaster_barrage",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_tracking_blasters",new Route("sans_tracking_blasters",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_blaster_shield",new Route("sans_blaster_shield",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_counter_blaster",new Route("sans_counter_blaster",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_orbital_blasters",new Route("sans_orbital_blasters",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_blaster_formation",new Route("sans_blaster_formation",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_concentrated_judgment",new Route("sans_concentrated_judgment",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_blaster_dome",new Route("sans_blaster_dome",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_blaster_tunnel",new Route("sans_blaster_tunnel",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_judgment_rain",new Route("sans_judgment_rain",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_bone_spikes",new Route("sans_bone_spikes",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_bone_wall",new Route("sans_bone_wall",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_bone_prison",new Route("sans_bone_prison",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_bone_wave",new Route("sans_bone_wave",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_bone_armor",new Route("sans_bone_armor",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_blue_bones",new Route("sans_blue_bones",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_bone_storm",new Route("sans_bone_storm",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_autonomous_bone_manipulation",new Route("sans_autonomous_bone_manipulation",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_blue_soul",new Route("sans_blue_soul",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_soul_slam",new Route("sans_soul_slam",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_gravity_reversal",new Route("sans_gravity_reversal",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_soul_immobilization",new Route("sans_soul_immobilization",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_chain_shortcut",new Route("sans_chain_shortcut",Destination.SHORTCUT,"Personal same-world mobility only; no added Void routes.")),
            Map.entry("sans_emergency_shortcut",new Route("sans_emergency_shortcut",Destination.AUTOMATIC_EVASION,"Replace legacy defense with paid evasion; no granted invulnerability.")),
            Map.entry("sans_instinctive_dodge",new Route("sans_instinctive_dodge",Destination.AUTOMATIC_EVASION,"Replace legacy defense with paid evasion; no granted invulnerability.")),
            Map.entry("sans_karmic_retribution",new Route("sans_karmic_retribution",Destination.KARMA,"Retain earned evidence; no duplicated marks or rewards.")),
            Map.entry("sans_judgment_domain",new Route("sans_judgment_domain",Destination.JUDGMENT_HALL,"Anchored territory, new earned Authority gate remains mandatory.")),
            Map.entry("sans_absolute_judgment",new Route("sans_absolute_judgment",Destination.FINAL_VERDICT,"Retain evidence only; Complete Authority required.")),
            Map.entry("sans_gaster_colossus",new Route("sans_gaster_colossus",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration. Safely dismiss/recover existing owned constructs using the existing controller and journal.")),
            Map.entry("sans_bone_lance",new Route("sans_bone_lance",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_soul_impact",new Route("sans_soul_impact",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_soul_restoration",new Route("sans_soul_restoration",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_soul_grip",new Route("sans_soul_grip",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_bone_vortex",new Route("sans_bone_vortex",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_soul_crush",new Route("sans_soul_crush",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_skeletal_cataclysm",new Route("sans_skeletal_cataclysm",Destination.GATE_OF_JUDGMENT,"Merge redundant ultimate evidence; do not unlock prior to Last Judge qualification.")),
            Map.entry("sans_skeletal_reconstruction",new Route("sans_skeletal_reconstruction",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_soul_dominion",new Route("sans_soul_dominion",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_blastermination",new Route("sans_blastermination",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_osteoforge",new Route("sans_osteoforge",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration. Restore exact original equipment from existing escrow before retirement; no forced deletion or new items.")),
            Map.entry("sans_bone_platform",new Route("sans_bone_platform",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_shortcut_anchor",new Route("sans_shortcut_anchor",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration. Never modify native Shadow/Void ownership or route custody.")),
            Map.entry("sans_bone_cage",new Route("sans_bone_cage",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_spatial_pursuit",new Route("sans_spatial_pursuit",Destination.SHORTCUT,"Personal same-world mobility only; no added Void routes.")),
            Map.entry("sans_spatial_exchange",new Route("sans_spatial_exchange",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration. Never modify native Shadow/Void ownership or route custody.")),
            Map.entry("sans_bone_fortress",new Route("sans_bone_fortress",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_soul_drain",new Route("sans_soul_drain",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_soul_levitation",new Route("sans_soul_levitation",Destination.LEVITATION,"Retain personal flight, current native movement and admission.")),
            Map.entry("sans_soul_marionette",new Route("sans_soul_marionette",Destination.SOUL_GRAVITY,"Map to Well/Crush/Repulsion/optional manual Grip; preserve only earned relevant refinements.")),
            Map.entry("sans_soul_overdrive",new Route("sans_soul_overdrive",Destination.MANIFESTATION,"Existing identity preserved; stage-specific buffs require original qualification.")),
            Map.entry("sans_battle_trance",new Route("sans_battle_trance",Destination.MANIFESTATION,"Existing identity preserved; stage-specific buffs require original qualification.")),
            Map.entry("sans_causality_lock",new Route("sans_causality_lock",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_orange_bones",new Route("sans_orange_bones",Destination.BONE_DOMINION,"Preserve earned attack evidence; no protection or physical melee grant.")),
            Map.entry("sans_phantom_step",new Route("sans_phantom_step",Destination.SHORTCUT,"Personal same-world mobility only; no added Void routes.")),
            Map.entry("sans_spatial_prison",new Route("sans_spatial_prison",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration.")),
            Map.entry("sans_absolute_dominion",new Route("sans_absolute_dominion",Destination.JUDGMENT_HALL,"Anchored territory, new earned Authority gate remains mandatory.")),
            Map.entry("sans_gaster_constellation",new Route("sans_gaster_constellation",Destination.GASTER_DOMINION,"Preserve earned pattern evidence; manual options remain gated; no new paid cast from legacy alias.")),
            Map.entry("sans_final_judgment",new Route("sans_final_judgment",Destination.FINAL_VERDICT,"Retain evidence only; Complete Authority required.")),
            Map.entry("sans_gaster_armageddon",new Route("sans_gaster_armageddon",Destination.GATE_OF_JUDGMENT,"Merge redundant ultimate evidence; do not unlock prior to Last Judge qualification.")),
            Map.entry("sans_dimensional_shortcut",new Route("sans_dimensional_shortcut",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration. Never modify native Shadow/Void ownership or route custody.")),
            Map.entry("sans_infinite_corridor",new Route("sans_infinite_corridor",Destination.ARCHIVE,"Keep stable ID, earned history and compatibility decode; retire active cast after qualified migration. Never modify native Shadow/Void ownership or route custody.")),
            Map.entry("monarch_judgment_domain",new Route("monarch_judgment_domain",Destination.JUDGMENT_HALL,"Anchored territory, new earned Authority gate remains mandatory.")),
            Map.entry("monarch_judgment_manifestation",new Route("monarch_judgment_manifestation",Destination.MANIFESTATION,"Existing identity preserved; stage-specific buffs require original qualification.")));
    private RangedLegacyRoutes(){}
    /** This stable compatibility ID now belongs to the native Shadow Exchange
     * job owner. Its historical inventory entry never transfers that permission
     * to Soul Warden or turns the original native route into a ranged cast. */
    public static boolean nativeShadowOwned(String id){return "sans_dimensional_shortcut".equals(id);}
    public static Optional<Route> route(String legacyId){return Optional.ofNullable(ROUTES.get(legacyId));}
    public static Set<String> legacyIds(){return ROUTES.keySet();}
}
