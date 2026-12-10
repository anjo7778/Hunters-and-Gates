package com.huntersandgates.client.mixin;

import com.huntersandgates.families.sans.client.music.PrivateMusicVolumeBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.BiConsumer;
import java.util.Map;
import net.minecraft.client.Options;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep only the private score paused instead of disposing it on category mute.
 * Registration and actual native audio/render qualification are still required. */
@Mixin(SoundEngine.class)
public abstract class PrivateScoreSoundEngineMixin {
    @Shadow private boolean loaded;
    @Shadow @Final private Map<SoundInstance,ChannelAccess.ChannelHandle> instanceToChannel;
    @Shadow private float calculateVolume(SoundInstance sound){throw new AssertionError();}
    /** Native MASTER takes a separate listener-only branch, including while
     * the settings screen pauses ordinary sound ticks. Set only owned pause
     * intent before the original listener gain update; never cancel it. */
    @Inject(method="updateCategoryVolume",at=@At("HEAD"),require=1,allow=1)
    private void hg$ownedMasterMute(SoundSource source,float volume,CallbackInfo callback){
        if(loaded&&source==SoundSource.MASTER)instanceToChannel.forEach((sound,channel)->{
            if(PrivateMusicVolumeBridge.owns(sound))
                PrivateMusicVolumeBridge.masterChanged(sound,channel,volume,calculateVolume(sound));
        });
    }
    @ModifyArg(method="updateCategoryVolume",at=@At(value="INVOKE",target="Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"),
            index=0,require=1,allow=1)
    private BiConsumer<SoundInstance,ChannelAccess.ChannelHandle> hg$ownedMuteConsumer(
            BiConsumer<SoundInstance,ChannelAccess.ChannelHandle> original){
        return (sound,channel)->{
            if(PrivateMusicVolumeBridge.owns(sound))
                PrivateMusicVolumeBridge.categoryChanged(sound,channel,calculateVolume(sound),()->original.accept(sound,channel));
            else original.accept(sound,channel);
        };
    }
    @WrapOperation(method="tickNonPaused",at=@At(value="INVOKE",target="Lnet/minecraft/client/Options;getSoundSourceVolume(Lnet/minecraft/sounds/SoundSource;)F"),
            require=1,allow=1)
    private float hg$retainPrivatePausedChannel(Options options,SoundSource source,Operation<Float> original,
            @Local SoundInstance instance,@Local ChannelAccess.ChannelHandle channel){
        float actual=original.call(options,source);
        return PrivateMusicVolumeBridge.owns(instance)
                ?PrivateMusicVolumeBridge.retainPaused(instance,channel,actual,calculateVolume(instance)):actual;
    }
}
