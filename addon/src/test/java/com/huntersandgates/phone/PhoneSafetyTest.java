package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneSafetyTest{
    private static final UUID OWNER=new UUID(0,1),OTHER=new UUID(0,2),TOKEN=new UUID(0,3);
    @Test void guestChangeBindsExactDeedVersionAndDirection(){
        var row=new PhoneSafety.Row(PhoneSafety.Kind.PROPERTY_ACCESS,"Grant guest","Named guest only",PhoneSafety.Action.GRANT_PROPERTY_GUEST);
        var proof=new PhoneSafety.Evidence("property|"+OTHER,"deed:4:"+OWNER,row);
        var lease=new PhoneSafety.Lease(OWNER,TOKEN,10,List.of(proof));
        assertTrue(lease.permits(OWNER,TOKEN,11,0,PhoneSafety.Action.GRANT_PROPERTY_GUEST,proof));
        assertFalse(lease.permits(OWNER,TOKEN,11,0,PhoneSafety.Action.REVOKE_PROPERTY_GUEST,proof));
        assertFalse(lease.permits(OTHER,TOKEN,11,0,PhoneSafety.Action.GRANT_PROPERTY_GUEST,proof));
        assertFalse(lease.permits(OWNER,TOKEN,11,0,PhoneSafety.Action.GRANT_PROPERTY_GUEST,
                new PhoneSafety.Evidence(proof.target(),"deed:5:"+OWNER,row)));
    }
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
    @Test void sameWarningCannotAuthorizeAnotherGateEpisodeOrAnotherViewer(){
        var row=new PhoneSafety.Row(PhoneSafety.Kind.HUNTER_SOS,"Help","Witnessed escape",PhoneSafety.Action.REQUEST_HUNTER);
        var witness=new PhoneSafety.Evidence("gate","threat:0",row);
        var lease=new PhoneSafety.Lease(OWNER,TOKEN,100,List.of(witness));
        assertTrue(lease.permits(OWNER,TOKEN,101,0,row.action(),witness));
        assertFalse(lease.permits(OTHER,TOKEN,101,0,row.action(),witness));
        assertFalse(lease.permits(OWNER,OTHER,101,0,row.action(),witness));
        assertFalse(lease.permits(OWNER,TOKEN,101,0,row.action(),new PhoneSafety.Evidence("gate","threat:1",row)));
        assertFalse(lease.permits(OWNER,TOKEN,101,0,row.action(),new PhoneSafety.Evidence("elsewhere","threat:0",row)));
        assertFalse(lease.permits(OWNER,TOKEN,101,0,PhoneSafety.Action.CANCEL_HUNTER,witness));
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

    @Test void recoveryOnlyAuthorizesItsOwnExactRow(){
        var row=new PhoneSafety.Row(PhoneSafety.Kind.RECOVERY,"Recovery","40 gold",PhoneSafety.Action.RECOVER);
        assertThrows(IllegalArgumentException.class,()->new PhoneSafety.Row(PhoneSafety.Kind.VEHICLE,"Car","40 gold",PhoneSafety.Action.RECOVER));
        var actor=UUID.randomUUID();var token=UUID.randomUUID();
        var quote=new PhoneSafety.Evidence("car|garage","owner:generation:route:40",row);
        var lease=new PhoneSafety.Lease(actor,token,10,List.of(quote));
        assertTrue(lease.permits(actor,token,11,0,PhoneSafety.Action.RECOVER,quote));
        assertFalse(lease.permits(actor,token,11,0,PhoneSafety.Action.RECOVER,new PhoneSafety.Evidence("car|garage","owner:generation:changed:40",row)));
        assertFalse(lease.permits(UUID.randomUUID(),token,11,0,PhoneSafety.Action.RECOVER,quote));
    }

    @Test void medicalActionsRequireTheExactNativeMedicalEvidence(){
        var actor=UUID.randomUUID();var token=UUID.randomUUID();
        var row=new PhoneSafety.Row(PhoneSafety.Kind.MEDICAL,"Local SOS","40 gold on treatment",PhoneSafety.Action.REQUEST_MEDIC);
        var proof=new PhoneSafety.Evidence("clinic","medic:propertyVersion:40",row);
        var lease=new PhoneSafety.Lease(actor,token,100,List.of(proof));
        assertTrue(lease.permits(actor,token,101,0,PhoneSafety.Action.REQUEST_MEDIC,proof));
        assertFalse(lease.permits(actor,token,101,0,PhoneSafety.Action.CANCEL_MEDIC,proof));
        assertFalse(lease.permits(actor,token,101,0,PhoneSafety.Action.REQUEST_MEDIC,
                new PhoneSafety.Evidence("clinic","otherMedic:propertyVersion:40",row)));
        assertThrows(IllegalArgumentException.class,()->new PhoneSafety.Row(PhoneSafety.Kind.INCIDENT,"Fire","Response",PhoneSafety.Action.REQUEST_MEDIC));
    }

    @Test void ambulanceFareRequiresExactHospitalAndRoadProof(){
        var row=new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"Medical ambulance","12 gold fare; treatment separate",PhoneSafety.Action.REQUEST_AMBULANCE);
        var evidence=new PhoneSafety.Evidence("road/id","route:fare:property:staff",row);
        var lease=new PhoneSafety.Lease(OWNER,TOKEN,20,List.of(evidence));
        assertTrue(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.REQUEST_AMBULANCE,evidence));
        assertFalse(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.REQUEST_MEDIC,evidence));
        assertFalse(lease.permits(OTHER,TOKEN,21,0,PhoneSafety.Action.REQUEST_AMBULANCE,evidence));
        assertFalse(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.REQUEST_AMBULANCE,
                new PhoneSafety.Evidence("road/id","route:fare:property:changed-staff",row)));
        assertThrows(IllegalArgumentException.class,()->new PhoneSafety.Row(PhoneSafety.Kind.MEDICAL,"Clinic","12 gold",PhoneSafety.Action.REQUEST_AMBULANCE));
    }

    @Test void stretcherAssistanceIsASeparateOwnerScopedAction(){
        var row=new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"Stretcher","No added fare",PhoneSafety.Action.ASSIST_BOARDING);
        var proof=new PhoneSafety.Evidence("ticket","clinician:start:staging:route",row);
        var lease=new PhoneSafety.Lease(OWNER,TOKEN,20,List.of(proof));
        assertTrue(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.ASSIST_BOARDING,proof));
        assertFalse(lease.permits(OTHER,TOKEN,21,0,PhoneSafety.Action.ASSIST_BOARDING,proof));
        assertFalse(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.TREAT_ON_SCENE,proof));
        assertFalse(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.ASSIST_BOARDING,
                new PhoneSafety.Evidence("ticket","clinician:changed:staging:route",row)));
        assertThrows(IllegalArgumentException.class,()->new PhoneSafety.Row(PhoneSafety.Kind.MEDICAL,"Care","Free",PhoneSafety.Action.ASSIST_BOARDING));
    }

    @Test void sceneCareRequiresSeparateExplicitConsentAndUnchangedClinician(){
        var row=new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"On-scene care","40 gold; daily limit",PhoneSafety.Action.TREAT_ON_SCENE);
        var evidence=new PhoneSafety.Evidence("ticket","clinician:hospital:version:day:40",row);
        var lease=new PhoneSafety.Lease(OWNER,TOKEN,20,List.of(evidence));
        assertTrue(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.TREAT_ON_SCENE,evidence));
        assertFalse(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.DISPATCH_AMBULANCE,evidence));
        assertFalse(lease.permits(OTHER,TOKEN,21,0,PhoneSafety.Action.TREAT_ON_SCENE,evidence));
        assertFalse(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.TREAT_ON_SCENE,
                new PhoneSafety.Evidence("ticket","other-clinician:hospital:version:day:40",row)));
        assertThrows(IllegalArgumentException.class,()->new PhoneSafety.Row(PhoneSafety.Kind.MEDICAL,"Care","40 gold",PhoneSafety.Action.TREAT_ON_SCENE));
    }

    @Test void outboundDispatchIsNotAuthorizedByAnOrdinaryRideQuote(){
        var ordinary=new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"Ride","2 gold",PhoneSafety.Action.REQUEST_AMBULANCE);
        var proof=new PhoneSafety.Evidence("road/back","ordinary",ordinary);
        var lease=new PhoneSafety.Lease(OWNER,TOKEN,20,List.of(proof));
        assertFalse(lease.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.DISPATCH_AMBULANCE,proof));
        assertThrows(IllegalArgumentException.class,()->new PhoneSafety.Row(PhoneSafety.Kind.MEDICAL,"Clinic","Dispatch",PhoneSafety.Action.DISPATCH_AMBULANCE));
        var dispatch=new PhoneSafety.Row(PhoneSafety.Kind.AMBULANCE,"Dispatch","4 gold",PhoneSafety.Action.DISPATCH_AMBULANCE);
        var both=new PhoneSafety.Evidence("road/out","out:back:staff",dispatch);
        var dispatched=new PhoneSafety.Lease(OWNER,TOKEN,20,List.of(both));
        assertTrue(dispatched.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.DISPATCH_AMBULANCE,both));
        assertFalse(dispatched.permits(OWNER,TOKEN,21,0,PhoneSafety.Action.DISPATCH_AMBULANCE,
                new PhoneSafety.Evidence("road/out","out:changed:staff",dispatch)));
    }

    @Test void hunterRescueRequiresExactIncidentAndThreatEvidence(){
        var actor=UUID.randomUUID();var token=UUID.randomUUID();
        var row=new PhoneSafety.Row(PhoneSafety.Kind.HUNTER_SOS,"Hunter SOS","Actual witnessed threat",PhoneSafety.Action.REQUEST_HUNTER);
        var proof=new PhoneSafety.Evidence("incident","native-threat",row);
        var lease=new PhoneSafety.Lease(actor,token,100,List.of(proof));
        assertTrue(lease.permits(actor,token,101,0,PhoneSafety.Action.REQUEST_HUNTER,proof));
        assertFalse(lease.permits(actor,token,101,0,PhoneSafety.Action.REQUEST_HUNTER,
                new PhoneSafety.Evidence("incident","other-threat",row)));
        assertFalse(lease.permits(actor,token,101,0,PhoneSafety.Action.CANCEL_HUNTER,proof));
        assertThrows(IllegalArgumentException.class,()->new PhoneSafety.Row(PhoneSafety.Kind.VEHICLE,"Car","Invalid",PhoneSafety.Action.REQUEST_HUNTER));
    }
}
