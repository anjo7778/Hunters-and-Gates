package com.huntersandgates.citylife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.food.economy.CitySupplyRecovery.Decision.*;
import static org.junit.jupiter.api.Assertions.*;

/** Component fixtures for the original-source adapter contract. The detached
 * source snapshots below model exact finite reservations; they are not native
 * inventories, real primary readers, physical arrival or crash qualification. */
final class FiniteGoodsSupplyTest {
    private static final String PLAN="a".repeat(64),WORKSHOP="f/0/0/workshop/0",OTHER="f/0/1/workshop/0",SHOP="f/0/0/shop/0";
    private static final FiniteGoodsSupplier SUPPLIER=new FiniteGoodsSupplier(1,FiniteGoodsOwner.MUNICIPAL_RECOVERY,"regional/government/1");
    private static final FiniteGoodsAdmission IRON=new FiniteGoodsAdmission(PLAN,WORKSHOP,Good.IRON_INGOT,SUPPLIER);

    private static CityLifeState city(){
        var city=new CityLifeState();city.bind(PLAN);
        city.registerFacility(WORKSHOP,"WORKSHOP",0,0,"Foundry");
        city.registerFacility(OTHER,"WORKSHOP",0,1,"Regional workshop");
        city.registerFacility(SHOP,"SHOP",0,0,"Market");
        return city;
    }
    private static CityLifeState copy(CityLifeState city){return CityLifeCodec.decode(CityLifeCodec.encode(city));}

    private static final class Source implements FiniteGoodsSupplyCoordinator.OriginalSource {
        final FiniteGoodsSupplier supplier;
        final Map<Good,Integer> stock=new LinkedHashMap<>();
        long cash=100,sequence;
        FiniteGoodsIntakeReceipt pending,paid;
        boolean operational=true,arrived;
        int quoteCalls;
        Source(FiniteGoodsSupplier supplier,Good good,int quantity){this.supplier=supplier;stock.put(good,quantity);}
        Source copy(){
            var copy=new Source(supplier,Good.IRON_INGOT,0);copy.stock.clear();copy.stock.putAll(stock);
            copy.cash=cash;copy.sequence=sequence;copy.pending=pending;copy.paid=paid;copy.operational=operational;copy.arrived=arrived;
            return copy;
        }
        public FiniteGoodsSupplier supplier(){return supplier;}
        public FiniteGoodsIntakeReceipt pendingReceipt(){return pending;}
        public FiniteGoodsIntakeReceipt latestAcknowledgement(){return paid;}
        public CitySupplyRecovery.Source evidence(FiniteGoodsIntakeReceipt receipt){
            if(receipt==null||!supplier.equals(receipt.supplier())
                    ||receipt.payment()!=receipt.quantity()*receipt.good().supplierPrice())return CitySupplyRecovery.Source.CONFLICT;
            if(receipt.equals(pending))return arrived?CitySupplyRecovery.Source.READY:CitySupplyRecovery.Source.RESERVED;
            if(receipt.equals(paid))return CitySupplyRecovery.Source.RETIRED;
            return receipt.sequence()>sequence?CitySupplyRecovery.Source.NOT_RESERVED:CitySupplyRecovery.Source.CONFLICT;
        }
        public FiniteGoodsIntakeReceipt quote(FiniteGoodsAdmission admission,int quantity,long maximumPayment){
            quoteCalls++;
            if(!operational||pending!=null||sequence==Long.MAX_VALUE||!supplier.equals(admission.supplier())
                    ||stock.getOrDefault(admission.good(),0)<quantity)return null;
            long payment=quantity*admission.good().supplierPrice();
            if(payment>maximumPayment||cash>CityLifeState.MAX_MONEY-payment)return null;
            return new FiniteGoodsIntakeReceipt(sequence+1,supplier,admission.destination(),admission.good(),quantity,payment);
        }
        public boolean reserve(FiniteGoodsIntakeReceipt receipt){
            var admission=new FiniteGoodsAdmission(PLAN,receipt.destination(),receipt.good(),supplier);
            if(!receipt.equals(quote(admission,receipt.quantity(),receipt.payment())))return false;
            stock.put(receipt.good(),stock.get(receipt.good())-receipt.quantity());
            sequence=receipt.sequence();pending=receipt;arrived=false;return true;
        }
        public boolean canAcknowledge(FiniteGoodsIntakeReceipt receipt){
            return evidence(receipt)==CitySupplyRecovery.Source.READY&&cash<=CityLifeState.MAX_MONEY-receipt.payment();
        }
        public boolean acknowledgeDurableIntake(FiniteGoodsIntakeReceipt receipt){
            if(!canAcknowledge(receipt))return false;
            cash+=receipt.payment();paid=receipt;pending=null;arrived=false;return true;
        }
    }

    private record Fixture(Source source,CityLifeState city,FiniteGoodsAdmission admission,FiniteGoodsIntakeReceipt receipt) {}
    private static Fixture reserved(int stock){
        var city=city();var source=new Source(SUPPLIER,Good.IRON_INGOT,stock);
        var receipt=FiniteGoodsSupplyCoordinator.reserveNext(source,source.copy(),city,copy(city),IRON,true);
        assertNotNull(receipt);return new Fixture(source,city,IRON,receipt);
    }
    private static FiniteGoodsSupplyCoordinator.Result step(Fixture f,Source savedSource,CityLifeState savedCity){
        return FiniteGoodsSupplyCoordinator.step(f.source,savedSource,f.city,savedCity,f.receipt,f.admission,true);
    }
    private static Fixture delivered(int stock){
        var f=reserved(stock);f.source.arrived=true;var sourceReady=f.source.copy();var cityBefore=copy(f.city);
        assertEquals(APPLY_RECEIVER,step(f,sourceReady,cityBefore).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(f,sourceReady,copy(f.city)).decision());
        assertEquals(COMPLETE,step(f,f.source.copy(),copy(f.city)).decision());return f;
    }

    @Test void partialFiniteStockIsReservedThenSettledAcrossOriginalCityCodecBarriers(){
        var f=reserved(3);var source=f.source;var city=f.city;var receipt=f.receipt;
        long total=city.totalGold()+source.cash,cash=city.business(WORKSHOP).cash();
        assertEquals(3,receipt.quantity());assertEquals(12,receipt.payment());assertEquals(0,source.stock.get(Good.IRON_INGOT));
        assertEquals(0,city.business(WORKSHOP).stock().get(Good.IRON_INGOT));
        assertFalse(city.hasFiniteGoodsSupplier(WORKSHOP,Good.IRON_INGOT,SUPPLIER));
        var sourceReserved=source.copy();var cityBefore=copy(city);
        assertEquals(WAIT_FOR_ARRIVAL,step(f,sourceReserved,cityBefore).decision());
        source.arrived=true;
        assertEquals(WAIT_FOR_SOURCE_READY_SAVE,step(f,sourceReserved,cityBefore).decision());
        var sourceReady=source.copy();
        var applied=step(f,sourceReady,cityBefore);
        assertEquals(APPLY_RECEIVER,applied.decision());assertTrue(applied.cityChanged());assertFalse(applied.sourceChanged());
        assertEquals(3,city.business(WORKSHOP).stock().get(Good.IRON_INGOT));
        assertEquals(cash-12,city.business(WORKSHOP).cash());assertEquals(12,city.externalOutflow());
        assertTrue(city.hasFiniteGoodsSupplier(WORKSHOP,Good.IRON_INGOT,SUPPLIER));
        assertEquals(WAIT_FOR_RECEIVER_SAVE,step(f,sourceReady,cityBefore).decision());
        assertFalse(FiniteGoodsSupplyCoordinator.previousComplete(source,sourceReady,city,copy(city),IRON));
        var reopened=new Fixture(sourceReady.copy(),copy(city),IRON,receipt);
        var acknowledged=step(reopened,sourceReady,copy(city));
        assertEquals(ACKNOWLEDGE_SOURCE,acknowledged.decision());assertFalse(acknowledged.cityChanged());assertTrue(acknowledged.sourceChanged());
        assertEquals(total,reopened.city.totalGold()+reopened.source.cash);
        assertEquals(3,reopened.city.business(WORKSHOP).stock().get(Good.IRON_INGOT)+reopened.source.stock.get(Good.IRON_INGOT));
        assertEquals(WAIT_FOR_SOURCE_ACK_SAVE,step(reopened,sourceReady,copy(city)).decision());
        assertEquals(COMPLETE,step(reopened,reopened.source.copy(),copy(city)).decision());
        assertTrue(FiniteGoodsSupplyCoordinator.previousComplete(reopened.source,reopened.source.copy(),reopened.city,copy(reopened.city),IRON));
    }

    @Test void absentOrUnavailableSupplyCannotEnrollOrDisableLegacyReplenishment(){
        var city=city();var source=new Source(SUPPLIER,Good.IRON_INGOT,0);String before=CityLifeCodec.encode(city);
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source,source.copy(),city,copy(city),IRON,true));
        assertEquals(8,source.quoteCalls,"Eight bounded read-only quantity offers");
        assertEquals(before,CityLifeCodec.encode(city));assertNull(source.pending);
        source.stock.put(Good.IRON_INGOT,8);source.operational=false;
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source,source.copy(),city,copy(city),IRON,true));
        source.operational=true;
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source,null,city,copy(city),IRON,true));
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source,source.copy(),city,null,IRON,true));
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(source,source.copy(),city,copy(city),IRON,false));
        assertEquals(before,CityLifeCodec.encode(city));assertEquals(8,source.stock.get(Good.IRON_INGOT));
        assertTrue(city.restock(WORKSHOP,1));assertEquals(8,city.business(WORKSHOP).stock().get(Good.IRON_INGOT));
        assertTrue(city.business(WORKSHOP).finiteGoodsIntakes().isEmpty());
    }

    @Test void actualReceiverDeficitAndFundingBoundPartialOffers(){
        var city=city();city.business(WORKSHOP).stock.put(Good.IRON_INGOT,31);
        var source=new Source(SUPPLIER,Good.IRON_INGOT,8);
        var receipt=FiniteGoodsSupplyCoordinator.reserveNext(source,source.copy(),city,copy(city),IRON,true);
        assertEquals(1,receipt.quantity());assertEquals(7,source.stock.get(Good.IRON_INGOT));
        var poor=city();long returned=poor.business(WORKSHOP).cash-6;poor.business(WORKSHOP).cash=6;
        poor.publicFunds.put(0,poor.publicBalance(0)+returned);
        var fundedSource=new Source(SUPPLIER,Good.IRON_INGOT,8);
        var funded=FiniteGoodsSupplyCoordinator.reserveNext(fundedSource,fundedSource.copy(),poor,copy(poor),IRON,true);
        assertEquals(1,funded.quantity());assertEquals(4,funded.payment());
    }

    @Test void firstReservedDeliveryCanFinishAfterLegacyRestockReachesOrderTarget(){
        var f=reserved(3);
        for(int cycle=1;cycle<=4;cycle++)assertTrue(f.city.restock(WORKSHOP,cycle));
        assertEquals(32,f.city.business(WORKSHOP).stock().get(Good.IRON_INGOT));
        assertFalse(f.city.hasFiniteGoodsSupplier(WORKSHOP,Good.IRON_INGOT,SUPPLIER));
        long total=f.city.totalGold()+f.source.cash;
        f.source.arrived=true;var sourceReady=f.source.copy();
        assertEquals(APPLY_RECEIVER,step(f,sourceReady,copy(f.city)).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(f,sourceReady,copy(f.city)).decision());
        var reopened=copy(f.city);assertEquals(35,reopened.business(WORKSHOP).stock().get(Good.IRON_INGOT));
        assertTrue(reopened.hasFiniteGoodsSupplier(WORKSHOP,Good.IRON_INGOT,SUPPLIER));
        assertEquals(0,reopened.finiteGoodsSupplyDemand(IRON));
        reopened.restock(WORKSHOP,5);assertEquals(35,reopened.business(WORKSHOP).stock().get(Good.IRON_INGOT));
        assertEquals(total,reopened.totalGold()+f.source.cash);
    }

    @Test void missingConflictingOrUncommissionedEvidenceCannotSettleEitherOwner(){
        var f=reserved(3);f.source.arrived=true;var sourceReady=f.source.copy();var cityBefore=copy(f.city);
        String before=CityLifeCodec.encode(f.city);long supplierCash=f.source.cash;
        assertEquals(BLOCKED,step(f,null,cityBefore).decision());
        assertEquals(BLOCKED,step(f,sourceReady,null).decision());
        assertEquals(BLOCKED,FiniteGoodsSupplyCoordinator.step(f.source,sourceReady,f.city,cityBefore,f.receipt,IRON,false).decision());
        var changed=new FiniteGoodsIntakeReceipt(f.receipt.sequence(),SUPPLIER,WORKSHOP,Good.IRON_INGOT,2,8);
        assertEquals(BLOCKED,FiniteGoodsSupplyCoordinator.step(f.source,sourceReady,f.city,cityBefore,changed,IRON,true).decision());
        var foreign=new FiniteGoodsAdmission("b".repeat(64),WORKSHOP,Good.IRON_INGOT,SUPPLIER);
        assertEquals(BLOCKED,FiniteGoodsSupplyCoordinator.step(f.source,sourceReady,f.city,cityBefore,f.receipt,foreign,true).decision());
        assertEquals(before,CityLifeCodec.encode(f.city));assertEquals(supplierCash,f.source.cash);assertEquals(f.receipt,f.source.pending);
    }

    @Test void originalManifestCannotPartiallyReleaseIntoInsufficientCapacity(){
        var f=reserved(3);f.source.arrived=true;var sourceReady=f.source.copy();
        f.city.business(WORKSHOP).stock.put(Good.IRON_INGOT,63);
        String before=CityLifeCodec.encode(f.city);long supplierCash=f.source.cash;
        assertEquals(BLOCKED,step(f,sourceReady,copy(f.city)).decision());
        assertEquals(before,CityLifeCodec.encode(f.city));assertEquals(supplierCash,f.source.cash);assertEquals(f.receipt,f.source.pending);
        f.city.business(WORKSHOP).stock.put(Good.IRON_INGOT,61);
        assertEquals(APPLY_RECEIVER,step(f,sourceReady,copy(f.city)).decision());
        assertEquals(64,f.city.business(WORKSHOP).stock().get(Good.IRON_INGOT));
    }

    @Test void exactRetriesAreIdempotentAndNewerGoodsCannotReuseOrRollBackSupplierSequence(){
        var f=delivered(3);var city=f.city;var receipt=f.receipt;String before=CityLifeCodec.encode(city);long changes=city.changes();
        assertEquals(FiniteGoodsIntakeResult.ALREADY_ACCEPTED,city.settleFiniteGoodsIntake(receipt,IRON));
        assertEquals(before,CityLifeCodec.encode(city));assertEquals(changes,city.changes());
        var sticks=new FiniteGoodsAdmission(PLAN,WORKSHOP,Good.STICK,SUPPLIER);
        var reused=new FiniteGoodsIntakeReceipt(receipt.sequence(),SUPPLIER,WORKSHOP,Good.STICK,1,1);
        assertEquals(FiniteGoodsIntakeResult.REJECTED,city.settleFiniteGoodsIntake(reused,sticks));
        var other=new FiniteGoodsAdmission(PLAN,OTHER,Good.IRON_INGOT,SUPPLIER);
        var retargeted=new FiniteGoodsIntakeReceipt(receipt.sequence(),SUPPLIER,OTHER,Good.IRON_INGOT,3,12);
        assertEquals(FiniteGoodsIntakeResult.REJECTED,city.settleFiniteGoodsIntake(retargeted,other));
        f.source.stock.put(Good.STICK,2);
        var next=FiniteGoodsSupplyCoordinator.reserveNext(f.source,f.source.copy(),city,copy(city),sticks,true);
        assertEquals(receipt.sequence()+1,next.sequence());f.source.arrived=true;
        var nextFixture=new Fixture(f.source,city,sticks,next);var sourceReady=f.source.copy();
        assertEquals(APPLY_RECEIVER,step(nextFixture,sourceReady,copy(city)).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(nextFixture,sourceReady,copy(city)).decision());
        var reopened=copy(city);
        assertEquals(FiniteGoodsIntakeResult.REJECTED,reopened.settleFiniteGoodsIntake(retargeted,other));
        assertEquals(FiniteGoodsIntakeResult.ALREADY_ACCEPTED,reopened.settleFiniteGoodsIntake(receipt,IRON));
        assertEquals(next,reopened.latestFiniteGoodsIntake(SUPPLIER));
    }

    @Test void replacedOldReceiptCannotReplayEvenAfterCodecReload(){
        var f=delivered(2);var first=f.receipt;
        f.source.stock.put(Good.IRON_INGOT,2);
        var second=FiniteGoodsSupplyCoordinator.reserveNext(f.source,f.source.copy(),f.city,copy(f.city),IRON,true);
        assertEquals(2,second.sequence());f.source.arrived=true;var sourceReady=f.source.copy();
        var next=new Fixture(f.source,f.city,IRON,second);
        assertEquals(APPLY_RECEIVER,step(next,sourceReady,copy(f.city)).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(next,sourceReady,copy(f.city)).decision());
        var reopened=copy(f.city);String before=CityLifeCodec.encode(reopened);
        assertEquals(FiniteGoodsIntakeResult.REJECTED,reopened.settleFiniteGoodsIntake(first,IRON));
        assertEquals(CitySupplyRecovery.Receiver.CONFLICT,FiniteGoodsSupplyCoordinator.receiverEvidence(reopened,first));
        assertEquals(before,CityLifeCodec.encode(reopened));assertEquals(4,reopened.business(WORKSHOP).stock().get(Good.IRON_INGOT));
    }

    @Test void sourceTypeNamespacesAreDistinctButExistingGoodCannotRebind(){
        var f=delivered(1);
        var otherType=new FiniteGoodsSupplier(1,FiniteGoodsOwner.FOOD_ECONOMY,SUPPLIER.source());
        var rebinding=new FiniteGoodsAdmission(PLAN,WORKSHOP,Good.IRON_INGOT,otherType);
        var changed=new FiniteGoodsIntakeReceipt(1,otherType,WORKSHOP,Good.IRON_INGOT,1,4);
        assertEquals(FiniteGoodsIntakeResult.REJECTED,f.city.settleFiniteGoodsIntake(changed,rebinding));
        var paper=new FiniteGoodsAdmission(PLAN,SHOP,Good.PRESS_PAPER,otherType);
        var source=new Source(otherType,Good.PRESS_PAPER,1);
        var receipt=FiniteGoodsSupplyCoordinator.reserveNext(source,source.copy(),f.city,copy(f.city),paper,true);
        assertEquals(1,receipt.sequence());source.arrived=true;
        var paperFixture=new Fixture(source,f.city,paper,receipt);var saved=source.copy();
        assertEquals(APPLY_RECEIVER,step(paperFixture,saved,copy(f.city)).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(paperFixture,saved,copy(f.city)).decision());
        var reopened=copy(f.city);
        assertEquals(f.receipt,reopened.latestFiniteGoodsIntake(SUPPLIER));
        assertEquals(receipt,reopened.latestFiniteGoodsIntake(otherType));
    }

    @Test void successfulFirstDeliverySuppressesOnlyThatGoodAndKeepsFoodBindingsIndependent(){
        var f=delivered(3);var city=copy(f.city);var ironStock=city.business(WORKSHOP).stock().get(Good.IRON_INGOT);
        assertTrue(city.restock(WORKSHOP,1));
        assertEquals(ironStock,city.business(WORKSHOP).stock().get(Good.IRON_INGOT));assertEquals(8,city.business(WORKSHOP).stock().get(Good.STICK));
        assertTrue(city.bindFiniteFoodSupplier(SHOP,"food/warehouse"));
        var bread=new FoodIntakeReceipt(1,"food/warehouse",SHOP,Good.BREAD,2,8);
        assertEquals(FoodIntakeResult.ACCEPTED,city.settleFoodIntake(bread,FoodSupplyAuthority.FINITE_DELIVERY_ONLY));
        var paper=new FiniteGoodsAdmission(PLAN,SHOP,Good.PRESS_PAPER,SUPPLIER);
        f.source.stock.put(Good.PRESS_PAPER,2);
        var paperReceipt=FiniteGoodsSupplyCoordinator.reserveNext(f.source,f.source.copy(),city,copy(city),paper,true);
        f.source.arrived=true;var ready=f.source.copy();var paperFixture=new Fixture(f.source,city,paper,paperReceipt);
        assertEquals(APPLY_RECEIVER,step(paperFixture,ready,copy(city)).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(paperFixture,ready,copy(city)).decision());
        city=copy(city);assertTrue(city.restock(SHOP,2));
        assertEquals(18,city.business(SHOP).stock().get(Good.BREAD));assertEquals(2,city.business(SHOP).stock().get(Good.PRESS_PAPER));
        assertEquals(8,city.business(SHOP).stock().get(Good.PRESS_INK));
        assertEquals(bread,city.business(SHOP).lastFoodIntake());assertEquals("food/warehouse",city.business(SHOP).finiteFoodSupplier());
        assertThrows(IllegalArgumentException.class,()->new FiniteGoodsAdmission(PLAN,SHOP,Good.BREAD,SUPPLIER));
        assertThrows(IllegalArgumentException.class,()->new FiniteGoodsIntakeReceipt(9,SUPPLIER,SHOP,Good.BREAD,1,4));
    }

    @Test void unusedFiniteGoodsSupportPreservesTheLegacyBusinessFieldSet(){
        var original=city();
        var encoded=JsonParser.parseString(CityLifeCodec.encode(original)).getAsJsonObject();
        for(var raw:encoded.getAsJsonArray("businesses"))assertEquals(java.util.Set.of(
                "facility","country","job","cash","employees","stock","lastRestockCycle","totalSales","totalWages"),
                raw.getAsJsonObject().keySet());
        assertEquals(CityLifeCodec.encode(original),CityLifeCodec.encode(CityLifeCodec.decode(encoded.toString())));
    }

    @Test void oldSchemaWithoutOptionalGoodsFieldRetainsDefaultBehavior(){
        var encoded=JsonParser.parseString(CityLifeCodec.encode(city())).getAsJsonObject();
        encoded.getAsJsonArray("businesses").forEach(row->row.getAsJsonObject().remove("finiteGoodsIntakes"));
        var restored=CityLifeCodec.decode(encoded.toString());
        assertTrue(restored.business(WORKSHOP).finiteGoodsIntakes().isEmpty());assertTrue(restored.restock(WORKSHOP,1));
        assertEquals(8,restored.business(WORKSHOP).stock().get(Good.IRON_INGOT));assertEquals(8,restored.business(WORKSHOP).stock().get(Good.STICK));
        assertEquals(restored.initialCapital(),restored.totalGold());
        assertEquals(CityLifeCodec.encode(restored),CityLifeCodec.encode(copy(restored)));
    }

    private static JsonObject workshopReceipt(JsonObject root){
        for(var raw:root.getAsJsonArray("businesses")){
            var row=raw.getAsJsonObject();
            if(row.get("facility").getAsString().equals(WORKSHOP))return row.getAsJsonObject("finiteGoodsIntakes").getAsJsonObject("IRON_INGOT");
        }
        throw new AssertionError("Missing workshop fixture");
    }
    @Test void codecRejectsUnknownVersionsMismatchedCommodityAndMissingPaymentBacking(){
        var f=delivered(2);String json=CityLifeCodec.encode(f.city);
        var version=JsonParser.parseString(json).getAsJsonObject();workshopReceipt(version).addProperty("version",2);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(version.toString()));
        var supplierVersion=JsonParser.parseString(json).getAsJsonObject();workshopReceipt(supplierVersion).getAsJsonObject("supplier").addProperty("version",2);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(supplierVersion.toString()));
        var commodity=JsonParser.parseString(json).getAsJsonObject();workshopReceipt(commodity).addProperty("commodity","minecraft:stick");
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(commodity.toString()));
        var namespace=JsonParser.parseString(json).getAsJsonObject();workshopReceipt(namespace).getAsJsonObject("supplier").addProperty("owner","SYNTHETIC");
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(namespace.toString()));
        var unbacked=JsonParser.parseString(json).getAsJsonObject();workshopReceipt(unbacked).addProperty("payment",100);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(unbacked.toString()));
    }

    @Test void codecRejectsSameSourceSequenceReusedAcrossDifferentGoods(){
        var f=delivered(1);f.source.stock.put(Good.STICK,1);
        var sticks=new FiniteGoodsAdmission(PLAN,WORKSHOP,Good.STICK,SUPPLIER);
        var receipt=FiniteGoodsSupplyCoordinator.reserveNext(f.source,f.source.copy(),f.city,copy(f.city),sticks,true);
        f.source.arrived=true;var ready=f.source.copy();var next=new Fixture(f.source,f.city,sticks,receipt);
        assertEquals(APPLY_RECEIVER,step(next,ready,copy(f.city)).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(next,ready,copy(f.city)).decision());
        var json=JsonParser.parseString(CityLifeCodec.encode(f.city)).getAsJsonObject();
        for(var raw:json.getAsJsonArray("businesses")){
            var row=raw.getAsJsonObject();if(row.get("facility").getAsString().equals(WORKSHOP))
                row.getAsJsonObject("finiteGoodsIntakes").getAsJsonObject("STICK").addProperty("sequence",f.receipt.sequence());
        }
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(json.toString()));
    }

    @Test void newerReservationWaitsForOriginalSourceAcknowledgementReadback(){
        var f=reserved(4);f.source.arrived=true;var sourceReady=f.source.copy();
        assertEquals(APPLY_RECEIVER,step(f,sourceReady,copy(f.city)).decision());
        assertEquals(ACKNOWLEDGE_SOURCE,step(f,sourceReady,copy(f.city)).decision());
        f.source.stock.put(Good.IRON_INGOT,4);String before=CityLifeCodec.encode(f.city);
        assertNull(FiniteGoodsSupplyCoordinator.reserveNext(f.source,sourceReady,f.city,copy(f.city),IRON,true));
        assertEquals(before,CityLifeCodec.encode(f.city));assertEquals(4,f.source.stock.get(Good.IRON_INGOT));
        assertNotNull(FiniteGoodsSupplyCoordinator.reserveNext(f.source,f.source.copy(),f.city,copy(f.city),IRON,true));
    }

    @Test void closureHoldsFreshIntakeButCannotUndoOrReplayAcceptedReceipt(){
        var f=reserved(2);f.source.arrived=true;var sourceReady=f.source.copy();
        f.city.property(WORKSHOP).locked=true;var locked=copy(f.city);
        assertEquals(BLOCKED,step(f,sourceReady,locked).decision());
        assertFalse(f.city.hasFiniteGoodsSupplier(WORKSHOP,Good.IRON_INGOT,SUPPLIER));
        f.city.property(WORKSHOP).locked=false;
        assertEquals(APPLY_RECEIVER,step(f,sourceReady,copy(f.city)).decision());
        f.city.property(WORKSHOP).locked=true;String before=CityLifeCodec.encode(f.city);
        assertEquals(FiniteGoodsIntakeResult.ALREADY_ACCEPTED,f.city.settleFiniteGoodsIntake(f.receipt,IRON));
        assertEquals(before,CityLifeCodec.encode(f.city));
        assertEquals(ACKNOWLEDGE_SOURCE,step(f,sourceReady,copy(f.city)).decision());
    }

    @Test void revisionCeilingRejectsNewSettlementWithoutMutationButAllowsExactRetry(){
        var f=reserved(2);f.source.arrived=true;var city=copy(f.city);
        // The counter is transient dirty tracking, not a codec field. Restore
        // the original owner first, then place that counter at its boundary.
        city.changes=Long.MAX_VALUE;String before=CityLifeCodec.encode(city);
        var atLimit=new Fixture(f.source,city,IRON,f.receipt);
        assertEquals(FiniteGoodsIntakeResult.REJECTED,city.quoteFiniteGoodsIntake(f.receipt,IRON));
        assertEquals(FiniteGoodsIntakeResult.REJECTED,city.settleFiniteGoodsIntake(f.receipt,IRON));
        assertEquals(BLOCKED,step(atLimit,f.source.copy(),copy(city)).decision());
        assertEquals(before,CityLifeCodec.encode(city));assertEquals(Long.MAX_VALUE,city.changes());
        assertEquals(f.receipt,f.source.pending);assertEquals(100,f.source.cash);
        var accepted=delivered(1);var reopened=copy(accepted.city);reopened.changes=Long.MAX_VALUE;
        String saved=CityLifeCodec.encode(reopened);
        assertEquals(FiniteGoodsIntakeResult.ALREADY_ACCEPTED,reopened.settleFiniteGoodsIntake(accepted.receipt,IRON));
        assertEquals(saved,CityLifeCodec.encode(reopened));assertEquals(Long.MAX_VALUE,reopened.changes());
    }
}
