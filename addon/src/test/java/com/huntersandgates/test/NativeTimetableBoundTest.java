package com.huntersandgates.test;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeTimetableBoundTest {
    private static NativeTimetableBound.Schedule siding(long id,boolean active,boolean serves){
        return new NativeTimetableBound.Schedule(id,84_436,300_000,List.of(0L,100_000L,200_000L),active,serves);
    }
    @Test void includesWrapGapResidualCircuitAndOneCompleteFairSidingRotation(){
        var second=new NativeTimetableBound.Schedule(2,149_218,300_000,List.of(50_000L,200_000L),false,true);
        assertEquals(150_000,NativeTimetableBound.maximumGap(second));
        var idle=NativeTimetableBound.calculate(80_000,List.of(siding(1,false,true),second));
        assertEquals(503_754,idle.rotationMillis());assertEquals(0,idle.residualMillis());assertEquals(503_800,idle.budgetMillis());
        var active=NativeTimetableBound.calculate(80_000,List.of(siding(1,true,false),second));
        assertEquals(94_486,active.residualMillis());assertEquals(598_250,active.budgetMillis());
        assertEquals(678_250,active.deadlineMillis());assertEquals(11_965,active.budgetTicks());
    }
    @Test void rejectsMissingUnorderedNoncyclicAndOversizedComponentInputs(){
        assertThrows(IllegalArgumentException.class,()->NativeTimetableBound.calculate(0,List.of()));
        for(var slots:List.of(List.of(10L,10L),List.of(20L,10L),List.of(0L,300_000L)))
            assertThrows(IllegalArgumentException.class,()->NativeTimetableBound.calculate(0,List.of(new NativeTimetableBound.Schedule(1,1,300_000,slots,false,true))));
        assertThrows(IllegalArgumentException.class,()->NativeTimetableBound.calculate(0,List.of(siding(1,false,true),siding(1,false,true))));
        assertThrows(IllegalArgumentException.class,()->NativeTimetableBound.calculate(0,List.of(siding(1,true,true),siding(2,true,true))));
        assertThrows(IllegalArgumentException.class,()->NativeTimetableBound.calculate(0,List.of(siding(1,false,false))));
        assertThrows(IllegalArgumentException.class,()->NativeTimetableBound.calculate(0,java.util.stream.LongStream.range(0,65).mapToObj(i->siding(i,false,true)).toList()));
    }
    @Test void measuredNativeAirComponentUsesItsOriginalSlotsAndUnextendedFrozenDeadline(){
        var first=new NativeTimetableBound.Schedule(-5254749431544630038L,297_662,1_200_000,List.of(0L,16_666L,300_000L,316_666L,600_000L,616_666L,900_000L,916_666L),true,true);
        var second=new NativeTimetableBound.Schedule(6887716471063611618L,574_764,1_200_000,List.of(0L,16_666L,583_333L,600_000L,1_166_666L,1_183_333L),false,true);
        var actual=NativeTimetableBound.calculate(1_000_000,List.of(first,second));
        assertEquals(1_742_527,actual.rotationMillis());assertEquals(307_712,actual.residualMillis());
        assertEquals(2_050_250,actual.budgetMillis());assertEquals(3_050_250,actual.deadlineMillis());
        assertTrue(actual.budgetMillis()<=2_700_000);
    }
    @Test void neverWrapsOverflowOrLetsAnUnboundedTimetableExtendTheRun(){
        assertThrows(ArithmeticException.class,()->NativeTimetableBound.calculate(Long.MAX_VALUE-1,List.of(siding(1,false,true))));
        assertThrows(ArithmeticException.class,()->NativeTimetableBound.calculate(0,List.of(new NativeTimetableBound.Schedule(1,Long.MAX_VALUE,300_000,List.of(0L),false,true))));
        assertThrows(IllegalArgumentException.class,()->NativeTimetableBound.calculate(0,List.of(new NativeTimetableBound.Schedule(1,2_700_000,300_000,List.of(0L),false,true))));
    }
}
