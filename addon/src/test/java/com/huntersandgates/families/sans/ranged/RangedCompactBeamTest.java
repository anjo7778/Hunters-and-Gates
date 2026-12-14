package com.huntersandgates.families.sans.ranged;

import static com.huntersandgates.families.sans.ranged.RangedBlasterGeometryPlan.Kind.*;
import static com.huntersandgates.families.sans.ranged.RangedPreferences.Formation.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RangedCompactBeamTest {
    @Test void placementFailuresKeepBudgetDistinctFromObstructionAndPayment(){
        var budget=RangedNativeAdmission.geometryFeedback(RangedBlasterGeometryPlan.Denial.WORK_BUDGET);
        assertTrue(budget.contains("limit")&&budget.contains("closer"));
        assertTrue(RangedNativeAdmission.geometryFeedback(RangedBlasterGeometryPlan.Denial.OBSTRUCTED_TARGET).contains("blocked"));
        for(var reason:RangedBlasterGeometryPlan.Denial.values()){
            var text=RangedNativeAdmission.geometryFeedback(reason);
            assertFalse(text.isBlank()||text.contains("mana")||text.contains("cooldown"));
            assertEquals(reason==RangedBlasterGeometryPlan.Denial.WORK_BUDGET,budget.equals(text));
        }
    }

    @Test void standardWingUsesTheOriginalProjectionAtEveryHeading(){
        for(int angle=0;angle<360;angle++){
            double yaw=Math.toRadians(angle);
            var forward=new Vec3(-Math.sin(yaw),0,Math.cos(yaw));
            boolean same=Math.max(Math.abs(forward.x),Math.abs(forward.z))>=2.67/3.2;
            for(var formation:List.of(WING,AUTO)){
                assertTrue(RangedBlasterGeometryPlan.sameCompactBeam(formation,null,List.of(STANDARD),null,forward));
                assertEquals(same,RangedBlasterGeometryPlan.sameCompactBeam(formation,null,List.of(STANDARD,STANDARD),null,forward));
            }
        }
    }

    @Test void changedSpacingAndSpecialPlacementsMustStillBeChecked(){
        var forward=new Vec3(0,0,1);
        var single=List.of(STANDARD);
        assertTrue(RangedBlasterGeometryPlan.sameCompactBeam(AUTO,WALL,single,null,forward));
        assertFalse(RangedBlasterGeometryPlan.sameCompactBeam(AUTO,WALL,List.of(STANDARD,STANDARD),null,forward));
        assertFalse(RangedBlasterGeometryPlan.sameCompactBeam(AUTO,CROSSFIRE,single,null,forward));
        assertFalse(RangedBlasterGeometryPlan.sameCompactBeam(WING,null,List.of(TITAN),null,forward));
        assertFalse(RangedBlasterGeometryPlan.sameCompactBeam(WING,null,List.of(STANDARD,STANDARD,STANDARD),null,forward));
        assertFalse(RangedBlasterGeometryPlan.sameCompactBeam(WING,null,single,new RangedBlasterGeometryPlan.Placement(null,true),forward));
        assertFalse(RangedBlasterGeometryPlan.sameCompactBeam(WING,null,single,new RangedBlasterGeometryPlan.Placement(List.of(forward),false),forward));
    }
}
