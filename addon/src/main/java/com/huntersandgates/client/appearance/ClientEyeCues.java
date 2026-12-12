package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.ClientReceiptClock;
import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.appearance.SansEyeSettings;
import com.huntersandgates.appearance.SansEyeStateNetwork;
import java.util.WeakHashMap;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEffectEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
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
    private static ClientPacketListener connection;
    private static final ClientReceiptClock receiptClock = new ClientReceiptClock();
    private static Map<UUID,Entity> sources=Map.of();
    private record Snapshot(SansEyeStateNetwork.State state,SansEyeSettings visual,ClientReceiptClock.Receipt received){}
    private static final Map<AbstractClientPlayer,Snapshot> settings=new WeakHashMap<>();
    private static void world(ClientLevel current){
        var currentConnection=Minecraft.getInstance().getConnection();
        if(level!=current||connection!=currentConnection){
            level=current;connection=currentConnection;sources=Map.of();settings.clear();receiptClock.reset();
        }
    }
    public static void receive(SansEyeStateNetwork.State state){
        receive(state,new SansEyeSettings(SansEyeSettings.Mode.CAST_ONLY,state.side()));
    }
    public static void receiveExtended(SansEyeStateNetwork.StateV2 state){receive(state.legacy(),state.settings());}
    private static void receive(SansEyeStateNetwork.State state,SansEyeSettings visual){
        world(Minecraft.getInstance().level);
        if(level==null)return;
        if(!(level.getEntity(state.entityId()) instanceof AbstractClientPlayer player)
                ||!player.getUUID().equals(state.owner()))return;
        if(settings.size()>=256&&!settings.containsKey(player))return;
        settings.put(player,new Snapshot(state,visual,receiptClock.received()));
    }
    private ClientEyeCues() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        world(Minecraft.getInstance().level);
        if(level==null)return;
        // Native time synchronization can move ClientLevel.gameTime backwards.
        // A fresh decoded setting must survive that correction. Preserve pause
        // behavior; only message freshness uses this transient monotonic age.
        if(!Minecraft.getInstance().isPaused())receiptClock.advance();
        settings.entrySet().removeIf(e->e.getKey()==null||e.getKey().isRemoved()||e.getKey().level()!=level
                ||!receiptClock.fresh(e.getValue().received(),80));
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
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.isPaused()||mc.options.getCameraType().isFirstPerson()||mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL)return;
        int tier=com.huntersandgates.monarch.input.client.ManifestSceneClient.intensity(mc.player);
        var visual=settings.get(mc.player);
        if(tier==0||visual==null||!visual.state().pulses())return;
        // Owner-local orbit. Native particles remain briefly behind a moving
        // body. Never modify the skin, world lighting or other players' views.
        int tint=visual.state().argb();
        var color=new org.joml.Vector3f(((tint>>16)&255)/255f,((tint>>8)&255)/255f,(tint&255)/255f);
        var dust=new net.minecraft.core.particles.DustParticleOptions(color,.55f+.08f*tier);
        for(int i=0;i<tier;i++){
            double angle=(mc.player.tickCount%120)*Math.PI/15+i*2*Math.PI/tier;
            double height=mc.player.getBbHeight()*(.45+.35*Math.sin(angle*.75));
            level.addParticle(dust,mc.player.getX()+.52*Math.cos(angle),mc.player.getY()+height,mc.player.getZ()+.52*Math.sin(angle),0,.015,0);
        }
    }

    public static SansEyePulse.Cue current(AbstractClientPlayer player){
        if(player==null||player.level()!=level||Minecraft.getInstance().level!=level
                ||player.isRemoved()||!player.isAlive())return null;
        var cue=sample(sources.get(player.getUUID()));
        var snapshot=settings.get(player);
        if(snapshot==null)return cue!=null&&cue.valid()?cue:null; // legacy cast-only clients/servers
        var state=snapshot.state();
        if(!state.pulses())return null;
        int tier=com.huntersandgates.monarch.input.client.ManifestSceneClient.intensity(player);
        boolean steady=(state.steady()||tier>0)&&receiptClock.fresh(snapshot.received(),45);
        // Stable head-local shimmer, not a spawned construct or a world light source.
        int phase=(int)Math.floorMod(level.getGameTime(),120L)*(1+tier)%120;
        return SansEyePulse.selectForSettings(cue,steady,state.argb(),snapshot.visual().side(),phase,player.getId());
    }

    /** Render-only preferences; no authority, threat or combat information. */
    public static SansEyeSettings visualSettings(AbstractClientPlayer player){
        var snapshot=settings.get(player);
        return snapshot!=null&&player.level()==level&&Minecraft.getInstance().level==level
                &&receiptClock.fresh(snapshot.received(),80)?snapshot.visual():SansEyeSettings.DEFAULT;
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
            return new SansEyePulse.Cue(SansEyePulse.Kind.BLASTER,formation.appearance().glowArgb(SansAppearance.Channel.EYE),
                    formation.visualAge(),formation.visualEyeLifetime(),formation.getId(),SansEyeSettings.Side.LEFT,false,false);
        return null;
    }
}
