package com.huntersandgates.monster;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monster.MonsterCivilRelay.*;

/** Models the actual city API: void callbacks can be no-ops, and resolved IDs never reopen. */
final class MonsterCivilRelayTest {
    private static final UUID AREA = new UUID(10,20);
    private static final MonsterDisasters.BlockAnchor ANCHOR = new MonsterDisasters.BlockAnchor(8,64,8);
    private static final class CityLedger implements City {
        final Map<UUID,Status> records = new HashMap<>();
        boolean planReady, acknowledgeResolution = true;
        int observations, resolutions;
        public Status status(UUID id) { return records.getOrDefault(id,Status.MISSING); }
        public void observe(UUID id, MonsterDisasters.BlockAnchor anchor) {
            observations++;
            if (planReady) records.putIfAbsent(id,Status.ACTIVE);
        }
        public void resolve(UUID id) {
            resolutions++;
            if (acknowledgeResolution && records.containsKey(id)) records.put(id,Status.RESOLVED);
        }
    }
    @Test void missingCityPlanDoesNotAcknowledgeOrSuppressLaterDelivery() throws Exception {
        var progress=new Progress(); var city=new CityLedger();
        assertFalse(sync(progress,AREA,0,ANCHOR,true,null));
        assertFalse(sync(progress,AREA,0,ANCHOR,true,city));
        assertEquals(Status.MISSING,city.status(AREA));
        city.planReady=true;
        assertTrue(sync(progress,AREA,0,ANCHOR,true,city));
        assertEquals(Status.ACTIVE,city.status(AREA));
        assertEquals(2,city.observations);
        assertTrue(sync(progress,AREA,0,ANCHOR,true,city));
        assertEquals(2,city.observations,"Acknowledged active incidents are not reported twice");
        city.acknowledgeResolution=false;
        assertFalse(sync(progress,AREA,0,ANCHOR,false,city));
        city.acknowledgeResolution=true;
        assertTrue(sync(progress,AREA,0,ANCHOR,false,city));
        assertEquals(2,city.resolutions,"Unacknowledged recovery must retry");
    }
    @Test void skippedEpisodesCloseBeforeReopeningAndRestartKeepsTheSameCurrentIdentity() throws Exception {
        var progress=new Progress(); var city=new CityLedger(); city.planReady=true;
        city.records.put(AREA,Status.ACTIVE); city.records.put(episodeId(AREA,1),Status.ACTIVE);
        city.acknowledgeResolution=false;
        assertFalse(sync(progress,AREA,2,ANCHOR,true,city));
        assertEquals(0,city.observations,"A still-active older evacuation blocks a duplicate episode");
        city.acknowledgeResolution=true;
        assertFalse(sync(progress,AREA,2,ANCHOR,true,city));
        assertEquals(Status.RESOLVED,city.status(AREA));
        assertEquals(0,city.observations);
        assertTrue(sync(progress,AREA,2,ANCHOR,true,city));
        assertEquals(Status.RESOLVED,city.status(episodeId(AREA,1)));
        assertEquals(Status.ACTIVE,city.status(episodeId(AREA,2)));
        assertEquals(1,city.observations);
        var restart=new Progress();
        assertFalse(sync(restart,AREA,2,ANCHOR,true,city));
        assertTrue(sync(restart,AREA,2,ANCHOR,true,city));
        assertEquals(1,city.observations,"Restart must reuse the saved episode rather than issue another evacuation");
    }
    @Test void lateIndependentNativeRecreationIsClosedWithoutRotatingTheActiveEpisode() throws Exception {
        var progress=new Progress(); var city=new CityLedger(); city.planReady=true;
        assertFalse(sync(progress,AREA,2,ANCHOR,true,city));
        assertTrue(sync(progress,AREA,2,ANCHOR,true,city));
        city.records.put(AREA,Status.ACTIVE); // A different native observer recreates an evicted old ID.
        assertTrue(sync(progress,AREA,2,ANCHOR,true,city));
        assertEquals(Status.RESOLVED,city.status(AREA));
        assertEquals(Status.ACTIVE,city.status(episodeId(AREA,2)));
        assertEquals(1,city.observations);
        assertEquals(AREA,episodeId(AREA,0),"Original native city identity remains compatible");
    }
}
