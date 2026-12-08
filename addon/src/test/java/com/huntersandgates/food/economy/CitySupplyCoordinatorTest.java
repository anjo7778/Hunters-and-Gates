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
}
