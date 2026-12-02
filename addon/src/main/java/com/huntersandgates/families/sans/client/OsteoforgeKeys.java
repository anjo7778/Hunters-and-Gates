package com.huntersandgates.families.sans.client;

import com.huntersandgates.families.sans.OsteoforgeManifestation;
import com.huntersandgates.HuntersGates;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/** Unbound by default to avoid conflicts with the native skill pages or WoM stance keys. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class OsteoforgeKeys {
    private static final KeyMapping CYCLE=new KeyMapping("key.huntersgates.osteoforge_cycle",GLFW.GLFW_KEY_UNKNOWN,"key.categories.huntersgates.osteoforge");
    private static final KeyMapping DISMISS=new KeyMapping("key.huntersgates.osteoforge_dismiss",GLFW.GLFW_KEY_UNKNOWN,"key.categories.huntersgates.osteoforge");
    private OsteoforgeKeys(){}
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){e.register(CYCLE);e.register(DISMISS);}
    public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();boolean cycle=false,dismiss=false;
        while(CYCLE.consumeClick())cycle=true;while(DISMISS.consumeClick())dismiss=true;
        if(mc.player==null||mc.screen!=null||!cycle&&!dismiss)return;
        String action=dismiss?"dismiss":"cycle";
        OsteoforgeManifestation.request(mc.player.getMainHandItem()).filter(r->r.owner().equals(mc.player.getUUID())).ifPresent(r->
            mc.player.connection.sendCommand("hunterosteoforge "+action+" "+r.source()+" "+r.generation()));
    }
}
