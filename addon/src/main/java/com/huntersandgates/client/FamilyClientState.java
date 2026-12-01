package com.huntersandgates.client;

import com.huntersandgates.entity.PowerEffectEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Phase movement is temporary and never changes survival/creative game mode. */
public final class FamilyClientState {
    private static boolean applied,previous;
    private FamilyClientState() {}
    public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null){applied=false;return;}
        boolean phase=false;
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof PowerEffectEntity effect&&effect.actor()==mc.player&&effect.mode().equals("phase")){phase=true;break;}
        if(phase){if(!applied)previous=mc.player.noPhysics;mc.player.noPhysics=true;applied=true;}
        else if(applied){mc.player.noPhysics=mc.player.isSpectator()||previous;applied=false;}
    }
}
