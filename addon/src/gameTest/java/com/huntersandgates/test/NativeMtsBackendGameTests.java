package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.transport.vehicle.MtsRoadBackend;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mcinterface1211.BuilderEntityExisting;
import mcinterface1211.BuilderEntityLinkedSeat;
import mcinterface1211.WrapperWorld;
import minecrafttransportsimulator.entities.instances.PartGroundDevice;
import minecrafttransportsimulator.entities.instances.PartInteractable;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.items.components.AItemPack;
import minecrafttransportsimulator.items.instances.ItemVehicle;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.packloading.PackParser;
import minecrafttransportsimulator.systems.ConfigSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual pinned engine lifecycle, seat, cargo and physical-motion regressions. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMtsBackendGameTests {
    private static final String BATCH = "huntersgates_native_mts_backend";
    private static final MtsRoadBackend BACKEND = MtsRoadBackend.INSTANCE;
    private NativeMtsBackendGameTests() {}

    private static ItemVehicle vehicle(String systemName, String variant) {
        AItemPack<?> item = PackParser.getItem("mtsofficialpack", systemName, variant);
        if (!(item instanceof ItemVehicle car)) throw new IllegalStateException("The pinned native OCP model is missing: " + systemName + variant);
        return car;
    }

    @GameTest(template="empty", batch=BATCH, timeoutTicks=100)
    public static void stagingIsUnpublishedAndRealNativeSeatsReleaseOnlyTheirOccupant(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 3, 2)));
        var world = WrapperWorld.getWrapperFor(level);
        var before = new HashSet<>(world.allEntities);
        String key = MtsRoadBackend.nativeKey(vehicle("quad", "_white"));
        var first = BACKEND.create(level, UUID.randomUUID(), key, position, 0, false);
        var second = BACKEND.create(level, UUID.randomUUID(), key, position.add(8, 0, 0), 0, false);
        var actor = EntityType.VILLAGER.create(level);
        helper.assertTrue(actor != null, "An actual native rider can be created");
        try {
            var staged = BACKEND.capture(first);
            helper.assertTrue(!BACKEND.ready(first) && level.getEntity(first.getUUID()) == null
                            && before.equals(new HashSet<>(world.allEntities)),
                    "Staging and capture publish neither the MC wrapper nor native tanks/parts");
            helper.assertTrue(staged.getInt("huntersgates_mts_factory_stage") == 1,
                    "An unbuilt factory stage is explicit, never mislabeled as a native vehicle save");
            helper.assertTrue(BACKEND.publish(first) && BACKEND.publish(second) && BACKEND.ready(first),
                    "The actual native factory loadout publishes exactly once");
            var nativeBody = MtsRoadBackend.nativeVehicle(first);
            helper.assertTrue(nativeBody != null && !nativeBody.engines.isEmpty()
                            && nativeBody.allParts.stream().filter(PartGroundDevice.class::isInstance)
                                    .filter(part -> !part.isFake() && !part.isSpare).count() == 4
                            && nativeBody.allParts.stream().anyMatch(PartSeat.class::isInstance),
                    "The OCP quad uses its real default engine, all four native wheels and actual seat");
            actor.setPos(position); helper.assertTrue(level.addFreshEntity(actor), "The rider publishes once");
            helper.assertTrue(BACKEND.board(first, actor), "Native PartSeat accepts the original actor");
            helper.assertTrue(actor.getVehicle() instanceof BuilderEntityLinkedSeat && actor.getVehicle() != first
                            && BACKEND.rootVehicle(actor.getVehicle()) == first,
                    "The rider uses the genuine separate MTS seat wrapper linked to its owning vehicle");
            var snapshot = BACKEND.occupants(first);
            var occupiedSave = BACKEND.capture(first);
            helper.assertTrue(snapshot.size() == 1 && snapshot.getFirst() == actor && BACKEND.hasOccupant(first, actor),
                    "The provider reports the actor instead of the synthetic seat entity");
            BACKEND.dismount(second, actor);
            helper.assertTrue(BACKEND.hasOccupant(first, actor), "Another vehicle cannot release this actor");
            BACKEND.dismount(first, actor);
            helper.assertTrue(!actor.isPassenger() && BACKEND.occupants(first).isEmpty() && snapshot.size() == 1,
                    "Native release is synchronous and does not invalidate the captured rider snapshot");
            helper.assertTrue(BACKEND.board(second, actor), "The same actor can board another actual native seat");
            BACKEND.dismount(first, actor);
            helper.assertTrue(BACKEND.hasOccupant(second, actor), "A stale vehicle cannot detach the transferred actor");
            BACKEND.dismount(second, actor);
            helper.assertTrue(!BACKEND.capture(first).contains("Passengers"), "Vehicle custody cannot duplicate independent actors");
            BACKEND.discard(first);
            var restoredEmpty = BACKEND.restoreAutonomous(level, first.getUUID(), occupiedSave, position);
            restoredEmpty.setYRot(-90);
            try {
                helper.assertTrue(BACKEND.publish(restoredEmpty) && BACKEND.occupants(restoredEmpty).isEmpty()
                                && !actor.isPassenger() && level.getEntity(actor.getUUID()) == actor,
                        "Capturing an occupied native body never resurrects or remounts its independently owned actor on restore");
                helper.assertTrue(BACKEND.forward(restoredEmpty).x > .99 && Math.abs(BACKEND.forward(restoredEmpty).z) < .01,
                        "An unpublished autonomous restore faces its new route through the native orientation");
            } finally { BACKEND.discard(restoredEmpty); }
            helper.succeed();
        } finally {
            BACKEND.discard(first); BACKEND.discard(second); if (actor != null) actor.discard();
        }
    }

    @GameTest(template="empty", batch=BATCH, timeoutTicks=100)
    public static void nativeCargoAndVariantSurviveEscrowAndMissingPartsFailWithoutDroppingInventory(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 3, 2)));
        String key = MtsRoadBackend.nativeKey(vehicle("merc230", "_blue"));
        var original = BACKEND.create(level, UUID.randomUUID(), key, position, 0, false);
        BuilderEntityExisting restored = null;
        try {
            helper.assertTrue(BACKEND.publish(original), "The real Mercedes body with its native glovebox publishes");
            var nativeBody = MtsRoadBackend.nativeVehicle(original);
            var storage = nativeBody.allParts.stream().filter(PartInteractable.class::isInstance).map(PartInteractable.class::cast)
                    .filter(part -> part.inventory != null && part.inventory.getSize() > 0).findFirst().orElseThrow();
            var cargo = InterfaceManager.coreInterface.getStackForProperties("minecraft:diamond", 0, 7);
            helper.assertTrue(!cargo.isEmpty() && cargo.getSize() == 7, "The fixture obtains seven actual Minecraft diamonds");
            storage.inventory.setStack(cargo, 0);
            original.getPersistentData().putString("huntersgates_custody_probe", "before");
            var saved = BACKEND.captureParked(original);
            UUID nativeId = nativeBody.uniqueUUID;
            int partCount = nativeBody.allParts.size();
            BACKEND.discard(original);
            helper.assertTrue(WrapperWorld.getWrapperFor(level).getEntity(nativeId) == null,
                    "Retirement removes the native body before restoration can reuse its immutable identity");
            restored = BACKEND.restore(level, original.getUUID(), saved, position.add(4, 0, 0));
            helper.assertTrue(!BACKEND.ready(restored), "Restoration is still unpublished before native activation");
            helper.assertTrue(BACKEND.publish(restored), "The original native parts and storage restore once");
            var after = MtsRoadBackend.nativeVehicle(restored);
            var restoredStorage = after.allParts.stream().filter(PartInteractable.class::isInstance).map(PartInteractable.class::cast)
                    .filter(part -> part.inventory != null && part.inventory.getSize() > 0).findFirst().orElseThrow();
            helper.assertTrue(after.uniqueUUID.equals(nativeId) && after.allParts.size() == partCount
                            && MtsRoadBackend.modelId(restored).equals(MtsRoadBackend.modelId(original))
                            && restoredStorage.inventory.getStack(0).getSize() == 7
                            && InterfaceManager.coreInterface.getStackItemName(restoredStorage.inventory.getStack(0)).equals("minecraft:diamond"),
                    "Exact vehicle variant, every installed part and real cargo survive native serialization");
            restored.getPersistentData().putString("huntersgates_custody_probe", "after");
            helper.assertTrue(BACKEND.capture(restored).getCompound("NeoForgeData").getString("huntersgates_custody_probe").equals("after"),
                    "Stale native load data cannot overwrite current transport ledger tags");
            var bad = BACKEND.captureParked(restored);
            BACKEND.discard(restored); restored = null;
            String partKey = bad.getAllKeys().stream().filter(k -> k.matches("part_[0-9]+") && bad.getCompound(k).contains("packID")).findFirst().orElseThrow();
            bad.getCompound(partKey).putString("systemName", "huntersgates_missing_native_part");
            var world = WrapperWorld.getWrapperFor(level); var before = new HashSet<>(world.allEntities);
            var rejected = BACKEND.restore(level, original.getUUID(), bad, position);
            boolean failed = false;
            try { BACKEND.publish(rejected); } catch (IllegalStateException expected) { failed = true; }
            helper.assertTrue(failed && before.equals(new HashSet<>(world.allEntities)) && level.getEntity(original.getUUID()) == null,
                    "A silently skipped native part aborts restoration and rolls back its body, tanks and cargo containers");
            helper.succeed();
        } finally {
            if (restored != null) BACKEND.discard(restored);
            if (!original.isRemoved()) BACKEND.discard(original);
        }
    }

    @GameTest(template="empty", batch=BATCH, timeoutTicks=800)
    public static void nativeFactoryQuadAcceleratesSteersAndBrakesWithoutPositionWrites(GameTestHelper helper) {
        var level = helper.getLevel(); int x0 = 1_300_000, z0 = 1_300_000, y = 160;
        int minCx = (x0 - 16) >> 4, maxCx = (x0 + 80) >> 4, minCz = (z0 - 32) >> 4, maxCz = (z0 + 32) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) for (int cz = minCz; cz <= maxCz; cz++) level.setChunkForced(cx, cz, true);
        // This disposable handling fixture owns its loaded test runway. The
        // production backend never forces a chunk or supplies free fuel.
        for (int x = x0 - 8; x <= x0 + 70; x++) for (int z = z0 - 20; z <= z0 + 20; z++)
            for (int yy = y; yy <= y + 6; yy++) level.setBlock(new BlockPos(x, yy, z), yy == y ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        String key = MtsRoadBackend.nativeKey(vehicle("quad", "_white"));
        var body = BACKEND.create(level, UUID.randomUUID(), key, new Vec3(x0 + .5, y + 1.5, z0 + .5), -90, true);
        helper.assertTrue(BACKEND.publish(body), "The actual native test body publishes");
        var nativeBody = MtsRoadBackend.nativeVehicle(body);
        helper.assertTrue(!nativeBody.engines.isEmpty(), "The native factory quad includes a real engine");
        var engine = nativeBody.engines.getFirst();
        var fuels = ConfigSystem.settings.fuel.fuels.get(engine.definition.engine.fuelType);
        String fuel = fuels.keySet().stream().filter(InterfaceManager.coreInterface::isFluidValid).sorted().findFirst().orElseThrow();
        double supplied = Math.min(1000, nativeBody.fuelTank.getMaxLevel());
        nativeBody.fuelTank.manuallySet(fuel, "", supplied);
        double[] maxSpeed = {0}; int[] ticks = {0}, brakingTicks = {0}; boolean[] done = {false};
        List<List<Double>> trace = new ArrayList<>();
        Runnable cleanup = () -> {
            BACKEND.discard(body);
            for (int cx = minCx; cx <= maxCx; cx++) for (int cz = minCz; cz <= maxCz; cz++) level.setChunkForced(cx, cz, false);
        };
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                ticks[0]++;
                helper.assertTrue(!body.isRemoved(), "The native body remains present throughout its physical trial");
                if (brakingTicks[0] > 0 || body.getX() >= x0 + 30) { BACKEND.halt(body); brakingTicks[0]++; }
                else BACKEND.steer(body, new Vec3(x0 + 50, y + 1, z0 + 5), false);
                maxSpeed[0] = Math.max(maxSpeed[0], BACKEND.speed(body));
                if (ticks[0] % 4 == 0) trace.add(List.of(body.getX(), body.getY(), body.getZ(), BACKEND.speed(body), nativeBody.rudderInputVar.currentValue));
                if (ticks[0] == 780) helper.fail("Native MTS motion incomplete: position=" + body.position() + " speed=" + BACKEND.speed(body)
                        + " throttle=" + nativeBody.throttleVar.currentValue + " gear=" + engine.currentGearVar.currentValue
                        + " engine=" + engine.running + " rpm=" + engine.rpm + " fuel=" + nativeBody.fuelTank.getFluidLevel());
                if (brakingTicks[0] >= 30) {
                    helper.assertTrue(maxSpeed[0] > .05 && body.getX() > x0 + 25 && body.getZ() > z0 + 1,
                            "Native engine, drivetrain, suspension and steering physically move the body along the offset runway");
                    helper.assertTrue(BACKEND.speed(body) < .02 && body.getX() < x0 + 36,
                            "Native brakes stop within the reserved six-block approach without teleportation");
                    helper.assertTrue(!nativeBody.isCreative && nativeBody.fuelTank.getFluidLevel() < supplied,
                            "The native engine consumes the explicitly supplied test fuel");
                    var report = level.getServer().getServerDirectory().resolve("mts-native-handling.json");
                    Files.writeString(report, new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                            "schema", 1, "native_key", key, "scope", "native factory-quad handling fixture with explicitly supplied test fuel",
                            "engine_sha256", "1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251",
                            "ticks", ticks[0], "fuel", fuel, "max_speed", maxSpeed[0], "trace", trace)) + "\n");
                    done[0] = true; cleanup.run(); helper.succeed();
                }
            } catch (RuntimeException | Error failure) { done[0] = true; cleanup.run(); throw failure; }
            catch (java.io.IOException failure) { done[0] = true; cleanup.run(); throw new IllegalStateException(failure); }
        });
    }
}
