package com.huntersandgates.families.sans.ranged;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Transient work throttling shared across ranged owners, sources and worlds.
 * Units are conservative query/trace estimates, not milliseconds or payment.
 * No deferred backlog or saved work credit. Native profiling still determines
 * final tuning; this does not replace real timing or other families' guards. */
final class RangedWorldWorkBudget {
    private static final int GLOBAL=65_536,REGIONAL=16_384,OWNER=4_096,MAX_REGIONS=4_096;
    private record Region(ResourceKey<Level> world,int x,int z) {}
    private static final class Frame {
        final int tick;
        int total;
        final Map<UUID,Integer> owners=new HashMap<>();
        final Map<Region,Integer> regions=new HashMap<>();
        Frame(int tick){this.tick=tick;}
    }
    private static final Map<MinecraftServer,Frame> FRAMES=Collections.synchronizedMap(new WeakHashMap<>());
    private RangedWorldWorkBudget(){}
    static int observedOwnerUse(LivingEntity owner){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return 0;
        var frame=FRAMES.get(level.getServer());return frame==null||frame.tick!=level.getServer().getTickCount()?0:frame.owners.getOrDefault(owner.getUUID(),0);
    }
    private static boolean finite(AABB box){
        return box!=null&&Double.isFinite(box.minX)&&Double.isFinite(box.minY)&&Double.isFinite(box.minZ)
                &&Double.isFinite(box.maxX)&&Double.isFinite(box.maxY)&&Double.isFinite(box.maxZ)
                &&box.minX<=box.maxX&&box.minY<=box.maxY&&box.minZ<=box.maxZ
                &&Math.abs(box.minX)<=30_000_000&&Math.abs(box.maxX)<=30_000_000
                &&Math.abs(box.minZ)<=30_000_000&&Math.abs(box.maxZ)<=30_000_000
                // 128-block reach plus the native owner's body, bounded to16.
                &&box.maxX-box.minX<=272&&box.maxY-box.minY<=272&&box.maxZ-box.minZ<=272;
    }
    static boolean tryUse(LivingEntity actor,AABB bounds,int units){
        if(actor==null||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||units<1||units>OWNER||!finite(bounds))return false;
        var server=level.getServer();Frame frame;
        synchronized(FRAMES){
            frame=FRAMES.get(server);
            // Native server tick count, rather than mutable dimension game time.
            if(frame==null||frame.tick!=server.getTickCount()){
                frame=new Frame(server.getTickCount());FRAMES.put(server,frame);
            }
        }
        int owned=frame.owners.getOrDefault(actor.getUUID(),0);
        if(frame.total>GLOBAL-units||owned>OWNER-units)return false;
        int minX=(int)Math.floor(bounds.minX/64),maxX=(int)Math.floor(bounds.maxX/64);
        int minZ=(int)Math.floor(bounds.minZ/64),maxZ=(int)Math.floor(bounds.maxZ/64);
        // Every crossed region pays the full estimate. A large ray cannot use
        // its origin region to evade congestion at the target or in between.
        int newRegions=0;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            var region=new Region(level.dimension(),x,z);var prior=frame.regions.get(region);
            if(prior==null)newRegions++;
            else if(prior>REGIONAL-units)return false;
        }
        if(frame.regions.size()>MAX_REGIONS-newRegions)return false;
        frame.total+=units;frame.owners.put(actor.getUUID(),owned+units);
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            frame.regions.merge(new Region(level.dimension(),x,z),units,Integer::sum);
        return true;
    }
}
