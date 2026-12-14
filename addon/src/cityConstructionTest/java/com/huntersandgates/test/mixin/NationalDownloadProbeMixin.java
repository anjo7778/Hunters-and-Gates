package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NationalStartupIo;
import com.yucareux.tellus.world.data.source.DownloadProgressReporter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Count only transfers reported by the pinned Tellus downloader. Do not replace its listener. */
@Mixin(value = DownloadProgressReporter.class, remap = false)
abstract class NationalDownloadProbeMixin {
    @Inject(method="requestStarted(J)V",at=@At("HEAD"),require=1)
    private static void hg$request(long expected, CallbackInfo ci) { NationalStartupIo.download(true,false,0); }

    @Inject(method="bytesRead(I)V",at=@At("HEAD"),require=1)
    private static void hg$received(int count, CallbackInfo ci) { NationalStartupIo.download(false,false,count); }

    @Inject(method="requestFinished()V",at=@At("HEAD"),require=1)
    private static void hg$finished(CallbackInfo ci) { NationalStartupIo.download(false,true,0); }
}
