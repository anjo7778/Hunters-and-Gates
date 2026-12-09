package com.huntersandgates.test;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import org.mtr.core.data.Depot;
import org.mtr.core.data.PathData;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Route;
import org.mtr.core.data.TransportMode;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleCar;
import org.mtr.core.data.VehicleExtraData;
import org.mtr.core.tool.Utilities;
import org.mtr.libraries.it.unimi.dsi.fastutil.doubles.DoubleArrayList;

/** Test guidance only: sample the original native path at its next real stop.
 * No simulate/tick, setter, clock consumption, new vehicle or world access occurs.
 * Actual doors, supported walking and actual native boarding remain required.
 */
public final class NativeAirArrivalPreview {
    public record Car(VehicleCar definition, List<Vehicle.BogiePosition> bogies) {}
    public record Reading(long vehicle, boolean reversed, double remaining, List<Car> cars) {}
    private static final MethodHandle POSITION, PADDING, STOP_PLATFORM, NEXT_PLATFORM, OUTGOING_ROUTE;
    static {
        try {
            var access = MethodHandles.privateLookupIn(Vehicle.class, MethodHandles.lookup());
            PADDING = MethodHandles.privateLookupIn(VehicleCar.class, MethodHandles.lookup()).findVirtual(
                    VehicleCar.class, "getCouplingPadding1", MethodType.methodType(double.class, boolean.class));
            POSITION = access.findVirtual(Vehicle.class, "getPositionAndTiltAngle",
                    MethodType.methodType(Vehicle.PositionAndTiltAngle.class, double.class, DoubleArrayList.class));
            var stopInfo = MethodHandles.privateLookupIn(VehicleExtraData.VehiclePlatformRouteInfo.class, MethodHandles.lookup());
            STOP_PLATFORM = stopInfo.findGetter(VehicleExtraData.VehiclePlatformRouteInfo.class, "thisPlatform", Platform.class);
            NEXT_PLATFORM = stopInfo.findGetter(VehicleExtraData.VehiclePlatformRouteInfo.class, "nextPlatform", Platform.class);
            OUTGOING_ROUTE = stopInfo.findGetter(VehicleExtraData.VehiclePlatformRouteInfo.class, "thisRoute", Route.class);
        } catch (ReflectiveOperationException changed) {
            throw new ExceptionInInitializerError(changed);
        }
    }
    private NativeAirArrivalPreview() {}
    /** A route's final return to its first platform is not another departure.
     * Read the original native route, including its real connector into service,
     * rather than steering toward an aircraft which is about to enter its depot. */
    public static boolean servesNextStop(Vehicle vehicle,long platform,Route route,Depot depot) {
        return servesNextStop(vehicle, platform, route, depot, TransportMode.AIRPLANE);
    }
    private static boolean servesNextStop(Vehicle vehicle,long platform,Route route,Depot depot,TransportMode mode) {
        if(vehicle==null||depot==null||route==null||platform==0||!vehicle.isValid()
                ||mode==TransportMode.AIRPLANE&&!vehicle.isMoving()
                ||vehicle.getTransportMode()!=mode||route.getRoutePlatforms().isEmpty()
                ||vehicle.vehicleExtraData.getDepotId()!=depot.getId())return false;
        double progress=Utilities.getJsonObjectFromData(vehicle).get("railProgress").getAsDouble();
        if(!Double.isFinite(progress))return false;
        PathData next=null;
        for(var entry:vehicle.vehicleExtraData.immutablePath){
            if(entry.getDwellTime()<=0||entry.getSavedRailBaseId()==0||entry.getStopIndex()<0
                    ||!Double.isFinite(entry.getEndDistance())||entry.getEndDistance()<=progress+.01)continue;
            if(next==null||entry.getEndDistance()<next.getEndDistance())next=entry;
        }
        if(next==null||next.getSavedRailBaseId()!=platform)return false;
        // Display this/next IDs can advance before the actual first pickup, and
        // the same public A-B-A route ends at A without another departure. Read
        // the original next physical stop's outgoing route from its own depot.
        // This native getter only reads the cached route list; it does not move
        // the vehicle's stop cursor or consume any clock/physics operation.
        var info=depot.getVehiclePlatformRouteInfo(next.getStopIndex());
        try{
            var at=(Platform)STOP_PLATFORM.invokeExact(info);
            var after=(Platform)NEXT_PLATFORM.invokeExact(info);
            var outgoing=(Route)OUTGOING_ROUTE.invokeExact(info);
            return at!=null&&at.getId()==platform&&after!=null&&after.getId()!=platform
                    &&outgoing!=null&&outgoing.getId()==route.getId()
                    &&at.containsPos(next.getOrderedPosition1())&&at.containsPos(next.getOrderedPosition2());
        }catch(Throwable changed){throw new IllegalStateException("Cannot read pinned native stop/departure identity",changed);}
    }
    public static Reading read(Vehicle vehicle, org.mtr.core.data.Platform target) {
        return read(vehicle, target, TransportMode.AIRPLANE, "a320", null);
    }
    /** Initial platform guidance for the exact future native departure. The
     * booked pickup may follow intermediate stops while the consist is still
     * parked in its original depot. Never advance a stop cursor to find it. */
    public static Reading readTrain(Vehicle vehicle, Platform target, Route route, Depot depot, long destination) {
        if(vehicle==null||target==null||route==null||depot==null||!vehicle.isValid()
                ||vehicle.getTransportMode()!=TransportMode.TRAIN||target.getTransportMode()!=TransportMode.TRAIN
                ||vehicle.vehicleExtraData.getDepotId()!=depot.getId())return null;
        double progress=Utilities.getJsonObjectFromData(vehicle).get("railProgress").getAsDouble();
        if(!Double.isFinite(progress))return null;
        PathData pickup=null;
        for(var entry:vehicle.vehicleExtraData.immutablePath){
            if(entry.getDwellTime()<=0||entry.getSavedRailBaseId()!=target.getId()||entry.getStopIndex()<0
                    ||!Double.isFinite(entry.getEndDistance())||entry.getEndDistance()<=progress+.01)continue;
            var info=depot.getVehiclePlatformRouteInfo(entry.getStopIndex());
            try{
                var at=(Platform)STOP_PLATFORM.invokeExact(info);
                var after=(Platform)NEXT_PLATFORM.invokeExact(info);
                var outgoing=(Route)OUTGOING_ROUTE.invokeExact(info);
                if(at!=null&&at.getId()==target.getId()&&after!=null&&after.getId()==destination
                        &&outgoing!=null&&outgoing.getId()==route.getId()
                        &&at.containsPos(entry.getOrderedPosition1())&&at.containsPos(entry.getOrderedPosition2())
                        &&(pickup==null||entry.getEndDistance()<pickup.getEndDistance()))pickup=entry;
            }catch(Throwable changed){throw new IllegalStateException("Cannot read pinned native train departure identity",changed);}
        }
        return pickup==null?null:read(vehicle,target,TransportMode.TRAIN,"light_rail_3r_rht",pickup);
    }
    private static Reading read(Vehicle vehicle, org.mtr.core.data.Platform target, TransportMode mode, String model, PathData pickup) {
        if (vehicle.getTransportMode() != mode || !vehicle.isValid()
                ||mode==TransportMode.AIRPLANE&&!vehicle.isMoving()) return null;
        var extra = vehicle.vehicleExtraData;
        if (extra.immutableVehicleCars.size() != 1 || !extra.immutableVehicleCars.getFirst().getVehicleId().equals(model)) return null;
        double progress = Utilities.getJsonObjectFromData(vehicle).get("railProgress").getAsDouble();
        if(target==null||target.getId()==0||target.getTransportMode()!=mode)return null;
        // MTR's private getPathStoppingPoint can advance its stop cursor and,
        // on a depot connector, names the later operating stop rather than the
        // first pickup. Never call it for observation. Locate the requested
        // actual platform in the immutable native path instead.
        double stop = Double.POSITIVE_INFINITY;
        int stopIndex = -1;
        for(int index=0;index<extra.immutablePath.size();index++){
            var entry=extra.immutablePath.get(index);
            if(pickup!=null&&entry!=pickup)continue;
            if(entry.getEndDistance()<=progress+.01||!Double.isFinite(entry.getEndDistance()))continue;
            if(entry.getSavedRailBaseId()!=0&&entry.getSavedRailBaseId()!=target.getId())continue;
            if(target.containsPos(entry.getOrderedPosition1())&&target.containsPos(entry.getOrderedPosition2())
                    &&entry.getEndDistance()<stop){
                stop=entry.getEndDistance();stopIndex=index;
            }
        }
        double remaining = stop - progress;
        if (!Double.isFinite(stop) || !Double.isFinite(remaining) || remaining <= .01 || remaining > 100_000) return null;
        int currentIndex=Utilities.getIndexFromConditionalList(extra.immutablePath,progress);
        if(currentIndex<0||currentIndex>stopIndex)return null;
        boolean reversed = vehicle.getReversed();
        // Pinned Vehicle.simulateStopped flips the native consist when consecutive
        // path entries are opposite rails, after that intermediate stop's dwell.
        // Forecast only reversals before the requested stop; its own departure
        // reversal has not happened while its doors are open. No native tick,
        // setter or cursor-advancing getPathStoppingPoint call is needed.
        for(int index=Math.max(1,currentIndex+1);index<=stopIndex;index++)
            if(extra.immutablePath.get(index-1).isOppositeRail(extra.immutablePath.get(index)))reversed=!reversed;
        double length = extra.getTotalVehicleLength(), tail = stop - length;
        if (!Double.isFinite(length) || length <= 0 || length > 128) return null;
        double cursor = reversed ? tail : stop;
        int direction = reversed ? 1 : -1;
        var cars = new ArrayList<Car>();
        // Same native car/bogie offsets as getVehicleCarsAndPositions, evaluated
        // at its already planned stop. All path positions come from the original
        // native position function; the authoritative progress is never changed.
        for (int index = 0; index < extra.immutableVehicleCars.size(); index++) {
            var car = extra.immutableVehicleCars.get(index);
            try { cursor += direction * (double)PADDING.invokeExact(car, index == 0); }
            catch (Throwable changed) { throw new IllegalStateException("Cannot read pinned native car padding", changed); }
            double half = car.getLength() / 2;
            var tiltScratch = new DoubleArrayList();
            var bogies = new ArrayList<Vehicle.BogiePosition>();
            bogies.add(bogie(vehicle, cursor + direction * (half + car.getBogie1Position()), tail, stop, reversed, tiltScratch));
            if (!car.hasOneBogie)
                bogies.add(bogie(vehicle, cursor + direction * (half + car.getBogie2Position()), tail, stop, reversed, tiltScratch));
            cars.add(new Car(car, List.copyOf(bogies)));
            cursor += direction * car.getLength();
            // The pinned reviewed consist contains exactly one car; no estimate
            // of another consist's padding or unsupported model is admitted.
        }
        return new Reading(vehicle.getId(), reversed, remaining, List.copyOf(cars));
    }
    private static Vehicle.BogiePosition bogie(Vehicle vehicle, double at, double tail, double head,
            boolean reversed, DoubleArrayList scratch) {
        at = Utilities.clampSafe(at, tail, head);
        double offset = Utilities.clampSafe(Math.min(Math.abs(at-tail), Math.abs(at-head)), .1, 1);
        double signed = reversed ? -offset : offset;
        double first = Utilities.clampSafe(at + signed, tail, head-.001);
        double second = Utilities.clampSafe(at - signed, tail, head-.001);
        try {
            var a = (Vehicle.PositionAndTiltAngle)POSITION.invokeExact(vehicle, first, scratch);
            var b = (Vehicle.PositionAndTiltAngle)POSITION.invokeExact(vehicle, second, scratch);
            if (!finite(a) || !finite(b)) throw new IllegalStateException("Non-finite native approach position");
            return new Vehicle.BogiePosition(a,b);
        } catch (Throwable changed) { throw new IllegalStateException("Cannot sample pinned native air approach", changed); }
    }
    private static boolean finite(Vehicle.PositionAndTiltAngle point) {
        var p = point.position();
        return Double.isFinite(p.x()) && Double.isFinite(p.y()) && Double.isFinite(p.z()) && Double.isFinite(point.tiltAngle());
    }
}
