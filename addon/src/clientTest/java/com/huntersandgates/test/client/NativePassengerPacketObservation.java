package com.huntersandgates.test.client;

import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.tool.Utilities;

/** Bounded passive observation of actual native guard returns and rejections.
 * No packets, travel, tickets, actors, clocks or gameplay state are changed. */
public final class NativePassengerPacketObservation {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.modernAirBoardingDiagnostic");
    private static final ArrayList<Map<String,Object>> FIRST=new ArrayList<>();
    private static final ArrayDeque<Map<String,Object>> RECENT=new ArrayDeque<>(),REJECTIONS=new ArrayDeque<>();
    private static long packets,allowed,rejected,errors,rejectionEvents;
    private NativePassengerPacketObservation(){}
    public static synchronized void arm(){if(ENABLED){FIRST.clear();RECENT.clear();REJECTIONS.clear();packets=allowed=rejected=errors=rejectionEvents=0;}}
    public static synchronized void packet(ServerPlayer player,String content,boolean accepted){
        if(!ENABLED)return;
        try{
            packets++;if(accepted)allowed++;else rejected++;
            var row=new LinkedHashMap<String,Object>();row.put("sequence",packets);row.put("accepted",accepted);
            row.put("server_tick",player.serverLevel().getGameTime());row.put("player",player.getStringUUID());
            if(content!=null&&content.length()<=16384){var json=Utilities.parseJson(content);
                for(String key:List.of("sidingId","vehicleId"))if(json.has(key))row.put(key,json.get(key).getAsString());
                var riders=json.getAsJsonArray("ridingEntities");row.put("rider_count",riders==null?-1:riders.size());
            }else row.put("payload_shape","missing_or_oversize");
            var frozen=Map.copyOf(row);if(FIRST.size()<8)FIRST.add(frozen);if(RECENT.size()==16)RECENT.removeFirst();RECENT.addLast(frozen);
            if(packets<=8||!accepted&&rejected<=16)LogUtils.getLogger().info("HG_NATIVE_PASSENGER_PACKET {}",frozen);
        }catch(RuntimeException invalid){errors++;}
    }
    public static synchronized void rejection(ServerPlayer player,long vehicle,String reason){
        if(!ENABLED)return;
        try{
            rejectionEvents++;
            var text=reason==null?"null":reason.substring(0,Math.min(512,reason.length()));
            var row=Map.<String,Object>of("server_tick",player.serverLevel().getGameTime(),"player",player.getStringUUID(),"vehicle",Long.toString(vehicle),"reason",text);
            if(REJECTIONS.size()==32)REJECTIONS.removeFirst();REJECTIONS.addLast(row);
            if(rejectionEvents<=64)LogUtils.getLogger().info("HG_NATIVE_PASSENGER_REJECTION {}",row);
        }catch(RuntimeException invalid){errors++;}
    }
    public static synchronized Map<String,Object> snapshot(){
        if(!ENABLED)return Map.of();
        return Map.of("schema",1,"scope","READ_ONLY actual native MtrTicketGuard calls; no packet replay or admission", "packets",packets,"allowed",allowed,
                "rejected",rejected,"rejection_events",rejectionEvents,"observation_errors",errors,"first_packets",List.copyOf(FIRST),"recent_packets",List.copyOf(RECENT),"rejections",List.copyOf(REJECTIONS));
    }
}
