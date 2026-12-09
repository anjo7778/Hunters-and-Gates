package com.huntersandgates.food.economy;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.FiniteGoodsSupplyCoordinator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.food.economy.CitySupplyRecovery.Decision.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual original Food and CityLife owners/serializers. Domain arrival gates
 * below are explicit fixtures, not proof of native navigation or file I/O. */
final class FoodFiniteGoodsSourceTest {
    private static final String SOURCE="paper_warehouse",SHOP="f/0/0/shop/0",OTHER="f/0/1/shop/0";
    private static final String PAPER="minecraft:paper",PLAN="a".repeat(64);
    private static final UUID DRIVER=new UUID(0,901);
    private static final FoodEconomy.Position START=new FoodEconomy.Position("minecraft:overworld",0,64,0);
    private static final FoodEconomy.Position DOOR=new FoodEconomy.Position("minecraft:overworld",300,64,0);
    private static final CityLifeState.FiniteGoodsSupplier SUPPLIER=FoodFiniteGoodsSource.supplier(SOURCE);
    private static final CityLifeState.FiniteGoodsAdmission ADMISSION=new CityLifeState.FiniteGoodsAdmission(
            PLAN,SHOP,CityLifeState.Good.PRESS_PAPER,SUPPLIER);

    private record Fixture(FoodEconomy food,CityLifeState city){}
    private static Fixture fixture(int quantity){
        var food=new FoodEconomy();
        food.registerFood(new FoodCatalog.Food(PAPER,"Printing paper",0,2,false,false));
        food.addBusiness(SOURCE,FoodEconomy.BusinessKind.WAREHOUSE,"Paper warehouse",START,1000,128,0);
        food.addCitizen(DRIVER,"Original food driver",FoodEconomy.CitizenKind.CIVILIAN,START,30);
        food.assignWorker(DRIVER,SOURCE,FoodEconomy.WorkerRole.DRIVER,0,0);
        if(quantity>0)assertTrue(food.importStock(SOURCE,PAPER,quantity));
        food.tick(0,128,FoodEconomy.UNLOADED);
        var city=new CityLifeState();city.bind(PLAN);
        city.registerFacility(SHOP,"SHOP",0,0,"Original shop");
        city.registerFacility(OTHER,"SHOP",0,1,"Other original shop");
        return new Fixture(food,city);
    }
    private static FoodEconomy copy(FoodEconomy food){return FoodEconomy.fromJson(food.toJson());}
    private static CityLifeState copy(CityLifeState city){return CityLifeCodec.decode(CityLifeCodec.encode(city));}
    private static FoodFiniteGoodsSource source(FoodEconomy food){
        return new FoodFiniteGoodsSource(food,SOURCE,id->SHOP.equals(id)||OTHER.equals(id)?DOOR:null,DRIVER::equals);
    }
    private static CityLifeState.FiniteGoodsIntakeReceipt reserve(Fixture fixture){
        return FiniteGoodsSupplyCoordinator.reserveNext(source(fixture.food),source(copy(fixture.food)),
                fixture.city,copy(fixture.city),ADMISSION,true);
    }
    private static void arrive(FoodEconomy food,FoodEconomy.CitySupplyManifest manifest){
        var gate=new FoodEconomy.WorkGate(){
            public boolean workAllowed(FoodEconomy.BusinessView business){return false;}
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){return true;}
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){return false;}
            public boolean customerPresent(UUID id,String business){return false;}
            public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView shipment){return manifest.equals(m);}
            public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest m,FoodEconomy.ShipmentView shipment){return manifest.equals(m);}
        };
        food.tick(food.now()+1,128,gate);
        var shipment=food.shipments().stream().filter(value->value.id().equals(manifest.shipmentId())).findFirst().orElseThrow();
        food.tick(shipment.dueAt(),128,gate);
        assertEquals(manifest,food.readyCitySupply(manifest.shipmentId()));
    }
    private static FiniteGoodsSupplyCoordinator.Result step(Fixture f,FoodEconomy savedFood,CityLifeState savedCity,
            CityLifeState.FiniteGoodsIntakeReceipt receipt){
        return FiniteGoodsSupplyCoordinator.step(source(f.food),source(savedFood),f.city,savedCity,receipt,ADMISSION,true);
    }

    @Test void originalGoodsInvoiceCapPreservesRoomForTheActualRoadFare(){
        var f=fixture(8);long cash=f.city.business(SHOP).cash();
        assertTrue(f.city.spendBusiness(CityLifeState.businessAccount(SHOP),cash-11));
        long fare=2,budget=f.city.business(SHOP).cash()-fare;String before=CityLifeCodec.encode(f.city);
        var receipt=FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),source(copy(f.food)),f.city,copy(f.city),ADMISSION,true,budget);
        assertNotNull(receipt);assertEquals(4,receipt.quantity());assertEquals(8,receipt.payment());
        assertTrue(receipt.payment()+fare<=f.city.business(SHOP).cash());
        assertEquals(4,f.food.business(SOURCE).stock().get(PAPER));assertEquals(before,CityLifeCodec.encode(f.city));
    }

    @Test void zeroInvalidOrUnavailableGoodsBudgetLeavesBothOriginalOwnersUntouched(){
        var f=fixture(8);var before=f.food.toJson();String cityBefore=CityLifeCodec.encode(f.city);
        for(long budget:new long[]{-1,0,1,CityLifeState.MAX_MONEY+1})
            assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),source(copy(f.food)),f.city,copy(f.city),ADMISSION,true,budget));
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),null,f.city,copy(f.city),ADMISSION,true,10));
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),source(copy(f.food)),f.city,copy(f.city),ADMISSION,false,10));
        assertEquals(before,f.food.toJson());assertEquals(cityBefore,CityLifeCodec.encode(f.city));
    }

    @Test void paperUsesOriginalStockDriverAndTwoOwnerReceiptBarriers(){
        var f=fixture(5);var adapter=source(f.food);var savedCity=copy(f.city);
        var originalFood=f.food.toJson();String originalCity=CityLifeCodec.encode(f.city);
        int initialCity=f.city.business(SHOP).stock().getOrDefault(CityLifeState.Good.PRESS_PAPER,0);
        long cash=f.city.business(SHOP).cash();
        var offer=adapter.quote(ADMISSION,5,cash);
        assertNotNull(offer);assertEquals(10,offer.payment());
        assertEquals(originalFood,f.food.toJson());assertEquals(originalCity,CityLifeCodec.encode(f.city));
        var receipt=reserve(f);assertEquals(offer,receipt);
        var manifest=adapter.manifest(receipt);assertNotNull(manifest);assertEquals(DOOR,manifest.position());
        assertEquals(receipt,adapter.pendingReceipt());assertNull(adapter.latestAcknowledgement());
        assertNull(f.food.pendingCitySupply(SHOP),"Food-only receivers cannot consume a paper manifest");
        assertEquals(0,f.food.business(SOURCE).stock().getOrDefault(PAPER,0));
        assertEquals(5,f.food.totalCommodity(PAPER));assertEquals(DRIVER,f.food.shipments().getFirst().courier());
        assertFalse(f.city.hasFiniteGoodsSupplier(SHOP,CityLifeState.Good.PRESS_PAPER,SUPPLIER));
        var reserved=copy(f.food);long total=f.food.totalMoney()+f.city.totalGold();
        assertEquals(WAIT_FOR_ARRIVAL,step(f,reserved,savedCity,receipt).decision());
        f.food.tick(1,128,FoodEconomy.UNLOADED);
        assertNull(f.food.readyCitySupply(manifest.shipmentId()),"Ordinary unloaded delivery cannot authorize a city goods arrival");
        arrive(f.food,manifest);
        long sourceCash=f.food.business(SOURCE).balance();
        assertEquals(WAIT_FOR_SOURCE_READY_SAVE,step(f,reserved,savedCity,receipt).decision());
        assertEquals(originalCity,CityLifeCodec.encode(f.city));
        var ready=copy(f.food);
        assertEquals(APPLY_RECEIVER,step(f,ready,savedCity,receipt).decision());
        assertEquals(initialCity+5,f.city.business(SHOP).stock().get(CityLifeState.Good.PRESS_PAPER));
        assertEquals(cash-10,f.city.business(SHOP).cash());
        assertEquals(sourceCash,f.food.business(SOURCE).balance(),"The invoice remains unpaid until the city receipt is independently saved");
        assertTrue(f.city.hasFiniteGoodsSupplier(SHOP,CityLifeState.Good.PRESS_PAPER,SUPPLIER));
        assertNull(f.city.business(SHOP).finiteFoodSupplier(),"Paper does not silently enroll the food domain");
        assertEquals(WAIT_FOR_RECEIVER_SAVE,step(f,ready,savedCity,receipt).decision());
        var applied=copy(f.city);
        assertEquals(ACKNOWLEDGE_SOURCE,step(f,ready,applied,receipt).decision());
        assertEquals(sourceCash+10,f.food.business(SOURCE).balance());
        assertEquals(total,f.food.totalMoney()+f.city.totalGold());
        assertEquals(initialCity+5,f.food.totalCommodity(PAPER)+f.city.business(SHOP).stock().get(CityLifeState.Good.PRESS_PAPER));
        assertEquals(WAIT_FOR_SOURCE_ACK_SAVE,step(f,ready,applied,receipt).decision());
        var paid=copy(f.food);
        assertEquals(COMPLETE,step(f,paid,applied,receipt).decision());
        assertTrue(FiniteGoodsSupplyCoordinator.previousComplete(source(f.food),source(paid),f.city,applied,ADMISSION));
        assertFalse(adapter.acknowledgeDurableIntake(receipt));assertEquals(1,f.food.completedDeliveries());
        assertNull(f.food.latestCitySupplyAcknowledgement(SHOP));
        var beforeReplay=f.food.toJson();String cityBeforeReplay=CityLifeCodec.encode(f.city);
        assertEquals(COMPLETE,step(f,paid,applied,receipt).decision());
        assertEquals(beforeReplay,f.food.toJson());assertEquals(cityBeforeReplay,CityLifeCodec.encode(f.city));
    }

    @Test void absentStockUnavailableDriverAndMissingMappingDoNotEnrollOrReserve(){
        var f=fixture(0);var before=f.food.toJson();String cityBefore=CityLifeCodec.encode(f.city);
        assertNull(reserve(f));assertEquals(before,f.food.toJson());assertEquals(cityBefore,CityLifeCodec.encode(f.city));
        assertTrue(f.food.importStock(SOURCE,PAPER,4));before=f.food.toJson();
        var absentDriver=new FoodFiniteGoodsSource(f.food,SOURCE,id->DOOR,id->false);
        assertNull(absentDriver.quote(ADMISSION,4,100));
        var noMapping=new FoodFiniteGoodsSource(f.food,SOURCE,id->null,DRIVER::equals);
        assertNull(noMapping.quote(ADMISSION,4,100));
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),source(copy(f.food)),f.city,copy(f.city),ADMISSION,false));
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),null,f.city,copy(f.city),ADMISSION,true));
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),source(copy(f.food)),f.city,null,ADMISSION,true));
        assertEquals(before,f.food.toJson());assertEquals(cityBefore,CityLifeCodec.encode(f.city));
        assertTrue(f.city.restock(SHOP,1),"Unavailable original cargo leaves the existing unbound restock policy alone");
        assertFalse(f.city.hasFiniteGoodsSupplier(SHOP,CityLifeState.Good.PRESS_PAPER,SUPPLIER));
    }

    @Test void allGoodsAndReceiversShareTheOriginalSupplierReservationAndSequence(){
        var f=fixture(16);int initialCity=f.city.business(SHOP).stock().getOrDefault(CityLifeState.Good.PRESS_PAPER,0);
        var receipt=reserve(f);assertNotNull(receipt);
        var other=new CityLifeState.FiniteGoodsAdmission(PLAN,OTHER,CityLifeState.Good.PRESS_PAPER,SUPPLIER);
        assertNull(source(f.food).quote(other,1,100));
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),source(copy(f.food)),f.city,copy(f.city),other,true));
        var manifest=source(f.food).manifest(receipt);arrive(f.food,manifest);
        var ready=copy(f.food);assertEquals(APPLY_RECEIVER,step(f,ready,copy(f.city),receipt).decision());
        var applied=copy(f.city);assertEquals(ACKNOWLEDGE_SOURCE,step(f,ready,applied,receipt).decision());
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),source(ready),f.city,applied,other,true),
                "The previous source acknowledgement must be saved even when the receiver changes");
        f.food.tick(f.food.now()+1,128,FoodEconomy.UNLOADED);
        var second=FiniteGoodsSupplyCoordinator.reserveNext(source(f.food),source(copy(f.food)),f.city,applied,other,true);
        assertNotNull(second);assertEquals(receipt.sequence()+1,second.sequence());assertEquals(OTHER,second.destination());
        assertEquals(receipt,source(f.food).latestAcknowledgement());assertEquals(second,source(f.food).pendingReceipt());
        assertEquals(initialCity+16,f.food.totalCommodity(PAPER)+f.city.business(SHOP).stock().getOrDefault(CityLifeState.Good.PRESS_PAPER,0));
    }

    @Test void savedCargoKeepsExactDestinationWhenLiveMappingChangesOrDisappears(){
        var f=fixture(5);var receipt=reserve(f);var original=source(f.food).manifest(receipt);
        var position=new AtomicReference<>(DOOR);
        var adapter=new FoodFiniteGoodsSource(f.food,SOURCE,id->position.get(),DRIVER::equals);
        position.set(new FoodEconomy.Position(DOOR.dimension(),700,64,0));
        assertEquals(original,adapter.manifest(receipt));assertEquals(CitySupplyRecovery.Source.RESERVED,adapter.evidence(receipt));
        position.set(null);assertEquals(original,adapter.manifest(receipt));
        arrive(f.food,original);assertEquals(CitySupplyRecovery.Source.READY,adapter.evidence(receipt));
        var ready=copy(f.food);assertEquals(APPLY_RECEIVER,step(f,ready,copy(f.city),receipt).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(f,ready,copy(f.city),receipt).decision());
        assertEquals(original,adapter.manifest(receipt));assertEquals(CitySupplyRecovery.Source.RETIRED,adapter.evidence(receipt));
        var reopened=new FoodFiniteGoodsSource(copy(f.food),SOURCE,id->null,id->false);
        assertEquals(original,reopened.manifest(receipt));assertEquals(CitySupplyRecovery.Source.RETIRED,reopened.evidence(receipt));
    }

    @Test void changedReceiptNamespaceQuantityPriceOrItemCannotConsumeOriginalCargo(){
        var f=fixture(5);var receipt=reserve(f);var adapter=source(f.food);var before=f.food.toJson();
        var foreign=new CityLifeState.FiniteGoodsSupplier(1,CityLifeState.FiniteGoodsOwner.MUNICIPAL_RECOVERY,SOURCE);
        var changes=java.util.List.of(
                new CityLifeState.FiniteGoodsIntakeReceipt(receipt.sequence(),foreign,SHOP,receipt.good(),5,10),
                new CityLifeState.FiniteGoodsIntakeReceipt(receipt.sequence(),SUPPLIER,SHOP,receipt.good(),4,8),
                new CityLifeState.FiniteGoodsIntakeReceipt(receipt.sequence(),SUPPLIER,SHOP,receipt.good(),5,9),
                new CityLifeState.FiniteGoodsIntakeReceipt(receipt.sequence(),SUPPLIER,OTHER,receipt.good(),5,10),
                new CityLifeState.FiniteGoodsIntakeReceipt(receipt.sequence(),SUPPLIER,SHOP,CityLifeState.Good.PRESS_BOOK,5,10));
        for(var changed:changes){
            assertNull(adapter.manifest(changed));assertEquals(CitySupplyRecovery.Source.CONFLICT,adapter.evidence(changed));
            assertFalse(adapter.reserve(changed));assertFalse(adapter.canAcknowledge(changed));assertFalse(adapter.acknowledgeDurableIntake(changed));
        }
        assertEquals(before,f.food.toJson());assertEquals(receipt,adapter.pendingReceipt());
    }

    @Test void exactFoodReceiptsRemainOutsideTheNonfoodAdapter(){
        var f=fixture(0);assertTrue(f.food.importStock(SOURCE,"minecraft:bread",5));
        assertTrue(f.city.bindFiniteFoodSupplier(SHOP,SOURCE));
        var manifest=f.food.requestCitySupply(SOURCE,SHOP,DOOR,"minecraft:bread",5,100);
        assertNotNull(manifest);assertNull(FoodFiniteGoodsSource.receipt(manifest));
        assertNull(source(f.food).pendingReceipt());assertNull(source(f.food).latestAcknowledgement());
        assertEquals(manifest,f.food.pendingCitySupply(SHOP));
        assertTrue(f.food.importStock(SOURCE,PAPER,5));
        assertNull(source(f.food).quote(ADMISSION,5,100),"One destination cannot simultaneously own food and paper reservations");
    }

    @Test void unboundProspectiveReceiptRequiresOriginalPriceAndCurrentMappedDestination(){
        var f=fixture(5);var adapter=source(f.food);var receipt=adapter.quote(ADMISSION,5,100);assertNotNull(receipt);
        assertEquals(CitySupplyRecovery.Source.NOT_RESERVED,adapter.evidence(receipt));assertNull(adapter.manifest(receipt));
        var wrongPrice=new CityLifeState.FiniteGoodsIntakeReceipt(receipt.sequence(),SUPPLIER,SHOP,receipt.good(),5,9);
        assertEquals(CitySupplyRecovery.Source.CONFLICT,adapter.evidence(wrongPrice));assertFalse(adapter.reserve(wrongPrice));
        var unmapped=new FoodFiniteGoodsSource(f.food,SOURCE,id->null,DRIVER::equals);
        assertEquals(CitySupplyRecovery.Source.CONFLICT,unmapped.evidence(receipt));assertFalse(unmapped.reserve(receipt));
        assertTrue(adapter.reserve(receipt));assertFalse(adapter.reserve(receipt));
    }

    @Test void factoryReordersRealCaneAndWarehouseCollectsPaperEvenWithALargeCuisineCatalog(){
        var f=fixture(0);var food=f.food;
        food.registerRecipe(new FoodCatalog.Recipe("minecraft:paper",Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY),
                Map.of("minecraft:sugar_cane",3),Map.of(PAPER,3),200,FoodEconomy.WorkerRole.PROCESSOR,0,0));
        var crowdedInputs=new LinkedHashMap<String,Integer>();
        for(String name:java.util.List.of("acacia_log","andesite","apple","bamboo","bamboo_planks","basalt","beef",
                "beetroot","birch_log","black_wool","blue_wool","bone","bone_meal","bread","brick","brown_mushroom",
                "carrot","chicken","clay_ball","coal","cobblestone","cod","cyan_wool","diamond","dirt",
                "dried_kelp","egg","emerald","feather","flint")){
            String item="minecraft:"+name;
            if(food.food(item)==null)food.registerFood(new FoodCatalog.Food(item,name,0,1,false,false));
            crowdedInputs.put(item,1);
        }
        food.registerRecipe(new FoodCatalog.Recipe("fixture:crowded_cuisine",Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY),
                crowdedInputs,Map.of("minecraft:bread",1),200,FoodEconomy.WorkerRole.CHEF,0,0));
        food.addBusiness("greenhouse",FoodEconomy.BusinessKind.GREENHOUSE,"Original greenhouse",START,1000,128,0);
        food.addBusiness("factory",FoodEconomy.BusinessKind.FOOD_FACTORY,"Original factory",
                new FoodEconomy.Position(START.dimension(),8,64,0),1000,128,0);
        for(var row:java.util.List.of(Map.entry("greenhouse",FoodEconomy.WorkerRole.DRIVER),
                Map.entry("factory",FoodEconomy.WorkerRole.DRIVER),Map.entry("factory",FoodEconomy.WorkerRole.PROCESSOR))){
            UUID worker=UUID.nameUUIDFromBytes((row.getKey()+row.getValue()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            food.addCitizen(worker,row.getKey()+" "+row.getValue(),FoodEconomy.CitizenKind.CIVILIAN,START,30);
            food.assignWorker(worker,row.getKey(),row.getValue(),0,0);
        }
        assertTrue(food.importStock("greenhouse","minecraft:sugar_cane",8));
        assertEquals(0,food.business("factory").stock().getOrDefault("minecraft:sugar_cane",0));
        assertEquals(0,food.totalCommodity(PAPER),"No opening paper or factory cane can satisfy this test");
        // Domain fixture: the native growth/workbench and physical movement
        // gates are separately exercised by the real world acceptance cases.
        for(int now=100;now<=2000;now+=100)food.tick(now,128,FoodEconomy.UNLOADED);
        assertEquals(3,food.business(SOURCE).stock().getOrDefault(PAPER,0),
                "Actual original greenhouse cargo must reach the factory and its output must reach the original warehouse");
        assertEquals(3,food.totalCommodity(PAPER));
        assertEquals(4,food.totalCommodity("minecraft:sugar_cane"),"The source retains four real seed/input cane");
        assertEquals(1,food.totalCommodity("minecraft:sugar"),"The other original processor job consumes the fourth exported cane");
        var receipt=reserve(f);assertNotNull(receipt);assertEquals(3,receipt.quantity());
        assertEquals(0,food.business(SOURCE).stock().getOrDefault(PAPER,0));
    }

    @Test void originalFactoryBooksRequireBothUpstreamPaperAndFiniteLeatherBeforeShopIntake(){
        var f=fixture(0);var food=f.food;String book="minecraft:book";
        food.registerFood(new FoodCatalog.Food(book,"Original book price",0,9,false,false));
        food.registerRecipe(new FoodCatalog.Recipe("minecraft:paper",Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY),
                Map.of("minecraft:sugar_cane",3),Map.of(PAPER,3),200,FoodEconomy.WorkerRole.PROCESSOR,0,0));
        food.registerRecipe(new FoodCatalog.Recipe("minecraft:book",Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY),
                Map.of(PAPER,3,"minecraft:leather",1),Map.of(book,1),200,FoodEconomy.WorkerRole.PROCESSOR,0,0));
        food.addBusiness("greenhouse",FoodEconomy.BusinessKind.GREENHOUSE,"Original greenhouse",START,1000,128,0);
        food.addBusiness("livestock",FoodEconomy.BusinessKind.LIVESTOCK,"Original livestock",START,1000,128,0);
        food.addBusiness("factory",FoodEconomy.BusinessKind.FOOD_FACTORY,"Original factory",
                new FoodEconomy.Position(START.dimension(),8,64,0),1000,128,0);
        for(var row:java.util.List.of(Map.entry("greenhouse",FoodEconomy.WorkerRole.DRIVER),
                Map.entry("livestock",FoodEconomy.WorkerRole.DRIVER),Map.entry("factory",FoodEconomy.WorkerRole.DRIVER),
                Map.entry("factory",FoodEconomy.WorkerRole.PROCESSOR))){
            UUID worker=UUID.nameUUIDFromBytes((row.getKey()+row.getValue()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            food.addCitizen(worker,row.getKey()+" "+row.getValue(),FoodEconomy.CitizenKind.CIVILIAN,START,30);
            food.assignWorker(worker,row.getKey(),row.getValue(),0,0);
        }
        // The original sugar recipe and warehouse paper demand compete for
        // this finite batch, so budget their real inputs as well as two books.
        assertTrue(food.importStock("greenhouse","minecraft:sugar_cane",32));
        for(int now=100;now<=2000;now+=100)food.tick(now,128,FoodEconomy.UNLOADED);
        assertEquals(0,food.totalCommodity(book),"Cane and paper alone never make a book");
        assertTrue(food.importStock("livestock","minecraft:leather",2));
        for(int now=2100;now<=6000;now+=100)food.tick(now,128,FoodEconomy.UNLOADED);
        assertEquals(2,food.business(SOURCE).stock().getOrDefault(book,0),
                ()->"Factory="+food.business("factory").stock()+" warehouse="+food.business(SOURCE).stock()+" cargo="+food.shipments());
        assertEquals(2,food.totalCommodity(book));assertEquals(0,food.totalCommodity("minecraft:leather"));
        assertEquals(9,copy(food).food(book).wholesalePrice(),"Original saved commodity pricing survives receipt checkpoints unchanged");
        var admission=new CityLifeState.FiniteGoodsAdmission(PLAN,SHOP,CityLifeState.Good.PRESS_BOOK,SUPPLIER);
        var receipt=FiniteGoodsSupplyCoordinator.reserveNext(source(food),source(copy(food)),f.city,copy(f.city),admission,true);
        assertNotNull(receipt);assertEquals(CityLifeState.Good.PRESS_BOOK,receipt.good());assertEquals(2,receipt.quantity());
        assertEquals(18,receipt.payment());
        arrive(food,source(food).manifest(receipt));var ready=copy(food);
        assertEquals(APPLY_RECEIVER,FiniteGoodsSupplyCoordinator.step(source(food),source(ready),f.city,copy(f.city),receipt,admission,true).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,FiniteGoodsSupplyCoordinator.step(source(food),source(ready),f.city,copy(f.city),receipt,admission,true).decision());
        assertTrue(f.city.hasFiniteGoodsSupplier(SHOP,CityLifeState.Good.PRESS_BOOK,SUPPLIER));
        assertFalse(f.city.hasFiniteGoodsSupplier(SHOP,CityLifeState.Good.PRESS_PAPER,SUPPLIER),
                "Delivered books do not disable the independent paper supply path");
    }
}
