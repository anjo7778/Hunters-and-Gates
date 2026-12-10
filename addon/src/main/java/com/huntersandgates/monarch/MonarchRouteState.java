package com.huntersandgates.monarch;

import com.huntersandgates.society.NativeMonarchState.Waypoint;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Bounded player-owned endpoints in the existing native attachment lifecycle. */
public record MonarchRouteState(UUID owner,int selected,long revision,List<Waypoint> waypoints) {
    public MonarchRouteState {
        if(owner==null||owner.equals(new UUID(0,0))||selected<0||selected>=4||revision<0||waypoints==null||waypoints.size()>4)
            throw new IllegalArgumentException("Invalid owned route state");
        waypoints=List.copyOf(waypoints);var slots=new HashSet<Integer>();
        for(var point:waypoints)if(!slots.add(point.slot()))throw new IllegalArgumentException("Duplicate route slot");
    }
    public static MonarchRouteState empty(UUID owner){return new MonarchRouteState(owner,0,0,List.of());}
    public MonarchRouteState select(int slot){
        if(slot<0||slot>=4)throw new IllegalArgumentException("Route slot must be 1 to 4");
        return slot==selected?this:new MonarchRouteState(owner,slot,nextRevision(),waypoints);
    }
    public MonarchRouteState place(Waypoint point){
        var next=new ArrayList<>(waypoints);next.removeIf(p->p.slot()==point.slot());next.add(point);
        next.sort(java.util.Comparator.comparingInt(Waypoint::slot));
        return new MonarchRouteState(owner,selected,nextRevision(),next);
    }
    private long nextRevision(){if(revision==Long.MAX_VALUE)throw new IllegalStateException("Saved route revision is exhausted and preserved");return revision+1;}
    public CompoundTag encode(){
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("owner",owner);tag.putInt("selected",selected);tag.putLong("revision",revision);
        var list=new ListTag();for(var point:waypoints){var entry=new CompoundTag();entry.putInt("slot",point.slot());entry.putString("dimension",point.dimension());
            entry.putDouble("x",point.x());entry.putDouble("y",point.y());entry.putDouble("z",point.z());entry.putLong("recorded_tick",point.recordedTick());list.add(entry);}
        tag.put("waypoints",list);return tag;
    }
    public static MonarchRouteState decode(CompoundTag tag){
        if(tag==null||!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1||!tag.hasUUID("owner")
                ||!tag.contains("selected",Tag.TAG_INT)||!tag.contains("revision",Tag.TAG_LONG)||!tag.contains("waypoints",Tag.TAG_LIST))
            throw new IllegalArgumentException("Unsupported saved route state");
        var raw=tag.get("waypoints");
        if(!(raw instanceof ListTag list)||list.size()>4||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid saved route list");
        var points=new ArrayList<Waypoint>();for(var value:list){var p=(CompoundTag)value;
            if(!p.contains("slot",Tag.TAG_INT)||!p.contains("dimension",Tag.TAG_STRING)||!p.contains("x",Tag.TAG_DOUBLE)
                    ||!p.contains("y",Tag.TAG_DOUBLE)||!p.contains("z",Tag.TAG_DOUBLE)||!p.contains("recorded_tick",Tag.TAG_LONG))
                throw new IllegalArgumentException("Invalid saved route point");
            points.add(new Waypoint(p.getInt("slot"),p.getString("dimension"),p.getDouble("x"),p.getDouble("y"),p.getDouble("z"),p.getLong("recorded_tick")));
        }
        return new MonarchRouteState(tag.getUUID("owner"),tag.getInt("selected"),tag.getLong("revision"),points);
    }
}
