package com.huntersandgates.phone;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class PhoneTravelTest{
    @Test void mapShortcutOnlySelectsAnExistingRoadOfferAndCannotSubmitATicket(){
        var stop=new PhoneTravel.Row("Stop","Active GPS",0,-1,-1,PhoneTravel.Action.STOP_NAVIGATION);
        var fare=new PhoneTravel.Row("Guild reception","Ticket",10,10,20,PhoneTravel.Action.BOOK);
        var road=new PhoneTravel.Row("Guild reception","Door",0,-1,-1,PhoneTravel.Action.NAVIGATE);
        var id=UUID.randomUUID();
        assertEquals(-1,new PhoneTravel.View(false,List.of(),null,"Offline").directionsIndex());
        assertEquals(-1,new PhoneTravel.View(true,List.of(stop,fare),id,"Active").directionsIndex());
        assertEquals(-1,new PhoneTravel.View(true,List.of(road),null,"Expired").directionsIndex());
        var current=new PhoneTravel.View(true,List.of(stop,fare,road,road),id,"Active");
        assertEquals(2,current.directionsIndex());
        assertEquals(id,current.token());
        assertEquals(List.of(stop,fare,road,road),current.rows());
    }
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
    @Test void dealershipActionsUseExplicitReviewAndNeverInventSchedules(){
        var buy=new PhoneTravel.Row("Buy car","1200 gold",1200,-1,-1,PhoneTravel.Action.BUY_VEHICLE);
        var sale=new PhoneTravel.Row("Sell car","Receive 600 gold",600,-1,-1,PhoneTravel.Action.SELL_VEHICLE);
        var collect=new PhoneTravel.Row("Collect car","Stored here",0,-1,-1,PhoneTravel.Action.COLLECT_VEHICLE);
        assertTrue(buy.action().requiresConfirmation());assertTrue(sale.action().requiresConfirmation());
        assertTrue(collect.action().requiresConfirmation());assertFalse(PhoneTravel.Action.BOARD.vehicleAction());
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Car","Invalid",0,-1,-1,PhoneTravel.Action.BUY_VEHICLE));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Car","Invalid",1,-1,-1,PhoneTravel.Action.COLLECT_VEHICLE));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Car","Invalid",1200,10,20,PhoneTravel.Action.BUY_VEHICLE));
        assertFalse(PhoneTravel.sameServiceQuote(buy,buy));
    }
    @Test void scheduledDepartureCanAdvanceButPriceAndDurationCannot(){
        var shown=new PhoneTravel.Row("Bus","Registered route",10,20,40,PhoneTravel.Action.BOOK);
        assertTrue(PhoneTravel.sameServiceQuote(shown,new PhoneTravel.Row("Bus","Registered route",10,21,41,PhoneTravel.Action.BOOK)));
        assertFalse(PhoneTravel.sameServiceQuote(shown,new PhoneTravel.Row("Bus","Registered route",11,21,41,PhoneTravel.Action.BOOK)));
        assertFalse(PhoneTravel.sameServiceQuote(shown,new PhoneTravel.Row("Bus","Registered route",10,21,50,PhoneTravel.Action.BOOK)));
        assertFalse(PhoneTravel.sameServiceQuote(shown,new PhoneTravel.Row("Bus","Registered route",10,19,39,PhoneTravel.Action.BOOK)));
    }
    @Test void transferAndCharterRowsHaveDistinctAdmissionAndReview(){
        var transfer=new PhoneTravel.Row("Two legs","Taxi then metro",12,20,40,PhoneTravel.Action.BOOK_TRANSFER);
        var charter=new PhoneTravel.Row("Private aircraft","Exact empty aircraft",500,-1,-1,PhoneTravel.Action.BOOK_CHARTER);
        assertTrue(transfer.action().requiresConfirmation());assertTrue(charter.action().requiresConfirmation());
        assertFalse(transfer.action().vehicleAction());assertFalse(charter.action().vehicleAction());
        assertTrue(PhoneTravel.sameServiceQuote(transfer,new PhoneTravel.Row("Two legs","Taxi then metro",12,21,41,PhoneTravel.Action.BOOK_TRANSFER)));
        assertFalse(PhoneTravel.sameServiceQuote(transfer,new PhoneTravel.Row("Two legs","Taxi then metro",12,21,41,PhoneTravel.Action.BOOK)));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Charter","Invalid schedule",500,20,40,PhoneTravel.Action.BOOK_CHARTER));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Transfer","Missing schedule",12,-1,-1,PhoneTravel.Action.BOOK_TRANSFER));
    }
    @Test void aircraftAndCharterGuestActionsAreExplicitAndDistinct(){
        var purchase=new PhoneTravel.Row("Private plane","12800 gold",12800,-1,-1,PhoneTravel.Action.BUY_AIRCRAFT);
        var invitation=new PhoneTravel.Row("Invite guest","Matching flight ticket required",0,-1,-1,PhoneTravel.Action.INVITE_CHARTER_GUEST);
        assertTrue(purchase.action().aircraftAction());assertTrue(purchase.action().requiresConfirmation());
        assertTrue(invitation.action().guestAction());assertTrue(invitation.action().requiresConfirmation());
        assertFalse(invitation.action().aircraftAction());assertFalse(purchase.action().vehicleAction());
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Guest","Invalid",1,-1,-1,PhoneTravel.Action.REVOKE_CHARTER_GUEST));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Aircraft","Invalid",0,-1,-1,PhoneTravel.Action.REPAIR_AIRCRAFT));
        assertThrows(IllegalArgumentException.class,()->new PhoneTravel.Row("Aircraft","Invalid",12800,10,20,PhoneTravel.Action.BUY_AIRCRAFT));
    }
    @Test void travelLeaseIsOwnerBoundAndExpires(){
        var actor=new UUID(0,1);var token=new UUID(0,2);
        assertTrue(PhoneTravel.validLease(actor,actor,token,token,10,1210));
        assertFalse(PhoneTravel.validLease(actor,actor,token,token,10,1211));
        assertFalse(PhoneTravel.validLease(actor,token,token,token,10,10));
        assertFalse(PhoneTravel.validLease(actor,actor,token,actor,10,10));
    }
}
