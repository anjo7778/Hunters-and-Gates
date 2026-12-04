package com.huntersandgates.transport.service;

import java.util.*;
import org.mtr.core.data.*;
import org.mtr.core.simulation.Simulator;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArraySet;

/** Uses the existing native departure owner for generated surface and air services.
 * One active vehicle occupies a connected generated service without passing lanes.
 * Native routes, timetable opportunities, vehicle capacities and physics remain owners. */
final class NativeTrainDispatch {
    private record Snapshot(long nativeMillis,List<SingleTrackDispatch.Train> trains) {}
    private final SingleTrackDispatch dispatch;
    private final Map<String,Integer> sidings=new HashMap<>();
    private final Map<Integer,List<Long>> depots=new HashMap<>();
    private final Map<Integer,Snapshot> snapshots=new HashMap<>();
    static boolean surface(TransportMode mode){return mode==TransportMode.TRAIN||mode==TransportMode.BOAT;}
    static boolean controlled(TransportMode mode){return surface(mode)||mode==TransportMode.AIRPLANE;}

    NativeTrainDispatch(RailInfrastructurePlan plan){
        List<SingleTrackDispatch.Section> sections=new ArrayList<>();
        for(var track:plan.tracks())if(controlled(track.rail().getTransportMode())){
            ObjectArraySet<Position> positions=new ObjectArraySet<>();track.rail().writePositions(positions);
            var ends=new ArrayList<>(positions);if(ends.size()!=2)throw new IllegalArgumentException("Native rail has no two endpoints");
            Position a=ends.get(0),b=ends.get(1);
            sections.add(new SingleTrackDispatch.Section(track.rail().getHexId(),new SingleTrackDispatch.Node(a.getX(),a.getY(),a.getZ()),
                    new SingleTrackDispatch.Node(b.getX(),b.getY(),b.getZ())));
        }
        // MTR generates the original airborne curves between these airport
        // platforms. Reserve their existing service connection through this same
        // owner; these are topology edges, never new native rails or world paths.
        for(var link:plan.links()){
            var from=plan.stop(link.from()).orElseThrow();var to=plan.stop(link.to()).orElseThrow();
            if(from.depot()||to.depot()||from.track().getTransportMode()!=TransportMode.AIRPLANE
                    ||to.track().getTransportMode()!=TransportMode.AIRPLANE)continue;
            var a=from.inside();var b=to.inside();
            sections.add(new SingleTrackDispatch.Section("native_air_service/"+link.id(),
                    new SingleTrackDispatch.Node(a.getX(),a.getY(),a.getZ()),
                    new SingleTrackDispatch.Node(b.getX(),b.getY(),b.getZ())));
        }
        dispatch=new SingleTrackDispatch(sections);
        for(var stop:plan.stops())if(stop.depot()&&controlled(stop.track().getTransportMode())){
            int component=dispatch.component(stop.track().getHexId());
            if(component<0)continue; // A diagnostic plan may intentionally contain no registered track.
            sidings.put(stop.track().getHexId(),component);
            depots.computeIfAbsent(component,ignored->new ArrayList<>()).add(MtrNativeAdapter.stableId("depot/"+stop.id()));
        }
        depots.values().forEach(ids->ids.sort(Long::compare));
    }
    boolean allow(Simulator simulator,Siding siding,Vehicle vehicle){
        Integer component=siding.rail==null?null:sidings.get(siding.rail.getHexId());
        if(component==null||vehicle.getIsOnRoute())return true;
        long now=simulator.getCurrentMillis();Snapshot snapshot=snapshots.get(component);
        if(snapshot==null||snapshot.nativeMillis()!=now){
            List<SingleTrackDispatch.Train> trains=new ArrayList<>();
            for(long id:depots.get(component)){
                Depot depot=simulator.depotIdMap.get(id);if(depot==null)continue;
                for(Siding nativeSiding:depot.savedRails){
                    if(nativeSiding.rail==null||!Objects.equals(component,sidings.get(nativeSiding.rail.getHexId())))continue;
                    nativeSiding.iterateVehicles(nativeVehicle->{
                        if(trains.size()<=SingleTrackDispatch.MAX_OBSERVED_TRAINS)trains.add(new SingleTrackDispatch.Train(nativeVehicle.getId(),nativeSiding.getId(),
                                nativeVehicle.getIsOnRoute(),!nativeSiding.getIsManual()&&!nativeSiding.getVehicleCars().isEmpty()
                                &&nativeVehicle.vehicleExtraData.immutablePath.size()>1));
                    });
                }
            }
            snapshot=new Snapshot(now,List.copyOf(trains));snapshots.put(component,snapshot);
        }
        return dispatch.admit(component,siding.getId(),vehicle.getId(),now,snapshot.trains());
    }
    void started(Simulator simulator,Siding siding,Vehicle vehicle){
        Integer component=siding.rail==null?null:sidings.get(siding.rail.getHexId());
        if(component!=null&&vehicle.getIsOnRoute())dispatch.started(component,siding.getId(),vehicle.getId(),simulator.getCurrentMillis());
    }
}
