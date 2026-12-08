package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.CityWorldTellusLifecycle;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A claimed native job cannot repaint the existing city/road/facility owners. */
@Mixin(value=EarthChunkGenerator.class,remap=false)
public abstract class TellusOwnedChunkGuardMixin {
    @Shadow @Final private ConcurrentHashMap<Long,Long> terrainGenerationStamps;
    @Inject(method="applyPreparedTerrainRefinement",at=@At("HEAD"),cancellable=true,require=1)
    private void hg$preserveOwnedTerrain(ServerLevel level,LevelChunk chunk,@Coerce Object refinement,CallbackInfo ci){
        if(!CityWorldTellusLifecycle.protectedChunk(level,(EarthChunkGenerator)(Object)this,chunk.getPos()))return;
        // The native queue has already claimed/removed this job. Retire only its
        // exact native token; an older job must preserve a newer generation.
        long stamp=((TellusRefinementStampAccess)refinement).hg$generationStamp();
        terrainGenerationStamps.remove(chunk.getPos().toLong(),stamp);
        ci.cancel();
    }
    @Inject(method="applyPreparedChunkDetail",at=@At("HEAD"),cancellable=true,require=1)
    private void hg$preserveOwnedDetail(WorldGenLevel level,ChunkAccess chunk,@Coerce Object detail,List<BoundingBox> campPieces,CallbackInfo ci){
        if(CityWorldTellusLifecycle.protectedChunk(level,(EarthChunkGenerator)(Object)this,chunk.getPos()))ci.cancel();
    }
}
