package com.huntersandgates.citylife;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalUtilityAllocationTest {
    @Test void additionalDistrictConnectionsNeverIncreaseTheirSourcesSixRealUnits(){
        var requests=List.of(new MunicipalUtilityAllocation.Request("supermarket",2),
                new MunicipalUtilityAllocation.Request("restaurant",2),new MunicipalUtilityAllocation.Request("shop0",1),
                new MunicipalUtilityAllocation.Request("house0",1),new MunicipalUtilityAllocation.Request("shop1",1),
                new MunicipalUtilityAllocation.Request("house2",1));
        var existing=MunicipalUtilityAllocation.allocate(6,requests,true,true);
        assertEquals(6,existing.allocated());assertEquals(Set.of("supermarket","restaurant","shop0","house0"),existing.served());
        assertFalse(MunicipalUtilityAllocation.servesAll(6,requests,true,true),"New reservations cannot consume capacity already serving original buildings");
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocate(6,requests,true),"Legacy finite cohort bounds remain exact");
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocate(7,requests,true,true),"An extension flag cannot manufacture source capacity");
    }
    @Test void developmentAdmissionRequiresCapacityForEveryExistingAndProspectiveConsumer(){
        var water=List.of(new MunicipalUtilityAllocation.Request("supermarket",1),
                new MunicipalUtilityAllocation.Request("restaurant",2),new MunicipalUtilityAllocation.Request("shop",1));
        var partial=MunicipalUtilityAllocation.allocate(2,water);
        assertEquals(Set.of("supermarket","shop"),partial.served());
        assertFalse(MunicipalUtilityAllocation.servesAll(2,water,false),"A smaller new shop must not hide an unserved existing restaurant");
        assertFalse(MunicipalUtilityAllocation.servesAll(3,water,false));
        assertTrue(MunicipalUtilityAllocation.servesAll(4,water,false));
        var housing=List.of(water.get(0),water.get(1),water.get(2),new MunicipalUtilityAllocation.Request("house",1));
        assertFalse(MunicipalUtilityAllocation.servesAll(3,housing,true));
        assertFalse(MunicipalUtilityAllocation.servesAll(4,housing,true));
        assertTrue(MunicipalUtilityAllocation.servesAll(5,housing,true));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.servesAll(5,housing,false));
    }
    @Test void sharedFiniteCapacityAllocatesWholeConnectionsInSuppliedPriorityOrder(){
        var requests=List.of(new MunicipalUtilityAllocation.Request("supermarket",1),
                new MunicipalUtilityAllocation.Request("restaurant",2),new MunicipalUtilityAllocation.Request("shop",1));
        var full=MunicipalUtilityAllocation.allocate(6,requests);
        assertEquals(4,full.allocated());assertEquals(Set.of("supermarket","restaurant","shop"),full.served());
        var shortage=MunicipalUtilityAllocation.allocate(3,requests);
        assertEquals(3,shortage.allocated());assertEquals(Set.of("supermarket","restaurant"),shortage.served());
        var empty=MunicipalUtilityAllocation.allocate(0,requests);
        assertEquals(0,empty.allocated());assertTrue(empty.served().isEmpty());
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocate(7,requests));
        assertThrows(IllegalArgumentException.class,()->MunicipalUtilityAllocation.allocate(1,List.of(requests.getFirst(),requests.getFirst())));
    }
}
