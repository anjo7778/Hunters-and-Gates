package com.huntersandgates.transport.service;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.transport.service.mixin.MtrClientRidingAccessor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class TransportPassengerClient {
    private static final NativeMountRevocation REJECTIONS=new NativeMountRevocation();
    private TransportPassengerClient(){}
    public static boolean mountBlocked(long id){return REJECTIONS.blocks(id,System.nanoTime());}
    public static void reset(){REJECTIONS.reset();}
    private static void leave(long id,boolean rejected){
        boolean matching=org.mtr.client.VehicleRidingMovement.isRiding(id);
        boolean unmounted=org.mtr.client.VehicleRidingMovement.isRiding(0);
        // An old rejection may not clear another current native passenger.
        if(!matching&&!unmounted)return;
        if(rejected)REJECTIONS.reject(id,System.nanoTime());
        if(matching)MtrClientRidingAccessor.huntersgates$stopRiding();
        if(org.mtr.client.VehicleRidingMovement.isRiding(0)){
            // stopRiding clears IDs, but its end-of-tick position replay is
            // independent. Remove only this now-unmounted native replay.
            org.mtr.MTRClient.scheduleMovePlayer(null);
        }
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        if(ModList.get().isLoaded("mtr"))TransportNativeClockNetwork.receiver(NativeTransportClientClock::receive);
        if(ModList.get().isLoaded("mtr")){
            TransportPassengerNetwork.receiver(id->leave(id,false));
            TransportPassengerNetwork.rejectionReceiver((packet,connection)->{
                var mc=net.minecraft.client.Minecraft.getInstance();
                if(mc.player!=null&&mc.level!=null&&mc.getConnection()!=null
                        &&mc.getConnection().getConnection()==connection
                        &&mc.level.dimension().location().equals(packet.dimension()))leave(packet.vehicle(),true);
            });
        }
    }
}
