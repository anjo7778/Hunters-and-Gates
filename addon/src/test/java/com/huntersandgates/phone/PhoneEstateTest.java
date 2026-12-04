package com.huntersandgates.phone;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class PhoneEstateTest{
    private static PhoneEstate.Row apartment(long price){return new PhoneEstate.Row("Apartment","1 Way","Region",10,20,price,25,false,false,-1,true,true);}
    @Test void onlyExactCurrentOwnerScopedVersionAndQuotedActionCanAuthorize(){
        var actor=new UUID(0,1);var token=new UUID(0,2);var offer=new PhoneEstate.Offer("f/0/0/apartment/0",1,apartment(5000));
        var lease=new PhoneEstate.Lease(actor,token,100,List.of(offer));
        assertTrue(lease.permits(actor,token,100,0,PhoneEstate.Action.BUY,offer));
        assertFalse(lease.permits(actor,token,100,0,PhoneEstate.Action.BUY,new PhoneEstate.Offer(offer.id(),2,offer.row())));
        assertFalse(lease.permits(actor,token,100,0,PhoneEstate.Action.BUY,new PhoneEstate.Offer(offer.id(),1,apartment(6000))));
        assertFalse(lease.permits(token,token,100,0,PhoneEstate.Action.BUY,offer));
        assertFalse(lease.permits(actor,token,1301,0,PhoneEstate.Action.BUY,offer));
        assertEquals(175,offer.row().cost(PhoneEstate.Action.RENT_WEEK));
    }
    @Test void customRentAndResaleUseBoundedNativeAmounts(){
        var available=apartment(5000);
        assertEquals(750,available.cost(PhoneEstate.Action.RENT_CUSTOM,30));
        assertThrows(IllegalArgumentException.class,()->available.cost(PhoneEstate.Action.RENT_CUSTOM,31));
        var owned=new PhoneEstate.Row("House","1 Way","Region",0,0,0,0,true,false,-1,false,false,9600);
        assertTrue(owned.permits(PhoneEstate.Action.SELL));
        assertFalse(owned.permits(PhoneEstate.Action.BUY));
        assertEquals(9600,owned.cost(PhoneEstate.Action.SELL));
        assertThrows(IllegalArgumentException.class,()->new PhoneEstate.Row("House","1 Way","Region",0,0,0,0,false,false,-1,false,false,9600));
    }
    @Test void ownedAndRentedCannotBeSoldAsVacant(){
        assertThrows(IllegalArgumentException.class,()->new PhoneEstate.Row("House","1 Way","Region",0,0,12000,60,true,false,-1,true,true));
        assertThrows(IllegalArgumentException.class,()->new PhoneEstate.Row("House","1 Way","Region",0,0,12000,60,false,true,7,true,true));
        assertFalse(PhoneEstate.unavailable("No native property registry.").available());
    }
}
