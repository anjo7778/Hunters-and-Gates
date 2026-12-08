package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityDevelopmentStateTest {
    private static CityLifeState project(){
        var state=new CityLifeState();state.bind("c".repeat(64));
        state.registerFacility("f/0/0/apartment/0","APARTMENT",0,0,"Existing homes");
        state.registerFacility("f/0/0/workshop/0","WORKSHOP",0,0,"Existing workshop");
        state.registerFacility("f/0/0/government/0","GOVERNMENT",0,0,"Existing civic building");
        state.development=new DevelopmentProject("f/0/0/shop/0","f/0/0/workshop/0","f/0/0/government/0",128,10,400);
        state.publicFunds.put(0,state.publicBalance(0)-state.development.escrow);
        return state;
    }
    @Test void constructionEscrowIsExistingMoneyAndSurvivesCodecWithoutCreatingBusiness(){
        var state=project();long total=state.totalGold(),publicGold=state.publicBalance(0);
        assertEquals(state.initialCapital(),total);assertNull(state.property(state.development.facility));
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(total,loaded.totalGold());assertEquals(publicGold,loaded.publicBalance(0));
        assertEquals(5400,loaded.development.escrow);assertEquals(400,loaded.development.steps);
        assertNull(loaded.business(loaded.development.facility));
        loaded.development.cursor=3;loaded.development.escrow-=3;loaded.business(loaded.development.supplier).cash+=3;
        assertEquals(total,CityLifeCodec.decode(CityLifeCodec.encode(loaded)).totalGold());
    }
    @Test void mutatedBudgetPrematureCommissioningAndUnsupportedCargoAreRejected(){
        var state=project();var root=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        root.getAsJsonObject("development").addProperty("escrow",5399);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()));
        root.getAsJsonObject("development").addProperty("escrow",5400);root.getAsJsonObject("development").addProperty("commissioned",true);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()));
        root.getAsJsonObject("development").addProperty("commissioned",false);root.getAsJsonObject("development").addProperty("cargoItem","minecraft:diamond");
        root.getAsJsonObject("development").addProperty("cargoCount",1);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()));
    }
    @Test void workforceCannotOwnConstructionAndRepairAtTheSameTime(){
        var state=project();var worker=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(worker.id(),state.development.supplier));state.development.worker=worker.id();
        state.development.cargoItem="minecraft:white_concrete";state.development.cargoCount=3;
        assertEquals(3,CityLifeCodec.decode(CityLifeCodec.encode(state)).development.cargoCount);
        var repair=new RepairJob(UUID.randomUUID(),"f/0/0/government/0",List.of(new RepairBlock(new Position(2,80,2),"minecraft:iron_block",Map.of())),9);
        repair.repairWorker=worker.id();state.repairs.put(repair.id,repair);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
    }
    @Test void interruptedConstructionRepairsKeepTheirPaidCursorAndCannotMintEscrow(){
        var state=project();var p=state.development;p.cursor=2;p.escrow-=2;state.business(p.supplier).cash+=2;p.repairIndex=0;
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(2,loaded.development.cursor);assertEquals(5398,loaded.development.escrow);assertEquals(0,loaded.development.repairIndex);
        var json=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();json.getAsJsonObject("development").addProperty("repairIndex",2);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(json.toString()));
        json.getAsJsonObject("development").remove("repairIndex");
        assertEquals(-1,CityLifeCodec.decode(json.toString()).development.repairIndex,"Earlier project saves default to no detected damage");
    }
    @Test void externallyRestoredFinalRepairRetainsAnExactPendingReturnReceipt(){
        var state=project();var p=state.development;
        p.cursor=p.steps;p.escrow-=p.steps;state.business(p.supplier).cash+=p.steps;
        var worker=state.civilians().stream().filter(c->c.job()!=Job.STUDENT).findFirst().orElseThrow();state.employ(worker.id(),p.supplier);
        p.worker=worker.id();p.repairIndex=0;p.cargoItem="minecraft:iron_bars";p.cargoCount=1;p.cargoReturn=true;
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(loaded.development.cargoReturn);assertEquals(0,loaded.development.repairIndex);assertEquals(1,loaded.development.cargoCount);
        var json=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();json.getAsJsonObject("development").addProperty("repairIndex",-1);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(json.toString()),"Final-cursor cargo needs its retained original repair receipt");
        json.getAsJsonObject("development").addProperty("repairIndex",0);json.getAsJsonObject("development").addProperty("cargoCount",2);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(json.toString()),"A return flag cannot invent a second replacement item");
    }
    @Test void refillWorkHasExactPersistenceAndLegacyDefaultsRemainReconstruction(){
        var state=project();var block=new RepairBlock(new Position(4,81,4),"minecraft:water_cauldron",Map.of("level","3"));
        var refill=new RepairJob(UUID.randomUUID(),"f/0/0/government/0",List.of(block),1,RepairWork.WATER_REFILL);
        state.repairs.put(refill.id,refill);
        assertEquals(RepairWork.WATER_REFILL,CityLifeCodec.decode(CityLifeCodec.encode(state)).repairs.get(refill.id).work());
        var old=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();old.getAsJsonArray("repairs").get(0).getAsJsonObject().remove("work");
        assertEquals(RepairWork.RESTORE_BLOCK,CityLifeCodec.decode(old.toString()).repairs.get(refill.id).work());
        assertThrows(IllegalArgumentException.class,()->new RepairJob(UUID.randomUUID(),refill.facility,List.of(new RepairBlock(block.position(),block.block(),Map.of("level","1"))),1,RepairWork.WATER_REFILL));
    }
    @Test void registrationAdmissionRejectsExistingLotsAndFullRegistriesBeforeNewEscrow(){
        var state=project();
        String shop=state.development.facility,house="f/0/0/house/0";
        long money=state.totalGold(),treasury=state.publicBalance(0);
        assertTrue(CityDevelopment.registrationAvailable(state,shop,false));
        assertTrue(CityDevelopment.registrationAvailable(state,house,true));
        assertTrue(state.registerFacility(shop,"SHOP",0,0,"New shop"));
        assertFalse(CityDevelopment.registrationAvailable(state,shop,false));
        assertFalse(CityDevelopment.registrationAvailable(state,shop,true));
        assertTrue(state.registerFacility(house,"HOUSE",0,0,"Existing home"));
        assertFalse(CityDevelopment.registrationAvailable(state,house,true));
        assertEquals(money,state.totalGold());
        assertEquals(treasury-5000,state.publicBalance(0));
        // Deliberately saturate the existing indexes with test-only entries:
        // the admission predicate must neither allocate nor mutate anything.
        String other="f/0/0/shop/1";
        var company=state.business(shop);
        for(int i=0;state.businesses.size()<CityLifeState.MAX_BUSINESSES;i++)
            state.businesses.put("test-business-"+i,company);
        assertFalse(CityDevelopment.registrationAvailable(state,other,false));
        assertTrue(CityDevelopment.registrationAvailable(state,"f/0/0/house/2",true));
        var property=state.property(house);
        for(int i=0;state.properties.size()<CityLifeState.MAX_PROPERTIES;i++)
            state.properties.put("test-property-"+i,property);
        assertFalse(CityDevelopment.registrationAvailable(state,other,false));
        assertFalse(CityDevelopment.registrationAvailable(state,"f/0/0/house/2",true));
    }
    @Test void pendingProjectsReserveRegistrySlotsWithoutBlockingTheirOwnCommissioning(){
        var state=project();String secondSource="f/0/1/workshop/0",secondShop="f/0/1/shop/0";
        assertTrue(state.registerFacility(secondSource,"WORKSHOP",0,1,"Second original workshop"));
        var second=new DevelopmentProject(secondShop,secondSource,secondSource,128,10,400);
        assertTrue(state.addDevelopment(second));state.publicFunds.put(0,state.publicBalance(0)-second.escrow);
        // Capacity-only fixtures deliberately fill indexes with existing values;
        // no malformed fixture entry is offered as valid persisted world state.
        var company=state.business(secondSource);
        for(int i=0;state.businesses.size()<CityLifeState.MAX_BUSINESSES-2;i++)state.businesses.put("capacity-business-"+i,company);
        long treasury=state.publicBalance(0),changes=state.changes();
        assertFalse(CityDevelopment.registrationAvailable(state,"f/0/2/shop/0",false));
        assertTrue(CityDevelopment.registrationAvailable(state,state.development.facility,false));
        assertTrue(CityDevelopment.registrationAvailable(state,secondShop,false));
        assertTrue(CityDevelopment.registrationAvailable(state,"f/0/2/house/0",true));
        var property=state.property(secondSource);
        for(int i=0;state.properties.size()<CityLifeState.MAX_PROPERTIES-2;i++)state.properties.put("capacity-property-"+i,property);
        assertFalse(CityDevelopment.registrationAvailable(state,"f/0/2/house/0",true));
        assertTrue(CityDevelopment.registrationAvailable(state,state.development.facility,false));
        assertTrue(CityDevelopment.registrationAvailable(state,secondShop,false));
        assertEquals(treasury,state.publicBalance(0));assertEquals(changes,state.changes());
    }
}
