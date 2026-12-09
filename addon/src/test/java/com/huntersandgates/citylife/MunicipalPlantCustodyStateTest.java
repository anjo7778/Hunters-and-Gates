package com.huntersandgates.citylife;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalPlantCustodyStateTest {
    @Test void independentFiniteSuppliersRetainEverySpentCellAndTheLegacyOwner(){
        var state=new CityLifeState();state.bind("c".repeat(64));
        for(int city=0;city<3;city++)state.registerFacility("f/0/"+city+"/workshop/0","WORKSHOP",0,city,"Workshop "+city);
        assertTrue(state.recordMunicipalOre("f/0/0/workshop/0",0));
        assertTrue(state.recordOperatingMunicipalOre("f/0/1/workshop/0",48));
        assertTrue(state.recordOperatingMunicipalOre("f/0/1/workshop/0",62));
        assertTrue(state.recordOperatingMunicipalOre("f/0/2/workshop/0",0));
        assertFalse(state.recordOperatingMunicipalOre("f/0/1/workshop/0",62));
        assertFalse(state.recordOperatingMunicipalOre("f/0/1/workshop/0",63));
        assertFalse(state.recordOperatingMunicipalOre("f/0/0/workshop/0",1));
        assertFalse(state.recordMunicipalOre("f/0/1/workshop/0",1));
        var encoded=CityLifeCodec.encode(state);var loaded=CityLifeCodec.decode(encoded);
        assertEquals(encoded,CityLifeCodec.encode(loaded));
        assertEquals(1,loaded.municipalOreMask("f/0/0/workshop/0"));
        assertEquals((1L<<48)|(1L<<62),loaded.municipalOperatingOreMask("f/0/1/workshop/0"));
        assertEquals(1,loaded.municipalOperatingOreMask("f/0/2/workshop/0"));
        var malformed=JsonParser.parseString(encoded).getAsJsonObject();
        malformed.getAsJsonArray("municipalOperatingOre").get(0).getAsJsonObject().addProperty("mask",-1);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(malformed.toString()));
        var reverse=new CityLifeState();reverse.bind("b".repeat(64));
        reverse.registerFacility("f/0/0/workshop/0","WORKSHOP",0,0,"First workshop");
        reverse.registerFacility("f/0/0/workshop/1","WORKSHOP",0,0,"Second workshop");
        assertTrue(reverse.recordOperatingMunicipalOre("f/0/0/workshop/0",62));
        assertFalse(reverse.recordMunicipalOre("f/0/0/workshop/0",0));
        assertFalse(reverse.recordMunicipalOre("f/0/0/workshop/1",0));
    }

    @Test void carriedPlainPlantMaterialSurvivesTheExistingSocietyCodecWithoutPayment(){
        var state=state();var row=job(state);var rows=new JsonArray();rows.add(row);
        long funds=state.totalGold();MunicipalPlantOperations.read(state,rows);
        String encoded=CityLifeCodec.encode(state);var loaded=CityLifeCodec.decode(encoded);
        assertEquals(encoded,CityLifeCodec.encode(loaded));assertEquals(funds,loaded.totalGold());
        var cargo=loaded.plantOperations.get("f/0/0/government/0");
        assertEquals(MunicipalPlantOperations.Phase.CARRY,cargo.phase());assertEquals(7,cargo.count());
        assertEquals("minecraft:oak_log",cargo.item());
        assertTrue(MunicipalPlantOperations.assigned(loaded,loaded.civilian(cargo.worker())));
        assertTrue(MunicipalPlantOperations.holdsProperty(loaded,"f/0/0/workshop/0"));
    }

    @Test void forgedCargoAndConcurrentAssignmentsAreRejectedByTheExistingSave(){
        for(String defect:List.of("quantity","fuel","bank","phase","item","source","duplicate")){
            var state=state();var row=job(state);var rows=new JsonArray();rows.add(row);
            switch(defect){
                case "quantity"->row.addProperty("count",9);
                case "fuel"->{row.addProperty("work","FUEL");row.addProperty("item","minecraft:coal");row.addProperty("count",2);}
                case "bank"->row.addProperty("bank",3);
                case "phase"->row.addProperty("phase","PICKUP");
                case "item"->row.addProperty("item","minecraft:diamond");
                case "source"->row.addProperty("supplier","f/0/0/house/0");
                case "duplicate"->rows.add(row.deepCopy());
            }
            assertThrows(RuntimeException.class,()->{
                MunicipalPlantOperations.read(state,rows);CityLifeCodec.decode(CityLifeCodec.encode(state));
            },defect);
        }
        var state=state();var rows=new JsonArray();rows.add(job(state));MunicipalPlantOperations.read(state,rows);
        var cargo=state.plantOperations.values().iterator().next();
        var damage=new CityLifeState.RepairBlock(new CityLifeState.Position(0,1,0),"minecraft:copper_block",java.util.Map.of());
        var repair=new CityLifeState.RepairJob(java.util.UUID.randomUUID(),cargo.facility(),List.of(damage),0);
        repair.repairWorker=cargo.worker();state.repairs.put(repair.id,repair);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
    }

    @Test void unusedExtensionDoesNotChangeTheLegacySerializedFields(){
        String encoded=CityLifeCodec.encode(state());
        assertFalse(encoded.contains("plantOperations"));assertFalse(encoded.contains("municipalOperatingOre"));
        assertEquals(encoded,CityLifeCodec.encode(CityLifeCodec.decode(encoded)));
    }

    @Test void publicDepotBarrelKeepsItsActualSourceAcrossInterruption(){
        var state=state();var worker=state.business("f/0/0/workshop/0").employees.iterator().next();
        var block=new CityLifeState.RepairBlock(new CityLifeState.Position(6,1,12),"minecraft:barrel",
                java.util.Map.of("facing","north","open","false"));
        var job=new CityLifeState.RepairJob(java.util.UUID.randomUUID(),"f/0/0/workshop/0",List.of(block),0);
        job.repairWorker=worker;job.repairCargo=new CityLifeState.RepairCargo("f/0/0/government/0",worker,"minecraft:barrel",0);
        state.repairs.put(job.id,job);long gold=state.totalGold();
        var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals("f/0/0/government/0",loaded.repairs.get(job.id).repairCargo.supplier());
        assertEquals(gold,loaded.totalGold());
        // Cancelling work releases the employee without deleting the actual
        // barrel's unpaid return obligation or changing its original source.
        job.repairWorker=null;job.cursor=1;
        assertNotNull(CityLifeCodec.decode(CityLifeCodec.encode(state)).repairs.get(job.id).repairCargo);
        job.repairCargo=new CityLifeState.RepairCargo("f/0/0/government/0",worker,"minecraft:furnace",0);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
        job.repairCargo=new CityLifeState.RepairCargo("f/0/0/house/0",worker,"minecraft:barrel",0);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)));
    }

    private static CityLifeState state(){
        var state=new CityLifeState();state.bind("d".repeat(64));
        state.registerFacility("f/0/0/government/0","GOVERNMENT",0,0,"Government");
        state.registerFacility("f/0/0/workshop/0","WORKSHOP",0,0,"Workshop");
        state.registerFacility("f/0/0/house/0","HOUSE",0,0,"House");
        state.registerFacility("f/0/0/house/1","HOUSE",0,0,"Inhabited house");
        var person=state.civilians.values().stream().filter(c->c.job!=CityLifeState.Job.STUDENT).findFirst().orElseThrow();
        assertTrue(state.employ(person.id,"f/0/0/workshop/0"));
        return state;
    }
    private static JsonObject job(CityLifeState state){
        var row=new JsonObject();row.addProperty("facility","f/0/0/government/0");row.addProperty("supplier","f/0/0/workshop/0");
        row.addProperty("worker",state.business("f/0/0/workshop/0").employees.iterator().next().toString());
        row.addProperty("work","INPUT");row.addProperty("bank",0);row.addProperty("item","minecraft:oak_log");
        row.addProperty("phase","CARRY");row.addProperty("count",7);return row;
    }
}
