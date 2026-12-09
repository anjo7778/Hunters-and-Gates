package com.huntersandgates.test;

import java.util.List;
import org.mtr.core.data.TransportMode;
import org.mtr.core.data.Vehicle;
import org.mtr.core.data.VehicleCar;
import org.mtr.core.tool.Utilities;
import org.mtr.core.tool.Vector;
import net.minecraft.world.phys.Vec3;

/** Read-only geometry for the original single-car light-rail fixture. The
 * pinned renderer supplies the bogies, reversal and TRAIN pitch policy; this
 * copy of its transform never reads client lighting or moves any body. */
public final class NativeRailCarPose {
    public record Pose(Vector position,double yaw,double pitch,double roll){
        public Vec3 transform(Vec3 local){
            return local.zRot((float)roll).xRot((float)pitch).yRot((float)yaw)
                    .add(position.x(),position.y(),position.z());
        }
    }
    private NativeRailCarPose(){}
    public static Pose read(VehicleCar car,List<Vehicle.BogiePosition> bogies,boolean reversed){
        if(!car.getVehicleId().equals("light_rail_3r_rht")||bogies.size()!=2
                ||car.getLength()!=23||car.getBogie1Position()!=-7.5||car.getBogie2Position()!=7.5)
            throw new IllegalArgumentException("Only the original two-bogie light-rail pose is supported");
        int sign=reversed?-1:1;
        Pose first=bogie(bogies.get(0),sign),second=bogie(bogies.get(1),sign);
        Vector average=Vector.getAverage(first.position(),second.position());
        double yaw=yaw(first.position(),second.position());
        boolean hasPitch=TransportMode.TRAIN.hasPitchAscending||TransportMode.TRAIN.hasPitchDescending;
        double pitch=hasPitch?pitch(first.position(),second.position()):0;
        double roll=roll(first.roll(),second.roll());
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
