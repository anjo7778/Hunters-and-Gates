package com.huntersandgates.society.raid;

import java.io.*;
import java.util.*;
import static com.huntersandgates.society.raid.RaidInstanceScope.Point;

/** A bounded chronological, loop-erased trail of observed positions. Not a pathfinder or exit permit. */
public final class RaidTraversalTrail {
    public static final int MAX_POINTS=256, MAX_GAP=5, MAX_BYTES=16+12*MAX_POINTS;
    private static final int VERSION=1;
    public enum Mode { CONNECTED, GAP, CAPACITY }
    public record State(long tick,Mode mode,List<Point> points){
        public State{
            Objects.requireNonNull(mode);points=List.copyOf(points);
            if(tick<0||points.isEmpty()||points.size()>MAX_POINTS
                    ||mode==Mode.CAPACITY&&points.size()!=MAX_POINTS)throw invalid();
            var seen=new HashSet<Point>();Point previous=null;
            for(var point:points){
                if(!seen.add(point)||previous!=null&&!adjacent(previous,point))throw invalid();
                previous=point;
            }
        }
        public Point last(){return points.getLast();}
    }
    private RaidTraversalTrail(){}
    public static State start(Point actualEntry,long tick){return new State(tick,Mode.CONNECTED,List.of(actualEntry));}
    private static boolean adjacent(Point a,Point b){
        return !a.equals(b)&&Math.abs((long)a.x()-b.x())<=1&&Math.abs((long)a.y()-b.y())<=1
                &&Math.abs((long)a.z()-b.z())<=1;
    }
    /** Only a later actual sample can extend or reconnect. Never interpolate an unobserved point. */
    public static State observe(State old,Point actual,long now){
        Objects.requireNonNull(old);Objects.requireNonNull(actual);
        if(now<=old.tick())return old;
        int known=old.points().indexOf(actual);
        if(known>=0)return new State(now,Mode.CONNECTED,old.points().subList(0,known+1));
        if(old.mode()!=Mode.CONNECTED||now-old.tick()>MAX_GAP||!adjacent(old.last(),actual))
            return new State(now,Mode.GAP,old.points());
        if(old.points().size()==MAX_POINTS)return new State(now,Mode.CAPACITY,old.points());
        var next=new ArrayList<>(old.points());next.add(actual);
        return new State(now,Mode.CONNECTED,next);
    }
    /** Only return past observed waypoints when still standing on the fresh end of this trail. */
    public static List<Point> backtrack(State state,Point actual,long now,int limit){
        return state==null?List.of():backtrackTo(state,actual,state.points().getFirst(),now,limit);
    }
    /** No path beyond already observed points; the caller still owns native exit permission. */
    public static List<Point> backtrackTo(State state,Point actual,Point destination,long now,int limit){
        if(state==null||actual==null||destination==null||limit<1||limit>16||state.mode()!=Mode.CONNECTED
                ||!actual.equals(state.last())||now<state.tick()||now-state.tick()>MAX_GAP)return List.of();
        int goal=state.points().indexOf(destination);if(goal<0)return List.of();
        var result=new ArrayList<Point>();
        for(int i=state.points().size()-2;i>=goal&&result.size()<limit;i--)result.add(state.points().get(i));
        return List.copyOf(result);
    }
    public static byte[] save(State state){
        try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)){
            out.writeInt(VERSION);out.writeLong(state.tick());out.writeByte(state.mode().ordinal());out.writeShort(state.points().size());
            for(var point:state.points()){out.writeInt(point.x());out.writeInt(point.y());out.writeInt(point.z());}
            out.flush();return bytes.toByteArray();
        }catch(IOException impossible){throw new UncheckedIOException(impossible);}
    }
    public static State load(byte[] bytes){
        if(bytes==null||bytes.length>MAX_BYTES)throw invalid();
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(in.readInt()!=VERSION)throw invalid();long tick=in.readLong();int mode=in.readUnsignedByte(),n=in.readUnsignedShort();
            if(mode>=Mode.values().length||n<1||n>MAX_POINTS||in.available()!=12*n)throw invalid();
            var points=new ArrayList<Point>();for(int i=0;i<n;i++)points.add(new Point(in.readInt(),in.readInt(),in.readInt()));
            return new State(tick,Mode.values()[mode],points);
        }catch(IOException malformed){throw invalid();}
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid observed raid trail");}
}
