package com.huntersandgates.citylife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Save/custody controls only; native inventory and trips are separate gates. */
final class MunicipalBucketReturnStateTest {
    private static final String SITE="f/0/0/government/0",SOURCE="f/0/0/workshop/0";
    private static CityLifeState state(){
        var s=new CityLifeState();assertTrue(s.bind("a".repeat(64)));
        // The original populated home is HOUSE/1; reserved HOUSE/0 admits no new residents.
        s.registerFacility("f/0/0/house/1","HOUSE",0,0,"Home");
        s.registerFacility(SITE,"GOVERNMENT",0,0,"Cistern");
        s.registerFacility(SOURCE,"WORKSHOP",0,0,"Supplier");
        s.registerFacility("f/0/0/shop/0","SHOP",0,0,"Shop");
        return s;
    }
    private static RepairJob refill(CityLifeState s){
        var block=new RepairBlock(new Position(8,81,16),"minecraft:water_cauldron",Map.of("level","3"));
        var job=new RepairJob(UUID.randomUUID(),SITE,List.of(block),7,RepairWork.WATER_REFILL);
        s.repairs.put(job.id,job);return job;
    }
    private static UUID worker(CityLifeState s){return s.civilians().iterator().next().id();}
    private static RepairJob load(CityLifeState s,RepairJob job){return CityLifeCodec.decode(CityLifeCodec.encode(s)).repairs.get(job.id);}
    private static JsonObject row(JsonObject root){return root.getAsJsonArray("repairs").get(0).getAsJsonObject();}
    private static void complete(RepairJob job){job.cursor=1;job.restored=1;job.bucketReturn=true;}

    @Test void legacyJobsWithoutReturnFieldDoNotAcquireContainersOrAssignments(){
        var s=state();var job=refill(s);job.cursor=1;job.restored=1;
        var json=JsonParser.parseString(CityLifeCodec.encode(s)).getAsJsonObject();row(json).remove("bucketReturn");
        var saved=CityLifeCodec.decode(json.toString()).repairs.get(job.id);
        assertTrue(saved.complete());assertEquals(job.blocks,saved.blocks);assertEquals(1,saved.restored);
        assertFalse(saved.bucketReturn);assertNull(saved.repairWorker);assertNull(saved.repairCargo);
        assertEquals(s.totalGold(),CityLifeCodec.decode(json.toString()).totalGold());
    }
    @Test void completedReturnCanWaitAtNativeLockerWithoutInventingCarriedInput(){
        var s=state();var job=refill(s);complete(job);long money=s.totalGold();
        var saved=load(s,job);assertTrue(saved.complete());assertTrue(saved.bucketReturn);
        assertNull(saved.repairCargo);assertNull(saved.repairWorker);assertEquals(1,saved.restored);
        job.repairWorker=worker(s);saved=load(s,job);
        assertEquals(job.repairWorker,saved.repairWorker);assertNull(saved.repairCargo);
        assertEquals(money,CityLifeCodec.decode(CityLifeCodec.encode(s)).totalGold());
    }
    @Test void oneActualReturningBucketRetainsOriginalSourceCarrierAndCompletedCursor(){
        var s=state();var job=refill(s);complete(job);job.repairWorker=worker(s);
        job.repairCargo=new RepairCargo(SOURCE,job.repairWorker,"minecraft:bucket",0);
        job.writing=true;s.reconstructionCommit=true;
        var saved=load(s,job);
        assertEquals(job.repairCargo,saved.repairCargo);assertEquals(job.repairWorker,saved.repairWorker);
        assertTrue(saved.bucketReturn);assertEquals(1,saved.cursor);assertEquals(1,saved.restored);
        assertFalse(saved.writing);assertFalse(CityLifeCodec.decode(CityLifeCodec.encode(s)).reconstructionCommit);
        job.writing=false;s.reconstructionCommit=false;job.repairWorker=null;
        assertEquals(job.repairCargo,load(s,job).repairCargo,"An unavailable carrier retains original custody without another assignment");
    }
    @Test void verifiedExceptionalWorldTransferMayReturnContainerWithoutWorkCredit(){
        var s=state();var job=refill(s);job.cursor=1;job.bucketReturn=true;
        var saved=load(s,job);assertTrue(saved.complete());assertTrue(saved.bucketReturn);assertEquals(0,saved.restored);
        job.repairWorker=worker(s);job.repairCargo=new RepairCargo(SOURCE,job.repairWorker,"minecraft:bucket",0);
        assertEquals(job.repairCargo,load(s,job).repairCargo);assertEquals(0,load(s,job).restored);
        job.repairCargo=null;job.repairWorker=null;job.bucketReturn=false;
        saved=load(s,job);assertFalse(saved.bucketReturn);assertNull(saved.repairCargo);assertEquals(0,saved.restored);
    }
    @Test void pendingOrStructuralOrForeignFacilityCannotClaimRefillRemainder(){
        var s=state();var job=refill(s);job.bucketReturn=true;
        assertThrows(RuntimeException.class,()->load(s,job));
        complete(job);var base=JsonParser.parseString(CityLifeCodec.encode(s)).getAsJsonObject();
        for(String field:List.of("work","facility")){
            var changed=base.deepCopy();row(changed).addProperty(field,field.equals("work")?"RESTORE_BLOCK":"f/0/0/shop/0");
            assertThrows(RuntimeException.class,()->CityLifeCodec.decode(changed.toString()));
        }
        var changed=base.deepCopy();row(changed).addProperty("bucketReturn","true");
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(changed.toString()),"Return receipts remain actual booleans");
    }
    @Test void emptyBucketHasNoMaterialPriceAndCannotBecomeAnOrdinaryDelivery(){
        assertEquals(0,RepairMaterialPolicy.price("minecraft:bucket"));
        assertFalse(RepairMaterialPolicy.canPay(1000,0,0,"minecraft:bucket"));
        assertThrows(IllegalArgumentException.class,()->new RepairCargo(SOURCE,UUID.randomUUID(),"minecraft:bucket",1));
        var s=state();var job=refill(s);job.cursor=1;
        job.repairCargo=new RepairCargo(SOURCE,worker(s),"minecraft:bucket",0);
        assertThrows(RuntimeException.class,()->load(s,job));
        job.bucketReturn=true;assertEquals(job.repairCargo,load(s,job).repairCargo);
        job.repairCargo=new RepairCargo(SOURCE,worker(s),"minecraft:water_bucket",0);
        assertThrows(RuntimeException.class,()->load(s,job),"A completed container receipt cannot authorize another full water delivery");
    }
    @Test void completeWorkerExceptionCannotAuthorizeTwoCrewsOrTwoHeldItems(){
        var s=state();var job=refill(s);complete(job);job.repairWorker=worker(s);
        job.repairCargo=new RepairCargo(SOURCE,job.repairWorker,"minecraft:bucket",0);
        var another=refill(s);another.repairWorker=job.repairWorker;
        assertThrows(RuntimeException.class,()->load(s,job));
        another.repairWorker=null;another.repairCargo=new RepairCargo(SOURCE,job.repairWorker,"minecraft:water_bucket",0);
        assertThrows(RuntimeException.class,()->load(s,job));
        s.repairs.remove(another.id);job.bucketReturn=false;
        assertThrows(RuntimeException.class,()->load(s,job),"Clearing a returned/dropped bucket requires releasing its completed assignment as well");
        job.repairCargo=null;job.repairWorker=null;assertFalse(load(s,job).bucketReturn);
    }
}
