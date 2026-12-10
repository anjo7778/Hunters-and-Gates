package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.github.foundationgames.automobility.automobile.attachment.RearAttachmentType;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native automobile/chest, native wallet, generated road/parking kernel,
 * command authorization and checkpoint replay. Recovery movement is the
 * documented finite offscreen service, not an animated towing-physics claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportRecoveryGameTests {
    @GameTest(template = "empty", timeoutTicks = NativeFixtureReadiness.SETUP_TICK_BACKSTOP + 2200, batch = "huntersgates_native_transport_recovery")
    public static void nativeRoadsideRecoveryPreservesOneCargoBearingVehicleAcrossPaymentClosureReloadAndCollection(GameTestHelper helper) throws Exception {
        var fixture = new Fixture(helper); boolean[] finished = {false}, published = {false}; int[] ticks = {0}, readyTicks = {0}, acceptedAt = {-1}; long[] fare = {0};
        Object[] suspendedRoad = {null}; long[] pausedClock = {-1};
        long readinessStarted = System.nanoTime();
        NativeFixtureReadiness.run(helper, "native_roadside_recovery", fixture::entityChunksReady, 2200, () -> {
            if (finished[0]) return;
            try {
                if (!published[0]) {
                    if (!fixture.entityChunksReady()) {
                        int wait = ++readyTicks[0];
                        if (wait == 1 || wait == 60 || wait == 120 || wait == 180) {
                            com.mojang.logging.LogUtils.getLogger().info("HG_ROADSIDE_RECOVERY_READINESS wait={} {}", wait, fixture.chunkReadinessObservation());
                        }
                        if (wait >= 180) helper.fail("Native recovery fixture entity chunks did not become ready: " + NativeFixtureReadiness.describe(fixture.level, fixture.chunks, fixture.garage.groundY() + 1, readinessStarted));
                        return;
                    }
                    fixture.publish(helper); published[0] = true;
                }
                ticks[0]++;
                var state = TransportService.state(fixture.level.getServer());
                if (ticks[0] == 20) {
                    helper.assertTrue(VehicleRecoveryService.nearby(fixture.owner.player).stream().anyMatch(v -> v.id().equals(fixture.vehicle)),
                            "The roadside command discovers the actual nearby registered automobile without spawning a view: " + fixture.visibility());
                    var quote = VehicleRecoveryService.quote(fixture.owner.player, fixture.vehicle, fixture.garage.id());
                    helper.assertTrue(quote.available() && quote.seconds() < 90, "The real completed road and parking entrance offer a bounded recovery: " + quote.message());
                    fare[0] = quote.fare(); int loaded = fixture.level.getChunkSource().getLoadedChunksCount();
                    String command = "huntertransport recover confirm " + fixture.vehicle + " "
                            + com.mojang.brigadier.arguments.StringArgumentType.escapeIfRequired(fixture.garage.id()) + " " + quote.fare();
                    fixture.level.getServer().getCommands().getDispatcher().execute(command, fixture.intruder.player.createCommandSourceStack());
                    helper.assertTrue(PlayerGuildFunds.balance(fixture.intruder.player) == 10_000 && state.vehicle(fixture.vehicle).status() == VehicleStatus.PARKED,
                            "A forged command cannot charge an unrelated account or recover another owner's vehicle");
                    helper.assertTrue(!VehicleRecoveryService.request(fixture.owner.player, fixture.vehicle, fixture.garage.id(), quote.fare() + 1).ok()
                                    && PlayerGuildFunds.balance(fixture.owner.player) == 10_000,
                            "A stale exact-fare confirmation cannot mutate ownership or debit gold");
                    fixture.owner.state().golds = 0;
                    helper.assertTrue(!VehicleRecoveryService.request(fixture.owner.player, fixture.vehicle, fixture.garage.id(), quote.fare()).ok()
                                    && state.vehicle(fixture.vehicle).status() == VehicleStatus.PARKED && !fixture.original.isRemoved(),
                            "Insufficient shared funds leave the original native body and chest untouched");
                    fixture.owner.state().golds = 10_000;
                    helper.assertTrue(fixture.intruder.player.startRiding(fixture.original, true), "A real passenger enters the native pickup candidate");
                    helper.assertTrue(!VehicleRecoveryService.request(fixture.owner.player, fixture.vehicle, fixture.garage.id(), quote.fare()).ok(),
                            "A recovery cannot remove a vehicle while a native passenger occupies it");
                    fixture.intruder.player.stopRiding();
                    UUID absent = UUID.randomUUID();
                    state.registerVehicle(new Vehicle(absent, new Actor(ActorKind.PLAYER, fixture.owner.player.getUUID()), "huntersgates:delivery_van", fixture.garage.id(),
                            VehicleStatus.PARKED, UUID.randomUUID(), null, null, -1, 2400, true, Set.of(), 0, 100, fixture.originalData.toString()));
                    helper.assertTrue(!VehicleRecoveryService.quote(fixture.owner.player, absent, fixture.garage.id()).available()
                                    && fixture.level.getChunkSource().getLoadedChunksCount() == loaded,
                            "An offscreen registration cannot cause a lookup to load chunks or manufacture a second vehicle");
                    int accepted = fixture.level.getServer().getCommands().getDispatcher().execute(command, fixture.owner.player.createCommandSourceStack());
                    helper.assertTrue(accepted == 1 && fixture.original.isRemoved() && fixture.level.getEntity(fixture.entity) == null
                                    && state.vehicle(fixture.vehicle).status() == VehicleStatus.RECOVERING
                                    && PlayerGuildFunds.balance(fixture.owner.player) == 10_000 - quote.fare(),
                            "One authenticated command charges native gold once and escrows the actual loaded automobile");
                    helper.assertTrue(!VehicleRecoveryService.request(fixture.owner.player, fixture.vehicle, fixture.garage.id(), quote.fare()).ok()
                                    && PlayerGuildFunds.balance(fixture.owner.player) == 10_000 - quote.fare(),
                            "Repeating a confirmed request cannot charge twice or create another pickup");
                    fixture.assertNoDrops(helper);
                    var pending = state.vehicle(fixture.vehicle);
                    helper.assertTrue(pending.owner().equals(new Actor(ActorKind.PLAYER, fixture.owner.player.getUUID())) && pending.keys().equals(Set.of(fixture.guest))
                                    && pending.condition() == 47 && pending.odometer() == 1234 && pending.entityId().equals(fixture.entity),
                            "Recovery preserves the registered owner, key holders, wear, mileage and native UUID");
                    var saved = fixture.society.data.save(new CompoundTag(), fixture.level.registryAccess());
                    var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class); load.setAccessible(true);
                    var replay = (SocietyServicesCarrier) load.invoke(null, saved, fixture.level.registryAccess());
                    helper.assertTrue(replay.hg$getServices() != null && replay.hg$getQuarantinedServices() == null
                                    && replay.hg$getServices().transport().vehicle(fixture.vehicle).nativeData().equals(pending.nativeData()),
                            "The real native saved-data envelope preserves the entire recovery and chest byte-for-byte");
                    fixture.society.carrier.hg$setServices(replay.hg$getServices());
                    state = TransportService.state(fixture.level.getServer()); state.closeRoad(fixture.closedCell, true);
                    acceptedAt[0] = ticks[0];
                    pausedClock[0] = TagParser.parseTag(state.vehicle(fixture.vehicle).nativeData()).getCompound("HuntersGatesRecovery").getLong("last");
                    // Temporarily withhold the plan from the real readiness owner,
                    // inside the original closure wait. Do not change game time,
                    // physical blocks, the saved plan or the paid recovery duration.
                    suspendedRoad[0] = fixture.roads.remove(fixture.level);
                    helper.assertTrue(suspendedRoad[0] != null, "The native road plan was present at pickup");
                }
                if (acceptedAt[0] >= 0 && ticks[0] == acceptedAt[0] + 40) {
                    var job = TagParser.parseTag(state.vehicle(fixture.vehicle).nativeData()).getCompound("HuntersGatesRecovery");
                    helper.assertTrue(state.vehicle(fixture.vehicle).status() == VehicleStatus.RECOVERING
                                    && job.getLong("elapsed") == 0 && job.getLong("last") > pausedClock[0],
                            "Withheld road readiness advances only the saved observation clock, not tow progress");
                    fixture.roads.put(fixture.level, suspendedRoad[0]); suspendedRoad[0] = null;
                }
                if (acceptedAt[0] >= 0 && ticks[0] == acceptedAt[0] + 80) {
                    helper.assertTrue(VehicleRecoveryService.status(fixture.owner.player, fixture.vehicle).elapsed() == 0
                                    && state.vehicle(fixture.vehicle).status() == VehicleStatus.RECOVERING,
                            "An actual source-owned road closure pauses the saved offscreen tow instead of skipping through it");
                    state.closeRoad(fixture.closedCell, false);
                }
                if (acceptedAt[0] >= 0 && state.vehicle(fixture.vehicle).status() == VehicleStatus.STORED) {
                    helper.assertTrue(fixture.level.getEntity(fixture.entity) == null && PlayerGuildFunds.balance(fixture.owner.player) == 10_000 - fare[0],
                            "Timed arrival stores the same body without spawning an offscreen vehicle or charging again");
                    fixture.owner.player.setPos(Vec3.atBottomCenterOf(fixture.garage.entrance()));
                    var collected = RoadTrafficServer.collect(fixture.owner.player, fixture.vehicle);
                    helper.assertTrue(collected.ok(), "Normal garage collection restores the recovered native body: " + collected.message());
                    var restored = (AutomobileEntity) fixture.level.getEntity(fixture.entity); fixture.assertCargo(helper, restored);
                    var stale = new AutomobileEntity(fixture.level); stale.load(fixture.originalData.copy()); stale.setUUID(fixture.entity);
                    helper.assertTrue(!RoadTrafficServer.joined(fixture.level, stale), "The old pre-pickup native generation cannot rejoin after collection");
                    stale.getPersistentData().remove(AutomobilityAdapter.VEHICLE_TAG); stale.hitboxes.forEach(Entity::discard); stale.discard();
                    helper.assertTrue(RoadTrafficServer.store(fixture.owner.player, fixture.vehicle).ok(), "The recovered van can use ordinary garage storage");
                    fixture.assertNoDrops(helper);
                    helper.assertTrue(RoadTrafficServer.collect(fixture.owner.player, fixture.vehicle).ok(), "A second ordinary collection retains its single cargo-bearing registration");
                    fixture.assertCargo(helper, (AutomobileEntity) fixture.level.getEntity(fixture.entity));
                    fixture.assertNoDrops(helper);
                    helper.assertTrue(state.vehicle(fixture.vehicle).owner().id().equals(fixture.owner.player.getUUID()) && state.vehicle(fixture.vehicle).condition() == 47,
                            "Neither recovery nor a store/collect cycle repairs damage or changes ownership for free");
                    finished[0] = true; fixture.close(); helper.succeed();
                }
                if (ticks[0] >= 2150) helper.fail("Native recovery incomplete: " + VehicleRecoveryService.status(fixture.owner.player, fixture.vehicle));
            } catch (Exception | Error failure) {
                finished[0] = true; fixture.close();
                if (failure instanceof RuntimeException runtime) throw runtime;
                if (failure instanceof Error error) throw error;
                throw new AssertionError(failure);
            }
        }, () -> { finished[0] = true; fixture.close(); }, () -> NativeFixtureReadiness.describe(fixture.level, fixture.chunks, fixture.garage.groundY() + 1, readinessStarted));
    }

    static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture society; final TestHunters owner, intruder; final ServerLevel level;
        final InfrastructurePlan.Facility garage; final UUID vehicle = UUID.randomUUID(), entity = UUID.randomUUID(), guest;
        AutomobileEntity original; CompoundTag originalData; final Set<Long> chunks; final Map<ServerLevel, Object> roads; final Object previousRoads;
        final ItemStack cargo; final String closedCell; final AABB pickupBox, destinationBox; final Vec3 pickup;
        boolean closed;
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper) throws Exception {
            society = new NativeSocietyCityLifeGameTests.Fixture(helper, false); level = society.level;
            owner = TestHunters.unawakened(helper); intruder = TestHunters.unawakened(helper); society.registerPlayer(owner.player); society.registerPlayer(intruder.player);
            guest = intruder.player.getUUID();
            owner.state().golds = 10_000; intruder.state().golds = 10_000;
            var f = RoadFurnitureGameTests.fixture(23, 805376, 800000);
            garage = f.infrastructure().facilities().stream().filter(facility -> facility.kind() == FacilityKind.PARKING).findFirst().orElseThrow();
            var junction = f.graph().snapshot().anchors().getFirst().anchors().junction().point();
            var path = new RoadVehicleRoute(f.road()).route(junction, new Point(garage.entrance().getX(), garage.entrance().getZ())).orElseThrow();
            closedCell = "incident/" + UUID.randomUUID() + "/" + path.cells().getFirst();
            chunks = new TreeSet<>(RoadConstructionServer.requiredChunks(path.points()));
            for (int x = garage.footprint().minX() >> 4; x <= garage.footprint().maxX() >> 4; x++)
                for (int z = garage.footprint().minZ() >> 4; z <= garage.footprint().maxZ() >> 4; z++) chunks.add(ChunkPos.asLong(x, z));
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class); constructor.setAccessible(true);
            var parkingOnly = (InfrastructurePlan) constructor.newInstance(23L, f.cities().fingerprint(), f.graph().fingerprint(), List.of(garage), List.of(), List.of());
            var infrastructure = InfrastructureSavedData.create(f.infrastructure()); var roadData = RoadConstructionSavedData.create(f.road());
            for (long key : chunks) {
                var position = new ChunkPos(key); level.setChunkForced(position.x, position.z, true); var chunk = RoadFurnitureGameTests.chunk(level, position);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                    for (int y = 64; y < 70; y++) chunk.setBlockState(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), false);
                RoadConstruction.build(chunk, f.road()); InfrastructureGeneration.build(chunk, parkingOnly);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                    if (f.road().surface(x, z).isPresent() || garage.footprint().contains(x, z)) for (int y = 64; y <= garage.maximumY(); y++) {
                        var at = new BlockPos(x, y, z); level.setBlock(at, chunk.getBlockState(at), 2);
                        var source = chunk.getBlockEntity(at); var live = level.getBlockEntity(at);
                        if (source != null && live != null) live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                    }
                if (f.road().reservesChunk(position.x, position.z)) { roadData.markComplete(position.x, position.z, f.road()); level.getChunk(position.x, position.z).setData(RoadConstructionServer.CHUNK_PROOF, f.road().fingerprint()); }
                if (parkingOnly.reservesChunk(position.x, position.z)) infrastructure.markComplete(position.x, position.z);
            }
            society.active.put(level, infrastructure); society.state.bind(f.infrastructure().fingerprint());
            society.state.registerFacility(garage.id(), garage.kind().name(), garage.countryId(), garage.cityId(), garage.address());
            var field = RoadConstructionServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true); roads = (Map<ServerLevel, Object>) field.get(null);
            var active = Class.forName(RoadConstructionServer.class.getName() + "$Active").getDeclaredConstructor(RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class, RoadSurfacePalette.class); active.setAccessible(true);
            previousRoads = roads.put(level, active.newInstance(f.road(), roadData, new RoadConstructionServer.Diagnostics(true, 0, 0), RoadSurfacePalette.legacy()));
            pickup = new Vec3(junction.x() + .5, f.road().surface(junction.x(), junction.z()).orElseThrow().surfaceY(), junction.z() + .5);
            owner.player.setPos(pickup.add(4, 0, 0)); intruder.player.setPos(pickup.add(5, 0, 0));
            cargo = new ItemStack(Items.DIAMOND, 7); cargo.set(DataComponents.CUSTOM_NAME, Component.literal("Serialized recovery cargo"));
            pickupBox = new AABB(pickup, pickup).inflate(24); destinationBox = new AABB(Vec3.atCenterOf(garage.entrance()), Vec3.atCenterOf(garage.entrance())).inflate(32);
        }
        boolean entityChunksReady() {
            return chunks.stream().allMatch(key -> level.areEntitiesLoaded(key)
                    && level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(key) * 16 + 8, garage.groundY() + 1, ChunkPos.getZ(key) * 16 + 8)));
        }
        // Observe both native predicates independently, without obtaining chunks,
        // requesting tickets, processing pending tasks or changing readiness.
        String chunkReadinessObservation() {
            int loaded = 0, ticking = 0, both = 0, forced = 0;
            var unavailable = new ArrayList<String>();
            for (long key : chunks) {
                var position = new ChunkPos(key);
                boolean l = level.areEntitiesLoaded(key);
                boolean t = level.isPositionEntityTicking(new BlockPos(position.getMiddleBlockX(), garage.groundY() + 1, position.getMiddleBlockZ()));
                boolean f = level.getForcedChunks().contains(key);
                if (l) loaded++;
                if (t) ticking++;
                if (l && t) both++;
                if (f) forced++;
                if ((!l || !t || !f) && unavailable.size() < 16)
                    unavailable.add(position + ":loaded=" + l + ",ticking=" + t + ",forced=" + f);
            }
            return "dimension=" + level.dimension().location() + " gameTime=" + level.getGameTime()
                    + " required=" + chunks.size() + " loaded=" + loaded + " ticking=" + ticking + " both=" + both
                    + " forced=" + forced + " unavailableSample=" + unavailable;
        }
        void publish(GameTestHelper helper) {
            publish(helper, "huntersgates:delivery_van", new Actor(ActorKind.PLAYER, owner.player.getUUID()));
        }
        void publish(GameTestHelper helper, String model, Actor account) {
            helper.assertTrue(original == null && entityChunksReady(), "Publish only after actual native entity-chunk readiness");
            original = AutomobilityAdapter.create(level, entity, model, pickup, 0, false);
            original.setRearAttachment(RearAttachmentType.CHEST);
            ((Container) original.getRearAttachment()).setItem(0, cargo.copy());
            original.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG, vehicle); original.getPersistentData().putLong("huntersgates_generation", 1);
            originalData = AutomobilityAdapter.capture(original);
            TransportService.state(level.getServer()).registerVehicle(new Vehicle(vehicle, account, model, garage.id(),
                    VehicleStatus.PARKED, entity, null, null, -1, 2400, true, Set.of(guest), 1234, 47, originalData.toString()));
            helper.assertTrue(level.addFreshEntity(original), "The exact registered native cargo van joins the live fixture world");
            helper.assertTrue(level.getEntity(entity) == original, "Ready native publication makes precisely the registered body visible: " + visibility());
        }
        String visibility() {
            var v = TransportService.state(level.getServer()).vehicle(vehicle);
            return "body=" + level.getEntity(entity) + " originalRemoved=" + (original != null && original.isRemoved())
                    + " ready=" + entityChunksReady() + " status=" + (v == null ? null : v.status())
                    + " managed=" + (v != null && VehicleOwnershipService.mayManage(owner.player, v))
                    + " owner=" + owner.player.position() + " pickup=" + pickup + " native=" + (original == null ? null : original.position());
        }
        void assertCargo(GameTestHelper helper, AutomobileEntity body) {
            helper.assertTrue(body != null && body.getUUID().equals(entity) && body.getRearAttachment() instanceof Container,
                    "Garage restores the same native automobile identity and real chest attachment");
            var contents = ((Container) body.getRearAttachment()).getItem(0);
            helper.assertTrue(contents.getCount() == cargo.getCount() && ItemStack.isSameItemSameComponents(contents, cargo),
                    "The original item count and native custom components survive recovery and storage");
        }
        void assertNoDrops(GameTestHelper helper) {
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, pickupBox).isEmpty() && level.getEntitiesOfClass(ItemEntity.class, destinationBox).isEmpty(),
                    "Managed retirement must not call the native attachment-removal path that drops another copy of cargo");
        }
        @Override public void close() {
            if (closed) return; closed = true; var live = level.getEntity(entity);
            if (live instanceof AutomobileEntity auto) { auto.hitboxes.forEach(Entity::discard); auto.discard(); }
            if (previousRoads == null) roads.remove(level); else roads.put(level, previousRoads);
            for (long key : chunks) level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false);
            owner.close(); intruder.close(); society.close();
        }
    }
}
