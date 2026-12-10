package com.huntersandgates.citylife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Persistence-only production receipts, without any claim of native input,
 * water, world write or collection. Native controls cover those boundaries. */
final class CityConstructionWorkStateTest {
    private static final String SOURCE="f/0/0/workshop/0",TARGET="f/0/0/shop/0";
    private static CityLifeState existing(){
        var state=new CityLifeState();state.bind("b".repeat(64));
        state.registerFacility("f/0/0/apartment/0","APARTMENT",0,0,"Existing apartments");
        state.registerFacility(SOURCE,"WORKSHOP",0,0,"Existing supplier");
        var worker=state.civilians().stream().filter(c->c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED).findFirst().orElseThrow();
        assertTrue(state.employ(worker.id(),SOURCE));
        var project=new DevelopmentProject(TARGET,SOURCE,SOURCE,128,2,393);
        project.worker=worker.id();assertTrue(state.addDevelopment(project));
        state.publicFunds.put(0,state.publicBalance(0)-project.escrow);
        return state;
    }
    private static ConstructionWork held(CityLifeState state){
        var project=state.development();var work=new ConstructionWork(SOURCE);
        work.waterOwned=true;work.target=project.facility;work.product="minecraft:white_concrete";
        work.openedCycle=project.openedCycle;work.workIndex=0;work.worker=project.worker;work.phase=ConstructionWork.Phase.POWDER;
        state.constructionWorks.put(SOURCE,work);return work;
    }
    private static JsonObject json(CityLifeState state){return JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();}
    @Test void eachInterruptedMaterialStageSurvivesWithTheSameOwnerAndNoAccountChange(){
        var state=existing();var work=held(state);long money=state.totalGold();
        for(var phase:List.of(ConstructionWork.Phase.POWDER,ConstructionWork.Phase.BLOCK,ConstructionWork.Phase.COLLECTED)){
            work.phase=phase;String saved=CityLifeCodec.encode(state);var reopened=CityLifeCodec.decode(saved);
            var actual=reopened.constructionWorks.get(SOURCE);
            assertEquals(saved,CityLifeCodec.encode(reopened));assertEquals(money,reopened.totalGold());
            assertEquals(phase,actual.phase);assertEquals(work.worker,actual.worker);assertEquals(work.target,actual.target);
            assertEquals(work.openedCycle,actual.openedCycle);assertEquals(0,reopened.development().cursor());
            assertEquals(0,reopened.development().cargoCount);assertNull(actual.repairJob);
        }
    }
    @Test void receiptCannotChangeProjectSupplierBatchCursorOrIdentity(){
        var state=existing();held(state);var saved=json(state);
        for(var replacement:Map.<String,Object>of("supplier","f/0/0/workshop/1","target","f/0/0/shop/7",
                "worker",UUID.randomUUID().toString(),"openedCycle",3,"workIndex",393,"product","minecraft:diamond").entrySet()){
            var bad=saved.deepCopy();var row=bad.getAsJsonArray("constructionWorks").get(0).getAsJsonObject();
            if(replacement.getValue() instanceof Number n)row.addProperty(replacement.getKey(),n);
            else row.addProperty(replacement.getKey(),replacement.getValue().toString());
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(bad.toString()),replacement.getKey());
        }
        var duplicate=saved.deepCopy();duplicate.getAsJsonArray("constructionWorks").add(duplicate.getAsJsonArray("constructionWorks").get(0).deepCopy());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(duplicate.toString()));
        var forgedRepair=saved.deepCopy();forgedRepair.getAsJsonArray("constructionWorks").get(0).getAsJsonObject().addProperty("repairJob",UUID.randomUUID().toString());
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(forgedRepair.toString()));
    }
    @Test void idleWaterOwnershipRetainsNoPhantomProductAndLegacySavesHaveNoExtension(){
        var state=existing();String old=CityLifeCodec.encode(state);
        assertFalse(json(state).has("constructionWorks"));assertFalse(json(state).has("cityGrowthCursor"));
        assertEquals(old,CityLifeCodec.encode(CityLifeCodec.decode(old)));
        var work=new ConstructionWork(SOURCE);work.waterOwned=true;state.constructionWorks.put(SOURCE,work);
        var reopened=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertTrue(reopened.constructionWorks.get(SOURCE).waterOwned);assertEquals(ConstructionWork.Phase.IDLE,reopened.constructionWorks.get(SOURCE).phase);
        work.product="minecraft:white_concrete";
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
    }
    @Test void originalRepairReceiptCannotTurnIntoAnotherRecordedBlockOrAnotherJob(){
        var state=existing();state.development().worker=null;
        String home="f/0/0/apartment/0";var worker=state.business(SOURCE).employees.iterator().next();
        var job=new RepairJob(UUID.randomUUID(),home,List.of(new RepairBlock(new Position(1,72,1),"minecraft:white_concrete",Map.of())),3);
        state.repairs.put(job.id,job);var work=new ConstructionWork(SOURCE);work.waterOwned=true;
        work.target=home;work.product="minecraft:white_concrete";work.openedCycle=3;work.worker=worker;
        work.workIndex=0;work.repairJob=job.id;work.phase=ConstructionWork.Phase.BLOCK;state.constructionWorks.put(SOURCE,work);
        assertEquals(job.id,CityLifeCodec.decode(CityLifeCodec.encode(state)).constructionWorks.get(SOURCE).repairJob);
        work.product="minecraft:gray_concrete";assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        work.product="minecraft:white_concrete";work.repairJob=UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
    }
    @Test void everyPaidBlueprintMaterialHasBoundedIntakeAndFreightWithoutOpenCatalogFallback(){
        assertEquals(2,DevelopmentPolicy.price("minecraft:smooth_stone"));
        for(var entry:DevelopmentPolicy.prices().entrySet()){
            assertEquals(entry.getValue().longValue(),ConstructionSupplyPolicy.price(entry.getKey()));
            assertTrue(ConstructionSupplyPolicy.freight(entry.getKey(),16));
            assertFalse(ConstructionSupplyPolicy.freight(entry.getKey(),17));
        }
        assertFalse(ConstructionSupplyPolicy.freight("minecraft:diamond",1));
        assertFalse(ConstructionSupplyPolicy.freight("minecraft:sand",0));
        assertEquals(0,ConstructionSupplyPolicy.price(null));
    }
}
