package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Unassigned defaults avoid conflicts with the existing SLR, Epic Fight and power keys. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ArtifactClientKeys {
    private static final String CATEGORY="key.categories.huntersgates.artifacts";
    private static final KeyMapping GUARDIAN=new KeyMapping("key.huntersgates.artifact.guardian",
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_UNKNOWN,CATEGORY);
    private static final KeyMapping REGENERATION=new KeyMapping("key.huntersgates.artifact.regeneration",
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_UNKNOWN,CATEGORY);
    private static final KeyMapping AEGIS=new KeyMapping("key.huntersgates.artifact.aegis",
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_UNKNOWN,CATEGORY);
    private static final KeyMapping PHANTOM=new KeyMapping("key.huntersgates.artifact.phantom",
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_UNKNOWN,CATEGORY);
    private static final KeyMapping MANA_HEART=new KeyMapping("key.huntersgates.artifact.manaheart",
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_UNKNOWN,CATEGORY);
    private static final KeyMapping SELECTED=new KeyMapping("key.huntersgates.artifact.selected",
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_UNKNOWN,CATEGORY);
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){
        if(!ModList.get().isLoaded("curios"))return;
        event.register(GUARDIAN);event.register(REGENERATION);event.register(AEGIS);event.register(PHANTOM);event.register(MANA_HEART);event.register(SELECTED);
        NeoForge.EVENT_BUS.addListener(ArtifactClientKeys::tick);
    }
    private static void tick(ClientTickEvent.Post event){
        boolean guard=false,heal=false,aegis=false,phantom=false,mana=false,selected=false;
        while(GUARDIAN.consumeClick())guard=true;
        while(REGENERATION.consumeClick())heal=true;
        while(AEGIS.consumeClick())aegis=true;
        while(PHANTOM.consumeClick())phantom=true;
        while(MANA_HEART.consumeClick())mana=true;
        while(SELECTED.consumeClick())selected=true;
        var mc=Minecraft.getInstance();
        if(mc.screen!=null||mc.player==null||mc.getConnection()==null)return;
        // At most one native command per tick; no client item ID, quantity,
        // charge or target is trusted by the server.
        if(guard)mc.getConnection().sendCommand("hgartifact guardian");
        else if(heal)mc.getConnection().sendCommand("hgartifact regeneration");
        else if(aegis)mc.getConnection().sendCommand("hgartifact aegis");
        else if(phantom)mc.getConnection().sendCommand("hgartifact phantom");
        else if(mana)mc.getConnection().sendCommand("hgartifact manaheart");
        else if(selected)mc.getConnection().sendCommand("hgartifact selected");
    }
    private ArtifactClientKeys(){}
}
