package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.food.world.FoodWorldActors;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Test-only entry point for a normal dedicated server that reopens level.dat. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class CityFoodRestartServer {
    private static final Map<UUID, Motion> MOTION = new LinkedHashMap<>();
    private static String captureFailure;
    private CityFoodRestartServer() {}

    private static boolean observingResume() {
        return Boolean.getBoolean("huntersgates.cityFoodRestart")
                && System.getProperty("huntersgates.cityFoodRestartStage", "").equals("resume");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event) {
        if (!observingResume() || !(event.getLevel() instanceof ServerLevel level)
                || !FoodWorldActors.isFoodActor(event.getEntity())) return;
        var entity = event.getEntity(); var previous = MOTION.get(entity.getUUID());
        if (previous != null) {
            previous.loadEvents++;
            previous.reject("Repeated original UUID join at tick " + level.getGameTime() + ", loadedFromDisk=" + event.loadedFromDisk());
        } else if (MOTION.size() >= 16) captureFailure = "The bounded Food entity load observation limit was exceeded";
        else MOTION.put(entity.getUUID(), new Motion(level, entity, event.loadedFromDisk()));
        // EntityJoinLevelEvent precedes manager registration and can precede a
        // FULL chunk. This callback only reads the entity and retains a witness;
        // it never queries or loads chunks, configures AI, or changes the body.
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void motionTick(ServerTickEvent.Post event) {
        if (!observingResume()) return;
        for (var observation : MOTION.values()) if (observation.level.getServer() == event.getServer() && !observation.closed) {
            observation.serverPostSamples++;
            observation.sample();
        }
    }

    static Motion motion(MinecraftServer server, UUID driver) {
        if (captureFailure != null) throw new AssertionError(captureFailure);
        var observation = MOTION.get(driver);
        if (observation != null && observation.level.getServer() != server)
            throw new AssertionError("Original Food entity load belongs to a different native server");
        return observation;
    }

    static Map<String, Object> motionDiagnostic(UUID driver) {
        var observation = MOTION.get(driver);
        if (observation != null) return observation.diagnostic();
        return Map.of("captured", false, "failure", captureFailure == null ? "No matching original Food entity join" : captureFailure);
    }

    /** A read-only load/movement witness that starts before ServerStarted and
     * before the GameTest helper's ordinary twenty-tick preparation delay. */
    static final class Motion {
        final ServerLevel level;
        final Entity entity;
        final UUID driver;
        final Vec3 loadedPosition;
        final long loadedTick;
        final boolean loadedFromDisk;
        final String loadedBusiness, loadedRole;
        Vec3 previousTickPosition, position;
        long lastTick, observedTicks = 1, serverPostSamples;
        int loadEvents = 1;
        double walked, maxTickDisplacement;
        String failure;
        boolean closed;

        Motion(ServerLevel level, Entity entity, boolean loadedFromDisk) {
            this.level = level; this.entity = entity; driver = entity.getUUID(); this.loadedFromDisk = loadedFromDisk;
            loadedTick = level.getGameTime(); lastTick = loadedTick;
            loadedPosition = entity.position(); previousTickPosition = loadedPosition; position = loadedPosition;
            loadedBusiness = FoodWorldActors.businessId(entity); loadedRole = FoodWorldActors.role(entity);
            if (!loadedFromDisk) reject("Original Food UUID joined without a native disk-load witness");
        }

        void sample() {
            if (closed || failure != null) return;
            long now = level.getGameTime(); var current = entity.position();
            if (now < lastTick || now > lastTick + 1) { reject("Movement observation gap from tick " + lastTick + " to " + now); return; }
            if (level.getEntity(driver) != entity || !entity.getUUID().equals(driver) || !entity.isAlive() || entity.isPassenger()
                    || entity instanceof Mob mob && mob.isNoAi()) {
                reject("The originally loaded native body changed identity, left its level, died, disabled AI or became a passenger at tick " + now); return;
            }
            if (now > lastTick) { previousTickPosition = position; lastTick = now; observedTicks++; }
            double step = current.distanceTo(position), tickMovement = current.distanceTo(previousTickPosition);
            if (!Double.isFinite(step) || !Double.isFinite(tickMovement)) { reject("Non-finite native movement at tick " + now); return; }
            maxTickDisplacement = Math.max(maxTickDisplacement, tickMovement);
            if (step >= 1 || tickMovement >= 1) {
                reject("Native movement exceeded one block at tick " + now + ": from=" + previousTickPosition + ", actual=" + current); return;
            }
            // Helper and Post may sample the same completed entity tick. Only
            // the newly observed segment contributes distance; coverage is one
            // entry per world tick, including stationary and the join tick.
            walked += step; position = current;
        }

        void observe() {
            sample();
            if (failure != null) throw new AssertionError("Original native load/movement observation failed: " + diagnostic());
        }

        void finish() { observe(); closed = true; }
        void reject(String reason) { if (failure == null) failure = reason; }
        Map<String, Object> diagnostic() {
            var value = new LinkedHashMap<String, Object>(); value.put("captured", true); value.put("loaded_from_disk", loadedFromDisk);
            value.put("load_events", loadEvents); value.put("loaded_tick", loadedTick); value.put("last_observed_tick", lastTick);
            value.put("loaded_position", coordinates(loadedPosition)); value.put("last_observed_position", coordinates(position));
            value.put("actual_position", coordinates(entity.position())); value.put("observed_ticks", observedTicks);
            value.put("walked", walked); value.put("max_tick_displacement", maxTickDisplacement);
            value.put("server_post_samples", serverPostSamples); value.put("failure", failure); return value;
        }
    }

    private static Map<String, Double> coordinates(Vec3 position) { return Map.of("x", position.x, "y", position.y, "z", position.z); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("huntersgates.cityFoodRestart")) return;
        try {
            if (!ModList.get().isLoaded("hunter_society") || Boolean.getBoolean("huntersgates.workshopRestart"))
                throw new IllegalStateException("City-food restart requires Society and its own single dedicated scenario");
            // Optional-Society profiles still compile and discover this bridge.
            // The implementation retains the existing NativeSociety* exclusion.
            Class.forName("com.huntersandgates.test.NativeSocietyCityFoodRestartGameTests")
                    .getMethod("start", MinecraftServer.class).invoke(null, event.getServer());
        } catch (Throwable failure) {
            failure.printStackTrace();
            try {
                Files.writeString(FMLPaths.GAMEDIR.get().resolve("city-food-restart-startup-failure.json"),
                        new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                                "status", "failed", "failure", failure.toString(),
                                "pid", ProcessHandle.current().pid())) + "\n");
            } catch (Exception error) { failure.addSuppressed(error); }
            Runtime.getRuntime().halt(74);
        }
    }
}
