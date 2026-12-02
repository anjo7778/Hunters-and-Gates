package com.huntersandgates.worldgen.lostcities.mixin;

import com.huntersandgates.worldgen.CityGenerationCoordinator;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The public getChunkFuture blocks on main; this invoker only admits native asynchronous work. */
@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheCityGenerationMixin implements CityGenerationCoordinator.ChunkSourceAccess {
    @Shadow @Final private DistanceManager distanceManager;
    @Shadow @Final public ServerLevel level;

    @Override @Invoker("getChunkFutureMainThread")
    public abstract CompletableFuture<ChunkResult<ChunkAccess>> huntersgates$requestChunk(int x, int z, ChunkStatus status, boolean create);

    @Override public DistanceManager huntersgates$distanceManager() { return distanceManager; }

    @Inject(method = "removeTicketsOnClosing", at = @At("TAIL"), require = 1)
    private void huntersgates$drainCityGeneration(CallbackInfo callback) {
        CityGenerationCoordinator.retainDrainingTickets(level);
    }
}
