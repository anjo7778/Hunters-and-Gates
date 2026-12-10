package com.huntersandgates.citylife;

import com.google.gson.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.citylife.MunicipalRoadRecoveryState.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalRoadRecoveryStateTest {
    private record Fixture(CityLifeState state,RepairJob job,Civilian deceased){}
    private static Fixture fixture(){
        var state=new CityLifeState();state.bind("a".repeat(64));
        for(String kind:List.of("WORKSHOP","GOVERNMENT","HOSPITAL","APARTMENT"))assertTrue(state.registerFacility("f/1/0/"+kind.toLowerCase(Locale.ROOT)+"/0",kind,1,0,kind));
        var district=new MunicipalDistrict("f/1/0/workshop/0",true,true,true);state.municipalDistricts.put(district.supplier,district);
        state.conduitNetwork=new MunicipalConduitState(MunicipalConduitState.COUNTRY_POLICY,"",Map.of());state.conduitNetwork.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS);state.conduitNetwork.bindCountry(1,"d".repeat(64),20);
        var target=new Position(40,68,50);var cover=new Position(40,69,50);String government="f/1/0/government/0";
        var site=new ConduitRepairSite(state.infrastructureFingerprint(),"e".repeat(64),"d".repeat(64),1,65537,government,target,"WATER");
        var job=new RepairJob(UUID.randomUUID(),government,List.of(new RepairBlock(target,"minecraft:iron_block",Map.of())),3,RepairWork.ROAD_CONDUIT_RESTORE,site);
        job.roadAccess=new MunicipalRoadAccessState("e".repeat(64),"NORTH",List.of(new MunicipalRoadAccessState.Part(new RepairBlock(cover,"minecraft:gray_concrete",Map.of()),new RepairBlock(cover,"minecraft:gray_concrete",Map.of()),"minecraft:gray_concrete",1)));
        var a=job.roadAccess;a.placed=true;a.excavation=1;a.harvested=1;
        var person=state.civilians().stream().filter(c->c.country()==1).findFirst().orElseThrow();person.health=0;person.routine=Routine.DECEASED;a.carrier=person.id;
        a.tool=new MunicipalRoadTool.Lease(state.infrastructureFingerprint(),district.supplier,0,UUID.randomUUID(),Float.floatToRawIntBits(.085f));
        a.settledMaterial=new RepairCargo(district.supplier,person.id,"minecraft:iron_block",0);
        a.recovery=new MunicipalRoadRecoveryState(person.id,"minecraft:overworld",40.75,70,50.5,List.of(new MunicipalRoadRecoveryState.Stack(Kind.MATERIAL,"minecraft:gray_concrete",1,0),new MunicipalRoadRecoveryState.Stack(Kind.TOOL,"minecraft:iron_pickaxe",1,17)),List.of(),null);
        state.repairs.put(job.id,job);return new Fixture(state,job,person);
    }
    private static JsonObject access(JsonObject root){return root.getAsJsonArray("repairs").get(0).getAsJsonObject().getAsJsonObject("roadAccess");}
    @Test void actualPendingCanonicalCountsToolWearAndDeathPoseSurviveWithoutMovingGold(){
        var f=fixture();long gold=f.state.totalGold();String saved=CityLifeCodec.encode(f.state);var restored=CityLifeCodec.decode(saved);
        assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(gold,restored.totalGold());
        var r=restored.repairs.get(f.job.id).roadAccess.recovery;assertEquals(f.deceased.id,r.deceased);assertEquals(40.75,r.x);assertEquals(2,r.pending.size());assertEquals(17,r.pending.getLast().damage());assertTrue(r.drops.isEmpty());assertNull(r.successor);
    }
    @Test void publishedNativeIdentityRemainsDistinctFromPendingEscrow(){
        var f=fixture();var r=f.job.roadAccess.recovery;var actual=r.pending.removeFirst();var id=UUID.randomUUID();r.drops.add(new Drop(id,actual));
        var restored=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).repairs.get(f.job.id).roadAccess.recovery;
        assertEquals(1,restored.pending.size());assertEquals(id,restored.drops.getFirst().entity());assertEquals(actual,restored.drops.getFirst().stack());
    }
    @Test void anExistingSuccessorCanOwnDutyWhileTheSameActualItemsRemainPending(){
        var f=fixture();var a=f.job.roadAccess;var r=a.recovery;long money=f.state.totalGold();
        var successor=f.state.civilians().stream().filter(c->c.country()==1&&!c.id.equals(f.deceased.id)&&c.workplace.isEmpty()&&c.job!=Job.STUDENT&&c.job!=Job.RETIRED).findFirst().orElseThrow();
        assertTrue(f.state.employ(successor.id,a.tool.supplier()));a.carrier=successor.id;f.job.repairWorker=successor.id;r.successor=successor.id;
        String saved=CityLifeCodec.encode(f.state);var restored=CityLifeCodec.decode(saved);var owner=restored.repairs.get(f.job.id);
        assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(money,restored.totalGold());assertEquals(successor.id,owner.repairWorker);assertEquals(successor.id,owner.roadAccess.carrier);
        assertEquals(2,owner.roadAccess.recovery.pending.size());assertTrue(owner.roadAccess.recovery.drops.isEmpty());assertFalse(owner.complete());assertEquals(0,owner.restored);
    }
    @Test void earlierPendingOriginAndOriginalPublishedIdentitySurviveAnotherDeathPose(){
        var f=fixture();var old=f.job.roadAccess.recovery;var originalDrop=UUID.randomUUID();
        var material=old.pending.getFirst().at(new Origin(old.x,old.y,old.z));
        var tool=old.pending.getLast();
        f.job.roadAccess.recovery=new MunicipalRoadRecoveryState(f.deceased.id,"minecraft:overworld",-120.25,71,80.5,
                List.of(material),List.of(new Drop(originalDrop,tool)),null);
        var saved=CityLifeCodec.encode(f.state);var loaded=CityLifeCodec.decode(saved).repairs.get(f.job.id).roadAccess.recovery;
        assertEquals(saved,CityLifeCodec.encode(CityLifeCodec.decode(saved)));
        assertEquals(-120.25,loaded.x);assertEquals(new Origin(40.75,70,50.5),loaded.pending.getFirst().origin());
        assertEquals(originalDrop,loaded.drops.getFirst().entity());assertEquals(17,loaded.drops.getFirst().stack().damage());
        assertEquals(material,material.at(new Origin(1,2,3)),"Already recorded physical origin cannot follow a later carrier");
    }
    @Test void fragmentedRecoveryIsBoundedByActualOriginalEightNativeSlotsAndOneTool(){
        var f=fixture();var r=f.job.roadAccess.recovery;var material=r.pending.removeFirst();
        for(int i=0;i<512;i++)r.pending.add(new MunicipalRoadRecoveryState.Stack(Kind.MATERIAL,material.item(),1,0,new Origin(i,70,50)));
        var saved=CityLifeCodec.encode(f.state);assertEquals(saved,CityLifeCodec.encode(CityLifeCodec.decode(saved)));
        r.pending.add(material);assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(f.state)));
        assertThrows(IllegalArgumentException.class,()->new Origin(Double.NaN,70,0));
        assertThrows(IllegalArgumentException.class,()->new Origin(0,2049,0));
        var root=JsonParser.parseString(saved).getAsJsonObject();var origin=access(root).getAsJsonObject("recovery").getAsJsonArray("pending").get(1).getAsJsonObject().getAsJsonObject("origin");
        origin.addProperty("recreate",true);assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()));
    }
    @Test void exactUnpaidConduitAndCoverRemainSoleEscrowWithoutSalesOrCurrencyChanges(){
        for(boolean conduit:List.of(true,false)){
            var f=fixture();var a=f.job.roadAccess;var r=a.recovery;var source=a.tool.supplier();long money=f.state.totalGold();long sales=f.state.business(source).totalSales;
            var cargo=new RepairCargo(source,f.deceased.id,conduit?"minecraft:iron_block":"minecraft:gray_concrete",0);
            if(conduit){a.placed=false;a.settledMaterial=null;r.unpaidConduit=cargo;}
            else{a.supplyIndex=0;r.unpaidCover=cargo;}
            r.pending.add(new MunicipalRoadRecoveryState.Stack(conduit?Kind.CONDUIT:Kind.COVER,cargo.item(),1,0));
            var saved=CityLifeCodec.encode(f.state);var restored=CityLifeCodec.decode(saved);var held=restored.repairs.get(f.job.id);
            assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(money,restored.totalGold());assertEquals(sales,restored.business(source).totalSales);
            assertNull(held.repairCargo);assertNull(held.roadAccess.coverCargo);assertEquals(cargo,conduit?held.roadAccess.recovery.unpaidConduit:held.roadAccess.recovery.unpaidCover);
            for(int fault=0;fault<4;fault++){
                var root=JsonParser.parseString(saved).getAsJsonObject();var recovery=access(root).getAsJsonObject("recovery");
                var metadata=recovery.getAsJsonObject(conduit?"unpaidConduit":"unpaidCover");
                switch(fault){
                    case 0->recovery.remove(conduit?"unpaidConduit":"unpaidCover");
                    case 1->metadata.addProperty("supplier","f/1/0/hospital/0");
                    case 2->metadata.addProperty("item","minecraft:diamond_block");
                    case 3->recovery.getAsJsonArray("pending").add(recovery.getAsJsonArray("pending").get(2).deepCopy());
                }
                assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()));
            }
        }
    }
    @Test void collectedUnpaidConduitBelongsOnlyToTheSameExistingRecoverySuccessor(){
        var f=fixture();var a=f.job.roadAccess;var r=a.recovery;a.placed=false;a.settledMaterial=null;
        var successor=f.state.civilians().stream().filter(c->c.country()==1&&!c.id.equals(f.deceased.id)&&c.workplace.isEmpty()&&c.job!=Job.STUDENT&&c.job!=Job.RETIRED).findFirst().orElseThrow();
        assertTrue(f.state.employ(successor.id,a.tool.supplier()));a.carrier=successor.id;f.job.repairWorker=successor.id;r.successor=successor.id;
        f.job.repairCargo=new RepairCargo(a.tool.supplier(),successor.id,"minecraft:iron_block",0);
        var saved=CityLifeCodec.encode(f.state);assertEquals(saved,CityLifeCodec.encode(CityLifeCodec.decode(saved)));
        f.job.repairCargo=new RepairCargo(a.tool.supplier(),f.deceased.id,"minecraft:iron_block",0);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(f.state)));
    }
    @Test void originalNonCasualtySaveShapeIsUnchanged(){
        var f=fixture();f.job.roadAccess.recovery=null;var saved=CityLifeCodec.encode(f.state);assertFalse(access(JsonParser.parseString(saved).getAsJsonObject()).has("recovery"));assertEquals(saved,CityLifeCodec.encode(CityLifeCodec.decode(saved)));
    }
    @Test void malformedReplayableOrUnownedCasualtyPayloadsAreRejected(){
        var f=fixture();var original=JsonParser.parseString(CityLifeCodec.encode(f.state)).getAsJsonObject();
        for(int fault=0;fault<16;fault++){
            var root=original.deepCopy();var a=access(root);var r=a.getAsJsonObject("recovery");var pending=r.getAsJsonArray("pending");
            switch(fault){
                case 0->r.addProperty("deceased",UUID.randomUUID().toString());
                case 1->r.addProperty("dimension","minecraft:the_nether");
                case 2->r.addProperty("x",Double.POSITIVE_INFINITY);
                case 3->r.addProperty("y",2049);
                case 4->r.addProperty("recreateMissing",true);
                case 5->pending.get(0).getAsJsonObject().addProperty("item","minecraft:diamond_block");
                case 6->pending.get(0).getAsJsonObject().addProperty("damage",1);
                case 7->pending.get(1).getAsJsonObject().addProperty("count",2);
                case 8->pending.get(1).getAsJsonObject().addProperty("damage",250);
                case 9->pending.add(pending.get(1).deepCopy());
                case 10->{var drop=new JsonObject();drop.addProperty("entity",UUID.randomUUID().toString());drop.add("stack",pending.get(0));r.getAsJsonArray("drops").add(drop);r.getAsJsonArray("drops").add(drop.deepCopy());}
                case 11->r.addProperty("successor",f.deceased.id.toString());
                case 12->a.remove("tool");
                case 13->a.addProperty("placed",false);
                case 14->root.addProperty("schema",4);
                case 15->{var dead=root.getAsJsonArray("civilians").asList().stream().map(JsonElement::getAsJsonObject).filter(c->c.get("id").getAsString().equals(f.deceased.id.toString())).findFirst().orElseThrow();dead.addProperty("health",20);dead.addProperty("routine","WORKING");}
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),"Unowned or replayable native casualty payload "+fault);
        }
    }
}
