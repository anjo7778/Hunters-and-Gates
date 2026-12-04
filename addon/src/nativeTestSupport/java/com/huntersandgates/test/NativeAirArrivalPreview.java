package com.huntersandgates.test;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import org.mtr.core.data.TransportMode;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleCar;
import org.mtr.core.tool.Utilities;
import org.mtr.libraries.it.unimi.dsi.fastutil.doubles.DoubleArrayList;

/** Test guidance only: sample the original native path at its next real stop.
 * No simulate/tick, setter, clock consumption, new vehicle or world access occurs.
 * Actual doors, supported walking and actual native boarding remain required.
 */
public final class NativeAirArrivalPreview {
    public record Car(VehicleCar definition, List<Vehicle.BogiePosition> bogies) {}
    public record Reading(long vehicle, boolean reversed, double remaining, List<Car> cars) {}
    private static final MethodHandle POSITION, PADDING;
    static {
        try {
            var access = MethodHandles.privateLookupIn(Vehicle.class, MethodHandles.lookup());
            PADDING = MethodHandles.privateLookupIn(VehicleCar.class, MethodHandles.lookup()).findVirtual(
                    VehicleCar.class, "getCouplingPadding1", MethodType.methodType(double.class, boolean.class));
            POSITION = access.findVirtual(Vehicle.class, "getPositionAndTiltAngle",
                    MethodType.methodType(Vehicle.PositionAndTiltAngle.class, double.class, DoubleArrayList.class));
        } catch (ReflectiveOperationException changed) {
            throw new ExceptionInInitializerError(changed);
        }
    }
    private NativeAirArrivalPreview() {}
    /** A route's final return to its first platform is not another departure.
     * Read the original native route, including its real connector into service,
     * rather than steering toward an aircraft which is about to enter its depot. */
    public static boolean servesNextStop(Vehicle vehicle,long platform,org.mtr.core.data.Route route) {
        if(route==null||route.getRoutePlatforms().isEmpty()||vehicle.vehicleExtraData.getNextPlatformId()!=platform)return false;
        var first=route.getRoutePlatforms().getFirst().getPlatform();
        var last=route.getRoutePlatforms().getLast().getPlatform();if(first==null||last==null)return false;
        var extra=vehicle.vehicleExtraData;
        if(extra.getThisRouteId()!=route.getId())return extra.getNextRouteId()==route.getId();
        // On a finite A-B-A service, the first pickup and final return share A's ID.
        // Native previous/next route context distinguishes the initial pickup even
        // when thisRoute already names the upcoming public route during approach.
        return last.getId()!=platform || first.getId()==platform
                &&extra.getPreviousRouteId()!=route.getId()&&extra.getNextRouteId()==route.getId();
    }
    public static Reading read(Vehicle vehicle, org.mtr.core.data.Platform target) {
        if (vehicle.getTransportMode() != TransportMode.AIRPLANE || !vehicle.isValid() || !vehicle.isMoving()) return null;
        var extra = vehicle.vehicleExtraData;
        if (extra.immutableVehicleCars.size() != 1 || !extra.immutableVehicleCars.getFirst().getVehicleId().equals("a320")) return null;
        double progress = Utilities.getJsonObjectFromData(vehicle).get("railProgress").getAsDouble();
        if(target==null||target.getId()==0||target.getTransportMode()!=TransportMode.AIRPLANE)return null;
        // MTR's private getPathStoppingPoint can advance its stop cursor and,
        // on a depot connector, names the later operating stop rather than the
        // first pickup. Never call it for observation. Locate the requested
        // actual platform in the immutable native path instead.
        double stop = Double.POSITIVE_INFINITY;
        int stopIndex = -1;
        for(int index=0;index<extra.immutablePath.size();index++){
            var entry=extra.immutablePath.get(index);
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
