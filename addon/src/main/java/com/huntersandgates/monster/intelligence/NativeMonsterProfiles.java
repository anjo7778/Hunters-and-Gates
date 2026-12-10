package com.huntersandgates.monster.intelligence;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.solocraft.entity.DemonEntity;
import net.solocraft.entity.DemonKnightEntity;
import net.solocraft.entity.GreenOrcEntity;
import net.solocraft.entity.HighOrcEntity;
import net.solocraft.entity.MiniGemGolemEntity;
import net.solocraft.entity.OrcEntity;
import net.solocraft.entity.SkeletonWarriorEntity;
import net.solocraft.entity.SteelFangWolfEntity;
import net.solocraft.entity.SteelFangedLycanEntity;
import net.solocraft.entity.StoneGolemEntity;

/**
 * Locomotion adapters audited against SLR 1.3.3 and SLR Dungeons 0.34.1-beta.
 * Registry identity and the concrete implementation must both match. An unreviewed
 * boss, shadow, summon, or third-party subclass keeps its native combat owner.
 * In particular SilladBossCombatManager independently owns navigation even while
 * its action enum is IDLE, so Sillad is deliberately outside this movement roster.
 * These profiles describe senses and cognition; they never add attacks or attributes.
 */
public final class NativeMonsterProfiles {
    private static final String DUNGEON_MOB = "fr.saruki.slrdungeons.entity.mob.DungeonMobEntity";
    private static final String DUNGEON_BOSS = "fr.saruki.slrdungeons.entity.boss.DungeonBossEntity";
    private static final String DUNGEON_STATE = "fr.saruki.slrdungeons.entity.ai.MobState";
    private static final String DUNGEON_CONTROLLER = "fr.saruki.slrdungeons.combat.ability.AbilityController";
    private static final Set<String> DUNGEON_ROSTER =
            Set.of("grey_fang", "cave_gnawer", "stone_rat", "alpha_grey_fang");
    private static final Set<Class<? extends Mob>> VANILLA_BODIES = Set.of(Zombie.class, Husk.class, Drowned.class,
            Skeleton.class, Stray.class, WitherSkeleton.class, Pillager.class, Vindicator.class, Evoker.class,
            Witch.class, Spider.class, CaveSpider.class, Creeper.class, EnderMan.class, Ravager.class, Blaze.class);
    private static final String EPIC_NATIVE_CHASE = "yesman.epicfight.world.entity.ai.goal.TargetChasingGoal";
    private static final MonsterIntelligenceAdapters.Profile ORC =
            new MonsterIntelligenceAdapters.Profile("orc", false, false, false, true, 24, 12, 140);
    private static final MonsterIntelligenceAdapters.Profile DEMON =
            new MonsterIntelligenceAdapters.Profile("demon", false, true, false, true, 28, 12, 140);
    private static final MonsterIntelligenceAdapters.Profile WOLF =
            new MonsterIntelligenceAdapters.Profile("beast", false, true, false, false, 24, 16, 160);
    private static final MonsterIntelligenceAdapters.Profile GOLEM =
            new MonsterIntelligenceAdapters.Profile("golem", false, true, false, false, 20, 10, 130);
    private static final MonsterIntelligenceAdapters.Profile SKELETON =
            new MonsterIntelligenceAdapters.Profile("undead", false, true, false, true, 24, 10, 135);

    private record DungeonReader(Method movementLocked, Method swinging, Method state,
            Method controller, Method busy) {
        boolean locked(Mob mob) throws ReflectiveOperationException {
            Object nativeState = state.invoke(mob);
            Object nativeController = controller.invoke(mob);
            return !(nativeState instanceof Enum<?> value)
                    || !(value.name().equals("IDLE") || value.name().equals("CHASE"))
                    || nativeController == null
                    || (Boolean) movementLocked.invoke(mob)
                    || (Boolean) swinging.invoke(mob)
                    || (Boolean) busy.invoke(nativeController);
        }
    }

    /** The expansion is optional. Only its two exact reviewed classes are inspected. */
    private static final ClassValue<Optional<DungeonReader>> DUNGEON_READERS = new ClassValue<>() {
        @Override protected Optional<DungeonReader> computeValue(Class<?> type) {
            if (!type.getName().equals(DUNGEON_MOB) && !type.getName().equals(DUNGEON_BOSS))
                return Optional.empty();
            try {
                Method locked = publicMethod(type, "movementLocked");
                Method swinging = publicMethod(type, "swinging");
                Method state = publicMethod(type, "state");
                Method controller = publicMethod(type, "abilityController");
                if (locked.getReturnType() != boolean.class || swinging.getReturnType() != boolean.class
                        || !state.getReturnType().isEnum()
                        || !state.getReturnType().getName().equals(DUNGEON_STATE)
                        || !controller.getReturnType().getName().equals(DUNGEON_CONTROLLER))
                    return Optional.empty();
                Method busy = publicMethod(controller.getReturnType(), "isBusy");
                if (busy.getReturnType() != boolean.class) return Optional.empty();
                return Optional.of(new DungeonReader(locked, swinging, state, controller, busy));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unsupported) {
                return Optional.empty();
            }
        }
    };

    private NativeMonsterProfiles() {}

    public static Optional<MonsterIntelligenceAdapters.Profile> profile(Mob mob) {
        if (mob == null) return Optional.empty();
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (id.getNamespace().equals("sololeveling")) {
            return Optional.ofNullable(switch (id.getPath()) {
                case "orc" -> exact(mob, OrcEntity.class) ? ORC : null;
                case "green_orc" -> exact(mob, GreenOrcEntity.class) ? ORC : null;
                case "high_orc" -> exact(mob, HighOrcEntity.class) ? ORC : null;
                case "demon" -> exact(mob, DemonEntity.class) ? DEMON : null;
                case "demon_knight" -> exact(mob, DemonKnightEntity.class) ? DEMON : null;
                case "steel_fang_wolf" -> exact(mob, SteelFangWolfEntity.class) ? WOLF : null;
                case "steel_fanged_lycan" -> exact(mob, SteelFangedLycanEntity.class) ? WOLF : null;
                case "stone_golem" -> exact(mob, StoneGolemEntity.class) ? GOLEM : null;
                case "mini_gem_golem" -> exact(mob, MiniGemGolemEntity.class) ? GOLEM : null;
                case "skeleton_warrior" -> exact(mob, SkeletonWarriorEntity.class) ? SKELETON : null;
                default -> null;
            });
        }
        if (!id.getNamespace().equals("slrdungeons") || !DUNGEON_ROSTER.contains(id.getPath()))
            return Optional.empty();
        boolean boss = id.getPath().equals("alpha_grey_fang");
        if (!mob.getClass().getName().equals(boss ? DUNGEON_BOSS : DUNGEON_MOB)
                || DUNGEON_READERS.get(mob.getClass()).isEmpty()) return Optional.empty();
        // Native follow ranges in GreyFangCave are 24 / 20 / 16 / 40 blocks.
        // Sight remains local even for the boss; its rank and phase are not perception inputs.
        double sight = switch (id.getPath()) {
            case "cave_gnawer" -> 20;
            case "stone_rat" -> 16;
            case "alpha_grey_fang" -> 32;
            default -> 24;
        };
        return Optional.of(new MonsterIntelligenceAdapters.Profile(
                "beast", boss, true, false, false, sight, boss ? 20 : 16, 160));
    }

    /**
     * Native attack owners retain every wind-up, strike, recovery and phase transition.
     * Even an expansion ability that allows walking owns that walk until it completes.
     */
    public static boolean actionLocked(Mob mob) {
        if (mob == null) return true;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (id.getNamespace().equals("minecraft")) {
            // These native commitments do not all use LivingEntity.isUsingItem
            // or swinging. Read their actual current state, never a cooldown or
            // a prediction of which spell/attack the owner will choose next.
            return switch (mob) {
                case Witch witch -> witch.isDrinkingPotion();
                case SpellcasterIllager caster -> caster.isCastingSpell();
                case Creeper creeper -> creeper.isIgnited() || creeper.getSwellDir() > 0 || creeper.getSwelling(1) > 0;
                case Ravager ravager -> ravager.getAttackTick() > 0 || ravager.getStunnedTick() > 0 || ravager.getRoarTick() > 0;
                // Pinned Blaze.isOnFire exposes its native charged-volley flag.
                case Blaze blaze -> blaze.isOnFire();
                default -> false;
            };
        }
        if (!id.getNamespace().equals("sololeveling") && !id.getNamespace().equals("slrdungeons"))
            return false;
        if (profile(mob).isEmpty()) return true;
        if (!mob.isAlive() || mob.isDeadOrDying() || mob.isInWaterOrBubble() || mob.isInLava())
            return true;
        if (id.getNamespace().equals("slrdungeons")) {
            // BossArrival in the pinned expansion owns and releases this exact cinematic hold.
            if (mob.getPersistentData().contains("slrdungeons_cinematic_hold")) return true;
            try {
                return DUNGEON_READERS.get(mob.getClass()).orElseThrow().locked(mob);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unsupported) {
                return true;
            }
        }
        return switch (mob) {
            case OrcEntity value -> busy(value.animationprocedure, value.getSyncedAnimation(),
                    value.getEntityData().get(OrcEntity.SHOOT));
            case GreenOrcEntity value -> busy(value.animationprocedure, value.getSyncedAnimation(),
                    value.getEntityData().get(GreenOrcEntity.SHOOT));
            case HighOrcEntity value -> busy(value.animationprocedure, value.getSyncedAnimation(),
                    value.getEntityData().get(HighOrcEntity.SHOOT));
            case DemonEntity value -> busy(value.animationprocedure, value.getSyncedAnimation(),
                    value.getEntityData().get(DemonEntity.SHOOT));
            case DemonKnightEntity value -> !"empty".equals(value.animationprocedure);
            case SteelFangWolfEntity value -> busy(value.animationprocedure, value.getSyncedAnimation(),
                    value.getEntityData().get(SteelFangWolfEntity.SHOOT));
            case SteelFangedLycanEntity value -> busy(value.animationprocedure, value.getSyncedAnimation(),
                    value.getEntityData().get(SteelFangedLycanEntity.SHOOT));
            case StoneGolemEntity value -> busy(value.animationprocedure, value.getSyncedAnimation(),
                    value.getEntityData().get(StoneGolemEntity.SHOOT));
            case MiniGemGolemEntity value -> busy(value.animationprocedure, value.getSyncedAnimation(),
                    value.getEntityData().get(MiniGemGolemEntity.SHOOT));
            case SkeletonWarriorEntity value -> value.deathTime > 0
                    || busy(value.animationprocedure, value.getSyncedAnimation(),
                            value.getEntityData().get(SkeletonWarriorEntity.SHOOT));
            default -> true;
        };
    }

    /**
     * SLR melee runs at 1; expansion melee at 2, with native Float at 0.
     * Epic Fight's exact reviewed vanilla chase runs at 1. Its AnimatedAttackGoal
     * has no MOVE flag and retains its attack owner; current animation locks still
     * make the temporary cognition movement yield before/during a native strike.
     */
    public static int movementPriority(Mob mob) {
        String namespace = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace();
        if (namespace.equals("sololeveling") && profile(mob).isPresent()) return 0;
        if (namespace.equals("minecraft") && VANILLA_BODIES.contains(mob.getClass())) {
            // Exact goal implementation + concrete supported body + actual flags,
            // not a package prefix or a generic override of arbitrary mod AI.
            for (var goal : mob.goalSelector.getAvailableGoals()) {
                if (goal.getPriority() == 1 && goal.isInterruptable()
                        && goal.getGoal().getClass().getName().equals(EPIC_NATIVE_CHASE)
                        && goal.getFlags().equals(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK))) return 0;
            }
        }
        return 1;
    }

    private static boolean exact(Mob mob, Class<? extends Mob> type) { return mob.getClass() == type; }
    private static boolean busy(String procedure, String animation, boolean shooting) {
        // These are the pinned constructors' literal idle sentinels, not empty strings.
        return shooting || !"empty".equals(procedure) || !"undefined".equals(animation);
    }
    private static Method publicMethod(Class<?> type, String name) throws NoSuchMethodException {
        Method method = type.getMethod(name);
        if (Modifier.isStatic(method.getModifiers()) || !Modifier.isPublic(method.getDeclaringClass().getModifiers()))
            throw new NoSuchMethodException(name);
        return method;
    }
}
