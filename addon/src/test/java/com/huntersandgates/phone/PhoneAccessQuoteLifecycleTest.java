package com.huntersandgates.phone;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneAccessQuoteLifecycleTest {
    @Test void travelSiblingInvalidationMatchesNativeVehicleAircraftAndGuestOperations(){
        var expected=EnumSet.of(PhoneTravel.Action.BUY_VEHICLE,PhoneTravel.Action.BUY_USED_VEHICLE,
                PhoneTravel.Action.SELL_VEHICLE,PhoneTravel.Action.RENT_VEHICLE,PhoneTravel.Action.COLLECT_VEHICLE,
                PhoneTravel.Action.STORE_VEHICLE,PhoneTravel.Action.RETURN_RENTAL,PhoneTravel.Action.REPAIR_VEHICLE,
                PhoneTravel.Action.BUY_AIRCRAFT,PhoneTravel.Action.COLLECT_AIRCRAFT,PhoneTravel.Action.STORE_AIRCRAFT,
                PhoneTravel.Action.REPAIR_AIRCRAFT,PhoneTravel.Action.INVITE_CHARTER_GUEST,PhoneTravel.Action.REVOKE_CHARTER_GUEST);
        for(var action:PhoneTravel.Action.values())assertEquals(expected.contains(action),action.invalidatesAccessQuotes(),action.name());
    }
    @Test void safetySiblingInvalidationMatchesNativeMedicalAndGuestOperations(){
        var expected=EnumSet.of(PhoneSafety.Action.ASSIST_BOARDING,PhoneSafety.Action.TREAT_ON_SCENE,
                PhoneSafety.Action.DISPATCH_AMBULANCE,PhoneSafety.Action.REQUEST_AMBULANCE);
        for(var action:PhoneSafety.Action.values()){
            assertEquals(expected.contains(action),action.invalidatesTravelQuote(),action.name());
            assertEquals(action==PhoneSafety.Action.GRANT_PROPERTY_GUEST||action==PhoneSafety.Action.REVOKE_PROPERTY_GUEST,
                    action.propertyGuest(),action.name());
        }
    }
    @Test void expiredSiblingViewsKeepRowsButRemoveActionTokens(){
        UUID token=UUID.randomUUID();String reason="Reopen the phone to refresh this quote.";
        var t=new PhoneTravel.View(true,List.of(new PhoneTravel.Row("Bus","Scheduled service",10,20,30,PhoneTravel.Action.BOOK)),token,"Travel");
        var s=new PhoneSafety.View(true,List.of(new PhoneSafety.Row(PhoneSafety.Kind.VEHICLE,"Car","Private vehicle",PhoneSafety.Action.LOCK)),token,"Safety");
        var c=new PhoneCredentials.View(true,1,List.of(new PhoneCredentials.Row(PhoneCredentials.Kind.VEHICLE_KEY,"Car key","Native key",true)),token,"Identity");
        var e=new PhoneEstate.View(true,1,List.of(new PhoneEstate.Row("Home","1 Oak Street","City",0,0,100,10,false,false,-1,true,true)),token,"Property");
        assertEquals(t.rows(),t.expired(reason).rows());assertNull(t.expired(reason).token());assertEquals(reason,t.expired(reason).message());
        assertEquals(s.rows(),s.expired(reason).rows());assertNull(s.expired(reason).token());assertEquals(reason,s.expired(reason).message());
        assertEquals(c.rows(),c.expired(reason).rows());assertNull(c.expired(reason).token());assertEquals(c.total(),c.expired(reason).total());
        assertEquals(e.rows(),e.expired(reason).rows());assertNull(e.expired(reason).token());assertEquals(e.total(),e.expired(reason).total());
        assertEquals(token,t.token());assertEquals(token,s.token());assertEquals(token,c.token());assertEquals(token,e.token());
        assertFalse(PhoneTravel.unavailable("Unavailable").expired(reason).available());
        assertFalse(PhoneSafety.unavailable("Unavailable").expired(reason).available());
        assertFalse(PhoneCredentials.unavailable("Unavailable").expired(reason).available());
        assertFalse(PhoneEstate.unavailable("Unavailable").expired(reason).available());
    }
}
