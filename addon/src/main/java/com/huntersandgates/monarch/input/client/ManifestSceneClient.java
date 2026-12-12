package com.huntersandgates.monarch.input.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.client.music.*;
import com.huntersandgates.monarch.input.ManifestScenePacket;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** A local opt-in. Nothing in a network message can select a file. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class ManifestSceneClient {
    private static final Optional<LocalSoundtrackFile> FILE=selected();
    private static final float VOLUME=volume();
    private static PrivateJudgmentMusic music;
    private static ManifestScenePacket latest;
    private static net.minecraft.client.player.LocalPlayer body;
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static long clock,received;
    private ManifestSceneClient(){}
    private static boolean enabled(String option){
        try{return !"false".equalsIgnoreCase(System.getProperty("huntersgates.judgment."+option));}
        catch(SecurityException unavailable){return true;}
    }
    private static int fade(String option,int fallback){
        try{
            int value=Integer.parseInt(System.getProperty("huntersgates.judgment."+option,Integer.toString(fallback)));
            return value>=1&&value<=200?value:fallback;
        }catch(NumberFormatException|SecurityException invalid){return fallback;}
    }
    private static float volume(){
        try{
            float gain=Float.parseFloat(System.getProperty("huntersgates.judgment.volume","1"));
            return Float.isFinite(gain)?Math.clamp(gain,0f,1f):0;
        }catch(NumberFormatException|SecurityException invalid){return 0;}
    }
    public static int intensity(net.minecraft.client.player.AbstractClientPlayer player){
        return player!=null&&player==body&&!player.isInvisible()?ownerTier():0;
    }
    static int ownerTier(){
        var player=Minecraft.getInstance().player;
        return latest!=null&&player!=null&&player==body&&player.isAlive()&&!player.isSpectator()
                &&world==Minecraft.getInstance().level&&player.level()==world&&clock-received<=30
                &&MonarchInputClient.motionEpoch(latest.session(),latest.owner())?latest.intensity():0;
    }
    private static Optional<LocalSoundtrackFile> selected(){
        try{
            var value=System.getProperty("huntersgates.judgment.ogg","");
            if(value.isBlank()||value.startsWith("//")||value.startsWith("\\\\"))return Optional.empty();
            var path=Path.of(value);
            if(!path.isAbsolute())return Optional.empty();
            return Optional.of(LocalSoundtrackFile.inspect(path));
        }catch(IOException|IllegalArgumentException|SecurityException unavailable){
            System.getLogger(ManifestSceneClient.class.getName()).log(System.Logger.Level.WARNING,"Private Judgment score unavailable");
            return Optional.empty();
        }
    }
    static void find(AddPackFindersEvent event){
        if(FILE.isPresent())new PrivateSoundtrackPack(()->FILE).find(event);
    }
    static void receive(ManifestScenePacket packet){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||!mc.player.isAlive()||!mc.level.dimension().location().equals(packet.world())
                ||!MonarchInputClient.motionEpoch(packet.session(),packet.owner()))return;
        if(latest!=null&&latest.session().equals(packet.session())){
            if(packet.tick()<=latest.tick()||packet.intensity()==0&&!packet.source().equals(latest.source()))return;
        }
        latest=packet;body=mc.player;world=mc.level;received=clock;
    }
    private static void stop(){
        if(music!=null)music.stopImmediately();
        latest=null;body=null;world=null;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){stop();music=null;}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(latest==null)return;
        var mc=Minecraft.getInstance();
        if(mc.level!=world||mc.player!=body||!body.isAlive()||!MonarchInputClient.motionEpoch(latest.session(),latest.owner())){
            stop();return;
        }
        if(!mc.isPaused())clock++;
        if(FILE.isEmpty())return;
        if(music==null)music=new PrivateJudgmentMusic(mc,enabled("loop"),enabled("resumeFade"),
                fade("fadeInTicks",20),fade("fadeOutTicks",10));
        var scene=latest.intensity()>0&&clock-received<=30
                ?Optional.of(new PrivateJudgmentMusic.Scene(latest.owner(),latest.world(),latest.source(),
                    PrivateJudgmentMusic.Origin.MANIFESTATION,.4f+.2f*latest.intensity()))
                :Optional.<PrivateJudgmentMusic.Scene>empty();
        music.tick(scene,VOLUME,true);
    }
    public static boolean suppressBackground(){return music!=null&&music.suppressBackground();}
}
