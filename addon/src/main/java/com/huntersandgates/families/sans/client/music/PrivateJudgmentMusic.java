package com.huntersandgates.families.sans.client.music;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** Client-only playback lifecycle. Scenes must come from the owner's actual
 * active paid Manifestation source or trial attempt. No file data or path is
 * placed in a packet. This director grants no gameplay or progression state. */
public final class PrivateJudgmentMusic {
    public enum Origin { MANIFESTATION,TRIAL }
    public record Scene(UUID owner,ResourceLocation world,UUID lifecycle,Origin origin,float intensity) {
        public Scene {
            Objects.requireNonNull(owner);Objects.requireNonNull(world);Objects.requireNonNull(lifecycle);Objects.requireNonNull(origin);
            if(lifecycle.equals(new UUID(0,0))||!Float.isFinite(intensity)||intensity<0||intensity>1)
                throw new IllegalArgumentException("Actual finite music scene required");
        }
    }
    public record Observation(UUID lifecycle,Origin origin,int instance,int starts,
            int gainChanges,boolean nativeActive,boolean suppressedBackground){}
    private final Minecraft mc;
    private final LinkedHashSet<UUID> attempted=new LinkedHashSet<>();
    private JudgmentScoreSound current,retiring;
    private Scene scene,retiringScene;
    private int ticks,startedAt,starts,gainChanges;
    private float gain=-1;
    private final boolean loopManifestation,resumeFade;
    private final int fadeIn,fadeOut;
    public PrivateJudgmentMusic(Minecraft mc){this(mc,true,true,20,10);}
    public PrivateJudgmentMusic(Minecraft mc,boolean loopManifestation,boolean resumeFade,int fadeIn,int fadeOut){
        this.mc=Objects.requireNonNull(mc);
        if(fadeIn<1||fadeIn>200||fadeOut<1||fadeOut>200)throw new IllegalArgumentException("Music fades must be 1 to 200 ticks");
        this.loopManifestation=loopManifestation;this.resumeFade=resumeFade;this.fadeIn=fadeIn;this.fadeOut=fadeOut;
    }
    private void thread(){if(!mc.isSameThread())throw new IllegalStateException("Native client thread required");}
    private void stopOwned(JudgmentScoreSound sound){
        if(sound==null)return;
        sound.closeLifecycle();mc.getSoundManager().stop(sound);
    }
    private void remember(UUID id){attempted.add(id);while(attempted.size()>32)attempted.remove(attempted.iterator().next());}

    /** Called by the client tick with a fresh owner-only server observation.
     * Phase/intensity changes retain the same lifecycle and native sound.
     * A trial is played once for its whole attempt, including boss phases. */
    public void tick(Optional<Scene> observed,float userVolume,boolean localFileAvailable){
        thread();
        if(!Float.isFinite(userVolume)||userVolume<0||userVolume>1)throw new IllegalArgumentException("Local music volume outside 0..1");
        if(mc.player==null||mc.level==null||!mc.player.isAlive()){stopImmediately();return;}
        if(observed.isPresent()&&(!observed.get().owner().equals(mc.player.getUUID())
                ||!observed.get().world().equals(mc.level.dimension().location()))){stopImmediately();return;}
        if(scene!=null&&(!scene.owner().equals(mc.player.getUUID())||!scene.world().equals(mc.level.dimension().location()))){
            stopImmediately();return;
        }
        if(mc.isPaused()){
            // A local volume change in a paused settings screen still updates
            // the owned mute intent before Minecraft's global channel resume.
            // No sound or playback clock starts while the game is paused.
            if(current!=null&&scene!=null){
                float level=userVolume*scene.intensity();
                if(Float.compare(gain,level)!=0){gain=level;gainChanges++;current.setTarget(level,10);}
            }
            return;
        }
        ticks++;
        if(retiring!=null&&(retiring.isStopped()||!mc.getSoundManager().isActive(retiring))){stopOwned(retiring);retiring=null;retiringScene=null;}
        if(current!=null&&(current.isStopped()||ticks-startedAt>20&&!mc.getSoundManager().isActive(current))){
            stopOwned(current);current=null;
        }
        Scene next=localFileAvailable?observed.orElse(null):null;
        if(next==null){fadeCurrent();scene=null;return;}
        if(resumeFade&&current==null&&retiring!=null&&retiringScene!=null&&!retiring.isStopped()
                &&retiringScene.owner().equals(next.owner())&&retiringScene.world().equals(next.world())
                &&retiringScene.lifecycle().equals(next.lifecycle())&&retiringScene.origin()==next.origin()){
            // Reversing a brief fade retains the existing stream and position.
            current=retiring;retiring=null;retiringScene=null;scene=next;gain=-1;
        }
        boolean same=scene!=null&&scene.owner().equals(next.owner())&&scene.world().equals(next.world())
                &&scene.lifecycle().equals(next.lifecycle())&&scene.origin()==next.origin();
        if(!same){fadeCurrent();scene=next;gain=-1;}
        if(current==null){
            if(attempted.contains(next.lifecycle())||mc.getSoundManager().getSoundEvent(PrivateSoundtrackPack.EVENT)==null)return;
            // The native engine skips initial zero-Master playback and removes
            // zero-category channels. Do not consume an attempt before it can
            // actually start; the user's later unmute may start this same scene.
            if(mc.options.getSoundSourceVolume(SoundSource.MASTER)<=0
                    ||mc.options.getSoundSourceVolume(SoundSource.MUSIC)<=0||userVolume*next.intensity()<=0)return;
            // Keep at most the outgoing fade and this one new stream.
            float level=userVolume*next.intensity();
            current=new JudgmentScoreSound(loopManifestation&&next.origin()==Origin.MANIFESTATION,level,fadeIn);
            startedAt=ticks;gain=level;starts++;remember(next.lifecycle());
            mc.getMusicManager().stopPlaying();mc.getSoundManager().play(current);
        }
        scene=next;
        float level=userVolume*next.intensity();
        if(Float.compare(gain,level)!=0){gain=level;gainChanges++;current.setTarget(level,10);}
    }
    private void fadeCurrent(){
        if(current==null)return;
        if(retiring!=null)stopOwned(retiring);
        current.fadeOut(fadeOut);retiring=current;retiringScene=scene;current=null;
    }
    /** Used by a narrowly scoped MusicManager tick hook. It pauses only native
     * background-song scheduling while this private stream/fade is active;
     * it does not alter global sound categories or other mods' sound instances. */
    public boolean suppressBackground(){
        if(mc.options.getSoundSourceVolume(SoundSource.MASTER)<=0
                ||mc.options.getSoundSourceVolume(SoundSource.MUSIC)<=0)return false;
        return current!=null&&!current.isStopped()&&!current.localSilencePause()&&!current.nativePauseRequested()
                    &&(ticks-startedAt<=20||mc.getSoundManager().isActive(current))
                ||retiring!=null&&!retiring.isStopped()&&!retiring.nativePauseRequested()
                    &&retiring.getVolume()>0&&mc.getSoundManager().isActive(retiring);
    }
    public Observation observation(){
        return new Observation(scene==null?null:scene.lifecycle(),scene==null?null:scene.origin(),current==null?0:System.identityHashCode(current),
                starts,gainChanges,current!=null&&mc.getSoundManager().isActive(current),suppressBackground());
    }
    /** Logout, death, disconnected world and resource reload release every
     * owned channel. Retain bounded attempt history so a resource reload or
     * temporary missing player cannot replay a finished trial's same lifecycle.
     * No server sound, active cast or resource state is changed. A future host
     * must explicitly decide device/resource resume policy; this method does
     * not claim to seek or resume a discarded decoder. */
    public void stopImmediately(){
        thread();
        if(current!=null)stopOwned(current);
        if(retiring!=null)stopOwned(retiring);
        current=null;retiring=null;scene=null;retiringScene=null;gain=-1;
    }
}
