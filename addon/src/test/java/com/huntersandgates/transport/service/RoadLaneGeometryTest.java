package com.huntersandgates.transport.service;

import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RoadLaneGeometryTest {
    private static final List<NativeStreetStrip.Point> CORNERS=List.of(
            new NativeStreetStrip.Point(-20,0),new NativeStreetStrip.Point(0,0),new NativeStreetStrip.Point(0,20));
    private static NativeStreetCorridor.Result evidence(){
        return NativeStreetCorridor.inspect(CORNERS,3,(x,z)->new NativeStreetStrip.Column(
                NativeStreetStrip.Reason.CLEAR,x==-2&&z==2?1124:1120));
    }
    @Test void nativeAndLegacyTargetsReuseTheSameMiterAndMeasureExactAsphaltHeight(){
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
        assertTrue(RoadLaneGeometry.observed(missing,3).orElseThrow().sample(20,2).isEmpty());
        assertTrue(RoadLaneGeometry.observed(e,4).isEmpty());
        var blocked=NativeStreetCorridor.inspect(CORNERS,3,(x,z)->x==0&&z==0
                ?NativeStreetStrip.Column.unavailable(NativeStreetStrip.Reason.OBSTRUCTED)
                :new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        assertTrue(RoadLaneGeometry.observed(blocked,3).isEmpty());
    }
}
