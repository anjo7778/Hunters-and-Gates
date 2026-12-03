package com.huntersandgates.food.world;

import java.util.Locale;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.phys.Vec3;

/** Stable native villagers for a food district. Native navigation supplies all movement and arrival evidence. */
public final class FoodWorldActors {
    public static final String OWNER_KEY = "huntersgates_food_actor";
    private static final String ROLE_KEY = "huntersgates_food_role";
    private static final String BUSINESS_KEY = "huntersgates_food_business";
    private static final String LAST_REQUEST = "huntersgates_food_last_path";
    private static final String LAST_PROGRESS = "huntersgates_food_last_progress";
    private static final String LAST_POSITION = "huntersgates_food_last_pos";
    public enum Status { ARRIVED, MOVING, BLOCKED, UNLOADED, MISSING, FOREIGN, DEAD }
    public record EnsureResult(Status status, Villager actor, boolean created) {}
    private FoodWorldActors() {}

    /**
     * allowCreate may be true only for an identity that the saved economy has never materialized.
     * An established UUID that is not loaded is never replaced. This also prevents resurrecting a dead employee.
     */
    public static EnsureResult ensureOnce(ServerLevel level, UUID actorId, String name, String businessId,
                                         String role, BlockPos home, boolean allowCreate) {
        requireThread(level);
        Entity existing = level.getEntity(actorId);
        if (existing != null) {
            if (!(existing instanceof Villager actor) || !actor.getPersistentData().getBoolean(OWNER_KEY))
                return new EnsureResult(Status.FOREIGN, null, false);
            if (!actor.isAlive()) return new EnsureResult(Status.DEAD, actor, false);
            return new EnsureResult(Status.ARRIVED, actor, false);
        }
        if (!allowCreate) return new EnsureResult(level.hasChunkAt(home) ? Status.MISSING : Status.UNLOADED, null, false);
        if (!FoodDistrictBuilder.walkable(level, home)) return new EnsureResult(level.hasChunkAt(home) ? Status.BLOCKED : Status.UNLOADED, null, false);
        // Check all already loaded levels before attempting a new entity with this identity.
        for (ServerLevel other : level.getServer().getAllLevels()) if (other != level && other.getEntity(actorId) != null)
            return new EnsureResult(Status.FOREIGN, null, false);
        var actor = new Villager(EntityType.VILLAGER, level, VillagerType.PLAINS);
        actor.setUUID(actorId); actor.setPos(home.getX() + .5, home.getY(), home.getZ() + .5);
        actor.setCustomName(Component.literal(name)); actor.setCustomNameVisible(true); actor.setPersistenceRequired(); actor.setCanPickUpLoot(false);
        if (actor.getAttribute(Attributes.FOLLOW_RANGE) != null) actor.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(32);
        actor.getPersistentData().putBoolean(OWNER_KEY, true);
        actor.getPersistentData().putString(ROLE_KEY, role);
        actor.getPersistentData().putString(BUSINESS_KEY, businessId);
        actor.setVillagerData(actor.getVillagerData().setProfession(profession(role)));
        actor.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), home));
        if (!level.noCollision(actor)) return new EnsureResult(Status.BLOCKED, null, false);
        if (!level.addFreshEntity(actor)) return new EnsureResult(Status.BLOCKED, null, false);
        return new EnsureResult(Status.ARRIVED, actor, true);
    }

    public static Status move(ServerLevel level, UUID actorId, BlockPos destination, double radius) {
        requireThread(level);
        if (!Double.isFinite(radius) || radius < .25 || radius > 4) throw new IllegalArgumentException("Invalid arrival radius");
        Entity entity = level.getEntity(actorId);
        if (entity == null) return level.hasChunkAt(destination) ? Status.MISSING : Status.UNLOADED;
        if (!(entity instanceof Villager actor) || !actor.getPersistentData().getBoolean(OWNER_KEY)) return Status.FOREIGN;
        if (!actor.isAlive()) return Status.DEAD;
        if (!level.hasChunkAt(destination) || !level.hasChunkAt(actor.blockPosition())) return Status.UNLOADED;
        if (!FoodDistrictBuilder.walkable(level, destination)) return Status.BLOCKED;
        Vec3 target = Vec3.atBottomCenterOf(destination);
        if (actor.distanceToSqr(target) <= radius * radius) {
            actor.getNavigation().stop(); actor.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            actor.getBrain().eraseMemory(MemoryModuleType.PATH);
            actor.getPersistentData().putLong(LAST_PROGRESS, level.getGameTime());
            return Status.ARRIVED;
        }
        long tick = level.getGameTime(); var tag = actor.getPersistentData();
        BlockPos old = BlockPos.of(tag.getLong(LAST_POSITION));
        if (!tag.contains(LAST_PROGRESS) || actor.blockPosition().distSqr(old) >= 1) {
            tag.putLong(LAST_PROGRESS, tick); tag.putLong(LAST_POSITION, actor.blockPosition().asLong());
        }
        if (!tag.contains(LAST_REQUEST) || tick - tag.getLong(LAST_REQUEST) >= 20) {
            actor.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(destination, .65f, 0));
            boolean path = actor.getNavigation().moveTo(target.x, target.y, target.z, .65);
            tag.putLong(LAST_REQUEST, tick);
            if (!path) return Status.BLOCKED;
        }
        return tick - tag.getLong(LAST_PROGRESS) > 200 ? Status.BLOCKED : Status.MOVING;
    }

    /** Routes long cross-district walks along the actual connected front/left service lanes in <=10-block legs. */
    public static Status moveAlongDistrict(ServerLevel level, UUID actorId, FoodDistrictPlan plan, BlockPos destination, double radius) {
        requireThread(level);
        Villager actor = loaded(level, actorId);
        if (actor == null) return level.hasChunkAt(destination) ? Status.MISSING : Status.UNLOADED;
        if (!actor.isAlive()) return Status.DEAD;
        if (actor.distanceToSqr(Vec3.atBottomCenterOf(destination)) <= radius * radius) return move(level, actorId, destination, radius);
        var tag = actor.getPersistentData();
        String routeKey = plan.fingerprint() + ":" + destination.asLong();
        if (!routeKey.equals(tag.getString("huntersgates_food_route_target"))) {
            var points = districtRoute(plan, actor.blockPosition(), destination);
            tag.putString("huntersgates_food_route_target", routeKey);
            tag.putLongArray("huntersgates_food_route", points.stream().mapToLong(BlockPos::asLong).toArray());
            tag.putInt("huntersgates_food_route_index", 0);
        }
        long[] route = tag.getLongArray("huntersgates_food_route");
        int index = Math.max(0, tag.getInt("huntersgates_food_route_index"));
        while (index < route.length && actor.distanceToSqr(Vec3.atBottomCenterOf(BlockPos.of(route[index]))) <= 1.3 * 1.3) index++;
        tag.putInt("huntersgates_food_route_index", index);
        if (index >= route.length) return move(level, actorId, destination, radius);
        Status leg = move(level, actorId, BlockPos.of(route[index]), Math.min(radius, 1.3));
        // Reaching an intermediate waypoint never authorizes the delivery at the final destination.
        return leg == Status.ARRIVED ? Status.MOVING : leg;
    }

    public static List<BlockPos> districtRoute(FoodDistrictPlan plan, BlockPos current, BlockPos destination) {
        FoodDistrictPlan.Site source = plan.siteAt(current);
        if (source == null) source = plan.sites().stream().min(Comparator.comparingDouble(s -> s.entrance().distSqr(current))).orElseThrow();
        FoodDistrictPlan.Site target = plan.siteAt(destination);
        if (target == null) target = plan.sites().stream().min(Comparator.comparingDouble(s -> s.entrance().distSqr(destination))).orElseThrow();
        if (source.id().equals(target.id()) && source.contains(current)) return List.of(destination.immutable());
        var corners = new ArrayList<BlockPos>();
        corners.add(source.entrance());
        corners.add(source.floorOrigin().offset(8, 1, -2));
        corners.add(new BlockPos(plan.origin().getX() - 2, source.floorOrigin().getY() + 1, source.floorOrigin().getZ() - 2));
        corners.add(new BlockPos(plan.origin().getX() - 2, target.floorOrigin().getY() + 1, target.floorOrigin().getZ() - 2));
        corners.add(target.floorOrigin().offset(8, 1, -2));
        corners.add(target.entrance()); corners.add(destination.immutable());
        var route = new ArrayList<BlockPos>(); BlockPos previous = current;
        for (BlockPos corner : corners) {
            int distance = Math.max(Math.abs(corner.getX() - previous.getX()), Math.abs(corner.getZ() - previous.getZ()));
            int legs = Math.max(1, (distance + 9) / 10);
            for (int i = 1; i <= legs; i++) {
                BlockPos point = new BlockPos(previous.getX() + (corner.getX() - previous.getX()) * i / legs,
                        corner.getY(), previous.getZ() + (corner.getZ() - previous.getZ()) * i / legs);
                if (route.isEmpty() || !route.getLast().equals(point)) route.add(point);
            }
            previous = corner;
        }
        return List.copyOf(route);
    }

    public static Villager loaded(ServerLevel level, UUID id) {
        Entity actor = level.getEntity(id);
        return actor instanceof Villager villager && villager.getPersistentData().getBoolean(OWNER_KEY) ? villager : null;
    }
    /** Register on the event bus: only the ledger-owned workforce is excluded from vanilla crop harvesting. */
    public static void restrictNativeFarming(net.neoforged.neoforge.event.entity.EntityMobGriefingEvent event) {
        if (isFoodActor(event.getEntity())) event.setCanGrief(false);
    }
    public static boolean isFoodActor(Entity actor) { return actor instanceof Villager && actor.getPersistentData().getBoolean(OWNER_KEY); }
    public static String businessId(Entity actor) { return isFoodActor(actor) ? actor.getPersistentData().getString(BUSINESS_KEY) : ""; }
    public static String role(Entity actor) { return isFoodActor(actor) ? actor.getPersistentData().getString(ROLE_KEY) : ""; }
    private static VillagerProfession profession(String role) {
        return switch (role.toUpperCase(Locale.ROOT)) {
            case "FARMER", "GROWER", "RANCHER" -> VillagerProfession.FARMER;
            case "FISHER", "FISHERMAN" -> VillagerProfession.FISHERMAN;
            case "CHEF", "COOK", "BUTCHER", "PROCESSOR" -> VillagerProfession.BUTCHER;
            default -> VillagerProfession.NONE;
        };
    }
    private static void requireThread(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Food actors must run on the server thread");
    }
}
