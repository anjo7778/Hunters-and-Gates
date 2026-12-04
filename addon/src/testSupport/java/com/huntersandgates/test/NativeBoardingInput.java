package com.huntersandgates.test;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Fixture input only. A native client mount is not authoritative boarding.
 * The caller supplies read-only native state and original model floor boxes. */
public final class NativeBoardingInput {
    public static final long MAX_INPUT_NANOS=1_000_000_000L;
    // Release thresholds observed by the fixture; these do not replace native
    // physics or cap a stalled renderer's already-consumed movement delta.
    public static final double MAX_LOCAL_DISPLACEMENT=.75;
    private static final double RADIUS=.30000001192092896,EPS=1e-6;
    private NativeBoardingInput() {}

    public record Point(double x,double y,double z) {
        public boolean finite(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z);}
        public double distanceSquared(Point other){double dx=x-other.x,dy=y-other.y,dz=z-other.z;return dx*dx+dy*dy+dz*dz;}
    }
    public record Box(double minX,double minY,double minZ,double maxX,double maxY,double maxZ) {
        public boolean finite(){return new Point(minX,minY,minZ).finite()&&new Point(maxX,maxY,maxZ).finite()
                &&maxX>=minX&&maxY>=minY&&maxZ>=minZ;}
    }
    public record Reading(long vehicle,int car,Point local,long scheduledAtMillis) {}
    public record Target(Point local,Box originalFloor) {}
    public record Decision(boolean forward,boolean failed,String phase,double localDisplacement) {}

    /** A single pulse per uninterrupted exact body/car mount. A later native
     * send resets its timer to zero; that must never start a second pulse. */
    public static final class Pulse {
        private final Reading entry;
        private final long startedAt;
        private String phase="input";
        public Pulse(Reading entry,long now){
            if(entry==null||entry.vehicle==0||entry.car<0||entry.local==null||!entry.local.finite())
                throw new IllegalArgumentException("A pulse requires an exact finite native rider");
            this.entry=entry;startedAt=now;
        }
        public Decision observe(Reading current,long now){
            if(current==null||current.vehicle!=entry.vehicle||current.car!=entry.car||current.local==null||!current.local.finite())
                return fail("native_mount_changed",0);
            double distance=Math.sqrt(current.local.distanceSquared(entry.local));
            if(!phase.equals("input"))return new Decision(false,phase.startsWith("failed:"),phase,distance);
            if(distance>=MAX_LOCAL_DISPLACEMENT)return release("local_displacement_bound",distance);
            if(current.scheduledAtMillis>0){phase="native_update_scheduled";return new Decision(false,false,phase,distance);}
            if(now<startedAt)return fail("nonmonotonic_input_observation",distance);
            if(now-startedAt>=MAX_INPUT_NANOS)return release("input_time_bound",distance);
            return new Decision(true,false,phase,distance);
        }
        private Decision release(String reason,double distance){phase="input_released:"+reason;return new Decision(false,false,phase,distance);}
        private Decision fail(String reason,double distance){phase="failed:"+reason;return new Decision(false,true,phase,distance);}
    }

    /** Choose the interior side of this actual doorway from an adjacent
     * original floor. No A320 side, world heading or substitute box is used. */
    public static Optional<Target> inward(Point rider,Box doorway,List<Box> floors){
        if(rider==null||!rider.finite()||doorway==null||!doorway.finite()||floors==null)return Optional.empty();
        return floors.stream().filter(floor->floor!=null&&floor.finite()
                        &&floor.maxX-floor.minX>2*RADIUS&&floor.maxZ-floor.minZ>2*RADIUS
                        &&Math.abs(floor.minY-doorway.minY)<EPS)
                .map(floor->target(rider,doorway,floor)).flatMap(Optional::stream)
                .min(Comparator.comparingDouble(target->target.local.distanceSquared(rider)));
    }
    private static Optional<Target> target(Point rider,Box door,Box floor){
        double x=rider.x,z=rider.z;
        if(Math.abs(door.maxX-floor.minX)<EPS||Math.abs(door.minX-floor.maxX)<EPS){
            double low=Math.max(door.minZ,floor.minZ)+RADIUS,high=Math.min(door.maxZ,floor.maxZ)-RADIUS;
            if(low>high)return Optional.empty();
            x=(floor.minX+floor.maxX)/2;z=Math.max(low,Math.min(high,z));
        }else if(Math.abs(door.maxZ-floor.minZ)<EPS||Math.abs(door.minZ-floor.maxZ)<EPS){
            double low=Math.max(door.minX,floor.minX)+RADIUS,high=Math.min(door.maxX,floor.maxX)-RADIUS;
            if(low>high)return Optional.empty();
            x=Math.max(low,Math.min(high,x));z=(floor.minZ+floor.maxZ)/2;
        }else return Optional.empty();
        Point target=new Point(x,floor.minY,z);
        if(target.distanceSquared(rider)<EPS||x<floor.minX+RADIUS||x>floor.maxX-RADIUS
                ||z<floor.minZ+RADIUS||z>floor.maxZ-RADIUS)return Optional.empty();
        return Optional.of(new Target(target,floor));
    }
}
