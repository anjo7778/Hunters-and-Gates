package com.huntersandgates.immersion;

import com.huntersandgates.society.life.LifeState.Career;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class WardrobeLookTest {
    @Test void publicJobsSelectDistinctLooksAndGuildAccentIsDecorative(){
        for(var career:Career.values())
            assertEquals(career.immersionProfession(),WardrobeLook.profession(career,false,false)!=WardrobeLook.Role.NONE);
        assertEquals(WardrobeLook.Role.NONE,WardrobeLook.profession(Career.ASSOCIATION,false,false));
        assertEquals(WardrobeLook.Role.ASSOCIATION,WardrobeLook.profession(Career.ASSOCIATION,true,false));
        assertEquals(WardrobeLook.Role.MEDICAL,WardrobeLook.profession(Career.ALCHEMIST,true,true));
        assertEquals(WardrobeLook.Role.POLICE,WardrobeLook.profession(Career.POLICE_OFFICER,true,true));
        assertEquals(WardrobeLook.Role.NONE,WardrobeLook.profession(Career.HUNTER,true,true));
        assertEquals(WardrobeLook.NONE,WardrobeLook.of(WardrobeLook.Role.NONE,-1));
        assertEquals(WardrobeLook.Role.GUILD,WardrobeLook.of(WardrobeLook.Role.NONE,0x123456).role());
        var police=WardrobeLook.of(WardrobeLook.Role.POLICE,0xABCDEF);
        assertEquals(WardrobeLook.Role.POLICE,police.role());
        assertEquals(0xABCDEF,police.guildColor());
        assertEquals(DutyKit.RADIO,police.kit());
        assertEquals(DutyKit.NONE,WardrobeLook.of(WardrobeLook.Role.NONE,0x123456).kit());
        assertEquals(DutyKit.GATE_SCANNER,WardrobeLook.of(WardrobeLook.Role.ASSOCIATION,-1,DutyKit.GATE_SCANNER).kit());
        assertEquals(DutyKit.EVALUATION_TABLET,WardrobeLook.of(WardrobeLook.Role.ASSOCIATION,-1,DutyKit.EVALUATION_TABLET).kit());
    }
    @Test void invalidNetworkColorsAndImpossibleRolesFailClosed(){
        assertThrows(IllegalArgumentException.class,()->new WardrobeLook(WardrobeLook.Role.POLICE,-2));
        assertThrows(IllegalArgumentException.class,()->new WardrobeLook(WardrobeLook.Role.POLICE,0x1000000));
        assertThrows(IllegalArgumentException.class,()->new WardrobeLook(WardrobeLook.Role.NONE,0));
        assertThrows(IllegalArgumentException.class,()->new WardrobeLook(WardrobeLook.Role.GUILD,-1));
        assertThrows(IllegalArgumentException.class,()->new WardrobeLook(WardrobeLook.Role.POLICE,-1,DutyKit.GATE_SCANNER));
        assertThrows(IllegalArgumentException.class,()->new WardrobeLook(WardrobeLook.Role.ASSOCIATION,-1,DutyKit.MINING_TOOL));
        assertThrows(IllegalArgumentException.class,()->WardrobeLook.of(WardrobeLook.Role.NONE,-1,DutyKit.RADIO));
    }
}
