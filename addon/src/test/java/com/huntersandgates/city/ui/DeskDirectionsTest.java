package com.huntersandgates.city.ui;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeskDirectionsTest {
    @Test void onlyTheCurrentInstallationCanOfferItsPublicRoute() {
        var visits = new ImportedDeskVisits<String,Object,Integer>(Set.of("a","b"));
        var first = new Object();
        var next = new Object();
        visits.activate("a",first);
        assertTrue(visits.directions("b", x -> fail("Closed office")).isEmpty());
        assertTrue(visits.directions("unknown", x -> fail("Unknown office")).isEmpty());
        assertTrue(visits.directions("a", x -> Optional.empty()).isEmpty());
        assertTrue(visits.observe("guest","a",10,41,x -> true));
        assertEquals(List.of(6,7),visits.directions("a", x -> Optional.of(List.of(6,7))).orElseThrow());
        assertTrue(visits.directions("a", x -> {
            visits.close("a",first);
            visits.activate("a",next);
            return Optional.of(List.of(6,7));
        }).isEmpty());
        assertNull(visits.current("guest",42,false));
        assertSame(next,visits.directions("a", Optional::of).orElseThrow());
    }

    @Test void directionsNeitherCreateNorConsumeTheCounterClick() {
        var visits = new ImportedDeskVisits<String,Object,Integer>(Set.of("a"));
        var desk=new Object();
        visits.activate("a",desk);
        assertSame(desk,visits.directions("a",Optional::of).orElseThrow());
        assertNull(visits.current("guest",100,true));
        assertTrue(visits.observe("guest","a",10,101,x -> true));
        assertSame(desk,visits.directions("a",Optional::of).orElseThrow());
        assertSame(desk,visits.take("guest","a",102,false).desk());
        assertNull(visits.current("guest",103,false));
    }
}
