package com.huntersandgates.monster.intelligence;

import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.monster.MonsterPresences;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;

/** Reviewed locomotion/sense adapters; unknown entities keep their native AI. */
public final class MonsterIntelligenceAdapters {
    public record Profile(String species,boolean exceptional,boolean nightVision,boolean ranged,
            boolean humanoid,double sightRange,double hearingRange,double fieldOfView) {}
    private static final Set<String> UNDEAD=Set.of("zombie","husk","drowned","skeleton","stray","wither_skeleton");
    private static final Set<String> ILLAGERS=Set.of("pillager","vindicator","evoker","witch");
    private MonsterIntelligenceAdapters() {}
    public static Optional<Profile> profile(Mob mob) {
        // Temporary power bodies have a paid lease and their own transient coordinator.
        if(mob.getPersistentData().getBoolean("huntersgates_temporary_summon"))return Optional.empty();
        // Sanctuary practice has exact transient custody and keeps its own native melee AI.
        if(com.huntersandgates.endgame.SanctuaryCombatPractice.ownsPracticeBody(mob))return Optional.empty();
        if(mob instanceof MonsterGuardEntity guard)
            return Optional.of(new Profile(guard.species().name().toLowerCase(Locale.ROOT),guard.role()==MonsterPresences.Role.EXCEPTIONAL,
                    Set.of("UNDEAD","INSECTOID","FUNGAL","DEMON").contains(guard.species().name()),
                    Set.of("DRAGON","DEMON").contains(guard.species().name()),
                    Set.of("GOBLIN","ORC","UNDEAD","DEMON").contains(guard.species().name()),24,12,140));
        var type=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if(!type.getNamespace().equals("minecraft"))return NativeMonsterProfiles.profile(mob);
        String id=type.getPath();
        if(UNDEAD.contains(id))return Optional.of(new Profile("undead",false,true,
                Set.of("skeleton","stray").contains(id),true,24,10,135));
        if(ILLAGERS.contains(id))return Optional.of(new Profile("goblin",false,false,
                Set.of("pillager","evoker","witch").contains(id),true,28,12,140));
        return switch(id) {
            case "spider","cave_spider" -> Optional.of(new Profile("insectoid",false,true,false,false,24,14,160));
            case "creeper" -> Optional.of(new Profile("fungal",false,false,false,false,20,10,120));
            case "enderman" -> Optional.of(new Profile("demon",false,true,false,true,32,12,140));
            case "ravager" -> Optional.of(new Profile("beast",false,false,false,false,24,16,140));
            case "blaze" -> Optional.of(new Profile("demon",false,true,true,false,28,10,140));
            default -> Optional.empty();
        };
    }
}
