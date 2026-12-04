package com.huntersandgates.society.mixin;

import java.io.File;
import java.util.Map;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Resolve the actual native SavedData instance's file, without guessing its ID. */
@Mixin(DimensionDataStorage.class)
public interface WorkshopDataStorageAccessor {
    @Accessor("cache") Map<String,SavedData> huntersgates$cachedData();
    @Invoker("getDataFile") File huntersgates$dataFile(String key);
}
