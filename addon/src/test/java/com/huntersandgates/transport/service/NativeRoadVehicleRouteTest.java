package com.huntersandgates.transport.service;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeRoadVehicleRouteTest {
    private static final String PROVIDER="a".repeat(64), FOREIGN="b".repeat(64);
    private static final List<NativeStreetStrip.Point> CORNERS=List.of(new NativeStreetStrip.Point(-32,0),
            new NativeStreetStrip.Point(0,0),new NativeStreetStrip.Point(0,32));
    private static NativeStreetCorridor.Result observe(int width) {
        return NativeStreetCorridor.inspect(CORNERS,width,(x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,
                x==-2&&z==2?1124:1120));
    }

    @Test void theExistingPathOwnerSamplesExactNativeHeightsAndRetainsCanonicalReferences() {
        var evidence=observe(3);
        var path=RoadVehicleRoute.observed(PROVIDER,evidence,3).orElseThrow();
        assertTrue(path.nativeObserved());assertEquals(PROVIDER,path.nativeProviderFingerprint());assertEquals(3,path.nativeHalfWidth());
        assertEquals(64,path.distance());assertEquals(List.of(new Point(-32,0),new Point(0,0),new Point(0,32)),path.points());
        assertEquals(64,path.sourceFingerprint().length());assertEquals("native-"+path.sourceFingerprint(),path.fingerprint());
        assertEquals(70.25,path.sample(32,2).y(),0);assertEquals(1124,path.surface16(-2,2).orElseThrow());
        assertTrue(path.surface16(12,12).isEmpty());
        var reference=RoadVehicleRoute.nativeReference(path.references()).orElseThrow();
        assertEquals(PROVIDER,reference.providerFingerprint());assertEquals(3,reference.halfWidth());
        assertEquals(path.fingerprint(),reference.fingerprint());assertEquals(path.points(),reference.corners());
        assertEquals(path.points(),reference.observationCorners());
        var restored=RoadVehicleRoute.restoreObserved(PROVIDER,observe(3),3,path.references()).orElseThrow();
        assertEquals(path.references(),restored.references());assertEquals(path.fingerprint(),restored.fingerprint());
        assertEquals(path.sample(26.25,2),restored.sample(26.25,2));
    }

    @Test void identityBindsProviderWidthDirectionAndEveryMeasuredFootprintHeight() {
        var evidence=observe(3);var path=RoadVehicleRoute.observed(PROVIDER,evidence,3).orElseThrow();
        assertNotEquals(path.fingerprint(),RoadVehicleRoute.observed(FOREIGN,evidence,3).orElseThrow().fingerprint());
        assertNotEquals(path.fingerprint(),RoadVehicleRoute.observed(PROVIDER,observe(2),2).orElseThrow().fingerprint());
        var heights=new HashMap<>(evidence.footprint());heights.put(new NativeStreetStrip.Point(-16,3),1121);
        var changed=new NativeStreetCorridor.Result(evidence.distance(),heights.size(),evidence.centerline(),heights,null);
        assertNotEquals(path.fingerprint(),RoadVehicleRoute.observed(PROVIDER,changed,3).orElseThrow().fingerprint());
        var reverse=path.reversed();assertNotEquals(path.fingerprint(),reverse.fingerprint());
        assertEquals(path.points().reversed(),reverse.points());assertEquals(path.references(),reverse.reversed().references());
        assertEquals(path.fingerprint(),reverse.reversed().fingerprint());
        assertEquals(path.cells(),reverse.cells());
        assertEquals(path.surface16(-16,3),reverse.surface16(-16,3));
    }

    @Test void hashDoesNotDependOnMapInsertionOrder() {
        var evidence=observe(3);var entries=new ArrayList<>(evidence.footprint().entrySet());
        entries.sort(java.util.Map.Entry.comparingByKey(java.util.Comparator.comparingInt(NativeStreetStrip.Point::x)
                .thenComparingInt(NativeStreetStrip.Point::z)));
        var reversed=new LinkedHashMap<NativeStreetStrip.Point,Integer>();
        for(var entry:entries.reversed())reversed.put(entry.getKey(),entry.getValue());
        var reordered=new NativeStreetCorridor.Result(evidence.distance(),reversed.size(),evidence.centerline(),reversed,null);
        assertEquals(RoadVehicleRoute.observed(PROVIDER,evidence,3).orElseThrow().references(),
                RoadVehicleRoute.observed(PROVIDER,reordered,3).orElseThrow().references());
    }

    @Test void restoreRejectsChangedPolicyOrAnyMissingChangedOrExtraMeasuredColumn() {
        var evidence=observe(3);var path=RoadVehicleRoute.observed(PROVIDER,evidence,3).orElseThrow();
        assertTrue(RoadVehicleRoute.restoreObserved(FOREIGN,evidence,3,path.references()).isEmpty());
        assertTrue(RoadVehicleRoute.restoreObserved(PROVIDER,observe(2),2,path.references()).isEmpty());
        assertTrue(RoadVehicleRoute.observed(PROVIDER,evidence,2).isEmpty(),"A wider forged envelope is not the requested observation");
        for(int change=0;change<3;change++) {
            var heights=new HashMap<>(evidence.footprint());
            if(change==0)heights.remove(new NativeStreetStrip.Point(3,-3));
            if(change==1)heights.put(new NativeStreetStrip.Point(-16,3),1121);
            if(change==2)heights.put(new NativeStreetStrip.Point(12,12),1120);
            var changed=new NativeStreetCorridor.Result(evidence.distance(),heights.size(),evidence.centerline(),heights,null);
            assertTrue(RoadVehicleRoute.restoreObserved(PROVIDER,changed,3,path.references()).isEmpty());
        }
        assertTrue(RoadVehicleRoute.observed("not-a-provider-digest",evidence,3).isEmpty());
        assertTrue(RoadVehicleRoute.observed(PROVIDER,null,3).isEmpty());
    }

    @Test void actualMeasuredColumnsBoundFractionalVehicleLaneQueriesWithoutExtrapolation() {
        var path=RoadVehicleRoute.observed(PROVIDER,observe(3),3).orElseThrow();
        var edge=path.sample(16,3.25);
        assertEquals(-15.5,edge.x(),0);assertEquals(3.75,edge.z(),0);assertEquals(70,edge.y(),0);
        assertEquals(1120,path.surface16((int)Math.floor(edge.x()),(int)Math.floor(edge.z())).orElseThrow());
        assertThrows(IllegalStateException.class,()->path.sample(16,4));
        assertThrows(IllegalStateException.class,()->path.sample(16,Double.MAX_VALUE));
        assertThrows(IllegalArgumentException.class,()->path.sample(Double.NaN,0));
        assertThrows(IllegalArgumentException.class,()->path.sample(16,Double.POSITIVE_INFINITY));
        assertEquals(16,path.project(edge.x(),edge.z(),16),1e-8);
    }

    @Test void savedReferenceDecoderRejectsNonCanonicalMissingAndForgedEntries() {
        var path=RoadVehicleRoute.observed(PROVIDER,observe(3),3).orElseThrow();var original=path.references();
        var variants=new ArrayList<List<String>>();
        var missing=new ArrayList<>(original);missing.removeFirst();variants.add(missing);
        var duplicate=new ArrayList<>(original);duplicate.addFirst(original.getFirst());variants.add(duplicate);
        var unknown=new ArrayList<>(original);unknown.addFirst("other/unchecked");variants.add(unknown);
        var version=new ArrayList<>(original);version.set(version.size()-2,"native-road/v2/"+PROVIDER+"/3");variants.add(version);
        var zeroes=new ArrayList<>(original);
        for(int i=0;i<zeroes.size();i++)if(zeroes.get(i).equals("point/1/0/0"))zeroes.set(i,"point/1/00/0");
        variants.add(zeroes);
        var reordered=new ArrayList<>(original);java.util.Collections.swap(reordered,reordered.size()-2,reordered.size()-1);variants.add(reordered);
        for(var refs:variants) {
            assertTrue(RoadVehicleRoute.nativeReference(refs).isEmpty(),refs.toString());
            assertTrue(RoadVehicleRoute.restoreObserved(PROVIDER,observe(3),3,refs).isEmpty());
        }
        var alteredProof=new ArrayList<>(original);alteredProof.set(alteredProof.size()-1,"native-surface/v1/"+"0".repeat(64));
        assertTrue(RoadVehicleRoute.nativeReference(alteredProof).isPresent());
        assertTrue(RoadVehicleRoute.restoreObserved(PROVIDER,observe(3),3,alteredProof).isEmpty(),"Parsing a proof never authenticates it");
    }

    @Test void maximumDistanceRetainsCompactSteeringAndBoundedObservationBreakpoints() {
        var corners=List.of(new NativeStreetStrip.Point(0,0),new NativeStreetStrip.Point(128,0),
                new NativeStreetStrip.Point(256,0),new NativeStreetStrip.Point(384,0),new NativeStreetStrip.Point(512,0));
        var evidence=NativeStreetCorridor.inspect(corners,3,(x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        var path=RoadVehicleRoute.observed(PROVIDER,evidence,3).orElseThrow();
        assertEquals(List.of(new Point(0,0),new Point(512,0)),path.points());
        var decoded=RoadVehicleRoute.nativeReference(path.references()).orElseThrow();
        assertEquals(corners.stream().map(p->new Point(p.x(),p.z())).toList(),decoded.observationCorners());
        assertEquals(path.references(),RoadVehicleRoute.restoreObserved(PROVIDER,evidence,3,path.references()).orElseThrow().references());
    }

    @Test void aClosedAdjacentCellBlocksTheActualReverseLaneAndSurvivesRestore() {
        var evidence=NativeStreetCorridor.inspect(List.of(new NativeStreetStrip.Point(255,48),new NativeStreetStrip.Point(255,16)),3,
                (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        var path=RoadVehicleRoute.observed(PROVIDER,evidence,3).orElseThrow();
        assertEquals(257.5,path.sample(16,2).x(),0,"The reverse lane crosses the cell boundary, although its centerline does not");
        assertEquals(List.of("cell/0/0","cell/1/0"),path.cells());
        assertEquals(path.cells(),path.remainingCells(31));
        var restored=RoadVehicleRoute.restoreObserved(PROVIDER,evidence,3,path.references()).orElseThrow();
        assertEquals(path.cells(),restored.cells());
        var state=new TransportState();
        var route=new TransportState.Route("road/native-boundary","origin","destination",TransportState.Mode.TAXI,0,
                path.distance(),1,4,1,TransportState.ServiceStatus.READY,path.fingerprint(),restored.references());
        state.register(route);assertTrue(state.available(route));
        state.closeRoad("cell/1/0",true);assertFalse(state.available(route));
        state.closeRoad("cell/1/0",false);assertTrue(state.available(route));
        var centerlineOnly=new ArrayList<>(path.references());centerlineOnly.remove("cell/1/0");
        assertTrue(RoadVehicleRoute.nativeReference(centerlineOnly).isEmpty());
        assertTrue(RoadVehicleRoute.restoreObserved(PROVIDER,evidence,3,centerlineOnly).isEmpty());
    }

    @Test void footprintCellReferencesIncludeNegativeBorderTurningApronsInBothDirections() {
        var evidence=NativeStreetCorridor.inspect(List.of(new NativeStreetStrip.Point(-280,-256),
                new NativeStreetStrip.Point(-256,-256),new NativeStreetStrip.Point(-256,-232)),3,
                (x,z)->new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,1120));
        var path=RoadVehicleRoute.observed(PROVIDER,evidence,3).orElseThrow();
        var expected=evidence.footprint().keySet().stream().map(p->RoadVehicleRoute.cell(p.x(),p.z())).distinct().sorted().toList();
        assertEquals(List.of("cell/-1/-1","cell/-1/-2","cell/-2/-1","cell/-2/-2"),expected);
        assertEquals(expected,path.cells());assertEquals(expected,path.reversed().cells());
        assertTrue(RoadVehicleRoute.nativeReference(path.references()).isPresent());
        assertTrue(RoadVehicleRoute.nativeReference(path.reversed().references()).isPresent());
        var forged=new ArrayList<>(path.references());forged.addFirst("cell/-3/-3");
        assertTrue(RoadVehicleRoute.nativeReference(forged).isEmpty());
    }
}
