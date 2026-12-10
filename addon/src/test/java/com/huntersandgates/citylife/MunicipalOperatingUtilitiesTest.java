package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalOperatingUtilitiesTest {
    private static final List<String> KINDS=List.of("GOVERNMENT","HOSPITAL","CLINIC","FIRE_STATION","POLICE",
            "SUPERMARKET","APARTMENT","HOUSE","HOTEL","RESTAURANT","SHOP","PENTHOUSE","MANSION");

    @Test void operatingObservationsPersistAcrossAllEndpointKindsAndIndependentCityIdentities(){
        var state=new CityLifeState();assertTrue(state.bind("d".repeat(64)));
        for(var site:List.of(new int[]{0,0},new int[]{0,1},new int[]{31,8})){
            for(var kind:KINDS){
                String id=id(site[0],site[1],kind);
                state.registerFacility(id,kind,site[0],site[1],kind);
                state.recordPowerObservation(id,kind.equals("GOVERNMENT")?7:1);
                state.recordWaterObservation(id,kind.equals("GOVERNMENT")?15:1);
            }
            String secondHouse="f/"+site[0]+"/"+site[1]+"/house/1";
            state.registerFacility(secondHouse,"HOUSE",site[0],site[1],"Second house");
            state.recordPowerObservation(secondHouse,1);state.recordWaterObservation(secondHouse,1);
        }
        long gold=state.totalGold();String encoded=CityLifeCodec.encode(state);
        var loaded=CityLifeCodec.decode(encoded);
        assertEquals(encoded,CityLifeCodec.encode(loaded));assertEquals(gold,loaded.totalGold());
        assertEquals(42,loaded.powerObservations.size());assertEquals(42,loaded.waterObservations.size());
        assertTrue(loaded.forgetWaterObservation(id(0,1,"GOVERNMENT")));
        assertEquals(15,loaded.municipalWaterObservation(id(0,0,"GOVERNMENT")));
        assertEquals(15,loaded.municipalWaterObservation(id(31,8,"GOVERNMENT")));
        assertEquals(7,loaded.municipalPowerObservation(id(0,1,"GOVERNMENT")));
        assertEquals(gold,loaded.totalGold());
    }

    @Test void observationBoundsAndCrossNetworkDuplicateIdentitiesAreRejected(){
        var state=new CityLifeState();assertTrue(state.bind("e".repeat(64)));
        String source=id(0,0,"GOVERNMENT"),house=id(0,0,"HOUSE"),second="f/0/0/house/1",third="f/0/0/house/2";
        state.registerFacility(source,"GOVERNMENT",0,0,"Civic");
        state.registerFacility(house,"HOUSE",0,0,"House");
        state.registerFacility(second,"HOUSE",0,0,"Second house");
        state.registerFacility(third,"HOUSE",0,0,"Third house");
        state.recordPowerObservation(source,7);state.recordWaterObservation(source,15);
        state.recordPowerObservation(house,1);state.recordWaterObservation(house,1);
        state.recordPowerObservation(second,1);state.recordWaterObservation(second,1);
        assertThrows(IllegalArgumentException.class,()->state.recordPowerObservation(source,8));
        assertThrows(IllegalArgumentException.class,()->state.recordPowerObservation(house,2));
        assertThrows(IllegalArgumentException.class,()->state.recordWaterObservation(source,16));
        assertThrows(IllegalArgumentException.class,()->state.recordWaterObservation(house,2));
        assertThrows(IllegalArgumentException.class,()->state.recordWaterObservation(house,-1));
        assertThrows(IllegalArgumentException.class,()->state.recordWaterObservation(third,1));
        var malformed=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        malformed.getAsJsonArray("waterObservations").get(0).getAsJsonObject().addProperty("value",16);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(malformed.toString()));
        // The same physical endpoint may belong to both networks. A third
        // house cannot evade the physical bound by using only water.
        state.forgetWaterObservation(house);
        var mixed=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        var row=new com.google.gson.JsonObject();row.addProperty("facility",third);row.addProperty("value",1);
        mixed.getAsJsonArray("waterObservations").add(row);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(mixed.toString()));
    }

    @Test void wholeConnectionPriorityRespectsFinitePowerAndWaterBudgets(){
        var power=List.of(request("hospital",2),request("clinic",1),request("fire",1),request("police",1),
                request("supermarket",2),request("apartment",2),request("house",1),request("second_house",1),request("hotel",2),
                request("restaurant",2),request("shop",1),request("penthouse",2),request("mansion",2));
        var full=MunicipalUtilityAllocation.allocateOperatingPower(22,power);
        assertEquals(20,full.allocated());assertEquals(13,full.served().size());
        var oneBank=MunicipalUtilityAllocation.allocateOperatingPower(6,power);
        assertEquals(6,oneBank.allocated());
        assertEquals(Set.of("hospital","clinic","fire","police","house"),oneBank.served());
        var water=power.stream().map(r->request(r.facility(),1)).toList();
        for(int capacity=0;capacity<=15;capacity++){
            var allocation=MunicipalUtilityAllocation.allocateOperatingWater(capacity,water);
            assertEquals(Math.min(capacity,13),allocation.allocated());
            assertEquals(water.subList(0,Math.min(capacity,13)).stream().map(MunicipalUtilityAllocation.Request::facility).collect(java.util.stream.Collectors.toSet()),allocation.served());
        }
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateOperatingPower(25,power));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateOperatingWater(16,water));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateOperatingPower(24,List.of(power.getFirst(),power.getFirst())));
        var tooMany=new ArrayList<>(water);tooMany.add(request("extra",1));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateOperatingWater(15,tooMany));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateExpandedPower(12,power));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocate(7,List.of(request("shop",1))));
    }

    private static String id(int country,int city,String kind){return "f/"+country+"/"+city+"/"+kind.toLowerCase(Locale.ROOT)+"/0";}
    private static MunicipalUtilityAllocation.Request request(String id,int demand){return new MunicipalUtilityAllocation.Request(id,demand);}
}
