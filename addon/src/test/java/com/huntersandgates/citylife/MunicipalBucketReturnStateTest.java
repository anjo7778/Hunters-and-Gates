package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Saved record/ownership checks, not native movement or inventory proof. */
final class MunicipalBucketReturnStateTest {
    private static final String CIVIC="f/0/0/government/0",SOURCE="f/0/0/workshop/0";
    private static CityLifeState state(){
        var s=new CityLifeState();assertTrue(s.bind("a".repeat(64)));
        s.registerFacility("f/0/0/house/0","HOUSE",0,0,"Home");
        s.registerFacility(CIVIC,"GOVERNMENT",0,0,"Civic");
        s.registerFacility(SOURCE,"WORKSHOP",0,0,"Workshop");
        assertFalse(s.civilians().isEmpty());return s;
    }
    private static RepairJob water(CityLifeState s){
        var b=new RepairBlock(new Position(4,81,4),"minecraft:water_cauldron",Map.of("level","3"));
        var j=new RepairJob(UUID.randomUUID(),CIVIC,List.of(b),7,RepairWork.WATER_REFILL);
        s.repairs.put(j.id,j);return j;
    }
    private static RepairJob reload(CityLifeState s,RepairJob j){return CityLifeCodec.decode(CityLifeCodec.encode(s)).repairs.get(j.id);}
    private static UUID worker(CityLifeState s){return s.civilians().iterator().next().id();}
    @Test void pendingAndCollectedReturnAreExclusiveAndRoundTrip(){
        var s=state();var j=water(s);j.cursor=1;j.restored=1;j.repairWorker=worker(s);j.bucketReturn=true;
        assertTrue(reload(s,j).bucketReturnPending());assertEquals(j.repairWorker,reload(s,j).repairWorker);
        j.repairCargo=new RepairCargo(SOURCE,j.repairWorker,"minecraft:bucket",0);
        assertThrows(RuntimeException.class,()->reload(s,j));
        j.bucketReturn=null;j.repairWorker=null;
        assertEquals(j.repairCargo,reload(s,j).repairCargo);
        assertTrue(reload(s,j).emptyBucketCargo());assertFalse(reload(s,j).bucketReturnPending());
        j.repairCargo=null;assertFalse(CityLifeCodec.encode(s).contains("\"bucketReturn\""));
        assertFalse(reload(s,j).bucketReturnPending());
    }
    @Test void noEmptyCargoOrReturnDutyForUnpaidOrIncompleteRefill(){
        var s=state();var j=water(s);j.repairWorker=worker(s);j.bucketReturn=true;
        assertThrows(RuntimeException.class,()->reload(s,j));j.cursor=1;
        assertThrows(RuntimeException.class,()->reload(s,j));j.restored=1;j.repairWorker=null;
        assertThrows(RuntimeException.class,()->reload(s,j));
        j.bucketReturn=null;j.restored=0;j.repairCargo=new RepairCargo(SOURCE,worker(s),"minecraft:bucket",0);
        assertThrows(RuntimeException.class,()->reload(s,j));
        j.cursor=0;j.restored=0;assertThrows(RuntimeException.class,()->reload(s,j));
        j.repairCargo=null;var json=JsonParser.parseString(CityLifeCodec.encode(s)).getAsJsonObject();
        json.getAsJsonArray("repairs").get(0).getAsJsonObject().addProperty("bucketReturn",false);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(json.toString()));
    }
    @Test void oneCarrierCannotOwnTwoReturnJobsAndOldIncomingCargoRemainsValid(){
        var s=state();var a=water(s);var b=water(s);a.cursor=1;a.restored=1;b.cursor=1;b.restored=1;
        a.repairCargo=new RepairCargo(SOURCE,worker(s),"minecraft:bucket",0);
        b.repairCargo=a.repairCargo;
        assertThrows(RuntimeException.class,()->reload(s,a));
        b.repairCargo=null;b.bucketReturn=true;b.repairWorker=worker(s);
        assertThrows(RuntimeException.class,()->reload(s,a));
        b.bucketReturn=null;b.repairWorker=null;b.cursor=0;b.restored=0;
        a.repairCargo=null;b.repairCargo=new RepairCargo(SOURCE,worker(s),"minecraft:water_bucket",0);
        assertEquals(b.repairCargo,reload(s,b).repairCargo);
    }
}
