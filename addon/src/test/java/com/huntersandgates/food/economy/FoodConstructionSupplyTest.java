package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.FiniteGoodsSupplyCoordinator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.food.economy.CitySupplyRecovery.Decision.*;
import static org.junit.jupiter.api.Assertions.*;

/** Original inventory/production/shipment/CityLife owners. The finite harvest
 * permits and declared arrival below are domain fixtures, not native evidence.
 * FoodBambooGameTests separately exercise real native growth and loot removal. */
final class FoodConstructionSupplyTest {
    private static final String SOURCE="construction_warehouse",GREENHOUSE="original_greenhouse",FACTORY="original_factory";
    private static final String WORKSHOP="f/0/1/workshop/0",SHOP="f/0/1/shop/0",PLAN="c".repeat(64);
    private static final String BAMBOO="minecraft:bamboo",STICK="minecraft:stick",GROW="huntersgates:native_crop/minecraft/bamboo";
    private static final UUID DRIVER=new UUID(0,940);
    private static final FoodEconomy.Position HOME=new FoodEconomy.Position("minecraft:overworld",0,64,0);
    private static final FoodEconomy.Position DOOR=new FoodEconomy.Position("minecraft:overworld",300,64,0);
    private static final CityLifeState.FiniteGoodsSupplier SUPPLIER=FoodFiniteGoodsSource.supplier(SOURCE);
    private static final CityLifeState.FiniteGoodsAdmission ADMISSION=new CityLifeState.FiniteGoodsAdmission(PLAN,WORKSHOP,CityLifeState.Good.STICK,SUPPLIER);

    @Test void originalBambooGrowthFactoryAndWarehouseSupplyRepeatedExactWorkshopBatches(){
        var food=new FoodEconomy();
        food.registerFood(new FoodCatalog.Food(BAMBOO,"Bamboo",0,2,false,false));
        food.registerFood(new FoodCatalog.Food(STICK,"Construction sticks",0,2,false,false));
        food.registerRecipe(new FoodCatalog.Recipe(GROW,Set.of(FoodEconomy.BusinessKind.GREENHOUSE),
                Map.of(BAMBOO,1),Map.of(BAMBOO,2),2000,FoodEconomy.WorkerRole.FARMER,0,0));
        food.registerRecipe(new FoodCatalog.Recipe("minecraft:stick_from_bamboo_item",Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY),
                Map.of(BAMBOO,2),Map.of(STICK,1),200,FoodEconomy.WorkerRole.PROCESSOR,0,0));
        food.addBusiness(SOURCE,FoodEconomy.BusinessKind.WAREHOUSE,"Construction warehouse",HOME,1000,256,0);
        food.addBusiness(FACTORY,FoodEconomy.BusinessKind.FOOD_FACTORY,"Original factory",new FoodEconomy.Position(HOME.dimension(),8,64,0),1000,256,0);
        food.addBusiness(GREENHOUSE,FoodEconomy.BusinessKind.GREENHOUSE,"Original greenhouse",new FoodEconomy.Position(HOME.dimension(),16,64,0),1000,256,0);
        worker(food,DRIVER,SOURCE,FoodEconomy.WorkerRole.DRIVER);
        for(var row:List.of(Map.entry(GREENHOUSE,FoodEconomy.WorkerRole.FARMER),Map.entry(GREENHOUSE,FoodEconomy.WorkerRole.DRIVER),
                Map.entry(FACTORY,FoodEconomy.WorkerRole.PROCESSOR),Map.entry(FACTORY,FoodEconomy.WorkerRole.DRIVER)))
            worker(food,UUID.nameUUIDFromBytes((row.getKey()+row.getValue()).getBytes(java.nio.charset.StandardCharsets.UTF_8)),row.getKey(),row.getValue());
        // The original founder has only its retained working inputs. No
        // finished stick or factory input is granted by the fixture.
        assertTrue(food.importStock(GREENHOUSE,BAMBOO,4));
        var permits=new AtomicInteger();var harvested=new AtomicInteger();
        var gate=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView business){return true;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){return false;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){return true;}
            public boolean customerPresent(UUID id,String business){return false;}
            public boolean commitProduction(FoodEconomy.BusinessView business,FoodCatalog.Recipe recipe){
                if(!recipe.id().equals(GROW))return recipe.id().equals("minecraft:stick_from_bamboo_item");
                if(permits.get()==0)return false;
                permits.decrementAndGet();harvested.incrementAndGet();return true;
            }
        };
        var city=new CityLifeState();city.bind(PLAN);city.registerFacility(WORKSHOP,"WORKSHOP",0,1,"Original engineering workshop");
        city.registerFacility(SHOP,"SHOP",0,1,"Original shop");
        advance(food,gate,2000);
        assertEquals(0,harvested.get());assertEquals(0,food.totalCommodity(STICK));
        assertNull(reserve(food,city));assertFalse(city.hasFiniteGoodsSupplier(WORKSHOP,CityLifeState.Good.STICK,SUPPLIER));
        permits.set(9);advance(food,gate,20000);
        assertEquals(9,harvested.get());assertEquals(0,permits.get());
        assertEquals(4,food.business(SOURCE).stock().getOrDefault(STICK,0),
                "Real original source/factory/warehouse flow: "+food.business(GREENHOUSE)+" "+food.business(FACTORY)+" "+food.shipments());
        assertEquals(4,food.totalCommodity(STICK));
        assertEquals(4,food.totalCommodity(BAMBOO));assertEquals(1,food.business(GREENHOUSE).activeJobs(),
                "The fifth original bamboo remains in its next finite input reservation");
        var wrongKind=new CityLifeState.FiniteGoodsAdmission(PLAN,SHOP,CityLifeState.Good.STICK,SUPPLIER);
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(food),source(copy(food)),city,copy(city),wrongKind,true),
                "A real SHOP cannot be used as an invented construction workshop");
        var first=reserve(food,city);assertNotNull(first);assertEquals(4,first.quantity());assertEquals(8,first.payment());
        complete(food,city,first);
        assertEquals(4,city.business(WORKSHOP).stock().get(CityLifeState.Good.STICK));
        assertTrue(city.hasFiniteGoodsSupplier(WORKSHOP,CityLifeState.Good.STICK,SUPPLIER));
        assertFalse(city.hasFiniteGoodsSupplier(WORKSHOP,CityLifeState.Good.IRON_INGOT,SUPPLIER));
        assertNull(city.business(WORKSHOP).finiteFoodSupplier());
        assertTrue(city.restock(WORKSHOP,1),"Unbound goods retain their existing policy independently");
        assertEquals(4,city.business(WORKSHOP).stock().get(CityLifeState.Good.STICK),
                "The first real stick intake disables abstract stick replenishment only");
        advance(food,gate,4000);
        assertEquals(9,harvested.get());assertEquals(0,food.totalCommodity(STICK));assertNull(reserve(food,city),
                "Time passing alone cannot supply a second batch without another observed native harvest");
        permits.set(8);advance(food,gate,18000);
        assertEquals(17,harvested.get());assertEquals(0,permits.get());
        assertEquals(4,food.business(SOURCE).stock().getOrDefault(STICK,0));
        // Both original persisted owners, including the exact first receipt,
        // must retain their identity before a later real reservation.
        food=copy(food);city=copy(city);
        var second=reserve(food,city);assertNotNull(second);assertEquals(4,second.quantity());
        assertTrue(second.sequence()>first.sequence(),"Construction shares the existing global shipment sequence");
        complete(food,city,second);
        assertEquals(8,city.business(WORKSHOP).stock().get(CityLifeState.Good.STICK));
        assertEquals(0,food.totalCommodity(STICK));assertEquals(second,source(food).latestAcknowledgement());
        assertEquals(second,city.latestFiniteGoodsIntake(SUPPLIER));
        assertTrue(FiniteGoodsSupplyCoordinator.previousComplete(source(food),source(copy(food)),city,copy(city),ADMISSION));
    }

    private static void worker(FoodEconomy food,UUID id,String business,FoodEconomy.WorkerRole role){
        food.addCitizen(id,business+" "+role,FoodEconomy.CitizenKind.CIVILIAN,HOME,30);food.assignWorker(id,business,role,0,0);
    }
    private static void advance(FoodEconomy food,FoodEconomy.WorkGate gate,int duration){
        long until=food.now()+duration;for(long now=food.now()+100;now<=until;now+=100)food.tick(now,128,gate);
    }
    private static FoodEconomy copy(FoodEconomy food){return FoodEconomy.fromJson(food.toJson());}
    private static CityLifeState copy(CityLifeState city){return CityLifeCodec.decode(CityLifeCodec.encode(city));}
    private static FoodFiniteGoodsSource source(FoodEconomy food){
        return new FoodFiniteGoodsSource(food,SOURCE,id->WORKSHOP.equals(id)||SHOP.equals(id)?DOOR:null,DRIVER::equals);
    }
    private static CityLifeState.FiniteGoodsIntakeReceipt reserve(FoodEconomy food,CityLifeState city){
        return FiniteGoodsSupplyCoordinator.reserveNext(source(food),source(copy(food)),city,copy(city),ADMISSION,true);
    }
    private static void complete(FoodEconomy food,CityLifeState city,CityLifeState.FiniteGoodsIntakeReceipt receipt){
        var manifest=source(food).manifest(receipt);assertNotNull(manifest);
        var arrival=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView business){return false;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){return true;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){return false;}
            public boolean customerPresent(UUID id,String business){return false;}
            public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest value,FoodEconomy.ShipmentView shipment){return manifest.equals(value);}
            public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest value,FoodEconomy.ShipmentView shipment){return manifest.equals(value);}
        };
        food.tick(food.now()+1,128,arrival);
        var shipment=food.shipments().stream().filter(value->value.id().equals(manifest.shipmentId())).findFirst().orElseThrow();
        food.tick(shipment.dueAt(),128,arrival);assertEquals(manifest,food.readyCitySupply(manifest.shipmentId()));
        var ready=copy(food);var before=copy(city);long money=food.totalMoney()+city.totalGold();
        assertEquals(APPLY_RECEIVER,FiniteGoodsSupplyCoordinator.step(source(food),source(ready),city,before,receipt,ADMISSION,true).decision());
        assertEquals(WAIT_FOR_RECEIVER_SAVE,FiniteGoodsSupplyCoordinator.step(source(food),source(ready),city,before,receipt,ADMISSION,true).decision());
        var applied=copy(city);
        assertEquals(ACKNOWLEDGE_SOURCE,FiniteGoodsSupplyCoordinator.step(source(food),source(ready),city,applied,receipt,ADMISSION,true).decision());
        assertEquals(WAIT_FOR_SOURCE_ACK_SAVE,FiniteGoodsSupplyCoordinator.step(source(food),source(ready),city,applied,receipt,ADMISSION,true).decision());
        assertEquals(COMPLETE,FiniteGoodsSupplyCoordinator.step(source(food),source(copy(food)),city,applied,receipt,ADMISSION,true).decision());
        assertEquals(money,food.totalMoney()+city.totalGold(),"Original invoice money moves once without a new cash owner");
    }
}
