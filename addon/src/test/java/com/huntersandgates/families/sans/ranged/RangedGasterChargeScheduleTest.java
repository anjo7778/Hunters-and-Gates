package com.huntersandgates.families.sans.ranged;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.families.sans.ranged.RangedBlasterGeometryPlan.Kind.*;
import static com.huntersandgates.families.sans.ranged.RangedManifestationRules.Intensity.*;
import static com.huntersandgates.families.sans.ranged.RangedPreferences.Firing.*;

/** Numerical schedule controls only, never a paid source or native hit. */
class RangedGasterChargeScheduleTest {
    @Test void manualDelayAndSequenceOffsetsRemainAfterActualChargeAcceleration(){
        var one=List.of(STANDARD);
        assertEquals(28,RangedGasterPlanning.chargeSchedule(DELAYED,one,null).getFirst().firstFireInTicks());
        assertEquals(24,RangedGasterPlanning.chargeSchedule(DELAYED,one,FULL).getFirst().firstFireInTicks());
        assertEquals(12,RangedGasterPlanning.chargeSchedule(CHARGED,one,FULL).getFirst().firstFireInTicks());
        var mixed=List.of(STANDARD,TITAN,STANDARD);
        assertEquals(List.of(4,15,10),RangedGasterPlanning.chargeSchedule(SEQUENTIAL,mixed,FULL).stream().map(RangedGasterPlanning.Charge::firstFireInTicks).toList());
        assertEquals(List.of(12,12,12),RangedGasterPlanning.chargeSchedule(VOLLEY,mixed,FULL).stream().map(RangedGasterPlanning.Charge::firstFireInTicks).toList());
        assertEquals(List.of(24,24,24),RangedGasterPlanning.chargeSchedule(VOLLEY,mixed,null).stream().map(RangedGasterPlanning.Charge::firstFireInTicks).toList());
    }
    @Test void aChargeBenefitNeverAddsPulsesDamageOrChangesTheirOriginalSpacing(){
        for(var mode:List.of(SINGLE,RAPID,CONTINUOUS,SWEEPING,CHARGED,DELAYED)){
            var kinds=List.of(STANDARD);
            var original=RangedGasterEmissionProgram.schedule(mode,kinds,RangedGasterPlanning.chargeSchedule(mode,kinds,null));
            var faster=RangedGasterEmissionProgram.schedule(mode,kinds,RangedGasterPlanning.chargeSchedule(mode,kinds,FULL),FULL);
            assertEquals(original.size(),faster.size());
            for(int i=0;i<original.size();i++){
                var before=original.get(i);var after=faster.get(i);
                assertEquals(before.node(),after.node());assertEquals(before.pulse(),after.pulse());
                assertEquals(4,before.fireTick()-after.fireTick());
                assertEquals(before.damageShare(),after.damageShare());assertEquals(before.readableTicks(),after.readableTicks());assertEquals(before.sweepYaw(),after.sweepYaw());
            }
        }
    }
    @Test void originalTimingFollowsShotIdentityWhenMixedKindsReorder(){
        var kinds=List.of(TITAN,STANDARD,STANDARD,STANDARD,STANDARD);
        var original=RangedGasterEmissionProgram.schedule(SEQUENTIAL,kinds,RangedGasterPlanning.chargeSchedule(SEQUENTIAL,kinds,null));
        var faster=RangedGasterEmissionProgram.schedule(SEQUENTIAL,kinds,RangedGasterPlanning.chargeSchedule(SEQUENTIAL,kinds,FULL),FULL);
        assertNotEquals(original.stream().map(RangedGasterEmissionProgram.Shot::node).toList(),faster.stream().map(RangedGasterEmissionProgram.Shot::node).toList());
        var aligned=RangedGasterEmissionProgram.alignOriginalTiming(faster,original);
        for(int i=0;i<faster.size();i++){
            assertEquals(faster.get(i).node(),aligned.get(i).node());assertEquals(faster.get(i).pulse(),aligned.get(i).pulse());
            assertTrue(aligned.get(i).fireTick()>=faster.get(i).fireTick());
        }
    }
    @Test void fallbackKeepsAlreadyAttemptedShotsAndNeverCreatesAReplayDeadline(){
        var kinds=List.of(STANDARD);
        var original=RangedGasterEmissionProgram.schedule(CONTINUOUS,kinds,RangedGasterPlanning.chargeSchedule(CONTINUOUS,kinds,null));
        var faster=RangedGasterEmissionProgram.schedule(CONTINUOUS,kinds,RangedGasterPlanning.chargeSchedule(CONTINUOUS,kinds,FULL),FULL);
        var restored=RangedGasterEmissionProgram.restoreOriginalTiming(faster,original,Set.of(0));
        assertEquals(List.of(4,18,28),restored.stream().map(RangedGasterEmissionProgram.Shot::fireTick).toList());
        assertEquals(faster.getFirst(),restored.getFirst());
        assertEquals(restored,RangedGasterEmissionProgram.restoreOriginalTiming(restored,restored,Set.of(0)));
        // Native equality, not >=, drives emission: a missed18 never becomes
        // an immediate catch-up at19 after the source/intensity changed.
        assertFalse(restored.stream().skip(1).anyMatch(s->s.fireTick()==19));
        assertThrows(IllegalArgumentException.class,()->RangedGasterEmissionProgram.restoreOriginalTiming(faster,original,Set.of(3)));
    }
    @Test void absentBenefitRetainsOriginalFloorsAndCannotOmitOrAlterWork(){
        var kinds=List.of(STANDARD);
        var charges=RangedGasterPlanning.chargeSchedule(SINGLE,kinds,FULL);
        assertThrows(IllegalArgumentException.class,()->RangedGasterEmissionProgram.schedule(SINGLE,kinds,charges));
        var faster=RangedGasterEmissionProgram.schedule(SINGLE,kinds,charges,FULL);
        var original=RangedGasterEmissionProgram.schedule(SINGLE,kinds,RangedGasterPlanning.chargeSchedule(SINGLE,kinds,null));
        assertThrows(IllegalArgumentException.class,()->RangedGasterEmissionProgram.alignOriginalTiming(faster,List.of()));
        var old=original.getFirst();var altered=new RangedGasterEmissionProgram.Shot(old.node(),old.pulse(),old.fireTick(),old.readableTicks(),2,old.sweepYaw());
        assertThrows(IllegalArgumentException.class,()->RangedGasterEmissionProgram.alignOriginalTiming(faster,List.of(altered)));
    }
}
