package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Current native body samples and joint color arbitration. Never subscribes to
 * hurt cancellation, never moves a target and never grants invulnerability.
 * Both opposing conditional colors touching the same original physical body
 * in this tick suppress each other, including independently paid sources. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedBoneContacts {
    private static final IdentityHashMap<RangedBoneController,Set<LivingEntity>> SOURCES=new IdentityHashMap<>();
    private record Sample(int tick,Vec3 position){}
    private static final IdentityHashMap<LivingEntity,Sample> SAMPLES=new IdentityHashMap<>();
    private RangedBoneContacts(){}
    static boolean join(RangedBoneController source,Collection<LivingEntity> bodies){
        if(source==null||!source.fundedActive()||!source.leaseValid()||SOURCES.size()>=256||bodies.size()>128||SOURCES.containsKey(source))return false;
        var watched=Collections.newSetFromMap(new IdentityHashMap<LivingEntity,Boolean>());
        watched.addAll(bodies);
        long added=watched.stream().filter(b->!SAMPLES.containsKey(b)).count();
        if(SAMPLES.size()+added>4096)return false;
        SOURCES.put(source,watched);for(var b:watched)SAMPLES.putIfAbsent(b,new Sample(source.level().getServer().getTickCount(),b.position()));
        return true;
    }
    static boolean watch(RangedBoneController source,LivingEntity body){
        var watched=SOURCES.get(source);if(watched==null||body==null||body.level()!=source.level())return false;
        if(watched.contains(body))return true;
        if(watched.size()>=128||!SAMPLES.containsKey(body)&&SAMPLES.size()>=4096)return false;
        watched.add(body);SAMPLES.putIfAbsent(body,new Sample(source.level().getServer().getTickCount(),body.position()));return true;
    }
    static void removed(RangedBoneController source){SOURCES.remove(source);}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();int tick=server.getTickCount();
        var sources=List.copyOf(SOURCES.keySet()).stream().filter(s->s.level().getServer()==server).toList();
        var masks=new IdentityHashMap<LivingEntity,Integer>();
        // Build the entire joint spatial condition before submitting any hit.
        for(var source:sources){
            if(!source.fundedActive()||!source.leaseValid()){source.discard();continue;}
            for(var contact:source.contacts())if(source.current(contact))
                masks.merge(contact.body(),1<<contact.bone().color().ordinal(),(a,b)->a|b);
        }
        for(var source:sources){
            var motion=new IdentityHashMap<LivingEntity,Double>();
            for(var contact:source.contacts()){
                var body=contact.body();var before=SAMPLES.get(body);
                motion.put(body,before!=null&&before.tick()==tick-1?before.position().distanceToSqr(body.position()):Double.NaN);
            }
            source.deliver(motion,masks,tick);
        }
        var retained=Collections.newSetFromMap(new IdentityHashMap<LivingEntity,Boolean>());
        for(var entry:List.copyOf(SOURCES.entrySet())){
            if(entry.getKey().isRemoved()||!entry.getKey().leaseValid()){SOURCES.remove(entry.getKey());continue;}
            retained.addAll(entry.getValue());
        }
        SAMPLES.keySet().removeIf(b->!retained.contains(b));
        for(var body:retained)if(body.level().getServer()==server)SAMPLES.put(body,new Sample(tick,body.position()));
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        SOURCES.keySet().removeIf(s->s.level().getServer()==event.getServer());SAMPLES.keySet().removeIf(b->b.level().getServer()==event.getServer());
    }
}
