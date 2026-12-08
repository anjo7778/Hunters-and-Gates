package com.huntersandgates.citylife;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Saved ownership/progress contracts only; no synthetic state is native work evidence. */
final class RepairSupportStateTest {
    private static CityLifeState state(){
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        state.registerFacility("f/0/0/house/1","HOUSE",0,0,"Home");
        state.registerFacility("f/0/0/shop/0","SHOP",0,0,"Shop");
        state.registerFacility("f/0/0/workshop/0","WORKSHOP",0,0,"Workshop");
        assertFalse(state.civilians().isEmpty());return state;
    }
    private static RepairBlock door(int x,String half){return new RepairBlock(new Position(x,half.equals("upper")?82:81,4),"minecraft:iron_door",Map.of("half",half));}
    private static RepairBlock floor(int x){return new RepairBlock(new Position(x,80,4),"minecraft:white_concrete",Map.of());}
    private static RepairJob job(CityLifeState state,List<RepairBlock> blocks){
        var job=new RepairJob(UUID.randomUUID(),"f/0/0/shop/0",blocks,7);state.repairs.put(job.id,job);return job;
    }
    private static RepairJob reload(CityLifeState state,RepairJob job){return CityLifeCodec.decode(CityLifeCodec.encode(state)).repairs.get(job.id);}
    private static UUID carrier(CityLifeState state){return state.civilians().iterator().next().id();}
    private static JsonObject row(JsonObject root){return root.getAsJsonArray("repairs").get(0).getAsJsonObject();}

    @Test void omittedOptionalFieldsKeepOriginalRecordsOrderCursorAndMode(){
        var state=state();var job=job(state,List.of(door(4,"upper"),door(4,"lower"),floor(4)));
        job.cursor=1;job.restored=1;
        var json=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        row(json).remove("supportIndex");row(json).remove("paidAhead");row(json).remove("work");
        var loaded=CityLifeCodec.decode(json.toString()).repairs.get(job.id);
        assertEquals(job.id,loaded.id);assertEquals(job.blocks,loaded.blocks);assertEquals(7,loaded.observedCycle);
        assertEquals(1,loaded.cursor);assertEquals(1,loaded.restored);assertEquals(RepairWork.RESTORE_BLOCK,loaded.work);
        assertEquals(-1,loaded.supportIndex);assertTrue(loaded.paidAhead.isEmpty());
    }
    @Test void futureCargoRetainsItsExactIndexUntilPhysicalReturn(){
        var state=state();var job=job(state,List.of(door(4,"lower"),door(4,"upper"),floor(4)));
        job.supportIndex=2;job.repairWorker=carrier(state);
        job.repairCargo=new RepairCargo("f/0/0/workshop/0",job.repairWorker,"minecraft:white_concrete",2);
        long money=state.totalGold();assertEquals(job.repairCargo,reload(state,job).repairCargo);
        job.repairWorker=null; // Native world may already have the externally restored floor.
        assertEquals(job.repairCargo,reload(state,job).repairCargo);assertEquals(money,state.totalGold());
        job.supportIndex=-1;
        assertThrows(RuntimeException.class,()->reload(state,job),"Future custody cannot lose its retained selection while returning");
        job.supportIndex=2;job.repairCargo=new RepairCargo("f/0/0/workshop/0",carrier(state),"minecraft:iron_door",2);
        assertThrows(RuntimeException.class,()->reload(state,job),"A support cargo is the original floor item, not the blocked door item");
    }
    @Test void paidAheadCreditPreservesHistoryPrefixAndJoinsItExactlyOnce(){
        var state=state();var job=job(state,List.of(door(4,"lower"),door(4,"upper"),floor(4)));
        job.supportIndex=2;job.completedRecord(2);
        assertEquals(0,job.cursor);assertEquals(0,job.restored);assertEquals(Set.of(2),job.paidAhead);
        assertEquals(Set.of(2),reload(state,job).paidAhead);
        job.writing=true;state.reconstructionCommit=true;
        String encoded=CityLifeCodec.encode(state);
        assertFalse(encoded.contains("\"writing\""));assertFalse(encoded.contains("\"reconstructionCommit\""));
        var loaded=CityLifeCodec.decode(encoded);assertFalse(loaded.repairs.get(job.id).writing);assertFalse(loaded.reconstructionCommit);
        job.writing=false;state.reconstructionCommit=false;
        job.completedRecord(0);job.cursor++; // The already present paired half has no paid credit.
        assertEquals(2,job.cursor);assertEquals(1,job.restored);assertEquals(Set.of(2),reload(state,job).paidAhead);
        job.acknowledgePaidHead();
        assertTrue(job.complete());assertEquals(2,job.restored);assertTrue(job.paidAhead.isEmpty());
        assertEquals(2,reload(state,job).restored);
        assertThrows(IllegalStateException.class,job::acknowledgePaidHead);
    }
    @Test void multipleDoorsRetainIndependentReceiptsWithoutReordering(){
        var state=state();var original=List.of(door(4,"lower"),door(8,"lower"),floor(4),floor(8));var job=job(state,original);
        job.supportIndex=2;job.completedRecord(2);job.completedRecord(0);
        job.supportIndex=3;job.completedRecord(3);
        assertEquals(1,job.cursor);assertEquals(1,job.restored);assertEquals(Set.of(2,3),reload(state,job).paidAhead);
        job.completedRecord(1);job.acknowledgePaidHead();job.acknowledgePaidHead();
        assertEquals(original,job.blocks);assertTrue(job.complete());assertEquals(4,job.restored);
        assertEquals(original,reload(state,job).blocks);
    }
    @Test void cancellationRetainsOnlyRealPaidCreditsAndOriginalUnpaidCargo(){
        var state=state();var job=job(state,List.of(door(4,"lower"),door(8,"lower"),floor(4),floor(8)));
        job.supportIndex=2;job.completedRecord(2);job.completedRecord(0);job.supportIndex=3;
        job.repairWorker=carrier(state);job.repairCargo=new RepairCargo("f/0/0/workshop/0",job.repairWorker,"minecraft:white_concrete",3);
        var cargo=job.repairCargo;job.repairWorker=null;job.abandonRemaining();
        var loaded=reload(state,job);
        assertTrue(loaded.complete());assertEquals(2,loaded.restored);assertEquals(-1,loaded.supportIndex);
        assertTrue(loaded.paidAhead.isEmpty());assertEquals(cargo,loaded.repairCargo);
    }
    @Test void malformedSelectionsReceiptsAndBroadenedPrefixAreRejected(){
        var state=state();var job=job(state,List.of(door(4,"lower"),door(4,"upper"),floor(4)));
        var baseline=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        for(int index:List.of(-2,0,1,3,128)){
            var changed=baseline.deepCopy();row(changed).addProperty("supportIndex",index);
            assertThrows(RuntimeException.class,()->CityLifeCodec.decode(changed.toString()),"Invalid support index "+index);
        }
        for(List<Integer> values:List.of(List.of(-1),List.of(0),List.of(1),List.of(2,2),List.of(3))){
            var changed=baseline.deepCopy();var indexes=new JsonArray();values.forEach(indexes::add);row(changed).add("paidAhead",indexes);
            assertThrows(RuntimeException.class,()->CityLifeCodec.decode(changed.toString()),"Invalid paid support records "+values);
        }
        job.supportIndex=2;job.paidAhead.add(2);assertThrows(RuntimeException.class,()->reload(state,job));
        job.supportIndex=-1;job.restored=1;assertThrows(RuntimeException.class,()->reload(state,job),"Paid-ahead work cannot broaden restored <= cursor");
        job.restored=0;job.cursor=3;assertThrows(RuntimeException.class,()->reload(state,job),"Completed jobs cannot retain unacknowledged future receipts");
    }
    @Test void paidRecordCannotAlsoRetainAnUnpaidCargo(){
        var state=state();var job=job(state,List.of(door(4,"lower"),door(4,"upper"),floor(4)));
        job.cursor=2;job.restored=1;job.paidAhead.add(2);
        job.repairCargo=new RepairCargo("f/0/0/workshop/0",carrier(state),"minecraft:white_concrete",2);
        assertThrows(RuntimeException.class,()->reload(state,job));
    }
    @Test void waterRefillsCannotAcquireSupportSelectionOrPaidAheadState(){
        var state=state();var block=new RepairBlock(new Position(4,81,4),"minecraft:water_cauldron",Map.of("level","3"));
        var job=new RepairJob(UUID.randomUUID(),"f/0/0/shop/0",List.of(block),7,RepairWork.WATER_REFILL);state.repairs.put(job.id,job);
        assertEquals(-1,reload(state,job).supportIndex);job.supportIndex=0;
        assertThrows(RuntimeException.class,()->reload(state,job));job.supportIndex=-1;job.paidAhead.add(0);
        assertThrows(RuntimeException.class,()->reload(state,job));
    }
    @Test void onlyTheExactLaterOriginalSupportingRecordCanBeSelected(){
        var state=state();var lower=door(4,"lower");var upper=door(4,"upper");var exact=floor(4);
        var job=job(state,List.of(lower,upper,exact));
        assertTrue(job.supports(0,2));assertTrue(job.supports(1,2));assertFalse(job.supports(2,0));
        var beside=new RepairJob(UUID.randomUUID(),job.facility,List.of(lower,floor(5)),7);
        var below=new RepairJob(UUID.randomUUID(),job.facility,List.of(lower,new RepairBlock(new Position(4,79,4),"minecraft:white_concrete",Map.of())),7);
        var foreign=new RepairJob(UUID.randomUUID(),job.facility,List.of(lower,new RepairBlock(exact.position(),"minecraft:diamond_block",Map.of())),7);
        var earlier=new RepairJob(UUID.randomUUID(),job.facility,List.of(exact,lower),7);
        assertFalse(beside.supports(0,1));assertFalse(below.supports(0,1));assertFalse(foreign.supports(0,1));assertFalse(earlier.supports(1,0));
        assertFalse(new RepairJob(UUID.randomUUID(),job.facility,List.of(lower,upper),7).supports(0,2));
    }
}
