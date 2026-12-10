package com.huntersandgates.citylife;

import com.google.gson.*;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalRoadDeferredStateTest {
    private record Fixture(CityLifeState state,RepairJob older,RepairJob waiting){}
    private static Fixture fixture(){
        var state=new CityLifeState();state.bind("a".repeat(64));
        for(String kind:List.of("WORKSHOP","GOVERNMENT","HOSPITAL","APARTMENT"))assertTrue(state.registerFacility("f/1/0/"+kind.toLowerCase(Locale.ROOT)+"/0",kind,1,0,kind));
        var district=new MunicipalDistrict("f/1/0/workshop/0",true,true,true);state.municipalDistricts.put(district.supplier,district);
        state.conduitNetwork=new MunicipalConduitState(MunicipalConduitState.COUNTRY_POLICY,"",Map.of());state.conduitNetwork.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS);state.conduitNetwork.bindCountry(1,"d".repeat(64),20);
        var target=new Position(40,68,50);var cover=new Position(40,69,50);String government="f/1/0/government/0";
        var site=new ConduitRepairSite(state.infrastructureFingerprint(),"e".repeat(64),"d".repeat(64),1,65537,government,target,"WATER");
        var blocks=List.of(new RepairBlock(target,"minecraft:iron_block",Map.of()));
        var older=new RepairJob(UUID.randomUUID(),government,blocks,3,RepairWork.ROAD_CONDUIT_RESTORE,site);
        older.roadAccess=new MunicipalRoadAccessState("e".repeat(64),"NORTH",List.of(new MunicipalRoadAccessState.Part(new RepairBlock(cover,"minecraft:stone",Map.of()),new RepairBlock(cover,"minecraft:cobblestone",Map.of()),"minecraft:cobblestone",1)));
        older.roadAccess.placed=true;older.roadAccess.excavation=1;state.repairs.put(older.id,older);
        var waiting=new RepairJob(UUID.randomUUID(),government,blocks,4,RepairWork.ROAD_CONDUIT_RESTORE,site);waiting.roadDeferred=new RoadDeferred(older.id);state.repairs.put(waiting.id,waiting);
        return new Fixture(state,older,waiting);
    }
    private static JsonObject row(JsonObject root,UUID id){return root.getAsJsonArray("repairs").asList().stream().map(JsonElement::getAsJsonObject).filter(r->r.get("id").getAsString().equals(id.toString())).findFirst().orElseThrow();}
    @Test void secondActualClaimCanWaitForAPlacedOlderTargetWithoutBorrowingItsProgressOrMoney(){
        var f=fixture();long money=f.state.totalGold();String original=CityLifeCodec.encode(f.state);var restored=CityLifeCodec.decode(original);
        assertEquals(original,CityLifeCodec.encode(restored));assertEquals(money,restored.totalGold());
        var waiting=restored.repairs.get(f.waiting.id);assertEquals(f.older.id,waiting.roadDeferred.predecessor());assertNull(waiting.roadAccess);assertNull(waiting.repairWorker);assertNull(waiting.repairCargo);assertFalse(waiting.complete());
        assertEquals(f.older.blocks,waiting.blocks,"The second actual fault retains its original target receipt, not a before-image invented from later air");
    }
    @Test void aReleasedDependencyRemainsAnInspectionHoldRatherThanLegacyExposedWriteAuthority(){
        var f=fixture();f.older.roadAccess.backfill=1;f.older.cursor=1;f.waiting.roadDeferred=new RoadDeferred(null);
        var saved=CityLifeCodec.encode(f.state);var restored=CityLifeCodec.decode(saved);var waiting=restored.repairs.get(f.waiting.id);
        assertNotNull(waiting.roadDeferred);assertNull(waiting.roadDeferred.predecessor());assertNull(waiting.roadAccess);assertEquals(0,waiting.cursor);assertEquals(saved,CityLifeCodec.encode(restored));
        var row=row(JsonParser.parseString(saved).getAsJsonObject(),waiting.id);assertEquals(0,row.getAsJsonObject("roadDeferred").size());
    }
    @Test void deferredClaimsRejectCrewCargoProgressReplayUnknownFieldsAndUnpaidDuplicateTargets(){
        var f=fixture();String saved=CityLifeCodec.encode(f.state);var person=f.state.civilians().stream().filter(c->c.country()==1).findFirst().orElseThrow();
        for(int fault=0;fault<12;fault++){
            var root=JsonParser.parseString(saved).getAsJsonObject();var pending=row(root,f.waiting.id);var older=row(root,f.older.id);
            switch(fault){
                case 0->pending.getAsJsonObject("roadDeferred").addProperty("predecessor",f.waiting.id.toString());
                case 1->pending.getAsJsonObject("roadDeferred").addProperty("predecessor",UUID.randomUUID().toString());
                case 2->pending.add("roadAccess",older.get("roadAccess").deepCopy());
                case 3->pending.addProperty("repairWorker",person.id().toString());
                case 4->{var cargo=new JsonObject();cargo.addProperty("supplier","f/1/0/workshop/0");cargo.addProperty("carrier",person.id().toString());cargo.addProperty("item","minecraft:iron_block");cargo.addProperty("cursor",0);pending.add("repairCargo",cargo);}
                case 5->pending.addProperty("cursor",1);
                case 6->pending.addProperty("restored",1);
                case 7->pending.getAsJsonObject("roadDeferred").addProperty("ready",true);
                case 8->older.getAsJsonObject("roadAccess").addProperty("placed",false);
                case 9->pending.remove("conduitSite");
                case 10->{var duplicate=pending.deepCopy();duplicate.addProperty("id",UUID.randomUUID().toString());root.getAsJsonArray("repairs").add(duplicate);}
                case 11->{older.add("roadDeferred",new JsonObject());older.remove("roadAccess");}
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),"Invalid/replayable deferred native claim "+fault);
        }
    }
    @Test void originalNonDeferredRowsKeepTheirExistingSerializedShape(){
        var f=fixture();f.state.repairs.remove(f.waiting.id);var root=JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();assertFalse(row(root,f.older.id).has("roadDeferred"));
        assertEquals(root.toString(),CityLifeCodec.encode(CityLifeCodec.decode(root.toString())));
    }
}
