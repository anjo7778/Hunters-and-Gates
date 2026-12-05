package com.huntersandgates.power;

import org.junit.jupiter.api.Test;
import static com.huntersandgates.power.NativeManaArithmetic.*;
import static org.junit.jupiter.api.Assertions.*;

class NativeManaArithmeticTest {
    @Test void ordinaryNativeBandPricesKeepTheirActualIntValues() {
        for (int price : new int[]{20,39,80,200,220,440,600,990,1500,1980,Integer.MAX_VALUE}) {
            var result=quote(price,price);
            assertTrue(result.supported());assertEquals(price,result.amount());
        }
    }
    @Test void zeroQuoteRemainsAnOriginalNoEffectValueWithoutBecomingAPositivePayment() {
        assertTrue(quote(0,0).supported());
        assertFalse(debit(100,0).supported());
    }
    @Test void legitimateFiniteEarnedStatMagnitudeCannotBeNarrowedIntoAnUnderpricedInt() {
        double capacity=1000+100.0*Integer.MAX_VALUE;
        double low=Math.ceil(capacity*.02);
        assertEquals(4_294_967_314.0,low);
        assertEquals(Integer.MAX_VALUE,(int)low);
        assertEquals(Limit.QUOTE_RANGE,quote(low,(int)low).limit());
    }
    @Test void justBeyondTheIntQuoteCeilingRefusesInsteadOfUsingTheSaturatedResult() {
        double actualRounded=Math.ceil(Math.nextUp((double)Integer.MAX_VALUE));
        assertEquals(Limit.QUOTE_RANGE,quote(actualRounded,Integer.MAX_VALUE).limit());
    }
    @Test void aDifferentReturnedPriceCannotMasqueradeAsTheObservedNativeQuote() {
        assertEquals(Limit.QUOTE_CHANGED,quote(440,220).limit());
        assertEquals(Limit.QUOTE_CHANGED,quote(440,441).limit());
    }
    @Test void invalidOrUnroundedQuoteObservationsRemainUnsupported() {
        for(double value:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,-1,.25})
            assertEquals(Limit.INVALID_INPUT,quote(value,(int)value).limit());
    }
    @Test void exactOrdinaryFractionalBalanceRetainsTheNativeSubtractionBits() {
        var result=debit(100.25,20);
        assertTrue(result.supported());assertBits(80.25,result.after());
    }
    @Test void fullIntegerQuoteAtAnOrdinaryLargeBalanceIsStillPreciselyPayable() {
        double before=214_748_365_700.25;
        var result=debit(before,Integer.MAX_VALUE);
        assertTrue(result.supported());assertBits(before-Integer.MAX_VALUE,result.after());
    }
    @Test void oneUlpBelowAndAboveAffordabilityRemainDistinctNativeBalances() {
        double below=Math.nextDown(20.0),above=Math.nextUp(20.0);
        assertEquals(Limit.INSUFFICIENT,debit(below,20).limit());
        assertBits(below,debit(below,20).after());
        assertTrue(debit(above,20).supported());assertBits(above-20,debit(above,20).after());
    }
    @Test void aRoundedAwayPositiveCostCannotProduceAPaidReceipt() {
        double before=0x1p60;
        assertBits(before,before-20);
        var result=debit(before,20);
        assertEquals(Limit.UNREPRESENTABLE_DEBIT,result.limit());assertBits(before,result.after());
        assertFalse(paid(result,before));
    }
    @Test void aNativeOneUnitOverchargeIsRefusedAsWellAsAFreeSubtraction() {
        double before=0x1p60,after=before-Integer.MAX_VALUE;
        assertEquals(2_147_483_648.0,before-after);
        assertEquals(Limit.UNREPRESENTABLE_DEBIT,debit(before,Integer.MAX_VALUE).limit());
        assertBits(before,debit(before,Integer.MAX_VALUE).after());
    }
    @Test void aLargeBalanceWithAnExactlyRepresentableDebitIsNotBlanketRejected() {
        var result=debit(0x1p60,256);
        assertTrue(result.supported());assertBits(0x1p60-256,result.after());
        assertEquals(Limit.UNREPRESENTABLE_DEBIT,debit(0x1p60,255).limit());
    }
    @Test void percentageReserveAdmissionAlsoRequiresTheActualIntegerDebit() {
        assertFalse(com.huntersandgates.platform.extensions.NativePercentRules.affordable(0x1p60,0x1p60,255,0));
        assertTrue(com.huntersandgates.platform.extensions.NativePercentRules.affordable(0x1p60,0x1p60,256,0));
        assertTrue(com.huntersandgates.platform.extensions.NativePercentRules.affordable(25.25,100,5,20));
        assertFalse(com.huntersandgates.platform.extensions.NativePercentRules.affordable(24.75,100,5,20));
    }
    @Test void maximumFiniteBalanceIsPreservedWhenNoPaidResidualExists() {
        var result=debit(Double.MAX_VALUE,Integer.MAX_VALUE);
        assertEquals(Limit.UNREPRESENTABLE_DEBIT,result.limit());assertBits(Double.MAX_VALUE,result.after());
    }
    @Test void invalidRawBalancesArePreservedIncludingTheirNaNPayload() {
        double nan=Double.longBitsToDouble(0x7ff8000000000012L);
        for(double value:new double[]{nan,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,-1}){
            var result=debit(value,20);assertEquals(Limit.INVALID_INPUT,result.limit());assertBits(value,result.after());
        }
    }
    @Test void actualPaidEvidenceRequiresExactFinalNativeBits() {
        var result=debit(100.25,20);
        assertTrue(paid(result,80.25));assertFalse(paid(result,Math.nextDown(80.25)));
        assertFalse(paid(result,Math.nextUp(80.25)));assertFalse(paid(result,100.25));
        assertTrue(paid(debit(20,20),0.0));assertFalse(paid(debit(20,20),-0.0));
    }
    private static void assertBits(double expected,double actual){assertEquals(Double.doubleToRawLongBits(expected),Double.doubleToRawLongBits(actual));}
}
