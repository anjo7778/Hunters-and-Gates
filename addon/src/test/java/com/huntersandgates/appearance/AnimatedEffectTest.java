package com.huntersandgates.appearance;

import com.huntersandgates.appearance.EffectMesh.Point;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnimatedEffectTest {
    @Test void chargeEnvelopesAreBoundedAndDistinct() {
        var sans=PowerEffectStyle.sans(SansAppearance.preset("crimson"));
        for(var style:List.of(sans,PowerEffectStyle.LIGHTNING,PowerEffectStyle.SPIRIT_ARSENAL,
                PowerEffectStyle.KINETIC,PowerEffectStyle.FIRE)) {
            assertTrue(EffectMotion.charge(style,0).scale()<EffectMotion.charge(style,1).scale());
            assertEquals(1,EffectMotion.charge(style,1).scale(),1e-10);
            for(int i=0;i<=100;i++) {
                var frame=EffectMotion.charge(style,i/100.0);
                assertTrue(frame.scale()>0&&frame.scale()<=1&&frame.opacity()>0&&frame.opacity()<=1);
            }
        }
        assertNotEquals(EffectMotion.charge(PowerEffectStyle.LIGHTNING,.32),
                EffectMotion.charge(PowerEffectStyle.KINETIC,.32));
        assertEquals(0xBC1636,sans.trailRgb());
        assertEquals(EffectMotion.Frame.HIDDEN,EffectMotion.charge(sans,Double.NaN));
        assertEquals(EffectMotion.Frame.HIDDEN,EffectMotion.charge(sans,-1));
    }

    @Test void impactExpandsAndExpiresWithoutRetainedState() {
        var a=EffectMotion.impact(.15);var b=EffectMotion.impact(.75);
        assertTrue(b.scale()>a.scale()&&b.opacity()<a.opacity());
        assertEquals(EffectMotion.Frame.HIDDEN,EffectMotion.impact(1));
        assertEquals(EffectMotion.Frame.HIDDEN,EffectMotion.impact(Double.POSITIVE_INFINITY));
        assertEquals(0,EffectMotion.trailFade(20,20));
        assertEquals(.25,EffectMotion.trailFade(10,20));
        assertEquals(0x80FF0000,EffectMotion.opacity(0xFFFF0000,.5));
    }

    @Test void soulEchoEmergesAndExpiresWithoutState() {
        assertEquals(EffectMotion.Frame.HIDDEN,EffectMotion.soulEcho(0));
        assertEquals(EffectMotion.Frame.HIDDEN,EffectMotion.soulEcho(1));
        for(double invalid:new double[]{-.1,1.1,Double.NaN,Double.POSITIVE_INFINITY})
            assertEquals(EffectMotion.Frame.HIDDEN,EffectMotion.soulEcho(invalid));
        for(int i=1;i<100;i++){
            var frame=EffectMotion.soulEcho(i/100.0);
            assertTrue(frame.scale()>0&&frame.scale()<=1);
            assertTrue(frame.opacity()>0&&frame.opacity()<=1);
        }
        assertEquals(1,EffectMotion.soulEcho(.5).opacity(),1e-9);
        assertTrue(EffectMotion.soulEcho(.2).opacity()<EffectMotion.soulEcho(.5).opacity());
        assertTrue(EffectMotion.soulEcho(.8).opacity()<EffectMotion.soulEcho(.5).opacity());
    }

    @Test void trailIsTaperedJoinedAndQualityBounded() {
        List<TrailMesh.Sample> samples=new ArrayList<>();
        for(int i=0;i<=20;i++)samples.add(new TrailMesh.Sample(
                new Point(i*.15,Math.sin(i*.2)*.3,0),20-i,i>0));
        var low=TrailMesh.build(samples,new Point(0,0,4),.2,30,VisualQuality.LOW);
        var high=TrailMesh.build(samples,new Point(0,0,4),.2,30,VisualQuality.CINEMATIC);
        assertEquals(4,low.size());
        assertEquals(16,high.size());
        assertEquals(0,high.getFirst().uOld());
        assertEquals(1,high.getLast().uNew());
        for(int i=1;i<high.size();i++) {
            var previous=high.get(i-1);var current=high.get(i);
            assertEquals(previous.quad().b(),current.quad().a());
            assertEquals(previous.quad().c(),current.quad().d());
            assertEquals(previous.uNew(),current.uOld());
            assertTrue(current.opacityNew()>=current.opacityOld());
        }
        assertEquals(1,high.getLast().opacityNew());
    }

    @Test void trailsNeverBridgeBreaksOrLargeUnobservedGaps() {
        var a=new TrailMesh.Sample(new Point(0,0,0),4,false);
        var b=new TrailMesh.Sample(new Point(1,0,0),3,true);
        var c=new TrailMesh.Sample(new Point(2,0,0),2,false);
        var d=new TrailMesh.Sample(new Point(3,0,0),1,true);
        var observer=new Point(0,1,4);
        assertEquals(1,TrailMesh.build(List.of(a,b,c,d),observer,.2,20,VisualQuality.CINEMATIC).size());
        assertTrue(TrailMesh.build(List.of(a,new TrailMesh.Sample(new Point(20,0,0),0,true)),
                observer,.2,20,VisualQuality.CINEMATIC).isEmpty());
        assertTrue(TrailMesh.build(List.of(d,c),observer,.2,20,VisualQuality.CINEMATIC).isEmpty());
        assertTrue(TrailMesh.build(java.util.Collections.nCopies(66,a),observer,.2,20,VisualQuality.CINEMATIC).isEmpty());
    }
}
