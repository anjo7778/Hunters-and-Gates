package com.huntersandgates.test.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Development-only preparation for the real cross-chunk retreat fixture.
 * Minecraft starts the test clock after its structure chunks become ticking;
 * entity IO is separate and can still be pending. Extend that existing native
 * preparation barrier for this one template, before any actors or decisions.
 * The native predicate, twenty-tick placement warmup and forty-tick test limit
 * remain intact. A separate real-time IO deadline reports a native test failure
 * if preparation stalls. All other tests keep their original preparation.
 */
@Mixin(GameTestInfo.class)
public abstract class RetreatLanePreparationMixin {
    @Shadow public abstract String getStructureName();
    @Shadow public abstract ServerLevel getLevel();
    @Shadow public abstract void fail(Throwable error);
    @Shadow @Final private Collection<GameTestListener> listeners;
    @Unique private static final long huntersgates$preparationLimitNanos = TimeUnit.SECONDS.toNanos(30);
    @Unique private int huntersgates$retreatPreparationChecks;
    @Unique private long huntersgates$retreatPreparationStarted;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;allMatch(Ljava/util/function/Predicate;)Z"), require = 1)
    private boolean huntersgates$awaitRetreatEntityIo(Stream<ChunkPos> chunks, Predicate<ChunkPos> nativeReady,
            Operation<Boolean> original, @Local(argsOnly = true) GameTestRunner runner) {
        if (!"huntersgates:retreat_lane".equals(getStructureName())) {
            return original.call(chunks, nativeReady);
        }
        var required = chunks.toList();
        long now = System.nanoTime();
        if (huntersgates$retreatPreparationChecks == 0) huntersgates$retreatPreparationStarted = now;
        boolean ticking = original.call(required.stream(), nativeReady);
        long loaded = required.stream().filter(chunk -> getLevel().areEntitiesLoaded(chunk.toLong())).count();
        boolean ready = ticking && loaded == required.size();
        long elapsed = now - huntersgates$retreatPreparationStarted;
        if (huntersgates$retreatPreparationChecks++ == 0 || ready) {
            System.out.println("HG_RETREAT_NATIVE_PREPARATION chunks=" + required.size()
                    + " loaded=" + loaded + " ticking=" + ticking + " ready=" + ready
                    + " checks=" + huntersgates$retreatPreparationChecks
                    + " waitedMillis=" + TimeUnit.NANOSECONDS.toMillis(elapsed));
        }
        if (!ready && elapsed >= huntersgates$preparationLimitNanos) {
            String pending = required.stream().filter(chunk -> !nativeReady.test(chunk)
                            || !getLevel().areEntitiesLoaded(chunk.toLong()))
                    .map(chunk -> chunk + "/loaded=" + getLevel().areEntitiesLoaded(chunk.toLong())
                            + "/ticking=" + nativeReady.test(chunk)).toList().toString();
            fail(new GameTestAssertException("Native retreat preparation stalled for 30 seconds before actors: " + pending));
            // The native tick body is skipped by this false preparation result.
            // Deliver its normal failure notification here, exactly once; fail()
            // marks the test done, so later native ticks cannot re-enter this gate.
            var info = (GameTestInfo) (Object) this;
            listeners.forEach(listener -> listener.testFailed(info, runner));
        }
        return ready;
    }
}
