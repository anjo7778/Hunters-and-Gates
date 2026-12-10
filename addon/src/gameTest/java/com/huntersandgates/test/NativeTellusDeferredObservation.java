package com.huntersandgates.test;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;

/** Bounded, inactive-by-default test observation, with no tick driver or terrain writes. */
public final class NativeTellusDeferredObservation {
    private static final Map<ServerLevel,Sample> samples=new IdentityHashMap<>();
    private static final class Sample {
        final Object owner;int calls,duplicates,wrongOwner,lastTick=-1,firstTick=-1;
        Sample(Object owner){this.owner=owner;}
    }
    private NativeTellusDeferredObservation(){}
    public static void begin(ServerLevel level,Object owner){
        if(!level.getServer().isSameThread()||samples.size()>=2||samples.putIfAbsent(level,new Sample(owner))!=null)
            throw new IllegalStateException("Only two independent exact native level observations are admitted");
    }
    public static void observe(ServerLevel level,Object owner){
        var sample=samples.get(level);if(sample==null)return;
        int tick=level.getServer().getTickCount();
        if(sample.owner!=owner)sample.wrongOwner++;
        if(sample.lastTick>=tick)sample.duplicates++;
        if(sample.firstTick<0)sample.firstTick=tick;
        sample.lastTick=tick;sample.calls++;
    }
    public static Map<String,Object> snapshot(ServerLevel level){
        var sample=samples.get(level);if(sample==null)throw new IllegalStateException("No registered level observation");
        var out=new LinkedHashMap<String,Object>();out.put("calls",sample.calls);out.put("duplicates",sample.duplicates);
        out.put("wrong_owner",sample.wrongOwner);out.put("first_server_tick",sample.firstTick);out.put("last_server_tick",sample.lastTick);
        return out;
    }
    public static void close(ServerLevel level){samples.remove(level);}
}
