package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedManaForecast;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedManaForecastTest {
    @Test void futureRecoveryDoesNotBecomeAStoredResourceAndEndedSourcesHaveNoUnlimitedRenewals(){
        var finite=new RangedManaForecast.Demand(RangedManaForecast.Channel.GATE,100,10,20,2);
        var window=RangedManaForecast.estimate(List.of(finite));
        assertEquals(0,window.dueNow());assertEquals(100,window.dueSecond());assertEquals(200,window.dueFiveSeconds());
    }
    @Test void everySubsystemSharesTheSameDemandAndAlreadyDuePaymentsStayIncluded(){
        var window=RangedManaForecast.estimate(List.of(
                new RangedManaForecast.Demand(RangedManaForecast.Channel.BLASTER,10,0,5,100),
                new RangedManaForecast.Demand(RangedManaForecast.Channel.MANIFESTATION,20,20,20,100),
                new RangedManaForecast.Demand(RangedManaForecast.Channel.DOMAIN,30,20,20,100)));
        assertEquals(10,window.dueNow());assertEquals(100,window.dueSecond());
        assertEquals(460,window.dueFiveSeconds());assertEquals(90,window.continuingPerSecond());
    }
    @Test void extremeNativeIntegerPricesCannotWrapTheCommittedDemand(){
        var huge=new RangedManaForecast.Demand(RangedManaForecast.Channel.GATE,Integer.MAX_VALUE,0,1,2400);
        var window=RangedManaForecast.estimate(List.of(huge,huge));
        assertEquals(2.0*Integer.MAX_VALUE,window.dueNow());
        assertEquals(202.0*Integer.MAX_VALUE,window.dueFiveSeconds());
        assertTrue(window.continuingPerSecond()>Integer.MAX_VALUE);
    }
    @Test void malformedOrUnboundedForecastsCannotQuietlyBecomeZeroCost(){
        assertThrows(IllegalArgumentException.class,()->new RangedManaForecast.Demand(RangedManaForecast.Channel.GATE,0,0,20,1));
        assertThrows(IllegalArgumentException.class,()->new RangedManaForecast.Demand(RangedManaForecast.Channel.GATE,1,0,0,1));
        assertThrows(IllegalArgumentException.class,()->RangedManaForecast.estimate(java.util.Collections.nCopies(513,
                new RangedManaForecast.Demand(RangedManaForecast.Channel.GATE,1,0,1,1))));
    }
}
