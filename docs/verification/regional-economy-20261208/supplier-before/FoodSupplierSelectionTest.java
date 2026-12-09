package com.huntersandgates.food.economy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static com.huntersandgates.food.economy.FoodEconomy.*;
import static org.junit.jupiter.api.Assertions.*;

/** Domain admission controls; these gates do not prove a native route or journey. */
class FoodSupplierSelectionTest {
    private static final String BREAD = "minecraft:bread";
    private static final String TARGET = "target";
    private static final Position TARGET_POSITION = position(0);

    private record Supplier(String id, int x, int worker) {}

    private static final class Gate implements WorkGate {
        final Set<String> blockedPremises = new HashSet<>();
        final Set<UUID> absentWorkers = new HashSet<>();
        boolean pickup;
        boolean arrived;

        @Override public boolean workAllowed(BusinessView business) {
            return !blockedPremises.contains(business.id());
        }
        @Override public boolean canWork(WorkerView worker) {
            return !absentWorkers.contains(worker.id());
        }
        @Override public boolean requiresPhysicalDelivery(ShipmentView shipment) { return true; }
        @Override public boolean pickupAllowed(ShipmentView shipment) { return pickup; }
        @Override public boolean deliveryArrived(ShipmentView shipment) { return arrived; }
        @Override public boolean customerPresent(UUID citizen, String business) { return false; }
    }

    private static Position position(int x) {
        return new Position("minecraft:overworld", x, 64, 0);
    }

    private static UUID workerId(int id) { return new UUID(0, id); }

    private static FoodEconomy suppliers(Supplier... suppliers) {
        FoodEconomy economy = new FoodEconomy();
        for (Supplier supplier : suppliers) {
            assertTrue(economy.addBusiness(supplier.id(), BusinessKind.BAKERY, supplier.id(),
                    position(supplier.x()), 1000, 128, 0));
            assertTrue(economy.addCitizen(workerId(supplier.worker()), "Driver " + supplier.worker(),
                    CitizenKind.CIVILIAN, position(supplier.x()), 0));
            assertTrue(economy.assignWorker(workerId(supplier.worker()), supplier.id(), WorkerRole.DRIVER, 0, 0));
            // Both sources already exceed their own menu target and retain the original four-unit reserve.
            assertTrue(economy.importStock(supplier.id(), BREAD, 20));
        }
        assertTrue(economy.addBusiness(TARGET, BusinessKind.SUPERMARKET, "Receiver",
                TARGET_POSITION, 1000, 32, 0));
        economy.setBusinessOpen(TARGET, false);
        economy.tick(0, 128, new Gate());
        assertTrue(economy.shipments().isEmpty());
        assertTrue(economy.businesses().stream().filter(b -> !b.id().equals(TARGET))
                .flatMap(b -> b.workers().stream()).allMatch(WorkerView::onDuty));
        economy.setBusinessOpen(TARGET, true);
        return economy;
    }

    private static ShipmentView onlyShipment(FoodEconomy economy) {
        assertEquals(1, economy.shipments().size());
        ShipmentView shipment = economy.shipments().getFirst();
        assertEquals(TARGET, shipment.toBusiness());
        assertEquals(BREAD, shipment.commodity());
        assertEquals(16, shipment.quantity());
        assertEquals(64, shipment.escrow());
        assertEquals(ShipmentStatus.WAITING_FOR_PICKUP, shipment.status());
        return shipment;
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void nearestSupplierWinsRegardlessOfRegistrationOrder(boolean reverse) {
        Supplier farther = new Supplier("a-farther", 30, 1);
        Supplier nearer = new Supplier("z-nearer", 10, 2);
        FoodEconomy economy = reverse ? suppliers(nearer, farther) : suppliers(farther, nearer);
        long money = economy.totalMoney();
        economy.tick(1, 128, new Gate());
        assertEquals("z-nearer", onlyShipment(economy).fromBusiness());
        assertEquals(4, economy.business("z-nearer").stock().get(BREAD));
        assertEquals(20, economy.business("a-farther").stock().get(BREAD));
        assertEquals(40, economy.totalCommodity(BREAD));
        assertEquals(money, economy.totalMoney());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void equalDistanceUsesSupplierIdentityAcrossRegistrationOrderAndReload(boolean reverse) {
        Supplier firstId = new Supplier("a-supplier", -10, 1);
        Supplier lastId = new Supplier("z-supplier", 10, 2);
        FoodEconomy economy = reverse ? suppliers(firstId, lastId) : suppliers(lastId, firstId);
        economy = FoodEconomy.fromJson(economy.toJson());
        economy.tick(1, 128, new Gate());
        assertEquals("a-supplier", onlyShipment(economy).fromBusiness());
        assertEquals(40, economy.totalCommodity(BREAD));
    }

    @Test
    void blockedNearerPremisesFallsBackWithoutReservingItsStock() {
        FoodEconomy economy = suppliers(new Supplier("nearer", 10, 1), new Supplier("farther", 30, 2));
        Gate gate = new Gate();
        gate.blockedPremises.add("nearer");
        long money = economy.totalMoney();
        economy.tick(1, 128, gate);
        assertEquals("farther", onlyShipment(economy).fromBusiness());
        assertEquals(20, economy.business("nearer").stock().get(BREAD));
        assertEquals(4, economy.business("farther").stock().get(BREAD));
        assertEquals(money, economy.totalMoney());
    }

    @Test
    void physicallyUnavailableNearerDriverFallsBackToOriginalEligibleDriver() {
        FoodEconomy economy = suppliers(new Supplier("nearer", 10, 1), new Supplier("farther", 30, 2));
        Gate gate = new Gate();
        gate.absentWorkers.add(workerId(1));
        economy.tick(1, 128, gate);
        ShipmentView shipment = onlyShipment(economy);
        assertEquals("farther", shipment.fromBusiness());
        assertEquals(workerId(2), shipment.courier());
        assertEquals(20, economy.business("nearer").stock().get(BREAD));
        assertNotEquals(Activity.DELIVERING, economy.citizen(workerId(1)).activity());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void noOperationalSupplierLeavesStockBuyerCashAndSequenceUnchanged(boolean blockPremises) {
        FoodEconomy economy = suppliers(new Supplier("nearer", 10, 1), new Supplier("farther", 30, 2));
        Gate gate = new Gate();
        if (blockPremises) gate.blockedPremises.addAll(List.of("nearer", "farther"));
        else gate.absentWorkers.addAll(List.of(workerId(1), workerId(2)));
        long money = economy.totalMoney();
        long buyerCash = economy.business(TARGET).balance();
        long sequence = economy.toJson().get("shipmentSequence").getAsLong();
        economy.tick(1, 128, gate);
        assertTrue(economy.shipments().isEmpty());
        assertEquals(20, economy.business("nearer").stock().get(BREAD));
        assertEquals(20, economy.business("farther").stock().get(BREAD));
        assertTrue(economy.business(TARGET).stock().isEmpty());
        assertEquals(buyerCash, economy.business(TARGET).balance());
        assertEquals(sequence, economy.toJson().get("shipmentSequence").getAsLong());
        assertEquals(money, economy.totalMoney());
        assertEquals(economy.toJson(), FoodEconomy.fromJson(economy.toJson()).toJson());
    }

    @Test
    void newSupplierOutageDoesNotCancelOrReselectAlreadyOwnedCargo() {
        FoodEconomy economy = suppliers(new Supplier("nearer", 10, 1), new Supplier("farther", 30, 2));
        Gate gate = new Gate();
        long money = economy.totalMoney();
        economy.tick(1, 128, gate);
        ShipmentView booked = onlyShipment(economy);
        assertEquals("nearer", booked.fromBusiness());
        long sourceCash = economy.business("nearer").balance();
        gate.blockedPremises.add("nearer");
        gate.absentWorkers.add(workerId(1));
        economy.tick(2, 128, gate);
        assertEquals(booked, onlyShipment(economy));
        economy = FoodEconomy.fromJson(economy.toJson());
        assertEquals(booked, onlyShipment(economy));
        assertEquals(40, economy.totalCommodity(BREAD));
        assertEquals(money, economy.totalMoney());

        // Existing pickup and actual-arrival gates continue to own this shipment.
        gate.pickup = true;
        economy.tick(3, 128, gate);
        long due = economy.shipments().getFirst().dueAt();
        economy.tick(due, 128, gate);
        assertEquals(ShipmentStatus.WAITING_FOR_ARRIVAL, economy.shipments().getFirst().status());
        assertEquals(0, economy.completedDeliveries());
        assertEquals(sourceCash, economy.business("nearer").balance());
        gate.arrived = true;
        economy.tick(due + 1, 128, gate);
        assertTrue(economy.shipments().isEmpty());
        assertEquals(1, economy.completedDeliveries());
        assertEquals(16, economy.business(TARGET).stock().get(BREAD));
        assertEquals(sourceCash + booked.escrow(), economy.business("nearer").balance());
        assertEquals(40, economy.totalCommodity(BREAD));
        assertEquals(money, economy.totalMoney());
        economy.tick(due + 2, 128, gate);
        assertEquals(1, economy.completedDeliveries());
        assertEquals(sourceCash + booked.escrow(), economy.business("nearer").balance());
        economy.validate();
    }
}
