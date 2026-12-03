package com.huntersandgates.families.sans;

import java.util.*;
import net.minecraft.world.phys.Vec3;

/** Advance one original projectile tick through an already authorized finite
 * trace. Visible movement retains native speed; instantaneous gaps spend the
 * projectile's remaining path. This helper cannot create a route or an attack. */
public final class SansCorridorProjectile {
    public record Advance(List<SansCorridorGeometry.Segment> segments,Vec3 end,Vec3 direction,double consumed,List<UUID> crossed,boolean ended){
        public Advance {segments=List.copyOf(segments);crossed=List.copyOf(crossed);}
    }
    private SansCorridorProjectile() {}
    public static Advance advance(SansCorridorGeometry.Trace route,Vec3 originalDirection,double motion,double remaining){
        if(route==null||route.segments().isEmpty()||route.segments().size()>3||route.transitions().size()>2
                ||originalDirection==null||!Double.isFinite(originalDirection.lengthSqr())||originalDirection.lengthSqr()<.5
                ||!Double.isFinite(motion)||motion<=0||!Double.isFinite(remaining)||remaining<=0||remaining>1024)
            throw new IllegalArgumentException("Unbounded projectile advance");
        var segments=new ArrayList<SansCorridorGeometry.Segment>();var crossed=new ArrayList<UUID>();
        Vec3 position=route.segments().getFirst().start(),direction=originalDirection.normalize();double moved=0,spent=0;
        for(int i=0;i<route.segments().size();i++){
            var segment=route.segments().get(i);double length=segment.length();
            if(length>.000001)direction=segment.end().subtract(segment.start()).normalize();
            double travel=Math.max(0,Math.min(length,Math.min(motion-moved,remaining-spent)));
            Vec3 end=segment.start().add(direction.scale(travel));
            if(travel>.000001)segments.add(new SansCorridorGeometry.Segment(segment.start(),end));
            moved+=travel;spent+=travel;position=end;
            if(travel+.000001<length)return new Advance(segments,position,direction,spent,crossed,spent>=remaining-.000001);
            if(i<route.transitions().size()){
                Vec3 exit=i+1<route.segments().size()?route.segments().get(i+1).start():route.end();
                double gap=position.distanceTo(exit);
                if(gap>remaining-spent+.000001)return new Advance(segments,position,direction,spent,crossed,true);
                spent+=gap;position=exit;crossed.add(route.transitions().get(i));
                direction=i+1<route.segments().size()&&route.segments().get(i+1).length()>.000001
                        ?route.segments().get(i+1).end().subtract(exit).normalize():route.direction();
                if(spent>=remaining-.000001||moved>=motion-.000001)return new Advance(segments,position,direction,spent,crossed,spent>=remaining-.000001);
            }else return new Advance(segments,position,direction,spent,crossed,moved<motion-.000001||spent>=remaining-.000001);
        }
        return new Advance(segments,position,direction,spent,crossed,true);
    }
}
