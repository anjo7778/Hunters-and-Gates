package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RepairObservationBatchesTest {
    private static RepairBlock brick(int x,int y,int z){
        return new RepairBlock(new Position(x,y,z),"minecraft:bricks",Map.of());
    }
    @Test void smallObservationsKeepTheirExistingExactOrder(){
        var blocks=List.of(brick(2,80,0),brick(0,81,0),brick(1,80,0));
        assertEquals(List.of(blocks),CityReconstruction.observationBatches(blocks));
        assertEquals(List.of(),CityReconstruction.observationBatches(List.of()));
    }
    @Test void largeObservationPreservesEveryDistinctRecordAndDoorSupport(){
        var blocks=new ArrayList<RepairBlock>();
        for(int i=0;i<127;i++)blocks.add(brick(i,80,0));
        var lower=new RepairBlock(new Position(127,81,0),"minecraft:iron_door",Map.of("half","lower"));
        var upper=new RepairBlock(new Position(127,82,0),"minecraft:iron_door",Map.of("half","upper"));
        var floor=brick(127,80,0);
        blocks.add(lower);blocks.add(upper);
        for(int i=128;i<255;i++)blocks.add(brick(i,80,0));
        blocks.add(floor);
        var batches=CityReconstruction.observationBatches(blocks);
        assertTrue(batches.size()>1);
        assertTrue(batches.stream().allMatch(b->!b.isEmpty()&&b.size()<=128));
        assertEquals(blocks.size(),batches.stream().mapToInt(List::size).sum());
        assertEquals(java.util.Set.copyOf(blocks),java.util.Set.copyOf(batches.stream().flatMap(List::stream).toList()));
        assertEquals(batches,CityReconstruction.observationBatches(blocks));
        var paired=batches.stream().filter(b->b.contains(lower)).findFirst().orElseThrow();
        assertTrue(paired.containsAll(List.of(lower,upper,floor)));
        assertTrue(paired.indexOf(lower)<paired.indexOf(floor));
        var state=new CityLifeState();state.bind("c".repeat(64));
        String facility="f/0/0/shop/0";
        state.registerFacility(facility,"SHOP",0,0,"Observed shop");
        for(var batch:batches){
            var job=new RepairJob(UUID.randomUUID(),facility,batch,1);
            state.repairs.put(job.id,job);
        }
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(batches,restored.repairs().stream().map(RepairJob::blocks).toList());
        assertEquals(state.totalGold(),restored.totalGold());
    }
}
