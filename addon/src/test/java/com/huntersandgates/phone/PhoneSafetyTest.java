package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneSafetyTest{
    private static final UUID OWNER=new UUID(0,1),OTHER=new UUID(0,2),TOKEN=new UUID(0,3);
    @Test void trackingRequiresPersonalOwnershipOrCurrentRental(){
        assertTrue(PhoneSafety.explicitVehicleTracking(OWNER,OWNER,true,null,-1,10));
        assertFalse(PhoneSafety.explicitVehicleTracking(OTHER,OWNER,true,null,-1,10));
        assertFalse(PhoneSafety.explicitVehicleTracking(OWNER,OWNER,false,null,-1,10));
        assertTrue(PhoneSafety.explicitVehicleTracking(OTHER,OWNER,true,OTHER,10,10));
        assertFalse(PhoneSafety.explicitVehicleTracking(OTHER,OWNER,true,OTHER,10,11));
    }
    @Test void unsafeOrForeignLockChangesAreRefused(){
        assertTrue(PhoneSafety.mayChangeLock(true,true,false,true,false));
        assertTrue(PhoneSafety.mayChangeLock(true,true,false,false,true));
        assertFalse(PhoneSafety.mayChangeLock(false,true,false,true,true));
        assertFalse(PhoneSafety.mayChangeLock(true,false,false,true,true));
        assertFalse(PhoneSafety.mayChangeLock(true,true,true,true,true));
        assertFalse(PhoneSafety.mayChangeLock(true,true,false,false,false));
    }
    @Test void actionRequiresUnchangedEvidenceAndLease(){
        var row=new PhoneSafety.Row(PhoneSafety.Kind.VEHICLE,"Car","Stored",PhoneSafety.Action.LOCK);
        var current=new PhoneSafety.Evidence("car","owner-and-lock-version",row);
        var lease=new PhoneSafety.Lease(OWNER,TOKEN,100,List.of(current));
        assertTrue(lease.permits(OWNER,TOKEN,100,0,PhoneSafety.Action.LOCK,current));
        assertFalse(lease.permits(OTHER,TOKEN,100,0,PhoneSafety.Action.LOCK,current));
        assertFalse(lease.permits(OWNER,TOKEN,1301,0,PhoneSafety.Action.LOCK,current));
        assertFalse(lease.permits(OWNER,TOKEN,100,0,PhoneSafety.Action.UNLOCK,current));
        assertFalse(lease.permits(OWNER,TOKEN,100,0,PhoneSafety.Action.LOCK,new PhoneSafety.Evidence("car","changed-owner",row)));
        assertThrows(IllegalArgumentException.class,()->new PhoneSafety.Row(PhoneSafety.Kind.EMERGENCY_CONTACT,"Hospital","Visit",PhoneSafety.Action.REPORT_FIRE));
    }
}
