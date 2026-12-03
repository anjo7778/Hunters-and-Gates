package com.huntersandgates.monster.intelligence;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;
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
 * These profiles describe senses and cognition; they never add attacks or attributes.
 */
public final class NativeMonsterProfiles {
    private static final String DUNGEON_MOB = "fr.saruki.slrdungeons.entity.mob.DungeonMobEntity";
    private static final String DUNGEON_BOSS = "fr.saruki.slrdungeons.entity.boss.DungeonBossEntity";
    private static final String DUNGEON_STATE = "fr.saruki.slrdungeons.entity.ai.MobState";
    private static final String DUNGEON_CONTROLLER = "fr.saruki.slrdungeons.combat.ability.AbilityController";
    private static final Set<String> DUNGEON_ROSTER =
            Set.of("grey_fang", "cave_gnawer", "stone_rat", "alpha_grey_fang");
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

    /** SLR melee runs at 1; expansion melee at 2, with native Float at 0. */
    public static int movementPriority(Mob mob) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("sololeveling")
                && profile(mob).isPresent() ? 0 : 1;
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
