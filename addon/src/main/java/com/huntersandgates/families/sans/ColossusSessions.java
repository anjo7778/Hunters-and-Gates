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
        Session(ServerPlayer owner,ColossusNativeRuntime runtime){generation=PowerCombat.castSession(owner);this.runtime=runtime;}
    }
    private ColossusSessions(){}
    private static boolean valid(ServerPlayer owner,Session s){
        return owner.isAlive()&&!owner.isRemoved()&&!owner.isSpectator()&&PowerCombat.isCurrentSession(owner,s.generation);
    }
    static boolean canAdmit(ServerPlayer owner){
        Session s=ACTIVE.get(owner);
        return ColossusRecoveryStore.read(owner).isPresent()&&ColossusRecoveryStore.settings(owner).isPresent()
                &&(s==null||valid(owner,s)&&s.anchor==null);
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
    static Optional<ColossusLeaseAnchor> current(ServerPlayer owner){
        Session session=ACTIVE.get(owner);
        return session!=null&&valid(owner,session)&&session.anchor!=null&&!session.anchor.isRemoved()&&session.anchor.leaseValid()
                ?Optional.of(session.anchor):Optional.empty();
    }
    static float health(ServerPlayer owner){return ColossusRecoveryStore.health(owner);}
    static void rememberHealth(ServerPlayer owner,ColossusLeaseAnchor source,float value){
        Session s=ACTIVE.get(owner);
        if(s!=null&&s.anchor==source&&Float.isFinite(value))ColossusRecoveryStore.observe(owner,Math.max(0,Math.min(1,value)));
    }
    static boolean reconstructed(ServerPlayer owner,ColossusLeaseAnchor source){
        Session s=ACTIVE.get(owner);return s!=null&&s.anchor==source&&valid(owner,s)&&ColossusRecoveryStore.reconstructed(owner);
    }
    static void release(ServerPlayer owner,ColossusLeaseAnchor anchor){
        Session s=ACTIVE.get(owner);if(s==null||s.anchor!=anchor)return;
        s.anchor=null;s.runtime.forget(anchor.getUUID());
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var owner:List.copyOf(ACTIVE.keySet())){
            Session s=ACTIVE.get(owner);
            if(s!=null&&owner.getServer()==event.getServer()&&!valid(owner,s)){s.runtime.close();ACTIVE.remove(owner);}
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){
        for(var owner:List.copyOf(ACTIVE.keySet()))if(owner.getServer()==event.getServer()){
            Session s=ACTIVE.get(owner);if(s!=null){s.runtime.close();ACTIVE.remove(owner);}
        }
    }
}
