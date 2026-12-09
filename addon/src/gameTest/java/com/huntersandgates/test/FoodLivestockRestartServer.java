package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.food.FoodLivestockCustody;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Normal dedicated-server bridge; the witness never admits or changes an animal. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class FoodLivestockRestartServer {
    private static final Map<UUID, DiskJoin> JOINS = new LinkedHashMap<>();
    private static String captureFailure;
    private FoodLivestockRestartServer() {}

    private static boolean enabled() { return Boolean.getBoolean("huntersgates.foodLivestockRestart"); }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void joined(EntityJoinLevelEvent event) {
        if (!enabled() || !System.getProperty("huntersgates.foodLivestockRestartStage", "").equals("resume")
                || !(event.getLevel() instanceof ServerLevel level) || !FoodLivestockCustody.isStock(event.getEntity())) return;
        var body = event.getEntity(); var previous = JOINS.get(body.getUUID());
        if (previous != null) {
            previous.events++;
            captureFailure = "The same livestock UUID joined more than once: " + body.getUUID();
        } else if (JOINS.size() >= 32) captureFailure = "The bounded native livestock load witness exceeded 32 identities";
        else JOINS.put(body.getUUID(), new DiskJoin(level, body, event.loadedFromDisk(), event.isCanceled()));
        // This event precedes native registration and can precede FULL. Only
        // read this entity and the event; no chunk, block, owner or save query.
    }

    static Map<UUID, DiskJoin> joins(MinecraftServer server) {
        if (captureFailure != null) throw new AssertionError(captureFailure);
        if (JOINS.values().stream().anyMatch(join -> join.level.getServer() != server))
            throw new AssertionError("A captured livestock join belongs to another native server");
        return Map.copyOf(JOINS);
    }

    static final class DiskJoin {
        final ServerLevel level;
        final Entity body;
        final boolean loadedFromDisk, canceled;
        final long tick;
        final String site, species;
        final int chunkX, chunkZ;
        int events = 1;

        DiskJoin(ServerLevel level, Entity body, boolean loadedFromDisk, boolean canceled) {
            this.level = level; this.body = body; this.loadedFromDisk = loadedFromDisk; this.canceled = canceled;
            tick = level.getGameTime(); site = body.getPersistentData().getString(FoodLivestockCustody.SITE_KEY);
            species = BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString();
            chunkX = body.chunkPosition().x; chunkZ = body.chunkPosition().z;
        }

        Map<String, Object> report() {
            var result = new LinkedHashMap<String, Object>();
            result.put("uuid", body.getUUID().toString()); result.put("site", site); result.put("species", species);
            result.put("loaded_from_disk", loadedFromDisk); result.put("canceled", canceled); result.put("events", events);
            result.put("chunk", List.of(chunkX, chunkZ)); result.put("tick", tick); return result;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        if (!enabled()) return;
        try {
            if (!ModList.get().isLoaded("hunter_society") || Boolean.getBoolean("huntersgates.workshopRestart")
                    || Boolean.getBoolean("huntersgates.cityFoodRestart") || Boolean.getBoolean("huntersgates.foodRuntime"))
                throw new IllegalStateException("Livestock restart requires its single optional-Food-absent baseline dedicated scenario");
            // Preserve the established NativeSociety* source exclusion in the
            // other optional profiles that still discover this inert bridge.
            Class.forName("com.huntersandgates.test.NativeSocietyFoodLivestockRestartGameTests")
                    .getMethod("start", MinecraftServer.class).invoke(null, event.getServer());
        } catch (Throwable failure) { startupFailure(failure); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stopped(ServerStoppedEvent event) {
        if (!enabled()) return;
        try {
            Class.forName("com.huntersandgates.test.NativeSocietyFoodLivestockRestartGameTests")
                    .getMethod("stopped", MinecraftServer.class).invoke(null, event.getServer());
        } catch (Throwable failure) { startupFailure(failure); }
    }

    private static void startupFailure(Throwable failure) {
        failure.printStackTrace();
        try {
            Files.writeString(FMLPaths.GAMEDIR.get().resolve("livestock-startup-failure.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("status", "failed", "passed", false,
                            "failure", failure.toString(), "pid", ProcessHandle.current().pid())) + "\n");
        } catch (Exception error) { failure.addSuppressed(error); }
        Runtime.getRuntime().halt(74);
    }
}
