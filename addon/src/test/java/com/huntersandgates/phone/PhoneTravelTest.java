package com.huntersandgates.phone;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class PhoneTravelTest{
    @Test void publicRoutesExcludePrivateAndRescueFares(){
        assertTrue(PhoneTravel.publicRoute("road/123"));
        assertFalse(PhoneTravel.publicRoute("rescue/road/123"));
        assertFalse(PhoneTravel.publicRoute("charter/1/123"));
        assertFalse(PhoneTravel.publicRoute(null));
    }
    @Test void invalidPricesAndSchedulesCannotBeDisplayedAsBookable(){
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Train","Ready",-1,10,20,PhoneTravel.Action.BOOK));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Train","Ready",10,20,10,PhoneTravel.Action.BOOK));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Train","Ready",10,-1,-1,PhoneTravel.Action.BOOK));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.View(false,List.of(new PhoneTravel.Row("Train","Ready",10,10,20,PhoneTravel.Action.BOOK)),null,"Offline"));
    }
    @Test void scheduledDepartureCanAdvanceButPriceAndDurationCannot(){
        var shown=new PhoneTravel.Row("Bus","Registered route",10,20,40,PhoneTravel.Action.BOOK);
        assertTrue(PhoneTravel.sameServiceQuote(shown,new PhoneTravel.Row("Bus","Registered route",10,21,41,PhoneTravel.Action.BOOK)));
        assertFalse(PhoneTravel.sameServiceQuote(shown,new PhoneTravel.Row("Bus","Registered route",11,21,41,PhoneTravel.Action.BOOK)));
        assertFalse(PhoneTravel.sameServiceQuote(shown,new PhoneTravel.Row("Bus","Registered route",10,21,50,PhoneTravel.Action.BOOK)));
        assertFalse(PhoneTravel.sameServiceQuote(shown,new PhoneTravel.Row("Bus","Registered route",10,19,39,PhoneTravel.Action.BOOK)));
    }
    @Test void travelLeaseIsOwnerBoundAndExpires(){
        var actor=new UUID(0,1);var token=new UUID(0,2);
        assertTrue(PhoneTravel.validLease(actor,actor,token,token,10,1210));
        assertFalse(PhoneTravel.validLease(actor,actor,token,token,10,1211));
        assertFalse(PhoneTravel.validLease(actor,token,token,token,10,10));
        assertFalse(PhoneTravel.validLease(actor,actor,token,actor,10,10));
    }
}
