package com.huntersandgates.food.economy;

import com.google.gson.JsonObject;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.food.economy.FoodEconomy.*;

class FoodEconomyTest {
    private static final Position POS=new Position("minecraft:overworld",0,64,0);
    private static UUID id(int n){return new UUID(0,n);}
    private static String mc(String key){return "minecraft:"+key;}
    private static void staff(FoodEconomy e,String business,WorkerRole role,int identity){
        assertTrue(e.addCitizen(id(identity),"Worker "+identity,CitizenKind.CIVILIAN,POS,30));
        assertTrue(e.assignWorker(id(identity),business,role,0,0));
    }
    private static FoodEconomy shop(){
        FoodEconomy e=new FoodEconomy();
        e.addBusiness("shop",BusinessKind.SUPERMARKET,"Market",POS,1000,128,0);
        staff(e,"shop",WorkerRole.CLERK,1);
        e.addCitizen(id(2),"Player",CitizenKind.PLAYER,POS,100);
        e.importStock("shop",mc("bread"),10);e.tick(0,128,UNLOADED);return e;
    }
    private static WorkGate gate(boolean work,boolean physical,boolean arrived,boolean customer){
        return new WorkGate(){
            public boolean workAllowed(BusinessView b){return work;}
            public boolean requiresPhysicalDelivery(ShipmentView s){return physical;}
            public boolean deliveryArrived(ShipmentView s){return arrived;}
            public boolean customerPresent(UUID who,String b){return customer;}
        };
    }
    private static void simulate(FoodEconomy e,long end){for(long t=e.now();t<=end;t+=100)e.tick(t,128,UNLOADED);}

    @Test void commissioningIsFiniteIdempotentAndContainsEveryRequestedBusiness(){
        FoodEconomy e=new FoodEconomy();assertTrue(e.bootstrap("test",POS));
        JsonObject first=e.toJson();assertFalse(e.bootstrap("test",POS));assertEquals(first,e.toJson());
        assertEquals(BusinessKind.values().length,e.businesses().size());
        for(BusinessKind k:BusinessKind.values())assertNotNull(e.business(businessId("test",k)));
        assertTrue(e.citizens().size()>80);assertTrue(e.businesses().stream().allMatch(b->!b.workers().isEmpty()));
        assertTrue(e.businesses().stream().filter(b->b.kind().restaurant()).allMatch(b->b.tables()>0&&!b.menu().isEmpty()));
        e.validate();
    }
    @Test void groceryPurchaseTransfersExactlyOneStockOwnerAndConservesMoney(){
        FoodEconomy e=shop();long money=e.totalMoney(),bread=e.totalCommodity(mc("bread"));
        var receipt=e.purchase(e.nextTransactionId(id(2)),id(2),"shop",mc("bread"),2,false);
        assertTrue(receipt.success());assertEquals(12,receipt.cost());assertEquals(88,e.balance(id(2)));
        assertEquals(8,e.business("shop").stock().get(mc("bread")));assertEquals(2,e.citizen(id(2)).pantry().get(mc("bread")));
        assertEquals(money,e.totalMoney());assertEquals(bread,e.totalCommodity(mc("bread")));
    }
    @Test void unavailableExternalCreditsLeavePurchaseStockCashAndSequenceUnchanged(){
        FoodEconomy e=shop();var before=e.toJson();String tx=e.nextTransactionId(id(2));
        AtomicInteger attempts=new AtomicInteger();
        var rejected=e.purchase(tx,id(2),"shop",mc("bread"),1,false,UNLOADED,amount->{
            assertEquals(6,amount);attempts.incrementAndGet();return false;
        });
        assertFalse(rejected.success());assertEquals(1,attempts.get());assertEquals(before,e.toJson());
        assertTrue(e.purchase(tx,id(2),"shop",mc("bread"),1,false,UNLOADED,amount->true).success());
    }
    @Test void stockAndPhysicalChecksRunBeforeTouchingExternalCredits(){
        FoodEconomy e=shop();AtomicInteger debits=new AtomicInteger();
        var debit=(java.util.function.LongPredicate)amount->{debits.incrementAndGet();return true;};
        assertFalse(e.purchase(e.nextTransactionId(id(2)),id(2),"shop",mc("bread"),1,false,
                gate(false,true,false,true),debit).success());
        assertFalse(e.purchase(e.nextTransactionId(id(2)),id(2),"shop",mc("bread"),11,false,UNLOADED,debit).success());
        assertEquals(0,debits.get());
    }
    @Test void unavailableExternalCreditsPreserveSaleIngredientsAndBuyerCash(){
        FoodEconomy e=shop();assertTrue(e.importPantry(id(2),mc("bread"),1));
        var before=e.toJson();String tx=e.nextTransactionId(id(2));AtomicInteger credits=new AtomicInteger();
        assertFalse(e.sell(tx,id(2),"shop",mc("bread"),1,amount->{credits.incrementAndGet();return false;}).success());
        assertEquals(1,credits.get());assertEquals(before,e.toJson());
        assertTrue(e.sell(tx,id(2),"shop",mc("bread"),1,amount->true).success());
        assertFalse(e.sell(tx,id(2),"shop",mc("bread"),1,amount->{fail("Replay cannot pay twice");return true;}).success());
    }
    @Test void transactionReplayAndSkippedSequenceCannotDuplicatePurchaseAcrossReload(){
        FoodEconomy e=shop();String tx=e.nextTransactionId(id(2));assertTrue(e.purchase(tx,id(2),"shop",mc("bread"),1,false).success());
        e=FoodEconomy.fromJson(e.toJson());JsonObject settled=e.toJson();
        var replay=e.purchase(tx,id(2),"shop",mc("bread"),1,false);assertFalse(replay.success());assertTrue(replay.replayed());
        assertFalse(e.purchase(id(2)+":999",id(2),"shop",mc("bread"),1,false).success());assertEquals(settled,e.toJson());
        assertTrue(e.purchase(e.nextTransactionId(id(2)),id(2),"shop",mc("bread"),1,false).success());
    }
    @Test void oldPurchaseRemainsRejectedAfterLaterTransactionsAndSave(){
        FoodEconomy e=shop();String old=e.nextTransactionId(id(2));
        for(int i=0;i<5;i++)assertTrue(e.purchase(e.nextTransactionId(id(2)),id(2),"shop",mc("bread"),1,false).success());
        e=FoodEconomy.fromJson(e.toJson());assertTrue(e.purchase(old,id(2),"shop",mc("bread"),1,false).replayed());
        assertEquals(5,e.citizen(id(2)).pantry().get(mc("bread")));
    }
    @Test void failedPurchasesDoNotDebitReserveOrAdvanceSequence(){
        FoodEconomy e=shop();e.setBalance(id(2),1);JsonObject before=e.toJson();String tx=e.nextTransactionId(id(2));
        assertFalse(e.purchase(tx,id(2),"shop",mc("bread"),1,false).success());
        assertFalse(e.purchase(tx,id(2),"shop",mc("bread"),-1,false).success());
        assertFalse(e.purchase(tx,id(2),"shop","minecraft:diamond",1,false).success());assertEquals(before,e.toJson());
        e.setBalance(id(2),20);assertTrue(e.purchase(tx,id(2),"shop",mc("bread"),1,false).success());
    }
    @Test void physicallyAbsentCustomersCannotBuyAndAbsentStaffCannotServe(){
        FoodEconomy e=shop();String tx=e.nextTransactionId(id(2));JsonObject before=e.toJson();
        assertFalse(e.purchase(tx,id(2),"shop",mc("bread"),1,false,gate(true,true,false,false)).success());
        assertFalse(e.purchase(tx,id(2),"shop",mc("bread"),1,false,gate(false,true,false,true)).success());assertEquals(before,e.toJson());
        e.setCitizenAvailability(id(1),false);assertFalse(e.purchase(tx,id(2),"shop",mc("bread"),1,false).success());
    }
    @Test void closedShopDoesNotSell(){FoodEconomy e=shop();e.setBusinessOpen("shop",false);assertFalse(e.purchase(e.nextTransactionId(id(2)),id(2),"shop",mc("bread"),1,false).success());}
    @Test void playerAccountsNeverAutomaticallyShopEatOrEarnEmployeeWages(){
        FoodEconomy e=shop();assertFalse(e.assignWorker(id(2),"shop",WorkerRole.CLERK,0,0));
        e.importPantry(id(2),mc("bread"),2);e.setCitizenAvailability(id(2),true);simulate(e,24000);
        assertEquals(100,e.balance(id(2)));assertEquals(2,e.citizen(id(2)).pantry().get(mc("bread")));
        assertEquals(0,e.citizen(id(2)).mealsEaten());assertEquals(20,e.citizen(id(2)).hunger());
    }
    @Test void stockExportsAndPantryDrainsRejectUnderflow(){
        FoodEconomy e=shop();assertFalse(e.exportStock("shop",mc("bread"),11));
        assertTrue(e.exportStock("shop",mc("bread"),10));assertFalse(e.exportStock("shop",mc("bread"),1));
        assertFalse(e.takeFromPantry(id(2),mc("bread"),1));assertThrows(IllegalArgumentException.class,()->e.importStock("shop",mc("bread"),-2));
        assertTrue(e.importPantry(id(2),mc("bread"),2));assertTrue(e.takeFromPantry(id(2),mc("bread"),2));assertFalse(e.takeFromPantry(id(2),mc("bread"),1));
    }
    private FoodEconomy shipping(){
        FoodEconomy e=new FoodEconomy();
        e.addBusiness("source",BusinessKind.WAREHOUSE,"Warehouse",POS,100,128,0);
        e.addBusiness("target",BusinessKind.SUPERMARKET,"Shop",new Position(POS.dimension(),10,64,0),1000,128,0);
        staff(e,"source",WorkerRole.DRIVER,1);staff(e,"target",WorkerRole.CLERK,2);
        e.importStock("source",mc("bread"),10);return e;
    }
    @Test void citySupplyReservesOriginalWarehouseStockAndWaitsForDurableReceipt(){
        FoodEconomy e=new FoodEconomy();
        e.addBusiness("warehouse",BusinessKind.WAREHOUSE,"Warehouse",POS,100,128,0);
        staff(e,"warehouse",WorkerRole.DRIVER,1);
        e.importStock("warehouse",mc("bread"),10);
        e.tick(0,128,UNLOADED);
        String destination="f/0/0/shop/0";var position=new Position(POS.dimension(),10,64,0);
        long money=e.totalMoney(),price=5L*e.food(mc("bread")).wholesalePrice();
        var before=e.toJson();
        assertNull(e.requestCitySupply("warehouse",destination,position,mc("bread"),5,price-1));
        assertNull(e.requestCitySupply("warehouse",destination,position,mc("bread"),9,price));
        assertEquals(before,e.toJson());
        var expected=new CitySupplyManifest(1,"warehouse",destination,mc("bread"),5,price,position);
        assertEquals(CitySupplyRecovery.Source.NOT_RESERVED,e.citySupplyEvidence(expected));
        var manifest=e.requestCitySupply("warehouse",destination,position,mc("bread"),5,price);
        assertNotNull(manifest);assertEquals(expected,manifest);assertEquals(price,manifest.payment());
        assertEquals(CitySupplyRecovery.Source.RESERVED,e.citySupplyEvidence(manifest));
        assertEquals(5,e.business("warehouse").stock().get(mc("bread")));
        assertEquals(10,e.totalCommodity(mc("bread")));assertEquals(money,e.totalMoney());
        assertEquals(0,e.shipments().getFirst().escrow());
        assertNull(e.requestCitySupply("warehouse",destination,position,mc("bread"),1,price));
        assertFalse(e.acknowledgeDurableCitySupply(manifest));
        e=FoodEconomy.fromJson(e.toJson());
        e.tick(5000,128,UNLOADED);
        assertEquals(ShipmentStatus.WAITING_FOR_PICKUP,e.shipments().getFirst().status());
        assertNull(e.readyCitySupply(manifest.shipmentId()));
        AtomicBoolean arrive=new AtomicBoolean(false);
        WorkGate cityGate=new WorkGate(){
            public boolean workAllowed(BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(ShipmentView s){return true;}
            public boolean deliveryArrived(ShipmentView s){return false;}
            public boolean customerPresent(UUID who,String b){return false;}
            public boolean cityPickupAllowed(CitySupplyManifest m,ShipmentView s){return manifest.equals(m);}
            public boolean cityDeliveryArrived(CitySupplyManifest m,ShipmentView s){return manifest.equals(m)&&arrive.get();}
        };
        e.tick(5001,128,cityGate);
        long due=e.shipments().getFirst().dueAt();
        e.tick(due,128,cityGate);
        assertEquals(ShipmentStatus.WAITING_FOR_ARRIVAL,e.shipments().getFirst().status());
        assertNull(e.readyCitySupply(manifest.shipmentId()));
        arrive.set(true);e.tick(due+1,128,cityGate);
        assertEquals(manifest,e.readyCitySupply(manifest.shipmentId()));
        e=FoodEconomy.fromJson(e.toJson());
        assertEquals(CitySupplyRecovery.Source.READY,e.citySupplyEvidence(manifest));
        assertTrue(e.canAcknowledgeCitySupply(manifest));
        long beforeCredit=e.business("warehouse").balance(),balance=e.totalMoney();
        var changed=new CitySupplyManifest(manifest.sequence(),manifest.source(),manifest.destination(),manifest.commodity(),manifest.quantity(),price+1,position);
        assertFalse(e.acknowledgeDurableCitySupply(changed));
        assertTrue(e.acknowledgeDurableCitySupply(manifest));
        assertEquals(beforeCredit+price,e.business("warehouse").balance());
        assertEquals(balance+price,e.totalMoney());assertEquals(5,e.totalCommodity(mc("bread")));
        assertTrue(e.shipments().isEmpty());assertEquals(1,e.completedDeliveries());
        e=FoodEconomy.fromJson(e.toJson());before=e.toJson();
        assertEquals(CitySupplyRecovery.Source.RETIRED,e.citySupplyEvidence(manifest));
        assertEquals(CitySupplyRecovery.Source.CONFLICT,e.citySupplyEvidence(changed));
        assertFalse(e.acknowledgeDurableCitySupply(manifest));assertEquals(before,e.toJson());
        // Missing cargo without its exact paid acknowledgement is not completion.
        var missing=before.deepCopy();missing.remove("citySupplyAcknowledgements");
        assertEquals(CitySupplyRecovery.Source.CONFLICT,FoodEconomy.fromJson(missing).citySupplyEvidence(manifest));
        var malformed=before.deepCopy();
        malformed.getAsJsonObject("citySupplyAcknowledgements").getAsJsonObject(destination).addProperty("payment",price+1);
        assertThrows(IllegalArgumentException.class,()->FoodEconomy.fromJson(malformed));
    }
    @Test void citySupplyRejectsMalformedExternalManifestAfterSave(){
        FoodEconomy e=new FoodEconomy();e.addBusiness("warehouse",BusinessKind.WAREHOUSE,"Warehouse",POS,100,128,0);
        staff(e,"warehouse",WorkerRole.DRIVER,1);e.importStock("warehouse",mc("bread"),10);e.tick(0,128,UNLOADED);
        var manifest=e.requestCitySupply("warehouse","f/0/0/shop/0",new Position(POS.dimension(),10,64,0),mc("bread"),5,100);
        assertNotNull(manifest);
        var saved=e.toJson();var raw=saved.getAsJsonObject("shipments").getAsJsonObject(manifest.shipmentId());
        raw.getAsJsonObject("citySupply").addProperty("payment",manifest.payment()+1);
        assertThrows(IllegalArgumentException.class,()->FoodEconomy.fromJson(saved));
    }
    @Test void dispatchedCargoLeavesSourceImmediatelyAndPersistsUntilActualArrival(){
        FoodEconomy e=shipping();long money=e.totalMoney();
        e.tick(0,128,gate(true,true,false,true));e.tick(0,128,gate(true,true,false,true));assertEquals(1,e.shipments().size());
        assertEquals(10,e.shipments().getFirst().quantity());assertFalse(e.business("source").stock().containsKey(mc("bread")));
        assertFalse(e.business("target").stock().containsKey(mc("bread")));assertEquals(10,e.totalCommodity(mc("bread")));
        e=FoodEconomy.fromJson(e.toJson());e.tick(2000,128,gate(true,true,false,true));
        assertEquals(ShipmentStatus.WAITING_FOR_ARRIVAL,e.shipments().getFirst().status());assertEquals(0,e.completedDeliveries());
        assertEquals(money,e.totalMoney());
        e.tick(2001,128,gate(true,true,true,true));assertEquals(1,e.completedDeliveries());assertTrue(e.shipments().isEmpty());
        assertEquals(10,e.business("target").stock().get(mc("bread")));assertEquals(money,e.totalMoney());
        e.tick(2002,128,gate(true,true,true,true));assertEquals(1,e.completedDeliveries());
    }
    @Test void fullDestinationRetainsCargoAndEscrowWithoutLosingOrCloningItems(){
        FoodEconomy e=shipping();e.tick(0,128,UNLOADED);e.tick(0,128,UNLOADED);e.importStock("target",mc("carrot"),128);
        long money=e.totalMoney();e.tick(300,128,UNLOADED);
        assertEquals(ShipmentStatus.WAITING_FOR_SPACE,e.shipments().getFirst().status());assertEquals(10,e.totalCommodity(mc("bread")));
        assertEquals(money,e.totalMoney());e.exportStock("target",mc("carrot"),10);e.tick(301,128,UNLOADED);
        assertTrue(e.shipments().isEmpty());assertEquals(10,e.business("target").stock().get(mc("bread")));
    }
    @Test void incomingRegionalGoodsShareOneDestinationCapacityAcrossReload(){
        FoodEconomy e=new FoodEconomy();
        e.addBusiness("bread-source",BusinessKind.BAKERY,"Bakery",POS,1000,128,0);
        e.addBusiness("carrot-source",BusinessKind.FARM,"Farm",POS,1000,128,0);
        e.addBusiness("target",BusinessKind.SUPERMARKET,"Small shop",new Position(POS.dimension(),10,64,0),1000,10,0);
        staff(e,"bread-source",WorkerRole.DRIVER,1);
        staff(e,"carrot-source",WorkerRole.DRIVER,2);
        assertTrue(e.importStock("bread-source",mc("bread"),10));
        assertTrue(e.importStock("carrot-source",mc("carrot"),10));
        long money=e.totalMoney();
        WorkGate blocked=gate(true,true,false,true);
        e.tick(0,128,blocked);
        assertEquals(1,e.shipments().size());
        assertEquals(mc("bread"),e.shipments().getFirst().commodity());
        assertEquals(6,e.shipments().getFirst().quantity());
        e.tick(100,128,blocked);
        assertEquals(2,e.shipments().size());
        assertEquals(4,e.shipments().stream().filter(s->s.commodity().equals(mc("carrot")))
                .findFirst().orElseThrow().quantity());
        assertEquals(10,e.shipments().stream().mapToInt(ShipmentView::quantity).sum());
        assertTrue(e.business("target").stock().isEmpty());
        assertEquals(4,e.business("bread-source").stock().get(mc("bread")));
        assertEquals(6,e.business("carrot-source").stock().get(mc("carrot")));
        assertEquals(money,e.totalMoney());
        e=FoodEconomy.fromJson(e.toJson());
        e.tick(200,128,blocked);
        assertEquals(2,e.shipments().size());
        assertEquals(0,e.completedDeliveries());
        assertEquals(10,e.totalCommodity(mc("bread")));
        assertEquals(10,e.totalCommodity(mc("carrot")));
        assertEquals(money,e.totalMoney());

        // Stop new bakery orders, without cancelling its already owned cargo.
        e.setBusinessOpen("bread-source",false);
        WorkGate arrived=gate(true,true,true,true);
        e.tick(300,128,arrived);
        assertTrue(e.shipments().isEmpty());
        assertEquals(2,e.completedDeliveries());
        assertEquals(6,e.business("target").stock().get(mc("bread")));
        assertEquals(4,e.business("target").stock().get(mc("carrot")));
        assertEquals(money,e.totalMoney());

        // Legitimate outgoing stock opens only its exact capacity for another order.
        assertTrue(e.exportStock("target",mc("bread"),2));
        e.tick(400,128,arrived);
        assertEquals(1,e.shipments().size());
        assertEquals(mc("carrot"),e.shipments().getFirst().commodity());
        assertEquals(2,e.shipments().getFirst().quantity());
        e.tick(500,128,arrived);
        e.tick(600,128,arrived);
        assertTrue(e.shipments().isEmpty());
        assertEquals(3,e.completedDeliveries());
        assertEquals(4,e.business("target").stock().get(mc("bread")));
        assertEquals(6,e.business("target").stock().get(mc("carrot")));
        assertEquals(8,e.totalCommodity(mc("bread")));
        assertEquals(10,e.totalCommodity(mc("carrot")));
        assertEquals(money,e.totalMoney());
        e.validate();
    }
    private static WorkGate localDispatchWindow(RegionalDispatchWindow window,FoodEconomy economy){
        return new WorkGate(){
            public boolean workAllowed(BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(ShipmentView s){return false;}
            public boolean deliveryArrived(ShipmentView s){return true;}
            public boolean customerPresent(UUID id,String b){return false;}
            public boolean canDispatchLocal(WorkerView w){
                return !window.holdsLocal(economy.now(),w.businessId(),w.id());
            }
        };
    }
    @Test void regionalDispatchOpportunityDefersNewLocalCargoWithoutFreezingPaidWork(){
        var e=shipping();var window=new RegionalDispatchWindow();
        assertTrue(window.begin(0,"regional","source",id(1)));
        long total=e.totalMoney();
        e.tick(0,128,localDispatchWindow(window,e));
        assertTrue(e.shipments().isEmpty());
        assertEquals(10,e.business("source").stock().get(mc("bread")));
        assertTrue(e.business("source").workers().getFirst().onDuty());
        assertTrue(e.hasCitySupplyStock("source",mc("bread"),4));
        assertFalse(e.hasCitySupplyStock("source",mc("bread"),0));
        assertNotNull(e.quoteCitySupply("source","f/0/0/shop/0",POS,mc("bread"),1,4,id(1)::equals));
        assertEquals(total,e.totalMoney());
        e.tick(RegionalDispatchWindow.MAX_HOLD_TICKS,128,localDispatchWindow(window,e));
        assertEquals(1,e.shipments().size());
        assertEquals(id(1),e.shipments().getFirst().courier());
        assertEquals(total,e.totalMoney());
    }
    @Test void regionalOpportunityNeverInterruptsAnExistingOrdinaryShipment(){
        var e=shipping();e.tick(0,128,UNLOADED);e.tick(0,128,UNLOADED);
        var original=e.shipments().getFirst();long total=e.totalMoney();
        var window=new RegionalDispatchWindow();
        assertTrue(window.begin(e.now(),"regional","source",id(1)));
        e.tick(original.dueAt(),128,localDispatchWindow(window,e));
        assertEquals(1,e.completedDeliveries());assertTrue(e.shipments().isEmpty());
        assertEquals(original.quantity(),e.business("target").stock().get(mc("bread")));
        assertEquals(total,e.totalMoney());
    }
    @Test void unloadedDeliveryStillTakesTravelTime(){
        FoodEconomy e=shipping();e.tick(0,128,UNLOADED);e.tick(0,128,UNLOADED);long due=e.shipments().getFirst().dueAt();
        e.tick(due-1,128,UNLOADED);assertEquals(0,e.completedDeliveries());e.tick(due,128,UNLOADED);assertEquals(1,e.completedDeliveries());
    }
    @Test void courierMustCollectReservedCargoBeforeTravelClockStarts(){
        FoodEconomy e=shipping();AtomicBoolean pickup=new AtomicBoolean(false);
        WorkGate nativeGate=new WorkGate(){
            public boolean workAllowed(BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(ShipmentView s){return true;}
            public boolean deliveryArrived(ShipmentView s){return true;}
            public boolean customerPresent(UUID id,String b){return true;}
            public boolean pickupAllowed(ShipmentView s){return pickup.get();}
        };
        e.tick(0,128,nativeGate);e.tick(20_000,128,nativeGate);
        assertEquals(ShipmentStatus.WAITING_FOR_PICKUP,e.shipments().getFirst().status());
        assertEquals("source",e.citizen(id(1)).targetBusiness());assertEquals(0,e.completedDeliveries());
        e=FoodEconomy.fromJson(e.toJson());pickup.set(true);e.tick(20_001,128,nativeGate);
        assertEquals(ShipmentStatus.IN_TRANSIT,e.shipments().getFirst().status());assertEquals("target",e.citizen(id(1)).targetBusiness());
        long due=e.shipments().getFirst().dueAt();assertTrue(due>20_001);e.tick(due,128,nativeGate);assertEquals(1,e.completedDeliveries());
    }
    private FoodEconomy farm(){
        FoodEconomy e=new FoodEconomy();e.addBusiness("farm",BusinessKind.FARM,"Farm",POS,1000,128,0);
        staff(e,"farm",WorkerRole.FARMER,1);e.importStock("farm",mc("wheat_seeds"),1);return e;
    }
    private static WorkGate holdProduction(){
        return new WorkGate(){
            public boolean workAllowed(BusinessView business){return true;}
            public boolean requiresPhysicalDelivery(ShipmentView shipment){return false;}
            public boolean deliveryArrived(ShipmentView shipment){return true;}
            public boolean customerPresent(UUID customer,String business){return true;}
            public boolean commitProduction(BusinessView business,FoodCatalog.Recipe recipe){return false;}
        };
    }
    private static FoodCatalog.Recipe wheatRecipe(FoodEconomy economy){
        return economy.recipes().stream().filter(recipe->recipe.businesses().contains(BusinessKind.FARM)
                &&recipe.outputs().containsKey(mc("wheat"))).findFirst().orElseThrow();
    }
    @Test void reservedJobIdentitySurvivesReopenWithoutAuthorizingEarlyUnpaidOrClosedWork(){
        FoodEconomy e=farm();var recipe=wheatRecipe(e);e.tick(0,128,holdProduction());
        long ready=e.productionReservationReadyAt("farm",recipe);assertTrue(ready>e.now());
        assertFalse(e.hasProductionReservation("farm",recipe));
        e=FoodEconomy.fromJson(e.toJson());assertEquals(ready,e.productionReservationReadyAt("farm",recipe));
        e.tick(ready,128,holdProduction());assertTrue(e.hasProductionReservation("farm",recipe));
        e.setCitizenAvailability(id(1),false);
        assertFalse(e.hasProductionReservation("farm",recipe));
        assertEquals(ready,e.productionReservationReadyAt("farm",recipe),"Lost attendance cannot make a still-pending birth look completed");
        e.setCitizenAvailability(id(1),true);e.setBusinessOpen("farm",false);
        assertFalse(e.hasProductionReservation("farm",recipe));assertEquals(ready,e.productionReservationReadyAt("farm",recipe));
        e.setBusinessOpen("farm",true);
        var foreignRole=new FoodCatalog.Recipe(recipe.id(),recipe.businesses(),recipe.inputs(),recipe.outputs(),
                recipe.durationTicks(),WorkerRole.CHEF,recipe.populationDelta(),recipe.minimumPopulation());
        assertEquals(ready,e.productionReservationReadyAt("farm",foreignRole),"A reservation stamp is identity, not permission");
        assertFalse(e.hasProductionReservation("farm",foreignRole));
        var changedOutput=new FoodCatalog.Recipe(recipe.id(),recipe.businesses(),recipe.inputs(),Map.of(mc("wheat"),99),
                recipe.durationTicks(),recipe.role(),recipe.populationDelta(),recipe.minimumPopulation());
        assertEquals(-1,e.productionReservationReadyAt("farm",changedOutput));assertFalse(e.hasProductionReservation("farm",changedOutput));
        var before=e.toJson();assertEquals(-1,e.productionReservationReadyAt("missing",recipe));
        assertFalse(e.hasProductionReservation("missing",recipe));assertFalse(e.hasProductionReservation("farm",null));
        assertEquals(before,e.toJson(),"Custody observations must not mutate the reserved job or pay a worker");
    }
    @Test void sameRecipeQueuedAfterCompletionHasADifferentReservationStamp(){
        FoodEconomy e=farm();var recipe=wheatRecipe(e);e.tick(0,128,UNLOADED);
        long original=e.productionReservationReadyAt("farm",recipe);assertTrue(original>0);
        e.tick(original,128,UNLOADED);assertEquals(1,e.productions());
        long recurring=e.productionReservationReadyAt("farm",recipe);
        assertTrue(recurring>original,"A newly queued recurrence must not keep completed newborns tentative");
        assertFalse(e.hasProductionReservation("farm",recipe),"The second reservation has its own future readiness");
        assertEquals(recurring,FoodEconomy.fromJson(e.toJson()).productionReservationReadyAt("farm",recipe));
    }
    @Test void agricultureConsumesFiniteSeedThenProducesOnlyAfterGrowthAndPhysicalHarvest(){
        FoodEconomy e=farm();AtomicBoolean allow=new AtomicBoolean(false);AtomicInteger commits=new AtomicInteger();
        WorkGate gate=new WorkGate(){
            public boolean workAllowed(BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(ShipmentView s){return false;}
            public boolean deliveryArrived(ShipmentView s){return true;}
            public boolean customerPresent(UUID id,String b){return true;}
            public boolean commitProduction(BusinessView b,FoodCatalog.Recipe r){if(!allow.get())return false;commits.incrementAndGet();return true;}
        };
        e.tick(0,128,gate);assertFalse(e.business("farm").stock().containsKey(mc("wheat_seeds")));assertEquals(1,e.business("farm").activeJobs());
        e.tick(2300,128,gate);assertEquals(0,e.productions());e.tick(2400,128,gate);assertEquals(0,e.productions());
        e=FoodEconomy.fromJson(e.toJson());allow.set(true);e.tick(2500,128,gate);
        assertEquals(1,e.productions());assertEquals(1,commits.get());assertEquals(4,e.business("farm").stock().get(mc("wheat")));
    }
    @Test void noWorkerNoSeedNoHarvestAndClosedWorldElapsedTimeCannotMassProduce(){
        FoodEconomy e=new FoodEconomy();e.addBusiness("empty",BusinessKind.FARM,"Empty",POS,1000,128,0);
        e.tick(0,128,UNLOADED);e.tick(1_000_000,128,UNLOADED);assertTrue(e.business("empty").stock().isEmpty());
        FoodEconomy farm=farm();farm.tick(0,128,UNLOADED);farm.tick(1_000_000,128,UNLOADED);
        assertEquals(1,farm.productions());assertEquals(4,farm.business("farm").stock().get(mc("wheat")));
    }
    @Test void productionReservationPreventsIncomingStockFromOverfillingCommittedOutputs(){
        FoodEconomy e=farm();e.tick(0,128,UNLOADED);
        assertFalse(e.importStock("farm",mc("carrot"),123));assertTrue(e.importStock("farm",mc("carrot"),122));
        e.tick(2400,128,UNLOADED);e.validate();
    }
    @Test void unpaidWorkersCannotManufactureGoodsAndWagesConserveMoney(){
        FoodEconomy e=new FoodEconomy();e.addBusiness("farm",BusinessKind.FARM,"Farm",POS,0,128,0);staff(e,"farm",WorkerRole.FARMER,1);
        e.importStock("farm",mc("wheat_seeds"),3);long funds=e.totalMoney();simulate(e,10_000);
        assertEquals(0,e.productions());assertEquals(3,e.business("farm").stock().get(mc("wheat_seeds")));assertEquals(funds,e.totalMoney());
    }
    @Test void paidWorkerMustBePhysicallyAtTheirOwnRoleStation(){
        FoodEconomy e=farm();WorkGate missingFarmer=new WorkGate(){
            public boolean workAllowed(BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(ShipmentView s){return false;}
            public boolean deliveryArrived(ShipmentView s){return true;}
            public boolean customerPresent(UUID id,String b){return true;}
            public boolean canWork(WorkerView worker){return worker.role()!=WorkerRole.FARMER;}
        };
        e.tick(0,128,missingFarmer);e.tick(5000,128,missingFarmer);
        assertEquals(0,e.productions());assertEquals(0,e.business("farm").activeJobs());assertEquals(1,e.business("farm").stock().get(mc("wheat_seeds")));
    }
    private FoodEconomy restaurant(){
        FoodEconomy e=new FoodEconomy();e.addBusiness("restaurant",BusinessKind.STEAKHOUSE,"Steakhouse",POS,1000,128,1);
        staff(e,"restaurant",WorkerRole.CHEF,1);staff(e,"restaurant",WorkerRole.SERVER,3);
        e.addCitizen(id(2),"Diner",CitizenKind.CIVILIAN,POS,100);e.importStock("restaurant",mc("cooked_beef"),2);
        e.tick(0,128,UNLOADED);return e;
    }
    @Test void restaurantReservesTableMealAndPaymentThenServesExactlyOnce(){
        FoodEconomy e=restaurant();long money=e.totalMoney();
        assertTrue(e.purchase(e.nextTransactionId(id(2)),id(2),"restaurant",mc("cooked_beef"),1,true).success());
        assertEquals(1,e.orders().size());assertEquals(0,e.citizen(id(2)).mealsEaten());
        assertFalse(e.purchase(e.nextTransactionId(id(2)),id(2),"restaurant",mc("cooked_beef"),1,true).success());
        e=FoodEconomy.fromJson(e.toJson());e.tick(100,128,gate(true,false,true,false));assertEquals(OrderStatus.READY,e.orders().getFirst().status());
        assertEquals(0,e.citizen(id(2)).mealsEaten());assertEquals(money,e.totalMoney());
        e.tick(200,128,UNLOADED);assertTrue(e.orders().isEmpty());assertEquals(1,e.citizen(id(2)).mealsEaten());assertEquals(money,e.totalMoney());
        e.tick(201,128,UNLOADED);assertEquals(1,e.citizen(id(2)).mealsEaten());
    }
    @Test void interruptedDiningRefundsFromEscrowAndRestoresMeal(){
        FoodEconomy e=restaurant();e.purchase(e.nextTransactionId(id(2)),id(2),"restaurant",mc("cooked_beef"),1,true);
        long money=e.totalMoney();String order=e.orders().getFirst().id();assertTrue(e.cancelOrder(order));assertFalse(e.cancelOrder(order));
        assertEquals(100,e.balance(id(2)));assertEquals(2,e.business("restaurant").stock().get(mc("cooked_beef")));assertEquals(money,e.totalMoney());
    }
    @Test void guildCafeteriaServesOnlyCurrentMembersAndPersistsRevocation(){
        FoodEconomy e=new FoodEconomy();e.addBusiness("guild",BusinessKind.GUILD_CAFETERIA,"Guild cafeteria",POS,1000,128,2);
        staff(e,"guild",WorkerRole.CHEF,1);staff(e,"guild",WorkerRole.SERVER,3);
        e.addCitizen(id(2),"Player",CitizenKind.PLAYER,POS,100);e.addCitizen(id(4),"Guild member",CitizenKind.GUILD_MEMBER,POS,100);
        e.importStock("guild",mc("bread"),4);e.tick(0,128,UNLOADED);long money=e.totalMoney();String tx=e.nextTransactionId(id(2));
        assertEquals("Guild members only",e.quote(id(2),"guild",mc("bread"),1,false).message());
        assertFalse(e.purchase(tx,id(2),"guild",mc("bread"),1,false).success());assertEquals(100,e.balance(id(2)));
        assertTrue(e.purchase(e.nextTransactionId(id(4)),id(4),"guild",mc("bread"),1,false).success());
        e.setGuildMembership(id(2),true);assertTrue(e.purchase(tx,id(2),"guild",mc("bread"),1,false).success());
        e.setGuildMembership(id(4),false);e=FoodEconomy.fromJson(e.toJson());
        assertFalse(e.purchase(e.nextTransactionId(id(4)),id(4),"guild",mc("bread"),1,false).success());assertEquals(money,e.totalMoney());
    }
    @Test void playerDiningReturnsRealMealToPantryWithoutSyntheticEatingOrBenefits(){
        FoodEconomy e=restaurant();e.addCitizen(id(4),"Player",CitizenKind.PLAYER,POS,100);
        assertTrue(e.purchase(e.nextTransactionId(id(4)),id(4),"restaurant",mc("cooked_beef"),1,true).success());e.tick(200,128,UNLOADED);
        assertEquals(0,e.citizen(id(4)).mealsEaten());assertEquals(1,e.citizen(id(4)).pantry().get(mc("cooked_beef")));
        assertTrue(e.takeFromPantry(id(4),mc("cooked_beef"),1));e.tick(300,128,UNLOADED);assertTrue(e.citizen(id(4)).pantry().isEmpty());
    }
    @Test void monsterIngredientSaleRequiresRegisteredInspectedMaterialAndActualPantryStock(){
        FoodEconomy e=restaurant();String cut="huntersgates:edible_monster_cut";
        assertFalse(e.sell(e.nextTransactionId(id(2)),id(2),"restaurant",cut,1).success());
        assertFalse(e.sell(e.nextTransactionId(id(2)),id(2),"restaurant",mc("rotten_flesh"),1).success());
        assertTrue(e.importPantry(id(2),cut,2));long money=e.totalMoney();
        String tx=e.nextTransactionId(id(2));assertTrue(e.sell(tx,id(2),"restaurant",cut,2).success());
        assertEquals(124,e.balance(id(2)));assertEquals(2,e.business("restaurant").stock().get(cut));assertEquals(money,e.totalMoney());
        e=FoodEconomy.fromJson(e.toJson());assertTrue(e.sell(tx,id(2),"restaurant",cut,2).replayed());
    }
    @Test void modRecipesAreRegisteredWithExactInputsOutputsAndRemainders(){
        FoodEconomy e=new FoodEconomy();e.registerFood(new FoodCatalog.Food("example:stew","Stew",8,6,true,false));
        e.registerRecipe(new FoodCatalog.Recipe("example:stew",Set.of(BusinessKind.KOREAN_RESTAURANT),
                Map.of(mc("carrot"),2,mc("milk_bucket"),1),Map.of("example:stew",1,mc("bucket"),1),500,WorkerRole.CHEF,0,0));
        e.registerMenu(BusinessKind.KOREAN_RESTAURANT,"example:stew",10);
        e.addBusiness("korean",BusinessKind.KOREAN_RESTAURANT,"Korean",POS,1000,128,1);staff(e,"korean",WorkerRole.CHEF,1);
        e.importStock("korean",mc("carrot"),2);e.importStock("korean",mc("milk_bucket"),1);e.tick(0,128,UNLOADED);e.tick(500,128,UNLOADED);
        assertEquals(1,e.business("korean").stock().get("example:stew"));assertEquals(1,e.business("korean").stock().get(mc("bucket")));
        assertFalse(e.business("korean").stock().containsKey(mc("milk_bucket")));assertEquals(e.toJson(),FoodEconomy.fromJson(e.toJson()).toJson());
    }
    @Test void unknownIngredientsAndOverridingRegisteredRecipeIdentitiesAreRejected(){
        FoodEconomy e=new FoodEconomy();
        assertThrows(IllegalArgumentException.class,()->e.registerRecipe(new FoodCatalog.Recipe("example:missing",Set.of(BusinessKind.BAKERY),Map.of("example:unregistered",1),Map.of(mc("bread"),1),100,WorkerRole.CHEF,0,0)));
        assertThrows(IllegalArgumentException.class,()->e.registerFood(new FoodCatalog.Food(mc("bread"),"Free bread",40,1,true,false)));
    }
    @Test void optionalDishContainersSurviveEatingAndSaveReload(){
        FoodEconomy e=new FoodEconomy();e.registerFood(new FoodCatalog.Food("example:stew","Stew",8,6,true,false));
        e.registerFoodRemainder("example:stew",mc("bowl"),1);e.addCitizen(id(1),"Resident",CitizenKind.CIVILIAN,POS,0);
        e.importPantry(id(1),"example:stew",1);simulate(e,6000);assertEquals(1,e.mealsEaten());assertEquals(1,e.citizen(id(1)).pantry().get(mc("bowl")));
        assertEquals(e.toJson(),FoodEconomy.fromJson(e.toJson()).toJson());
    }
    @Test void optionalMenusDoNotCreateTheirFoodDuringCommissioning(){
        FoodEconomy e=new FoodEconomy();
        for(int i=0;i<350;i++){String item="example:food_"+i;e.registerFood(new FoodCatalog.Food(item,"Dish "+i,5,6,true,false));e.registerMenu(BusinessKind.SUPERMARKET,item,10);}
        assertTrue(e.bootstrap("large_menu",POS));e.validate();
        var store=e.business(businessId("large_menu",BusinessKind.SUPERMARKET));assertTrue(store.menu().size()>350);
        assertTrue(store.stock().keySet().stream().noneMatch(item->item.startsWith("example:")));assertEquals(e.toJson(),FoodEconomy.fromJson(e.toJson()).toJson());
    }
    @Test void removedFoodModFreezesOwnedStockAndRecipeReservationUntilDependencyReturns(){
        FoodEconomy e=new FoodEconomy();e.registerFood(new FoodCatalog.Food("example:stew","Stew",8,6,true,false));
        e.registerRecipe(new FoodCatalog.Recipe("example:stew",Set.of(BusinessKind.CAFE),Map.of(mc("carrot"),2),Map.of("example:stew",1),500,WorkerRole.CHEF,0,0));
        e.registerMenu(BusinessKind.CAFE,"example:stew",10);e.addBusiness("cafe",BusinessKind.CAFE,"Cafe",POS,1000,128,1);
        staff(e,"cafe",WorkerRole.CHEF,1);staff(e,"cafe",WorkerRole.SERVER,3);e.addCitizen(id(2),"Player",CitizenKind.PLAYER,POS,100);
        e.importStock("cafe",mc("carrot"),2);e.tick(0,128,UNLOADED);assertEquals(1,e.business("cafe").activeJobs());
        e.setUnavailableNamespaces(Set.of("example"));e=FoodEconomy.fromJson(e.toJson());e.tick(1000,128,UNLOADED);
        assertEquals(0,e.productions());assertEquals(1,e.business("cafe").activeJobs());
        e.setUnavailableNamespaces(Set.of());e.tick(1100,128,UNLOADED);assertEquals(1,e.productions());
        e.setUnavailableNamespaces(Set.of("example"));assertFalse(e.purchase(e.nextTransactionId(id(2)),id(2),"cafe","example:stew",1,false).success());
        assertEquals(1,e.business("cafe").stock().get("example:stew"));
        e.setUnavailableNamespaces(Set.of());assertTrue(e.purchase(e.nextTransactionId(id(2)),id(2),"cafe","example:stew",1,false).success());
    }
    @Test void menuReconciliationPreservesStockMoneyAndPreviouslyPaidOrdersAcrossReload(){
        FoodEconomy e=new FoodEconomy();
        for(String item:java.util.List.of("example:approved","example:old","other:meal")){
            e.registerFood(new FoodCatalog.Food(item,"Optional dish",8,6,true,false));e.registerMenu(BusinessKind.CAFE,item,10);
        }
        e.addBusiness("cafe",BusinessKind.CAFE,"Cafe",POS,1000,128,1);
        staff(e,"cafe",WorkerRole.CHEF,1);staff(e,"cafe",WorkerRole.SERVER,3);e.addCitizen(id(2),"Player",CitizenKind.PLAYER,POS,100);
        e.importStock("cafe","example:old",2);e.tick(0,128,UNLOADED);
        assertTrue(e.purchase(e.nextTransactionId(id(2)),id(2),"cafe","example:old",1,true).success());
        long money=e.totalMoney(),owned=e.totalCommodity("example:old");
        e.retainOptionalMenus(Set.of("example"),Set.of("example:approved"));
        assertFalse(e.business("cafe").menu().containsKey("example:old"));
        assertTrue(e.business("cafe").menu().containsKey("example:approved"));assertTrue(e.business("cafe").menu().containsKey("other:meal"));
        assertEquals(1,e.orders().size());assertEquals(money,e.totalMoney());assertEquals(owned,e.totalCommodity("example:old"));
        e=FoodEconomy.fromJson(e.toJson());e.addBusiness("second",BusinessKind.CAFE,"Second",POS,0,128,1);
        assertFalse(e.business("second").menu().containsKey("example:old"));e.tick(400,128,UNLOADED);
        assertEquals(1,e.citizen(id(2)).pantry().get("example:old"));assertEquals(money,e.totalMoney());assertEquals(owned,e.totalCommodity("example:old"));
        FoodEconomy finalEconomy=e;
        assertThrows(IllegalArgumentException.class,()->finalEconomy.retainOptionalMenus(Set.of("minecraft"),Set.of()));
    }
    @Test void districtCollisionFailsBeforeCreatingAnyPartialBusinessesOrMoney(){
        FoodEconomy e=new FoodEconomy();e.addBusiness(businessId("collision",BusinessKind.FARM),BusinessKind.FARM,"Existing",POS,1000,128,0);
        JsonObject before=e.toJson();assertThrows(IllegalStateException.class,()->e.bootstrap("collision",POS));assertEquals(before,e.toJson());
    }
    @Test void saveRejectsUnknownVersionMissingStateNegativeBalancesAndDanglingCargo(){
        FoodEconomy e=shop();JsonObject save=e.toJson();save.addProperty("schema",999);assertThrows(IllegalArgumentException.class,()->FoodEconomy.fromJson(save));
        JsonObject missing=e.toJson();missing.remove("orders");assertThrows(IllegalArgumentException.class,()->FoodEconomy.fromJson(missing));
        JsonObject negative=e.toJson();negative.getAsJsonObject("citizens").getAsJsonObject(id(2).toString()).addProperty("balance",-1);
        assertThrows(IllegalArgumentException.class,()->FoodEconomy.fromJson(negative));
        FoodEconomy shipping=shipping();shipping.tick(0,128,UNLOADED);JsonObject cargo=shipping.toJson();cargo.getAsJsonObject("businesses").remove("source");
        assertThrows(IllegalArgumentException.class,()->FoodEconomy.fromJson(cargo));
    }
    @Test void repeatedClockAndClockRewindNeverDoubleHarvest(){
        FoodEconomy e=farm();e.tick(0,128,UNLOADED);e.tick(2400,128,UNLOADED);long production=e.productions();
        for(int i=0;i<10;i++)e.tick(2400,128,UNLOADED);assertEquals(production,e.productions());
        assertThrows(IllegalArgumentException.class,()->e.tick(2399,128,UNLOADED));
        assertTrue(e.tick(2500,Integer.MAX_VALUE,UNLOADED).processed()<=128);
    }
    @Test void districtRunsWithoutPlayerAcrossSaveReloadWithFiniteStocksAndConservedMoney(){
        FoodEconomy e=new FoodEconomy();e.bootstrap("autonomous",POS);long money=e.totalMoney();
        simulate(e,12000);assertTrue(e.productions()>0);assertTrue(e.completedDeliveries()>0);assertTrue(e.completedPurchases()>0);assertTrue(e.mealsEaten()>0);
        assertEquals(money,e.totalMoney());e.validate();
        e=FoodEconomy.fromJson(e.toJson());simulate(e,24000);e.validate();assertEquals(money,e.totalMoney());
        assertTrue(e.businesses().stream().allMatch(b->b.stock().values().stream().allMatch(n->n>0)));
        assertTrue(e.citizens().stream().noneMatch(c->c.kind()==CitizenKind.PLAYER));
    }
    @Test void starvationDoesNotFabricateFoodOrMoney(){
        FoodEconomy e=new FoodEconomy();e.addCitizen(id(1),"Resident",CitizenKind.CIVILIAN,POS,0);simulate(e,48000);
        assertEquals(0,e.citizen(id(1)).hunger());assertTrue(e.citizen(id(1)).pantry().isEmpty());assertEquals(0,e.mealsEaten());assertEquals(0,e.totalMoney());
    }
    @Test void consumedNpcRationSlowsHungerForOneBoundedSavedWindow(){
        FoodEconomy e=new FoodEconomy();e.addCitizen(id(1),"Hunter",CitizenKind.HUNTER,POS,12);
        e.importPantry(id(1),"huntersgates:dungeon_ration",1);simulate(e,5000);
        assertEquals(1,e.citizen(id(1)).mealsEaten());assertEquals(0,e.totalCommodity("huntersgates:dungeon_ration"));
        long until=e.citizen(id(1)).rationUntil();assertTrue(until>e.now()&&until<=e.now()+6000);
        e=FoodEconomy.fromJson(e.toJson());simulate(e,7400);assertEquals(19,e.citizen(id(1)).hunger());
        assertEquals(until,e.citizen(id(1)).rationUntil());simulate(e,12200);
        assertEquals(16,e.citizen(id(1)).hunger());assertTrue(e.now()>e.citizen(id(1)).rationUntil());
        assertEquals(12,e.totalMoney());assertEquals(1,e.citizen(id(1)).mealsEaten());
    }
    @Test void coffeeAndFriesUseFiniteInputsAndCoffeeReturnsItsOneOwnedBottleOnlyAfterDrinking(){
        FoodEconomy e=new FoodEconomy();e.bootstrap("staples",POS);
        assertEquals(8,e.totalCommodity("huntersgates:coffee_beans"));
        assertEquals(0,e.totalCommodity("huntersgates:coffee"));assertEquals(0,e.totalCommodity("huntersgates:fries"));
        e=new FoodEconomy();e.addBusiness("cafe",BusinessKind.CAFE,"Cafe",POS,1000,128,1);staff(e,"cafe",WorkerRole.CHEF,1);
        e.tick(0,128,UNLOADED);e.tick(2400,128,UNLOADED);assertEquals(0,e.productions());
        e.importStock("cafe","huntersgates:coffee_beans",1);e.tick(2500,128,UNLOADED);assertEquals(0,e.productions());
        e.importStock("cafe",mc("potion"),1);e.tick(2600,128,UNLOADED);e=FoodEconomy.fromJson(e.toJson());e.tick(2800,128,UNLOADED);
        assertEquals(1,e.totalCommodity("huntersgates:coffee"));assertEquals(0,e.totalCommodity("huntersgates:coffee_beans"));
        assertEquals(0,e.totalCommodity(mc("potion")));assertEquals(0,e.totalCommodity(mc("glass_bottle")));
        staff(e,"cafe",WorkerRole.CLERK,3);e.tick(2900,128,UNLOADED);e.addCitizen(id(2),"Resident",CitizenKind.CIVILIAN,POS,20);
        assertTrue(e.purchase(e.nextTransactionId(id(2)),id(2),"cafe","huntersgates:coffee",1,false).success());
        long money=e.totalMoney();simulate(e,8000);
        assertEquals(1,e.citizen(id(2)).mealsEaten());assertEquals(1,e.citizen(id(2)).pantry().get(mc("glass_bottle")));
        assertEquals(0,e.totalCommodity("huntersgates:coffee"));assertEquals(money,e.totalMoney());
        var fries=e.recipes().stream().filter(recipe->recipe.id().equals("huntersgates:food_fries")).findFirst().orElseThrow();
        assertEquals(Map.of(mc("potato"),1),fries.inputs());assertEquals(Map.of("huntersgates:fries",1),fries.outputs());
    }
}
