package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Save and finite-allocation components; native generation has separate gates. */
final class MunicipalServicesStateTest {
    private static CityLifeState services(){
        var s=new CityLifeState();s.bind("a".repeat(64));
        for(String kind:List.of("APARTMENT","WORKSHOP","GOVERNMENT","SUPERMARKET","RESTAURANT",
                "HOSPITAL","SCHOOL","FIRE_STATION","POLICE","BANK","GARAGE","TRAINING_CENTER"))
            assertTrue(s.registerFacility("f/0/0/"+kind.toLowerCase(java.util.Locale.ROOT)+"/0",kind,0,0,kind));
        var d=new MunicipalDistrict("f/0/0/workshop/0",true);s.municipalDistricts.put(d.supplier,d);
        return s;
    }
    @Test void expandedObservedConnectionsKeepTheirExplicitPolicyAndOriginalSharedMoneyAcrossDecode(){
        var s=services();long money=s.totalGold();
        s.recordPowerObservation("f/0/0/government/0",Integer.MAX_VALUE);
        s.recordWaterObservation("f/0/0/government/0",72);
        for(var p:s.properties())if(!p.kind().equals("GOVERNMENT")){
            s.recordPowerObservation(p.id(),1);s.recordWaterObservation(p.id(),1);
        }
        String before=CityLifeCodec.encode(s);var loaded=CityLifeCodec.decode(before);
        assertEquals(3,JsonParser.parseString(before).getAsJsonObject().get("schema").getAsInt());
        assertEquals(before,CityLifeCodec.encode(loaded));assertEquals(money,loaded.totalGold());
        assertEquals(Integer.MAX_VALUE,loaded.municipalPowerObservation("f/0/0/government/0"));
        assertEquals(72,loaded.municipalWaterObservation("f/0/0/government/0"));
        assertEquals(1,loaded.municipalPowerObservation("f/0/0/hospital/0"));
        assertEquals(1,loaded.municipalWaterObservation("f/0/0/workshop/0"));
        assertEquals(-1,loaded.municipalPowerObservation("f/0/0/house/0"));
    }
    @Test void missingUnknownMixedOrDowngradedCapabilitiesCannotAuthorizeExpandedObservations(){
        var s=services();s.recordPowerObservation("f/0/0/hospital/0",1);
        String saved=CityLifeCodec.encode(s);
        for(int variant=0;variant<4;variant++){
            var row=JsonParser.parseString(saved).getAsJsonObject();var district=row.getAsJsonArray("districts").get(0).getAsJsonObject();
            if(variant==0)district.remove("utilityPolicy");
            if(variant==1)district.addProperty("utilityPolicy","all_primary_v2");
            if(variant==2)row.addProperty("schema",2);
            if(variant==3)district.addProperty("extraCapacity",1000);
            assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(row.toString()));
        }
        assertThrows(IllegalArgumentException.class,()->s.recordPowerObservation("f/0/0/hospital/0",2));
        assertThrows(IllegalArgumentException.class,()->s.recordWaterObservation("f/0/0/government/0",73));
        assertTrue(s.registerFacility("f/0/0/shop/1","SHOP",0,0,"Other shop"));
        assertThrows(IllegalArgumentException.class,()->s.recordPowerObservation("f/0/0/shop/1",1));
        var legacy=new MunicipalDistrict("f/1/0/workshop/0");s.municipalDistricts.put(legacy.supplier,legacy);
        assertThrows(IllegalArgumentException.class,()->CityLifeCodec.decode(CityLifeCodec.encode(s)));
    }
    @Test void finiteDistrictCapacityKeepsWholeConnectionsAndOriginalPriorityOrder(){
        var requests=List.of(new MunicipalUtilityAllocation.Request("hospital",4),
                new MunicipalUtilityAllocation.Request("workshop",3),new MunicipalUtilityAllocation.Request("apartment",2),
                new MunicipalUtilityAllocation.Request("school",1),new MunicipalUtilityAllocation.Request("bank",1));
        for(int capacity=0;capacity<=72;capacity++){
            var result=MunicipalUtilityAllocation.allocateServices(capacity,requests);
            assertTrue(result.allocated()<=capacity);
            assertEquals(requests.stream().filter(r->result.served().contains(r.facility())).mapToInt(MunicipalUtilityAllocation.Request::demand).sum(),result.allocated());
        }
        assertEquals(java.util.Set.of("hospital","workshop"),MunicipalUtilityAllocation.allocateServices(7,requests).served());
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateServices(73,requests));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateServices(8,List.of(requests.getFirst(),requests.getFirst())));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocate(7,requests));
    }
}
