import org.mtr.core.data.TransportMode;
import org.mtr.core.data.VehiclePosition;
import org.mtr.core.data.VehicleCar;
import org.mtr.core.data.Siding;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;

public final class FlightHeadwayProbe {
    public static void main(String[] args) {
        long[] ids={-4000096817938300061L,5648104190675093164L,-4273518749666453684L,4684611023915260196L};
        double[] progress={24536.870955081602,24490.870955081602,2854.546578211613,2900.546578211613};
        double[] start={20709.460635963766,20709.460635963766,2460.8146142939245,2460.8146142939245};
        double[] end={24980.154411048745,24980.154411048745,6731.5083893789015,6731.5083893789015};
        boolean[] reverse={true,true,false,false};
        VehicleCar configuredCar=new VehicleCar("a320",30,2,48,-14.25,-2,0,0);
        double length=Siding.getTotalVehicleLength(ObjectArrayList.of(configuredCar)),space=TransportMode.AIRPLANE.stoppingSpace;
        double[] heads=new double[4],tails=new double[4],bodyStart=new double[4],bodyEnd=new double[4];
        VehiclePosition nativeOccupancy=new VehiclePosition();
        for(int i=0;i<ids.length;i++) {
            heads[i]=reverse[i]?end[i]-progress[i]:progress[i]-start[i];
            tails[i]=reverse[i]?heads[i]+length:heads[i]-length;
            bodyStart[i]=reverse[i]?end[i]-(progress[i]-.01):tails[i];
            bodyEnd[i]=reverse[i]?tails[i]:(progress[i]-.01)-start[i];
            nativeOccupancy.addSegment(bodyStart[i],bodyEnd[i],ids[i]);
        }
        System.out.println("{\"source\":\"Pinned native VehiclePosition.getClosestOverlap; isolated reconstructed occupancy, no server or gameplay\",\"configured_length\":"+length+",\"native_stopping_space\":"+space+",\"airplane_continuous_movement\":"+TransportMode.AIRPLANE.continuousMovement+",\"vehicles\":[");
        for(int i=0;i<ids.length;i++) {
            double low=reverse[i]?heads[i]-space:heads[i];
            double high=reverse[i]?heads[i]:heads[i]+space;
            double overlap=nativeOccupancy.getClosestOverlap(low,high,reverse[i],ids[i]);
            double stopDistance=overlap<0?-1:Math.max(0,overlap-space);
            VehiclePosition sameDirection=new VehiclePosition(),selfOnly=new VehiclePosition();
            for(int j=0;j<ids.length;j++)if(reverse[i]==reverse[j])sameDirection.addSegment(bodyStart[j],bodyEnd[j],ids[j]);
            selfOnly.addSegment(bodyStart[i],bodyEnd[i],ids[i]);
            double sameOverlap=sameDirection.getClosestOverlap(low,high,reverse[i],ids[i]);
            double selfOverlap=selfOnly.getClosestOverlap(low,high,reverse[i],ids[i]);
            if(overlap<0||stopDistance!=0||selfOverlap!=-1)throw new AssertionError("Native reconstructed occupancy controls failed for "+ids[i]);
            boolean leader=i==0||i==3;
            if((sameOverlap<0)!=leader)throw new AssertionError("Same-direction headway control failed for "+ids[i]);
            System.out.print((i==0?"":",")+"{\"id\":\""+ids[i]+"\",\"reverse\":"+reverse[i]+",\"head_along_ordered_segment\":"+heads[i]+",\"occupied_bounds\":["+bodyStart[i]+","+bodyEnd[i]+"],\"zero_speed_query\":["+low+","+high+"],\"native_closest_overlap\":"+overlap+",\"predicted_blocked_distance\":"+stopDistance+",\"automatic_restart_condition\":"+(stopDistance<0)+",\"same_direction_only_overlap\":"+sameOverlap+",\"self_only_overlap\":"+selfOverlap+"}");
        }
        System.out.println("]}");
    }
}
