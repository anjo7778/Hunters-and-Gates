package com.huntersandgates.destruction;

import com.huntersandgates.monster.MonsterDisasters.BlockAnchor;
import com.huntersandgates.monster.MonsterSocietyState;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.destruction.DestructionGateRules.Clearance.*;

final class DestructionGateRulesTest {
    private static final UUID INCIDENT = new UUID(1,1), CREATURE = new UUID(2,1);
    private static MonsterSocietyState outbreak() {
        var state = new MonsterSocietyState(0,0);
        assertTrue(state.disasters().observeEscape(INCIDENT,CREATURE,MonsterSocietyState.Species.ORC,5,
                "Actual breach",new BlockAnchor(8,64,8),0));
        return state;
    }
    @Test void missingStateAndUnrecognizedIncidentNeverAuthorizeReconstruction() {
        assertEquals(UNKNOWN,DestructionGateRules.clearance(null,INCIDENT));
        assertEquals(UNKNOWN,DestructionGateRules.clearance(new MonsterSocietyState(0,0),INCIDENT));
        assertEquals(UNKNOWN,DestructionGateRules.clearance(outbreak(),null));
    }
    @Test void unloadAndReloadDoNotClearAnObservedMonster() {
        var state = MonsterSocietyState.decode(outbreak().encode());
        assertEquals(ACTIVE,DestructionGateRules.clearance(state,INCIDENT));
        state.advance(100,32);
        assertEquals(ACTIVE,DestructionGateRules.clearance(state,INCIDENT));
    }
    @Test void actualDeathsStillRequireNativeResponseAcknowledgement() {
        var state = outbreak();
        assertTrue(state.disasters().confirmDeath(INCIDENT,CREATURE,1));
        state.disasters().refresh(state,1);
        assertTrue(state.disasters().canResolve(state,INCIDENT));
        assertEquals(ACTIVE,DestructionGateRules.clearance(state,INCIDENT));
        state.disasters().response(INCIDENT,List.of(),true,1);
        assertEquals(CLEARED,DestructionGateRules.clearance(state,INCIDENT));
        assertEquals(CLEARED,DestructionGateRules.clearance(MonsterSocietyState.decode(state.encode()),INCIDENT));
    }
    @Test void newEscapeStopsRepairsEvenWhenPreviousAcknowledgementWasClear() {
        var state = outbreak();
        state.disasters().confirmDeath(INCIDENT,CREATURE,1); state.disasters().refresh(state,1);
        state.disasters().response(INCIDENT,List.of(),true,1);
        assertEquals(CLEARED,DestructionGateRules.clearance(state,INCIDENT));
        assertTrue(state.disasters().observeEscape(INCIDENT,new UUID(2,2),MonsterSocietyState.Species.ORC,5,
                "Actual breach",new BlockAnchor(8,64,8),2));
        assertEquals(ACTIVE,DestructionGateRules.clearance(state,INCIDENT));
        assertEquals(ACTIVE,DestructionGateRules.clearance(MonsterSocietyState.decode(state.encode()),INCIDENT));
    }
}
