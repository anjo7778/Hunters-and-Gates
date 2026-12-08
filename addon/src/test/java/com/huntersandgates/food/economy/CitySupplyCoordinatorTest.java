package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.food.economy.CitySupplyRecovery.Decision.*;

final class CitySupplyCoordinatorTest {
    private static final String ITEM="minecraft:bread",STORE="f/0/0/shop/0";
    private static final FoodEconomy.Position POS=new FoodEconomy.Position("minecraft:overworld",0,64,0);
    private static final CityLifeState.FoodSupplyAuthority FINITE=CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY;
    private record Fixture(FoodEconomy food,CityLifeState city,FoodEconomy.CitySupplyManifest manifest) {}
    private static Fixture ready(){
        var food=new FoodEconomy();
        food.addBusiness("warehouse",FoodEconomy.BusinessKind.WAREHOUSE,"Warehouse",POS,100,128,0);
        UUID driver=new UUID(0,77);
        food.addCitizen(driver,"Driver",FoodEconomy.CitizenKind.CIVILIAN,POS,30);
        food.assignWorker(driver,"warehouse",FoodEconomy.WorkerRole.DRIVER,0,0);
        food.importStock("warehouse",ITEM,10);food.tick(0,128,FoodEconomy.UNLOADED);
        var city=new CityLifeState();city.bind("a".repeat(64));city.registerFacility(STORE,"SHOP",0,0,"Market");
        assertTrue(city.bindFiniteFoodSupplier(STORE,"warehouse"));
        var manifest=food.requestCitySupply("warehouse",STORE,new FoodEconomy.Position(POS.dimension(),10,64,0),ITEM,5,100);
        assertNotNull(manifest);
        var gate=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView s){return true;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView s){return false;}
            public boolean customerPresent(UUID who,String b){return false;}
            public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
            public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
        };
        food.tick(1,128,gate);food.tick(food.shipments().getFirst().dueAt(),128,gate);
        assertEquals(manifest,food.readyCitySupply(manifest.shipmentId()));
        return new Fixture(food,city,manifest);
    }
    private static CityLifeState copy(CityLifeState city){return CityLifeCodec.decode(CityLifeCodec.encode(city));}
    private static FoodEconomy copy(FoodEconomy food){return FoodEconomy.fromJson(food.toJson());}
    private static CitySupplyCoordinator.Result step(Fixture f,FoodEconomy savedFood,CityLifeState savedCity){
        return CitySupplyCoordinator.step(f.food,f.city,f.manifest,savedFood.citySupplyEvidence(f.manifest),
                Optional.of(savedCity),FINITE,true);
    }

    @Test void actualLedgerSettlementSurvivesBothIndependentCodecBoundaries(){
        var f=ready();var manifest=f.manifest;var city=f.city;var food=f.food;
        long total=city.totalGold()+food.totalMoney(),price=manifest.payment();
        int stock=city.business(STORE).stock().get(CityLifeState.Good.BREAD);
        long cash=city.business(STORE).cash(),supplier=food.business("warehouse").balance();
        long sourceGoods=food.totalCommodity(ITEM);
        var sourceReady=copy(food);var receiverBefore=copy(city);
        assertEquals(WAIT_FOR_SOURCE_READY_SAVE,CitySupplyCoordinator.step(food,city,manifest,
                CitySupplyRecovery.Source.RESERVED,Optional.of(receiverBefore),FINITE,true).decision());
        assertEquals(APPLY_RECEIVER,step(f,sourceReady,receiverBefore).decision());
        assertEquals(stock+5,city.business(STORE).stock().get(CityLifeState.Good.BREAD));
        assertEquals(cash-price,city.business(STORE).cash());
        assertEquals(supplier,food.business("warehouse").balance());
        assertEquals(WAIT_FOR_RECEIVER_SAVE,step(f,sourceReady,receiverBefore).decision());
        var receiverAfter=copy(city);
        // Reopening both owners at the saved receiver / ready source boundary
        // retains the one city receipt and the unpaid original source manifest.
        var reopened=new Fixture(copy(sourceReady),copy(receiverAfter),manifest);
        assertEquals(ACKNOWLEDGE_SOURCE,step(reopened,sourceReady,receiverAfter).decision());
        assertEquals(supplier+price,reopened.food.business("warehouse").balance());
        assertEquals(sourceGoods-5,reopened.food.totalCommodity(ITEM));
        assertEquals(total,reopened.city.totalGold()+reopened.food.totalMoney());
        assertEquals(WAIT_FOR_SOURCE_ACK_SAVE,step(reopened,sourceReady,receiverAfter).decision());
        var sourcePaid=copy(reopened.food);
        var completed=new Fixture(copy(sourcePaid),copy(receiverAfter),manifest);
        assertEquals(COMPLETE,step(completed,sourcePaid,receiverAfter).decision());
        assertEquals(stock+5,completed.city.business(STORE).stock().get(CityLifeState.Good.BREAD));
        assertEquals(total,completed.city.totalGold()+completed.food.totalMoney());
        assertEquals(1,completed.food.completedDeliveries());
    }

    @Test void wrongAuthorityMissingOrConflictingSavedCityCannotMutateEitherLedger(){
        var f=ready();var food=f.food;var city=f.city;var manifest=f.manifest;var saved=copy(food);
        var beforeFood=food.toJson();var beforeCity=CityLifeCodec.encode(city);
        assertEquals(BLOCKED,CitySupplyCoordinator.step(food,city,manifest,saved.citySupplyEvidence(manifest),
                Optional.empty(),FINITE,true).decision());
        assertEquals(BLOCKED,CitySupplyCoordinator.step(food,city,manifest,saved.citySupplyEvidence(manifest),
                Optional.of(copy(city)),CityLifeState.FoodSupplyAuthority.LEGACY_ABSTRACT,true).decision());
        assertEquals(BLOCKED,CitySupplyCoordinator.step(food,city,manifest,saved.citySupplyEvidence(manifest),
                Optional.of(copy(city)),FINITE,false).decision());
        var unbound=new CityLifeState();unbound.bind("a".repeat(64));unbound.registerFacility(STORE,"SHOP",0,0,"Unbound store");
        assertEquals(BLOCKED,CitySupplyCoordinator.step(food,city,manifest,saved.citySupplyEvidence(manifest),
                Optional.of(unbound),FINITE,true).decision());
        assertTrue(unbound.bindFiniteFoodSupplier(STORE,"different-warehouse"));
        assertEquals(BLOCKED,CitySupplyCoordinator.step(food,city,manifest,saved.citySupplyEvidence(manifest),
                Optional.of(unbound),FINITE,true).decision());
        var wrong=new CityLifeState();wrong.bind("b".repeat(64));wrong.registerFacility(STORE,"SHOP",0,0,"Foreign city");
        assertEquals(BLOCKED,CitySupplyCoordinator.step(food,city,manifest,saved.citySupplyEvidence(manifest),
                Optional.of(wrong),FINITE,true).decision());
        assertEquals(beforeFood,food.toJson());assertEquals(beforeCity,CityLifeCodec.encode(city));
    }

    @Test void regionalLeatherUsesOriginalFiniteShipmentAndSavedPublicReceipt(){
        String leather="minecraft:leather",government="f/0/1/government/0";
        var food=new FoodEconomy();
        food.addBusiness("warehouse",FoodEconomy.BusinessKind.WAREHOUSE,"Warehouse",POS,100,128,0);
        UUID driver=new UUID(0,78);
        food.addCitizen(driver,"Driver",FoodEconomy.CitizenKind.CIVILIAN,POS,30);
        food.assignWorker(driver,"warehouse",FoodEconomy.WorkerRole.DRIVER,0,0);
        food.importStock("warehouse",leather,5);food.tick(0,128,FoodEconomy.UNLOADED);
        var city=new CityLifeState();city.bind("a".repeat(64));
        city.registerFacility(government,"GOVERNMENT",0,1,"Regional receiving office");
        city.registerFacility(STORE,"SHOP",0,0,"Market");
        var good=CityLifeState.Good.REGIONAL_LEATHER;
        assertFalse(city.business(government).stock().containsKey(good),"No commissioning leather");
        assertFalse(city.bindFiniteFoodSupplier(government,"warehouse"));
        assertFalse(city.bindFiniteRegionalLeatherSupplier(STORE,"warehouse"));
        assertTrue(city.bindFiniteRegionalLeatherSupplier(government,"warehouse"));
        assertFalse(city.bindFiniteRegionalLeatherSupplier(government,"different"));
        var target=new FoodEconomy.Position(POS.dimension(),10,64,0);
        assertNull(food.requestCitySupply("warehouse",government,target,leather,3,100));
        assertNull(food.quoteRegionalLeatherSupply("warehouse",STORE,target,3,100,id->true));
        assertNull(food.quoteRegionalLeatherSupply("warehouse",government,target,4,100,id->true));
        assertNull(food.quoteRegionalLeatherSupply("warehouse",government,target,3,0,id->true));
        var originalFood=copy(food);var originalCity=copy(city);
        var quote=food.quoteRegionalLeatherSupply("warehouse",government,target,3,100,driver::equals);
        assertNotNull(quote);assertEquals(originalFood.toJson(),food.toJson());
        assertNull(CitySupplyAdmission.reserveRegionalLeather(food,originalFood,city,originalCity,government,"warehouse",target,3,false,driver::equals));
        assertNull(CitySupplyAdmission.reserveRegionalLeather(food,originalFood,city,originalCity,government,"warehouse",target,3,true,id->false));
        var unbound=new CityLifeState();unbound.bind("a".repeat(64));
        unbound.registerFacility(government,"GOVERNMENT",0,1,"Regional receiving office");
        assertNull(CitySupplyAdmission.reserveRegionalLeather(food,originalFood,city,unbound,government,"warehouse",target,3,true,driver::equals));
        long total=city.totalGold()+food.totalMoney(),treasury=city.publicBalance(0);
        long businessCash=city.business(government).cash(),sourceMoney=food.business("warehouse").balance();
        long sourceGoods=food.totalCommodity(leather);
        var manifest=CitySupplyAdmission.reserveRegionalLeather(food,originalFood,city,originalCity,government,"warehouse",target,3,true,driver::equals);
        assertNotNull(manifest);assertTrue(manifest.regionalLeather());
        long price=manifest.payment();
        assertEquals(2,food.business("warehouse").stock().get(leather));
        assertNull(CitySupplyAdmission.reserveRegionalLeather(food,originalFood,city,originalCity,government,"warehouse",target,1,true,driver::equals));
        assertEquals(sourceGoods,food.totalCommodity(leather),"Reserved cargo remains under the original food owner");
        food.tick(1000,128,FoodEconomy.UNLOADED);
        assertNull(food.readyCitySupply(manifest.shipmentId()),"Default gate cannot fabricate a regional arrival");
        var gate=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView s){return true;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView s){return false;}
            public boolean customerPresent(UUID who,String b){return false;}
            public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
            public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
        };
        food.tick(1001,128,gate);food.tick(food.shipments().getFirst().dueAt(),128,gate);
        assertEquals(manifest,food.readyCitySupply(manifest.shipmentId()));
        var fixture=new Fixture(food,city,manifest);var sourceReady=copy(food);var receiverBefore=copy(city);
        assertEquals(WAIT_FOR_SOURCE_READY_SAVE,CitySupplyCoordinator.step(food,city,manifest,
                CitySupplyRecovery.Source.RESERVED,Optional.of(receiverBefore),FINITE,true).decision());
        assertEquals(BLOCKED,CitySupplyCoordinator.step(food,city,manifest,
                CitySupplyRecovery.Source.READY,Optional.of(receiverBefore),FINITE,false).decision());
        assertEquals(APPLY_RECEIVER,step(fixture,sourceReady,receiverBefore).decision());
        assertEquals(3,city.business(government).stock().get(good));
        assertEquals(treasury-price,city.publicBalance(0));
        assertEquals(businessCash,city.business(government).cash());
        assertEquals(sourceMoney,food.business("warehouse").balance());
        assertEquals(WAIT_FOR_RECEIVER_SAVE,step(fixture,sourceReady,receiverBefore).decision());
        var savedReceiver=copy(city);
        assertEquals(CityLifeState.FoodIntakeResult.ALREADY_ACCEPTED,
                city.settleFoodIntake(CitySupplyCoordinator.receipt(manifest),FINITE));
        assertEquals(CityLifeState.FoodIntakeResult.REJECTED,city.quoteFoodIntake(
                new CityLifeState.FoodIntakeReceipt(manifest.sequence()+1,"warehouse",government,good,1,1),FINITE));
        city.restock(government,2,CityLifeState.FoodSupplyAuthority.LEGACY_ABSTRACT);
        assertEquals(3,city.business(government).stock().get(good),"Legacy restock cannot create leather");
        var reopened=new Fixture(copy(sourceReady),copy(savedReceiver),manifest);
        assertEquals(ACKNOWLEDGE_SOURCE,step(reopened,sourceReady,savedReceiver).decision());
        assertEquals(sourceMoney+price,reopened.food.business("warehouse").balance());
        assertEquals(sourceGoods-3,reopened.food.totalCommodity(leather));
        assertEquals(total,reopened.city.totalGold()+reopened.food.totalMoney());
        assertEquals(WAIT_FOR_SOURCE_ACK_SAVE,step(reopened,sourceReady,savedReceiver).decision());
        var paid=copy(reopened.food);var complete=new Fixture(copy(paid),copy(savedReceiver),manifest);
        assertEquals(COMPLETE,step(complete,paid,savedReceiver).decision());
        assertEquals(COMPLETE,step(complete,paid,savedReceiver).decision());
        assertEquals(3,complete.city.business(government).stock().get(good));
        assertEquals(1,complete.food.completedDeliveries());
        assertEquals(total,complete.city.totalGold()+complete.food.totalMoney());

        // Domain-only release controls: native observations are declared,
        // not evidence that a Minecraft chunk was actually saved.
        var receipt=CitySupplyCoordinator.receipt(manifest);
        var location=new CityLifeState.Position(10,64,3);
        var locker=new UUID(0,123);
        var nativeBefore=new RegionalLeatherHandoff.Locker(locker,location,"a".repeat(64),government,null);
        var nativeAfter=new RegionalLeatherHandoff.Locker(locker,location,"a".repeat(64),government,receipt);
        var foreign=new RegionalLeatherHandoff.Locker(new UUID(0,124),location,"a".repeat(64),government,receipt);
        var oldCity=copy(complete.city);
        assertEquals(RegionalLeatherHandoff.Decision.BLOCKED,RegionalLeatherHandoff.step(complete.food,paid,complete.city,oldCity,
                manifest,nativeBefore,null,true).decision());
        assertEquals(RegionalLeatherHandoff.Decision.PREPARE_INTENT,RegionalLeatherHandoff.step(complete.food,paid,complete.city,oldCity,
                manifest,nativeBefore,nativeBefore,true).decision());
        assertEquals(RegionalLeatherHandoff.Decision.WAIT_INTENT_SAVE,RegionalLeatherHandoff.step(complete.food,paid,complete.city,oldCity,
                manifest,nativeBefore,nativeBefore,true).decision());
        var intentSaved=copy(complete.city);
        assertEquals(RegionalLeatherHandoff.Decision.APPLY_NATIVE,RegionalLeatherHandoff.step(complete.food,paid,complete.city,intentSaved,
                manifest,nativeBefore,nativeBefore,true).decision());
        assertEquals(RegionalLeatherHandoff.Decision.BLOCKED,RegionalLeatherHandoff.step(complete.food,paid,complete.city,intentSaved,
                manifest,nativeBefore,nativeAfter,true).decision());
        assertEquals(RegionalLeatherHandoff.Decision.BLOCKED,RegionalLeatherHandoff.step(complete.food,paid,complete.city,intentSaved,
                manifest,foreign,nativeAfter,true).decision());
        assertEquals(RegionalLeatherHandoff.Decision.WAIT_NATIVE_SAVE,RegionalLeatherHandoff.step(complete.food,paid,complete.city,intentSaved,
                manifest,nativeAfter,nativeBefore,true).decision());
        assertEquals(3,complete.city.business(government).stock().get(good));
        var reopenedCity=copy(intentSaved);
        assertEquals(RegionalLeatherHandoff.Decision.CLEAR_STAGED,RegionalLeatherHandoff.step(complete.food,paid,reopenedCity,intentSaved,
                manifest,nativeAfter,nativeAfter,true).decision());
        assertFalse(reopenedCity.business(government).stock().containsKey(good));
        assertEquals(RegionalLeatherHandoff.Decision.WAIT_CITY_SAVE,RegionalLeatherHandoff.step(complete.food,paid,reopenedCity,intentSaved,
                manifest,nativeAfter,nativeAfter,true).decision());
        assertNull(CitySupplyAdmission.reserveRegionalLeather(complete.food,paid,reopenedCity,intentSaved,government,"warehouse",target,1,true,driver::equals));
        var finalized=copy(reopenedCity);
        assertEquals(RegionalLeatherHandoff.Decision.COMPLETE,RegionalLeatherHandoff.step(complete.food,paid,reopenedCity,finalized,
                manifest,nativeAfter,nativeAfter,true).decision());
        assertEquals(RegionalLeatherHandoff.Decision.BLOCKED,RegionalLeatherHandoff.step(complete.food,paid,reopenedCity,finalized,
                manifest,nativeBefore,nativeBefore,true).decision());
        assertEquals(total,reopenedCity.totalGold()+complete.food.totalMoney());
        var next=CitySupplyAdmission.reserveRegionalLeather(complete.food,paid,reopenedCity,finalized,government,"warehouse",target,1,true,driver::equals);
        assertNotNull(next);assertTrue(next.sequence()>manifest.sequence());
    }
}
