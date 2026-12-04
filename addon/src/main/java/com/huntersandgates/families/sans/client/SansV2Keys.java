package com.huntersandgates.families.sans.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.SansV2Powers;
import java.util.*;
import net.minecraft.client.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.lwjgl.glfw.GLFW;

/** Optional unassigned bindings. One manual request per frame; native input and payment remain authoritative. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class SansV2Keys {
    private static final List<KeyMapping> POWERS=Arrays.stream(SansV2Powers.values()).map(p->key(p.id())).toList();
    private static final KeyMapping NEXT=key("next_technique"),PREVIOUS=key("previous_technique");
    private static final List<KeyMapping> PRESETS=java.util.stream.IntStream.rangeClosed(1,4).mapToObj(i->key("preset_"+i)).toList();
    private static SansV2Powers focus=SansV2Powers.BONE_MANIPULATION;
    private SansV2Keys(){}
    private static KeyMapping key(String id){return new KeyMapping("key.huntersgates.sans_v2."+id,GLFW.GLFW_KEY_UNKNOWN,"key.categories.huntersgates.sans_v2");}
    private static boolean clicked(KeyMapping key){boolean value=false;while(key.consumeClick())value=true;return value;}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();boolean playable=mc.player!=null&&mc.level!=null&&mc.screen==null&&mc.isWindowActive();
        String command=null;
        for(int i=0;i<POWERS.size();i++)if(clicked(POWERS.get(i))&&command==null){focus=SansV2Powers.values()[i];command="huntersans power "+focus.id()+" cast";}
        if(clicked(NEXT)&&command==null)command="huntersans power "+focus.id()+" next";
        if(clicked(PREVIOUS)&&command==null)command="huntersans power "+focus.id()+" previous";
        for(int i=0;i<PRESETS.size();i++)if(clicked(PRESETS.get(i))&&command==null)command="huntersans preset load "+(i+1);
        if(playable&&command!=null)mc.player.connection.sendCommand(command);
    }
    @EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Registration {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){POWERS.forEach(e::register);e.register(NEXT);e.register(PREVIOUS);PRESETS.forEach(e::register);}
    }
}
