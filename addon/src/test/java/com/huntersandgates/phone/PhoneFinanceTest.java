package com.huntersandgates.phone;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneFinanceTest{
    private static final UUID OWNER=new UUID(0,1),OTHER=new UUID(0,2);
    @Test void savingsAreStrictlyOwnerBoundAndCorruptionDoesNotResetPrincipal(){
        assertEquals(0,PhoneSavings.read(OWNER,null).orElseThrow());
        assertEquals(PhoneSavings.MAX,PhoneSavings.read(OWNER,PhoneSavings.encode(OWNER,PhoneSavings.MAX)).orElseThrow());
        assertTrue(PhoneSavings.read(OTHER,PhoneSavings.encode(OWNER,100)).isEmpty());
        for(String bad:List.of("","2:"+OWNER+":100","1:"+OWNER+":-10","1:"+OWNER+":010","1:"+OWNER+":1000000000000001"))
            assertTrue(PhoneSavings.read(OWNER,bad).isEmpty());
    }
    @Test void reserveAndWithdrawalRespectNativeWalletCapacity(){
        assertEquals(100,PhoneSavings.depositLimit(100,50));
        assertEquals(5,PhoneSavings.depositLimit(100,PhoneSavings.MAX-5));
        assertEquals(10,PhoneSavings.withdrawLimit(PhoneSavings.MAX-10,100));
        assertEquals(0,PhoneSavings.withdrawLimit(-1,100));
    }
    @Test void nativePaymentOffersAreBounded(){
        var row=new PhoneFinance.Row(PhoneFinance.Action.BUY_GOODS,"Bread","4 gold each",4,16);
        assertEquals(64,row.cost(16));
        assertThrows(IllegalArgumentException.class,()->row.cost(17));
        assertThrows(IllegalArgumentException.class,()->new PhoneFinance.Row(PhoneFinance.Action.TRANSFER,"Recipient","Native payment",1,PhoneFinance.MAX_TRANSFER+1));
        assertThrows(IllegalArgumentException.class,()->new PhoneFinance.View(true,false,100,0,
                List.of(new PhoneFinance.Row(PhoneFinance.Action.DEPOSIT,"Deposit","Reserve gold",1,100)),null,"Invalid saved account"));
        assertFalse(PhoneFinance.validRequest(0));
        assertFalse(PhoneFinance.validRequest(Long.MAX_VALUE));
    }
}
