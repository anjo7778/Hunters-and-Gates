package com.huntersandgates.food.world;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.DoNothing;
import net.minecraft.world.entity.ai.behavior.InteractWithDoor;
import net.minecraft.world.entity.ai.behavior.LookAtTargetSink;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.behavior.Swim;
import net.minecraft.world.entity.ai.behavior.VillagerGoalPackages;
import net.minecraft.world.entity.ai.behavior.VillagerPanicTrigger;
import net.minecraft.world.entity.ai.behavior.WakeUp;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.schedule.Schedule;
import net.minecraft.world.phys.Vec3;

/** Stable native villagers for a food district. Native navigation supplies all movement and arrival evidence. */
public final class FoodWorldActors {
    public static final String OWNER_KEY = "huntersgates_food_actor";
    private static final String ROLE_KEY = "huntersgates_food_role";
    private static final String BUSINESS_KEY = "huntersgates_food_business";
    private static final String LAST_REQUEST = "huntersgates_food_last_path";
    private static final String LAST_PROGRESS = "huntersgates_food_last_progress";
    private static final String LAST_POSITION = "huntersgates_food_last_pos";
    private static final Map<Villager,Brain<?>> MANAGED_BRAINS = new WeakHashMap<>();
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
            configureFoodBrain(level,actor);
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
        configureFoodBrain(level,actor);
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
        configureFoodBrain(level,actor);
        // Panic retains its real native escape target; a paid job does not force an endangered worker back.
        if (actor.getBrain().isActive(Activity.PANIC)) return Status.BLOCKED;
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

    /** Conservative local Citylife handoff only. Long-distance freight must
     * use a separately admitted route; this helper never spawns or relocates
     * a body and never credits an unloaded arrival. */
    public static final int MAX_CITY_WALK=24;
    public static final double CITY_ARRIVAL_RADIUS=1.4;
    public static Status moveCityCourier(ServerLevel level,UUID actorId,String sourceBusiness,BlockPos destination){
        return moveCityCourier(level,actorId,sourceBusiness,destination,CITY_ARRIVAL_RADIUS);
    }
    private static Status moveCityCourier(ServerLevel level,UUID actorId,String sourceBusiness,BlockPos destination,double radius){
        requireThread(level);
        if(!Double.isFinite(radius)||radius<.25||radius>CITY_ARRIVAL_RADIUS)throw new IllegalArgumentException("Invalid local arrival radius");
        if(actorId==null||sourceBusiness==null||destination==null)return Status.MISSING;
        Entity entity=level.getEntity(actorId);
        if(entity==null)return level.hasChunkAt(destination)?Status.MISSING:Status.UNLOADED;
        if(!(entity instanceof Villager actor)||!isFoodActor(actor)||!sourceBusiness.equals(businessId(actor))
                ||!"DRIVER".equals(role(actor)))return Status.FOREIGN;
        if(!actor.isAlive())return Status.DEAD;
        if(actor.isPassenger()||actor.isNoAi())return holdCityCourier(level,actorId,sourceBusiness,Status.BLOCKED);
        Vec3 target=Vec3.atBottomCenterOf(destination);
        if(actor.distanceToSqr(target)>MAX_CITY_WALK*MAX_CITY_WALK)
            return holdCityCourier(level,actorId,sourceBusiness,Status.BLOCKED);
        if(!citySearchLoaded(level,actor,destination))return holdCityCourier(level,actorId,sourceBusiness,Status.UNLOADED);
        if(!FoodDistrictBuilder.walkable(level,destination)||!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,actor.position(),target))
            return holdCityCourier(level,actorId,sourceBusiness,Status.BLOCKED);
        return move(level,actorId,destination,radius);
    }

    /** Reissue the original route for this same loaded source employee when
     * native entity storage is older than a saved regional cargo leg. The
     * district lanes and the existing 24-block local walker retain their own
     * loadedness, path and actual-arrival checks; this never creates a body. */
    public static Status moveRegionalCourier(ServerLevel level, UUID actorId, String sourceBusiness,
                                             FoodDistrictPlan plan, BlockPos terminal, FoodRegionalCourierRoute.Goal goal) {
        requireThread(level);
        if (actorId == null || sourceBusiness == null || terminal == null) return Status.MISSING;
        Entity entity = level.getEntity(actorId);
        if (entity == null) return level.hasChunkAt(terminal) ? Status.MISSING : Status.UNLOADED;
        if (!(entity instanceof Villager actor) || !isFoodActor(actor) || !sourceBusiness.equals(businessId(actor))
                || !"DRIVER".equals(role(actor))) return Status.FOREIGN;
        if (!actor.isAlive()) return Status.DEAD;
        if (actor.isPassenger() || actor.isNoAi() || actor.getBrain().isActive(Activity.PANIC))
            return holdCityCourier(level, actorId, sourceBusiness, Status.BLOCKED);
        var step = FoodRegionalCourierRoute.next(plan, sourceBusiness, terminal, actor.position(), goal);
        double radius = FoodRegionalCourierRoute.arrivalRadius(goal, step);
        Status movement = switch (step.path()) {
            case DISTRICT -> moveAlongDistrict(level, actorId, plan, step.target(), radius);
            case LOCAL -> moveCityCourier(level, actorId, sourceBusiness, step.target(), radius);
            case BLOCKED -> holdCityCourier(level, actorId, sourceBusiness, Status.BLOCKED);
        };
        return movement == Status.ARRIVED && !step.finalDestination() ? Status.MOVING : movement;
    }

    /** Read-only admission preflight: the original living driver is at the
     * source dock, not returning from a prior job or using another vehicle.
     * Endpoint and chunk checks are not proof of a complete navigable path. */
    public static boolean cityCourierAtDock(ServerLevel level,UUID id,String sourceBusiness,BlockPos dock,BlockPos destination){
        requireThread(level);
        if(id==null||sourceBusiness==null||dock==null||destination==null)return false;
        var actor=loaded(level,id);
        return actor!=null&&actor.isAlive()&&!actor.isPassenger()&&!actor.isNoAi()
                &&sourceBusiness.equals(businessId(actor))&&"DRIVER".equals(role(actor))
                &&!actor.getBrain().isActive(Activity.PANIC)
                &&actor.distanceToSqr(Vec3.atBottomCenterOf(dock))<=CITY_ARRIVAL_RADIUS*CITY_ARRIVAL_RADIUS
                &&actor.distanceToSqr(Vec3.atBottomCenterOf(destination))<=MAX_CITY_WALK*MAX_CITY_WALK
                &&citySearchLoaded(level,actor,destination)&&FoodDistrictBuilder.walkable(level,dock)
                &&FoodDistrictBuilder.walkable(level,destination);
    }

    private static boolean citySearchLoaded(ServerLevel level,Villager actor,BlockPos destination){
        // Native follow range is 32; require the surrounding search region
        // to be present, rather than issuing a path into absent chunks.
        int minX=Math.min(actor.getBlockX()-40,destination.getX()-8),maxX=Math.max(actor.getBlockX()+40,destination.getX()+8);
        int minZ=Math.min(actor.getBlockZ()-40,destination.getZ()-8),maxZ=Math.max(actor.getBlockZ()+40,destination.getZ()+8);
        for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)
            for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)
                if(level.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }

    /** Only the original authenticated courier's navigation may be held.
     * Panic retains its own escape target and a passenger stays with transit. */
    public static Status holdCityCourier(ServerLevel level,UUID actorId,String sourceBusiness,Status reason){
        requireThread(level);
        if(actorId==null||sourceBusiness==null)return reason;
        var actor=loaded(level,actorId);
        if(actor!=null&&actor.isAlive()&&!actor.isPassenger()
                &&sourceBusiness.equals(businessId(actor))&&"DRIVER".equals(role(actor))
                &&!actor.getBrain().isActive(Activity.PANIC)){
            actor.getNavigation().stop();actor.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            actor.getBrain().eraseMemory(MemoryModuleType.PATH);
        }
        return reason;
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

    /**
     * FoodEconomy owns work, dining and delivery schedules. Vanilla job-seeking is a second scheduler:
     * GoToPotentialJobSite replaces WALK_TARGET every tick and can redirect a courier to a nearby barrel.
     * Rebuild only these tagged villagers' behavior packages, retaining Minecraft's actual locomotion,
     * door interaction, swimming, looking and panic escape. Native sensors and persistent identity remain.
     * A reloaded/refreshed Brain is configured once on its next materialization or movement request.
     */
    private static void configureFoodBrain(ServerLevel level,Villager actor) {
        Brain<Villager> brain=actor.getBrain();
        if(MANAGED_BRAINS.get(actor)==brain)return;
        brain.stopAll(level,actor);
        actor.getNavigation().stop();
        releaseJobPoi(level,brain,MemoryModuleType.POTENTIAL_JOB_SITE);
        releaseJobPoi(level,brain,MemoryModuleType.JOB_SITE);
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        brain.eraseMemory(MemoryModuleType.PATH);
        brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        brain.removeAllBehaviors();
        brain.setSchedule(Schedule.EMPTY);
        brain.addActivity(Activity.CORE,ImmutableList.of(
                Pair.of(0,new Swim(.8f)),
                Pair.of(0,InteractWithDoor.create()),
                Pair.of(0,new LookAtTargetSink(45,90)),
                Pair.of(0,new VillagerPanicTrigger()),
                Pair.of(0,WakeUp.create()),
                Pair.of(1,new MoveToTargetSink())));
        brain.addActivity(Activity.IDLE,ImmutableList.of(Pair.of(0,new DoNothing(20,40))));
        brain.addActivity(Activity.PANIC,VillagerGoalPackages.getPanicPackage(actor.getVillagerData().getProfession(),.65f));
        brain.setCoreActivities(Set.of(Activity.CORE));
        brain.setDefaultActivity(Activity.IDLE);
        brain.useDefaultActivity();
        actor.setCanPickUpLoot(false);
        MANAGED_BRAINS.put(actor,brain);
    }
    private static void releaseJobPoi(ServerLevel level,Brain<Villager> brain,MemoryModuleType<GlobalPos> key) {
        brain.getMemory(key).ifPresent(poi->{
            ServerLevel owner=level.getServer().getLevel(poi.dimension());
            if(owner!=null&&owner.hasChunkAt(poi.pos())&&owner.getPoiManager().exists(poi.pos(),ignored->true))
                owner.getPoiManager().release(poi.pos());
        });
        brain.eraseMemory(key);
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
