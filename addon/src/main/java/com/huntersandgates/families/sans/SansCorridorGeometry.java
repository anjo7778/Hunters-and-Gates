package com.huntersandgates.families.sans;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;

/** Pure finite path planning. A geometric pair is not permission to move or damage an entity. */
public final class SansCorridorGeometry {
    public static final double HALF_WIDTH=2, HEIGHT=4;
    public record Endpoint(Vec3 feet,Vec3 normal) {
        public Endpoint {
            if(!finite(feet)||!finite(normal)||Math.abs(normal.y)>.00001||Math.abs(normal.lengthSqr()-1)>.00001)
                throw new IllegalArgumentException("A corridor needs a finite horizontal aperture");
        }
        public Vec3 center(){return feet.add(0,HEIGHT/2,0);}
        public Vec3 right(){return new Vec3(-normal.z,0,normal.x);}
    }
    public record Pair(UUID identity,Endpoint first,Endpoint second) {}
    public record Segment(Vec3 start,Vec3 end) {public double length(){return start.distanceTo(end);}}
    public record Trace(List<Segment> segments,Vec3 end,Vec3 direction,double consumed,Set<UUID> pairs,List<UUID> transitions) {
        public Trace {segments=List.copyOf(segments);pairs=Set.copyOf(pairs);transitions=List.copyOf(transitions);}
    }
    private record Crossing(Pair pair,Endpoint entry,Endpoint exit,double along,Vec3 point) {}
    private SansCorridorGeometry() {}
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.lengthSqr());}
    public static double crossing(Endpoint endpoint,Vec3 start,Vec3 direction,double length,double radius){
        if(endpoint==null||!finite(start)||!finite(direction)||!Double.isFinite(length)||length<=0
                ||!Double.isFinite(radius)||radius<0||radius>=HALF_WIDTH)return -1;
        double front=start.subtract(endpoint.center()).dot(endpoint.normal()),speed=direction.dot(endpoint.normal());
        if(front<=.00001||speed>=-.00001)return -1;
        double along=-front/speed;if(along<0||along>length)return -1;
        Vec3 offset=start.add(direction.scale(along)).subtract(endpoint.center());
        return Math.abs(offset.dot(endpoint.right()))<=HALF_WIDTH-radius&&Math.abs(offset.y)<=HEIGHT/2-radius?along:-1;
    }
    public static Vec3 rotate(Vec3 direction,Endpoint entry,Endpoint exit){
        return exit.normal().scale(-direction.dot(entry.normal())).add(exit.right().scale(direction.dot(entry.right())))
                .add(0,direction.y,0).normalize();
    }
    public static Vec3 exitPoint(Vec3 entrance,Endpoint entry,Endpoint exit){
        Vec3 offset=entrance.subtract(entry.center());
        return exit.center().add(exit.right().scale(offset.dot(entry.right()))).add(0,offset.y,0).add(exit.normal().scale(.04));
    }
    /** At most two distinct transitions; the spatial gap consumes the original path budget. */
    public static Trace trace(Vec3 origin,Vec3 direction,double range,double radius,List<Pair> pairs,Set<UUID> used,
                              BiFunction<Vec3,Vec3,Vec3> clip,Predicate<Vec3> clearExit){
        if(!finite(origin)||!finite(direction)||direction.lengthSqr()<.5||!Double.isFinite(range)||range<=0||range>1024
                ||pairs==null||pairs.size()>2||used==null||used.size()>2||clip==null||clearExit==null)
            throw new IllegalArgumentException("Unbounded corridor path");
        Vec3 start=origin,aim=direction.normalize();double remaining=range,spent=0;
        var visited=new HashSet<>(used);var segments=new ArrayList<Segment>();var transitions=new ArrayList<UUID>();
        for(int leg=0;leg<3;leg++){
            Vec3 blocked=clip.apply(start,start.add(aim.scale(remaining)));
            double clearLength=start.distanceTo(blocked);Crossing first=null;
            if(visited.size()<2)for(var pair:pairs)if(!visited.contains(pair.identity()))for(boolean reverse:new boolean[]{false,true}){
                var entry=reverse?pair.second():pair.first();var exit=reverse?pair.first():pair.second();
                double along=crossing(entry,start,aim,clearLength,radius);
                if(along>=0&&(first==null||along<first.along()))first=new Crossing(pair,entry,exit,along,start.add(aim.scale(along)));
            }
            if(first==null){segments.add(new Segment(start,blocked));spent+=clearLength;return new Trace(segments,blocked,aim,spent,visited,transitions);}
            Vec3 exit=exitPoint(first.point(),first.entry(),first.exit());double gap=first.point().distanceTo(exit);
            if(first.along()+gap>remaining||!clearExit.test(exit)){
                // An unavailable transition does not create a remote ray or erase the original straight path.
                segments.add(new Segment(start,blocked));spent+=clearLength;return new Trace(segments,blocked,aim,spent,visited,transitions);
            }
            segments.add(new Segment(start,first.point()));spent+=first.along()+gap;remaining-=first.along()+gap;
            visited.add(first.pair().identity());transitions.add(first.pair().identity());aim=rotate(aim,first.entry(),first.exit());start=exit;
            if(remaining<=.00001)return new Trace(segments,start,aim,spent,visited,transitions);
        }
        return new Trace(segments,start,aim,spent,visited,transitions);
    }
}
