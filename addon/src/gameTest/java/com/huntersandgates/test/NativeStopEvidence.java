package com.huntersandgates.test;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Test-only read-only evidence callback. A generic finally/stopped event never proves a successful drain/save. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID)
public final class NativeStopEvidence {
    private record Pending(MinecraftServer server,Runnable evidence){}
    private static Pending pending;
    private NativeStopEvidence(){}
    public static synchronized void observe(MinecraftServer server,Runnable evidence){
        if(server==null||evidence==null||!server.isSameThread()||pending!=null)
            throw new IllegalStateException("Native stop evidence requires one exact live server-thread owner");
        pending=new Pending(server,evidence);
    }
    /** Called exclusively by the test mixin at successful native stopServer RETURN. Detach before observing files. */
    public static void completed(MinecraftServer server){
        Pending observation;
        synchronized(NativeStopEvidence.class){
            if(pending==null||pending.server()!=server)return;observation=pending;pending=null;
        }
        observation.evidence().run();
    }
    @SubscribeEvent public static synchronized void stopped(ServerStoppedEvent event){
        // This event also fires from a failed shutdown's finally. Drop the callback without executing it.
        if(pending!=null&&pending.server()==event.getServer())pending=null;
    }
}
