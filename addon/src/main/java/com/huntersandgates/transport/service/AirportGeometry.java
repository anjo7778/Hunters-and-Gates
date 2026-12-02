package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.TransportMode;

/** The two mirrored native runway layouts share one public strip and a separate private apron. */
public final class AirportGeometry {
    public static final int CRUISE_ALTITUDE=384;
    private AirportGeometry(){}
    public record Layout(InfrastructurePlan.Facility facility,int direction,Position sidingStart,Position sidingEnd,
                         Position gateStart,Position gateEnd,Position runwayEnd){
        public Layout {if(direction!=1&&direction!=-1)throw new IllegalArgumentException("Airport runway must face east or west");}
        public int x(int canonical){return facility.footprint().minX()+(direction>0?canonical:facility.footprint().width()-1-canonical);}
        public Rail runway(){var heading=MtrNativeAdapter.heading(gateEnd,runwayEnd);return MtrNativeAdapter.rail(gateEnd,heading,runwayEnd,heading.getOpposite(),TransportMode.AIRPLANE,false,false,true);}
        public BlockPos boarding(){return new BlockPos((int)gateEnd.getX()-2*direction,(int)gateEnd.getY()+3,(int)gateEnd.getZ()-3);}
    }
    public static Layout layout(InfrastructurePlan.Facility facility,int direction){
        if(facility.kind()!=FacilityKind.AIRPORT||facility.footprint().width()<192||facility.footprint().depth()<96)throw new IllegalArgumentException("Native public airport requires its complete runway reservation");
        int x=facility.footprint().minX(),z=facility.footprint().minZ()+64,y=facility.groundY()+1,w=facility.footprint().width();
        return new Layout(facility,direction,new Position(x+(direction>0?2:w-3),y,z),new Position(x+(direction>0?34:w-35),y,z),
                new Position(x+(direction>0?36:w-37),y,z),new Position(x+(direction>0?68:w-69),y,z),new Position(direction>0?facility.footprint().maxX()-7:x+7,y,z));
    }
    public static int preferredDirection(InfrastructurePlan.Facility airport,InfrastructurePlan facilities){
        var hub=facilities.facilities().stream().filter(f->f.kind()==FacilityKind.RAIL_STATION&&f.site().equals(airport.site()))
                .min(Comparator.comparing(InfrastructurePlan.Facility::id)).orElse(null);
        if(hub==null)return 1;
        return airport.footprint().minX()+airport.footprint().maxX()<hub.footprint().minX()+hub.footprint().maxX()?-1:1;
    }
    public static BlockPos privateApron(InfrastructurePlan.Facility airport){
        if(airport.kind()!=FacilityKind.AIRPORT)throw new IllegalArgumentException("Private apron requires an airport");
        return new BlockPos(airport.footprint().minX()+112,airport.groundY()+1,airport.footprint().minZ()+24);
    }
}
