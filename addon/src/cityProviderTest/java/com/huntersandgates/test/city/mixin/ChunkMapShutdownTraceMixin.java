package com.huntersandgates.test.city.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read-only witness of native save-future/claim retries; never alters an unload. */
@Mixin(ChunkMap.class)
public abstract class ChunkMapShutdownTraceMixin {
    @Shadow @Final private ServerLevel level;
    @Unique private long hg$lastDrainSample;
    @Unique private int hg$drainSamples;
    @Inject(method="scheduleUnload",at=@At("HEAD"),require=1,allow=1)
    private void hg$observeNativeClaim(long key,ChunkHolder holder,CallbackInfo callback){
        if(!Boolean.getBoolean("huntersgates.cityPreviewTerrain")||level.getServer().isRunning()
                ||holder.getGenerationRefCount()==0||!holder.getSaveSyncFuture().isDone())return;
        long now=System.nanoTime();
        if(hg$drainSamples>=8||now-hg$lastDrainSample<1_000_000_000L)return;
        hg$lastDrainSample=now;hg$drainSamples++;
        com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_PROVIDER_DRAIN_RETRY chunk={} generation_claims={} save_future_done={}",
                holder.getPos(),holder.getGenerationRefCount(),holder.getSaveSyncFuture().isDone());
    }
}
