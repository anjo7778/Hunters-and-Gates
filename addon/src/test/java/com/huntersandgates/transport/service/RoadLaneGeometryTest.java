package com.huntersandgates.transport.service;

import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RoadLaneGeometryTest {
    private static final List<NativeStreetStrip.Point> CORNERS=List.of(
            new NativeStreetStrip.Point(-20,0),new NativeStreetStrip.Point(0,0),new NativeStreetStrip.Point(0,20));
    private static NativeStreetCorridor.Result evidence(){
        return NativeStreetCorridor.inspect(CORNERS,3,(x,z)->new NativeStreetStrip.Column(
                NativeStreetStrip.Reason.CLEAR,x==-2&&z==2?1124:1120));
    }
    @Test void observedTargetsReuseSharedGeometryAndMeasureExactAsphaltHeight(){
        var geometry=new RoadLaneGeometry(CORNERS.stream().map(p->new RoadLaneGeometry.Point(p.x(),p.z())).toList());
        var proof=evidence();
        assertTrue(proof.clear());
        var observed=RoadLaneGeometry.observed(proof,3).orElseThrow();
        assertEquals(40,observed.distance());
        for(double lane:new double[]{-2,0,2})for(int step=0;step<=160;step++){
            double progress=step*.25;
            var horizontal=geometry.sample(progress,lane);
            var sample=observed.sample(progress,lane).orElseThrow();
            assertEquals(horizontal.x()+.5,sample.x(),1e-9);
            assertEquals(horizontal.z()+.5,sample.z(),1e-9);
            assertEquals(horizontal.segment(),sample.segment());
            assertEquals(proof.footprint().get(new NativeStreetStrip.Point((int)Math.round(horizontal.x()),(int)Math.round(horizontal.z())))/16.0,
                    sample.y(),1e-9);
        }
        var at=observed.sample(20,2).orElseThrow();
        assertEquals(70.25,at.y(),1e-9);
        var after=observed.sample(20.000001,2).orElseThrow();
        assertEquals(at.x(),after.x(),1e-5);
        assertEquals(at.z(),after.z(),1e-5);
        var reverse=NativeStreetCorridor.inspect(CORNERS.reversed(),3,(x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        assertEquals(20.5,RoadLaneGeometry.observed(reverse,3).orElseThrow().sample(0,2).orElseThrow().z(),1e-9);
    }
    @Test void invalidOffsetsProgressAndMissingFootprintDoNotProduceTargets(){
        var e=evidence();var path=RoadLaneGeometry.observed(e,3).orElseThrow();
        assertTrue(path.sample(20,4).isEmpty());
        assertTrue(path.sample(-1,0).isEmpty());
        assertTrue(path.sample(41,0).isEmpty());
        assertTrue(path.sample(Double.NaN,0).isEmpty());
        assertTrue(path.sample(20,Double.POSITIVE_INFINITY).isEmpty());
        var heights=new HashMap<>(e.footprint());
        heights.remove(new NativeStreetStrip.Point(-2,2));
        var missing=new NativeStreetCorridor.Result(e.distance(),heights.size(),e.centerline(),heights,null);
        assertTrue(RoadLaneGeometry.observed(missing,3).isEmpty(),"A missing turning apron invalidates the whole observation");
        assertTrue(RoadLaneGeometry.observed(e,4).isEmpty());
        var blocked=NativeStreetCorridor.inspect(CORNERS,3,(x,z)->x==0&&z==0
                ?NativeStreetStrip.Column.unavailable(NativeStreetStrip.Reason.OBSTRUCTED)
                :new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        assertTrue(RoadLaneGeometry.observed(blocked,3).isEmpty());
    }

    @Test void publicResultCannotInflateTheInspectedWidth(){
        var narrow=NativeStreetCorridor.inspect(CORNERS,1,(x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        assertTrue(RoadLaneGeometry.observed(narrow,1).isPresent());
        assertTrue(RoadLaneGeometry.observed(narrow,3).isEmpty());
        // A caller may restrict an actually observed wider footprint. Only
        // the rechecked narrower footprint is retained by the sampler.
        assertTrue(RoadLaneGeometry.observed(evidence(),1).isPresent());
    }

    @Test void clearMetadataCannotHideInvalidGradeCrossSlopeOrHeight(){
        var straight=NativeStreetCorridor.inspect(List.of(new NativeStreetStrip.Point(0,0),new NativeStreetStrip.Point(16,0)),3,
                (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        assertTrue(RoadLaneGeometry.observed(reheight(straight,p->1120+9*p.x()),3).isEmpty(),"Nine sixteenths exceeds the longitudinal grade");
        assertTrue(RoadLaneGeometry.observed(reheight(straight,p->1120+(p.z()==3?9:0)),3).isEmpty(),"Every lateral column is checked");
        assertTrue(RoadLaneGeometry.observed(reheight(straight,p->p.z()==3?5121:1120),3).isEmpty(),"Invalid non-center heights cannot hide behind clear metadata");
    }

    @Test void aMissingOuterApronInvalidatesEvenAnUnrequestedLane(){
        var e=evidence();var heights=new HashMap<>(e.footprint());
        heights.remove(new NativeStreetStrip.Point(3,-3));
        var malformed=new NativeStreetCorridor.Result(e.distance(),heights.size(),e.centerline(),heights,null);
        assertTrue(RoadLaneGeometry.observed(malformed,3).isEmpty());
    }

    @Test void repeatedCenterlineAndMalformedMetadataCannotCreateAPath(){
        var e=NativeStreetCorridor.inspect(List.of(new NativeStreetStrip.Point(0,0),new NativeStreetStrip.Point(3,0)),1,
                (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        var samples=new ArrayList<>(e.centerline());samples.set(3,samples.get(1));
        assertTrue(RoadLaneGeometry.observed(new NativeStreetCorridor.Result(3,e.inspected(),samples,e.footprint(),null),1).isEmpty());
        samples=new ArrayList<>(e.centerline());samples.set(1,new NativeStreetCorridor.Sample(null,1120));
        assertTrue(RoadLaneGeometry.observed(new NativeStreetCorridor.Result(3,e.inspected(),samples,e.footprint(),null),1).isEmpty());
        assertTrue(RoadLaneGeometry.observed(new NativeStreetCorridor.Result(2,e.inspected(),e.centerline(),e.footprint(),null),1).isEmpty());
        assertTrue(RoadLaneGeometry.observed(new NativeStreetCorridor.Result(3,e.inspected()-1,e.centerline(),e.footprint(),null),1).isEmpty());
    }

    @Test void publicResultCannotEscapeWorldBounds(){
        var e=evidence();Map<NativeStreetStrip.Point,Integer> heights=new HashMap<>();
        e.footprint().forEach((p,y)->heights.put(new NativeStreetStrip.Point(p.x()+30_000_000,p.z()),y));
        var center=e.centerline().stream().map(s->new NativeStreetCorridor.Sample(
                new NativeStreetStrip.Point(s.point().x()+30_000_000,s.point().z()),s.surface16())).toList();
        assertTrue(RoadLaneGeometry.observed(new NativeStreetCorridor.Result(e.distance(),heights.size(),center,heights,null),3).isEmpty());
    }

    @Test void maximumCorridorKeepsContinuousLanesAcrossCollinearInspectionBreakpoints(){
        var e=NativeStreetCorridor.inspect(List.of(new NativeStreetStrip.Point(0,0),new NativeStreetStrip.Point(128,0),
                new NativeStreetStrip.Point(256,0),new NativeStreetStrip.Point(384,0),new NativeStreetStrip.Point(512,0)),3,
                (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        var path=RoadLaneGeometry.observed(e,3).orElseThrow();
        assertEquals(512,path.distance());
        for(int progress:new int[]{127,128,129,255,256,257,383,384,385}){
            var at=path.sample(progress,2).orElseThrow();
            assertEquals(progress+.5,at.x(),1e-9);assertEquals(2.5,at.z(),1e-9);
        }
        assertTrue(path.sample(512.25,0).isEmpty());
    }

    @Test void rawGeometryRejectsNonFiniteInputsAndInvalidSegments(){
        var path=new RoadLaneGeometry(List.of(new RoadLaneGeometry.Point(0,0),new RoadLaneGeometry.Point(16,0)));
        for(double bad:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY}){
            assertThrows(IllegalArgumentException.class,()->path.sample(bad,0));
            assertThrows(IllegalArgumentException.class,()->path.sample(0,bad));
        }
        assertThrows(IllegalArgumentException.class,()->new RoadLaneGeometry(List.of(new RoadLaneGeometry.Point(0,0))));
        assertThrows(IllegalArgumentException.class,()->new RoadLaneGeometry(List.of(new RoadLaneGeometry.Point(0,0),new RoadLaneGeometry.Point(0,0))));
        assertThrows(IllegalArgumentException.class,()->new RoadLaneGeometry(List.of(new RoadLaneGeometry.Point(0,0),new RoadLaneGeometry.Point(1,1))));
        assertEquals(0,path.sample(-1,0).distance(),1e-9);
        assertEquals(16,path.sample(17,0).distance(),1e-9);
    }

    @Test void rawGeometryAvoidsIntegerSubtractionOverflowAndFreezesItsInput(){
        var points=new ArrayList<>(List.of(new RoadLaneGeometry.Point(Integer.MIN_VALUE,0),new RoadLaneGeometry.Point(Integer.MAX_VALUE,0)));
        var path=new RoadLaneGeometry(points);points.clear();
        assertEquals(4_294_967_295L,path.distance());
        var middle=path.sample(path.distance()/2.0,2);
        assertEquals(-.5,middle.x(),1e-9);assertEquals(2,middle.z(),1e-9);
        assertEquals(Integer.MIN_VALUE,path.sample(0,2).x(),1e-9);
        assertEquals(Integer.MAX_VALUE,path.sample(path.distance(),2).x(),1e-9);
    }

    private static NativeStreetCorridor.Result reheight(NativeStreetCorridor.Result evidence,ToIntFunction<NativeStreetStrip.Point> height){
        Map<NativeStreetStrip.Point,Integer> footprint=new HashMap<>();
        evidence.footprint().keySet().forEach(p->footprint.put(p,height.applyAsInt(p)));
        var center=evidence.centerline().stream().map(s->new NativeStreetCorridor.Sample(s.point(),height.applyAsInt(s.point()))).toList();
        return new NativeStreetCorridor.Result(evidence.distance(),footprint.size(),center,footprint,null);
    }
}
