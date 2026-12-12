package com.huntersandgates.test.mixin;

import com.mojang.datafixers.DataFixer;
import java.net.Proxy;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.WorldStem;
import net.minecraft.server.level.progress.ChunkProgressListenerFactory;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** This disposable shared-journey runner uses the same native tick scheduling
 * as an ordinary server for its entire process, including preparation and
 * shutdown. GameTestServer normally omits the base managed wait and can spend
 * the unchanged 1,200-tick chamber allowance in a few real seconds while native
 * asynchronous chunk work is pending. No gameplay deadline or work queue is
 * changed here. Other GameTest profiles retain their ordinary accelerated loop. */
@Mixin(GameTestServer.class)
abstract class Alpha2SharedMonarchNativeClockMixin extends MinecraftServer {
    @Unique private boolean huntersgates$nativeClockReported;

    private Alpha2SharedMonarchNativeClockMixin(Thread thread, LevelStorageSource.LevelStorageAccess storage,
            PackRepository packs, WorldStem stem, Proxy proxy, DataFixer fixer, Services services,
            ChunkProgressListenerFactory progress) {
        super(thread, storage, packs, stem, proxy, fixer, services, progress);
    }

    @Inject(method="waitUntilNextTick",at=@At("HEAD"),cancellable=true)
    private void huntersgates$originalNativeWait(CallbackInfo callback) {
        if(!Boolean.getBoolean("huntersgates.alpha2SharedMonarchNativeClock"))return;
        if(!Boolean.getBoolean("huntersgates.alpha2MonarchAdmissionTests")
                ||!Boolean.getBoolean("huntersgates.alpha2LastJudgmentTests")
                ||tickRateManager().tickrate()!=20F||tickRateManager().nanosecondsPerTick()!=50_000_000L
                ||tickRateManager().isSprinting()||tickRateManager().isFrozen())
            throw new IllegalStateException("Shared Monarch native scheduling requires its configured original 20 TPS test server");
        if(!huntersgates$nativeClockReported){
            huntersgates$nativeClockReported=true;
            System.out.println("HG_ALPHA2_SHARED_NATIVE_CLOCK "+new com.google.gson.Gson().toJson(Map.of(
                    "schema",1,"scope","shared_monarch_entire_native_process",
                    "wait_owner","net.minecraft.server.MinecraftServer#waitUntilNextTick",
                    "tick_rate",tickRateManager().tickrate(),
                    "nanoseconds_per_tick",tickRateManager().nanosecondsPerTick())));
        }
        // A superclass call is intentional: a virtual call would recurse into
        // GameTestServer's override instead of executing the original base wait.
        super.waitUntilNextTick();
        callback.cancel();
    }
}
