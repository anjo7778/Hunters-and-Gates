package com.huntersandgates.phone;

import com.huntersandgates.integration.NativeHunterAccess;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-owned preference; only a carried watch receives periodic personal readings. */
final class PhoneWatch {
    private static final WeakHashMap<ServerPlayer,Boolean> ACTIVE=new WeakHashMap<>();
    private PhoneWatch(){}
    static WatchVitals read(ServerPlayer player){
        int mana=-1;
        if(NativeHunterAccess.isAwakened(player)){
            double max=NativeHunterAccess.maxMana(player);
            if(max>0)mana=DeviceReadings.percent(NativeHunterAccess.mana(player),max);
        }
        return new WatchVitals(true,DeviceReadings.percent(player.getHealth(),player.getMaxHealth()),
                Math.clamp(player.getFoodData().getFoodLevel(),0,20),mana);
    }
    static void toggle(ServerPlayer player){
        boolean enabled=!(player.hasData(PhoneProfiles.WATCH_HUD)&&player.getData(PhoneProfiles.WATCH_HUD));
        player.setData(PhoneProfiles.WATCH_HUD,enabled);
        player.displayClientMessage(Component.literal(enabled?"Watch HUD enabled while carried.":"Watch HUD disabled."),true);
        tick(player);
    }
    static void tick(ServerPlayer player){
        if(!PhoneNetwork.connected(player)||!player.connection.hasChannel(PhoneNetwork.WatchUpdate.TYPE))return;
        boolean carried=false;
        if(player.isAlive()&&!player.isRemoved()&&!player.isSpectator()&&player.hasData(PhoneProfiles.WATCH_HUD)&&player.getData(PhoneProfiles.WATCH_HUD)){
            var inv=player.getInventory();
            for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(PhoneItems.SMARTWATCH.get())){carried=true;break;}
        }
        if(carried){
            ACTIVE.put(player,true);
            PacketDistributor.sendToPlayer(player,new PhoneNetwork.WatchUpdate(read(player)));
        }else if(ACTIVE.remove(player)!=null)
            PacketDistributor.sendToPlayer(player,new PhoneNetwork.WatchUpdate(WatchVitals.off()));
    }
}
