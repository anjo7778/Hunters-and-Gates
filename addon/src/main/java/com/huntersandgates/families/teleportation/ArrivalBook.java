package com.huntersandgates.families.teleportation;

import java.util.*;

/** Three immutable arrival poses and once-only admissions; no health, items, rewards or world snapshots. */
public final class ArrivalBook {
    public record Pose(double x,double y,double z,float yaw,float pitch) {
        public Pose {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Float.isFinite(yaw)||!Float.isFinite(pitch)||Math.abs(pitch)>90)
                throw new IllegalArgumentException("Non-finite arrival pose");
            yaw=(float)Math.IEEEremainder(yaw,360);
        }
        public double distanceSquared(Pose other) { return Math.pow(x-other.x,2)+Math.pow(y-other.y,2)+Math.pow(z-other.z,2); }
    }
    private final List<Pose> frames;
    private final Set<Integer> unavailable=new HashSet<>(),consumed=new HashSet<>();
    public ArrivalBook(List<Pose> frames) {
        if(frames==null||frames.isEmpty()||frames.size()>3||new HashSet<>(frames).size()!=frames.size()) throw new IllegalArgumentException("Invalid arrival allocation");
        this.frames=List.copyOf(frames);
        for(var frame:frames) if(frame.distanceSquared(frames.getFirst())>24*24) throw new IllegalArgumentException("Unbounded arrival frame");
    }
    public List<Pose> frames() { return frames; }
    public boolean available(int index) { return index>=0&&index<frames.size()&&!unavailable.contains(index)&&!consumed.contains(index); }
    public boolean consume(int index) { if(!available(index)) return false; consumed.add(index); return true; }
    public boolean invalidate(int index) { if(!available(index)) return false; unavailable.add(index); return true; }
    public boolean consumed(int index) { return consumed.contains(index); }
    /** Exact next unused slot, with no search for another destination after a native veto. */
    public int next(Pose current) {
        for(int i=1;i<frames.size();i++) if(!consumed(i))
            return available(i)&&frames.get(i).distanceSquared(current)>=4?i:-1;
        return available(0)&&frames.getFirst().distanceSquared(current)>=4?0:-1;
    }
}
