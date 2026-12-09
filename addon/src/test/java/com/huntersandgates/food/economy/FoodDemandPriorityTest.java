package com.huntersandgates.food.economy;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.food.economy.FoodEconomy.*;

final class FoodDemandPriorityTest {
    private static final Position POS=new Position("minecraft:overworld",0,64,0);
    private static FoodEconomy owner(boolean potato){
        var e=new FoodEconomy();e.addBusiness("factory",BusinessKind.WAREHOUSE,"Declared recipe component",POS,1000,128,0);
        e.addCitizen(new UUID(0,1),"Paid chef",CitizenKind.CIVILIAN,POS,30);e.assignWorker(new UUID(0,1),"factory",WorkerRole.CHEF,0,0);
        e.registerRecipe(new FoodCatalog.Recipe("test:ordinary",Set.of(BusinessKind.WAREHOUSE),Map.of("minecraft:cod",1),Map.of("minecraft:cooked_cod",1),100,WorkerRole.CHEF,0,0));
        e.registerRecipe(new FoodCatalog.Recipe("test:funded",Set.of(BusinessKind.WAREHOUSE),Map.of("minecraft:potato",1),Map.of("minecraft:baked_potato",1),100,WorkerRole.CHEF,0,0));
        e.importStock("factory","minecraft:cod",1);if(potato)e.importStock("factory","minecraft:potato",1);
        e.addBusiness("warehouse",BusinessKind.WAREHOUSE,"Existing funded buyer",POS,1000,128,0);
        return e;
    }
    private static FoodDemandPriority priority(FoodEconomy e){return new FoodDemandPriority(e,List.of(new FoodDemandPriority.Need("warehouse",Set.of("factory"),"minecraft:baked_potato",8)));}
    private static WorkGate gate(FoodDemandPriority priority){return new WorkGate(){
        public boolean workAllowed(BusinessView b){return true;}
        public boolean requiresPhysicalDelivery(ShipmentView s){return true;}
        public boolean deliveryArrived(ShipmentView s){return false;}
        public boolean customerPresent(UUID c,String b){return false;}
        public int productionPriority(BusinessView b,FoodCatalog.Recipe r){return priority.production(b,r);}
    };}
    @Test void actualFundedDownstreamDemandSelectsAnExistingRecipeBeforeUnrelatedStandingStock(){
        var e=owner(true);long money=e.totalMoney();var p=priority(e);String before=e.toJson().toString();
        assertEquals(1,p.production(e.business("factory"),e.recipes().stream().filter(r->r.id().equals("test:funded")).findFirst().orElseThrow()));
        assertEquals(before,e.toJson().toString());
        e.tick(0,128,gate(p));
        var jobs=e.toJson().getAsJsonObject("businesses").getAsJsonObject("factory").getAsJsonObject("jobs");
        assertTrue(jobs.has("test:funded"));assertFalse(jobs.has("test:ordinary"));
        assertEquals(0,e.business("factory").stock().getOrDefault("minecraft:baked_potato",0));
        assertEquals(money,e.totalMoney());
        e.tick(99,128,gate(p));assertEquals(0,e.business("factory").stock().getOrDefault("minecraft:baked_potato",0));
    }
    @Test void priorityCannotCreateMissingInputsOrReplaceUnfundedOrdinaryWork(){
        var e=owner(false);long money=e.totalMoney();e.tick(0,128,gate(priority(e)));
        var jobs=e.toJson().getAsJsonObject("businesses").getAsJsonObject("factory").getAsJsonObject("jobs");
        assertFalse(jobs.has("test:funded"));assertTrue(jobs.has("test:ordinary"));assertEquals(money,e.totalMoney());
        var unfunded=owner(true);var row=unfunded.toJson();row.getAsJsonObject("businesses").getAsJsonObject("warehouse").addProperty("balance",0);
        unfunded=FoodEconomy.fromJson(row);assertEquals(0,priority(unfunded).incoming("warehouse","minecraft:baked_potato"));
        unfunded.tick(0,128,gate(priority(unfunded)));
        assertTrue(unfunded.toJson().getAsJsonObject("businesses").getAsJsonObject("factory").getAsJsonObject("jobs").has("test:ordinary"));
    }
    @Test void fundedIncomingPriorityReservesRealStockAndMoneyThenWaitsForOriginalTimeAndArrival(){
        var e=owner(true);var driver=new UUID(0,2);e.addCitizen(driver,"Paid original driver",CitizenKind.CIVILIAN,POS,30);
        e.assignWorker(driver,"factory",WorkerRole.DRIVER,0,0);e.importStock("factory","minecraft:baked_potato",12);
        e.addBusiness("other",BusinessKind.WAREHOUSE,"Ordinary standing buyer",POS,1000,128,0);
        var json=e.toJson();var businesses=json.getAsJsonObject("businesses");var reordered=new com.google.gson.JsonObject();
        for(String id:List.of("factory","other","warehouse"))reordered.add(id,businesses.get(id));json.add("businesses",reordered);e=FoodEconomy.fromJson(json);
        var p=priority(e);var schedule=new FoodDispatchSchedule();var arrived=new java.util.concurrent.atomic.AtomicBoolean(false);
        long money=e.totalMoney();var owner=e;
        var gate=new WorkGate(){
            public boolean workAllowed(BusinessView b){return true;}
            public boolean canWork(WorkerView w){return false;}
            public boolean requiresPhysicalDelivery(ShipmentView shipment){return true;}
            public boolean deliveryArrived(ShipmentView shipment){return arrived.get();}
            public boolean customerPresent(UUID customer,String business){return false;}
            public int deliveryPriority(BusinessView b,String commodity){return p.incoming(b.id(),commodity);}
            public boolean deliveryDispatchAllowed(WorkerView worker,String destination,String commodity){
                return !schedule.yieldInternal(worker.id(),true)||!p.yieldUnrelated(worker,destination,commodity);
            }
            public void deliveryDispatched(ShipmentView shipment){
                if(p.selected(shipment.fromBusiness(),shipment.toBusiness(),shipment.commodity()))schedule.cityDispatched(shipment.courier());
                else schedule.internalDispatched(shipment.courier());
            }
        };
        owner.tick(0,128,gate);assertEquals(1,owner.shipments().size());var shipment=owner.shipments().getFirst();
        assertEquals("warehouse",shipment.toBusiness());assertEquals("minecraft:baked_potato",shipment.commodity());
        assertEquals(12-shipment.quantity(),owner.business("factory").stock().getOrDefault(shipment.commodity(),0));
        assertEquals(0,owner.business("warehouse").stock().getOrDefault(shipment.commodity(),0));
        assertEquals(money,owner.totalMoney());assertEquals(0,p.incoming("warehouse",shipment.commodity()));
        owner.tick(20,128,gate);long due=owner.shipments().getFirst().dueAt();
        owner.tick(due,128,gate);assertEquals(0,owner.business("warehouse").stock().getOrDefault(shipment.commodity(),0));
        assertEquals(0,owner.completedDeliveries());assertEquals(money,owner.totalMoney());
        arrived.set(true);owner.tick(due+20,128,gate);
        assertEquals(shipment.quantity(),owner.business("warehouse").stock().getOrDefault(shipment.commodity(),0));
        assertEquals(1,owner.completedDeliveries());assertTrue(owner.shipments().isEmpty());assertEquals(money,owner.totalMoney());
    }
    @Test void readyUpstreamStockStopsPriorityProductionAndInvalidRequestsCannotCreateDemand(){
        var e=owner(true);var p=priority(e);var recipe=e.recipes().stream().filter(r->r.id().equals("test:funded")).findFirst().orElseThrow();
        e.importStock("factory","minecraft:baked_potato",8);String before=e.toJson().toString();
        assertEquals(0,p.production(e.business("factory"),recipe));assertEquals(before,e.toJson().toString());
        assertThrows(IllegalArgumentException.class,()->new FoodDemandPriority.Need("warehouse",Set.of("factory"),"minecraft:diamond",8));
        assertThrows(IllegalArgumentException.class,()->new FoodDemandPriority.Need("warehouse",Set.of("factory"),"minecraft:baked_potato",9));
        assertEquals(0,e.fundedIncomingNeed("missing","minecraft:baked_potato",8));
        assertEquals(0,e.fundedIncomingNeed("warehouse","minecraft:diamond",8));
    }

}
