package com.huntersandgates.transport.service;

import com.huntersandgates.HuntersGates;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.Connection;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Connection-local ownership of the optional modern native clock; no server or native fleet is read from this thread. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class NativeTransportClientClock {
    private static final NativeTransportClock CLOCK=new NativeTransportClock();
    private static ClientLevel world;
    private NativeTransportClientClock(){}
    public static void receive(TransportNativeClockNetwork.Clock packet,Connection connection){
        var mc=Minecraft.getInstance();
        // A queued packet from a previous connection must not acquire this world's clock.
        if(mc.player==null||mc.level==null||mc.getConnection()==null||connection!=mc.getConnection().getConnection()
                ||!mc.level.dimension().location().equals(packet.dimension()))return;
        observeWorld(mc.level);CLOCK.observe(packet.session(),packet.nativeMillis(),System.nanoTime());
    }
    public static OptionalLong elapsed(){
        observeWorld(Minecraft.getInstance().level);return CLOCK.elapsed(System.nanoTime());
    }
    public static NativeTransportClock.Snapshot snapshot(){
        observeWorld(Minecraft.getInstance().level);return CLOCK.snapshot();
    }
    private static void observeWorld(ClientLevel next){if(world!=next){CLOCK.reset();TransportPassengerClient.reset();world=next;}}
    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event){CLOCK.reset();TransportPassengerClient.reset();world=null;}
}
