package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalDistrictPowerStateTest {
    @Test void independentSitesRetainPhysicalObservationsAndOriginalWaterPilot(){
        var state=new CityLifeState();assertTrue(state.bind("a".repeat(64)));
        String first="f/0/0/government/0",firstShop="f/0/0/shop/0";
        String second="f/0/1/government/0",secondShop="f/0/1/shop/0";
        String third="f/1/0/government/0",thirdShop="f/1/0/shop/0";
        state.registerFacility(first,"GOVERNMENT",0,0,"First civic feed");
        state.registerFacility(firstShop,"SHOP",0,0,"First shop");
        state.registerFacility(second,"GOVERNMENT",0,1,"Second civic feed");
        state.registerFacility(secondShop,"SHOP",0,1,"Second shop");
        state.registerFacility(third,"GOVERNMENT",1,0,"Third civic feed");
        state.registerFacility(thirdShop,"SHOP",1,0,"Third shop");
        state.recordPowerObservation(first,0);state.recordPowerObservation(firstShop,1);
        state.recordPowerObservation(second,7);state.recordPowerObservation(secondShop,1);
        state.recordPowerObservation(third,1);state.recordPowerObservation(thirdShop,0);
        state.recordWaterObservation(first,6);state.recordWaterObservation(firstShop,1);
        String encoded=CityLifeCodec.encode(state);var restored=CityLifeCodec.decode(encoded);
        assertEquals(encoded,CityLifeCodec.encode(restored));
        assertEquals(0,MunicipalPowerService.capacity(restored.municipalPowerObservation(first)));
        assertEquals(6,MunicipalPowerService.capacity(restored.municipalPowerObservation(second)));
        assertEquals(2,MunicipalPowerService.capacity(restored.municipalPowerObservation(third)));
        assertEquals(0,restored.municipalPowerObservation(thirdShop));
        assertTrue(restored.forgetPowerObservation(first));
        assertEquals(7,restored.municipalPowerObservation(second));
        assertEquals(6,restored.municipalWaterObservation(first));
        assertEquals(-1,restored.municipalWaterObservation(second));
        assertEquals(state.totalGold(),restored.totalGold());
    }

    @Test void duplicateLocalEndpointsRemainInvalidWhileSeparateWaterSitesPersist(){
        var state=new CityLifeState();assertTrue(state.bind("b".repeat(64)));
        String first="f/0/0/government/0",duplicate="f/0/0/government/1",remote="f/0/1/government/0";
        state.registerFacility(first,"GOVERNMENT",0,0,"First");
        state.registerFacility(duplicate,"GOVERNMENT",0,0,"Duplicate");
        state.registerFacility(remote,"GOVERNMENT",0,1,"Remote");
        state.recordPowerObservation(first,7);state.recordPowerObservation(remote,1);
        assertThrows(IllegalArgumentException.class,()->state.recordPowerObservation(duplicate,7));
        state.recordWaterObservation(first,6);
        var tampered=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();
        var row=new com.google.gson.JsonObject();row.addProperty("facility",duplicate);row.addProperty("mask",7);
        tampered.getAsJsonArray("powerObservations").add(row);
        assertThrows(RuntimeException.class,()->CityLifeCodec.decode(tampered.toString()));
        state.recordWaterObservation(remote,3);
        var roundTrip=CityLifeCodec.decode(CityLifeCodec.encode(state));
        assertEquals(6,roundTrip.municipalWaterObservation(first));
        assertEquals(3,roundTrip.municipalWaterObservation(remote));
        assertThrows(IllegalArgumentException.class,()->state.recordWaterObservation(duplicate,3));
    }
}
