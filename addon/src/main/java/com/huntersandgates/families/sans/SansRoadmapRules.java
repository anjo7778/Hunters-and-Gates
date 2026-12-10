package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.progression.PowerProgression;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.skill.HunterSkills;
import static java.util.Map.entry;

/** Gates for the new roadmap roots only. No existing Authority or ordinary earned unlock is replaced. */
public final class SansRoadmapRules {
    private static final Map<String,Integer> LEVELS=Map.ofEntries(
            entry("sans_osteoforge",5),entry("sans_bone_platform",10),entry("sans_shortcut_anchor",25),
            entry("sans_bone_cage",28),entry("sans_spatial_pursuit",60),entry("sans_spatial_exchange",60),
            entry("sans_phantom_step",65),entry("sans_orange_bones",68),entry("sans_soul_drain",70),
            entry("sans_soul_levitation",70),entry("sans_soul_marionette",70),entry("sans_bone_fortress",75),
            entry("sans_soul_overdrive",85),entry("sans_spatial_prison",95),entry("sans_dimensional_shortcut",95),
            entry("sans_battle_trance",98),entry("sans_causality_lock",100),entry("sans_gaster_constellation",100),
            entry("sans_absolute_dominion",100),entry("sans_final_judgment",100),entry("sans_infinite_corridor",100),
            entry("sans_gaster_armageddon",100));
    private static final Set<String> AUTHORITY=Set.of("sans_absolute_dominion","sans_final_judgment","sans_infinite_corridor");
    private static final Set<String> TRANSCENDENT=Set.of("sans_causality_lock","sans_gaster_constellation");
    private SansRoadmapRules(){}
    public static boolean contains(String id){return id!=null&&LEVELS.containsKey(id);}
    public static int level(String id){return LEVELS.getOrDefault(id,1);}
    /** Read-only metadata used by the skill UI and native admission fixtures. */
    public static boolean requiresTrueAuthority(String id){return AUTHORITY.contains(id);}
    public static boolean requiresGodQualification(String id){return "sans_gaster_armageddon".equals(id);}
    public static boolean eligible(ServerPlayer player,PowerCatalog.Ability ability){
        if(player==null||ability==null||!contains(ability.id())||!ability.family().equals("sans")
                ||NativeHunterAccess.level(player)<SansQualification.effectiveLevel(player,level(ability.id())))return false;
        // This stable legacy ID extends actual Shadow Exchange. Its real native
        // Shadow class advancement and runestone replace incompatible Sans
        // research, while the existing level, paid channel and route guards stay.
        if(ability.id().equals(SansDimensionalRoutes.ID))return com.huntersandgates.classes.HunterAdvancements.permits(player,ability)
                &&SansDimensionalRoutes.nativeAuthorized(player);
        if(PowerProgression.earned(player,"sans").ordinal()<ability.requiredMastery().ordinal())return false;
        if(TRANSCENDENT.contains(ability.id())&&!SansQualification.newTranscendent(player))return false;
        if(requiresTrueAuthority(ability.id())&&!SansQualification.trueAuthority(player))return false;
        if(requiresGodQualification(ability.id())&&!SansQualification.godQualified(player))return false;
        if(ability.id().equals("sans_soul_marionette"))for(String prerequisite:ListOfMarionette.PREREQUISITES){
            var required=PowerCatalog.get().abilities().get(prerequisite);
            if(required==null||!HunterSkills.hasLearned(player,required.name()))return false;
        }
        return true;
    }
    private static final class ListOfMarionette {
        static final Set<String> PREREQUISITES=Set.of("sans_soul_grip","sans_blue_soul","sans_soul_slam","sans_soul_crush","sans_gravity_reversal");
    }
}
