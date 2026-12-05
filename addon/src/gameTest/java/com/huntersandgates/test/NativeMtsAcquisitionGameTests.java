package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernGenerationQuarantine;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryModel.RoadPolicy;
import com.huntersandgates.country.CountryModel.SupplyRegion;
import com.huntersandgates.country.CountryModel.TrafficSide;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.phone.PhoneTravel;
import com.huntersandgates.phone.PhoneVehicleService;
import com.huntersandgates.transport.service.NativeVehicleAcquisition;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState.Actor;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import com.huntersandgates.transport.service.TransportState.Vehicle;
import com.huntersandgates.transport.service.TransportState.VehicleStatus;
import com.huntersandgates.transport.service.VehicleOwnershipService;
import com.huntersandgates.transport.vehicle.MtsRoadBackend;
import com.huntersandgates.transport.vehicle.MtsVehicleItems;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.huntersandgates.transport.vehicle.RoadVehicleBackends;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import mcinterface1211.BuilderEntityExisting;
import mcinterface1211.WrapperWorld;
import minecrafttransportsimulator.entities.instances.PartInteractable;
import minecrafttransportsimulator.items.components.AItemPack;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.packloading.PackParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native items enter the existing ledger once; resale transfers the same original and finite funds. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMtsAcquisitionGameTests {
    private static final MtsRoadBackend BACKEND = MtsRoadBackend.INSTANCE;
    private NativeMtsAcquisitionGameTests() {}

    @GameTest(template="empty", batch="huntersgates_native_mts_acquisition", timeoutTicks=900)
    public static void nativeOriginalItemRegistersOnceAndResaleTransfersTheSameVehicle(GameTestHelper helper) throws Exception {
        run(helper, NativeMtsAcquisitionGameTests::originalAndResale);
    }

    @GameTest(template="empty", batch="huntersgates_native_mts_acquisition_cargo", timeoutTicks=900)
    public static void nativeCargoInOriginalVehicleBlocksResaleWithoutChangingCustodyOrFunds(GameTestHelper helper) throws Exception {
        run(helper, NativeMtsAcquisitionGameTests::cargoCustody);
    }

    @GameTest(template="empty", batch="huntersgates_native_mts_public_procurement", timeoutTicks=360)
    public static void publicBusProcurementConsumesOneOriginalAndFiniteCityFunds(GameTestHelper helper) throws Exception {
        run(helper, NativeMtsAcquisitionGameTests::publicProcurement);
    }

    @FunctionalInterface private interface Trial { void exercise(GameTestHelper helper, Fixture fixture) throws Exception; }

    private static void run(GameTestHelper helper, Trial trial) throws Exception {
        var fixture = new Fixture(helper);
        boolean[] done = {false}, started = {false}; int[] ticks = {0};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                if (!started[0]) {
                    if (!fixture.ready()) {
                        helper.assertTrue(++ticks[0] < 320, "The actual dealership garage becomes entity-ticking");
                        return;
                    }
                    started[0] = true;
                    exerciseModern(helper, fixture, trial);
                } else {
                    exerciseModern(helper, fixture, (h, f) -> f.advanceParking(h));
                }
                if (fixture.pendingParking != null) return;
                done[0] = true; fixture.close(); helper.succeed();
            } catch (Exception | Error failure) {
                done[0] = true; fixture.close();
                if (failure instanceof AssertionError) throw new GameTestAssertException(failure.toString());
                if (failure instanceof Error error) throw error;
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new RuntimeException(failure);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static void exerciseModern(GameTestHelper helper, Fixture fixture, Trial trial) throws Exception {
        // These are explicitly completed disposable facilities. The normal
        // modern-world admission receipt is scoped to this synchronous trial.
        var field = ModernWorldServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
        var active = (Map<ServerLevel, Boolean>) field.get(null);
        Boolean previous = active.put(fixture.city.level, true);
        try { trial.exercise(helper, fixture); }
        finally { if (previous == null) active.remove(fixture.city.level); else active.put(fixture.city.level, previous); }
    }

    private static ItemStack original(RoadVehicleCatalog.Entry entry) {
        return MtsVehicleItems.copyNativeStack(MtsRoadBackend.resolveModel(entry.nativeKey()).getNewStack(null));
    }

    private static PhoneVehicleService.Offer offer(ServerPlayer player, PhoneTravel.Action action, UUID registration) {
        var offers = PhoneVehicleService.offers(player);
        return offers.stream()
                .filter(o -> o.choice().action() == action && java.util.Objects.equals(registration, o.choice().registration()))
                .findFirst().orElseThrow(() -> new GameTestAssertException("Missing actual phone offer: " + action
                        + "; available actions: " + offers.stream().map(o -> o.choice().action()).toList()));
    }

    private static void originalAndResale(GameTestHelper h, Fixture f) throws Exception {
        var state = TransportService.state(f.city.level.getServer());
        var original = original(RoadVehicleCatalog.SEDAN);
        original.set(DataComponents.CUSTOM_NAME, Component.literal("Fixture original sedan"));
        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original.copy());
        f.atDealer(f.owner.player);
        h.assertTrue(RoadVehicleCatalog.SEDAN.model().equals(NativeVehicleAcquisition.model(original))
                        && NativeVehicleAcquisition.mayRegister(f.owner.player, f.dealer.id(), f.parking.id()),
                "One real registered Blue Seoul item is recognized at the completed authorized dealership");
        var quoted = offer(f.owner.player, PhoneTravel.Action.REGISTER_VEHICLE, null);
        h.assertTrue(quoted.row().fare() == 0 && quoted.sourceItem().equals(NativeVehicleAcquisition.snapshot(f.owner.player, original)),
                "The real phone binds the exact original stack and components without charging for a fabricated replacement");

        var before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.buyer.player, quoted).ok(), "Another caller cannot consume the owner's item quote");
        before.assertUnchanged(h, f, "Wrong-caller registration");

        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original(RoadVehicleCatalog.VAN));
        before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.owner.player, quoted).ok(), "A different real native model invalidates the item quote");
        before.assertUnchanged(h, f, "Wrong-model registration");

        var changed = original.copy(); changed.set(DataComponents.CUSTOM_NAME, Component.literal("Changed after quote"));
        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, changed);
        before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.owner.player, quoted).ok(), "Changed components invalidate the old quote even when its model is unchanged");
        before.assertUnchanged(h, f, "Stale-component registration");

        var multiple = original.copy(); multiple.setCount(2);
        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, multiple);
        before = Snapshot.capture(f);
        h.assertTrue(NativeVehicleAcquisition.model(multiple) == null
                        && !NativeVehicleAcquisition.register(f.owner.player, f.dealer.id(), f.parking.id(), quoted.sourceItem()).ok(),
                "A registration cannot consume an ambiguous stack of multiple originals");
        before.assertUnchanged(h, f, "Multiple-original registration");

        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original.copy());
        f.atGarage(f.owner.player); before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.owner.player, quoted).ok(), "Leaving the dealership invalidates original registration");
        before.assertUnchanged(h, f, "Out-of-range registration");
        f.atDealer(f.owner.player);
        quoted = offer(f.owner.player, PhoneTravel.Action.REGISTER_VEHICLE, null);
        before = Snapshot.capture(f);
        var registration = PhoneVehicleService.execute(f.owner.player, quoted);
        h.assertTrue(registration.ok(), "The exact held original registers through the real phone service: " + registration.message());
        UUID id = registration.tripId(); var stored = state.vehicle(id);
        h.assertTrue(f.owner.player.getOffhandItem().isEmpty() && state.vehicles().size() == 1
                        && stored.status() == VehicleStatus.STORED && !stored.nativeData().isEmpty()
                        && stored.model().equals(RoadVehicleCatalog.SEDAN.model())
                        && f.city.level.getEntity(stored.entityId()) == null
                        && before.nativeEntities().equals(new HashSet<>(WrapperWorld.getWrapperFor(f.city.level).allEntities))
                        && f.owner.state().golds == before.ownerGold() && f.buyer.state().golds == before.buyerGold()
                        && f.city.state.publicBalance(0) == before.publicGold(),
                "Exactly one item becomes one stored registration without publishing a native body or changing any wallet");
        before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.owner.player, quoted).ok(), "A consumed original quote cannot register a second vehicle");
        before.assertUnchanged(h, f, "Replayed original registration");

        f.atGarage(f.owner.player);
        var collected = RoadTrafficServer.collect(f.owner.player, id);
        h.assertTrue(collected.ok(), "The registered native original is collectible: " + collected.message());
        var body = (BuilderEntityExisting) f.city.level.getEntity(stored.entityId());
        h.assertTrue(body != null && BACKEND.ready(body), "Collection publishes the actual original provider");
        f.awaitParking(h, f.owner.player, id, body,
                (helper, fixture) -> resaleParkedOriginal(helper, fixture, id, stored.entityId(), body));
    }

    private static void resaleParkedOriginal(GameTestHelper h, Fixture f, UUID id, UUID bodyId,
                                             BuilderEntityExisting body) throws Exception {
        var state = TransportService.state(f.city.level.getServer());
        var nativeBody = MtsRoadBackend.nativeVehicle(body);
        UUID nativeId = nativeBody.uniqueUUID, serial = UUID.randomUUID();
        Set<UUID> partIds = nativeBody.allParts.stream().filter(part -> !part.isFake())
                .map(part -> part.uniqueUUID).collect(Collectors.toSet());
        body.getPersistentData().putUUID("fixture_original_native_serial", serial);
        state.captureVehicle(id, BACKEND.capture(body).toString(), 777, 83, VehicleStatus.PARKED);
        h.assertTrue(VehicleOwnershipService.keys(f.owner.player, id, true, f.buyer.player.getUUID(), true).ok()
                        && VehicleOwnershipService.mayUse(f.buyer.player, state.vehicle(id)),
                "The actual owner can issue a named native-vehicle key before transfer");
        h.assertTrue(RoadTrafficServer.store(f.owner.player, id).ok() && body.isRemoved()
                        && WrapperWorld.getWrapperFor(f.city.level).getEntity(nativeId) == null,
                "Storage captures and removes the same native original and its parts");
        f.atDealer(f.owner.player);
        long buyback = VehicleOwnershipService.buybackQuote(f.owner.player, f.dealer.id(), id);
        h.assertTrue(buyback == 597, "Native original buyback uses its authoritative model, wear and finite price");
        var before = Snapshot.capture(f);
        h.assertFalse(VehicleOwnershipService.sellUsed(f.owner.player, f.dealer.id(), id, buyback + 1).ok(), "A stale native buyback price is refused");
        before.assertUnchanged(h, f, "Stale buyback quote");
        var sell = offer(f.owner.player, PhoneTravel.Action.SELL_VEHICLE, id);
        h.assertTrue(PhoneVehicleService.execute(f.owner.player, sell).ok()
                        && f.owner.state().golds == before.ownerGold() + buyback
                        && f.city.state.publicBalance(0) == before.publicGold() - buyback,
                "Selling the original transfers exactly the native buyback price out of finite public funds");
        var listed = state.vehicle(id);
        h.assertTrue(listed.owner().kind() == ActorKind.PUBLIC && listed.entityId().equals(bodyId)
                        && listed.odometer() == 777 && listed.condition() == 83 && listed.keys().isEmpty()
                        && !VehicleOwnershipService.mayUse(f.buyer.player, listed),
                "The same original becomes used stock with its wear and identity intact and all old keys revoked");
        before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.owner.player, sell).ok(), "A used sale cannot pay the original seller twice");
        before.assertUnchanged(h, f, "Replayed native sale");

        f.atDealer(f.buyer.player);
        var listing = VehicleOwnershipService.used(f.buyer.player, f.dealer.id());
        h.assertTrue(listing.size() == 1 && listing.getFirst().registration().equals(id) && listing.getFirst().price() == 846,
                "The used counter lists the exact existing native registration at the condition-based price");
        var purchase = offer(f.buyer.player, PhoneTravel.Action.BUY_USED_VEHICLE, id);
        before = Snapshot.capture(f);
        h.assertFalse(VehicleOwnershipService.buyUsed(f.buyer.player, f.dealer.id(), id, 847).ok(), "A stale native used-purchase price is refused");
        before.assertUnchanged(h, f, "Stale used-purchase quote");
        h.assertTrue(PhoneVehicleService.execute(f.buyer.player, purchase).ok()
                        && f.buyer.state().golds == before.buyerGold() - 846
                        && f.city.state.publicBalance(0) == before.publicGold() + 846
                        && f.owner.state().golds == before.ownerGold(),
                "The real buyer pays once into the existing public wallet for the same used native vehicle");
        var acquired = state.vehicle(id);
        h.assertTrue(state.vehicles().size() == 1 && acquired.owner().equals(new Actor(ActorKind.PLAYER, f.buyer.player.getUUID()))
                        && acquired.entityId().equals(bodyId) && acquired.keys().isEmpty()
                        && !VehicleOwnershipService.mayUse(f.owner.player, acquired)
                        && !VehicleOwnershipService.keys(f.owner.player, id, false, null, false).ok(),
                "Ownership transfers once without minting a vehicle and the former owner's authority is revoked");
        before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.buyer.player, purchase).ok(), "The used original cannot be purchased twice");
        before.assertUnchanged(h, f, "Replayed native purchase");
        f.atGarage(f.owner.player);
        h.assertFalse(RoadTrafficServer.collect(f.owner.player, id).ok(), "The former owner cannot collect the transferred original");
        f.atGarage(f.buyer.player);
        var afterSale = RoadTrafficServer.collect(f.buyer.player, id);
        h.assertTrue(afterSale.ok(), "The new owner collects the same native original: " + afterSale.message());
        var transferredBody = (BuilderEntityExisting) f.city.level.getEntity(bodyId);
        var transferredNative = MtsRoadBackend.nativeVehicle(transferredBody);
        h.assertTrue(transferredNative.uniqueUUID.equals(nativeId) && transferredBody.getPersistentData().getUUID("fixture_original_native_serial").equals(serial)
                        && transferredNative.allParts.stream().filter(part -> !part.isFake())
                                .map(part -> part.uniqueUUID).collect(Collectors.toSet()).equals(partIds)
                        && state.vehicle(id).odometer() == 777 && state.vehicle(id).condition() == 83,
                "The original MC UUID, native UUID, installed part identities, serial and wear survive resale and real collection");
        f.awaitParking(h, f.buyer.player, id, transferredBody,
                (helper, fixture) -> destroyTransferredOriginal(helper, fixture, id, bodyId, nativeId));
    }

    private static void destroyTransferredOriginal(GameTestHelper h, Fixture f, UUID id, UUID bodyId,
                                                    UUID nativeId) {
        var state = TransportService.state(f.city.level.getServer());
        h.assertTrue(RoadTrafficServer.store(f.buyer.player, id).ok(), "The new owner can store the same original again");
        h.assertTrue(RoadTrafficServer.collect(f.buyer.player, id).ok(), "The original remains collectible before an actual destructive removal");
        var body = (BuilderEntityExisting) f.city.level.getEntity(bodyId);
        BACKEND.discard(body);
        h.assertTrue(state.vehicle(id).status() == VehicleStatus.WRECKED && state.vehicle(id).nativeData().isEmpty()
                        && f.city.level.getEntity(bodyId) == null
                        && WrapperWorld.getWrapperFor(f.city.level).getEntity(nativeId) == null,
                "Actual native destruction retires the original body and leaves an empty wreck record");
        var before = Snapshot.capture(f);
        h.assertTrue(!VehicleOwnershipService.repair(f.buyer.player, id).ok() && !RoadTrafficServer.collect(f.buyer.player, id).ok(),
                "Paying a legacy repair fee cannot manufacture a replacement native original from an empty wreck");
        before.assertUnchanged(h, f, "Destroyed-native repair and collection");
    }

    @SuppressWarnings("unchecked")
    private static void publicProcurement(GameTestHelper h, Fixture f) throws Exception {
        var server = f.city.level.getServer();
        var current = CountryServer.data(server);
        var field = CountryServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
        var active = (Map<MinecraftServer, CountrySavedData>) field.get(null);
        var previous = active.put(server, new CountrySavedData(CountryState.restore(current.state().save())));
        try { publicProcurementActive(h, f); }
        finally { if (previous == null) active.remove(server); else active.put(server, previous); }
    }

    private static void publicProcurementActive(GameTestHelper h, Fixture f) throws Exception {
        var server = f.city.level.getServer(); var state = TransportService.state(server);
        var countries = CountryServer.state(server);
        int country = f.terminal.countryId();
        var original = original(RoadVehicleCatalog.BUS);
        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original.copy());
        f.atTerminal(f.owner.player);
        countries.editRoad(country, RoadPolicy.defaults(), false);
        var expected = new NativeVehicleAcquisition.FleetQuote(RoadVehicleCatalog.BUS.model(),
                NativeVehicleAcquisition.snapshot(f.owner.player, original), 3840);
        var before = Snapshot.capture(f);
        h.assertTrue(NativeVehicleAcquisition.fleetQuote(f.owner.player, f.terminal.id()) == null
                        && !NativeVehicleAcquisition.supplyFleet(f.owner.player, f.terminal.id(), expected).ok(),
                "An old unspecified traffic policy cannot pay for or assign a native public bus");
        before.assertUnchanged(h, f, "Unspecified-country public procurement");
        countries.editRoad(country, new RoadPolicy(TrafficSide.RIGHT, SupplyRegion.EUROPE, false), false);
        before = Snapshot.capture(f);
        h.assertTrue(NativeVehicleAcquisition.fleetQuote(f.owner.player, f.terminal.id()) == null
                        && !NativeVehicleAcquisition.supplyFleet(f.owner.player, f.terminal.id(), expected).ok(),
                "A country that excludes this supplier and disallows imports cannot acquire the held native bus");
        before.assertUnchanged(h, f, "Blocked-import public procurement");
        countries.editRoad(country, new RoadPolicy(TrafficSide.RIGHT, SupplyRegion.GLOBAL, true), false);
        var quoted = NativeVehicleAcquisition.fleetQuote(f.owner.player, f.terminal.id());
        h.assertTrue(expected.equals(quoted), "Explicit country policy and the exact held native bus produce the bounded quote of 3840 gold");

        long available = f.city.state.publicBalance(country);
        h.assertTrue(f.city.state.spendPublic(country, available), "The fixture can exhaust its actual finite public account");
        before = Snapshot.capture(f);
        h.assertTrue(NativeVehicleAcquisition.fleetQuote(f.owner.player, f.terminal.id()) == null
                        && !NativeVehicleAcquisition.supplyFleet(f.owner.player, f.terminal.id(), quoted).ok(),
                "An empty treasury cannot mint seller gold or consume the original bus");
        before.assertUnchanged(h, f, "Unfunded public procurement");
        h.assertTrue(f.city.state.creditPublic(country, available), "The disposable treasury is explicitly restored for the funded trial");
        h.assertTrue(expected.equals(NativeVehicleAcquisition.fleetQuote(f.owner.player, f.terminal.id())),
                "Restoring the finite public balance restores the same actual native bus service quote");
        h.assertTrue(f.owner.player.isAlive() && !f.owner.player.isRemoved() && !f.owner.player.isSpectator()
                        && !f.owner.player.isPassenger() && f.owner.player.level().dimension().equals(Level.OVERWORLD)
                        && ModernWorldServer.enabled(f.city.level) && RoadVehicleBackends.available()
                        && InfrastructureServer.planFor(f.city.level).orElseThrow().fingerprint()
                            .equals(CityLifeService.state(server).infrastructureFingerprint()),
                "The actual phone context has an active caller, enabled modern world and matching infrastructure receipt");
        h.assertTrue(f.city.level.hasChunkAt(f.terminal.entrance()) && f.city.level.hasChunkAt(f.terminal.terminal())
                        && f.owner.player.distanceToSqr(Vec3.atCenterOf(f.terminal.entrance())) <= 24 * 24
                        && f.owner.player.distanceToSqr(Vec3.atCenterOf(f.terminal.terminal())) <= 24 * 24,
                "The supplier is within the phone's loaded public-terminal interaction area");
        var phone = offer(f.owner.player, PhoneTravel.Action.SUPPLY_PUBLIC_BUS, null);
        h.assertTrue(phone.row().fare() == 3840 && phone.sourceItem().equals(expected.original())
                        && phone.choice().garage().equals(f.terminal.id()),
                "The actual phone offer binds one held original and its physical public terminal");
        before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.buyer.player, phone).ok(), "Another actor cannot accept the supplier's public-funded phone offer");
        before.assertUnchanged(h, f, "Wrong-supplier public procurement");
        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original(RoadVehicleCatalog.SEDAN));
        before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.owner.player, phone).ok(), "Changing the actual held vehicle invalidates public procurement");
        before.assertUnchanged(h, f, "Changed-original public procurement");
        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original.copy());
        before = Snapshot.capture(f);
        h.assertFalse(NativeVehicleAcquisition.supplyFleet(f.owner.player, f.terminal.id(),
                new NativeVehicleAcquisition.FleetQuote(expected.model(), expected.original(), 3841)).ok(),
                "A stale public purchase price cannot transfer funds");
        before.assertUnchanged(h, f, "Stale-price public procurement");
        f.atDealer(f.owner.player); before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.owner.player, phone).ok(), "Public bus delivery must occur at its real terminal");
        before.assertUnchanged(h, f, "Remote public procurement");
        f.atTerminal(f.owner.player);
        phone = offer(f.owner.player, PhoneTravel.Action.SUPPLY_PUBLIC_BUS, null);
        before = Snapshot.capture(f);
        var supplied = PhoneVehicleService.execute(f.owner.player, phone);
        h.assertTrue(supplied.ok(), "A real native bus is supplied through its funded phone quote: " + supplied.message());
        var bus = state.vehicle(supplied.tripId());
        h.assertTrue(f.owner.player.getOffhandItem().isEmpty() && state.vehicles().size() == 1
                        && bus.owner().equals(new Actor(ActorKind.PUBLIC, new UUID(0, country + 1)))
                        && bus.model().equals(RoadVehicleCatalog.BUS.model()) && bus.garage().equals(f.terminal.id())
                        && bus.status() == VehicleStatus.STORED && !bus.nativeData().isEmpty()
                        && f.city.level.getEntity(bus.entityId()) == null
                        && before.nativeEntities().equals(new HashSet<>(WrapperWorld.getWrapperFor(f.city.level).allEntities))
                        && f.owner.state().golds == before.ownerGold() + 3840
                        && f.city.state.publicBalance(country) == before.publicGold() - 3840,
                "One original item becomes one stored public bus at the actual terminal with exactly one finite payment of 3840 gold");
        before = Snapshot.capture(f);
        h.assertFalse(PhoneVehicleService.execute(f.owner.player, phone).ok(), "The consumed public bus offer cannot pay or register twice");
        before.assertUnchanged(h, f, "Replayed public procurement");

        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original(RoadVehicleCatalog.BUS));
        before = Snapshot.capture(f);
        var second = NativeVehicleAcquisition.supplyFleet(f.owner.player, f.terminal.id(),
                NativeVehicleAcquisition.fleetQuote(f.owner.player, f.terminal.id()));
        h.assertTrue(second.ok() && !second.tripId().equals(supplied.tripId()) && state.vehicles().size() == 2
                        && f.owner.player.getOffhandItem().isEmpty()
                        && f.owner.state().golds == before.ownerGold() + 3840
                        && f.city.state.publicBalance(country) == before.publicGold() - 3840,
                "A second distinct real bus consumes a second original and a second finite payment");
        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original(RoadVehicleCatalog.BUS));
        before = Snapshot.capture(f);
        h.assertTrue(NativeVehicleAcquisition.fleetQuote(f.owner.player, f.terminal.id()) == null
                        && !NativeVehicleAcquisition.supplyFleet(f.owner.player, f.terminal.id(), expected).ok(),
                "A terminal's bounded two-bus allocation refuses a third original");
        before.assertUnchanged(h, f, "Full-terminal public procurement");
    }

    private static void cargoCustody(GameTestHelper h, Fixture f) throws Exception {
        var state = TransportService.state(f.city.level.getServer());
        var seed = BACKEND.create(f.city.level, UUID.randomUUID(), RoadVehicleCatalog.VAN.nativeKey(), f.exit(), 0, false);
        ItemStack original; double fuel;
        try {
            h.assertTrue(BACKEND.publish(seed), "The disposable native original van publishes with its real factory loadout");
            var nativeBody = MtsRoadBackend.nativeVehicle(seed);
            AItemPack<?> box = PackParser.getItem("iv_tpp", "trin_crate1", "");
            h.assertTrue(box != null, "The exact Trin Parts pack contains its real metal cargo crate");
            nativeBody.addPartFromStack(box.getNewStack(null), null, 19, false, true);
            var storage = storage(seed);
            h.assertTrue(storage.inventory.getSize() == 27,
                    "The original van accepts its actual metal crate in native cargo slot 19");
            storage.inventory.setStack(InterfaceManager.coreInterface.getStackForProperties("minecraft:diamond", 0, 7), 0);
            fuel = nativeBody.fuelTank.getFluidLevel();
            original = MtsVehicleItems.copyNativeStack(nativeBody.getStack());
        } finally { BACKEND.discard(seed); }
        h.assertTrue(original.getCount() == 1 && RoadVehicleCatalog.VAN.model().equals(NativeVehicleAcquisition.model(original)),
                "The native engine packs one real original item containing its installed crate and cargo");
        f.owner.player.setItemInHand(InteractionHand.OFF_HAND, original);
        f.atDealer(f.owner.player);
        var registration = NativeVehicleAcquisition.register(f.owner.player, f.dealer.id(), f.parking.id(),
                NativeVehicleAcquisition.snapshot(f.owner.player, original));
        h.assertTrue(registration.ok() && f.owner.player.getOffhandItem().isEmpty(),
                "The actual packed original enters registration once without discarding its cargo: " + registration.message());
        UUID id = registration.tripId(); UUID bodyId = state.vehicle(id).entityId();
        f.atGarage(f.owner.player);
        var collected = RoadTrafficServer.collect(f.owner.player, id);
        h.assertTrue(collected.ok(), "The cargo-bearing original restores through the actual garage: " + collected.message());
        var body = (BuilderEntityExisting) f.city.level.getEntity(bodyId);
        assertDiamonds(h, body, 7);
        h.assertTrue(MtsRoadBackend.nativeVehicle(body).fuelTank.getFluidLevel() == fuel,
                "Importing a packed original preserves its native fuel quantity without a default refill");
        UUID nativeId = MtsRoadBackend.nativeVehicle(body).uniqueUUID;
        f.awaitParking(h, f.owner.player, id, body,
                (helper, fixture) -> cargoParkedOriginal(helper, fixture, id, bodyId, nativeId));
    }

    private static void cargoParkedOriginal(GameTestHelper h, Fixture f, UUID id, UUID bodyId,
                                            UUID nativeId) throws Exception {
        h.assertTrue(RoadTrafficServer.store(f.owner.player, id).ok(), "Native cargo and installed crate enter the existing custody envelope");
        f.atDealer(f.owner.player);
        var before = Snapshot.capture(f);
        h.assertTrue(VehicleOwnershipService.buybackQuote(f.owner.player, f.dealer.id(), id) < 0
                        && !VehicleOwnershipService.sellUsed(f.owner.player, f.dealer.id(), id, 1).ok(),
                "Native crate contents prevent resale without relying on the old automobile item-list shape");
        before.assertUnchanged(h, f, "Cargo-bearing native resale");
        h.assertTrue(f.city.level.getEntitiesOfClass(ItemEntity.class, f.parkingBox).stream()
                        .noneMatch(entity -> entity.getItem().is(Items.DIAMOND)),
                "Native storage and rejected resale never drop a duplicate cargo stack");
        f.atGarage(f.owner.player);
        h.assertTrue(RoadTrafficServer.collect(f.owner.player, id).ok(), "The refused original remains collectible with its exact cargo");
        var body = (BuilderEntityExisting) f.city.level.getEntity(bodyId);
        h.assertTrue(MtsRoadBackend.nativeVehicle(body).uniqueUUID.equals(nativeId), "Rejected resale keeps the same native original identity");
        assertDiamonds(h, body, 7);
        var storage = storage(body);
        var stack = storage.inventory.getStack(0);
        var removed = stack.split(7); storage.inventory.setStack(stack, 0);
        h.assertTrue(f.owner.player.getInventory().add(MtsVehicleItems.copyNativeStack(removed))
                        && f.owner.player.getInventory().countItem(Items.DIAMOND) == 7 && storage.inventory.getStack(0).isEmpty(),
                "The fixture removes the same seven cargo items into the owner's real inventory");
        f.awaitParking(h, f.owner.player, id, body,
                (helper, fixture) -> emptyCargoParkedOriginal(helper, fixture, id));
    }

    private static void emptyCargoParkedOriginal(GameTestHelper h, Fixture f, UUID id) throws Exception {
        var state = TransportService.state(f.city.level.getServer());
        h.assertTrue(RoadTrafficServer.store(f.owner.player, id).ok(), "The empty original cargo box remains installed in stored custody");
        f.atDealer(f.owner.player);
        h.assertTrue(MtsVehicleItems.snapshotCargoSlots(TagParser.parseTag(state.vehicle(id).nativeData())) == 27
                        && VehicleOwnershipService.buybackQuote(f.owner.player, f.dealer.id(), id) > 0,
                "Installed empty cargo capacity remains saleable; it is distinct from nonempty native cargo");
    }

    private static PartInteractable storage(BuilderEntityExisting body) {
        return MtsRoadBackend.nativeVehicle(body).allParts.stream().filter(PartInteractable.class::isInstance)
                .map(PartInteractable.class::cast).filter(part -> part.inventory != null && part.inventory.getSize() > 0)
                .findFirst().orElseThrow(() -> new AssertionError("Missing actual installed native inventory"));
    }

    private static void assertDiamonds(GameTestHelper h, BuilderEntityExisting body, int count) {
        var stack = storage(body).inventory.getStack(0);
        h.assertTrue(stack.getSize() == count && InterfaceManager.coreInterface.getStackItemName(stack).equals("minecraft:diamond"),
                "Original native custody retains the exact real diamond cargo and count");
    }

    private record Snapshot(Set<Vehicle> registrations, ItemStack ownerHand, ItemStack buyerHand,
                            double ownerGold, double buyerGold, long publicGold, long publicInflow, long publicOutflow,
                            Set<?> nativeEntities) {
        static Snapshot capture(Fixture f) {
            return new Snapshot(new HashSet<>(TransportService.state(f.city.level.getServer()).vehicles()),
                    f.owner.player.getOffhandItem().copy(), f.buyer.player.getOffhandItem().copy(),
                    f.owner.state().golds, f.buyer.state().golds, f.city.state.publicBalance(0),
                    f.city.state.externalInflow(), f.city.state.externalOutflow(),
                    new HashSet<>(WrapperWorld.getWrapperFor(f.city.level).allEntities));
        }
        void assertUnchanged(GameTestHelper h, Fixture f, String operation) {
            h.assertTrue(registrations.equals(new HashSet<>(TransportService.state(f.city.level.getServer()).vehicles()))
                            && ItemStack.matches(ownerHand, f.owner.player.getOffhandItem())
                            && ItemStack.matches(buyerHand, f.buyer.player.getOffhandItem())
                            && ownerGold == f.owner.state().golds && buyerGold == f.buyer.state().golds
                            && publicGold == f.city.state.publicBalance(0)
                            && publicInflow == f.city.state.externalInflow() && publicOutflow == f.city.state.externalOutflow()
                            && nativeEntities.equals(new HashSet<>(WrapperWorld.getWrapperFor(f.city.level).allEntities)),
                    operation + " preserves exact held items, registrations, all funded accounts and native world membership");
        }
    }

    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture city;
        final TestHunters owner, buyer;
        final InfrastructurePlan.Facility dealer, parking, terminal;
        final AABB parkingBox;
        final List<ChunkPos> forced = new ArrayList<>();
        boolean closed;
        BuilderEntityExisting parkingBody;
        Trial pendingParking;
        int parkingTicks;
        Fixture(GameTestHelper helper) throws Exception {
            city = new NativeSocietyCityLifeGameTests.Fixture(helper, true,
                    FacilityKind.DEALERSHIP, FacilityKind.PARKING, FacilityKind.BUS_TERMINAL);
            // The phone uses real modern-world admission below. Its native
            // asynchronous chunk workers must keep the same initialized
            // failure boundary as an actual modern-world activation.
            ModernGenerationQuarantine.initialize(city.level);
            city.state.density(0);
            owner = TestHunters.unawakened(helper); buyer = TestHunters.unawakened(helper);
            city.registerPlayer(owner.player); city.registerPlayer(buyer.player);
            owner.state().golds = 100_000; buyer.state().golds = 100_000;
            var plan = InfrastructureServer.planFor(city.level).orElseThrow();
            dealer = plan.facilities().stream().filter(f -> f.kind() == FacilityKind.DEALERSHIP).findFirst().orElseThrow();
            parking = plan.facilities().stream().filter(f -> f.kind() == FacilityKind.PARKING).findFirst().orElseThrow();
            terminal = plan.facilities().stream().filter(f -> f.kind() == FacilityKind.BUS_TERMINAL).findFirst().orElseThrow();
            BlockPos exit = parking.entrance().relative(parking.facing(), 5); parkingBox = new AABB(exit).inflate(20);
            for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
                var at = exit.offset(x, 0, z); city.level.setBlock(at.below(), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                for (int y = 0; y < 5; y++) city.level.setBlock(at.above(y), Blocks.AIR.defaultBlockState(), 3);
            }
            for (int x = Math.floorDiv(exit.getX() - 16, 16); x <= Math.floorDiv(exit.getX() + 16, 16); x++)
                for (int z = Math.floorDiv(exit.getZ() - 16, 16); z <= Math.floorDiv(exit.getZ() + 16, 16); z++) {
                    var chunk = new ChunkPos(x, z);
                    if (!city.level.getForcedChunks().contains(chunk.toLong())) {
                        city.level.setChunkForced(x, z, true); forced.add(chunk);
                    }
                }
            // These disconnected test players have no client view-distance
            // tickets. Keep both real interaction points loaded during their
            // synchronous dealership/garage/public-terminal transactions.
            for (var facility : List.of(dealer, parking, terminal))
                for (var position : List.of(facility.entrance(), facility.terminal())) {
                    var chunk = new ChunkPos(position);
                    if (!city.level.getForcedChunks().contains(chunk.toLong())) {
                        city.level.setChunkForced(chunk.x, chunk.z, true); forced.add(chunk);
                    }
                }
            atDealer(owner.player); atDealer(buyer.player);
            city.level.addNewPlayer(owner.player); city.level.addNewPlayer(buyer.player);
        }
        void awaitParking(GameTestHelper h, ServerPlayer actor, UUID registration,
                          BuilderEntityExisting body, Trial continuation) {
            h.assertTrue(pendingParking == null && body != null && !body.isRemoved(),
                    "A parking wait holds exactly one real published original");
            h.assertFalse(BACKEND.grounded(body), "A freshly published native body has not yet established real wheel contact");
            var before = Snapshot.capture(this);
            h.assertFalse(RoadTrafficServer.store(actor, registration).ok(),
                    "The native garage refuses an original before its actual wheels settle");
            before.assertUnchanged(h, this, "Early native storage");
            parkingBody = body; pendingParking = continuation; parkingTicks = 0;
        }
        void advanceParking(GameTestHelper h) throws Exception {
            if (pendingParking == null) return;
            h.assertTrue(parkingBody != null && !parkingBody.isRemoved() && BACKEND.ready(parkingBody),
                    "The original remains live while its native physics establishes a parked state");
            boolean parked = BACKEND.grounded(parkingBody) && Math.abs(BACKEND.speed(parkingBody)) <= .02
                    && parkingBody.getDeltaMovement().horizontalDistanceSqr() <= .0004;
            if (!parked) {
                h.assertTrue(++parkingTicks < 240, "Native wheels must settle before real garage storage: "
                        + parkingBody.position() + ", grounded=" + BACKEND.grounded(parkingBody)
                        + ", speed=" + BACKEND.speed(parkingBody));
                return;
            }
            var continuation = pendingParking;
            pendingParking = null; parkingBody = null;
            continuation.exercise(h, this);
        }
        Vec3 exit() { return Vec3.atBottomCenterOf(parking.entrance().relative(parking.facing(), 5)); }
        void atDealer(ServerPlayer player) { player.setPos(Vec3.atBottomCenterOf(dealer.entrance())); }
        void atGarage(ServerPlayer player) { player.setPos(Vec3.atBottomCenterOf(parking.entrance())); }
        void atTerminal(ServerPlayer player) { player.setPos(Vec3.atBottomCenterOf(terminal.entrance())); }
        boolean ready() {
            return forced.stream().allMatch(c -> city.level.areEntitiesLoaded(c.toLong())
                    && city.level.isPositionEntityTicking(new BlockPos(c.getMiddleBlockX(), 81, c.getMiddleBlockZ())));
        }
        @Override public void close() {
            if (closed) return; closed = true;
            var state = TransportService.state(city.level.getServer());
            if (state != null) for (var registration : state.vehicles()) {
                var body = city.level.getEntity(registration.entityId());
                if (RoadVehicleBackends.INSTANCE.supports(body)) RoadVehicleBackends.INSTANCE.discard(body);
            }
            owner.close(); buyer.close(); city.close();
            for (var chunk : forced) city.level.setChunkForced(chunk.x, chunk.z, false);
        }
    }
}
