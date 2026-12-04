package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneCredentialsTest {
    private static final UUID OWNER=new UUID(0,1), OTHER=new UUID(0,2), TOKEN=new UUID(0,3);
    @Test void possessionOrUnlockedPublicAccessCannotBecomeNamedCredential(){
        assertFalse(PhoneCredentials.explicitVehicleAccess(OWNER,OTHER,true,null,-1,0,false));
        assertTrue(PhoneCredentials.explicitVehicleAccess(OWNER,OWNER,true,null,-1,0,false));
        assertFalse(PhoneCredentials.explicitVehicleAccess(OWNER,OWNER,false,null,-1,0,false));
        assertTrue(PhoneCredentials.explicitVehicleAccess(OWNER,OTHER,true,OWNER,7,7,false));
        assertFalse(PhoneCredentials.explicitVehicleAccess(OWNER,OTHER,true,OWNER,7,8,false));
        assertTrue(PhoneCredentials.explicitVehicleAccess(OWNER,OTHER,true,null,-1,0,true));
        assertFalse(PhoneCredentials.explicitPropertyAccess(OWNER,OTHER,true,OWNER,7,7,false));
        assertTrue(PhoneCredentials.explicitPropertyAccess(OWNER,OTHER,true,OWNER,7,6,false));
        assertFalse(PhoneCredentials.holderMatches(OWNER,OTHER));
        assertTrue(PhoneCredentials.holderMatches(OWNER,OWNER));
    }
    @Test void oneQuoteRequiresSameOwnerRecordAndCurrentEntitlement(){
        var good=new PhoneCredentials.Evidence("license",new PhoneCredentials.Row(PhoneCredentials.Kind.HUNTER_LICENSE,"Hunter license","Rank B · ACTIVE",true));
        var suspended=new PhoneCredentials.Evidence("license",new PhoneCredentials.Row(PhoneCredentials.Kind.HUNTER_LICENSE,"Hunter license","Rank B · SUSPENDED",false));
        var lease=new PhoneCredentials.Lease(OWNER,TOKEN,100,List.of(good));
        assertTrue(lease.permits(OWNER,TOKEN,100,0,good));
        assertFalse(lease.permits(OTHER,TOKEN,100,0,good));
        assertFalse(lease.permits(OWNER,TOKEN,100,0,suspended));
        assertFalse(lease.permits(OWNER,TOKEN,1301,0,good));
        assertFalse(lease.permits(OWNER,TOKEN,100,1,good));
        assertTrue(new PhoneCredentials.Row(PhoneCredentials.Kind.PROPERTY_KEYCARD,"Property","Native replacement",true).issueable());
        assertTrue(PhoneCredentials.passportMatches(OWNER,OWNER,true,true,1,"country/1"));
        assertFalse(PhoneCredentials.passportMatches(OWNER,OTHER,true,true,1,"country/1"));
        assertFalse(PhoneCredentials.passportMatches(OWNER,OWNER,false,true,1,"country/1"));
        assertFalse(PhoneCredentials.passportMatches(OWNER,OWNER,true,true,2,"country/1"));
    }
}
