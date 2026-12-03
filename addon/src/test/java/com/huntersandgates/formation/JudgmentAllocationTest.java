package com.huntersandgates.formation;

import com.huntersandgates.progression.AutomationControls;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JudgmentAllocationTest {
    @Test void weakOpponentsDoNotProduceAMaximumArmyAndEveryPreferenceHasAnAllocationEffect(){
        var controls=AutomationControls.DEFAULT;
        assertEquals(1,JudgmentAllocation.plan(controls,0,0,false).size());
        var weak=JudgmentAllocation.plan(controls,1,20,false);assertEquals(3,weak.size());
        assertTrue(weak.containsAll(java.util.List.of(JudgmentAllocation.Role.GUARD,JudgmentAllocation.Role.BLASTER,JudgmentAllocation.Role.BONE)));
        assertTrue(JudgmentAllocation.plan(controls,6,200,false).size()>weak.size());
        assertEquals(2,JudgmentAllocation.plan(controls.limits(16,2,25),16,1000,false).size());
        var noOffense=controls.toggle("offense",false);assertEquals(java.util.List.of(JudgmentAllocation.Role.GUARD,JudgmentAllocation.Role.GUARD),JudgmentAllocation.plan(noOffense,1,20,false));
        assertTrue(JudgmentAllocation.plan(noOffense,1,20,true).contains(JudgmentAllocation.Role.BLASTER));
        assertFalse(JudgmentAllocation.plan(controls.toggle("bones",false),1,20,false).contains(JudgmentAllocation.Role.BONE));
        assertEquals(JudgmentAllocation.Role.BLASTER,JudgmentAllocation.plan(controls.priorities(AutomationControls.Priority.OFFENSE,controls.targets()).limits(16,1,25),1,20,false).getFirst());
        assertTrue(JudgmentAllocation.plan(noOffense.toggle("defense",false),1,20,false).isEmpty());
    }
}
