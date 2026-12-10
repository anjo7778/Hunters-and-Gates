package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalConduitStateTest {
    private static CityLifeState physical(){
        var state=new CityLifeState();state.bind("a".repeat(64));
        for(String kind:List.of("WORKSHOP","GOVERNMENT","APARTMENT","HOSPITAL","SCHOOL"))
            assertTrue(state.registerFacility("f/0/0/"+kind.toLowerCase(Locale.ROOT)+"/0",kind,0,0,kind));
        var district=new MunicipalDistrict("f/0/0/workshop/0",true,true);state.municipalDistricts.put(district.supplier,district);
        state.conduitNetwork=new MunicipalConduitState();return state;
    }
    @Test void physicalObservationsRequireExactBoundLayoutAndNeverTreatUnknownAsIntact(){
        var network=new MunicipalConduitState();assertEquals(-1,network.reading(0));
        assertThrows(IllegalStateException.class,()->network.record(0,3));
        assertTrue(network.bind("b".repeat(64),20));assertEquals(-1,network.reading(0));
        assertTrue(network.record(0,3));assertFalse(network.record(0,3));assertEquals(3,network.reading(0));
        assertTrue(network.record(19,0));assertEquals(0,network.reading(19));
        assertFalse(network.bind("c".repeat(64),20));assertFalse(network.bind("b".repeat(64),19));assertEquals(3,network.reading(0));
        assertThrows(IllegalStateException.class,()->network.record(20,3));
        assertThrows(IllegalArgumentException.class,()->network.record(0,4));
        assertThrows(IllegalArgumentException.class,()->network.record(MunicipalConduitState.MAX_FRAGMENTS,0));
        assertThrows(UnsupportedOperationException.class,()->network.observations().clear());
        assertTrue(network.forget(0));assertEquals(-1,network.reading(0));assertFalse(network.forget(0));
        var restored=new MunicipalConduitState("b".repeat(64),Map.of(19,3));assertEquals(-1,restored.reading(19));
        assertFalse(restored.bind("b".repeat(64),19));assertEquals(Map.of(19,3),restored.observations());
        assertTrue(restored.bind("b".repeat(64),20));assertEquals(3,restored.reading(19));
    }
    @Test void physicalCapabilityAndObservationsRoundTripInsideTheOriginalMoneyAndSaveOwner(){
        var state=physical();long gold=state.totalGold();String pending=CityLifeCodec.encode(state);
        assertEquals(pending,CityLifeCodec.encode(CityLifeCodec.decode(pending)));
        assertTrue(state.conduitNetwork.bind("b".repeat(64),20));state.conduitNetwork.record(19,2);state.conduitNetwork.record(0,3);
        state.recordPowerObservation("f/0/0/government/0",Integer.MAX_VALUE);state.recordWaterObservation("f/0/0/government/0",72);
        var saved=CityLifeCodec.encode(state);var root=JsonParser.parseString(saved).getAsJsonObject();
        assertEquals(4,root.get("schema").getAsInt());assertEquals(MunicipalDistrict.DISTRIBUTION_POLICY,root.getAsJsonArray("districts").get(0).getAsJsonObject().get("utilityPolicy").getAsString());
        var restored=CityLifeCodec.decode(saved);assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(gold,restored.totalGold());
        assertEquals(-1,restored.conduitNetwork.reading(0),"Decoded bytes alone do not bind the actual frozen native layout");
        assertTrue(restored.conduitNetwork.bind("b".repeat(64),20));assertEquals(3,restored.conduitNetwork.reading(0));assertEquals(2,restored.conduitNetwork.reading(19));
        assertEquals(Integer.MAX_VALUE,restored.municipalPowerObservation("f/0/0/government/0"));assertEquals(72,restored.municipalWaterObservation("f/0/0/government/0"));
    }
    @Test void originalCisternLevelsRemainIndividualAndStrictAcrossAnActualCodecRoundTrip(){
        var state=physical();var network=state.conduitNetwork;
        String source="f/0/0/government/0";long levels=3L|(1L<<2)|(2L<<46);long money=state.totalGold();
        state.recordWaterObservation(source,6);
        assertEquals(-1,network.tankLevels(source));assertTrue(network.recordTanks(source,levels));assertFalse(network.recordTanks(source,levels));
        String saved=CityLifeCodec.encode(state);var restored=CityLifeCodec.decode(saved);
        assertEquals(saved,CityLifeCodec.encode(restored));assertEquals(levels,restored.conduitNetwork.tankLevels(source));
        assertEquals(3,restored.conduitNetwork.tankLevels(source)&3);assertEquals(1,(restored.conduitNetwork.tankLevels(source)>>>2)&3);
        assertEquals(0,(restored.conduitNetwork.tankLevels(source)>>>4)&3);assertEquals(2,(restored.conduitNetwork.tankLevels(source)>>>46)&3);
        assertEquals(money,restored.totalGold());assertThrows(UnsupportedOperationException.class,()->restored.conduitNetwork.tanks().clear());
        assertTrue(restored.conduitNetwork.forgetTanks(source));assertEquals(-1,restored.conduitNetwork.tankLevels(source));
        assertThrows(IllegalArgumentException.class,()->network.recordTanks(source,1L<<48));
        for(int variant=0;variant<6;variant++){
            var root=JsonParser.parseString(saved).getAsJsonObject();var tanks=root.getAsJsonObject("conduitNetwork").getAsJsonArray("tanks");var row=tanks.get(0).getAsJsonObject();
            switch(variant){case 0->tanks.add(row.deepCopy());case 1->row.addProperty("levels",1L<<48);case 2->row.addProperty("levels",-1);
                case 3->row.addProperty("facility","f/0/0/workshop/0");case 4->row.addProperty("facility","f/9/9/government/0");case 5->row.addProperty("levels",3);}
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()));
        }
    }
    @Test void downgradedUnknownDuplicateOrUnboundPhysicalReceiptsAreRejected(){
        var state=physical();state.conduitNetwork.bind("b".repeat(64),20);state.conduitNetwork.record(0,3);
        String saved=CityLifeCodec.encode(state);
        for(int variant=0;variant<9;variant++){
            var root=JsonParser.parseString(saved).getAsJsonObject();var network=root.getAsJsonObject("conduitNetwork");
            var district=root.getAsJsonArray("districts").get(0).getAsJsonObject();
            switch(variant){
                case 0->root.remove("conduitNetwork");
                case 1->network.addProperty("policy","road_conduits_v2");
                case 2->network.addProperty("fingerprint","");
                case 3->{root.addProperty("schema",3);district.addProperty("utilityPolicy",MunicipalDistrict.SERVICES_POLICY);}
                case 4->network.getAsJsonArray("observations").get(0).getAsJsonObject().addProperty("fragment",MunicipalConduitState.MAX_FRAGMENTS);
                case 5->network.getAsJsonArray("observations").get(0).getAsJsonObject().addProperty("mask",4);
                case 6->network.getAsJsonArray("observations").add(network.getAsJsonArray("observations").get(0).deepCopy());
                case 7->district.remove("utilityPolicy");
                case 8->network.addProperty("infiniteCapacity",true);
            }
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(root.toString()),"Malformed physical variant "+variant);
        }
        assertThrows(IllegalArgumentException.class,()->new MunicipalDistrict("f/0/0/workshop/0",false,true));
        assertThrows(IllegalArgumentException.class,()->new MunicipalConduitState("",Map.of(0,3)));
        var old=physical();old.municipalDistricts.put("f/0/0/workshop/0",new MunicipalDistrict("f/0/0/workshop/0",true));old.conduitNetwork=null;
        assertEquals(3,JsonParser.parseString(CityLifeCodec.encode(old)).getAsJsonObject().get("schema").getAsInt());
    }
}
