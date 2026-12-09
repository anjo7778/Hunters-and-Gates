package com.huntersandgates.citylife;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Original CityLife founding with declared physical-admission identities.
 * These domain cases do not qualify generated buildings or native bodies. */
final class NativeHomeFoundingTest {
    private static final String HOME="native-building/"+"a".repeat(64);
    private static CityLifeState city(){
        var city=new CityLifeState();assertTrue(city.bind("b".repeat(64)));return city;
    }

    @Test void aQualifiedNativeHomeUsesOneOriginalHouseholdAndFiniteTreasuryGrants(){
        var city=city();assertTrue(city.registerFacility(HOME,"HOUSE",0,0,"Observed two-bed native home"));
        assertEquals(1,city.households().size());assertEquals(2,city.civilians().size());
        assertEquals(1_000_000,city.initialCapital());assertEquals(999_600,city.publicBalance(0));
        assertEquals(1_000_000,city.totalGold());assertEquals(0,city.externalInflow());assertEquals(0,city.externalOutflow());
        assertTrue(city.nativeHomeFounded(HOME));assertNull(city.business(HOME));
        var household=city.households().iterator().next();
        assertEquals(CityLifeState.identity("household:"+HOME+":0"),household.id());
        assertEquals(List.of(CityLifeState.identity("civilian:"+HOME+":0:0"),CityLifeState.identity("civilian:"+HOME+":0:1")),household.members());
        for(var person:city.civilians()){
            assertEquals(HOME,person.home());assertEquals(household.id(),person.household());assertEquals(200,person.gold());
            assertTrue(person.adultAge()>=21);assertTrue(person.workplace().isEmpty());assertNull(person.position());
        }
        assertEquals(CityLifeState.OwnerKind.CIVILIAN,city.property(HOME).owner().kind());assertFalse(city.property(HOME).listed());
        String encoded=CityLifeCodec.encode(city);var restored=CityLifeCodec.decode(encoded);
        assertTrue(restored.nativeHomeFounded(HOME));assertEquals(encoded,CityLifeCodec.encode(restored));
    }

    @Test void replayAfterOriginalSpendingAndEmploymentDoesNotCreateOrRefillResidents(){
        var city=city();assertTrue(city.registerFacility(HOME,"HOUSE",0,0,"Original home"));
        String shop="native-storefront/"+"c".repeat(64);
        assertTrue(city.registerFacility(shop,"SHOP",0,0,"Original store"));
        var resident=city.civilians().stream().filter(c->c.job()==CityLifeState.Job.CLERK).findFirst().orElseThrow();
        assertTrue(city.spendCivilian(resident.id(),137));assertTrue(city.employ(resident.id(),shop));
        String before=CityLifeCodec.encode(city);long revision=city.changes();
        assertTrue(city.nativeHomeFounded(HOME));assertFalse(city.registerFacility(HOME,"HOUSE",0,0,"Original home"));
        assertEquals(before,CityLifeCodec.encode(city));assertEquals(revision,city.changes());
        var restored=CityLifeCodec.decode(before);assertFalse(restored.registerFacility(HOME,"HOUSE",0,0,"Original home"));
        assertTrue(restored.nativeHomeFounded(HOME));assertEquals(before,CityLifeCodec.encode(restored));
        assertThrows(IllegalArgumentException.class,()->restored.registerFacility(HOME,"POLICE",0,0,"Original home"));
    }

    @Test void nativeHomeFoundingRejectsUnboundUnfundedOrExhaustedOwnersBeforeMutation(){
        var unbound=new CityLifeState();String empty=CityLifeCodec.encode(unbound);
        assertFalse(unbound.registerFacility(HOME,"HOUSE",0,0,"Original home"));assertEquals(empty,CityLifeCodec.encode(unbound));
        var city=city();assertTrue(city.registerFacility("f/0/0/shop/0","SHOP",0,0,"Original store"));
        assertTrue(city.spendPublic(0,city.publicBalance(0)-399));String before=CityLifeCodec.encode(city);long revision=city.changes();
        assertFalse(city.registerFacility(HOME,"HOUSE",0,0,"Original home"));
        assertEquals(before,CityLifeCodec.encode(city));assertEquals(revision,city.changes());assertNull(city.property(HOME));
        assertTrue(city.creditPublic(0,1));assertTrue(city.registerFacility(HOME,"HOUSE",0,0,"Original home"));
        assertEquals(0,city.publicBalance(0));assertTrue(city.nativeHomeFounded(HOME));
        var exhausted=city();exhausted.changes=Long.MAX_VALUE;String capped=CityLifeCodec.encode(exhausted);
        assertFalse(exhausted.registerFacility(HOME,"HOUSE",0,0,"Original home"));assertEquals(capped,CityLifeCodec.encode(exhausted));
        assertEquals(Long.MAX_VALUE,exhausted.changes());
    }

    @Test void nativeHomeCapacityFailureNeverAdmitsAnEmptyPropertyOrPartialHousehold(){
        var city=city();assertTrue(city.registerFacility("f/0/0/shop/0","SHOP",0,0,"Original store"));
        assertTrue(city.creditPublic(0,2_000_000));
        for(int unit=0;unit<CityLifeState.MAX_HOUSEHOLDS;unit++){
            String id="native-building/"+String.format("%064x",unit);
            assertTrue(city.registerFacility(id,"HOUSE",0,0,"Capacity home "+unit));
        }
        assertEquals(CityLifeState.MAX_HOUSEHOLDS,city.households().size());
        assertEquals(CityLifeState.MAX_CIVILIANS,city.civilians().size());
        long total=city.totalGold(),treasury=city.publicBalance(0),revision=city.changes();int properties=city.properties().size();
        assertFalse(city.registerFacility(HOME,"HOUSE",0,0,"One more home"));
        assertNull(city.property(HOME));assertEquals(properties,city.properties().size());
        assertEquals(total,city.totalGold());assertEquals(treasury,city.publicBalance(0));assertEquals(revision,city.changes());
    }

    @Test void nativeCivicAndRetailIdentitiesDoNotCreateHouseholdsAndLegacyFoundingStaysExact(){
        var city=city();assertTrue(city.registerFacility(HOME,"POLICE",0,0,"Explicit native police use"));
        assertFalse(city.nativeHomeFounded(HOME));assertTrue(city.civilians().isEmpty());
        assertEquals(CityLifeState.Job.POLICE,city.business(HOME).job());assertEquals(5_000,city.business(HOME).cash());
        assertTrue(city.registerFacility("native-storefront/"+"d".repeat(64),"SHOP",0,0,"Store"));
        assertTrue(city.registerFacility("native-building/not-a-physical-digest","HOUSE",0,0,"Unqualified identity"));
        assertTrue(city.civilians().isEmpty());
        assertTrue(city.registerFacility("f/0/0/house/0","HOUSE",0,0,"Unoccupied legacy property"));
        assertTrue(city.civilians().isEmpty());
        assertTrue(city.registerFacility("f/0/0/house/1","HOUSE",0,0,"Original founded house"));assertEquals(2,city.civilians().size());
        assertTrue(city.registerFacility("f/0/0/apartment/0","APARTMENT",0,0,"Original apartments"));assertEquals(26,city.civilians().size());
        assertEquals(13,city.households().size());assertEquals(city.initialCapital(),city.totalGold());
        assertEquals(CityLifeCodec.encode(city),CityLifeCodec.encode(CityLifeCodec.decode(CityLifeCodec.encode(city))));
    }
}
