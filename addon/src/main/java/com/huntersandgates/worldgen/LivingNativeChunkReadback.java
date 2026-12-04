package com.huntersandgates.worldgen;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;

/**
 * Exact native serialization witness for the nine potentially affected chunks
 * of a local feature transaction. No region-cache access, disk writes, chunk
 * loads, or changes to status/dirty flags are performed intentionally here.
 * The native persistence owner must retain exclusive access to these chunks
 * until durable storage has been flushed and independently read back.
 */
public final class LivingNativeChunkReadback {
    public static final int POLICY = 1;
    public static final long MAX_CHUNK_NBT = 16L * 1024 * 1024;
    public static final long MAX_TOTAL_NBT = 96L * 1024 * 1024;
    private static final String BASELINE = "huntersgates:modern_carvers_baseline";
    private static final String FOUNDATION = "huntersgates:living_foundation_receipt";

    private LivingNativeChunkReadback() {}

    @FunctionalInterface
    public interface DiskReader {
        CompoundTag read(ChunkPos position) throws IOException;
    }

    public static final class Witness {
        private final List<ChunkPos> positions;
        private final Map<Long, CompoundTag> expected;

        private Witness(List<ChunkPos> positions, Map<Long, CompoundTag> expected) {
            this.positions = List.copyOf(positions);
            this.expected = Map.copyOf(expected);
        }

        public List<ChunkPos> positions() { return positions; }

        /**
         * Read from independently reopened durable storage, not the live
         * chunk or an asynchronous write queue. The caller supplies that
         * storage authority; this method itself makes no fsync claim.
         * Exact equality is deliberately conservative: serializer drift
         * or additional mod mutations are rejected rather than ignored.
         */
        public void verify(DiskReader reader) throws IOException {
            Objects.requireNonNull(reader);
            for (var pos : positions) {
                var actual = reader.read(pos);
                if (actual == null || actual.sizeInBytes() > MAX_CHUNK_NBT
                        || !expected.get(pos.toLong()).equals(actual))
                    throw new IOException("Native saved chunk does not match its complete witness at " + pos);
            }
        }

        /** Defensive copy for isolated fixtures or a trusted storage owner. */
        public CompoundTag expectedAt(ChunkPos pos) {
            var tag = expected.get(pos.toLong());
            if (tag == null) throw new IllegalArgumentException("Chunk is outside the affected write set");
            return tag.copy();
        }
    }

    public static Witness capture(ServerLevel level, CitySitePlan geometry, ChunkPos origin,
                                  List<? extends ChunkAccess> affected) {
        Objects.requireNonNull(level);
        Objects.requireNonNull(geometry);
        Objects.requireNonNull(origin);
        Objects.requireNonNull(affected);
        if (!level.getServer().isSameThread() || !Level.OVERWORLD.equals(level.dimension()))
            throw new IllegalStateException("Native chunk serialization requires the owning overworld server thread");
        if (affected.size() != LivingLocalFeatureTransaction.AFFECTED_COUNT)
            throw new IllegalArgumentException("Expected exactly nine affected native chunks");
        Map<Long, ChunkAccess> byPosition = new HashMap<>();
        for (var chunk : affected) {
            if (chunk == null || byPosition.putIfAbsent(chunk.getPos().toLong(), chunk) != null)
                throw new IllegalArgumentException("Duplicate or missing affected chunk");
        }
        List<ChunkPos> positions = new ArrayList<>(9);
        Map<Long, CompoundTag> snapshots = new HashMap<>();
        long total = 0;
        int radius = ModernFeatureOrder.MUTABLE_RADIUS;
        for (int dz = -radius; dz <= radius; dz++) for (int dx = -radius; dx <= radius; dx++) {
            var pos = new ChunkPos(Math.addExact(origin.x, dx), Math.addExact(origin.z, dz));
            var chunk = byPosition.get(pos.toLong());
            if (chunk == null || !chunk.getPos().equals(pos)
                    || chunk.getMinBuildHeight() != level.getMinBuildHeight()
                    || chunk.getHeight() != level.getHeight()
                    || chunk.getPersistedStatus().isBefore(ChunkStatus.CARVERS)
                    || pos.equals(origin) && chunk.getPersistedStatus() != ChunkStatus.FEATURES)
                throw new IllegalArgumentException("Unexpected affected native chunk/status at " + pos);
            ModernTerrainBaseline.required(chunk);
            boolean city = geometry.cityAtChunk(pos.x, pos.z).isPresent();
            if (city) LivingChunkFoundation.requireReopen(chunk, geometry);
            else if (chunk.hasData(LivingChunkFoundation.RECEIPT))
                throw new IllegalStateException("Foreign urban receipt on exterior terrain");
            var attachments = chunk.writeAttachmentsToNBT(level.registryAccess());
            if (attachments == null || !attachments.contains(BASELINE)
                    || city != attachments.contains(FOUNDATION))
                throw new IllegalStateException("Required original terrain attachments cannot be serialized at " + pos);
            CompoundTag tag = ChunkSerializer.write(level, chunk);
            if (!tag.contains("xPos", Tag.TAG_INT) || !tag.contains("zPos", Tag.TAG_INT)
                    || tag.getInt("xPos") != pos.x || tag.getInt("zPos") != pos.z
                    || !tag.contains("Status", Tag.TAG_STRING)
                    || !tag.getString("Status").equals(
                            BuiltInRegistries.CHUNK_STATUS.getKey(chunk.getPersistedStatus()).toString()))
                throw new IllegalStateException("Native serializer changed chunk identity/status");
            // Require the actual native serializer to include the attachment
            // compound; never add our own shadow copy to the expected tag.
            if (tag.getAllKeys().stream().noneMatch(k -> attachments.equals(tag.get(k))))
                throw new IllegalStateException("Native serializer omitted exact original terrain attachments");
            long size = tag.sizeInBytes();
            total = Math.addExact(total, size);
            if (size > MAX_CHUNK_NBT || total > MAX_TOTAL_NBT)
                throw new IllegalStateException("Native chunk readback witness exceeds its fixed NBT budget");
            positions.add(pos);
            snapshots.put(pos.toLong(), tag.copy());
        }
        return new Witness(positions, snapshots);
    }
}
