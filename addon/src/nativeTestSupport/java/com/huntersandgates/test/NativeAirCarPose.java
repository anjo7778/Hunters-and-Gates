package com.huntersandgates.test;

import java.util.List;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleCar;
import org.mtr.core.tool.Utilities;
import org.mtr.core.tool.Vector;
import net.minecraft.world.phys.Vec3;

/** Pinned native car-pose geometry only. Unlike the render constructor, this
 * adapter never looks up client lighting/world state. No vehicle is simulated,
 * no body moves and no world is accessed. Client checks compare the result with
 * the actual original renderer on that thread. */
public final class NativeAirCarPose {
    public record Pose(Vector position,double yaw,double pitch,double roll){
        public Vec3 transform(Vec3 local){
            return local.zRot((float)roll).xRot((float)pitch).yRot((float)yaw)
                    .add(position.x(),position.y(),position.z());
        }
    }
    private NativeAirCarPose(){}
    public static Pose read(VehicleCar car,List<Vehicle.BogiePosition> bogies,boolean reversed){
        if(!car.getVehicleId().equals("a320")||bogies.size()!=2)
            throw new IllegalArgumentException("Only the pinned two-bogie A320 pose is supported");
        return twoBogies(car,bogies,reversed);
    }
    /** The pinned single-car light rail uses the same native two-bogie constructor
     * and both native TRAIN pitch flags are enabled. The AIR entry stays strict. */
    public static Pose readTrain(VehicleCar car,List<Vehicle.BogiePosition> bogies,boolean reversed){
        if(!car.getVehicleId().equals("light_rail_3r_rht")||bogies.size()!=2)
            throw new IllegalArgumentException("Only the pinned two-bogie light rail pose is supported");
        return twoBogies(car,bogies,reversed);
    }
    private static Pose twoBogies(VehicleCar car,List<Vehicle.BogiePosition> bogies,boolean reversed){
        int sign=reversed?-1:1;
        Pose first=bogie(bogies.get(0),sign),second=bogie(bogies.get(1),sign);
        Vector average=Vector.getAverage(first.position(),second.position());
        double yaw=yaw(first.position(),second.position()),pitch=pitch(first.position(),second.position());
        double roll=roll(first.roll(),second.roll());
        // Exact geometry portion of native PositionAndRotation's two-bogie
        // constructor, including its original front/back centre calculation.
        double offset=Utilities.getAverage(car.getBogie1Position(),car.getBogie2Position());
        double half=car.getLength()/2,front=-offset-half,back=-offset+half;
        Vector axis=new Vector(0,0,1).rotateZ(roll).rotateX(pitch).rotateY(yaw);
        Vector center=Vector.getAverage(axis.multiply(front,front,front).add(average),axis.multiply(back,back,back).add(average));
        return new Pose(center,yaw,pitch,roll);
    }
    private static Pose bogie(Vehicle.BogiePosition bogie,int sign){
        var first=bogie.positionAndTiltAngle1();var second=bogie.positionAndTiltAngle2();
        return new Pose(Vector.getAverage(first.position(),second.position()),yaw(first.position(),second.position()),
                pitch(first.position(),second.position()),roll(first.tiltAngle()*sign,second.tiltAngle()*sign));
    }
    private static double yaw(Vector a,Vector b){return Math.atan2(b.x()-a.x(),b.z()-a.z());}
    private static double pitch(Vector a,Vector b){double x=b.x()-a.x(),z=b.z()-a.z();return Math.atan2(b.y()-a.y(),Math.sqrt(x*x+z*z));}
    private static double roll(double a,double b){return a+Utilities.circularDifference(b,a,Math.PI*2)/2;}
}
