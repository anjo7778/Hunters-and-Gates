package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Arithmetic custody only; these controls grant no native Verdict, payment,
 * resistance bypass, earned stage or successful damage. */
final class RangedKarmaConsumptionTest {
    private static UUID id(){return UUID.randomUUID();}
    @Test void exactOriginalQuoteIsSpentOnceBeforeAnyEffect(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),20,4);var q=k.quote(b,4);
        assertNotNull(q);assertEquals(2,q.amount());var spent=k.consume(q,b,4);assertNotNull(spent);assertEquals(2,spent.amount());assertEquals(2,spent.paidAmount());
        assertEquals(0,k.amount(b,4));assertEquals(0,k.paidAmount(b,4));assertNull(k.consume(q,b,4));assertNull(k.quote(b,4));
    }
    @Test void equalCopiedBodyCannotSpendOriginalEvidence(){
        var k=new RangedKarmaLedger();var a=new String("same-id");var b=new String("same-id");k.record(a,id(),id(),10,0);var q=k.quote(a,0);
        assertNull(k.consume(q,b,0));assertEquals(1,k.amount(a,0));assertNotNull(k.consume(q,a,0));
    }
    @Test void AnotherLedgerCannotAdoptOrConsumeTheQuote(){
        var k=new RangedKarmaLedger();var other=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,0);other.record(b,id(),id(),10,0);var q=k.quote(b,0);
        assertNull(other.consume(q,b,0));assertEquals(1,other.amount(b,0));assertNotNull(k.consume(q,b,0));
    }
    @Test void NativeDecayInvalidatesAnOldQuoteWithoutRefund(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,0);var q=k.quote(b,0);
        assertNull(k.consume(q,b,1));assertEquals(.95,k.amount(b,1),1e-9);assertNotNull(k.consume(k.quote(b,1),b,1));
    }
    @Test void NewConfirmedEvidenceInvalidatesAnEarlierSameTickQuote(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,0);var q=k.quote(b,0);k.record(b,id(),id(),10,0);
        assertNull(k.consume(q,b,0));assertEquals(2,k.amount(b,0));assertEquals(2,k.consume(k.quote(b,0),b,0).amount());
    }
    @Test void DuplicateConfirmedEventDoesNotForgeAChangedQuote(){
        var k=new RangedKarmaLedger();var b=new Object();var event=id();k.record(b,id(),event,10,0);var q=k.quote(b,0);
        assertEquals(0,k.record(b,id(),event,10,0));assertNotNull(k.consume(q,b,0));
    }
    @Test void ConsumingDoesNotReopenTargetOrSourceRateWindows(){
        var k=new RangedKarmaLedger();var b=new Object();var source=id();k.record(b,source,id(),100,0);k.record(b,id(),id(),100,0);assertEquals(4,k.consume(k.quote(b,0),b,0).amount());
        assertEquals(0,k.record(b,source,id(),100,0));assertEquals(0,k.record(b,id(),id(),100,0));
        assertEquals(2,k.record(b,source,id(),100,20));
    }
    @Test void ConsumingDoesNotForgetSeenOriginalEvents(){
        var k=new RangedKarmaLedger();var b=new Object();var event=id();k.record(b,id(),event,10,0);assertNotNull(k.consume(k.quote(b,0),b,0));
        assertEquals(0,k.record(b,id(),event,10,0));assertEquals(0,k.amount(b,0));
    }
    @Test void HostileEvidenceRetainsZeroPaidProvenanceAfterConsumption(){
        var k=new RangedKarmaLedger();var b=new Object();k.hostile(b,id(),id(),20,0);var spent=k.consume(k.quote(b,0),b,0);
        assertEquals(2,spent.amount());assertEquals(0,spent.paidAmount());
    }
    @Test void PaidAndHostileSharesDecayTogetherWithoutConvertingOrigin(){
        var k=new RangedKarmaLedger();var b=new Object();k.hostile(b,id(),id(),20,0);k.record(b,id(),id(),20,0);var spent=k.consume(k.quote(b,20),b,20);
        assertEquals(3,spent.amount());assertEquals(1.5,spent.paidAmount());
    }
    @Test void ClosingTheOriginalCustodyInvalidatesOutstandingQuotes(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,0);var q=k.quote(b,0);k.clear();assertNull(k.consume(q,b,0));
        k.record(b,id(),id(),10,0);assertNull(k.consume(q,b,0));assertEquals(1,k.amount(b,0));
    }
    @Test void TwoQuotesForOneOriginalMarkCannotDuplicateConsumption(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,0);var a=k.quote(b,0);var c=k.quote(b,0);
        assertNotNull(k.consume(a,b,0));assertNull(k.consume(c,b,0));assertEquals(0,k.amount(b,0));
    }
    @Test void FullTableCannotEvictSpentWindowsAndRefarmTheSameTarget(){
        var k=new RangedKarmaLedger();var b=new Object();var source=id();k.record(b,source,id(),100,0);k.record(b,id(),id(),100,0);
        for(int i=1;i<128;i++)k.record(new Object(),id(),id(),100,0);
        assertEquals(4,k.consume(k.quote(b,0),b,0).amount());
        assertEquals(0,k.record(new Object(),id(),id(),100,0));assertEquals(128,k.targets());
        assertEquals(0,k.record(b,source,id(),100,0));assertEquals(0,k.record(b,id(),id(),100,0));
        assertEquals(2,k.record(new Object(),id(),id(),100,20));assertEquals(128,k.targets());
    }
    @Test void FullTableCannotEvictTinyDecayedMarksToResetTheirSourceWindow(){
        var k=new RangedKarmaLedger();var b=new Object();var source=id();k.record(b,source,id(),.1,0);
        for(int i=1;i<128;i++)k.record(new Object(),id(),id(),100,0);
        assertEquals(0,k.amount(b,1));assertEquals(0,k.record(new Object(),id(),id(),100,1));
        assertEquals(1.99,k.record(b,source,id(),100,1),1e-9);
    }
    @Test void AFixedPaidPortionCannotBurnOrDuplicateLaterAdditionalMarks(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),100,0);k.hostile(b,id(),id(),100,0);var q=k.quote(b,0);
        var spent=k.consume(q,b,0,1);assertEquals(1,spent.amount());assertEquals(.5,spent.paidAmount());assertEquals(3,k.amount(b,0));assertEquals(1.5,k.paidAmount(b,0));
        assertNull(k.consume(q,b,0,1));assertEquals(3,k.consume(k.quote(b,0),b,0).amount());
    }
    @Test void AQuotedPortionCannotSpendMoreThanTheActualCurrentMark(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,0);var q=k.quote(b,0);
        assertEquals(1,k.consume(q,b,0,32).amount());assertEquals(0,k.amount(b,0));
    }
    @Test void MalformedPortionsCannotConsumeOrChangeTheOriginalQuote(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,0);var q=k.quote(b,0);
        for(double invalid:new double[]{0,-1,33,Double.NaN,Double.POSITIVE_INFINITY})assertNull(k.consume(q,b,0,invalid));
        assertEquals(1,k.amount(b,0));assertNotNull(k.consume(q,b,0));
    }
}
