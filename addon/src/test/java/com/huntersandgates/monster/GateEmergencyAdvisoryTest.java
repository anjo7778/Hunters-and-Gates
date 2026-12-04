package com.huntersandgates.monster;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monster.MonsterDisasters.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

final class GateEmergencyAdvisoryTest {
    private static final UUID INCIDENT = new UUID(1,1), MEMBER = new UUID(2,1);
    private static final UUID FIRST = new UUID(3,1), SECOND = new UUID(3,2);
    private static final BlockAnchor ORIGIN = new BlockAnchor(8,64,8);

    @Test void hiddenOrClearedIncidentsCannotBecomeNewPublicWarnings() {
        var state = new MonsterSocietyState(0,0);
        var ledger = state.disasters();
        assertTrue(ledger.observeEscape(INCIDENT,MEMBER,Species.INSECTOID,5,"Test breach",ORIGIN,0));
        assertTrue(GateEmergencyAdvisory.activeReports(state).isEmpty());
        assertTrue(ledger.witness(INCIDENT,0));
        var reports = GateEmergencyAdvisory.activeReports(state);
        assertEquals(1,reports.size());
        assertEquals(INCIDENT,reports.getFirst().id());
        assertTrue(GateEmergencyAdvisory.nearest(reports,8,8,512).isPresent());
        assertTrue(GateEmergencyAdvisory.nearest(reports,521,8,512).isEmpty());
        assertTrue(ledger.confirmDeath(INCIDENT,MEMBER,1));
        ledger.refresh(state,1);
        assertTrue(GateEmergencyAdvisory.activeReports(state).isEmpty());
    }

    private static GateEmergencyAdvisory.Report report(int episode, Phase phase) {
        return new GateEmergencyAdvisory.Report(INCIDENT,episode,phase,1,"Test breach",List.of(ORIGIN));
    }

    @Test void alertsReachLateArrivalsWithoutSpammingExistingRecipients() {
        var history = new GateEmergencyAdvisory.History();
        var first = report(0,Phase.BREACH);
        var reports = List.of(first);
        assertTrue(history.next(FIRST,900,8,reports).isEmpty());
        assertEquals(first,history.next(FIRST,8,8,reports).orElseThrow());
        history.delivered(FIRST,first);
        assertTrue(history.next(FIRST,8,8,reports).isEmpty());
        assertEquals(first,history.next(SECOND,8,8,reports).orElseThrow());
        history.delivered(SECOND,first);
        assertTrue(history.next(FIRST,8,8,reports).isEmpty());
        var escalation = report(0,Phase.EVACUATION);
        assertEquals(escalation,history.next(FIRST,8,8,List.of(escalation)).orElseThrow());
        history.delivered(FIRST,escalation);
        assertTrue(history.next(FIRST,8,8,List.of(escalation)).isEmpty());
        var renewed = report(1,Phase.EVACUATION);
        assertEquals(renewed,history.next(FIRST,8,8,List.of(renewed)).orElseThrow());
        history.delivered(FIRST,renewed);
        history.prune(Set.of(FIRST),List.of(renewed));
        assertTrue(history.next(FIRST,8,8,List.of(renewed)).isEmpty());
        assertEquals(renewed,history.next(SECOND,8,8,List.of(renewed)).orElseThrow());
        history.prune(Set.of(FIRST),List.of());
        assertTrue(history.next(FIRST,8,8,List.of()).isEmpty());
    }

    @Test void severityChangeWithoutPhaseChangeStillUpdatesPublicInformation() {
        var history = new GateEmergencyAdvisory.History();
        var first = report(0,Phase.INFESTATION);
        history.delivered(FIRST,first);
        var higher = new GateEmergencyAdvisory.Report(INCIDENT,0,Phase.INFESTATION,3,"Test breach",List.of(ORIGIN));
        assertEquals(higher,history.next(FIRST,8,8,List.of(higher)).orElseThrow());
        history.delivered(FIRST,higher);
        assertTrue(history.next(FIRST,8,8,List.of(higher)).isEmpty());
    }

    @Test void observedSecondaryAreasCanTriggerSameIncidentAlertButNotDuplicateIt() {
        var history = new GateEmergencyAdvisory.History();
        var report = new GateEmergencyAdvisory.Report(INCIDENT,0,Phase.INFESTATION,2,"Test breach",
                List.of(ORIGIN,new BlockAnchor(2000,64,2000)));
        assertEquals(report,history.next(FIRST,2000,2000,List.of(report)).orElseThrow());
        history.delivered(FIRST,report);
        assertTrue(history.next(FIRST,8,8,List.of(report)).isEmpty());
    }
}
