package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One native scheduler per owner cast session, including ordinary dismissal/replacement. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class ColossusSessions {
    private static final Map<ServerPlayer,Session> ACTIVE=new IdentityHashMap<>();
    private static final class Session {
        final UUID generation;
        final ColossusNativeRuntime runtime;
        ColossusLeaseAnchor anchor;
        float health=1;
        Session(ServerPlayer owner,ColossusNativeRuntime runtime){generation=PowerCombat.castSession(owner);this.runtime=runtime;}
    }
    private ColossusSessions(){}
    private static boolean valid(ServerPlayer owner,Session s){
        return owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()&&PowerCombat.isCurrentSession(owner,s.generation);
    }
    static boolean canAdmit(ServerPlayer owner){
        Session s=ACTIVE.get(owner);
        // A defeated dragon cannot be resummoned in the same session until an earned recovery path is implemented.
        return s==null||valid(owner,s)&&s.anchor==null&&s.health>0;
    }
    static Optional<ColossusNativeRuntime> admit(ServerPlayer owner,ColossusLeaseAnchor anchor){
        if(!canAdmit(owner))return Optional.empty();
        Session session=ACTIVE.get(owner);
        if(session==null){
            var runtime=ColossusNativeRuntime.open(owner,anchor,1);
            if(runtime.isEmpty())return Optional.empty();session=new Session(owner,runtime.get());ACTIVE.put(owner,session);
        }else if(!session.runtime.admit(anchor,1))return Optional.empty();
        session.anchor=anchor;return Optional.of(session.runtime);
    }
    static float health(ServerPlayer owner){Session s=ACTIVE.get(owner);return s==null?1:s.health;}
    static void rememberHealth(ServerPlayer owner,float value){
        Session s=ACTIVE.get(owner);if(s!=null&&Float.isFinite(value))s.health=Math.max(0,Math.min(1,value));
    }
    static void release(ServerPlayer owner,ColossusLeaseAnchor anchor){
        Session s=ACTIVE.get(owner);if(s==null||s.anchor!=anchor)return;
        s.anchor=null;s.runtime.forget(anchor.getUUID());
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var owner:List.copyOf(ACTIVE.keySet())){
            Session s=ACTIVE.get(owner);
            if(s!=null&&owner.getServer()==event.getServer()&&!valid(owner,s)){ACTIVE.remove(owner);s.runtime.close();}
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){
        for(var owner:List.copyOf(ACTIVE.keySet()))if(owner.getServer()==event.getServer()){
            Session s=ACTIVE.remove(owner);if(s!=null)s.runtime.close();
        }
    }
}
