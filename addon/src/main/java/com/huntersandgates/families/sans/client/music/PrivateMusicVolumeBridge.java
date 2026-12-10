package com.huntersandgates.families.sans.client.music;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.sounds.SoundSource;

/** Narrow owned-stream pause for mute/unmute. Ordinary sounds always execute
 * their original native consumer. We never change global options/categories.
 * The native channel stays paused with its actual stream position, then resumes
 * that same instance; intensity changes do not restart or seek the soundtrack. */
public final class PrivateMusicVolumeBridge {
    private PrivateMusicVolumeBridge() {}
    private static boolean silent(float volume){return !Float.isFinite(volume)||volume<=0;}
    private static boolean hold(JudgmentScoreSound score,float nativeGain,float master){
        var options=Minecraft.getInstance().options;
        return score.playbackClosed()||silent(master)
                ||silent(options.getSoundSourceVolume(SoundSource.MUSIC))||silent(nativeGain)||score.localSilencePause();
    }
    private static boolean update(JudgmentScoreSound score,ChannelAccess.ChannelHandle channel,float nativeGain){
        return update(score,channel,nativeGain,Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER));
    }
    private static boolean update(JudgmentScoreSound score,ChannelAccess.ChannelHandle channel,float nativeGain,float master){
        boolean wanted=hold(score,nativeGain,master);score.nativePauseRequested(wanted);
        if(wanted)channel.execute(nativeChannel->{nativeChannel.setVolume(0);nativeChannel.pause();});
        return wanted;
    }
    public static boolean owns(SoundInstance instance){return instance instanceof JudgmentScoreSound;}
    private static void resumeOwned(ChannelAccess.ChannelHandle channel,float nativeGain){
        if(Minecraft.getInstance().isPaused())return;
        // Background scheduling may have resumed while the private local gain
        // was zero. Stop only Minecraft's background song before this preserved
        // owned stream becomes audible again; other sound instances stay native.
        Minecraft.getInstance().getMusicManager().stopPlaying();
        channel.execute(nativeChannel->{nativeChannel.setVolume(nativeGain);nativeChannel.unpause();});
    }
    public static void masterChanged(SoundInstance instance,ChannelAccess.ChannelHandle channel,float master,float nativeGain){
        if(!(instance instanceof JudgmentScoreSound score))return;
        boolean prior=score.nativePauseRequested();
        if(update(score,channel,nativeGain,master))return;
        if(prior)resumeOwned(channel,nativeGain);
    }
    public static void categoryChanged(SoundInstance instance,ChannelAccess.ChannelHandle channel,float nativeGain,Runnable original){
        boolean prior=instance instanceof JudgmentScoreSound score&&score.nativePauseRequested();
        if(instance instanceof JudgmentScoreSound score&&update(score,channel,nativeGain))return;
        // Queue the original native gain before resuming the preserved channel.
        original.run();
        if(prior)resumeOwned(channel,nativeGain);
    }
    /** Substitute only the native entry-disposal condition for this owned
     * paused stream. Actual source gain remains zero; other sounds are untouched. */
    public static float retainPaused(SoundInstance instance,ChannelAccess.ChannelHandle channel,float actualCategory,float nativeGain){
        if(!(instance instanceof JudgmentScoreSound score))return actualCategory;
        boolean prior=score.nativePauseRequested();
        if(update(score,channel,nativeGain))return 1;
        if(prior)resumeOwned(channel,nativeGain);
        return actualCategory;
    }
}
