package com.huntersandgates.families.sans.client.music;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CancellationException;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** One native streamed channel. Intensity changes alter gain on this same
 * instance; they never reopen the resource or restart the track. */
final class JudgmentScoreSound extends AbstractTickableSoundInstance {
    private float target;
    private int fadeRemaining;
    private boolean retiring;
    private volatile boolean streamFailed;
    private volatile boolean nativePauseRequested;
    private volatile boolean playbackClosed;
    private final PendingPrivateStreams pending=new PendingPrivateStreams();
    JudgmentScoreSound(boolean loop,float target,int fadeTicks){
        super(SoundEvent.createVariableRangeEvent(PrivateSoundtrackPack.EVENT),SoundSource.MUSIC,RandomSource.create());
        looping=loop;delay=0;relative=true;attenuation=SoundInstance.Attenuation.NONE;
        volume=0;setTarget(target,fadeTicks);
    }
    void setTarget(float requested,int ticks){
        if(!Float.isFinite(requested)||requested<0||requested>1||ticks<1||ticks>200)
            throw new IllegalArgumentException("Finite local music gain and fade required");
        retiring=false;
        if(Float.compare(target,requested)!=0||fadeRemaining==0){target=requested;fadeRemaining=ticks;}
        if(requested==0)nativePauseRequested=true;
    }
    void fadeOut(int ticks){
        if(ticks<1||ticks>200)throw new IllegalArgumentException("Bounded local music fade required");
        if(!retiring){retiring=true;target=0;fadeRemaining=ticks;}
    }
    @Override public boolean canStartSilent(){return true;}
    boolean localSilencePause(){return !retiring&&target==0;}
    boolean nativePauseRequested(){return nativePauseRequested;}
    void nativePauseRequested(boolean wanted){nativePauseRequested=wanted;}
    void streamFailed(){streamFailed=true;}
    boolean playbackClosed(){return playbackClosed;}
    boolean beginAttach(PrivateScoreStream stream){return !playbackClosed&&pending.beginAttach(stream);}
    void released(PrivateScoreStream stream){pending.released(stream);}
    void closeLifecycle(){playbackClosed=true;nativePauseRequested=true;pending.retire();stop();}
    @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers,Sound sound,boolean loop){
        // An asynchronous local IO/decoder failure must release this owned
        // native channel; otherwise an unplayed AL_INITIAL channel can keep
        // background music suppressed indefinitely. Tick closes on client thread.
        return buffers.getStream(sound.getPath(),loop).thenApply(stream->{
            var wrapped=new PrivateScoreStream(stream,this);
            if(!pending.register(wrapped)||playbackClosed){
                wrapped.abandonBeforeAttach();
                throw new CancellationException("Private score ended before native stream attachment");
            }
            return (AudioStream)wrapped;
        }).whenComplete((stream,failure)->{
            if(failure!=null&&!playbackClosed)streamFailed=true;
        });
    }
    @Override public void tick(){
        if(streamFailed){closeLifecycle();return;}
        if(fadeRemaining>0){volume+=(target-volume)/fadeRemaining;fadeRemaining--;}
        else volume=target;
        if(retiring&&fadeRemaining==0){volume=0;closeLifecycle();}
    }
}
