package com.huntersandgates.families.portals;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PortalTopologyTest {
    @Test void everySupportedGraphIsPairedAndNeverSelfRoutes() {
        for(int pairs=1;pairs<=3;pairs++) {
            var graph=new PortalTopology(pairs);
            for(int rotation=0;rotation<6;rotation++) {
                for(int i=0;i<graph.nodes();i++) {
                    int next=graph.destination(i);
                    assertNotEquals(i,next); assertEquals(i,graph.destination(next));
                    assertEquals(1-i%2,next%2);
                }
                assertEquals(pairs==3,graph.relink());
            }
        }
        assertThrows(IllegalArgumentException.class,()->new PortalTopology(0));
        assertThrows(IllegalArgumentException.class,()->new PortalTopology(4));
    }
    @Test void breakingAnEndpointInvalidatesBothDependentDirectionsAndPreventsRelinking() {
        var graph=new PortalTopology(3); graph.relink(); int partner=graph.destination(0);
        assertTrue(graph.close(0)); assertEquals(-1,graph.destination(0)); assertEquals(-1,graph.destination(partner));
        assertFalse(graph.open(partner)); assertFalse(graph.relink()); assertFalse(graph.close(0));
        for(int i=0;i<graph.nodes();i++) if(graph.destination(i)>=0) assertEquals(i,graph.destination(graph.destination(i)));
    }
    @Test void reentryRequiresBothLeavingTheAperturesAndTwentyRealTicks() {
        var guard=new PortalTopology.TransitGuard(); assertTrue(guard.ready(100)); guard.committed(100);
        assertFalse(guard.ready(100)); assertFalse(guard.ready(10000));
        guard.observe(false); assertFalse(guard.ready(119)); assertFalse(guard.ready(99)); assertTrue(guard.ready(120));
        guard.committed(120); guard.observe(true); assertFalse(guard.ready(140));
        assertThrows(IllegalStateException.class,()->guard.committed(140));
    }
    @Test void callbackReentryAndNativeVetoCannotReuseAnUncommittedTraversal() {
        var guard=new PortalTopology.TransitGuard(); var attempts=new java.util.concurrent.atomic.AtomicInteger();
        assertFalse(guard.ready(-1));
        assertTrue(guard.traverse(100,()-> {
            attempts.incrementAndGet(); guard.observe(false);
            assertFalse(guard.traverse(100,()-> { attempts.incrementAndGet(); return true; }));
            return true;
        }));
        assertEquals(1,attempts.get()); assertFalse(guard.ready(119)); assertTrue(guard.ready(120));
        assertFalse(guard.traverse(120,()->false));
        assertFalse(guard.ready(1000)); guard.observe(false); assertTrue(guard.ready(1000));
    }
}
