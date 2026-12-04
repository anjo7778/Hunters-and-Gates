package com.huntersandgates.transport.service;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class NativeMountRevocationTest {
    @Test void rejectionDeniesOnlyTheExactBodyAndExpires(){
        var state=new NativeMountRevocation();state.reject(17,100);
        assertTrue(state.blocks(17,100));assertTrue(state.blocks(17,100+NativeMountRevocation.DURATION_NANOS-1));
        assertFalse(state.blocks(18,100));assertFalse(state.blocks(0,100));
        assertFalse(state.blocks(17,100+NativeMountRevocation.DURATION_NANOS));
    }
    @Test void disconnectAndWorldReplacementRetireTheOldDenial(){
        var state=new NativeMountRevocation();state.reject(-7,10);state.reset();assertFalse(state.blocks(-7,11));
    }
    @Test void invalidZeroCannotEraseAnActualRejection(){
        var state=new NativeMountRevocation();state.reject(-7,10);state.reject(0,11);assertTrue(state.blocks(-7,12));
    }
    @Test void monotonicCounterWrapKeepsItsFiniteDuration(){
        var state=new NativeMountRevocation();long start=Long.MAX_VALUE-100;state.reject(17,start);
        assertTrue(state.blocks(17,start+200));assertFalse(state.blocks(17,start+NativeMountRevocation.DURATION_NANOS));
    }
}
