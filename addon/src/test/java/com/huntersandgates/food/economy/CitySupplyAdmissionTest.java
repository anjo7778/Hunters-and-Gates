package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import static org.junit.jupiter.api.Assertions.*;

final class CitySupplyAdmissionTest {
    private static final String STORE="f/0/0/shop/0",SOURCE="warehouse",BREAD="minecraft:bread";
    private static final UUID DRIVER=new UUID(0,41);
    private static final FoodEconomy.Position POS=new FoodEconomy.Position("minecraft:overworld",0,64,0);
    private static final FoodEconomy.Position DOOR=new FoodEconomy.Position("minecraft:overworld",10,64,0);
    private static final CityLifeState.FoodSupplyAuthority FINITE=CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY;
    private record Fixture(FoodEconomy food,CityLifeState city){}
    private static Fixture fixture(){return fixture(BREAD,5);}
    private static Fixture fixture(String item,int quantity){
        var food=new FoodEconomy();food.addBusiness(SOURCE,FoodEconomy.BusinessKind.WAREHOUSE,"Warehouse",POS,100,128,0);
        food.addCitizen(DRIVER,"Driver",FoodEconomy.CitizenKind.CIVILIAN,POS,30);
        food.assignWorker(DRIVER,SOURCE,FoodEconomy.WorkerRole.DRIVER,0,0);
        food.importStock(SOURCE,item,quantity);food.tick(0,128,FoodEconomy.UNLOADED);
        var city=new CityLifeState();city.bind("a".repeat(64));city.registerFacility(STORE,"SHOP",0,0,"Market");
        assertTrue(city.bindFiniteFoodSupplier(STORE,SOURCE));
        return new Fixture(food,city);
    }
    private static FoodEconomy copy(FoodEconomy f){return FoodEconomy.fromJson(f.toJson());}
    private static CityLifeState copy(CityLifeState c){return CityLifeCodec.decode(CityLifeCodec.encode(c));}
    private static FoodEconomy.CitySupplyManifest reserve(Fixture f,FoodEconomy savedFood,CityLifeState savedCity){
        return CitySupplyAdmission.reserveNext(f.food,savedFood,f.city,savedCity,STORE,SOURCE,DOOR,true,DRIVER::equals);
    }

    @Test void invoiceCapLeavesQuotedFareAvailableAndSelectsAFundedPartialBatch(){
        var f=fixture(BREAD,8);long cash=f.city.business(STORE).cash();
        assertTrue(f.city.spendBusiness(CityLifeState.businessAccount(STORE),cash-15));
        long fare=4,budget=f.city.business(STORE).cash()-fare;
        String before=CityLifeCodec.encode(f.city);
        var manifest=CitySupplyAdmission.reserveNext(f.food,copy(f.food),f.city,copy(f.city),STORE,SOURCE,DOOR,true,DRIVER::equals,budget);
        assertNotNull(manifest);assertEquals(2,manifest.quantity());assertEquals(8,manifest.payment());
        assertTrue(manifest.payment()+fare<=f.city.business(STORE).cash());
        assertEquals(6,f.food.business(SOURCE).stock().get(BREAD));
        assertEquals(before,CityLifeCodec.encode(f.city),"Admission does not spend or create a second invoice escrow");
    }

    @Test void invoiceCapCannotBypassFundingOrCheckpointBarriers(){
        var f=fixture();var before=f.food.toJson();String cityBefore=CityLifeCodec.encode(f.city);
        for(long budget:new long[]{-1,0,3,CityLifeState.MAX_MONEY+1})
            assertNull(CitySupplyAdmission.reserveNext(f.food,copy(f.food),f.city,copy(f.city),STORE,SOURCE,DOOR,true,DRIVER::equals,budget));
        assertNull(CitySupplyAdmission.reserveNext(f.food,null,f.city,copy(f.city),STORE,SOURCE,DOOR,true,DRIVER::equals,20));
        assertNull(CitySupplyAdmission.reserveNext(f.food,copy(f.food),f.city,copy(f.city),STORE,SOURCE,DOOR,false,DRIVER::equals,20));
        assertEquals(before,f.food.toJson());assertEquals(cityBefore,CityLifeCodec.encode(f.city));
    }

    @Test void savedRetailerFundingLimitsReservationEvenWhenLiveCashIsHigher(){
        var f=fixture(BREAD,8);var savedFood=copy(f.food);var savedCity=copy(f.city);
        long unit=f.food.food(BREAD).wholesalePrice();
        long cash=savedCity.business(STORE).cash();
        assertTrue(savedCity.spendBusiness(CityLifeState.businessAccount(STORE),cash-(unit+1)));
        var liveBefore=CityLifeCodec.encode(f.city);var savedBefore=CityLifeCodec.encode(savedCity);
        var manifest=reserve(f,savedFood,savedCity);
        assertNotNull(manifest);assertEquals(1,manifest.quantity());assertEquals(unit,manifest.payment());
        assertEquals(7,f.food.business(SOURCE).stock().get(BREAD));
        assertEquals(liveBefore,CityLifeCodec.encode(f.city));
        assertEquals(savedBefore,CityLifeCodec.encode(savedCity));
    }

    @Test void unsavedRetailerFundingCannotReserveAnyOriginalCargo(){
        var f=fixture(BREAD,8);var savedFood=copy(f.food);var savedCity=copy(f.city);
        assertTrue(savedCity.spendBusiness(CityLifeState.businessAccount(STORE),savedCity.business(STORE).cash()));
        var foodBefore=f.food.toJson();var liveBefore=CityLifeCodec.encode(f.city);
        var savedBefore=CityLifeCodec.encode(savedCity);
        assertNull(reserve(f,savedFood,savedCity));
        assertEquals(foodBefore,f.food.toJson());
        assertEquals(liveBefore,CityLifeCodec.encode(f.city));
        assertEquals(savedBefore,CityLifeCodec.encode(savedCity));
        assertNull(f.food.pendingCitySupply(STORE));
        assertNotNull(reserve(f,savedFood,copy(f.city)),"The exact funded primary permits a later ordinary reservation");
    }

    @ParameterizedTest
    @EnumSource(value=CityLifeState.Good.class,names={"BREAD","APPLE","BAKED_POTATO","COOKED_BEEF"})
    void everyCityFoodUsesFiniteStockAndOrderedSavedReceipts(CityLifeState.Good good){
        var f=fixture(good.item(),8);var food=f.food;var city=f.city;
        var item=food.food(good.item());assertNotNull(item);assertTrue(item.edible());
        long price=8L*item.wholesalePrice(),money=food.totalMoney()+city.totalGold();
        long supplier=food.business(SOURCE).balance(),cash=city.business(STORE).cash();
        int stock=city.business(STORE).stock().get(good);
        long totalGoods=food.totalCommodity(good.item())+stock;
        var originalFood=food.toJson();var originalCity=CityLifeCodec.encode(city);
        var offer=food.quoteCitySupply(SOURCE,STORE,DOOR,good.item(),8,price,DRIVER::equals);
        assertNotNull(offer);assertEquals(price,offer.manifest().payment());
        assertEquals(originalFood,food.toJson());assertEquals(originalCity,CityLifeCodec.encode(city));
        var savedFood=copy(food);var savedCity=copy(city);
        var manifest=reserve(f,savedFood,savedCity);
        assertNotNull(manifest);assertEquals(good.item(),manifest.commodity());assertEquals(8,manifest.quantity());
        assertFalse(food.business(SOURCE).stock().containsKey(good.item()));
        assertEquals(totalGoods,food.totalCommodity(good.item())+city.business(STORE).stock().get(good));
        assertEquals(money,food.totalMoney()+city.totalGold());assertEquals(originalCity,CityLifeCodec.encode(city));
        var reserved=copy(food);
        assertEquals(CitySupplyRecovery.Source.RESERVED,reserved.citySupplyEvidence(manifest));
        food.tick(1,128,FoodEconomy.UNLOADED);
        assertNull(food.readyCitySupply(manifest.shipmentId()),"No city food may use the ordinary unloaded arrival gate");
        var gate=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView s){return true;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView s){return false;}
            public boolean customerPresent(UUID who,String b){return false;}
            public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
            public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
        };
        food.tick(2,128,gate);food.tick(food.shipments().getFirst().dueAt(),128,gate);
        assertEquals(CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_READY_SAVE,CitySupplyCoordinator.step(food,city,manifest,
                reserved.citySupplyEvidence(manifest),Optional.of(savedCity),FINITE,true).decision());
        assertEquals(originalCity,CityLifeCodec.encode(city));
        var ready=copy(food);
        assertEquals(CitySupplyRecovery.Decision.APPLY_RECEIVER,CitySupplyCoordinator.step(food,city,manifest,
                ready.citySupplyEvidence(manifest),Optional.of(savedCity),FINITE,true).decision());
        assertEquals(stock+8,city.business(STORE).stock().get(good));
        assertEquals(cash-price,city.business(STORE).cash());assertEquals(supplier,food.business(SOURCE).balance());
        assertEquals(CitySupplyRecovery.Decision.WAIT_FOR_RECEIVER_SAVE,CitySupplyCoordinator.step(food,city,manifest,
                ready.citySupplyEvidence(manifest),Optional.of(savedCity),FINITE,true).decision());
        var applied=copy(city);food=copy(ready);city=copy(applied);
        assertEquals(CitySupplyRecovery.Decision.ACKNOWLEDGE_SOURCE,CitySupplyCoordinator.step(food,city,manifest,
                ready.citySupplyEvidence(manifest),Optional.of(applied),FINITE,true).decision());
        assertEquals(supplier+price,food.business(SOURCE).balance());
        assertEquals(money,food.totalMoney()+city.totalGold());
        assertEquals(totalGoods,food.totalCommodity(good.item())+city.business(STORE).stock().get(good));
        assertEquals(CitySupplyRecovery.Decision.WAIT_FOR_SOURCE_ACK_SAVE,CitySupplyCoordinator.step(food,city,manifest,
                ready.citySupplyEvidence(manifest),Optional.of(applied),FINITE,true).decision());
        var paid=copy(food);food=copy(paid);city=copy(applied);
        var completedFood=food.toJson();var completedCity=CityLifeCodec.encode(city);
        assertEquals(CitySupplyRecovery.Decision.COMPLETE,CitySupplyCoordinator.step(food,city,manifest,
                paid.citySupplyEvidence(manifest),Optional.of(applied),FINITE,true).decision());
        assertFalse(food.acknowledgeDurableCitySupply(manifest));assertEquals(1,food.completedDeliveries());
        assertTrue(CitySupplyAdmission.previousComplete(food,paid,city,applied,STORE,SOURCE));
        assertEquals(completedFood,food.toJson());assertEquals(completedCity,CityLifeCodec.encode(city));
    }

    @Test void defaultAppleMetadataDoesNotNormalizeAnExistingSavedCatalog(){
        var baseline=new FoodEconomy();var apple=baseline.food("minecraft:apple");
        assertNotNull(apple);assertEquals(4,apple.nutrition());assertEquals(4,apple.wholesalePrice());
        assertEquals(0,baseline.totalCommodity(apple.id()));assertEquals(0,baseline.totalMoney());
        var legacy=fixture().food.toJson();legacy.getAsJsonObject("foods").remove(apple.id());
        var reopened=FoodEconomy.fromJson(legacy);
        assertNull(reopened.food(apple.id()));assertEquals(legacy,reopened.toJson(),
                "Independent checkpoint decoding must not manufacture new catalog evidence");
        var savedIdentity=new FoodCatalog.Food(apple.id(),"Existing apple",4,7,true,false);
        reopened.registerFood(savedIdentity);var exactSaved=reopened.toJson();
        var existing=copy(reopened);
        assertEquals(savedIdentity,existing.food(apple.id()));assertEquals(exactSaved,existing.toJson());
        assertThrows(IllegalArgumentException.class,()->existing.registerFood(apple));
        assertEquals(exactSaved,existing.toJson(),"A new default cannot silently reprice an existing catalog identity");
    }

    @Test void readOnlyQuoteAndPartialBatchUseOnlyExistingGoodsAndDriver(){
        var f=fixture();var food=f.food;var city=f.city;var savedFood=copy(food);var savedCity=copy(city);
        var originalFood=food.toJson();var originalCity=CityLifeCodec.encode(city);
        long price=5L*food.food(BREAD).wholesalePrice(),money=food.totalMoney()+city.totalGold();
        var offer=food.quoteCitySupply(SOURCE,STORE,DOOR,BREAD,5,price,DRIVER::equals);
        assertNotNull(offer);assertEquals(DRIVER,offer.driver());assertEquals(originalFood,food.toJson());
        assertNull(CitySupplyAdmission.reserveNext(food,savedFood,city,savedCity,STORE,SOURCE,DOOR,false,DRIVER::equals));
        assertNull(CitySupplyAdmission.reserveNext(food,savedFood,city,savedCity,STORE,SOURCE,DOOR,true,id->false));
        assertEquals(originalFood,food.toJson());assertEquals(originalCity,CityLifeCodec.encode(city));
        var newerPrimary=copy(savedFood);
        assertNotNull(newerPrimary.requestCitySupply(SOURCE,"f/0/0/shop/1",DOOR,BREAD,1,price));
        assertNull(reserve(f,newerPrimary,savedCity),"An allocated saved ID cannot be reused by a rolled-back live sequence");
        assertEquals(originalFood,food.toJson());
        var manifest=reserve(f,savedFood,savedCity);
        assertNotNull(manifest);assertEquals(BREAD,manifest.commodity());assertEquals(5,manifest.quantity());assertEquals(price,manifest.payment());
        assertEquals(5,food.totalCommodity(BREAD));assertFalse(food.business(SOURCE).stock().containsKey(BREAD));
        assertEquals(money,food.totalMoney()+city.totalGold());assertEquals(originalCity,CityLifeCodec.encode(city));
        assertEquals(manifest,food.pendingCitySupply(STORE));assertNull(reserve(f,savedFood,savedCity));
        assertNull(food.reserveCitySupply(offer,DRIVER::equals));
    }

    @Test void neitherUnsavedEnrollmentNorUnsavedFinalAcknowledgementAdmitsNextShipment(){
        var f=fixture();var food=f.food;var city=f.city;var savedFood=copy(food);
        var unbound=new CityLifeState();unbound.bind("a".repeat(64));unbound.registerFacility(STORE,"SHOP",0,0,"Market");
        assertNull(reserve(f,savedFood,unbound));
        var savedCity=copy(city);var manifest=reserve(f,savedFood,savedCity);assertNotNull(manifest);
        var gate=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView b){return true;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView s){return true;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView s){return false;}
            public boolean customerPresent(UUID who,String b){return false;}
            public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
            public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView s){return manifest.equals(m);}
        };
        food.tick(1,128,gate);food.tick(food.shipments().getFirst().dueAt(),128,gate);
        var ready=copy(food);
        assertEquals(CitySupplyRecovery.Decision.APPLY_RECEIVER,CitySupplyCoordinator.step(food,city,manifest,
                ready.citySupplyEvidence(manifest),Optional.of(savedCity),FINITE,true).decision());
        var applied=copy(city);
        assertEquals(CitySupplyRecovery.Decision.ACKNOWLEDGE_SOURCE,CitySupplyCoordinator.step(food,city,manifest,
                ready.citySupplyEvidence(manifest),Optional.of(applied),FINITE,true).decision());
        assertNull(food.pendingCitySupply(STORE));assertEquals(manifest,food.latestCitySupplyAcknowledgement(STORE));
        food.importStock(SOURCE,BREAD,5);
        assertNull(reserve(f,ready,applied),"The old saved ready cargo is still outstanding");
        var paid=copy(food);
        assertNull(reserve(f,paid,savedCity),"The old saved receiver has no paid receipt");
        assertTrue(CitySupplyAdmission.previousComplete(food,paid,city,applied,STORE,SOURCE));
        var next=reserve(f,paid,applied);assertNotNull(next);assertTrue(next.sequence()>manifest.sequence());
        assertEquals(manifest,food.latestCitySupplyAcknowledgement(STORE));
        assertEquals(next,food.pendingCitySupply(STORE));
    }
}
