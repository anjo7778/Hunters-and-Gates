package com.huntersandgates.society.raid;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Fair bounded scheduling of gates already enumerated by the actual native runtime. */
public final class NativeRaidObservationBudget {
    private record Cursor(long tick,UUID last) {}
    private static final Map<ServerLevel,Cursor> GUILDS=new WeakHashMap<>();
    private static final Map<ServerLevel,Cursor> INDEPENDENT=new WeakHashMap<>();
    private NativeRaidObservationBudget(){}

    /** Same-level server-thread only; no chunks or extra entity scans, and no strong world references. */
    public static synchronized List<Entity> select(ServerLevel level,List<Entity> loaded,boolean independent){
        if(level==null||loaded==null||!level.getServer().isSameThread())return List.of();
        long now=level.getGameTime();if(now<0)return List.of();
        var cursors=independent?INDEPENDENT:GUILDS;
        var previous=cursors.get(level);
        if(previous!=null&&previous.tick()==now)return List.of();
        UUID last=previous==null||now<previous.tick()?null:previous.last();
        var chosen=RaidObservationRotation.select(loaded,last,independent?5:3,Entity::getUUID,
                gate->gate.level()==level&&!gate.isRemoved()&&level.getEntity(gate.getUUID())==gate
                        &&(independent?NativeAbstractIndependentRaid.tracksForecast(gate):NativeAbstractGuildRaid.tracksForecast(gate)));
        cursors.put(level,new Cursor(now,chosen.isEmpty()?last:chosen.getLast().getUUID()));
        return chosen;
    }
}
