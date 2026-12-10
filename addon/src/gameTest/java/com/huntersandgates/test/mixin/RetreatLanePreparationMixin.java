package com.huntersandgates.test.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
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
 * Development-only preparation for the real cross-chunk retreat fixture and
 * native Monarch lifecycle/campaign fixtures and the remote cue corridor.
 * Minecraft starts the test clock after its structure chunks become ticking;
 * entity IO is separate and can still be pending. Extend that existing native
 * preparation barrier before any actors or decisions.
 * The native predicate and each test's original tick limit remain intact.
 * A separate real-time IO deadline reports a native test failure
 * if preparation stalls. Other tests keep their original preparation.
 */
@Mixin(GameTestInfo.class)
public abstract class RetreatLanePreparationMixin {
    @Shadow public abstract String getStructureName();
    @Shadow public abstract ServerLevel getLevel();
    @Shadow public abstract net.minecraft.gametest.framework.TestFunction getTestFunction();
    @Shadow public abstract net.minecraft.core.BlockPos getStructureBlockPos();
    @Shadow public abstract void fail(Throwable error);
    @Shadow @Final private Collection<GameTestListener> listeners;
    @Unique private static final long huntersgates$preparationLimitNanos = TimeUnit.SECONDS.toNanos(30);
    @Unique private int huntersgates$retreatPreparationChecks;
    @Unique private long huntersgates$retreatPreparationStarted;
    @Unique private int huntersgates$remotePendingChunks;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;allMatch(Ljava/util/function/Predicate;)Z"), require = 1)
    private boolean huntersgates$awaitRetreatEntityIo(Stream<ChunkPos> chunks, Predicate<ChunkPos> nativeReady,
            Operation<Boolean> original, @Local(argsOnly = true) GameTestRunner runner) {
        boolean retreat="huntersgates:retreat_lane".equals(getStructureName());
        String batch=getTestFunction().batchName();
        boolean monarch=net.neoforged.fml.ModList.get().isLoaded("hunter_society")
                &&(batch.startsWith("monarch_solo_")||batch.startsWith("monarch_npc_succession"));
        boolean remoteCue="sans_remote_cue".equals(batch);
        if (!retreat&&!monarch&&!remoteCue) {
            return original.call(chunks, nativeReady);
        }
        var required = chunks.toList();
        long now = System.nanoTime();
        if (huntersgates$retreatPreparationChecks == 0) huntersgates$retreatPreparationStarted = now;
        boolean ticking = original.call(required.stream(), nativeReady);
        long loaded = required.stream().filter(chunk -> getLevel().areEntitiesLoaded(chunk.toLong())).count();
        boolean ready = ticking && loaded == required.size();
        if(monarch){
            // Extend vanilla's preparation barrier before actors, clocks and
            // helper callbacks start. Never add callbacks while GameTestInfo
            // is iterating its native scheduled-task map.
            var home=getStructureBlockPos().offset(2,2,1);var chunk=new ChunkPos(home);
            getLevel().getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.PORTAL,chunk,2,home);
            getLevel().getChunkAt(home);
            ready&=getLevel().isPositionEntityTicking(home)&&getLevel().areEntitiesLoaded(chunk.toLong())
                    &&com.huntersandgates.monarch.MonarchSoloTrials.prepareAvailableRoom(getLevel().getServer());
        }
        if(remoteCue){
            // The fixture's finite corridor extends beyond its structure.
            // Warm actual entity IO before actors and the ninety-tick clock,
            // using expiring vanilla tickets rather than permanent force flags.
            var base=new GameTestHelper((GameTestInfo)(Object)this)
                    .absolutePos(new net.minecraft.core.BlockPos(8,2,8));
            huntersgates$remotePendingChunks=0;
            for(int x=(base.getX()>>4)-1;x<=(base.getX()>>4)+1;x++)
                for(int z=(base.getZ()>>4)-1;z<=((base.getZ()+270)>>4)+1;z++){
                    var chunk=new ChunkPos(x,z);
                    getLevel().getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.PORTAL,chunk,2,base);
                    getLevel().getChunk(x,z);
                    if(!getLevel().areEntitiesLoaded(chunk.toLong())
                            ||!getLevel().isPositionEntityTicking(new net.minecraft.core.BlockPos(x<<4,base.getY(),z<<4)))
                        huntersgates$remotePendingChunks++;
                }
            ready&=huntersgates$remotePendingChunks==0;
        }
        long elapsed = System.nanoTime() - huntersgates$retreatPreparationStarted;
        if (huntersgates$retreatPreparationChecks++ == 0 || ready) {
            System.out.println((retreat?"HG_RETREAT_NATIVE_PREPARATION":remoteCue?"HG_REMOTE_CUE_NATIVE_PREPARATION":"HG_MONARCH_NATIVE_PREPARATION")+" chunks=" + required.size()
                    + " loaded=" + loaded + " ticking=" + ticking + " ready=" + ready
                    + " remotePending=" + huntersgates$remotePendingChunks
                    + " checks=" + huntersgates$retreatPreparationChecks
                    + " waitedMillis=" + TimeUnit.NANOSECONDS.toMillis(elapsed));
        }
        if (!ready && elapsed >= huntersgates$preparationLimitNanos) {
            String pending = required.stream().filter(chunk -> !nativeReady.test(chunk)
                            || !getLevel().areEntitiesLoaded(chunk.toLong()))
                    .map(chunk -> chunk + "/loaded=" + getLevel().areEntitiesLoaded(chunk.toLong())
                            + "/ticking=" + nativeReady.test(chunk)).toList().toString();
            fail(new GameTestAssertException("Native "+(retreat?"retreat":remoteCue?"remote cue":"Monarch")
                    +" preparation stalled for 30 seconds before actors: " + pending+" remotePending="+huntersgates$remotePendingChunks));
            // The native tick body is skipped by this false preparation result.
            // Deliver its normal failure notification here, exactly once; fail()
            // marks the test done, so later native ticks cannot re-enter this gate.
            var info = (GameTestInfo) (Object) this;
            listeners.forEach(listener -> listener.testFailed(info, runner));
        }
        return ready;
    }
}
