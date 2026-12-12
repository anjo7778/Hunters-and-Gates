package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedCurrentRoutes;
import com.huntersandgates.families.sans.ranged.RangedLegacyRoutes;
import com.huntersandgates.families.sans.ranged.RangedUtilityRules;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedUtilityRulesTest {
    @Test void addedUtilitiesAreVersionedWithoutChangingAnyHistoricalRouteOrArchive(){
        assertEquals(71,RangedLegacyRoutes.legacyIds().size());
        assertEquals(12,RangedLegacyRoutes.Destination.values().length);
        for(String id:RangedLegacyRoutes.legacyIds()){
            var old=RangedLegacyRoutes.route(id).orElseThrow();var active=RangedCurrentRoutes.route(1,id).orElseThrow();
            assertSame(old,active.legacy());assertNull(active.utility());
            assertEquals(old.destination().canonicalRoot,active.canonicalRoot());
            assertEquals(old.destination().castRequest(),active.castRequest());
        }
        assertFalse(RangedCurrentRoutes.route(1,"sans_gaster_colossus").orElseThrow().castRequest());
        assertEquals("",RangedCurrentRoutes.route(1,"sans_causality_lock").orElseThrow().canonicalRoot());
    }
    @Test void exactlyTwoNewRootsCannotFallThroughAnOldOrUnknownWorldVersion(){
        var actual=new HashSet<String>();
        for(var mode:RangedUtilityRules.Mode.values()){
            assertTrue(actual.add(mode.root));assertFalse(RangedLegacyRoutes.legacyIds().contains(mode.root));
            assertTrue(RangedLegacyRoutes.route(mode.root).isEmpty());
            var active=RangedCurrentRoutes.route(1,mode.root).orElseThrow();
            assertNull(active.legacy());assertSame(mode,active.utility());assertEquals(mode.root,active.canonicalRoot());assertTrue(active.castRequest());
            for(int version:new int[]{Integer.MIN_VALUE,-1,0,2,Integer.MAX_VALUE})assertTrue(RangedCurrentRoutes.route(version,mode.root).isEmpty());
        }
        assertEquals(Set.of("sans_awakened_eye","sans_sovereign_break_free"),actual);
        for(String absent:new String[]{null,"","sans_eye","sans_resistance","SANS_AWAKENED_EYE","sans_awakened_eye "})
            assertTrue(RangedCurrentRoutes.route(1,absent).isEmpty());
    }
    @Test void routeValueCannotCombineOrMislabelIndependentOwners(){
        var legacy=RangedLegacyRoutes.route("gaster_blaster").orElseThrow();
        assertThrows(IllegalArgumentException.class,()->new RangedCurrentRoutes.Route("gaster_blaster",null,null));
        assertThrows(IllegalArgumentException.class,()->new RangedCurrentRoutes.Route("gaster_blaster",legacy,RangedUtilityRules.Mode.EYE));
        assertThrows(IllegalArgumentException.class,()->new RangedCurrentRoutes.Route(RangedUtilityRules.EYE,legacy,null));
        assertThrows(IllegalArgumentException.class,()->new RangedCurrentRoutes.Route("gaster_blaster",null,RangedUtilityRules.Mode.EYE));
    }
    @Test void suppressionUnownedStatusesAndUnrelatedPersistentOwnersAreNeverCleanseTargets(){
        for(String mode:new String[]{null,"","suppress","karma","soul_dominion","minecraft:slowness","portal","phase","ROOT"})
            assertFalse(RangedUtilityRules.supportedControl(mode));
        for(String mode:new String[]{"root","stasis","tether","soul_lock","pull","metal_pull","lift","blue_soul","soul_slam","gravity_reverse","confuse","interrupt"})
            assertTrue(RangedUtilityRules.supportedControl(mode));
    }
    @Test void actualPressureMustBeMetAndEvenCompleteNativeResistanceIsNotImmunity(){
        assertFalse(RangedUtilityRules.overcomes(99.999,100,0));assertTrue(RangedUtilityRules.overcomes(100,100,0));
        assertFalse(RangedUtilityRules.overcomes(59.99,100,.4));assertTrue(RangedUtilityRules.overcomes(60,100,.4));
        assertFalse(RangedUtilityRules.overcomes(9.999,100,1));assertTrue(RangedUtilityRules.overcomes(10,100,1));
        assertFalse(RangedUtilityRules.overcomes(.099,0,1));assertTrue(RangedUtilityRules.overcomes(.1,0,1));
    }
    @Test void malformedOrNonpositiveContestInputsFailClosed(){
        for(double bad:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY,-1,0})
            assertFalse(RangedUtilityRules.overcomes(bad,1,0));
        for(double bad:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY,-1})
            assertFalse(RangedUtilityRules.overcomes(100,bad,0));
        for(double bad:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY,-.01,1.01})
            assertFalse(RangedUtilityRules.overcomes(100,100,bad));
    }
    @Test void MoreHostilePressureCannotTurnARefusalIntoPermission(){
        for(double output:new double[]{.01,.1,1,10,100,1e6})for(double resistance:new double[]{0,.2,.75,1}){
            boolean refused=false;
            for(double pressure:new double[]{0,.1,1,10,100,1000,1e7}){
                boolean allowed=RangedUtilityRules.overcomes(output,pressure,resistance);
                if(refused)assertFalse(allowed);if(!allowed)refused=true;
            }
        }
    }
    @Test void releaseWorkRetainsAllRemainingSupportedTicksWithinAFinitePaidBound(){
        assertEquals(2,RangedUtilityRules.releaseWork(1));assertEquals(2,RangedUtilityRules.releaseWork(40));
        assertEquals(3,RangedUtilityRules.releaseWork(41));assertEquals(6,RangedUtilityRules.releaseWork(200));
        int previous=0;
        for(int ticks=1;ticks<=200;ticks++){
            int work=RangedUtilityRules.releaseWork(ticks);assertTrue(work>=previous&&work>=2&&work<=6);previous=work;
            // The original positive native quote is rounded only once, including tiny selected output.
            assertTrue(UncappedProgressionRules.quote(UncappedProgressionRules.Band.NOMINAL,1e-9,0,work).orElseThrow()>0);
        }
        for(long invalid:new long[]{Long.MIN_VALUE,-1,0,201,Long.MAX_VALUE})assertEquals(-1,RangedUtilityRules.releaseWork(invalid));
    }
    @Test void finiteEyeSamplingHasExactlyFiveEligibleNativeWindowsAndNoPostExpiryWork(){
        int samples=0,lastSlot=-1;
        for(int tick=0;tick<300;tick++){
            int slot=tick/RangedUtilityRules.SAMPLE_INTERVAL;
            if(RangedUtilityRules.sampleDue(tick,samples)&&slot>lastSlot){
                assertEquals(samples*20,tick);samples++;lastSlot=slot;
            }
        }
        assertEquals(5,samples);assertEquals(100,RangedUtilityRules.EYE_TICKS);
        for(int invalid:new int[]{Integer.MIN_VALUE,-1,100,101,Integer.MAX_VALUE})assertFalse(RangedUtilityRules.sampleDue(invalid,0));
        for(int invalid:new int[]{-1,5,Integer.MAX_VALUE})assertFalse(RangedUtilityRules.sampleDue(80,invalid));
    }
    @Test void finiteObservationAndBothCanonicalClocksStayPositiveAndBounded(){
        assertEquals(32,RangedUtilityRules.QUERY_LIMIT);assertEquals(8,RangedUtilityRules.VISIBLE_LIMIT);
        assertEquals(16,RangedUtilityRules.EYE_RANGE);assertTrue(RangedUtilityRules.VISIBLE_LIMIT<RangedUtilityRules.QUERY_LIMIT);
        assertEquals(120,RangedUtilityRules.Mode.EYE.cooldown);assertEquals(100,RangedUtilityRules.Mode.BREAK_FREE.cooldown);
        int price=UncappedProgressionRules.quote(UncappedProgressionRules.Band.NOMINAL,0,0,RangedUtilityRules.SAMPLES).orElseThrow();
        assertTrue(price>0);assertEquals(5*UncappedProgressionRules.quote(UncappedProgressionRules.Band.NOMINAL,0,0,1).orElseThrow(),price);
    }
}
