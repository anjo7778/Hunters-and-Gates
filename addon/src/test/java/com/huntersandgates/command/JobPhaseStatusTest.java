package com.huntersandgates.command;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class JobPhaseStatusTest {
    @Test void noPromptOutsideTheActiveNativeTrial() {
        assertEquals("",PowerCommands.jobPhase(false,false,false,false,50,50));
    }
    @Test void dungeonAndAdvancementUseDifferentObjectives() {
        assertTrue(PowerCommands.jobPhase(true,false,false,false,0,50).contains("Igris"));
        String phase=PowerCommands.jobPhase(false,true,false,false,12,73);
        assertTrue(phase.contains("12/73")&&phase.contains("marked knights")&&!phase.contains("Igris"));
    }
    @Test void claimAndPresentationCannotSuggestMoreKills() {
        assertTrue(PowerCommands.jobPhase(false,false,true,false,0,0).contains("selection"));
        assertTrue(PowerCommands.jobPhase(false,false,false,true,0,0).contains("presentation"));
    }
}
