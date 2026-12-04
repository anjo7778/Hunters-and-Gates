package com.huntersandgates.worldgen.living.mixin;

import com.huntersandgates.worldgen.LivingNativeChunkPersistence;
import com.huntersandgates.worldgen.LivingNativeStorageAccess;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.ChunkStorage;
import net.minecraft.world.level.chunk.storage.IOWorker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ChunkStorage.class)
public abstract class LivingChunkStorageMixin implements LivingNativeStorageAccess.ChunkStorageOwner {
    @Shadow @Final private IOWorker worker;

    @Override public IOWorker huntersgates$livingWorker() { return worker; }

    @WrapMethod(method = "write")
    private CompletableFuture<Void> huntersgates$observeLivingSave(ChunkPos position, CompoundTag tag,
                                                                   Operation<CompletableFuture<Void>> original) {
        return LivingNativeChunkPersistence.observeNativeWrite((ChunkStorage) (Object) this, position, tag,
                () -> original.call(position, tag));
    }
}
