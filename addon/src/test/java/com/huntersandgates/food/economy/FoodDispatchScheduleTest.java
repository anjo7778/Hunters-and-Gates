package com.huntersandgates.food.economy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class FoodDispatchScheduleTest {
    @Test void fundedCityAndInternalOrdersAlternateWithoutInterruptingOtherDrivers(){
        var schedule=new FoodDispatchSchedule();var a=UUID.randomUUID();var b=UUID.randomUUID();
        assertFalse(schedule.yieldInternal(a,false));
        assertTrue(schedule.yieldInternal(a,true));
        schedule.cityDispatched(a);
        assertFalse(schedule.yieldInternal(a,true));
        assertTrue(schedule.yieldInternal(b,true));
        schedule.internalDispatched(a);
        assertTrue(schedule.yieldInternal(a,true));
        assertFalse(schedule.yieldInternal(a,false));
        assertFalse(schedule.yieldInternal(null,true));
    }
}
