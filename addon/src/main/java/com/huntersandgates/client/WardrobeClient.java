package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.immersion.WardrobeLook;
import com.huntersandgates.immersion.WardrobeNetwork;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.solocraft.entity.HunterEntity;

/** Client-only transient cosmetics; packet must match the visible entity incarnation. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class WardrobeClient {
    private record Seen(WardrobeNetwork.Update update,long tick) {}
    private static final Map<UUID,Seen> LOOKS=new LinkedHashMap<>();
    private static ClientLevel world;
    private static long tick;
    private WardrobeClient(){}
    private static boolean currentWorld(){
        ClientLevel level=Minecraft.getInstance().level;
        if(level!=world){LOOKS.clear();world=level;}
        return world!=null;
    }
    public static void receive(WardrobeNetwork.Update update){
        if(!currentWorld())return;
        if(update.look().equals(WardrobeLook.NONE)){LOOKS.remove(update.entity());return;}
        if(LOOKS.size()>=2048&&!LOOKS.containsKey(update.entity()))
            LOOKS.remove(LOOKS.keySet().iterator().next());
        LOOKS.put(update.entity(),new Seen(update,tick));
    }
    public static WardrobeLook look(HunterEntity h){
        if(!currentWorld()||h.level()!=world)return WardrobeLook.NONE;
        Seen value=LOOKS.get(h.getUUID());
        return value!=null&&value.update().entityId()==h.getId()
                ?value.update().look():WardrobeLook.NONE;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!currentWorld())return;
        tick++;
        if(tick%20!=0)return;
        var it=LOOKS.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            Seen value=entry.getValue();
            var entity=world.getEntity(value.update().entityId());
            if(entity instanceof HunterEntity h&&h.getUUID().equals(entry.getKey()))
                entry.setValue(new Seen(value.update(),tick));
            else if(tick-value.tick()>100)it.remove();
        }
    }
}
