package com.huntersandgates.monster.intelligence;

import com.huntersandgates.monster.MonsterGuardEntity;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.*;

/**
 * Perception boundary for reviewed native voluntary chase/aim APIs. This owns no
 * target, action, timer, attribute, navigation path or saved population. Native
 * attacks already in progress retain their native owner; a hidden target cannot
 * supply a fresh voluntary path or aim point while the creature is otherwise free.
 */
public final class NativePerceptionGate {
    private static final Set<Class<? extends Mob>> VANILLA = Set.of(Zombie.class, Husk.class, Drowned.class,
            Skeleton.class, Stray.class, WitherSkeleton.class, Pillager.class, Vindicator.class, Evoker.class,
            Witch.class, Spider.class, CaveSpider.class, Creeper.class, EnderMan.class, Ravager.class, Blaze.class);

    private NativePerceptionGate() {}

    public static boolean blocksTarget(Mob observer) {
        return observer != null && blocksSubject(observer, observer.getTarget());
    }

    /** Used by an audited look/attack goal for its actual cached subject as well. */
    public static boolean blocksSubject(Mob observer, Entity subject) {
        return hiddenSubject(observer, subject) && !MonsterIntelligenceRuntime.movementLocked(observer);
    }

    /** Entity navigation hooks never affect an unrelated owner-follow or ambient path. */
    public static boolean blocksCombatNavigation(Mob observer, Entity destination) {
        return observer != null && destination != null && destination == observer.getTarget()
                && blocksSubject(observer, destination);
    }

    /** A current committed volley may still tick, but its voluntary unseen pursuit is not evidence. */
    public static boolean hiddenCombatTarget(Mob observer) {
        return observer != null && hiddenSubject(observer, observer.getTarget());
    }

    private static boolean hiddenSubject(Mob observer, Entity subject) {
        return observer != null && subject != null && subject != observer && reviewed(observer)
                && MonsterIntelligenceRuntime.perceptionOwned(observer)
                && !MonsterIntelligenceRuntime.canSee(observer, subject);
    }

    private static boolean reviewed(Mob observer) {
        if (observer.getClass() == MonsterGuardEntity.class) return true;
        String namespace = BuiltInRegistries.ENTITY_TYPE.getKey(observer.getType()).getNamespace();
        return namespace.equals("minecraft") ? VANILLA.contains(observer.getClass())
                : NativeMonsterProfiles.profile(observer).isPresent();
    }
}
