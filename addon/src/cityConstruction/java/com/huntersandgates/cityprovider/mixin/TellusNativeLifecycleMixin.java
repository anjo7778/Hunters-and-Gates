package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.CityWorldTellusLifecycle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.yucareux.tellus.TellusCommon;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Restore the existing Tellus callbacks only for this admitted explicit native wrapper. */
@Mixin(value=TellusCommon.class,remap=false)
public abstract class TellusNativeLifecycleMixin {
    @WrapOperation(method="lambda$initializeRuntime$19",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerChunkCache;getGenerator()Lnet/minecraft/world/level/chunk/ChunkGenerator;",remap=true),require=1)
    private static ChunkGenerator hg$nativeTickOwner(ServerChunkCache source,Operation<ChunkGenerator> original,@Local ServerLevel level){
        return CityWorldTellusLifecycle.nativeOwner(level,original.call(source));
    }
    @WrapOperation(method="lambda$initializeRuntime$20",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerChunkCache;getGenerator()Lnet/minecraft/world/level/chunk/ChunkGenerator;",remap=true),require=1)
    private static ChunkGenerator hg$nativeUnloadOwner(ServerChunkCache source,Operation<ChunkGenerator> original,@Local(argsOnly=true) ServerLevel level){
        return CityWorldTellusLifecycle.nativeOwner(level,original.call(source));
    }
}
