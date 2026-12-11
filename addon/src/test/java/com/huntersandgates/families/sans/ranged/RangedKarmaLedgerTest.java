package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class RangedKarmaLedgerTest {
    private static UUID id(){return UUID.randomUUID();}
    @Test void onlyFiniteActualPositiveDamageCanAddArithmeticMarks(){
        var k=new RangedKarmaLedger();var body=new Object();var source=id();
        for(double damage:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY})assertEquals(0,k.record(body,source,id(),damage,10));
        assertEquals(0,k.targets());assertEquals(1.2,k.record(body,source,id(),12,10),1e-9);
    }
    @Test void exactConfirmedEventCannotBeDeliveredTwice(){
        var k=new RangedKarmaLedger();var b=new Object();var s=id();var e=id();
        assertEquals(1,k.record(b,s,e,10,0));assertEquals(0,k.record(b,id(),e,10,0));assertEquals(1,k.amount(b,0));
    }
    @Test void overlappingSourcesShareOneTargetWindow(){
        var k=new RangedKarmaLedger();var b=new Object();
        for(int i=0;i<100;i++)k.record(b,id(),id(),1000,1);
        assertEquals(4,k.amount(b,1));
    }
    @Test void oneInvocationCannotGainAgainFromAnotherControllerOrContact(){
        var k=new RangedKarmaLedger();var b=new Object();var invocation=id();
        for(int i=0;i<100;i++)k.record(b,invocation,id(),1000,1);
        assertEquals(2,k.amount(b,1));
    }
    @Test void nativeTimeDecaysAndOpensANewLimitedWindow(){
        var k=new RangedKarmaLedger();var b=new Object();var invocation=id();
        assertEquals(2,k.record(b,invocation,id(),1000,0));assertEquals(1,k.amount(b,20),1e-9);
        assertEquals(2,k.record(b,invocation,id(),1000,20));assertEquals(0,k.amount(b,100),1e-9);
    }
    @Test void longCombatCannotExceedTargetCeiling(){
        var k=new RangedKarmaLedger();var b=new Object();
        for(int t=0;t<2000;t+=20){k.record(b,id(),id(),1000,t);k.record(b,id(),id(),1000,t);assertTrue(k.amount(b,t)<=32);}
        assertEquals(32,k.amount(b,1980));
    }
    @Test void replacementBodyCannotInheritAnotherOriginalBodyMarks(){
        var k=new RangedKarmaLedger();var original=new String("same-target-id");var replacement=new String("same-target-id");
        k.record(original,id(),id(),10,0);assertEquals(1,k.amount(original,0));assertEquals(0,k.amount(replacement,0));
    }
    @Test void fullTableFailsClosedAndExpiredBodiesCanBeReclaimed(){
        var k=new RangedKarmaLedger();
        for(int i=0;i<128;i++)assertEquals(1,k.record(new Object(),id(),id(),10,0));
        var fresh=new Object();assertEquals(0,k.record(fresh,id(),id(),10,0));assertEquals(128,k.targets());
        assertEquals(1,k.record(fresh,id(),id(),10,100));assertEquals(1,k.targets());
    }
    @Test void signedNativeTickWrapDoesNotRefillOrEraseMarks(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,Integer.MAX_VALUE);
        assertEquals(.95,k.amount(b,Integer.MIN_VALUE),1e-9);assertThrows(IllegalArgumentException.class,()->k.amount(b,Integer.MAX_VALUE));
    }
    @Test void closingCustodyClearsAllCombatMarks(){
        var k=new RangedKarmaLedger();var b=new Object();k.record(b,id(),id(),10,0);k.clear();assertEquals(0,k.amount(b,0));assertEquals(0,k.targets());
    }
}
