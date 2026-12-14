package com.huntersandgates.families.sans.ranged;

import java.util.List;
import com.huntersandgates.progression.RangedJudgmentBudget;
import com.huntersandgates.progression.UncappedProgressionRules;
import com.huntersandgates.progression.UncappedStatChannels;
import static com.huntersandgates.progression.RangedJudgmentBudget.gasterPulse;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.families.sans.ranged.RangedBlasterGeometryPlan.Kind.*;
import static com.huntersandgates.families.sans.ranged.RangedManifestationRules.Intensity.*;
import static com.huntersandgates.families.sans.ranged.RangedPreferences.Firing.*;

/** Numerical schedule controls only, never a paid source or native hit. */
class RangedGasterChargeScheduleTest {
    @Test void onlyGateAutoUsesTheThreeOriginalWarningBeats(){
        var kinds=List.of(STANDARD,TITAN,STANDARD);
        var nativeCharges=RangedGasterPlanning.chargeSchedule(VOLLEY,kinds,null);
        for(var firing:RangedPreferences.Firing.values()){
            assertSame(nativeCharges,RangedGasterPlanning.gateTiming(false,firing,nativeCharges));
            if(firing!=AUTO)assertSame(nativeCharges,RangedGasterPlanning.gateTiming(true,firing,nativeCharges));
        }
        var sequence=RangedGasterPlanning.gateTiming(true,AUTO,nativeCharges);
        assertEquals(List.of(24,32,40),sequence.stream().map(RangedGasterPlanning.Charge::firstFireInTicks).toList());
        var shots=RangedGasterEmissionProgram.schedule(VOLLEY,kinds,sequence);
        assertEquals(3,shots.size());
        for(int index=0;index<shots.size();index++){
            var shot=shots.get(index);
            assertEquals(index,shot.node());
            assertEquals(24+8*index,shot.fireTick());
            assertEquals(0,shot.pulse());
            assertEquals(1.0,shot.damageShare());
        }
    }
    @Test void gateNeverAcceleratesSlowNodesOrDuplicatesAnEmissionOnManifestationLoss(){
        var kinds=java.util.Collections.nCopies(72,TITAN);
        var original=RangedGasterPlanning.chargeSchedule(SEQUENTIAL,kinds,null);
        var warned=RangedGasterPlanning.gateTiming(true,AUTO,original);
        assertEquals(72,warned.size());
        for(int i=0;i<72;i++){
            assertEquals(i,warned.get(i).node());
            assertEquals(Math.max(24+8*(i%3),original.get(i).firstFireInTicks()),warned.get(i).firstFireInTicks());
        }
        for(var intensity:RangedManifestationRules.Intensity.values()){
            var quick=RangedGasterPlanning.gateTiming(true,AUTO,RangedGasterPlanning.chargeSchedule(SEQUENTIAL,kinds,intensity));
            var live=RangedGasterEmissionProgram.schedule(SEQUENTIAL,kinds,quick,intensity);
            var plain=RangedGasterEmissionProgram.schedule(SEQUENTIAL,kinds,warned);
            var aligned=RangedGasterEmissionProgram.alignOriginalTiming(live,plain);
            var restored=RangedGasterEmissionProgram.restoreOriginalTiming(live,aligned,Set.of(0,1,2));
            assertEquals(72,restored.stream().map(RangedGasterEmissionProgram.Shot::node).distinct().count());
            for(int i=0;i<72;i++){
                assertEquals(i<3?live.get(i):aligned.get(i),restored.get(i));
                assertTrue(aligned.get(i).fireTick()>=live.get(i).fireTick());
            }
        }
    }

    @Test void ordinaryHitsMatchLegacyButOnlyGasterCrossesTheOldCeiling(){
        for(double raw:new double[]{0,.5,1,25,500,1_000,50_000,1_000_000,2_400_000}){
            float old=UncappedStatChannels.legacyMagic(12,raw);
            assertEquals(old,gasterPulse(raw,false,1));
            assertEquals((float)(old*2.5),gasterPulse(raw,true,1));
        }
        float previous=0;
        for(int[] row:new int[][]{{1_000_000,662,1655},{4_000_000,1312,3280},{100_000_000,6512,16280}}){
            float standard=gasterPulse(row[0],false,1);
            assertTrue(standard>previous);
            assertEquals(row[1],standard);
            assertEquals(row[2],gasterPulse(row[0],true,1));
            previous=standard;
        }
        assertTrue(gasterPulse(2_400_000,false,1)<1024);
        assertTrue(gasterPulse(2_440_000,false,1)>1024);
        assertEquals(1024f,UncappedStatChannels.legacyMagic(12,100_000_000));
    }
    @Test void paidPlanEstimateUsesSelectedNotAvailableIntelligence(){
        var s=new RangedJudgmentBudget.Snapshot(100_000_000,10_000_000,200,8,0,0);
        var plan=RangedJudgmentBudget.quoteBlasters(s,1,1,4_000_000,1,UncappedProgressionRules.Band.NOMINAL).orElseThrow();
        assertEquals(1312f,RangedJudgmentBudget.beamDamage(plan,12,false));
        assertEquals(3280f,RangedJudgmentBudget.beamDamage(plan,12,true));
        assertTrue(plan.nativeManaCost()>0);
        assertTrue(RangedJudgmentBudget.quoteBlasters(s,1,1,100_000_001,1,UncappedProgressionRules.Band.NOMINAL).isEmpty());
    }
    @Test void allScheduledPulsesAndOnlyThosePulsesCountTowardExposure(){
        var kinds=List.of(STANDARD,TITAN);
        for(var mode:List.of(VOLLEY,RAPID,CONTINUOUS,SWEEPING,CHARGED,DELAYED,SEQUENTIAL)){
            var shots=RangedGasterEmissionProgram.schedule(mode,kinds,RangedGasterPlanning.chargeSchedule(mode,kinds,null));
            double share=switch(mode){case RAPID,CHARGED->2;case CONTINUOUS->3;case SWEEPING->1.5;default->1;};
            assertEquals((6512+16280)*share,RangedGasterEmissionProgram.aggregate(100_000_000,kinds,shots));
            double last=0;
            for(double raw:new double[]{1e6,2.4e6,2.44e6,4e6,1e8,1e10,UncappedProgressionRules.MAX_EXACT_INTEGER_STAT}){
                double total=RangedGasterEmissionProgram.aggregate(raw,kinds,shots);
                assertTrue(total>last&&Float.isFinite((float)total));
                last=total;
            }
        }
        var max=java.util.Collections.nCopies(72,TITAN);
        var all=RangedGasterEmissionProgram.schedule(CONTINUOUS,max,RangedGasterPlanning.chargeSchedule(CONTINUOUS,max,null));
        assertEquals(216,all.size());
        double peak=UncappedProgressionRules.MAX_EXACT_INTEGER_STAT;
        assertEquals(216d*gasterPulse(peak,true,1),RangedGasterEmissionProgram.aggregate(peak,max,all));
    }
    @Test void invalidOutputsCannotBecomeNativeDamage(){
        for(double raw:new double[]{-1,Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.MAX_VALUE,
                UncappedProgressionRules.MAX_EXACT_INTEGER_STAT+1})
            assertThrows(IllegalArgumentException.class,()->gasterPulse(raw,true,1));
        for(double share:new double[]{-1,0,Double.NaN,Double.MIN_VALUE,2.1,Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class,()->gasterPulse(1,false,share));
    }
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
