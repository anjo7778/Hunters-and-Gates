package com.huntersandgates.worldgen.living.mixin;

import com.huntersandgates.worldgen.LivingLocalFeatureTransaction;
import com.huntersandgates.worldgen.LivingNativeChunkReadback;
import com.huntersandgates.worldgen.LivingNativeStorageAccess;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** Every method runs inside the one native I/O mailbox that owns this cache. */
@Mixin(RegionFileStorage.class)
public abstract class LivingRegionFileStorageMixin implements LivingNativeStorageAccess.Regions {
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<RegionFile> regionCache;
    @Shadow @Final private Path folder;
    @Shadow private RegionFile getRegionFile(ChunkPos position) throws IOException {
        throw new AssertionError("Mixin shadow");
    }

    @Override public void huntersgates$livingPreflight(List<ChunkPos> positions) throws IOException {
        huntersgates$validatePositions(positions);
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Native region directory is missing or indirect");
        for (var pos : positions) {
            huntersgates$requireRegularOrMissing(huntersgates$regionPath(pos));
            huntersgates$requireRegularOrMissing(huntersgates$externalPath(pos));
        }
        // Detect unsupported directory durability before attempting any save.
        huntersgates$forceDirectory(folder);
        huntersgates$forceDirectory(folder.toAbsolutePath().getParent());
    }

    @Override public Map<Long, CompoundTag> huntersgates$livingReopenAndRead(List<ChunkPos> positions) throws IOException {
        huntersgates$livingPreflight(positions);
        var regions = new LinkedHashSet<Long>();
        for (var pos : positions) regions.add(ChunkPos.asLong(pos.getRegionX(), pos.getRegionZ()));
        for (long key : regions) {
            // Close and evict the ACTUAL cache entry on its owner. There is no
            // second RegionFile writer or stale in-memory header witness.
            var old = regionCache.remove(key);
            if (old != null) old.close();
        }
        for (var pos : positions) {
            huntersgates$forceExistingFile(huntersgates$regionPath(pos));
            var external = huntersgates$externalPath(pos);
            if (!Files.notExists(external, LinkOption.NOFOLLOW_LINKS))
                huntersgates$forceExistingFile(external);
        }
        // Native oversized-chunk writes rename .mcc files without forcing
        // them; include both external payloads and directory entries here.
        huntersgates$forceDirectory(folder);
        huntersgates$forceDirectory(folder.toAbsolutePath().getParent());
        Map<Long, CompoundTag> result = new HashMap<>();
        long total = 0;
        for (var pos : positions) {
            var region = getRegionFile(pos); // Native owner opens a fresh header.
            try (var input = region.getChunkDataInputStream(pos)) {
                if (input == null) throw new IOException("Native saved chunk is missing at " + pos);
                var tag = NbtIo.read(input, NbtAccounter.create(LivingNativeChunkReadback.MAX_CHUNK_NBT));
                total = Math.addExact(total, tag.sizeInBytes());
                if (total > LivingNativeChunkReadback.MAX_TOTAL_NBT)
                    throw new IOException("Native readback exceeds its aggregate NBT budget");
                result.put(pos.toLong(), tag);
            }
        }
        return Map.copyOf(result);
    }

    @Unique private static void huntersgates$validatePositions(List<ChunkPos> positions) throws IOException {
        if (positions.size() != LivingLocalFeatureTransaction.AFFECTED_COUNT
                || positions.stream().distinct().count() != LivingLocalFeatureTransaction.AFFECTED_COUNT)
            throw new IOException("Native durability requires exactly nine distinct chunks");
    }

    @Unique private Path huntersgates$regionPath(ChunkPos pos) {
        return folder.resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca");
    }

    @Unique private Path huntersgates$externalPath(ChunkPos pos) {
        return folder.resolve("c." + pos.x + "." + pos.z + ".mcc");
    }

    @Unique private static void huntersgates$requireRegularOrMissing(Path path) throws IOException {
        if (!Files.notExists(path, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Native region path is not a regular file: " + path.getFileName());
    }

    @Unique private static void huntersgates$forceExistingFile(Path path) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Native durability file is missing or indirect: " + path.getFileName());
        try (var channel = FileChannel.open(path, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
            channel.force(true);
        }
    }

    @Unique private static void huntersgates$forceDirectory(Path path) throws IOException {
        if (path == null || !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Native durability directory is missing or indirect");
        try (var channel = FileChannel.open(path, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            channel.force(true);
        }
    }
}
