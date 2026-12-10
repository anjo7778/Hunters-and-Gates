package com.huntersandgates.worldgen.provider;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.worldgen.provider.CityProviderAdmission.Mode.*;

final class CityProviderAdmissionTest {
    private static CityProviderAdmission.Mode mode(boolean... f){
        return CityProviderAdmission.decide(f[0],f[1],f[2],f[3],f[4],f[5],f[6]);
    }
    @Test void ordinaryWorldAndNativeReplacementHaveSeparateAdmission(){
        assertEquals(LEGACY,mode(false,false,false,false,false,false,false));
        assertEquals(CREATE,mode(true,false,false,false,false,false,false));
        assertEquals(REPLACEMENT_UNBOUND,mode(true,false,false,false,false,false,true));
        assertEquals(RESTORE,mode(true,true,true,true,false,true,true));
        assertEquals(RESTORE,mode(true,true,false,true,false,false,false));
    }
    @Test void missingProviderOrUnreadableCheckpointCannotFallBack(){
        assertThrows(IllegalStateException.class,()->mode(false,true,true,true,false,false,true));
        assertThrows(IllegalStateException.class,()->mode(true,false,true,false,false,false,false));
        assertThrows(IllegalStateException.class,()->mode(true,true,true,false,false,false,true));
        assertThrows(IllegalStateException.class,()->mode(false,false,true,false,false,false,true));
    }
    @Test void activeLegacyInfrastructureAndPriorMarkerPreventRebinding(){
        assertThrows(IllegalStateException.class,()->mode(true,true,true,true,true,true,true));
        assertThrows(IllegalStateException.class,()->mode(true,false,false,false,false,true,false));
        assertThrows(IllegalStateException.class,()->mode(true,false,false,false,true,false,true));
    }
    @Test void sameNativeGeometryOwnerRestoresWithoutAcquiringFullInfrastructure(){
        assertFalse(CityProviderAdmission.planningRestoreConflict(false,false,false,false,false,false));
        assertFalse(CityProviderAdmission.planningRestoreConflict(false,true,true,false,false,false));
        assertEquals(RESTORE,mode(true,true,true,true,
                CityProviderAdmission.planningRestoreConflict(false,false,false,false,false,false),true,true));
        for(boolean[] state:new boolean[][]{{true,false,false,false,false},{true,true,true,false,false},
                {false,false,false,true,false},{false,false,false,false,true}}){
            boolean conflict=CityProviderAdmission.planningRestoreConflict(false,state[0],state[1],state[2],state[3],state[4]);
            assertTrue(conflict);assertThrows(IllegalStateException.class,()->mode(true,true,true,true,conflict,true,true));
        }
    }
    @Test void fullNativeOwnerStillRequiresItsHealthyEnabledActivation(){
        assertFalse(CityProviderAdmission.planningRestoreConflict(true,true,true,true,true,true));
        for(boolean[] state:new boolean[][]{{false,false,false},{true,false,false},{true,true,false}})
            assertTrue(CityProviderAdmission.planningRestoreConflict(true,state[0],state[1],state[2],false,false));
    }

}
