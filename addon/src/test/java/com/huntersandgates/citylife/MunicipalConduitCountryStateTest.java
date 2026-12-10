package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalConduitCountryStateTest {
    private static CityLifeState state(){
        var state=new CityLifeState();state.bind("a".repeat(64));
        for(int country=0;country<2;country++){
            for(String kind:List.of("WORKSHOP","GOVERNMENT","HOSPITAL"))assertTrue(state.registerFacility("f/"+country+"/0/"+kind.toLowerCase(Locale.ROOT)+"/0",kind,country,0,kind));
            var district=new MunicipalDistrict("f/"+country+"/0/workshop/0",true,true,true);state.municipalDistricts.put(district.supplier,district);
        }
        state.conduitNetwork=new MunicipalConduitState(MunicipalConduitState.COUNTRY_POLICY,"",Map.of());return state;
    }
    @Test void sparseCountriesHaveDistinctOriginalIdsAndRemainUnknownUntilExactBinding(){
        var state=state();var owner=state.conduitNetwork;long gold=state.totalGold();
        assertEquals(-1,owner.reading(65537));assertThrows(IllegalStateException.class,()->owner.record(65537,2));
        assertTrue(owner.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS));
        assertThrows(IllegalStateException.class,()->owner.record(65537,2));
        assertTrue(owner.bindCountry(0,"c".repeat(64),20));assertTrue(owner.bindCountry(1,"d".repeat(64),20));owner.record(1,1);owner.record(65537,2);
        assertEquals(Map.of(1,1),owner.countryObservations(0));assertEquals(Map.of(65537,2),owner.countryObservations(1));
        assertThrows(UnsupportedOperationException.class,()->owner.countryObservations(1).clear());
        String saved=CityLifeCodec.encode(state);var root=JsonParser.parseString(saved).getAsJsonObject();assertEquals(5,root.get("schema").getAsInt());
        assertEquals(MunicipalConduitState.COUNTRY_POLICY,root.getAsJsonObject("conduitNetwork").get("policy").getAsString());
        var restored=CityLifeCodec.decode(saved);assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(gold,restored.totalGold());assertEquals(-1,restored.conduitNetwork.reading(65537));
        assertTrue(restored.conduitNetwork.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS));
        assertEquals(-1,restored.conduitNetwork.reading(65537),"Global metadata alone cannot certify exact derived country geometry");
        assertFalse(restored.conduitNetwork.bindCountry(1,"f".repeat(64),20));assertEquals(-1,restored.conduitNetwork.reading(65537));
        assertTrue(restored.conduitNetwork.bindCountry(0,"c".repeat(64),20));assertTrue(restored.conduitNetwork.bindCountry(1,"d".repeat(64),20));
        assertEquals(1,restored.conduitNetwork.reading(1));assertEquals(2,restored.conduitNetwork.reading(65537));
        assertFalse(restored.conduitNetwork.bind("c".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS));
        assertThrows(IllegalArgumentException.class,()->new MunicipalConduitState("b".repeat(64),Map.of(65537,2)));
    }
    @Test void legacyAndCountrySchemasCannotRelabelOneAnothersIndicesOrForeignCountries(){
        var state=state();state.conduitNetwork.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS);state.conduitNetwork.bindCountry(1,"d".repeat(64),20);state.conduitNetwork.record(65537,2);String saved=CityLifeCodec.encode(state);
        for(int variant=0;variant<13;variant++){
            var root=JsonParser.parseString(saved).getAsJsonObject();var network=root.getAsJsonObject("conduitNetwork");var row=network.getAsJsonArray("observations").get(0).getAsJsonObject();
            switch(variant){
                case 0->root.addProperty("schema",4);
                case 1->network.addProperty("policy",MunicipalConduitState.POLICY);
                case 2->root.getAsJsonArray("districts").get(0).getAsJsonObject().addProperty("utilityPolicy",MunicipalDistrict.DISTRIBUTION_POLICY);
                case 3->row.addProperty("fragment",MunicipalConduitState.COUNTRY_ID_SLOTS);
                case 4->row.addProperty("fragment",31*MunicipalConduitState.MAX_FRAGMENTS);
                case 5->row.addProperty("mask",4);
                case 6->network.getAsJsonArray("observations").add(row.deepCopy());
                case 7->network.addProperty("fingerprint","");
                case 8->network.addProperty("unboundedAuthority",true);
                case 9->network.remove("countries");
                case 10->network.getAsJsonArray("countries").add(network.getAsJsonArray("countries").get(0).deepCopy());
                case 11->network.getAsJsonArray("countries").get(0).getAsJsonObject().addProperty("fragments",0);
                case 12->network.getAsJsonArray("countries").get(0).getAsJsonObject().addProperty("fragments",1);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),"Malformed country schema "+variant);
        }
        assertThrows(IllegalArgumentException.class,()->new MunicipalConduitState("unknown_policy","",Map.of()));
        assertThrows(IllegalArgumentException.class,()->new MunicipalDistrict("f/0/0/workshop/0",true,false,true));
    }
    @Test void roadWorksiteRoundTripsOnlyUnderItsExactOriginalCountryGeometryAndWorkType(){
        var state=state();state.conduitNetwork.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS);
        state.conduitNetwork.bindCountry(1,"d".repeat(64),20);
        var position=new CityLifeState.Position(40,68,50);String government="f/1/0/government/0";
        var site=new CityLifeState.ConduitRepairSite(state.infrastructureFingerprint(),"e".repeat(64),"d".repeat(64),1,65537,government,position,"WATER");
        var job=new CityLifeState.RepairJob(UUID.randomUUID(),government,List.of(new CityLifeState.RepairBlock(position,"minecraft:iron_block",Map.of())),3,
                CityLifeState.RepairWork.ROAD_CONDUIT_RESTORE,site);
        state.repairs.put(job.id(),job);long gold=state.totalGold();String saved=CityLifeCodec.encode(state);
        var restored=CityLifeCodec.decode(saved);assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(gold,restored.totalGold());
        assertEquals(site,restored.repairs().iterator().next().conduitSite());
        for(int variant=0;variant<13;variant++){
            var root=JsonParser.parseString(saved).getAsJsonObject();var repair=root.getAsJsonArray("repairs").get(0).getAsJsonObject();var claim=repair.getAsJsonObject("conduitSite");
            switch(variant){
                case 0->repair.remove("conduitSite");
                case 1->repair.addProperty("work","RESTORE_BLOCK");
                case 2->claim.addProperty("country",0);
                case 3->claim.addProperty("fragment",65556);
                case 4->claim.addProperty("geometry","f".repeat(64));
                case 5->claim.addProperty("infrastructure","f".repeat(64));
                case 6->claim.addProperty("roads","not_a_digest");
                case 7->claim.addProperty("source","f/1/0/hospital/0");
                case 8->claim.addProperty("channel","ELECTRICITY");
                case 9->claim.getAsJsonObject("position").addProperty("y",69);
                case 10->claim.addProperty("allowOutsideFacility",true);
                case 11->{var duplicate=repair.deepCopy();duplicate.addProperty("id",UUID.randomUUID().toString());root.getAsJsonArray("repairs").add(duplicate);}
                case 12->root.addProperty("schema",4);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),"Invalid explicit road repair authority "+variant);
        }
        assertThrows(IllegalArgumentException.class,()->new CityLifeState.RepairJob(UUID.randomUUID(),government,job.blocks(),3,CityLifeState.RepairWork.RESTORE_BLOCK,site));
        assertThrows(IllegalArgumentException.class,()->new CityLifeState.RepairJob(UUID.randomUUID(),government,job.blocks(),3,CityLifeState.RepairWork.ROAD_CONDUIT_RESTORE));
        state.registerFacility("f/1/0/apartment/0","APARTMENT",1,0,"Original fixture apartments");
        var carrier=state.civilians().stream().filter(c->c.country()==1).findFirst().orElseThrow();
        job.roadHeldCargo=new CityLifeState.RepairCargo("f/1/0/workshop/0",carrier.id(),"minecraft:iron_block",0);
        String held=CityLifeCodec.encode(state);var loadedHold=CityLifeCodec.decode(held).repairs().iterator().next();
        assertEquals(job.roadHeldCargo(),loadedHold.roadHeldCargo());assertNull(loadedHold.repairCargo(),"Uncertain consumed material is not reusable carried cargo");
        var broken=JsonParser.parseString(held).getAsJsonObject();broken.getAsJsonArray("repairs").get(0).getAsJsonObject().getAsJsonObject("roadHeldCargo").addProperty("supplier","f/0/0/workshop/0");
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(broken.toString()));
    }
    @Test void roadAccessKeepsOneBoundedNativeOutputAndToolReferenceWithoutInventingInventoryOnLoad(){
        var state=state();state.conduitNetwork.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS);state.conduitNetwork.bindCountry(1,"d".repeat(64),20);
        state.registerFacility("f/1/0/apartment/0","APARTMENT",1,0,"Original fixture apartments");
        var carrier=state.civilians().stream().filter(c->c.country()==1).findFirst().orElseThrow();
        String government="f/1/0/government/0";var target=new CityLifeState.Position(40,68,50);var position=new CityLifeState.Position(40,69,50);
        var site=new CityLifeState.ConduitRepairSite(state.infrastructureFingerprint(),"e".repeat(64),"d".repeat(64),1,65537,government,target,"WATER");
        var job=new CityLifeState.RepairJob(UUID.randomUUID(),government,List.of(new CityLifeState.RepairBlock(target,"minecraft:iron_block",Map.of())),3,CityLifeState.RepairWork.ROAD_CONDUIT_RESTORE,site);
        var before=new CityLifeState.RepairBlock(position,"minecraft:stone",Map.of());var after=new CityLifeState.RepairBlock(position,"minecraft:cobblestone",Map.of());
        var access=new MunicipalRoadAccessState("e".repeat(64),"NORTH",List.of(new MunicipalRoadAccessState.Part(before,after,"minecraft:cobblestone",1)));
        access.carrier=carrier.id();access.tool=new MunicipalRoadTool.Lease(state.infrastructureFingerprint(),"f/1/0/workshop/0",2,UUID.randomUUID(),Float.floatToRawIntBits(.085F));
        access.excavation=1;access.harvested=1;access.pendingPart=0;access.pendingCount=1;job.roadAccess=access;state.repairs.put(job.id(),job);
        long gold=state.totalGold();String saved=CityLifeCodec.encode(state);var restored=CityLifeCodec.decode(saved);
        assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(gold,restored.totalGold());var retained=restored.repairs().iterator().next().roadAccess;
        assertEquals(access.tool,retained.tool);assertEquals(1,retained.pendingCount);assertEquals(access.parts,retained.parts);
        assertNull(restored.repairs().iterator().next().repairCargo(),"A native recovered output is not an unpaid supplier sale");
        for(int variant=0;variant<21;variant++){
            var root=JsonParser.parseString(saved).getAsJsonObject();var repair=root.getAsJsonArray("repairs").get(0).getAsJsonObject();var value=repair.getAsJsonObject("roadAccess");var part=value.getAsJsonArray("parts").get(0).getAsJsonObject();
            switch(variant){
                case 0->value.addProperty("forceChunks",true);
                case 1->value.addProperty("plan","not_a_digest");
                case 2->value.addProperty("direction","UP");
                case 3->value.addProperty("pendingCount",2);
                case 4->value.addProperty("pendingPart",-1);
                case 5->value.remove("carrier");
                case 6->value.addProperty("harvested",0);
                case 7->value.addProperty("excavation",0);
                case 8->value.addProperty("backfill",1);
                case 9->value.addProperty("placed",true);
                case 10->value.addProperty("supplyIndex",0);
                case 11->value.getAsJsonArray("parts").add(part.deepCopy());
                case 12->part.getAsJsonObject("after").addProperty("block","minecraft:stone");
                case 13->part.addProperty("item","minecraft:diamond");
                case 14->part.getAsJsonObject("before").addProperty("block","minecraft:diamond_ore");
                case 15->value.getAsJsonObject("tool").addProperty("infrastructure","f".repeat(64));
                case 16->value.getAsJsonObject("tool").addProperty("supplier","f/0/0/workshop/0");
                case 17->repair.remove("conduitSite");
                case 18->{part.getAsJsonObject("before").getAsJsonObject("position").addProperty("y",68);part.getAsJsonObject("after").getAsJsonObject("position").addProperty("y",68);}
                case 19->part.addProperty("count",0);
                case 20->value.getAsJsonObject("tool").addProperty("damage",0);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),"Invalid native access receipt "+variant);
        }
    }
    @Test void missingRoadCoverKeepsItsOriginalUnpaidCarrierAndCannotReplayAnUncertainNativeDelivery(){
        var state=state();state.conduitNetwork.bind("b".repeat(64),MunicipalConduitState.COUNTRY_ID_SLOTS);state.conduitNetwork.bindCountry(1,"d".repeat(64),20);
        state.registerFacility("f/1/0/apartment/0","APARTMENT",1,0,"Original fixture apartments");
        var worker=state.civilians().stream().filter(c->c.country()==1).findFirst().orElseThrow();
        String government="f/1/0/government/0";var target=new CityLifeState.Position(40,68,50);var position=new CityLifeState.Position(40,69,50);
        var site=new CityLifeState.ConduitRepairSite(state.infrastructureFingerprint(),"e".repeat(64),"d".repeat(64),1,65537,government,target,"WATER");
        var job=new CityLifeState.RepairJob(UUID.randomUUID(),government,List.of(new CityLifeState.RepairBlock(target,"minecraft:iron_block",Map.of())),3,CityLifeState.RepairWork.ROAD_CONDUIT_RESTORE,site);
        var before=new CityLifeState.RepairBlock(position,"minecraft:stone",Map.of());var after=new CityLifeState.RepairBlock(position,"minecraft:cobblestone",Map.of());
        var access=new MunicipalRoadAccessState("e".repeat(64),"NORTH",List.of(new MunicipalRoadAccessState.Part(before,after,"minecraft:cobblestone",1)));
        access.carrier=worker.id();access.excavation=1;access.placed=true;access.supplyIndex=0;
        access.coverCargo=new CityLifeState.RepairCargo("f/1/0/workshop/0",worker.id(),"minecraft:cobblestone",0);
        job.roadAccess=access;state.repairs.put(job.id(),job);
        String saved=CityLifeCodec.encode(state);assertEquals(saved,CityLifeCodec.encode(CityLifeCodec.decode(saved)));
        for(int fault=0;fault<9;fault++){
            var root=JsonParser.parseString(saved).getAsJsonObject();var row=root.getAsJsonArray("repairs").get(0).getAsJsonObject();var a=row.getAsJsonObject("roadAccess");var cargo=a.getAsJsonObject("coverCargo");
            switch(fault){
                case 0->cargo.addProperty("supplier","f/0/0/workshop/0");
                case 1->cargo.addProperty("carrier",UUID.randomUUID().toString());
                case 2->cargo.addProperty("item","minecraft:diamond");
                case 3->cargo.addProperty("cursor",1);
                case 4->a.addProperty("placed",false);
                case 5->a.addProperty("supplyIndex",-1);
                case 6->a.add("coverUnsettled",cargo.deepCopy());
                case 7->{a.addProperty("uncertain",true);a.add("coverUnsettled",cargo.deepCopy());}
                case 8->row.addProperty("cursor",1);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),"A foreign, replayable or premature cover receipt is rejected "+fault);
        }
        access.coverUnsettled=access.coverCargo;access.coverCargo=null;access.uncertain=true;
        String held=CityLifeCodec.encode(state);var restored=CityLifeCodec.decode(held).repairs().iterator().next().roadAccess;
        assertTrue(restored.uncertain);assertNull(restored.coverCargo);assertEquals(access.coverUnsettled,restored.coverUnsettled);
        assertEquals(0,restored.harvested,"An uncertain bought delivery cannot invent excavation loot");
        access.uncertain=false;access.coverUnsettled=null;access.harvested=1;access.pendingPart=0;access.pendingCount=1;access.pendingBackfill=true;
        String refund=CityLifeCodec.encode(state);assertEquals(refund,CityLifeCodec.encode(CityLifeCodec.decode(refund)),"A failed native backfill write retains exactly its original reserved input");
        access.harvested=0;
        String boughtRefund=CityLifeCodec.encode(state);
        assertEquals(boughtRefund,CityLifeCodec.encode(CityLifeCodec.decode(boughtRefund)),"An actual bought backfill input can survive a failed native placement without claiming native harvest loot");
        access.pendingBackfill=false;
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(state)),"An unpaid pre-placement output still requires its original actual native harvest witness");

    }

}
