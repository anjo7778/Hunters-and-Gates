package com.huntersandgates.client.mixin;

import com.huntersandgates.families.sans.client.music.PrivateScoreStream;
import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.sounds.AudioStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Global pause/resume and late asynchronous stream creation must retain a
 * user's private mute. Every other native channel follows its original path. */
@Mixin(Channel.class)
public abstract class PrivateScoreChannelMixin {
    @Shadow private AudioStream stream;
    @Inject(method="attachBufferStream",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private void hg$rejectRetiredPrivateStream(AudioStream incoming,CallbackInfo ci){
        if(incoming instanceof PrivateScoreStream score
                &&(stream!=null&&stream!=incoming||!score.attachToNativeChannel())){
            score.closeOnAudioThread();ci.cancel();
        }
    }
    @Inject(method="play",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private void hg$rejectRetiredPrivatePlayback(CallbackInfo ci){
        if(stream instanceof PrivateScoreStream score&&!score.playbackAllowed()){
            ((Channel)(Object)this).stop();score.closeOnAudioThread();ci.cancel();
        }
    }
    @Inject(method="unpause",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private void hg$keepOwnedMute(CallbackInfo ci){
        if(stream instanceof PrivateScoreStream score&&score.pauseRequested())ci.cancel();
    }
    @Inject(method="play",at=@At("RETURN"),require=1,allow=1)
    private void hg$pauseLateOwnedStream(CallbackInfo ci){
        if(stream instanceof PrivateScoreStream score&&score.pauseRequested())((Channel)(Object)this).pause();
    }
}
