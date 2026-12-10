package com.huntersandgates.citylife;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalEssentialPowerTest {
    @Test void essentialServicesTakePriorityWithoutOversubscribingExpandedCapacity(){
        var requests=List.of(new MunicipalUtilityAllocation.Request("hospital",2),
                new MunicipalUtilityAllocation.Request("clinic",1),new MunicipalUtilityAllocation.Request("fire",1),
                new MunicipalUtilityAllocation.Request("police",1),new MunicipalUtilityAllocation.Request("supermarket",2),
                new MunicipalUtilityAllocation.Request("apartment",2),new MunicipalUtilityAllocation.Request("restaurant",2),
                new MunicipalUtilityAllocation.Request("shop",1));
        var full=MunicipalUtilityAllocation.allocateExpandedPower(12,requests);
        assertEquals(12,full.allocated());assertEquals(8,full.served().size());
        var reduced=MunicipalUtilityAllocation.allocateExpandedPower(4,requests);
        assertEquals(4,reduced.allocated());assertEquals(Set.of("hospital","clinic","fire"),reduced.served());
        assertTrue(MunicipalUtilityAllocation.allocateExpandedPower(0,requests).served().isEmpty());
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateExpandedPower(13,requests));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocate(12,requests));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocateExpandedPower(12,List.of(requests.getFirst(),requests.getFirst())));
    }
    @Test void essentialPowerObservationsDoNotInventWaterObservations(){
        var state=new CityLifeState();assertTrue(state.bind("c".repeat(64)));
        var kinds=List.of("GOVERNMENT","HOSPITAL","CLINIC","FIRE_STATION","POLICE","SUPERMARKET","APARTMENT","RESTAURANT","SHOP");
        for(var kind:kinds){
            String id="f/0/1/"+kind.toLowerCase(java.util.Locale.ROOT)+"/0";
            state.registerFacility(id,kind,0,1,kind);
            state.recordPowerObservation(id,kind.equals("GOVERNMENT")?7:1);
        }
        String hospital="f/0/1/hospital/0",home="f/0/1/apartment/0";
        assertThrows(IllegalArgumentException.class,()->state.recordWaterObservation(hospital,2));
        assertThrows(IllegalArgumentException.class,()->state.recordPowerObservation(home,2));
        String encoded=CityLifeCodec.encode(state);
        var loaded=CityLifeCodec.decode(encoded);
        assertEquals(encoded,CityLifeCodec.encode(loaded));
        assertEquals(1,loaded.municipalPowerObservation(home));
        assertEquals(1,loaded.municipalPowerObservation(hospital));
        assertEquals(-1,loaded.municipalWaterObservation(home));
        assertEquals(state.totalGold(),loaded.totalGold());
    }
}
