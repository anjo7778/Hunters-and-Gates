package com.huntersandgates.citylife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Persistence representation controls. The separate native two-process gate
 * still owns proof of an actual saved death and recovered physical item. */
final class RepairPropertyEncodingTest {
    private static final String SOURCE="f/0/0/workshop/0",SITE="f/0/0/government/0";
    private static final UUID JOB=UUID.fromString("f207d3d0-00ca-47aa-b8ee-3107fd87f5e4");
    private static CityLifeState state(){
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        assertTrue(state.registerFacility("f/0/0/apartment/0","APARTMENT",0,0,"Home"));
        assertTrue(state.registerFacility(SOURCE,"WORKSHOP",0,0,"Workshop"));
        assertTrue(state.registerFacility(SITE,"GOVERNMENT",0,0,"Worksite"));
        var worker=state.civilians().stream().filter(c->c.job()!=Job.STUDENT&&c.job()!=Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
        assertTrue(state.employ(worker.id(),SOURCE));
        var blocks=List.of(door("lower",81),door("upper",82),
                new RepairBlock(new Position(8,80,8),"minecraft:white_concrete",Map.of()));
        var job=new RepairJob(JOB,SITE,blocks,7);job.supportIndex=2;job.repairWorker=worker.id();
        job.repairCargo=new RepairCargo(SOURCE,worker.id(),"minecraft:white_concrete",2);
        state.repairs.put(job.id(),job);
        worker.health=0;worker.routine=Routine.DECEASED;worker.trip=null;
        worker.workCargoDeath=new ConfirmedWorkCargoDeath(WorkCargoKind.REPAIR,JOB.toString(),SOURCE,
                job.repairCargo.item(),1,2,"minecraft:overworld",8.125,81.75,-12.5);
        return state;
    }
    private static RepairBlock door(String half,int y){
        return new RepairBlock(new Position(8,y,8),"minecraft:iron_door",
                Map.of("powered","false","open","true","hinge","left","half",half,"facing","north"));
    }
    private static JsonObject block(JsonObject root,int index){
        return root.getAsJsonArray("repairs").get(0).getAsJsonObject().getAsJsonArray("blocks").get(index).getAsJsonObject();
    }
    @Test void canonicalPropertiesPreserveExactOriginalRecordsCustodyAndAccounts(){
        var state=state();var original=state.repairs.get(JOB);long money=state.totalGold(),treasury=state.publicBalance(0);
        var proof=state.civilian(original.repairWorker).workCargoDeath();
        String encoded=CityLifeCodec.encode(state);var root=JsonParser.parseString(encoded).getAsJsonObject();
        for(int i=0;i<2;i++){
            var properties=block(root,i).getAsJsonObject("properties");
            assertEquals(List.of("facing","half","hinge","open","powered"),new ArrayList<>(properties.keySet()));
            assertEquals(original.blocks.get(i).properties(),properties.entrySet().stream()
                    .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey,e->e.getValue().getAsString())));
            assertEquals(i==0?"lower":"upper",properties.get("half").getAsString());
            assertTrue(properties.entrySet().stream().allMatch(e->e.getValue().isJsonPrimitive()&&e.getValue().getAsJsonPrimitive().isString()));
        }
        assertEquals(0,block(root,2).getAsJsonObject("properties").size());
        var loaded=CityLifeCodec.decode(encoded);var repair=loaded.repairs.get(JOB);
        assertEquals(original.blocks,repair.blocks);assertEquals(original.repairCargo,repair.repairCargo);
        assertEquals(original.repairWorker,repair.repairWorker);assertEquals(2,repair.supportIndex);
        assertEquals(0,repair.cursor);assertEquals(0,repair.restored);assertTrue(repair.paidAhead.isEmpty());
        assertEquals(proof,loaded.civilian(repair.repairWorker).workCargoDeath());
        assertEquals(money,loaded.totalGold());assertEquals(treasury,loaded.publicBalance(0));
        assertEquals(encoded,CityLifeCodec.encode(loaded));
        assertEquals(money,state.totalGold());assertEquals(treasury,state.publicBalance(0));
        assertSame(original,state.repairs.get(JOB));assertSame(proof,state.civilian(original.repairWorker).workCargoDeath());
    }
    @Test void legacyPropertyOrderLoadsWithoutWeakeningStrictSavedTypesOrFields(){
        String canonical=CityLifeCodec.encode(state());var legacy=JsonParser.parseString(canonical).getAsJsonObject();
        for(int i=0;i<2;i++){
            var row=block(legacy,i);var properties=row.getAsJsonObject("properties");
            var keys=new ArrayList<>(properties.keySet());Collections.reverse(keys);var reversed=new JsonObject();
            for(String key:keys)reversed.add(key,properties.get(key));
            row.add("properties",reversed);
        }
        assertNotEquals(canonical,legacy.toString());
        assertEquals(JsonParser.parseString(canonical),legacy);
        assertEquals(canonical,CityLifeCodec.encode(CityLifeCodec.decode(legacy.toString())));
        var wrongType=legacy.deepCopy();block(wrongType,0).getAsJsonObject("properties").addProperty("open",true);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(wrongType.toString()));
        var unknown=legacy.deepCopy();block(unknown,0).addProperty("replacement_owner","invented");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(unknown.toString()));
    }
}
