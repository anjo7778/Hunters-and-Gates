package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEffectEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** One pass over tracked entities per client tick; no render-time world scan or new packets. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class ClientEyeCues {
    private static ClientLevel level;
    private static Map<UUID,Entity> sources=Map.of();
    private ClientEyeCues() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        level=Minecraft.getInstance().level;
        if(level==null){sources=Map.of();return;}
        Map<UUID,Entity> next=new HashMap<>();
        for(Entity e:level.entitiesForRendering()){
            var cue=sample(e);
            if(cue==null||!cue.valid())continue;
            UUID owner=e instanceof PowerConstructEntity construct?construct.visualOwner().orElse(null):
                    e instanceof com.huntersandgates.entity.PowerFormationEntity formation?formation.visualOwner().orElse(null):
                    ((PowerEffectEntity)e).visualOwner().orElse(null);
            if(owner==null)continue;
            Entity previous=next.get(owner);
            if(SansEyePulse.preferred(sample(previous),cue)==cue)next.put(owner,e);
        }
        sources=Map.copyOf(next);
    }

    public static SansEyePulse.Cue current(AbstractClientPlayer player){
        if(player==null||player.level()!=level||Minecraft.getInstance().level!=level
                ||player.isRemoved()||!player.isAlive())return null;
        var cue=sample(sources.get(player.getUUID()));
        return cue!=null&&cue.valid()?cue:null;
    }

    private static SansEyePulse.Cue sample(Entity e){
        if(e==null||e.isRemoved()||e.level()!=level)return null;
        if(e instanceof PowerConstructEntity c&&c.visualOwner().isPresent()){
            var kind=switch(c.kind()){
                case PowerConstructEntity.BLASTER -> SansEyePulse.Kind.BLASTER;
                case PowerConstructEntity.BONE -> SansEyePulse.Kind.BONE;
                default -> null;
            };
            if(kind==null)return null;
            return new SansEyePulse.Cue(kind,c.visualAppearance().glowArgb(SansAppearance.Channel.EYE),
                    c.visualAge(),c.visualEyeLifetime(),c.getId());
        }
        if(e instanceof PowerEffectEntity fx&&fx.style()==PowerEffectEntity.SHORTCUT&&fx.visualOwner().isPresent())
            return new SansEyePulse.Cue(SansEyePulse.Kind.SHORTCUT,fx.eyeArgb(),fx.age(),fx.lifetime(),fx.getId());
        if(e instanceof com.huntersandgates.entity.PowerFormationEntity formation&&formation.family().equals("sans")&&formation.visualOwner().isPresent())
            return new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,formation.appearance().glowArgb(SansAppearance.Channel.EYE),formation.visualAge(),formation.visualEyeLifetime(),formation.getId());
        return null;
    }
}
