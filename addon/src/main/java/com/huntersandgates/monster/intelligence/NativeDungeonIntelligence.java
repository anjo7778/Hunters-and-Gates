package com.huntersandgates.monster.intelligence;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.power.PowerCombat;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/**
 * Local preparation under the existing SLR encounter population owner. Room plans,
 * unseen spawn markers, exits and rewards are never inputs to a tactical decision.
 * Only the current body's actually visited positions are saved with that body.
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativeDungeonIntelligence {
    public static final String MEMORY_KEY = "huntersgates_dungeon_intelligence_v1";
    public static final int MAX_VISITED_POSITIONS = 8;
    private static final int MAX_VOLUMES = 256;
    // The pinned Minecraft 1.21.1 Mob body expansion, inherited unchanged by both exact dungeon classes.
    private static final double NATIVE_MELEE_REACH = Math.sqrt(2.04F) - .6F;
    private static final ResourceLocation REVIEWED_DUNGEON = ResourceLocation.parse("slrdungeons:grey_fang_cave");
    private static final Set<String> POOLS = Set.of("grey_fang_cave_normal", "grey_fang_cave_boss");
    private static final Set<String> CREATURES = Set.of("grey_fang", "cave_gnawer", "stone_rat", "alpha_grey_fang");
    private static final Set<String> MEMORY_FIELDS = Set.of("schema", "body", "instance", "created", "encounter", "visits");
    private static final Set<String> VISIT_FIELDS = Set.of("position", "seen");
    public record Defense(Vec3 objective, Optional<Vec3> fallback, boolean threatened, int visitedPositions) {}
    public record CurrentAttack(String cue, int sequence, AABB threatenedArea, int remainingWindup) {}
    private record Membership(DungeonInstanceSavedData.Instance instance,
            DungeonInstanceSavedData.EncounterState encounter) {}
    private record Visit(BlockPos position, long seen) {}
    private record AttackReader(Method state, Method action, Method sequence, Method swinging, Method remaining) {}

    private static final ClassValue<Optional<AttackReader>> ATTACK_READERS = new ClassValue<>() {
        @Override protected Optional<AttackReader> computeValue(Class<?> type) {
            if (!Set.of("fr.saruki.slrdungeons.entity.mob.DungeonMobEntity",
                    "fr.saruki.slrdungeons.entity.boss.DungeonBossEntity").contains(type.getName())) return Optional.empty();
            try {
                Method state = read(type, "state"), action = read(type, "currentAction"),
                        sequence = read(type, "actionSequence"), swinging = read(type, "swinging"),
                        remaining = read(type, "ticksToBlow");
                if (!state.getReturnType().isEnum()
                        || !state.getReturnType().getName().equals("fr.saruki.slrdungeons.entity.ai.MobState")
                        || action.getReturnType() != String.class || sequence.getReturnType() != int.class
                        || swinging.getReturnType() != boolean.class || remaining.getReturnType() != int.class)
                    return Optional.empty();
                return Optional.of(new AttackReader(state, action, sequence, swinging, remaining));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unsupported) {
                return Optional.empty();
            }
        }
    };

    private NativeDungeonIntelligence() {}

    /** Markers alone, matching species, and a coincidentally shared target confer no dungeon allegiance. */
    public static boolean allied(Mob first, Mob second) {
        if (first == null || second == null || first.level() != second.level()) return false;
        Membership a = membership(first).orElse(null), b = membership(second).orElse(null);
        return a != null && b != null && a.instance().id().equals(b.instance().id())
                && a.instance().createdGameTime() == b.instance().createdGameTime()
                && a.encounter().key().equals(b.encounter().key());
    }

    /** Called by the existing bounded decision scheduler, never by a second AI tick loop. */
    public static Optional<Defense> observeAndPlan(Mob mob, LivingEntity currentVisibleOpponent) {
        Membership member = membership(mob).orElse(null);
        if (member == null) return Optional.empty();
        var level = (ServerLevel) mob.level();
        var saved = MonsterIntelligenceRuntime.data(level);
        if (!saved.healthy(level.getServer().overworld().getSeed()) || !saved.enabled()) return Optional.empty();
        long now = level.getServer().overworld().getGameTime();
        var visits = readVisits(mob, member, now, saved.settings());
        if (visits == null) return Optional.empty(); // Preserve malformed or future-owned bytes; never reinterpret them.
        boolean changed = false;
        BlockPos current = mob.blockPosition();
        if (mob.onGround() && safePosition(mob, member, current)) {
            int existing = -1;
            for (int i = 0; i < visits.size(); i++)
                if (visits.get(i).position().distSqr(current) < 4) { existing = i; break; }
            if (existing < 0) {
                if (visits.size() == MAX_VISITED_POSITIONS) visits.remove(visits.size() > 1 ? 1 : 0);
                visits.add(new Visit(current.immutable(), now)); changed = true;
            } else if (now - visits.get(existing).seen() >= 100) {
                visits.set(existing, new Visit(visits.get(existing).position(), now)); changed = true;
            }
        }
        if (changed) saveVisits(mob, member, visits);
        if (visits.isEmpty()) return Optional.empty();
        Vec3 objective = Vec3.atBottomCenterOf(visits.getFirst().position());
        boolean visible = currentVisibleOpponent != null && MonsterIntelligenceRuntime.canSee(mob, currentVisibleOpponent);
        boolean threatened = visible && currentVisibleOpponent.position().distanceToSqr(objective) <= 64;
        Optional<Vec3> fallback = Optional.empty();
        if (visible && !NativeMonsterProfiles.actionLocked(mob)) {
            Vec3 threat = currentVisibleOpponent.position();
            double currentDistance = mob.position().distanceToSqr(threat);
            fallback = visits.stream().map(Visit::position)
                    .filter(position -> position.distSqr(mob.blockPosition()) <= 144 && safePosition(mob, member, position))
                    .map(Vec3::atBottomCenterOf)
                    .filter(point -> point.distanceToSqr(mob.position()) >= 1
                            && point.distanceToSqr(threat) > currentDistance + 1 && visiblePoint(mob, point))
                    .max(Comparator.comparingDouble(point -> point.distanceToSqr(threat)));
        }
        return Optional.of(new Defense(objective, fallback, threatened, visits.size()));
    }

    /** Public animation state describes a committed melee strike; no target UUID or future ability is inspected. */
    public static Optional<CurrentAttack> currentAttack(Mob mob) {
        if (!reviewed(mob) || !mob.isAlive() || mob.isRemoved() || mob.isNoAi() || mob.isPassenger()) return Optional.empty();
        AttackReader reader = ATTACK_READERS.get(mob.getClass()).orElse(null);
        if (reader == null) return Optional.empty();
        try {
            if (!(reader.state().invoke(mob) instanceof Enum<?> state) || !state.name().equals("BASIC_ATTACK")
                    || !(Boolean) reader.swinging().invoke(mob)) return Optional.empty();
            String action = (String) reader.action().invoke(mob);
            int sequence = (Integer) reader.sequence().invoke(mob), remaining = (Integer) reader.remaining().invoke(mob);
            if (!Set.of("attack", "attack2", "attack3").contains(action) || sequence < 0 || remaining < 0 || remaining > 100)
                return Optional.empty();
            // Mob's protected helper has no override in either exact class. Reproduce its public-body
            // geometry, plus the pinned landPendingStrike .6 overlap margin, without private access.
            AABB footprint = mob.getBoundingBox().inflate(NATIVE_MELEE_REACH, 0, NATIVE_MELEE_REACH).inflate(.6);
            if (footprint.getSize() > 32 || !Double.isFinite(footprint.getSize())) return Optional.empty();
            return Optional.of(new CurrentAttack("slrdungeons:melee_" + action, sequence, footprint, remaining));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unsupported) {
            return Optional.empty();
        }
    }

    @SubscribeEvent
    public static void committedAttack(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel)) return;
        currentAttack(mob).ifPresent(attack -> MonsterIntelligenceRuntime.observeAreaAttack(mob, attack.cue(),
                attack.sequence(), attack.threatenedArea(), attack.remainingWindup()));
    }

    private static Optional<Membership> membership(Mob mob) {
        if (!reviewed(mob) || !(mob.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !mob.isAlive() || mob.isRemoved()) return Optional.empty();
        CompoundTag tags = mob.getPersistentData();
        if (!tags.contains(DungeonMobLevelAdapter.INSTANCE_TAG, Tag.TAG_STRING)
                || !tags.contains(DungeonMobLevelAdapter.ENCOUNTER_TAG, Tag.TAG_STRING)
                || !tags.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)) return Optional.empty();
        String instanceId = tags.getString(DungeonMobLevelAdapter.INSTANCE_TAG);
        String encounterKey = tags.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG);
        if (instanceId.length() != 36 || encounterKey.isBlank() || encounterKey.length() > 128
                || encounterKey.chars().anyMatch(Character::isISOControl)) return Optional.empty();
        try {
            UUID id = UUID.fromString(instanceId);
            if (!id.toString().equals(instanceId)) return Optional.empty();
            var instance = DungeonInstanceSavedData.get(level.getServer()).getInstance(id).orElse(null);
            if (instance == null || instance.completed() || !REVIEWED_DUNGEON.equals(instance.dungeonId())
                    || !level.dimension().equals(instance.dimension()) || instance.occupiedVolumes().isEmpty()
                    || instance.occupiedVolumes().size() > MAX_VOLUMES
                    || instance.occupiedVolumes().stream().noneMatch(volume -> volume.contains(mob.blockPosition())))
                return Optional.empty();
            var encounter = instance.encounter(encounterKey).orElse(null);
            if (encounter == null || !encounter.activated() || encounter.completed()
                    || !encounter.trackedMobs().contains(mob.getUUID())
                    || !encounter.poolId().getNamespace().equals("slrdungeons") || !POOLS.contains(encounter.poolId().getPath()))
                return Optional.empty();
            return Optional.of(new Membership(instance, encounter));
        } catch (IllegalArgumentException | LinkageError unsupported) {
            return Optional.empty();
        }
    }

    private static boolean reviewed(Mob mob) {
        if (mob == null) return false;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return id.getNamespace().equals("slrdungeons") && CREATURES.contains(id.getPath())
                && NativeMonsterProfiles.profile(mob).isPresent();
    }
    private static List<Visit> readVisits(Mob mob, Membership member, long now, IntelligenceSettings settings) {
        CompoundTag data = mob.getPersistentData();
        if (!data.contains(MEMORY_KEY)) return new ArrayList<>();
        if (!data.contains(MEMORY_KEY, Tag.TAG_COMPOUND)) return null;
        CompoundTag memory = data.getCompound(MEMORY_KEY);
        if (!memory.getAllKeys().equals(MEMORY_FIELDS) || !memory.contains("schema", Tag.TAG_INT) || memory.getInt("schema") != 1
                || !memory.hasUUID("body") || !memory.getUUID("body").equals(mob.getUUID())
                || !memory.hasUUID("instance") || !memory.getUUID("instance").equals(member.instance().id())
                || !memory.contains("created", Tag.TAG_LONG) || memory.getLong("created") != member.instance().createdGameTime()
                || !memory.contains("encounter", Tag.TAG_STRING) || !memory.getString("encounter").equals(member.encounter().key())
                || !(memory.get("visits") instanceof ListTag list) || list.size() > MAX_VISITED_POSITIONS
                || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND) return null;
        var visits = new ArrayList<Visit>();
        var positions = new HashSet<Long>();
        for (Tag raw : list) {
            CompoundTag row = (CompoundTag) raw;
            if (!row.getAllKeys().equals(VISIT_FIELDS) || !row.contains("position", Tag.TAG_LONG)
                    || !row.contains("seen", Tag.TAG_LONG) || row.getLong("seen") < 0 || row.getLong("seen") > now
                    || !positions.add(row.getLong("position"))) return null;
            BlockPos position = BlockPos.of(row.getLong("position"));
            if (!contains(member, position)) return null;
            if (!settings.retention().expired(row.getLong("seen"), now)) visits.add(new Visit(position, row.getLong("seen")));
        }
        return visits;
    }
    private static void saveVisits(Mob mob, Membership member, List<Visit> visits) {
        var memory = new CompoundTag();
        memory.putInt("schema", 1); memory.putUUID("body", mob.getUUID());
        memory.putUUID("instance", member.instance().id()); memory.putLong("created", member.instance().createdGameTime());
        memory.putString("encounter", member.encounter().key());
        var list = new ListTag();
        for (Visit visit : visits) {
            var row = new CompoundTag(); row.putLong("position", visit.position().asLong()); row.putLong("seen", visit.seen()); list.add(row);
        }
        memory.put("visits", list); mob.getPersistentData().put(MEMORY_KEY, memory);
    }
    private static boolean contains(Membership member, BlockPos point) {
        return member.instance().occupiedVolumes().stream().anyMatch(volume -> volume.contains(point));
    }
    private static boolean safePosition(Mob mob, Membership member, BlockPos position) {
        var level = (ServerLevel) mob.level();
        if (!contains(member, position) || !level.hasChunkAt(position) || !level.hasChunkAt(position.below())) return false;
        Vec3 destination = Vec3.atBottomCenterOf(position);
        var body = mob.getBoundingBox().move(destination.subtract(mob.position()));
        return PowerCombat.isLoadedAndUnobstructed(level, mob, body)
                && level.getBlockState(position.below()).isFaceSturdy(level, position.below(), Direction.UP)
                && !level.containsAnyLiquid(body);
    }
    private static boolean visiblePoint(Mob mob, Vec3 point) {
        Vec3 end = point.add(0, mob.getEyeHeight(), 0), start = mob.getEyePosition();
        Vec3 facing = Vec3.directionFromRotation(mob.getXRot(), mob.getYHeadRot());
        double fov = NativeMonsterProfiles.profile(mob).orElseThrow().fieldOfView();
        return (start.distanceToSqr(end) < .25 || facing.dot(end.subtract(start).normalize()) >= Math.cos(Math.toRadians(fov / 2)))
                && PowerCombat.blockedEnd((ServerLevel) mob.level(), mob, start, end).distanceToSqr(end) < .0001;
    }
    private static Method read(Class<?> type, String name) throws NoSuchMethodException {
        Method method = type.getMethod(name);
        if (Modifier.isStatic(method.getModifiers()) || !Modifier.isPublic(method.getDeclaringClass().getModifiers()))
            throw new NoSuchMethodException(name);
        return method;
    }
}
