package com.huntersandgates.families.teleportation;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ArrivalBookTest {
    private ArrivalBook.Pose at(double x) { return new ArrivalBook.Pose(x,64,0,90,0); }
    @Test void paidFramesAreConsumedBeforeCallbackReentryAndCannotReplay() {
        var book=new ArrivalBook(List.of(at(0),at(6),at(12)));
        assertEquals(1,book.next(at(0))); assertTrue(book.consume(1)); assertFalse(book.consume(1));
        assertEquals(2,book.next(at(6))); assertTrue(book.consume(2));
        assertEquals(0,book.next(at(12))); assertTrue(book.consume(0)); assertEquals(-1,book.next(at(0)));
    }
    @Test void invalidationNeverReopensAConsumedOrInvalidFrame() {
        var book=new ArrivalBook(List.of(at(0),at(6)));
        assertTrue(book.invalidate(1)); assertFalse(book.consume(1)); assertFalse(book.invalidate(1));
        assertEquals(-1,book.next(at(0))); assertEquals(-1,book.next(at(6)));
        assertTrue(book.available(0),"The separate explicit return choice can still select its original pose");
        assertThrows(UnsupportedOperationException.class,()->book.frames().add(at(7)));
        var three=new ArrivalBook(List.of(at(0),at(6),at(12))); three.invalidate(1);
        assertEquals(-1,three.next(at(0)),"An invalid selected frame cannot silently redirect to another unused pose");
    }
    @Test void malformedAndUnboundedPosesCannotCreateAnArrivalAllocation() {
        var normalized=new ArrivalBook.Pose(0,64,0,Float.MAX_VALUE,0);
        assertTrue(Float.isFinite(normalized.yaw())&&Math.abs(normalized.yaw())<=180,"Native facing guidance is normalized before compact network encoding");
        assertThrows(IllegalArgumentException.class,()->at(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->new ArrivalBook.Pose(0,0,0,Float.POSITIVE_INFINITY,0));
        assertThrows(IllegalArgumentException.class,()->new ArrivalBook.Pose(0,0,0,0,91));
        assertThrows(IllegalArgumentException.class,()->new ArrivalBook(List.of()));
        assertThrows(IllegalArgumentException.class,()->new ArrivalBook(List.of(at(0),at(25))));
        assertThrows(IllegalArgumentException.class,()->new ArrivalBook(List.of(at(0),at(0))));
        assertThrows(IllegalArgumentException.class,()->new ArrivalBook(List.of(at(0),at(1),at(2),at(3))));
    }
}
