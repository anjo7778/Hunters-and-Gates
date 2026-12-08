package com.huntersandgates.food.economy;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CitySupplyScheduleTest {
    @Test void fixedCadenceRotatesPastBlockedStoresWithoutCatchup(){
        var schedule=new CitySupplySchedule();var stores=List.of("z","a","b");
        assertEquals(Optional.of("a"),schedule.next(0,stores));
        for(int i=0;i<200;i++)assertTrue(schedule.next(i,stores).isEmpty());
        assertEquals(Optional.of("b"),schedule.next(200,stores));
        assertEquals(Optional.of("z"),schedule.next(400,stores));
        assertEquals(Optional.of("a"),schedule.next(10_000,stores));
        assertTrue(schedule.next(10_000,stores).isEmpty());
        assertTrue(schedule.next(9_999,stores).isEmpty());
        assertEquals(Optional.of("b"),schedule.next(10_200,stores));
        assertTrue(schedule.next(10_400,List.of()).isEmpty());
        assertEquals(Optional.of("c"),schedule.next(10_600,List.of("a","c")));
    }
    @Test void everyEnrolledStoreGetsOneVisitBeforeWrap(){
        var schedule=new CitySupplySchedule();
        var stores=java.util.stream.IntStream.range(0,8192).mapToObj(i->String.format("%04d",8191-i)).toList();
        for(int i=0;i<8192;i++)assertEquals(Optional.of(String.format("%04d",i)),schedule.next(i*200L,stores));
        assertEquals(Optional.of("0000"),schedule.next(8192*200L,stores));
    }
}
