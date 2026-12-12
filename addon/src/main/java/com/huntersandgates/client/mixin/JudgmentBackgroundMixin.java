package com.huntersandgates.client.mixin;

import com.huntersandgates.monarch.input.client.ManifestSceneClient;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MusicManager.class)
public abstract class JudgmentBackgroundMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private void hg$holdBackgroundDuringPrivateScore(CallbackInfo callback){
        if(ManifestSceneClient.suppressBackground())callback.cancel();
    }
}
