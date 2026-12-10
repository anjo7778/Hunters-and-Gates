package com.huntersandgates.test;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MunicipalObserverFollowPolicyTest {
    private static final UUID ORIGINAL = new UUID(0,1);

    @Test void observedFailureIsAdmittedOnceOnlyWithOriginalLoadedPassenger() {
        var p = new MunicipalObserverFollowPolicy();
        assertFalse(p.admit(null,true,true,true,false,true,374,-82,378,-97));
        assertFalse(p.admit(ORIGINAL,false,true,true,false,true,374,-82,378,-97));
        assertFalse(p.admit(ORIGINAL,true,false,true,false,true,374,-82,378,-97));
        assertFalse(p.admit(ORIGINAL,true,true,false,false,true,374,-82,378,-97));
        assertFalse(p.admit(ORIGINAL,true,true,true,true,true,374,-82,378,-97));
        assertFalse(p.admit(ORIGINAL,true,true,true,false,false,374,-82,378,-97));
        assertFalse(p.admit(ORIGINAL,true,true,true,true,false,374,-82,378,-97));
        assertFalse(p.admit(ORIGINAL,true,true,true,false,true,374,-100,378,-97));
        assertEquals(0,p.attempts());
        assertTrue(p.admit(ORIGINAL,true,true,true,false,true,374,-82,378,-97));
        assertFalse(p.admit(ORIGINAL,true,true,true,false,true,375,-82,379,-97));
        assertEquals(1,p.attempts());
    }

    @Test void originalVehicleAndChunkAreBoundedEvenAtNegativeCoordinates() {
        var p = new MunicipalObserverFollowPolicy();
        assertTrue(p.admit(ORIGINAL,true,true,true,false,true,0,0,-1,0));
        assertFalse(p.admit(ORIGINAL,true,true,true,false,true,0,0,-16,0));
        assertTrue(p.admit(ORIGINAL,true,true,true,false,true,0,0,-17,0));
        for(int i=2;i<MunicipalObserverFollowPolicy.MAX_ATTEMPTS;i++)
            assertTrue(p.admit(new UUID(0,i),true,true,true,false,true,0,0,-1,0));
        assertEquals(MunicipalObserverFollowPolicy.MAX_ATTEMPTS,p.attempts());
        assertFalse(p.admit(new UUID(0,99),true,true,true,false,true,0,0,-1,0));
    }
    @Test void originalGreenCrossingRecordIdentifiesTheObserverDespiteCommandedStop() {
        assertTrue(MunicipalObserverFollowPolicy.obstructs(ORIGINAL, java.util.Map.of(
                "driverStop", "commanded_stop", "signalReason", "pedestrian_in_crossing",
                "signalPedestrians", "[ServerPlayer/" + ORIGINAL + "@(370.5,72.0,-109.5)/alive=true]")));
        assertTrue(MunicipalObserverFollowPolicy.obstructs(ORIGINAL,
                java.util.Map.of("driverStop", "pedestrian:" + ORIGINAL)));
    }

    @Test void redPhasesAndOtherPedestriansNeverAuthorizeAnObserverMove() {
        var person = "[ServerPlayer/" + ORIGINAL + "@(370.5,72.0,-109.5)]";
        assertFalse(MunicipalObserverFollowPolicy.obstructs(ORIGINAL, java.util.Map.of(
                "driverStop", "commanded_stop", "signalReason", "red_phase", "signalPedestrians", person)));
        assertFalse(MunicipalObserverFollowPolicy.obstructs(new UUID(0,2), java.util.Map.of(
                "signalReason", "pedestrian_in_crossing", "signalPedestrians", person)));
        assertFalse(MunicipalObserverFollowPolicy.obstructs(ORIGINAL, java.util.Map.of(
                "signalReason", "pedestrian_in_crossing", "signalPedestrians", "[Villager/" + ORIGINAL + "@(0,0,0)]")));
        assertFalse(MunicipalObserverFollowPolicy.obstructs(ORIGINAL, java.util.Map.of()));
    }
}
