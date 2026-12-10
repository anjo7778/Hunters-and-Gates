package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityLifeStateTest {
    @Test void supplierEnrollmentPreflightIsReadOnlyAndKeepsOneWayAuthority(){
        var city=populated();String shop="f/0/0/shop/0",supplier="warehouse:local";
        String before=CityLifeCodec.encode(city);long changes=city.changes();
        assertTrue(city.mayBindFiniteFoodSupplier(shop,supplier));
        assertFalse(city.mayBindFiniteFoodSupplier(shop,shop));
        assertFalse(city.mayBindFiniteFoodSupplier(shop,""));
        assertFalse(city.mayBindFiniteFoodSupplier("missing",supplier));
        assertFalse(city.mayBindFiniteFoodSupplier("f/0/0/hospital/0",supplier));
        assertEquals(before,CityLifeCodec.encode(city));assertEquals(changes,city.changes());
        city.property(shop).locked=true;assertFalse(city.mayBindFiniteFoodSupplier(shop,supplier));
        city.property(shop).locked=false;assertTrue(city.bindFiniteFoodSupplier(shop,supplier));
        city.property(shop).locked=true;String bound=CityLifeCodec.encode(city);changes=city.changes();
        assertTrue(city.mayBindFiniteFoodSupplier(shop,supplier),"An outage must allow the original binding's save retry");
        assertTrue(city.bindFiniteFoodSupplier(shop,supplier));
        assertFalse(city.mayBindFiniteFoodSupplier(shop,"warehouse:other"));
        assertEquals(bound,CityLifeCodec.encode(city));assertEquals(changes,city.changes());
    }
    private static CityLifeState populated(){
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        for(int n=0;n<4;n++)state.registerFacility("f/0/0/house/"+n,"HOUSE",0,0,(n+1)+" Cedar Avenue");
        state.registerFacility("f/0/0/shop/0","SHOP",0,0,"20 Cedar Avenue");
        state.registerFacility("f/0/0/hospital/0","HOSPITAL",0,0,"22 Cedar Avenue");
        state.registerFacility("f/0/0/training_center/0","TRAINING_CENTER",0,0,"24 Cedar Avenue");
        assertFalse(state.civilians().isEmpty());return state;
    }
    @Test void automaticHouseholdsHaveIndependentCivilianIdentityAndConservedCapital(){
        var state=populated();assertEquals(1_000_000,state.initialCapital());assertEquals(state.initialCapital(),state.totalGold());
        assertTrue(state.civilians().stream().allMatch(c->c.adultAge()>=18&&c.home()!=null&&c.household()!=null));
        for(var household:state.households())for(UUID id:household.members())assertEquals(household.id(),state.civilian(id).household());
        assertEquals(state.households().size()*2,state.civilians().size());
        assertFalse(state.bind("b".repeat(64)),"Changed physical plan cannot silently move occupants or deeds");
    }
    @Test void repeatedCommissioningCannotMintCapitalOrRerollPeople(){
        var state=populated();String before=CityLifeCodec.encode(state);long total=state.totalGold();
        assertFalse(state.registerFacility("f/0/0/shop/0","SHOP",0,0,"20 Cedar Avenue"));
        assertEquals(before,CityLifeCodec.encode(state));assertEquals(total,state.totalGold());
        assertThrows(IllegalArgumentException.class,()->state.registerFacility("f/0/0/shop/0","SHOP",1,0,"20 Cedar Avenue"));
    }
    @Test void wagesRequireActualWorkAndCannotReplayOnSameOrOlderCycle(){
        var state=populated();var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(person.id(),"f/0/0/shop/0"));long start=person.gold();long total=state.totalGold();
        assertFalse(state.payWork(person.id(),5));person.routine=Routine.WORKING;
        assertTrue(state.payWork(person.id(),5));assertEquals(start+30,person.gold());
        assertFalse(state.payWork(person.id(),5));assertFalse(state.payWork(person.id(),4));assertEquals(total,state.totalGold());
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));assertFalse(restored.payWork(person.id(),5));assertEquals(total,restored.totalGold());
    }
    @Test void unfundedAttemptCannotSupplyAProductionWageReceiptOrReplayAfterReload(){
        var state=populated();var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(person.id(),"f/0/0/shop/0"));person.routine=Routine.WORKING;
        var employer=state.business(person.workplace());long total=state.totalGold();
        // Explicit finance input: the employer's original capital is held in
        // the same existing treasury, never erased or added to a second wallet.
        state.publicFunds.put(0,state.publicBalance(0)+employer.cash);employer.cash=0;
        assertFalse(state.payWork(person.id(),5));assertEquals(5,person.lastPaidCycle);
        assertNull(person.lastWageCycle);assertFalse(state.hasFundedWork(person.id(),5));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertFalse(restored.hasFundedWork(person.id(),5));assertFalse(restored.payWork(person.id(),5));
        assertEquals(total,restored.totalGold());
        var company=restored.business(person.workplace());
        restored.publicFunds.put(0,restored.publicBalance(0)-30);company.cash=30;
        assertTrue(restored.payWork(person.id(),6));assertTrue(restored.hasFundedWork(person.id(),6));
        assertFalse(restored.hasFundedWork(person.id(),5));assertFalse(restored.payWork(person.id(),6));
        assertEquals(total,restored.totalGold());
    }
    @Test void aPreviousWageCannotQualifyAFailedCurrentCycle(){
        var state=populated();var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(person.id(),"f/0/0/shop/0"));person.routine=Routine.WORKING;
        assertTrue(state.payWork(person.id(),5));assertTrue(state.hasFundedWork(person.id(),5));
        var employer=state.business(person.workplace());long total=state.totalGold();
        state.publicFunds.put(0,state.publicBalance(0)+employer.cash);employer.cash=0;
        assertFalse(state.payWork(person.id(),6));assertEquals(Long.valueOf(5),person.lastWageCycle);
        assertFalse(state.hasFundedWork(person.id(),6));assertFalse(state.hasFundedWork(person.id(),5));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertFalse(restored.hasFundedWork(person.id(),6));assertEquals(total,restored.totalGold());
    }
    @Test void legacyWageAttemptShapeLoadsWithoutInventingSuccessOrPayingTwice(){
        var state=populated();var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(person.id(),"f/0/0/shop/0"));person.routine=Routine.WORKING;
        assertTrue(state.payWork(person.id(),5));long total=state.totalGold();
        var legacy=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        for(var raw:legacy.getAsJsonArray("civilians"))raw.getAsJsonObject().remove("lastWageCycle");
        var restored=CityLifeCodec.decode(legacy.toString());
        assertFalse(restored.hasFundedWork(person.id(),5));assertFalse(restored.payWork(person.id(),5));
        assertEquals(person.gold(),restored.civilian(person.id()).gold());assertEquals(total,restored.totalGold());
        assertTrue(restored.payWork(person.id(),6));assertTrue(restored.hasFundedWork(person.id(),6));
        assertEquals(total,restored.totalGold());
    }
    @Test void malformedOrFutureSuccessfulWageReceiptsAreQuarantined(){
        var state=populated();var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(person.id(),"f/0/0/shop/0"));person.routine=Routine.WORKING;assertTrue(state.payWork(person.id(),5));
        for(String invalid:List.of("-1","6","1.5","true","null")){
            var value=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
            var row=value.getAsJsonArray("civilians").asList().stream().map(e->e.getAsJsonObject())
                    .filter(e->e.get("id").getAsString().equals(person.id().toString())).findFirst().orElseThrow();
            row.add("lastWageCycle",JsonParser.parseString(invalid));
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(value.toString()),invalid);
        }
    }
    @Test void printSuppliesUseOnlyFundedShopStockAndConserveBothWalletPaths(){
        var state=populated();String shop="f/0/0/shop/0",restaurant="f/0/0/restaurant/0";
        state.registerFacility(restaurant,"RESTAURANT",0,0,"Dining hall");
        long before=state.totalGold();
        assertEquals(-1,state.pressSupplyQuote(shop,Good.PRESS_PAPER,false,false));
        assertTrue(state.restock(shop,10));assertTrue(state.restock(restaurant,10));
        assertEquals(before,state.totalGold());assertFalse(state.restock(shop,10));
        assertTrue(state.business(restaurant).stock().keySet().stream().noneMatch(Good::pressSupply));
        var stock=state.business(shop).stock();
        long cost=state.pressSupplyQuote(shop,Good.PRESS_BOOK,false,false);
        assertEquals(8,cost);
        assertFalse(state.commitPressSupply(shop,Good.PRESS_BOOK,false,false,cost+1));
        assertTrue(state.commitPressSupply(shop,Good.PRESS_BOOK,false,false,cost));
        assertEquals(before+cost,state.totalGold());
        assertEquals(cost,state.externalInflow());
        assertEquals(stock.get(Good.PRESS_BOOK)-1,state.business(shop).stock().get(Good.PRESS_BOOK));
        assertEquals(stock.get(Good.PRESS_INK)-1,state.business(shop).stock().get(Good.PRESS_INK));
        long publicBefore=state.publicBalance(0),cityBefore=state.totalGold();
        long display=state.pressSupplyQuote(shop,Good.PRESS_MAP,true,true);
        assertEquals(16,display);
        assertTrue(state.commitPressSupply(shop,Good.PRESS_MAP,true,true,display));
        assertEquals(cityBefore,state.totalGold());assertEquals(publicBefore-display,state.publicBalance(0));
        assertEquals(stock.get(Good.PRESS_FRAME)-1,state.business(shop).stock().get(Good.PRESS_FRAME));
        assertEquals(-1,state.pressSupplyQuote(restaurant,Good.PRESS_MAP,true,true));
        assertEquals(-1,state.pressSupplyQuote(shop,Good.BREAD,false,false));
        assertEquals(CityLifeCodec.encode(state),CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(state))));
    }
    @Test void savedFiniteSupplierCannotFallBackOrRebindAfterReopen(){
        var state=populated();String shop="f/0/0/shop/0",workshop="f/0/0/workshop/0";
        state.registerFacility(workshop,"WORKSHOP",0,0,"Workshop");
        var business=state.business(shop);var original=business.stock();
        long money=state.totalGold(),cash=business.cash();
        assertFalse(state.bindFiniteFoodSupplier(workshop,"warehouse:north"));
        assertFalse(state.bindFiniteFoodSupplier(shop,shop));
        assertTrue(state.bindFiniteFoodSupplier(shop,"warehouse:north"));
        assertTrue(state.bindFiniteFoodSupplier(shop,"warehouse:north"));
        assertFalse(state.bindFiniteFoodSupplier(shop,"warehouse:other"));
        assertEquals(original,business.stock());assertEquals(cash,business.cash());
        assertEquals(money,state.totalGold());
        var saved=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(saved.hasFiniteFoodSupplier(shop,"warehouse:north"));
        assertFalse(saved.hasFiniteFoodSupplier(shop,"warehouse:other"));
        var before=saved.business(shop).stock();
        // The ordinary scheduler still calls the legacy overload: the saved
        // enrollment, not a runtime argument or supplier health, owns it.
        assertTrue(saved.restock(shop,10));
        for(var good:Good.values())if(good.foodSupply())
            assertEquals(before.get(good),saved.business(shop).stock().get(good));
        assertEquals(8,saved.business(shop).stock().get(Good.PRESS_PAPER));
        assertEquals(money,saved.totalGold());
        var wrong=new FoodIntakeReceipt(1,"warehouse:other",shop,Good.BREAD,5,15);
        var right=new FoodIntakeReceipt(1,"warehouse:north",shop,Good.BREAD,5,15);
        var unchanged=CityLifeCodec.encode(saved);
        assertEquals(FoodIntakeResult.REJECTED,saved.settleFoodIntake(wrong,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(unchanged,CityLifeCodec.encode(saved));
        assertEquals(FoodIntakeResult.ACCEPTED,saved.settleFoodIntake(right,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(before.get(Good.BREAD)+5,saved.business(shop).stock().get(Good.BREAD));
        var after=CityLifeCodec.decode(CityLifeCodec.encode(saved));
        assertTrue(after.hasFiniteFoodSupplier(shop,"warehouse:north"));
        assertFalse(after.bindFiniteFoodSupplier(shop,"warehouse:other"));
        assertEquals(FoodIntakeResult.ALREADY_ACCEPTED,after.settleFoodIntake(right,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        var malformed=JsonParser.parseString(CityLifeCodec.encode(after)).getAsJsonObject();
        for(var raw:malformed.getAsJsonArray("businesses"))if(raw.getAsJsonObject().get("facility").getAsString().equals(shop))
            raw.getAsJsonObject().addProperty("finiteFoodSupplier","warehouse:other");
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(malformed.toString()));
    }

    @Test void finiteFoodSupplyPolicyNeverCreatesFoodOrChargesForIt(){
        var state=populated();String shop="f/0/0/shop/0",restaurant="f/0/0/restaurant/0",workshop="f/0/0/workshop/0";
        state.registerFacility(restaurant,"RESTAURANT",0,0,"Dining hall");
        state.registerFacility(workshop,"WORKSHOP",0,0,"Workshop");
        var retailer=state.business(shop);var dining=state.business(restaurant);var smith=state.business(workshop);
        var originalStock=retailer.stock();var originalDining=dining.stock();
        long total=state.totalGold(),cash=retailer.cash(),restaurantCash=dining.cash(),treasury=state.publicBalance(0);
        assertTrue(state.restock(shop,10,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        long printingCost=0;
        for(var good:Good.values()){
            if(good.foodSupply())assertEquals(originalStock.get(good),retailer.stock().get(good));
            if(good.pressSupply()){
                assertEquals(8,retailer.stock().get(good));
                printingCost+=8*good.supplierPrice();
            }
        }
        assertEquals(cash-printingCost,retailer.cash());
        assertEquals(treasury+printingCost,state.publicBalance(0));
        assertFalse(state.restock(restaurant,10,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(originalDining,dining.stock());assertEquals(restaurantCash,dining.cash());
        assertTrue(state.restock(workshop,10,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(8,smith.stock().get(Good.IRON_INGOT));assertEquals(8,smith.stock().get(Good.STICK));
        assertEquals(total,state.totalGold());
        var reopened=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertFalse(reopened.restock(shop,10));assertFalse(reopened.restock(restaurant,10));
        assertFalse(reopened.restock(workshop,10));assertEquals(total,reopened.totalGold());
        // The existing stock and checkpoint remain unchanged across a save.
        assertEquals(retailer.stock(),reopened.business(shop).stock());
        assertEquals(originalDining,reopened.business(restaurant).stock());
        assertFalse(reopened.restock(restaurant,11,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(originalDining,reopened.business(restaurant).stock());
    }
    @Test void finiteFoodDemandIsBoundedReadOnlyAndDoesNotOrderDuringPublicRepair(){
        var state=populated();String shop="f/0/0/shop/0",workshop="f/0/0/workshop/0";
        state.registerFacility(workshop,"WORKSHOP",0,0,"Workshop");
        var business=state.business(shop);
        business.stock.put(Good.BREAD,0);business.stock.put(Good.APPLE,31);
        business.stock.put(Good.BAKED_POTATO,32);business.stock.put(Good.COOKED_BEEF,29);
        String before=CityLifeCodec.encode(state);
        assertEquals(java.util.Map.of(Good.BREAD,8,Good.APPLE,1,Good.COOKED_BEEF,3),state.foodSupplyDemand(shop));
        assertTrue(state.foodSupplyDemand(workshop).isEmpty());assertTrue(state.foodSupplyDemand("missing").isEmpty());
        assertEquals(before,CityLifeCodec.encode(state));
        var job=new RepairJob(UUID.randomUUID(),shop,List.of(new RepairBlock(new Position(5,80,9),"minecraft:bricks",java.util.Map.of())),1);
        state.repairs.put(job.id,job);
        assertTrue(state.foodSupplyDemand(shop).isEmpty());
        job.cursor=1;
        assertEquals(8,state.foodSupplyDemand(shop).get(Good.BREAD));
        // Explicit fixture transfer of company funds, rather than destroying money.
        state.publicFunds.put(0,state.publicBalance(0)+business.cash);business.cash=0;
        assertTrue(state.foodSupplyDemand(shop).isEmpty());
    }
    @Test void finiteFoodIntakeSettlesStockAndPaymentOnceAcrossSave(){
        var state=populated();String shop="f/0/0/shop/0",restaurant="f/0/0/restaurant/0";
        state.registerFacility(restaurant,"RESTAURANT",0,0,"Dining hall");
        var business=state.business(shop);business.stock.put(Good.BREAD,27);
        long total=state.totalGold(),cash=business.cash(),treasury=state.publicBalance(0),outflow=state.externalOutflow();
        var receipt=new FoodIntakeReceipt(17,"warehouse:north",shop,Good.BREAD,5,15);
        String before=CityLifeCodec.encode(state);
        assertEquals(FoodIntakeResult.REJECTED,state.settleFoodIntake(receipt,FoodSupplyAuthority.LEGACY_ABSTRACT));
        assertEquals(before,CityLifeCodec.encode(state));
        assertEquals(FoodIntakeResult.ACCEPTED,state.settleFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(32,business.stock().get(Good.BREAD));assertEquals(cash-15,business.cash());
        assertEquals(treasury,state.publicBalance(0));assertEquals(outflow+15,state.externalOutflow());assertEquals(total-15,state.totalGold());
        assertEquals(receipt,business.lastFoodIntake());
        String saved=CityLifeCodec.encode(state);
        var reopened=CityLifeCodec.decode(saved);
        assertEquals(saved,CityLifeCodec.encode(reopened));
        assertEquals(FoodIntakeResult.ALREADY_ACCEPTED,reopened.settleFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(FoodIntakeResult.REJECTED,reopened.settleFoodIntake(new FoodIntakeReceipt(17,"warehouse:north",restaurant,Good.BREAD,5,15),FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(FoodIntakeResult.REJECTED,reopened.settleFoodIntake(new FoodIntakeReceipt(17,"warehouse:other",shop,Good.BREAD,5,15),FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(saved,CityLifeCodec.encode(reopened));
        var later=new FoodIntakeReceipt(20,"warehouse:north",shop,Good.APPLE,2,4);
        assertEquals(FoodIntakeResult.ACCEPTED,reopened.settleFoodIntake(later,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(FoodIntakeResult.REJECTED,reopened.settleFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(later,reopened.business(shop).lastFoodIntake());assertEquals(outflow+19,reopened.externalOutflow());
        var invalid=JsonParser.parseString(saved).getAsJsonObject();
        for(var raw:invalid.getAsJsonArray("businesses")){
            var row=raw.getAsJsonObject();
            if(row.has("lastFoodIntake"))row.getAsJsonObject("lastFoodIntake").addProperty("destination",restaurant);
        }
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(invalid.toString()));
    }
    @Test void finiteFoodIntakeRejectsFullUnfundedOrRepairHeldDestinationWithoutConsumption(){
        var state=populated();String shop="f/0/0/shop/0";var business=state.business(shop);
        var receipt=new FoodIntakeReceipt(1,"warehouse:north",shop,Good.BREAD,8,24);
        business.stock.put(Good.BREAD,25);String before=CityLifeCodec.encode(state);
        assertEquals(FoodIntakeResult.REJECTED,state.settleFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(before,CityLifeCodec.encode(state));
        business.stock.put(Good.BREAD,24);
        var job=new RepairJob(UUID.randomUUID(),shop,List.of(new RepairBlock(new Position(5,80,9),"minecraft:bricks",java.util.Map.of())),1);
        state.repairs.put(job.id,job);before=CityLifeCodec.encode(state);
        assertEquals(FoodIntakeResult.REJECTED,state.settleFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(before,CityLifeCodec.encode(state));job.cursor=1;
        long cash=business.cash();state.publicFunds.put(0,state.publicBalance(0)+cash);business.cash=0;
        before=CityLifeCodec.encode(state);
        assertEquals(FoodIntakeResult.REJECTED,state.settleFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(before,CityLifeCodec.encode(state));assertNull(business.lastFoodIntake());
        state.publicFunds.put(0,state.publicBalance(0)-cash);business.cash=cash;
        assertEquals(FoodIntakeResult.ACCEPTED,state.settleFoodIntake(receipt,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        assertEquals(32,business.stock().get(Good.BREAD));assertEquals(receipt,business.lastFoodIntake());
        assertThrows(IllegalArgumentException.class,()->new FoodIntakeReceipt(2,"warehouse:north",shop,Good.PRESS_PAPER,1,1));
        assertThrows(IllegalArgumentException.class,()->new FoodIntakeReceipt(2,"warehouse:north",shop,Good.BREAD,9,1));
    }
    @Test void realConsumerPurchasePaysBusinessOncePerDay(){
        var state=populated();var person=state.civilians().iterator().next();long total=state.totalGold();long buyer=person.gold();
        var shop=state.business("f/0/0/shop/0");long business=shop.cash();
        var stock=shop.stock();
        assertTrue(state.purchaseNecessities(person.id(),"f/0/0/shop/0",10));
        assertFalse(state.purchaseNecessities(person.id(),"f/0/0/shop/0",10));
        assertFalse(state.purchaseNecessities(person.id(),"f/0/0/hospital/0",11));
        assertEquals(buyer-8,person.gold());assertEquals(business+8,state.business("f/0/0/shop/0").cash());assertEquals(total,state.totalGold());
        assertEquals(stock.get(Good.BREAD)-2,shop.stock().get(Good.BREAD).intValue());
        for(var entry:stock.entrySet())if(entry.getKey()!=Good.BREAD)assertEquals(entry.getValue(),shop.stock().get(entry.getKey()));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(shop.stock(),restored.business("f/0/0/shop/0").stock());
        assertFalse(restored.purchaseNecessities(person.id(),"f/0/0/shop/0",10));
    }
    @Test void civilianBasketShortageDoesNotConsumePartialStockOrDailyReceipt(){
        var state=populated();String id="f/0/0/shop/0";
        var person=state.civilians().iterator().next();var shop=state.business(id);
        // Declared depleted food inventory: a single bread, one apple and no potato.
        shop.stock.put(Good.BREAD,1);shop.stock.put(Good.APPLE,1);shop.stock.put(Good.BAKED_POTATO,0);
        var stock=shop.stock();long total=state.totalGold(),wallet=person.gold(),cash=shop.cash(),sales=shop.totalSales();
        String before=CityLifeCodec.encode(state);
        assertFalse(state.canPurchaseNecessities(person.id(),id,10));
        assertFalse(state.purchaseNecessities(person.id(),id,10));
        assertEquals(before,CityLifeCodec.encode(state));
        assertEquals(stock,shop.stock());assertEquals(wallet,person.gold());assertEquals(cash,shop.cash());assertEquals(sales,shop.totalSales());
        var restored=CityLifeCodec.decode(before);var original=restored.business(id);
        assertFalse(restored.purchaseNecessities(person.id(),id,10));
        assertTrue(restored.restock(id,10));assertFalse(restored.restock(id,10));
        var restocked=original.stock();long fundedCash=original.cash();
        String stocked=CityLifeCodec.encode(restored);
        assertTrue(restored.canPurchaseNecessities(person.id(),id,10));
        assertEquals(stocked,CityLifeCodec.encode(restored),"Offer lookup cannot reserve food or settle payment");
        assertTrue(restored.purchaseNecessities(person.id(),id,10));
        assertEquals(restocked.get(Good.BREAD)-2,original.stock().get(Good.BREAD).intValue());
        assertEquals(wallet-8,restored.civilian(person.id()).gold());assertEquals(fundedCash+8,original.cash());
        assertEquals(sales+8,original.totalSales());assertEquals(total,restored.totalGold());
        assertFalse(restored.purchaseNecessities(person.id(),id,10));
    }
    @Test void civilianBasketUsesExactAlternativeAndPreservesOtherGoods(){
        var state=populated();String id="f/0/0/shop/0";var shop=state.business(id);
        var person=state.civilians().iterator().next();
        shop.stock.put(Good.BREAD,1);shop.stock.put(Good.APPLE,1);shop.stock.put(Good.BAKED_POTATO,1);
        var stock=shop.stock();long money=state.totalGold(),wallet=person.gold(),cash=shop.cash();
        assertTrue(state.purchaseNecessities(person.id(),id,10));
        assertEquals(0,shop.stock().get(Good.APPLE).intValue());assertEquals(0,shop.stock().get(Good.BAKED_POTATO).intValue());
        for(var entry:stock.entrySet())if(entry.getKey()!=Good.APPLE&&entry.getKey()!=Good.BAKED_POTATO)
            assertEquals(entry.getValue(),shop.stock().get(entry.getKey()));
        assertEquals(wallet-8,person.gold());assertEquals(cash+8,shop.cash());assertEquals(money,state.totalGold());
        String after=CityLifeCodec.encode(state);
        assertFalse(state.purchaseNecessities(person.id(),id,11));assertEquals(after,CityLifeCodec.encode(state));
    }
    @Test void pendingPublicRetailRepairSurvivesSaveAndDeniesOrdinaryPurchaseUntilInspected(){
        var state=populated();String shop="f/0/0/shop/0";
        var person=state.civilians().iterator().next();
        var job=new RepairJob(UUID.randomUUID(),shop,List.of(new RepairBlock(new Position(5,80,9),"minecraft:bricks",java.util.Map.of())),1);
        state.repairs.put(job.id,job);
        assertTrue(state.ordinaryRetailRepairPending(shop));
        assertFalse(state.ordinaryRetailRepairPending("f/0/0/hospital/0"));
        long gold=person.gold(),total=state.totalGold(),cash=state.business(shop).cash();
        var stock=state.business(shop).stock();
        assertFalse(state.purchaseNecessities(person.id(),shop,2));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(restored.ordinaryRetailRepairPending(shop));
        assertFalse(restored.purchaseNecessities(person.id(),shop,2));
        assertEquals(gold,restored.civilian(person.id()).gold());
        assertEquals(cash,restored.business(shop).cash());
        assertEquals(stock,restored.business(shop).stock());
        assertEquals(total,restored.totalGold());
        // Completion of inspection does not fabricate a restored block count.
        restored.repairs.get(job.id).cursor=1;
        assertFalse(restored.ordinaryRetailRepairPending(shop));
        assertTrue(restored.purchaseNecessities(person.id(),shop,2));
        assertFalse(restored.purchaseNecessities(person.id(),shop,2));
        assertEquals(total,restored.totalGold());
    }
    @Test void municipalPowerObservationsAreBoundedAndRetainLegacySaveCompatibility(){
        var state=populated();String shop="f/0/0/shop/0",source="f/0/0/government/0";
        String original=CityLifeCodec.encode(state);
        assertEquals(-1,state.municipalPowerObservation(shop));
        assertEquals(original,CityLifeCodec.encode(CityLifeCodec.decode(original)));
        state.registerFacility(source,"GOVERNMENT",0,0,"Civic service");
        assertTrue(state.recordPowerObservation(source,7));
        assertFalse(state.recordPowerObservation(source,7));
        assertTrue(state.recordPowerObservation(shop,1));
        assertEquals(6,MunicipalPowerService.capacity(7));
        assertEquals(2,MunicipalPowerService.capacity(4));
        assertEquals(0,MunicipalPowerService.capacity(0));
        assertEquals(-1,MunicipalPowerService.capacity(-1));
        assertThrows(IllegalArgumentException.class,()->state.recordPowerObservation(shop,2));
        assertThrows(IllegalArgumentException.class,()->state.recordPowerObservation("missing",1));
        String saved=CityLifeCodec.encode(state);
        var restored=CityLifeCodec.decode(saved);
        assertEquals(7,restored.municipalPowerObservation(source));
        assertEquals(1,restored.municipalPowerObservation(shop));
        assertEquals(saved,CityLifeCodec.encode(restored));
        assertTrue(restored.forgetPowerObservation(source));
        assertEquals(-1,CityLifeCodec.decode(CityLifeCodec.encode(restored)).municipalPowerObservation(source));
        var invalid=JsonParser.parseString(saved).getAsJsonObject();
        invalid.getAsJsonArray("powerObservations").get(1).getAsJsonObject().addProperty("mask",2);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(invalid.toString()));
    }
    @Test void municipalWaterObservationRoundTripAndStrictBounds(){
        var state=populated();String shop="f/0/0/shop/0",source="f/0/0/government/0";
        state.registerFacility(source,"GOVERNMENT",0,0,"Civic service");
        assertEquals(-1,state.municipalWaterObservation(source));
        state.recordPowerObservation(source,7);state.recordPowerObservation(shop,1);
        assertTrue(state.recordWaterObservation(source,6));assertFalse(state.recordWaterObservation(source,6));
        assertTrue(state.recordWaterObservation(shop,1));
        assertThrows(IllegalArgumentException.class,()->state.recordWaterObservation(source,7));
        assertThrows(IllegalArgumentException.class,()->state.recordWaterObservation(shop,2));
        String saved=CityLifeCodec.encode(state);var restored=CityLifeCodec.decode(saved);
        assertEquals(6,restored.municipalWaterObservation(source));assertEquals(1,restored.municipalWaterObservation(shop));
        assertEquals(saved,CityLifeCodec.encode(restored));
        var invalid=JsonParser.parseString(saved).getAsJsonObject();
        invalid.getAsJsonArray("waterObservations").get(1).getAsJsonObject().addProperty("value",2);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(invalid.toString()));
        assertTrue(restored.forgetWaterObservation(source));
        assertEquals(-1,CityLifeCodec.decode(CityLifeCodec.encode(restored)).municipalWaterObservation(source));
        assertEquals(7,restored.municipalPowerObservation(source),"Water loss cannot create electrical failure data");
    }
    @Test void repairCrewAssignmentsAreOptionalAndCannotBeDuplicatedAcrossJobs(){
        var state=populated();String shop="f/0/0/shop/0";
        var worker=state.civilians().iterator().next();
        var block=new RepairBlock(new Position(5,80,9),"minecraft:redstone_block",java.util.Map.of());
        var first=new RepairJob(UUID.randomUUID(),shop,List.of(block),1);
        first.repairWorker=worker.id();state.repairs.put(first.id,first);
        String saved=CityLifeCodec.encode(state);
        var restored=CityLifeCodec.decode(saved);
        assertEquals(worker.id(),restored.repairs.get(first.id).repairWorker());
        var duplicate=new RepairJob(UUID.randomUUID(),shop,List.of(block),1);
        duplicate.repairWorker=worker.id();state.repairs.put(duplicate.id,duplicate);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        state.repairs.remove(duplicate.id);
        first.cursor=1;
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        first.repairWorker=null;
        assertEquals(CityLifeCodec.encode(state),CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(state))));
    }
    @Test void unpaidRepairCargoSurvivesCompletionUntilReturnAndRejectsConflictingCustody(){
        var state=populated();String shop="f/0/0/shop/0",source="f/0/0/workshop/0";
        state.registerFacility(source,"WORKSHOP",0,0,"Workshop");
        var worker=state.civilians().iterator().next();
        var block=new RepairBlock(new Position(5,80,9),"minecraft:redstone_block",java.util.Map.of());
        var job=new RepairJob(UUID.randomUUID(),shop,List.of(block),1);
        job.repairWorker=worker.id();
        job.repairCargo=new RepairCargo(source,worker.id(),"minecraft:redstone_block",0);
        state.repairs.put(job.id,job);
        String saved=CityLifeCodec.encode(state);var decoded=CityLifeCodec.decode(saved);
        assertEquals(job.repairCargo,decoded.repairs.get(job.id).repairCargo());
        job.cursor=1;job.repairWorker=null;
        assertEquals(job.repairCargo,CityLifeCodec.decode(CityLifeCodec.encode(state)).repairs.get(job.id).repairCargo());
        var other=new RepairJob(UUID.randomUUID(),shop,List.of(block),1);
        other.repairWorker=worker.id();state.repairs.put(other.id,other);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        state.repairs.remove(other.id);
        job.repairCargo=new RepairCargo(source,worker.id(),"minecraft:iron_block",0);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        assertThrows(IllegalArgumentException.class,()->new RepairCargo(source,worker.id(),"minecraft:diamond",0));
    }
    @Test void finiteOreReceiptRetainsSingleOriginalSourceAndRejectsReplay(){
        var state=populated();String source="f/0/0/workshop/0",other="f/0/0/workshop/1";
        state.registerFacility(source,"WORKSHOP",0,0,"Original public supplier");
        state.registerFacility(other,"WORKSHOP",0,0,"Unrelated workshop");
        assertTrue(state.recordMunicipalOre(source,0));assertTrue(state.recordMunicipalOre(source,47));
        assertFalse(state.recordMunicipalOre(source,0));assertFalse(state.recordMunicipalOre(other,1));
        String saved=CityLifeCodec.encode(state);var restored=CityLifeCodec.decode(saved);
        assertEquals(1L|(1L<<47),restored.municipalOreMask(source));
        assertFalse(restored.recordMunicipalOre(source,47));
        assertEquals(saved,CityLifeCodec.encode(restored));
        var invalid=JsonParser.parseString(saved).getAsJsonObject();
        invalid.getAsJsonObject("municipalOre").addProperty("mask",1L<<48);
        String invalidMask=invalid.toString();
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(invalidMask));
        invalid=JsonParser.parseString(saved).getAsJsonObject();
        invalid.getAsJsonObject("municipalOre").addProperty("source","missing");
        String malformed=invalid.toString();
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(malformed));
    }
    @Test void workshopsReceiveFinitePaidSupplyWithoutPollutingFoodStock(){
        var state=populated();String workshop="f/0/0/workshop/0",shop="f/0/0/shop/0";
        assertTrue(state.registerFacility(workshop,"WORKSHOP",0,0,"26 Cedar Avenue"));
        var business=state.business(workshop);long money=state.totalGold(),cash=business.cash(),treasury=state.publicBalance(0);
        assertEquals(0,business.stock().get(Good.IRON_INGOT));
        assertTrue(state.restock(workshop,1));
        long paid=8*(Good.IRON_INGOT.supplierPrice()+Good.STICK.supplierPrice());
        assertEquals(cash-paid,business.cash());assertEquals(treasury+paid,state.publicBalance(0));
        assertEquals(8,business.stock().get(Good.IRON_INGOT));assertEquals(8,business.stock().get(Good.STICK));
        assertFalse(state.restock(workshop,1));assertFalse(state.restock(workshop,0));
        for(long cycle=2;cycle<=8;cycle++)state.restock(workshop,cycle);
        assertEquals(32,business.stock().get(Good.IRON_INGOT));assertEquals(32,business.stock().get(Good.STICK));
        assertTrue(state.restock(shop,8));assertFalse(state.business(shop).stock().containsKey(Good.STICK));
        assertFalse(business.stock().containsKey(Good.BREAD));assertEquals(money,state.totalGold());
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(business.stock(),restored.business(workshop).stock());assertFalse(restored.restock(workshop,8));
        assertEquals(money,restored.totalGold());
        // A pre-expansion workshop with no stock remains a valid legacy record.
        business.stock.clear();
        var legacy=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(legacy.restock(workshop,9));assertEquals(8,legacy.business(workshop).stock().get(Good.IRON_INGOT));
    }
    @Test void installedSharedWorkshopPolicyFollowsPaidDeedAndRejectsPrivateOrInvalidOwnership(){
        var state=populated();String workshop="f/0/0/workshop/0";
        assertTrue(state.registerFacility(workshop,"WORKSHOP",0,0,"26 Cedar Avenue"));
        assertTrue(state.sharedNativeWorkshop(workshop));
        assertFalse(state.sharedNativeWorkshop("f/0/0/shop/0"));
        assertFalse(state.sharedNativeWorkshop("missing"));
        var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED).findFirst().orElseThrow();
        assertTrue(state.employ(person.id(),workshop));
        person.location=workshop;person.routine=Routine.WORKING;
        assertTrue(state.creditCivilian(person.id(),10_000));
        var deed=state.property(workshop);long version=deed.version(),total=state.totalGold();
        assertTrue(state.tryAcquireBusiness(person.id(),workshop));
        assertEquals(person.id(),deed.owner().id());assertEquals(version+1,deed.version());
        assertEquals(total,state.totalGold());assertTrue(state.sharedNativeWorkshop(workshop));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(restored.sharedNativeWorkshop(workshop));assertEquals(total,restored.totalGold());
        deed.locked=true;assertFalse(state.sharedNativeWorkshop(workshop));deed.locked=false;
        person.health=0;assertFalse(state.sharedNativeWorkshop(workshop));person.health=20;
        state.business(workshop).employees.remove(person.id());assertFalse(state.sharedNativeWorkshop(workshop));
        state.business(workshop).employees.add(person.id());assertTrue(state.sharedNativeWorkshop(workshop));
        deed.owner=Owner.player(UUID.randomUUID());assertFalse(state.sharedNativeWorkshop(workshop));
    }
    @Test void employedCivilianBuysExistingBusinessAndReceivesOnlyRealSurplus(){
        var state=populated();String shop="f/0/0/shop/0";
        var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        var deed=state.property(shop);var business=state.business(shop);
        assertTrue(state.employ(person.id(),shop));assertFalse(state.tryAcquireBusiness(person.id(),shop));
        person.location=shop;person.routine=Routine.WORKING;
        assertFalse(state.tryAcquireBusiness(person.id(),shop),"Unfunded employee cannot acquire the company");
        assertTrue(state.creditCivilian(person.id(),10_000));
        long balance=person.gold(),company=business.cash(),treasury=state.publicBalance(0),total=state.totalGold(),version=deed.version();
        assertTrue(state.tryAcquireBusiness(person.id(),shop));
        assertEquals(OwnerKind.CIVILIAN,deed.owner().kind());assertEquals(person.id(),deed.owner().id());
        assertEquals(version+1,deed.version());assertEquals(balance-1000-company,person.gold());
        assertEquals(treasury+1000+company,state.publicBalance(0));assertEquals(company,business.cash());
        assertTrue(deed.mayEnter(UUID.randomUUID(),100));assertFalse(state.tryAcquireBusiness(person.id(),shop));
        assertEquals(total,state.totalGold());
        // Prepare real working capital in this isolated test by transferring, not minting, money.
        state.publicFunds.put(0,state.publicBalance(0)-2000);business.cash+=2000;
        long before=person.gold();
        state.restock(shop,5);long dividend=person.gold()-before;
        assertTrue(dividend>0&&dividend<=100);assertEquals(total,state.totalGold());
        state.restock(shop,5);assertEquals(before+dividend,person.gold());
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(deed.owner(),restored.property(shop).owner());
        assertEquals(business.employees(),restored.business(shop).employees());
        assertEquals(business.cash(),restored.business(shop).cash());assertEquals(total,restored.totalGold());
        assertFalse(restored.restock(shop,5));
    }
    @Test void sharedWalletBoundaryRejectsDebtOverflowAndNegativeTransfers(){
        var state=populated();var id=state.civilians().iterator().next().id();long balance=state.civilian(id).gold();
        assertFalse(state.spendCivilian(id,-1));assertFalse(state.spendCivilian(id,balance+1));assertFalse(state.creditCivilian(id,CityLifeState.MAX_MONEY));
        assertTrue(state.spendCivilian(id,12));assertTrue(state.creditPublic(0,12));
        assertEquals(state.initialCapital(),state.totalGold());assertEquals(12,state.externalInflow());assertEquals(12,state.externalOutflow());
        assertEquals(CityLifeCodec.encode(state),CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(state))));
    }
    @Test void lockedPropertiesCheckOwnerRentalDeadlineAndRevocableGuests(){
        var state=populated();var p=state.property("f/0/0/house/0");UUID owner=UUID.randomUUID(),guest=UUID.randomUUID(),stranger=UUID.randomUUID();
        p.owner=Owner.player(owner);p.listed=false;p.guests.clear();p.renter=UUID.randomUUID();p.rentalUntil=20;
        assertTrue(p.mayEnter(owner,100));assertTrue(p.mayEnter(p.renter,19));assertFalse(p.mayEnter(p.renter,20));
        assertFalse(state.grant(stranger,p.id(),guest,true));assertTrue(state.grant(owner,p.id(),guest,true));assertTrue(p.mayEnter(guest,30));
        assertTrue(state.grant(owner,p.id(),guest,false));assertFalse(p.mayEnter(guest,30));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));assertEquals(owner,restored.property(p.id()).owner().id());assertFalse(restored.property(p.id()).mayEnter(guest,30));
    }
    @Test void fullCheckpointKeepsCivilianLocationTripEmploymentAndSessionIdentity(){
        var state=populated();var person=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        state.employ(person.id(),"f/0/0/shop/0");person.trip=UUID.randomUUID();person.destination=person.workplace();person.routine=Routine.COMMUTING;
        person.position=new Position(12,71,-80);state.trainingSessions.put(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                new TrainingReservation(UUID.randomUUID(),UUID.fromString("00000000-0000-0000-0000-000000000001"),"f/0/0/training_center/0",Equipment.DUMMY,Grade.E,100));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));assertEquals(person.trip(),restored.civilian(person.id()).trip());
        assertEquals(person.position(),restored.civilian(person.id()).position());assertEquals(1,restored.trainingSessions().size());
        assertEquals(CityLifeCodec.encode(state),CityLifeCodec.encode(restored));
    }
    @Test void forgedMoneyAndBrokenHouseholdReferencesAreRejected(){
        var state=populated();var money=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        money.getAsJsonArray("civilians").get(0).getAsJsonObject().addProperty("gold",900_000);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(money.toString()));
        var home=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();home.getAsJsonArray("households").remove(0);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(home.toString()));
    }
    @Test void nativeAirlinePassengersKeepActualCruisingAltitudeAcrossCheckpoint(){
        var state=populated();var person=state.civilians().iterator().next();
        person.position=new Position(12,387,-80);person.trip=UUID.randomUUID();
        long balance=person.gold();var restored=CityLifeCodec.decode(CityLifeCodec.encode(state)).civilian(person.id());
        assertEquals(person.position(),restored.position());assertEquals(person.trip(),restored.trip());assertEquals(balance,restored.gold());
        assertThrows(IllegalArgumentException.class,()->new Position(0,4096,0));
        var malformed=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        malformed.getAsJsonArray("civilians").get(0).getAsJsonObject().getAsJsonObject("position").addProperty("y",4096);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(malformed.toString()));
    }
    @Test void exactSchemaRejectsMissingUnknownWrongTypesAndOversizedLists(){
        var base=CityLifeCodec.encode(populated());
        for(String field:List.of("schema","density","properties","trainingSessions")){
            var root=JsonParser.parseString(base).getAsJsonObject();root.remove(field);assertThrows(RuntimeException.class,()->CityLifeCodec.decode(root.toString()));
        }
        var future=JsonParser.parseString(base).getAsJsonObject();future.addProperty("schema",2);assertThrows(RuntimeException.class,()->CityLifeCodec.decode(future.toString()));
        var wrong=JsonParser.parseString(base).getAsJsonObject();wrong.addProperty("density","24");assertThrows(RuntimeException.class,()->CityLifeCodec.decode(wrong.toString()));
        var extra=JsonParser.parseString(base).getAsJsonObject();extra.addProperty("unownedWallet",4);assertThrows(RuntimeException.class,()->CityLifeCodec.decode(extra.toString()));
    }
    @Test void interruptedParcelKeepsExactEscrowAndActualReturnTerminalAcrossCheckpoint(){
        var state=populated();String origin="f/0/0/shop/0",destination="f/0/0/hospital/0",garage="f/0/0/parking/0";
        state.registerFacility(garage,"PARKING",0,0,"Actual recovery terminal");
        var parcel=new Parcel(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),origin,destination,"{id:original,count:7,components:exact}",3);
        parcel.trip=UUID.randomUUID();state.parcels.put(parcel.id(),parcel);
        var legacy=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(parcel.id());
        assertNull(legacy.recovery());assertFalse(legacy.recovering());assertEquals(parcel.item,legacy.item);
        parcel.recovery=new ParcelRecovery(UUID.randomUUID(),UUID.randomUUID(),9);
        var pending=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(parcel.id());
        assertEquals(parcel.recovery(),pending.recovery());assertTrue(pending.recovering());assertEquals(ParcelStatus.IN_TRANSIT,pending.status());
        assertEquals(parcel.item,pending.item);assertEquals(-1,pending.completedCycle());
        parcel.status=ParcelStatus.RETURNED;parcel.completedCycle=5;parcel.returnFacility=garage;
        var arrived=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(parcel.id());
        assertEquals(garage,arrived.collectionFacility());assertFalse(arrived.recovering());assertEquals(parcel.item,arrived.item);
        assertEquals(origin,arrived.origin());assertEquals(destination,arrived.destination());assertEquals(parcel.trip(),arrived.trip());
        var malformed=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        malformed.getAsJsonArray("parcels").get(0).getAsJsonObject().remove("returnFacility");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(malformed.toString()));
        var badGeneration=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        badGeneration.getAsJsonArray("parcels").get(0).getAsJsonObject().getAsJsonObject("recovery").addProperty("generation",0);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(badGeneration.toString()));
    }
    @Test void guildCrystalParcelRetainsExactEscrowAndRejectsForeignOwnership(){
        var state=populated();String origin="f/0/0/shop/0",destination="f/0/0/resource_depot/0";
        state.registerFacility(destination,"RESOURCE_DEPOT",0,0,"Resource depot");
        UUID guild=UUID.randomUUID();var parcel=new Parcel(UUID.randomUUID(),guild,guild,origin,destination,"{id:original,count:7}",3);
        parcel.guildCrystalRank=3;parcel.trip=UUID.randomUUID();state.parcels.put(parcel.id(),parcel);
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state)).parcel(parcel.id());
        assertTrue(restored.guildOwned());assertEquals(3,restored.guildCrystalRank().intValue());
        assertEquals(guild,restored.sender());assertEquals(guild,restored.recipient());assertEquals(parcel.item,restored.item);
        var foreign=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        foreign.getAsJsonArray("parcels").get(0).getAsJsonObject().addProperty("recipient",UUID.randomUUID().toString());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(foreign.toString()));
        var wrongDepot=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        wrongDepot.getAsJsonArray("parcels").get(0).getAsJsonObject().addProperty("destination","f/0/0/hospital/0");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(wrongDepot.toString()));
        var badRank=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        badRank.getAsJsonArray("parcels").get(0).getAsJsonObject().addProperty("guildCrystalRank",10);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(badRank.toString()));
    }
    @Test void emptyLegacyMigrationIsAnExactStableEmptyState(){
        var state=new CityLifeState();var recovered=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(0,recovered.totalGold());assertTrue(recovered.civilians().isEmpty());assertTrue(recovered.properties().isEmpty());assertEquals("",recovered.infrastructureFingerprint());
    }
    @Test void incidentIdempotencyKeepsActualSourceAndBoundedAffectedResidents(){
        var state=populated();UUID id=UUID.randomUUID();var first=state.reportIncident(id,IncidentKind.GATE_BREAK,0,0,"native:incident",new Position(5,71,6),10);
        first.affected.add(state.civilians().iterator().next().id());
        assertSame(first,state.reportIncident(id,IncidentKind.FIRE,1,0,"other",new Position(100,90,100),11));
        state.resolveNativeIncident(id);var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(IncidentKind.GATE_BREAK,restored.incident(id).kind());assertEquals(first.affected(),restored.incident(id).affected());assertTrue(restored.incident(id).nativeResolved);
    }
    @Test void practiceReportsCannotDuplicateAndCarryNoCurrencyOrRaidReward(){
        var state=populated();long money=state.totalGold();var report=new TrainingReport(UUID.randomUUID(),UUID.randomUUID(),"f/0/0/training_center/0",Equipment.PRECISION,Grade.E,10,610,8,42.5,6,true,"Completed practice");
        state.trainingReport(report);state.trainingReport(report);assertEquals(1,state.reports().size());assertEquals(money,state.totalGold());
        assertEquals(report,CityLifeCodec.decode(CityLifeCodec.encode(state)).reports().iterator().next());
    }
    @Test void nativeHunterJourneyKeepsOperationViewAndTicketWithoutDuplicateIdentity(){
        var state=populated();UUID hunter=UUID.randomUUID(),operation=UUID.randomUUID();
        var journey=new HunterJourney(hunter,operation,JourneyKind.GUILD_GATE,"f/0/0/house/0","f/0/0/shop/0",new Position(10,71,20),9);
        journey.view=UUID.randomUUID();journey.trip=UUID.randomUUID();journey.stage=JourneyStage.TRAVELLING;
        journey.previousGroup=UUID.randomUUID();journey.nextAttemptTick=200;state.hunterJourneys.put(hunter,journey);
        long gold=state.totalGold();var restored=CityLifeCodec.decode(CityLifeCodec.encode(state)).hunterJourney(hunter);
        assertEquals(operation,restored.operation());assertEquals(journey.view(),restored.view());assertEquals(journey.trip(),restored.trip());
        assertEquals(JourneyStage.TRAVELLING,restored.stage());assertEquals(gold,state.totalGold());assertNull(state.civilian(hunter));
        var duplicate=new HunterJourney(UUID.randomUUID(),operation,JourneyKind.GUILD_GATE,journey.origin(),journey.destination(),journey.target(),9);
        duplicate.view=journey.view;state.hunterJourneys.put(duplicate.hunter,duplicate);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        state.hunterJourneys.remove(duplicate.hunter);journey.trip=null;
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
    }
}
