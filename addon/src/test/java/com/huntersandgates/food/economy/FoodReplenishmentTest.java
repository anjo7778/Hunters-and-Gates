package com.huntersandgates.food.economy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.huntersandgates.food.economy.FoodEconomy.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual domain production, stock custody and replenishment; no native-world qualification. */
class FoodReplenishmentTest {
    private static final Position ORIGIN = new Position("minecraft:overworld", 0, 64, 0);
    private static final String BREAD = "minecraft:bread";
    private static final String WHEAT = "minecraft:wheat";
    private static UUID identity(int number) { return new UUID(2, number); }
    private static int stock(FoodEconomy economy, String business, String item) {
        return economy.business(business).stock().getOrDefault(item, 0);
    }
    private static void business(FoodEconomy economy, String id, BusinessKind kind, int x, int capacity) {
        assertTrue(economy.addBusiness(id, kind, id, new Position(ORIGIN.dimension(), x, 64, 0),
                100_000, capacity, 0));
    }
    private static void worker(FoodEconomy economy, String business, WorkerRole role, int number) {
        assertTrue(economy.addCitizen(identity(number), "Worker " + number, CitizenKind.CIVILIAN, ORIGIN, 100));
        assertTrue(economy.assignWorker(identity(number), business, role, 0, 0));
    }
    private static WorkGate controlled(AtomicBoolean chefs, AtomicBoolean arrivals) {
        return new WorkGate() {
            public boolean workAllowed(BusinessView business) { return true; }
            public boolean requiresPhysicalDelivery(ShipmentView shipment) { return true; }
            public boolean deliveryArrived(ShipmentView shipment) { return arrivals.get(); }
            public boolean customerPresent(UUID customer, String business) { return true; }
            public boolean canWork(WorkerView worker) { return worker.role() != WorkerRole.CHEF || chefs.get(); }
        };
    }

    @Test void inboundIngredientsKeepTheirSpaceWhenLaterProductionWouldExpandStock() {
        FoodEconomy economy = new FoodEconomy();
        business(economy, "farm", BusinessKind.FARM, 0, 128);
        business(economy, "bakery", BusinessKind.BAKERY, 10, 11);
        worker(economy, "farm", WorkerRole.DRIVER, 1);
        worker(economy, "bakery", WorkerRole.CHEF, 2);
        assertTrue(economy.importStock("farm", WHEAT, 8));
        assertTrue(economy.importStock("bakery", WHEAT, 2));
        assertTrue(economy.importStock("bakery", "minecraft:cocoa_beans", 1));
        AtomicBoolean chefs = new AtomicBoolean(false), arrivals = new AtomicBoolean(false);
        WorkGate gate = controlled(chefs, arrivals);
        long money = economy.totalMoney();
        economy.tick(0, 128, gate);
        assertEquals(1, economy.shipments().size());
        assertEquals(8, economy.shipments().getFirst().quantity());
        assertEquals(WHEAT, economy.shipments().getFirst().commodity());
        chefs.set(true);
        economy.tick(100, 128, gate);
        // Two wheat plus cocoa could produce eight cookies, but its net five
        // extra slots were already promised to the original incoming wheat.
        assertEquals(0, economy.business("bakery").activeJobs());
        assertEquals(2, stock(economy, "bakery", WHEAT));
        assertEquals(1, stock(economy, "bakery", "minecraft:cocoa_beans"));
        economy = FoodEconomy.fromJson(economy.toJson());
        economy.tick(200, 128, gate);
        assertEquals(0, economy.business("bakery").activeJobs());
        assertEquals(ShipmentStatus.WAITING_FOR_ARRIVAL, economy.shipments().getFirst().status());
        arrivals.set(true);
        economy.tick(201, 128, gate);
        assertTrue(economy.shipments().isEmpty());
        assertEquals(1, economy.completedDeliveries());
        assertEquals(10, stock(economy, "bakery", WHEAT));
        assertEquals(1, stock(economy, "bakery", "minecraft:cocoa_beans"));
        // A real bread job reduces occupied space, so ordinary production can
        // resume after arrival without dropping cargo or making extra capacity.
        economy.tick(300, 128, gate);
        assertEquals(1, economy.business("bakery").activeJobs());
        economy.tick(900, 128, gate);
        assertTrue(economy.productions() > 0);
        assertEquals(money, economy.totalMoney());
        economy.validate();
    }

    @ParameterizedTest
    @EnumSource(value = BusinessKind.class, names = {"WAREHOUSE", "AGRICULTURAL_CENTER"})
    void equallyDepletedDistributorsDoNotExchangeTheSameGoodsAfterReload(BusinessKind secondKind) {
        FoodEconomy economy = new FoodEconomy();
        business(economy, "first", BusinessKind.WAREHOUSE, 0, 128);
        business(economy, "second", secondKind, 10, 128);
        worker(economy, "first", WorkerRole.DRIVER, 1);
        worker(economy, "second", WorkerRole.DRIVER, 2);
        assertTrue(economy.importStock("first", BREAD, 8));
        assertTrue(economy.importStock("second", BREAD, 8));
        long money = economy.totalMoney();
        for (long tick = 0; tick <= 800; tick += 100) {
            economy.tick(tick, 128, UNLOADED);
            assertTrue(economy.shipments().isEmpty(), "Scarcity must not create reciprocal speculative orders");
            if (tick == 300) economy = FoodEconomy.fromJson(economy.toJson());
        }
        assertEquals(8, stock(economy, "first", BREAD));
        assertEquals(8, stock(economy, "second", BREAD));
        assertEquals(0, economy.completedDeliveries());
        assertEquals(money, economy.totalMoney());

        // New, explicitly supplied stock above the donor's own 16-unit target
        // may serve its peer. The normal target itself remains in place.
        assertTrue(economy.importStock("first", BREAD, 16));
        economy.tick(900, 128, UNLOADED);
        assertEquals(1, economy.shipments().size());
        assertEquals("first", economy.shipments().getFirst().fromBusiness());
        assertEquals(8, economy.shipments().getFirst().quantity());
        economy = FoodEconomy.fromJson(economy.toJson());
        for (long tick = 1000; tick <= 1600; tick += 100) economy.tick(tick, 128, UNLOADED);
        assertTrue(economy.shipments().isEmpty());
        assertEquals(1, economy.completedDeliveries());
        assertEquals(16, stock(economy, "first", BREAD));
        assertEquals(16, stock(economy, "second", BREAD));
        assertEquals(32, economy.totalCommodity(BREAD));
        assertEquals(money, economy.totalMoney());
        economy.validate();
    }

    @Test void warehouseNormalStockStillFlowsForwardToAnEmptyRetailer() {
        FoodEconomy economy = new FoodEconomy();
        business(economy, "warehouse", BusinessKind.WAREHOUSE, 0, 128);
        business(economy, "shop", BusinessKind.SUPERMARKET, 10, 128);
        worker(economy, "warehouse", WorkerRole.DRIVER, 1);
        assertTrue(economy.importStock("warehouse", BREAD, 8));
        long money = economy.totalMoney();
        economy.tick(0, 128, UNLOADED);
        assertEquals(1, economy.shipments().size());
        assertEquals(8, economy.shipments().getFirst().quantity());
        economy.tick(100, 128, UNLOADED);
        economy.tick(200, 128, UNLOADED);
        assertEquals(8, stock(economy, "shop", BREAD));
        assertTrue(economy.shipments().isEmpty());
        assertEquals(money, economy.totalMoney());
    }

    @Test void upstreamPurchasesUseRetailSurplusWithoutBuyingBackItsNormalMenuStock() {
        FoodEconomy economy = new FoodEconomy();
        business(economy, "shop", BusinessKind.SUPERMARKET, 0, 128);
        business(economy, "warehouse", BusinessKind.WAREHOUSE, 10, 128);
        worker(economy, "shop", WorkerRole.DRIVER, 1);
        assertTrue(economy.importStock("shop", BREAD, 10));
        economy.tick(0, 128, UNLOADED);
        assertTrue(economy.shipments().isEmpty());
        assertTrue(economy.importStock("shop", BREAD, 10));
        long money = economy.totalMoney();
        economy.tick(100, 128, UNLOADED);
        assertEquals(1, economy.shipments().size());
        assertEquals(4, economy.shipments().getFirst().quantity());
        assertEquals(16, stock(economy, "shop", BREAD));
        economy = FoodEconomy.fromJson(economy.toJson());
        for (long tick = 200; tick <= 900; tick += 100) economy.tick(tick, 128, UNLOADED);
        assertEquals(4, stock(economy, "warehouse", BREAD));
        assertEquals(16, stock(economy, "shop", BREAD));
        assertEquals(1, economy.completedDeliveries());
        assertTrue(economy.shipments().isEmpty());
        assertEquals(money, economy.totalMoney());
        economy.validate();
    }

    @Test void anActualRecipeReturnContainerCanSupplyItsNextProducer() {
        FoodEconomy economy = new FoodEconomy();
        business(economy, "kitchen", BusinessKind.FOOD_FACTORY, 0, 128);
        business(economy, "fishery", BusinessKind.FISHERY, 10, 128);
        worker(economy, "kitchen", WorkerRole.CHEF, 1);
        worker(economy, "kitchen", WorkerRole.DRIVER, 2);
        assertTrue(economy.importStock("kitchen", "minecraft:water_bucket", 1));
        assertTrue(economy.importStock("kitchen", "minecraft:glass_bottle", 3));
        long money = economy.totalMoney();
        for (long tick = 0; tick <= 600; tick += 100) economy.tick(tick, 128, UNLOADED);
        assertEquals(1, economy.productions());
        assertEquals(1, economy.completedDeliveries());
        assertEquals(3, stock(economy, "kitchen", "minecraft:potion"));
        assertEquals(1, stock(economy, "fishery", "minecraft:bucket"));
        assertEquals(0, economy.totalCommodity("minecraft:water_bucket"));
        assertEquals(0, economy.totalCommodity("minecraft:glass_bottle"));
        assertEquals(1, economy.totalCommodity("minecraft:bucket"));
        assertTrue(economy.shipments().isEmpty());
        assertEquals(money, economy.totalMoney());
        economy.validate();
    }

    @Test void realHarvestAndBakingReplenishAConsumerAcrossReloadWithoutNewFoundingStock() {
        FoodEconomy economy = new FoodEconomy();
        economy.setMealInterval(240_000);
        business(economy, "farm", BusinessKind.FARM, 0, 256);
        business(economy, "bakery", BusinessKind.BAKERY, 10, 256);
        business(economy, "warehouse", BusinessKind.WAREHOUSE, 20, 256);
        business(economy, "shop", BusinessKind.SUPERMARKET, 21, 256);
        worker(economy, "farm", WorkerRole.FARMER, 1);
        worker(economy, "farm", WorkerRole.DRIVER, 2);
        worker(economy, "bakery", WorkerRole.CHEF, 3);
        worker(economy, "bakery", WorkerRole.DRIVER, 4);
        worker(economy, "warehouse", WorkerRole.DRIVER, 5);
        worker(economy, "shop", WorkerRole.CLERK, 6);
        UUID customer = identity(7);
        assertTrue(economy.addCitizen(customer, "Customer", CitizenKind.PLAYER, ORIGIN, 100_000));
        assertTrue(economy.importStock("farm", "minecraft:wheat_seeds", 8));
        assertEquals(0, economy.totalCommodity(WHEAT));
        assertEquals(0, economy.totalCommodity(BREAD));
        long money = economy.totalMoney();
        Set<String> warehousePickups = new HashSet<>(), warehouseDeliveries = new HashSet<>();
        int purchased = 0, beforeReload = 0;
        for (long tick = 0; tick <= 48_000; tick += 100) {
            economy.tick(tick, 128, UNLOADED);
            for (var shipment : economy.shipments()) {
                if (shipment.commodity().equals(BREAD) && shipment.toBusiness().equals("warehouse"))
                    warehousePickups.add(shipment.id());
                if (shipment.commodity().equals(BREAD) && shipment.fromBusiness().equals("warehouse")
                        && shipment.toBusiness().equals("shop")) warehouseDeliveries.add(shipment.id());
            }
            if (stock(economy, "shop", BREAD) > 0) {
                assertTrue(economy.purchase(economy.nextTransactionId(customer), customer, "shop", BREAD, 1, false).success());
                purchased++;
            }
            assertEquals(money, economy.totalMoney());
            if (tick == 24_000) {
                beforeReload = purchased;
                assertTrue(beforeReload > 0, "Harvested wheat must reach a real paid bread purchase");
                economy = FoodEconomy.fromJson(economy.toJson());
            }
        }
        assertTrue(purchased > beforeReload, "Production and paid replenishment must continue after reload");
        assertEquals(purchased, economy.citizen(customer).pantry().getOrDefault(BREAD, 0));
        assertTrue(warehousePickups.size() >= 2, "Warehouse must receive multiple genuinely produced batches");
        assertTrue(warehouseDeliveries.size() >= 2, "Original warehouse stock must repeatedly reach retail");
        assertTrue(economy.productions() > purchased);
        economy.validate();
    }
}
