package com.huntersandgates.food.economy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RegionalDispatchWindowTest {
    private static final UUID A=new UUID(0,1),B=new UUID(0,2);
    @Test void oneExactDriverGetsOneBoundedOpportunityThenLocalWorkResumes(){
        var w=new RegionalDispatchWindow();
        assertFalse(w.holdsLocal(100,"warehouse",A));
        assertTrue(w.begin(100,"route1","warehouse",A));
        assertTrue(w.holdsLocal(100,"warehouse",A));
        assertFalse(w.holdsLocal(100,"warehouse",B));
        assertFalse(w.holdsLocal(100,"other",A));
        assertFalse(w.begin(101,"route2","warehouse",B));
        assertNotNull(w.current(1299));assertNull(w.current(1300));
        assertFalse(w.holdsLocal(1300,"warehouse",A));
        assertFalse(w.begin(1300,"route2","warehouse",B));
        assertFalse(w.begin(1699,"route2","warehouse",B));
        assertTrue(w.begin(1700,"route2","warehouse",B));
        w.finish(1800);
        assertFalse(w.holdsLocal(1800,"warehouse",B));
        assertFalse(w.begin(2199,"route1","warehouse",A));
        assertTrue(w.begin(2200,"route1","warehouse",A));
    }
    @Test void invalidClockAndIdentityNeverOpenAnUnboundedHold(){
        var w=new RegionalDispatchWindow();
        assertFalse(w.begin(-1,"route","warehouse",A));
        assertFalse(w.begin(0,"","warehouse",A));
        assertFalse(w.begin(0,"route","warehouse",null));
        assertFalse(w.begin(Long.MAX_VALUE,"route","warehouse",A));
        assertTrue(w.begin(Long.MAX_VALUE-1200,"route","warehouse",A));
        assertNull(w.current(Long.MAX_VALUE));
        w.expire(Long.MAX_VALUE);
        assertFalse(w.begin(Long.MAX_VALUE,"route","warehouse",A));
        var other=new RegionalDispatchWindow();
        assertTrue(other.begin(2200,"route","warehouse",A));
        other.expire(2199);
        assertFalse(other.holdsLocal(2200,"warehouse",A));
    }
}
