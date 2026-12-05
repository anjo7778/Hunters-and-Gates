package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.vehicle.MtsRoadBackend;
import com.huntersandgates.transport.vehicle.MtsVehicleItems;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mcinterface1211.BuilderEntityExisting;
import mcinterface1211.WrapperWorld;
import minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics;
import minecrafttransportsimulator.entities.instances.PartGroundDevice;
import minecrafttransportsimulator.entities.instances.PartInteractable;
import minecrafttransportsimulator.entities.instances.PartSeat;
import minecrafttransportsimulator.items.components.AItemPack;
import minecrafttransportsimulator.items.components.AItemPart;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.packloading.PackParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real pinned private car, bus and van trials. Fixture originals are native game items. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMtsFleetGameTests {
    private static final String BATCH = "huntersgates_native_mts_fleet";
    private static final MtsRoadBackend BACKEND = MtsRoadBackend.INSTANCE;
    private NativeMtsFleetGameTests() {}

    private static ItemStack original(RoadVehicleCatalog.Entry entry) {
        return MtsVehicleItems.copyNativeStack(MtsRoadBackend.resolveModel(entry.nativeKey()).getNewStack(null));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 200)
    public static void nativeOriginalFleetItemsPreserveStagingPartsAndPassengerSeats(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 4, 2)));
        helper.assertTrue(MtsVehicleItems.exactRuntime(), "The loaded engine and every selected native vehicle/part source match their exact pins");
        for (String rejectedEngine : List.of("hyundai_lambda_engine", "hyundai_theta2_engine")) {
            AItemPack<?> nativeItem = PackParser.getItem("blue_seoul_vehicles", rejectedEngine, "");
            helper.assertTrue(nativeItem instanceof AItemPart part && !MtsVehicleItems.finiteFuelEngine(part.definition),
                    "The actual publisher engine that generates fuel remains ineligible: " + rejectedEngine);
        }
        for (var entry : RoadVehicleCatalog.NATIVE) {
            var item = original(entry);
            item.set(DataComponents.CUSTOM_NAME, Component.literal("Original " + entry.name()));
            var unchanged = item.copy();
            var world = WrapperWorld.getWrapperFor(level);
            var before = new HashSet<>(world.allEntities);
            var staged = MtsVehicleItems.stageOriginal(level, UUID.randomUUID(), item, position, -90, true);
            var persisted = BACKEND.capture(staged);
            helper.assertTrue(entry.model().equals(MtsVehicleItems.modelId(item))
                            && !BACKEND.ready(staged) && level.getEntity(staged.getUUID()) == null
                            && before.equals(new HashSet<>(world.allEntities))
                            && item.getCount() == 1 && ItemStack.isSameItemSameComponents(item, unchanged),
                    "Inspecting and staging one original neither consumes it nor registers native bodies, tanks or parts");
            helper.assertTrue(persisted.getInt("huntersgates_mts_original_stage") == 1
                            && !persisted.contains("huntersgates_mts_factory_stage")
                            && MtsVehicleItems.autonomousReady(entry.model(), persisted),
                    "Restartable custody explicitly retains the original-item entitlement and qualified native defaults");
            for (int corruption = 0; corruption < 4; corruption++) {
                var badStage = persisted.copy();
                switch (corruption) {
                    case 0 -> badStage.remove("huntersgates_mts_original_item");
                    case 1 -> badStage.remove("huntersgates_mts_original_has_data");
                    case 2 -> badStage.putString("huntersgates_mts_original_has_data", "false");
                    default -> badStage.putInt("huntersgates_mts_factory_stage", 1);
                }
                boolean rejected = false;
                try { BACKEND.restore(level, UUID.randomUUID(), badStage, position); }
                catch (IllegalArgumentException expected) { rejected = true; }
                helper.assertTrue(rejected && !MtsVehicleItems.loadoutReady(entry.model(), badStage)
                                && !MtsVehicleItems.autonomousReady(entry.model(), badStage) && MtsVehicleItems.snapshotCargo(badStage)
                                && before.equals(new HashSet<>(world.allEntities)),
                        "Missing, wrongly typed or ambiguous original-stage data cannot claim a fresh factory entitlement or empty saleable cargo");
            }
            UUID bodyId = staged.getUUID(); BACKEND.discard(staged);
            var body = BACKEND.restore(level, bodyId, persisted, position);
            var first = EntityType.VILLAGER.create(level); var second = EntityType.VILLAGER.create(level);
            helper.assertTrue(first != null && second != null, "Two real passenger actors exist");
            try {
                helper.assertTrue(BACKEND.publish(body) && BACKEND.ready(body), "The stored original publishes through real native assembly");
                var vehicle = MtsRoadBackend.nativeVehicle(body);
                var seats = vehicle.allParts.stream().filter(PartSeat.class::isInstance).map(PartSeat.class::cast).toList();
                long wheels = vehicle.allParts.stream().filter(PartGroundDevice.class::isInstance)
                        .filter(p -> !p.isFake() && !p.isSpare).count();
                helper.assertTrue(vehicle.engines.size() == 1 && wheels == (entry == RoadVehicleCatalog.BUS ? 6 : 4)
                                && seats.stream().filter(s -> s.placementDefinition.isController).count() == 1
                                && seats.stream().filter(s -> !s.placementDefinition.isController).count() == entry.passengerSeats()
                                && MtsVehicleItems.loadoutReady(entry.model(), BACKEND.capture(body)),
                        "Every real factory engine, wheel, controller and passenger seat matches the exact qualified slot profile");
                first.setNoAi(true); second.setNoAi(true); first.setPos(position); second.setPos(position);
                helper.assertTrue(level.addFreshEntity(first) && level.addFreshEntity(second) && BACKEND.board(body, second),
                        "Autonomous road transport boards an original NPC on its actual native passenger seat");
                if (entry.passengerSeats() >= 2) {
                    helper.assertTrue(BACKEND.board(body, first) && first.getVehicle() != second.getVehicle()
                                    && BACKEND.occupants(body).size() == 2,
                            "Models with two passenger seats retain two distinct original NPCs");
                    BACKEND.dismount(body, first);
                } else helper.assertTrue(!BACKEND.board(body, first) && !first.isPassenger() && BACKEND.occupants(body).size() == 1,
                        "A full one-passenger van refuses another passenger without borrowing its controller seat");
                helper.assertTrue(seats.stream().filter(s -> s.placementDefinition.isController).allMatch(s -> s.rider == null),
                        "Ordinary native passenger boarding preserves the vacant controller seat");
                helper.assertTrue(!first.isPassenger() && BACKEND.hasOccupant(body, second), "Releasing one passenger preserves the other passenger");
                helper.assertTrue(!BACKEND.boardDriver(body, second), "A passenger cannot silently switch into the private driver seat");
                helper.assertTrue(BACKEND.boardDriver(body, first)
                                && BACKEND.controllingOccupant(body) == first
                                && seats.stream().filter(s -> s.placementDefinition.isController)
                                    .anyMatch(s -> s.rider != null && s.rider.getID().equals(first.getUUID()))
                                && BACKEND.hasOccupant(body, second),
                        "Only the explicit private-driver operation boards the native controller while retaining the passenger");
                BACKEND.dismount(body, first);
                BACKEND.dismount(body, second);
                double supplied = vehicle.fuelTank.getFluidLevel();
                helper.assertTrue(supplied == vehicle.definition.motorized.defaultFuelQty && supplied > 0 && !vehicle.isCreative,
                        "The one real bare item supplies only the publisher's native default fuel");
                var saved = BACKEND.captureParked(body);
                BACKEND.discard(body);
                var restored = BACKEND.restore(level, bodyId, saved, position);
                try {
                    helper.assertTrue(BACKEND.publish(restored)
                                    && MtsRoadBackend.nativeVehicle(restored).fuelTank.getFluidLevel() == supplied
                                    && BACKEND.occupants(restored).isEmpty(),
                            "Saved native restoration preserves fuel and does not recreate passenger actors");
                } finally { BACKEND.discard(restored); }
            } finally {
                BACKEND.discard(body); first.discard(); second.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 200)
    public static void nativeCargoItemImportPreservesFuelAndContentsWithoutDefaultRefill(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 4, 2)));
        var entry = RoadVehicleCatalog.VAN;
        var first = MtsVehicleItems.stageOriginal(level, UUID.randomUUID(), original(entry), position, 0, false);
        BuilderEntityExisting imported = null;
        try {
            helper.assertTrue(BACKEND.publish(first), "The actual cargo van original publishes");
            var vehicle = MtsRoadBackend.nativeVehicle(first);
            AItemPack<?> box = PackParser.getItem("iv_tpp", "trin_crate1", "");
            helper.assertTrue(box != null, "The actual Trin metal crate item is registered");
            var storage = (PartInteractable) vehicle.addPartFromStack(box.getNewStack(null), null, 19, false, true);
            helper.assertTrue(storage != null && storage.inventory != null && storage.inventory.getSize() == 27,
                    "A real native-compatible supplied box installs at the tested crate slot");
            var empty = BACKEND.capture(first);
            helper.assertTrue(!MtsVehicleItems.snapshotCargo(empty) && MtsVehicleItems.snapshotCargoSlots(empty) == 27,
                    "An empty installed container provides capacity without counting as cargo contents");
            storage.inventory.setStack(InterfaceManager.coreInterface.getStackForProperties("minecraft:diamond", 0, 7), 0);
            String fuel = vehicle.fuelTank.getFluid();
            vehicle.fuelTank.manuallySet(fuel, "", 137.5);
            ItemStack packed = MtsVehicleItems.copyNativeStack(vehicle.getStack());
            helper.assertTrue(MtsVehicleItems.originalNativeId(packed) == null,
                    "The native packed-item API intentionally removes UUIDs instead of claiming live entity custody");
            var world = WrapperWorld.getWrapperFor(level);
            var entitiesBefore = new HashSet<>(world.allEntities);
            var malformed = packed.copy(); var malformedTag = malformed.get(DataComponents.CUSTOM_DATA).copyTag();
            malformedTag.getCompound("part_19").putString("systemName", "missing_original_cargo_box");
            malformed.set(DataComponents.CUSTOM_DATA, CustomData.of(malformedTag));
            boolean rejected = false;
            try { MtsVehicleItems.stageOriginal(level, UUID.randomUUID(), malformed, position, 0, false); }
            catch (IllegalArgumentException expected) { rejected = true; }
            helper.assertTrue(rejected && malformed.getCount() == 1 && entitiesBefore.equals(new HashSet<>(world.allEntities)),
                    "A missing source part fails before any original consumption or native world construction");
            for (int corruption = 0; corruption < 3; corruption++) {
                var invalidScalar = packed.copy(); var invalidData = invalidScalar.get(DataComponents.CUSTOM_DATA).copyTag();
                var engineData = invalidData.getCompound("part_7");
                if (corruption == 0) engineData.putString("part_active", "true");
                else if (corruption == 1) engineData.putDouble("part_active", 2);
                else engineData.putDouble("part_unrecognized", 1);
                invalidScalar.set(DataComponents.CUSTOM_DATA, CustomData.of(invalidData)); rejected = false;
                try { MtsVehicleItems.stageOriginal(level, UUID.randomUUID(), invalidScalar, position, 0, false); }
                catch (IllegalArgumentException expected) { rejected = true; }
                helper.assertTrue(rejected && invalidScalar.getCount() == 1 && entitiesBefore.equals(new HashSet<>(world.allEntities)),
                        "Admitting the exact native part_active scalar never admits malformed activation or invented part keys");
            }
            BACKEND.discard(first);
            var stage = MtsVehicleItems.stageOriginal(level, UUID.randomUUID(), packed, position, 0, false);
            var savedStage = BACKEND.capture(stage); UUID id = stage.getUUID(); BACKEND.discard(stage);
            helper.assertTrue(MtsVehicleItems.snapshotCargo(savedStage) && MtsVehicleItems.snapshotCargoSlots(savedStage) == 27
                            && MtsVehicleItems.autonomousReady(entry.model(), savedStage),
                    "The staged packed original exposes its actual cargo, capacity and supported fueled loadout");
            imported = BACKEND.restore(level, id, savedStage, position);
            helper.assertTrue(BACKEND.publish(imported), "Restarted packed-item custody imports once through the native loader");
            var after = MtsRoadBackend.nativeVehicle(imported);
            var importedBox = (PartInteractable) after.partsInSlots.get(19);
            helper.assertTrue(after.fuelTank.getFluidLevel() == 137.5 && after.fuelTank.getFluid().equals(fuel)
                            && importedBox.inventory.getStack(0).getSize() == 7
                            && InterfaceManager.coreInterface.getStackItemName(importedBox.inventory.getStack(0)).equals("minecraft:diamond"),
                    "The original item retains its exact native fuel and seven real cargo items without factory refill");
            after.fuelTank.manuallySet("", "", 0);
            var emptyFuelOriginal = MtsVehicleItems.copyNativeStack(after.getStack());
            BACKEND.discard(imported); imported = null;
            var emptyFuelStage = MtsVehicleItems.stageOriginal(level, UUID.randomUUID(), emptyFuelOriginal, position, 0, false);
            helper.assertTrue(!MtsVehicleItems.autonomousReady(entry.model(), BACKEND.capture(emptyFuelStage)),
                    "A valid empty native tank stays out of autonomous dispatch");
            imported = emptyFuelStage;
            helper.assertTrue(BACKEND.publish(imported) && MtsRoadBackend.nativeVehicle(imported).fuelTank.getFluidLevel() == 0,
                    "A non-null saved item with no fuel cannot fall back to the factory fuel entitlement");
            var blank = original(entry); blank.set(DataComponents.CUSTOM_DATA, CustomData.of(new CompoundTag()));
            entitiesBefore = new HashSet<>(world.allEntities); rejected = false;
            try { MtsVehicleItems.stageOriginal(level, UUID.randomUUID(), blank, position, 0, false); }
            catch (IllegalArgumentException expected) { rejected = true; }
            helper.assertTrue(rejected && blank.getCount() == 1 && entitiesBefore.equals(new HashSet<>(world.allEntities)),
                    "Malformed non-null item data is rejected instead of receiving replacement parts or fuel");
            helper.succeed();
        } finally { BACKEND.discard(first); if (imported != null) BACKEND.discard(imported); }
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2600)
    public static void nativeModernFleetAcceleratesTurnsBothWaysAndBrakes(GameTestHelper helper) {
        var level = helper.getLevel();
        int x0 = 1_301_000, z0 = 1_301_000, y = 160;
        List<Trial> trials = new ArrayList<>();
        List<Long> forced = new ArrayList<>();
        for (int n = 0; n < RoadVehicleCatalog.NATIVE.size(); n++) {
            int z = z0 + n * 160;
            for (int cx = (x0 - 16) >> 4; cx <= (x0 + 160) >> 4; cx++)
                for (int cz = (z - 24) >> 4; cz <= (z + 24) >> 4; cz++) {
                    level.setChunkForced(cx, cz, true); forced.add(net.minecraft.world.level.ChunkPos.asLong(cx, cz));
                }
            for (int x = x0 - 10; x <= x0 + 154; x++) for (int zz = z - 16; zz <= z + 16; zz++) {
                int halfSteps = x < x0 + 64 ? 0 : x < x0 + 96 ? (x - x0 - 64) / 4 + 1
                        : x < x0 + 104 ? 8 : x < x0 + 136 ? 8 - (x - x0 - 104) / 4 - 1 : 0;
                for (int yy = y; yy <= y + 12; yy++) level.setBlock(new BlockPos(x, yy, zz),
                        yy <= y + halfSteps / 2 ? Blocks.SMOOTH_STONE.defaultBlockState()
                        : halfSteps % 2 != 0 && yy == y + halfSteps / 2 + 1 ? Blocks.SMOOTH_STONE_SLAB.defaultBlockState()
                        : Blocks.AIR.defaultBlockState(), 2);
            }
        }
        int[] ticks = {0}; boolean[] finished = {false};
        Runnable cleanup = () -> {
            for (var trial : trials) BACKEND.discard(trial.body);
            for (long chunk : forced) level.setChunkForced(net.minecraft.world.level.ChunkPos.getX(chunk), net.minecraft.world.level.ChunkPos.getZ(chunk), false);
        };
        helper.onEachTick(() -> {
            if (finished[0]) return;
            try {
                ticks[0]++;
                if (trials.isEmpty()) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk)
                            || !level.isPositionEntityTicking(new net.minecraft.world.level.ChunkPos(chunk).getMiddleBlockPosition(y)))) {
                        helper.assertTrue(ticks[0] < 400, "The disposable native runways become entity-ticking before publication");
                        return;
                    }
                    for (int n = 0; n < RoadVehicleCatalog.NATIVE.size(); n++) {
                        var entry = RoadVehicleCatalog.NATIVE.get(n); int z = z0 + n * 160;
                        var body = MtsVehicleItems.stageOriginal(level, UUID.randomUUID(), original(entry), new Vec3(x0 + .5, y + 4, z + .5), -90, true);
                        helper.assertTrue(BACKEND.publish(body), "The exact modern original publishes for its real physics trial");
                        trials.add(new Trial(entry, body, x0, z));
                    }
                    return;
                }
                for (var trial : trials) trial.tick(helper, ticks[0], y);
                if (ticks[0] >= 2550 && trials.stream().anyMatch(t -> t.phase < 5))
                    helper.fail("Modern native fleet trial incomplete: " + trials.stream().map(Trial::status).toList());
                if (trials.stream().allMatch(t -> t.phase == 5)) {
                    writeFleetReport(helper, ticks[0], trials, "passed", "");
                    finished[0] = true; cleanup.run(); helper.succeed();
                }
            } catch (RuntimeException | Error failure) {
                writeFleetReport(helper, ticks[0], trials, "failed", failure.getMessage());
                finished[0] = true; cleanup.run(); throw failure;
            }
        });
    }

    private static void writeFleetReport(GameTestHelper helper, int ticks, List<Trial> trials, String result, String failure) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("schema", 3); report.put("result", result); report.put("failure", failure);
        report.put("scope", "exact original-item fleet; native flat turns, braking and 1:8 ascent/descent");
        report.put("engine_sha256", RoadVehicleCatalog.ENGINE_SHA);
        report.put("source_packs", RoadVehicleCatalog.NATIVE.stream().flatMap(entry -> entry.sourcePacks().stream()).distinct().toList());
        report.put("ticks", ticks); report.put("models", trials.stream().map(Trial::report).toList());
        try {
            Files.writeString(helper.getLevel().getServer().getServerDirectory().resolve("mts-native-fleet-handling.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n");
        } catch (java.io.IOException diagnosticFailure) {
            com.mojang.logging.LogUtils.getLogger().error("Could not preserve native fleet diagnostics", diagnosticFailure);
        }
    }

    private static final class Trial {
        final RoadVehicleCatalog.Entry entry;
        final BuilderEntityExisting body;
        final EntityVehicleF_Physics vehicle;
        final int x0, z0;
        final double fuelStart;
        final List<List<Double>> trace = new ArrayList<>();
        int phase, brakingTicks, groundedTicks;
        boolean settled, observedAirborne;
        double maxSpeed, minRudder, maxRudder, highestZ, lowestAfterTurn, maxY, baseY;
        Map<String, Double> dimensions = Map.of();
        Map<String, Double> allCollisionAndInteractionDimensions = Map.of();
        Trial(RoadVehicleCatalog.Entry entry, BuilderEntityExisting body, int x, int z) {
            this.entry = entry; this.body = body; this.vehicle = MtsRoadBackend.nativeVehicle(body);
            x0 = x; z0 = z; fuelStart = vehicle.fuelTank.getFluidLevel(); highestZ = z; lowestAfterTurn = z + 30;
        }
        void tick(GameTestHelper helper, int tick, int y) {
            if (phase == 5) return;
            helper.assertTrue(!body.isRemoved() && BACKEND.ready(body), "The native fleet body remains valid throughout physical motion");
            if (!settled) {
                BACKEND.halt(body);
                if (vehicle.ticksExisted > 0 && !BACKEND.grounded(body) && body.getY() > y + 2) observedAirborne = true;
                groundedTicks = BACKEND.grounded(body) ? groundedTicks + 1 : 0;
                helper.assertTrue(vehicle.ticksExisted < 250 && tick < 650,
                        "Real native wheels must settle onto the test road: " + status());
                if (vehicle.ticksExisted >= 20 && groundedTicks >= 5) {
                    helper.assertTrue(observedAirborne, "Native contact distinguishes the actual unsupported fall from settled wheels: " + entry.name());
                    settled = true;
                    baseY = maxY = body.getY();
                    helper.assertTrue(!vehicle.allBlockCollisionBoxes.isEmpty(), "The settled native body exposes real terrain collision boxes");
                    dimensions = footprint(body, BACKEND.collisionBoxes(body));
                    allCollisionAndInteractionDimensions = footprint(body, vehicle.allCollisionBoxes.stream().map(WrapperWorld::convert).toList());
                    helper.assertTrue(dimensions.get("width") * 1000 <= entry.widthMilliblocks(),
                            "The measured native width fits the declared road reservation: " + entry.name() + " " + dimensions);
                }
                return;
            }
            maxSpeed = Math.max(maxSpeed, BACKEND.speed(body)); maxY = Math.max(maxY, body.getY());
            if (phase == 0) {
                BACKEND.steer(body, new Vec3(x0 + 30, y + 1, z0 + 6), false);
                highestZ = Math.max(highestZ, body.getZ());
                if (body.getX() >= x0 + 25) phase = 1;
            } else if (phase == 1) {
                BACKEND.steer(body, new Vec3(x0 + 59, y + 1, z0 - 6), false);
                lowestAfterTurn = Math.min(lowestAfterTurn, body.getZ());
                if (body.getX() >= x0 + 53) { phase = 2; brakingTicks = 0; }
            } else if (phase == 2) {
                BACKEND.halt(body); brakingTicks++;
                if (brakingTicks >= 35) {
                    helper.assertTrue(maxSpeed > .05 && highestZ > z0 + 1 && highestZ - lowestAfterTurn > 2
                                    && minRudder < -1 && maxRudder > 1,
                            "Native drivetrain and steering physically perform both turns for " + entry.name());
                    helper.assertTrue(BACKEND.speed(body) < .02 && body.getX() < x0 + 62,
                            "Native brakes stop the " + entry.name() + " inside the reserved approach");
                    phase = 3;
                }
            } else if (phase == 3) {
                BACKEND.steer(body, new Vec3(x0 + 150, y + 1, z0 - 6), false);
                if (body.getX() >= x0 + 142) { phase = 4; brakingTicks = 0; }
            } else if (phase == 4) {
                BACKEND.halt(body); brakingTicks++;
                if (brakingTicks >= 35) {
                    helper.assertTrue(BACKEND.speed(body) < .02 && body.getX() < x0 + 151 && maxY - baseY > 3.5
                                    && Math.abs(body.getY() - baseY) < 1 && BACKEND.grounded(body),
                            "Actual native wheels climb and descend the 1:8 slab road and stop on level ground for " + entry.name());
                    helper.assertTrue(!vehicle.isCreative && fuelStart > vehicle.fuelTank.getFluidLevel()
                                    && vehicle.fuelTank.getFluidLevel() > 0,
                            "Native motion consumes the original item's finite publisher-supplied fuel: " + status());
                    phase = 5;
                }
            }
            minRudder = Math.min(minRudder, vehicle.rudderInputVar.currentValue);
            maxRudder = Math.max(maxRudder, vehicle.rudderInputVar.currentValue);
            if (tick % 10 == 0) trace.add(List.of((double) tick, body.getX(), body.getY(), body.getZ(), BACKEND.speed(body),
                    vehicle.rudderInputVar.currentValue, vehicle.fuelTank.getFluidLevel()));
        }
        String status() {
            return entry.name() + " phase=" + phase + " pos=" + body.position() + " speed=" + BACKEND.speed(body)
                    + " nativeTicks=" + vehicle.ticksExisted + " grounded=" + BACKEND.grounded(body)
                    + " groundDevices=" + vehicle.allParts.stream().filter(PartGroundDevice.class::isInstance)
                        .map(PartGroundDevice.class::cast).map(p -> p.position + "/contact=" + p.contactThisTick).toList()
                    + " creative=" + vehicle.isCreative + " fuelStart=" + fuelStart + " fuel=" + vehicle.fuelTank.getFluidLevel()
                    + " engines=" + vehicle.engines.stream().map(e -> e.definition.systemName + "/running=" + e.running
                            + ",rpm=" + e.rpm + ",gear=" + e.currentGearVar.currentValue
                            + ",totalFuelConsumption=" + e.getTotalFuelConsumption()).toList();
        }
        Map<String, Object> report() {
            Map<String, Object> report = new LinkedHashMap<>();
            report.put("native_key", entry.nativeKey()); report.put("source_packs", entry.sourcePacks()); report.put("dimensions", dimensions);
            report.put("dimensions_basis", "Normalized horizontal native axes; actual BLOCK collision boxes used by production road clearance");
            report.put("all_collision_and_interaction_dimensions", allCollisionAndInteractionDimensions);
            report.put("physical_collision_box_count", vehicle.allBlockCollisionBoxes.size());
            report.put("all_collision_box_count", vehicle.allCollisionBoxes.size());
            report.put("phase", phase); report.put("is_creative", vehicle.isCreative);
            report.put("engines", vehicle.engines.stream().map(e -> Map.of("system_name", e.definition.systemName,
                    "running", e.running, "rpm", e.rpm, "total_fuel_consumption", e.getTotalFuelConsumption())).toList());
            report.put("observed_airborne_before_ground_contact", observedAirborne);
            report.put("max_speed", maxSpeed); report.put("fuel_start", fuelStart); report.put("fuel_end", vehicle.fuelTank.getFluidLevel());
            report.put("max_ascent", maxY - baseY); report.put("grade_basis_points", 1250); report.put("trace", trace);
            return report;
        }
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 3500)
    public static void nativePrivateCarFitsProductionCornersForBothTrafficSides(GameTestHelper helper) {
        cornerTrial(helper, 1_400_000, RoadVehicleCatalog.SEDAN);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 3500)
    public static void nativeBusFitsProductionCornersForBothTrafficSides(GameTestHelper helper) {
        cornerTrial(helper, 1_400_512, RoadVehicleCatalog.BUS);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 3500)
    public static void nativeVanFitsProductionCornersForBothTrafficSides(GameTestHelper helper) {
        cornerTrial(helper, 1_401_024, RoadVehicleCatalog.VAN);
    }

    private static void cornerTrial(GameTestHelper helper, int originX, RoadVehicleCatalog.Entry entry) {
        var level = helper.getLevel(); int originZ = 1_400_000;
        var countries = List.of(new Country(0, "Native road proof", "Council", "Association",
                new Bounds(originX - 512, originZ - 512, originX + 512, originZ + 512),
                List.of(new City(0, "Corner capital", originX + 8, originZ + 8, 16, true)), Policy.defaults()));
        var terrain = CityTerrainSurvey.survey(23, countries, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
        var cities = CitySitePlan.of(23, terrain.countries());
        var roads = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain);
        Point start = roads.snapshot().anchors().getFirst().anchors().junction().point();
        Point firstTurn = new Point(start.x() + 64, start.z());
        Point secondTurn = new Point(firstTurn.x(), start.z() + 80);
        Point door = new Point(start.x() + 16, secondTurn.z());
        var access = new RoadConstructionPlan.AccessSpur("native/fleet/corner", new SiteKey(0, 0), door, 71,
                List.of(start, firstTurn, secondTurn, door));
        var plan = RoadConstructionPlan.create(roads, cities, terrain, List.of(access), List.of(),
                (x, z) -> new CityTerrainSurvey.Heights(70, 70));
        var path = new RoadVehicleRoute(plan).route(start, door).orElseThrow();
        helper.assertTrue(path.points().size() >= 4, "The production route contains both actual road corners");
        int minCx = (start.x() - 32) >> 4, maxCx = (firstTurn.x() + 32) >> 4;
        int minCz = (start.z() - 32) >> 4, maxCz = (secondTurn.z() + 32) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) for (int cz = minCz; cz <= maxCz; cz++) {
            level.setChunkForced(cx, cz, true);
            var position = new ChunkPos(cx, cz);
            var proto = new ProtoChunk(position, UpgradeData.EMPTY, level,
                    level.registryAccess().registryOrThrow(Registries.BIOME), null);
            proto.setPersistedStatus(ChunkStatus.CARVERS);
            for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++)
                    proto.setBlockState(new BlockPos(x, 70, z), Blocks.STONE.defaultBlockState(), false);
            RoadConstruction.build(proto, plan);
            // This is the actual production road kernel's output in a
            // disposable handling fixture, not a claim of a natural full trip.
            for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) if (plan.surface(x, z).isPresent())
                    for (int y = 70; y <= 81; y++) {
                        var at = new BlockPos(x, y, z); level.setBlock(at, proto.getBlockState(at), 2);
                    }
        }
        BuilderEntityExisting[] body = {cornerBody(helper, entry, path, 2)};
        double[] progress = {1}; int[] lane = {2}, ticks = {0}, parked = {0}; boolean[] done = {false};
        List<List<Double>> trace = new ArrayList<>(); List<Map<String, Object>> runs = new ArrayList<>();
        Runnable cleanup = () -> {
            if (body[0] != null) BACKEND.discard(body[0]);
            for (int cx = minCx; cx <= maxCx; cx++) for (int cz = minCz; cz <= maxCz; cz++) level.setChunkForced(cx, cz, false);
        };
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                ticks[0]++;
                var current = body[0]; var nativeBody = MtsRoadBackend.nativeVehicle(current);
                helper.assertTrue(!current.isRemoved() && nativeBody != null, "The native model remains present on the production road");
                if (ticks[0] >= 1700) helper.fail("Native production corner trial incomplete: model=" + entry.name() + " lane=" + lane[0]
                        + " progress=" + progress[0] + "/" + path.distance() + " pos=" + current.position() + " speed=" + BACKEND.speed(current));
                if (ticks[0] < 25) { BACKEND.halt(current); return; }
                progress[0] = path.project(current.getX(), current.getZ(), progress[0]);
                double parking = BACKEND.parkingApproach(current);
                boolean stopping = progress[0] >= path.distance() - parking
                        && current.distanceToSqr(new Vec3(door.x() + .5, 72, door.z() + .5)) < (parking + 2) * (parking + 2);
                if (stopping) { BACKEND.halt(current); parked[0]++; }
                else {
                    parked[0] = 0;
                    var target = path.sample(progress[0] + 10, lane[0]);
                    BACKEND.steer(current, new Vec3(target.x(), target.y(), target.z()), false);
                }
                if (ticks[0] % 4 == 0) {
                    trace.add(List.of(current.getX(), current.getY(), current.getZ(), BACKEND.speed(current), nativeBody.rudderInputVar.currentValue));
                    helper.assertTrue(Math.abs(current.getY() - 72) < 1.5, "Native wheel suspension remains on the production road surface");
                    for (var collision : nativeBody.allCollisionBoxes) {
                        var box = WrapperWorld.convert(collision);
                        for (double x : new double[] {box.minX + .01, box.maxX - .01})
                            for (double z : new double[] {box.minZ + .01, box.maxZ - .01})
                                helper.assertTrue(plan.surface((int) Math.floor(x), (int) Math.floor(z)).filter(column -> !column.shoulder()).isPresent(),
                                        "The entire " + entry.name() + " footprint fits the real turning apron for lane " + lane[0] + " at " + x + "," + z);
                    }
                }
                if (parked[0] >= 30) {
                    helper.assertTrue(BACKEND.speed(current) < .02 && progress[0] >= path.distance() - parking - 1,
                            "The actual native model completes both production corners and brakes at the facility approach");
                    var saved = BACKEND.captureParked(current); double fuel = nativeBody.fuelTank.getFluidLevel();
                    var position = current.position(); UUID id = current.getUUID(); BACKEND.discard(current);
                    var restored = BACKEND.restore(level, id, saved, position);
                    try {
                        helper.assertTrue(BACKEND.publish(restored), "The actual parked native body republishes after both corners");
                        double restoredFuel = MtsRoadBackend.nativeVehicle(restored).fuelTank.getFluidLevel();
                        helper.assertTrue(restoredFuel == fuel, "Parked native fuel survives both corners: before=" + fuel + ", after=" + restoredFuel);
                        var restoredSave = BACKEND.capture(restored);
                        String issue = MtsVehicleItems.loadoutIssue(entry.model(), restoredSave);
                        if (!issue.isEmpty()) {
                            String stem = "mts-native-corners-" + nativeBody.definition.systemName;
                            Files.writeString(level.getServer().getServerDirectory().resolve(stem + "-before.snbt"), saved.toString());
                            Files.writeString(level.getServer().getServerDirectory().resolve(stem + "-after.snbt"), restoredSave.toString());
                        }
                        helper.assertTrue(issue.isEmpty(), "Parked native installed loadout stays qualified after both corners: " + issue);
                    } finally { BACKEND.discard(restored); }
                    runs.add(Map.of("lane_offset", lane[0], "ticks", ticks[0], "route_distance", path.distance(), "trace", List.copyOf(trace)));
                    if (lane[0] == 2) {
                        lane[0] = -2; ticks[0] = 0; parked[0] = 0; progress[0] = 1; trace.clear();
                        body[0] = cornerBody(helper, entry, path, -2);
                    } else {
                        Files.writeString(level.getServer().getServerDirectory().resolve("mts-native-corners-" + nativeBody.definition.systemName + ".json"),
                                new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("schema", 1, "native_key", entry.nativeKey(),
                                        "scope", "Actual native physics on the production road kernel and lane sampler; disposable handling fixture",
                                        "engine_sha256", RoadVehicleCatalog.ENGINE_SHA, "source_packs", entry.sourcePacks(), "runs", runs)) + "\n");
                        done[0] = true; cleanup.run(); helper.succeed();
                    }
                }
            } catch (RuntimeException | Error failure) { done[0] = true; cleanup.run(); throw failure; }
            catch (java.io.IOException failure) { done[0] = true; cleanup.run(); throw new IllegalStateException(failure); }
        });
    }

    private static BuilderEntityExisting cornerBody(GameTestHelper helper, RoadVehicleCatalog.Entry entry, RoadVehicleRoute.Path path, int lane) {
        var initial = path.sample(1, lane);
        var body = MtsVehicleItems.stageOriginal(helper.getLevel(), UUID.randomUUID(), original(entry),
                new Vec3(initial.x(), initial.y() + .75, initial.z()), -90, true);
        helper.assertTrue(BACKEND.publish(body), "A distinct actual fixture original publishes for this traffic-side trial");
        return body;
    }

    private static Map<String, Double> footprint(BuilderEntityExisting body, List<AABB> boxes) {
        if (boxes.isEmpty()) throw new IllegalStateException("No native boxes to measure");
        Vec3 heading = BACKEND.forward(body);
        Vec3 forward = new Vec3(heading.x, 0, heading.z).normalize();
        if (forward.lengthSqr() < .99) throw new IllegalStateException("No horizontal native heading to measure");
        Vec3 right = new Vec3(forward.z, 0, -forward.x);
        double minAcross = Double.POSITIVE_INFINITY, maxAcross = Double.NEGATIVE_INFINITY;
        double minAlong = Double.POSITIVE_INFINITY, maxAlong = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        for (var box : boxes) {
            minY = Math.min(minY, box.minY); maxY = Math.max(maxY, box.maxY);
            for (double x : new double[] {box.minX, box.maxX}) for (double z : new double[] {box.minZ, box.maxZ}) {
                Vec3 point = new Vec3(x - body.getX(), 0, z - body.getZ());
                minAcross = Math.min(minAcross, point.dot(right)); maxAcross = Math.max(maxAcross, point.dot(right));
                minAlong = Math.min(minAlong, point.dot(forward)); maxAlong = Math.max(maxAlong, point.dot(forward));
            }
        }
        return Map.of("width", maxAcross - minAcross, "length", maxAlong - minAlong, "height", maxY - minY);
    }
}
