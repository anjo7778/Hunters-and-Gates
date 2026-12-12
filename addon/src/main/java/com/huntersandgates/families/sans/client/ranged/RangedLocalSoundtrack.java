package com.huntersandgates.families.sans.client.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.RangedHudSnapshot;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javax.sound.sampled.AudioFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;

/** Client-local OGG Vorbis through the original native streaming sound engine.
 * No resource pack, network audio, asset copy or server path is involved. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class RangedLocalSoundtrack {
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"local_sans_soundtrack");
    private static final RangedSoundtrackIntent INTENT=new RangedSoundtrackIntent();
    private static LocalSound sound;
    private static String selectedFile="",problem="";
    private static double resumeSeconds;
    private static RangedSoundtrackIntent.Episode episode;
    private static final java.util.LinkedHashSet<UUID> PLAYED_THIS_CLIENT=new java.util.LinkedHashSet<>();
    private RangedLocalSoundtrack(){}
    public static String problem(){return problem;}
    static void update(RangedHudSnapshot snapshot){
        var mc=Minecraft.getInstance();var prefs=RangedPresentationConfig.get();var options=prefs.audio();
        if(mc.player==null||mc.level==null||!mc.player.isAlive()||mc.player.isRemoved()){stopImmediately();return;}
        if(!selectedFile.equals(options.file())){stopImmediately();selectedFile=options.file();resumeSeconds=0;}
        UUID manifestation=snapshot==null?null:snapshot.manifestationSource(),trial=snapshot==null?null:snapshot.trial();
        boolean audible=options.enabled()&&options.volume()>0&&mc.options.getSoundSourceVolume(SoundSource.MASTER)>0
                &&mc.options.getSoundSourceVolume(SoundSource.MUSIC)>0;
        var played=new HashSet<>(prefs.playedTrials());played.addAll(PLAYED_THIS_CLIENT);
        var desired=INTENT.observe(audible,manifestation,trial,played);
        if(sound!=null){
            sound.attemptTicks++;sound.options=options;sound.trial=desired.playbackTrial(sound.trial);sound.advanceClock(mc.isPaused());
            if(!desired.requested()&&!sound.started){finish(mc);return;}
            if(!desired.requested())sound.fadingOut=true;
            else if(desired.newlyObserved()){
                // One playing source continues through intensity/cast changes
                // and entering the original trial. The trial never loops.
                sound.fadingOut=false;episode=desired.episode();
            }
            if(sound.started&&episode!=null&&episode.trial()&&!played.contains(episode.identity())){
                var attempt=episode.identity();PLAYED_THIS_CLIENT.add(attempt);
                while(PLAYED_THIS_CLIENT.size()>RangedPresentationPreferences.MAX_TRIALS)PLAYED_THIS_CLIENT.removeFirst();
                RangedPresentationConfig.update(current->current.played(attempt));
            }
            if(sound.failed){problem="audio_unavailable";finish(mc);}
            else if(sound.isStopped()||sound.started&&sound.attemptTicks>20&&!mc.getSoundManager().isActive(sound))finish(mc);
            else if(!sound.started&&sound.attemptTicks>200){problem="audio_unavailable";finish(mc);}
        }
        if(sound==null&&desired.requested()&&desired.newlyObserved()){
            episode=desired.episode();problem="";
            sound=new LocalSound(options,episode.trial(),options.resume()&&!episode.trial()?resumeSeconds:0);
            mc.getSoundManager().play(sound);
        }
    }
    private static void finish(Minecraft mc){
        if(sound==null)return;
        if(sound.options.resume()&&!sound.trial&&!sound.finished)resumeSeconds=Math.min(1800,sound.elapsedSeconds());
        else if(sound.finished)resumeSeconds=0;
        sound.cancel();mc.getSoundManager().stop(sound);sound=null;
    }
    static void stopImmediately(){
        if(sound!=null){sound.cancel();Minecraft.getInstance().getSoundManager().stop(sound);sound=null;}
        episode=null;INTENT.clear();resumeSeconds=0;
    }
    @SubscribeEvent public static void nativeStarted(PlayStreamingSourceEvent event){
        if(event.getSound() instanceof LocalSound local&&!local.cancelled){local.started=true;local.clock=System.nanoTime();}
    }
    private static final class LocalSound extends AbstractTickableSoundInstance {
        volatile RangedPresentationPreferences.Audio options;
        volatile boolean trial,cancelled,failed,finished,started;
        volatile LocalStream stream;
        volatile long clock;
        private final double resume;
        private volatile double played;
        private float envelope;
        private int age,attemptTicks;
        private boolean fadingOut;
        LocalSound(RangedPresentationPreferences.Audio options,boolean trial,double resume){
            super(SoundEvent.createVariableRangeEvent(ID),SoundSource.MUSIC,SoundInstance.createUnseededRandom());
            this.options=options;this.trial=trial;this.resume=resume;played=resume;
            relative=true;attenuation=Attenuation.NONE;looping=false;volume=0;
        }
        @Override public WeighedSoundEvents resolve(SoundManager manager){
            sound=new Sound(ID,ConstantFloat.of(1),ConstantFloat.of(1),1,Sound.Type.FILE,true,false,16);
            var event=new WeighedSoundEvents(ID,null);event.addSound(sound);return event;
        }
        @Override public boolean canStartSilent(){return true;}
        @Override public boolean canPlaySound(){return !cancelled;}
        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers,Sound chosen,boolean looping){
            return CompletableFuture.supplyAsync(()->{
                try{
                    var opened=new LocalStream(this,options.file(),resume);stream=opened;
                    if(cancelled){opened.close();throw new IOException("Local sound ended before opening");}
                    return opened;
                }catch(IOException|RuntimeException unavailable){failed=true;throw new CompletionException(unavailable);}
            },Util.nonCriticalIoPool());
        }
        @Override public void tick(){
            age++;
            if(cancelled||failed){stop();return;}
            float step=options.fadeTicks()==0?1:1.0f/options.fadeTicks();
            envelope=fadingOut?Math.max(0,envelope-step):Math.min(1,envelope+step);
            volume=(float)options.volume()*envelope;
            if(fadingOut&&envelope<=0)stop();
        }
        void advanceClock(boolean paused){
            long now=System.nanoTime(),previous=clock;clock=now;
            if(started&&!paused&&previous>0&&now>=previous)played=Math.min(1800,played+(now-previous)/1_000_000_000.0);
        }
        double elapsedSeconds(){return played;}
        void cancel(){cancelled=true;stop();var opened=stream;if(opened!=null)try{opened.close();}catch(IOException ignored){}}
    }
    /** Reopens the same bounded local file on loop. Unlike a mark/reset loop,
     * this never retains an entire normal-length track in a heap buffer. */
    private static final class LocalStream implements AudioStream {
        private final LocalSound owner;
        private final Path path;
        private final long size,modified;
        private JOrbisAudioStream decoded;
        private final AudioFormat format;
        private boolean closed;
        LocalStream(LocalSound owner,String name,double resume)throws IOException{
            this.owner=owner;Path directory=RangedPresentationConfig.audioDirectory();
            if(Files.isSymbolicLink(directory))throw new IOException("Local audio directory must be a real directory");
            Path root=directory.toRealPath();path=root.resolve(name).normalize();
            if(!path.getParent().equals(root)||Files.isSymbolicLink(path)||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Local OGG file is unavailable");
            size=Files.size(path);modified=Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS).toMillis();
            if(size<1||size>64L*1024*1024)throw new IOException("Local OGG exceeds the streaming bound");
            decoded=open();format=decoded.getFormat();
            if(format.getChannels()<1||format.getChannels()>2||format.getSampleRate()<8000||format.getSampleRate()>192000){
                close();throw new IOException("Unsupported local OGG audio format");
            }
            long skip=(long)(Math.max(0,Math.min(1800,resume))*format.getFrameRate())*format.getFrameSize();
            try{
                while(skip>0&&!owner.cancelled){var block=decoded.read((int)Math.min(65536,skip));if(!block.hasRemaining()){
                    decoded.close();decoded=open();owner.played=0;break;}skip-=block.remaining();}
                if(owner.cancelled)close();
            }catch(IOException|RuntimeException failure){close();throw failure;}
        }
        private JOrbisAudioStream open()throws IOException{
            if(Files.isSymbolicLink(path)||Files.size(path)!=size||Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS).toMillis()!=modified)
                throw new IOException("Local OGG changed during playback");
            InputStream input=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS);
            try{return new JOrbisAudioStream(input);}catch(IOException|RuntimeException failure){input.close();throw failure;}
        }
        @Override public AudioFormat getFormat(){return format;}
        @Override public synchronized ByteBuffer read(int requested)throws IOException{
            if(closed||owner.cancelled)return ByteBuffer.allocate(0);
            try{
                var block=decoded.read(Math.max(1,Math.min(1_048_576,requested)));
                if(!block.hasRemaining()){
                    if(owner.options.loop()&&!owner.trial&&!owner.cancelled){decoded.close();decoded=open();owner.played=0;block=decoded.read(Math.max(1,Math.min(1_048_576,requested)));}
                    if(!block.hasRemaining()){owner.finished=true;close();}
                }
                return block;
            }catch(IOException|RuntimeException failure){owner.failed=true;close();throw failure;}
        }
        @Override public synchronized void close()throws IOException{if(!closed){closed=true;if(decoded!=null)decoded.close();}}
    }
}
