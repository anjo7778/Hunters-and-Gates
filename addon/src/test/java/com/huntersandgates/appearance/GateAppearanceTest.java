package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GateAppearanceTest {
    @Test void rankTypeAndThreatAreIndependent(){
        var stableRed=GateAppearance.of("s","red","stable");
        var breakingRed=GateAppearance.of("S","RED","BREAK");
        var stableBlue=GateAppearance.of("S","STANDARD","STABLE");
        assertEquals(stableRed.rank(),stableBlue.rank());
        assertNotEquals(stableRed.kind().coreArgb(),stableBlue.kind().coreArgb());
        assertEquals(stableRed.kind(),breakingRed.kind());
        assertEquals(0,stableRed.state().warningMarkers());
        assertEquals(2,breakingRed.state().warningMarkers());
        assertEquals(1,GateAppearance.State.UNSTABLE.warningMarkers());
        assertEquals("S | Red Gate | DUNGEON BREAK",breakingRed.caption());
    }
    @Test void unknownInputsNeverInventAValidRankOrStableStatus(){
        var unknown=GateAppearance.of("God","missing",null);
        assertEquals(GateAppearance.Rank.UNKNOWN,unknown.rank());
        assertEquals(GateAppearance.Kind.UNKNOWN,unknown.kind());
        assertEquals(GateAppearance.State.UNKNOWN,unknown.state());
        assertEquals(0,unknown.rank().pips());
        assertEquals("?",unknown.rank().label());
        assertFalse(GateAppearance.State.CLOSED.surfaceVisible());
        assertEquals(10,GateAppearance.Rank.X.pips());
    }
    @Test void omegaIsExplicitGateRankNotPlayerGodClass(){
        var omega=GateAppearance.of("omega","STANDARD","STABLE");
        assertEquals(GateAppearance.Rank.OMEGA,omega.rank());
        assertEquals(omega,GateAppearance.of("\u03A9","standard","stable"));
        assertTrue(omega.rank().omega());
        assertEquals(0,omega.rank().pips());
        assertEquals("\u03A9 | Standard gate | STABLE",omega.caption());
        assertEquals(0,omega.state().warningMarkers());
        assertEquals(2,GateAppearance.of("OMEGA","RED","BREAK").state().warningMarkers());
        assertEquals(GateAppearance.Rank.UNKNOWN,GateAppearance.of("GOD","RED","STABLE").rank());
        assertNotEquals(GateAppearance.Rank.X.argb(),omega.rank().argb());
    }
    @Test void stabilizationIsAnExplicitFiniteCosmeticTransition(){
        var early=GateAppearance.stabilization(.2);
        var late=GateAppearance.stabilization(.8);
        assertTrue(early.radiusMultiplier()>late.radiusMultiplier());
        assertTrue(late.radiusMultiplier()>1.32);
        assertTrue(early.opacity()>0&&early.opacity()<=.64);
        for(int i=1;i<100;i++){
            var pulse=GateAppearance.stabilization(i/100.0);
            assertTrue(pulse.radiusMultiplier()>=1.32&&pulse.radiusMultiplier()<=1.56);
            assertTrue(pulse.opacity()>0&&pulse.opacity()<=.64);
        }
        for(double invalid:new double[]{-1,0,1,2,Double.NaN,Double.POSITIVE_INFINITY})
            assertEquals(0,GateAppearance.stabilization(invalid).opacity());
    }
    @Test void slowMotionIsBoundedAndPeriodic(){
        for(var state:GateAppearance.State.values()){
            var p=new GateAppearance(GateAppearance.Rank.B,GateAppearance.Kind.STANDARD,state);
            for(int i=-320;i<=320;i++){
                var motion=p.motion(i);
                assertTrue(motion.pulse()>=.7&&motion.pulse()<=1.001);
                assertEquals(motion.pulse(),p.motion(i+160).pulse(),1e-10);
                assertTrue(Double.isFinite(p.motion(Double.NaN).pulse()));
            }
        }
    }
}
