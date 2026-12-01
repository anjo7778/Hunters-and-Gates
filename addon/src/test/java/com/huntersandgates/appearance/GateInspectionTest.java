package com.huntersandgates.appearance;

import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GateInspectionTest {
    @Test void authoritativeCountdownRoundsUpWithoutDerivingDanger(){
        var appearance=GateAppearance.of("OMEGA","RED","STABLE");
        var snapshot=GateInspection.reported(appearance,1201);
        assertEquals("01:01",snapshot.countdownText());
        assertEquals("Omega (\u03A9)",snapshot.rankText());
        assertEquals(GateAppearance.State.STABLE,snapshot.appearance().state());
        assertEquals("00:00",GateInspection.reported(appearance,0).countdownText());
        assertEquals(GateAppearance.State.STABLE,GateInspection.reported(appearance,0).appearance().state());
        assertEquals("00:01",GateInspection.reported(appearance,1).countdownText());
        assertEquals("01:00:00",GateInspection.reported(appearance,72000).countdownText());
        assertEquals("1d 00:00:00",GateInspection.reported(appearance,1728000).countdownText());
        assertEquals("9999d+",GateInspection.reported(appearance,Long.MAX_VALUE).countdownText());
        assertThrows(IllegalArgumentException.class,()->GateInspection.reported(appearance,-1));
    }

    @Test void hiddenAndContradictoryValuesAreNeverMadeUp(){
        assertEquals("Not reported",GateInspection.unreported(GateAppearance.of("S","RED","UNSTABLE")).countdownText());
        for(String state:new String[]{"BREAK","CLOSED"}){
            var report=GateInspection.reported(GateAppearance.of("OMEGA","RED",state),500);
            assertEquals(OptionalLong.empty(),report.reportedBreakTicks());
            assertEquals("Not applicable",report.countdownText());
        }
        var unknown=GateInspection.reported(GateAppearance.of("GOD","invalid","invalid"),500);
        assertEquals("Unknown",unknown.rankText());
        assertEquals("Not reported",unknown.countdownText());
        assertEquals(OptionalLong.empty(),unknown.reportedBreakTicks());
        assertEquals("STATE UNKNOWN",unknown.worldLines().getLast().text());
    }

    @Test void accessibleTextDoesNotRelyOnColor(){
        var report=GateInspection.reported(GateAppearance.of("OMEGA","RED","UNSTABLE"),2380);
        assertEquals("Rank: Omega (\u03A9) | Red Gate",report.worldLines().getFirst().text());
        assertEquals("UNSTABLE",report.worldLines().getLast().text());
        assertEquals("Break timer: 01:59",report.inspectionLines().getLast().text());
        assertThrows(UnsupportedOperationException.class,()->report.worldLines().clear());
    }
}
