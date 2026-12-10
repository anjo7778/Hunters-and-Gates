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
}
