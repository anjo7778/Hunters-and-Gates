package com.huntersandgates.city.infrastructure;

import com.huntersandgates.HuntersGates;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Original native CARVERS terrain, captured before its completion future is
 * published. It contains no world, chunk, live block entity or mutable section
 * references. Exterior FEATURES reads can use this immutable context without
 * observing a neighboring origin's later decoration or first-party foundations.
 */
public final class ModernTerrainBaseline {
    public static final String POLICY = "original_native_carvers_v1";
    public static final int SCHEMA = 1;
    public static final int MAX_SECTIONS = 64;
    public static final int MAX_BLOCK_ENTITIES = 4096;
    /** Native Tag.sizeInBytes budgets, including its conservative object overhead. */
    public static final long MAX_BLOCK_ENTITY_NBT_BYTES = 2L * 1024 * 1024;
    public static final long MAX_ATTACHMENT_NBT_BYTES = 8L * 1024 * 1024;
    private static final Set<String> FIELDS = Set.of("schema", "policy", "x", "z", "min_y", "height", "sections", "block_entities");
    // The authoritative palettes stay with their original native chunk. Cache
    // only a bounded set of duplicate encodings, independent of loaded-world size.
    private static final BoundedIdentityCache<Baseline,CompoundTag> ENCODED =
            new BoundedIdentityCache<>(128,16L*1024*1024);
    private static final Codec<PalettedContainer<BlockState>> PALETTE_CODEC = PalettedContainer.codecRW(
            Block.BLOCK_STATE_REGISTRY, BlockState.CODEC, PalettedContainer.Strategy.SECTION_STATES, Blocks.AIR.defaultBlockState());

    /** Strict codec: partial/defaulted block states are never accepted. */
    public static final Codec<Baseline> CODEC = CompoundTag.CODEC.flatXmap(tag -> {
        try { return DataResult.success(decode(tag)); }
        catch (RuntimeException invalid) { return DataResult.error(() -> "Invalid original CARVERS baseline: " + invalid.getMessage()); }
    }, baseline -> {
        try { return DataResult.success(baseline.encode()); }
        catch (RuntimeException invalid) { return DataResult.error(() -> "Cannot encode original CARVERS baseline: " + invalid.getMessage()); }
    });

    private static final IAttachmentSerializer<Tag, Baseline> SERIALIZER = new IAttachmentSerializer<>() {
        @Override public Baseline read(IAttachmentHolder holder, Tag tag, HolderLookup.Provider provider) {
            // Keep malformed payloads attached as unusable data. A failing codec
            // must not be silently dropped by attachment loading and recaptured.
            var result = CODEC.parse(NbtOps.INSTANCE, tag);
            var value = result.result();
            if (value.isEmpty()) return Baseline.invalid(tag, result.error().map(DataResult.Error::message).orElse("Unrecognized baseline payload"));
            try {
                if (!(holder instanceof ChunkAccess chunk)) throw new IllegalArgumentException("Terrain baseline belongs to a chunk");
                value.get().requireOwner(chunk);
                return value.get();
            } catch (RuntimeException invalid) { return Baseline.invalid(tag, invalid.getMessage()); }
        }
        @Override public Tag write(Baseline baseline, HolderLookup.Provider provider) {
            if (baseline.preserved != null) return baseline.preserved.copy();
            return baseline.encode();
        }
    };

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<Baseline>> BASELINE = ATTACHMENTS.register("modern_carvers_baseline", () ->
            AttachmentType.<Baseline>builder(() -> { throw new IllegalStateException("Original CARVERS terrain has not been captured"); })
                    .serialize(SERIALIZER).build());

    private ModernTerrainBaseline() {}

    /** Only useful when the chunk has no native block-entity NBT to serialize. */
    public static boolean capture(ChunkAccess chunk) { return capture(chunk, null); }

    /**
     * Called at native CARVERS completion, before publishing that future. Returns
     * true only for a newly captured snapshot. Loading later statuses requires an
     * existing valid snapshot; existing terrain is never used to reconstruct it.
     */
    public static boolean capture(ChunkAccess chunk, @Nullable HolderLookup.Provider provider) {
        synchronized (chunk) {
            if (chunk.hasData(BASELINE)) { required(chunk); return false; }
            if (chunk.getPersistedStatus() != ChunkStatus.CARVERS) {
                throw new IllegalStateException("Original CARVERS baseline is missing at " + chunk.getPos()
                        + " in native status " + chunk.getPersistedStatus());
            }
            int minY = chunk.getMinBuildHeight(), height = chunk.getHeight();
            validateEnvelope(minY, height, chunk.getSectionsCount());
            var states = new ArrayList<PalettedContainer<BlockState>>(chunk.getSectionsCount());
            for (var section : chunk.getSections()) states.add(section.getStates().copy());
            var entities = new ArrayList<CompoundTag>();
            var positions = new ArrayList<>(chunk.getBlockEntitiesPos());
            positions.sort(Comparator.naturalOrder());
            if (positions.size() > MAX_BLOCK_ENTITIES) throw new IllegalStateException("Original CARVERS block-entity count exceeds its saved budget");
            if (!positions.isEmpty() && provider == null) throw new IllegalStateException("Native registry lookup is required to preserve CARVERS block entities");
            for (var position : positions) {
                var tag = chunk.getBlockEntityNbtForSaving(position, provider);
                if (tag == null) throw new IllegalStateException("Original CARVERS block entity has no serializable NBT at " + position);
                if (!position.equals(entityPosition(tag))) throw new IllegalStateException("Original CARVERS block-entity NBT position changed at " + position);
                entities.add(tag);
            }
            var baseline = new Baseline(chunk.getPos().x, chunk.getPos().z, minY, height, states, entities);
            // Verify the complete storage budget before a feature can depend on a
            // snapshot that would later be impossible to persist.
            baseline.encode();
            chunk.setData(BASELINE, baseline);
            chunk.setUnsaved(true);
            return true;
        }
    }

    public static Baseline required(ChunkAccess chunk) {
        if (!chunk.hasData(BASELINE)) throw new IllegalStateException("Missing original CARVERS terrain at " + chunk.getPos());
        var baseline = chunk.getData(BASELINE);
        baseline.requireOwner(chunk);
        return baseline;
    }

    public static final class Baseline {
        private final int chunkX, chunkZ, minY, height;
        private final List<PalettedContainer<BlockState>> sections;
        private final boolean[] emptySections;
        private final Map<BlockPos, CompoundTag> blockEntities;
        private final Map<Heightmap.Types, int[]> heights = new ConcurrentHashMap<>();
        private final long blockEntityNbtBytes;
        private volatile long encodedNbtBytes = -1;
        private final Tag preserved;
        private final String invalidReason;

        private Baseline(int chunkX, int chunkZ, int minY, int height, List<PalettedContainer<BlockState>> sections, List<CompoundTag> entities) {
            validateEnvelope(minY, height, sections.size());
            this.chunkX = chunkX; this.chunkZ = chunkZ; this.minY = minY; this.height = height;
            this.sections = List.copyOf(sections);
            emptySections = new boolean[sections.size()];
            for (int i = 0; i < sections.size(); i++) {
                final int index = i;
                emptySections[i] = true;
                sections.get(i).count((state, count) -> {
                    if (count > 0 && (!state.isEmpty() || !state.getFluidState().isEmpty())) emptySections[index] = false;
                });
            }
            if (entities.size() > MAX_BLOCK_ENTITIES) throw new IllegalArgumentException("Too many original CARVERS block entities");
            var frozenEntities = new HashMap<BlockPos, CompoundTag>();
            long bytes = 0;
            for (var tag : entities) {
                var position = entityPosition(tag);
                requirePosition(position);
                if (position.getY() < minY || position.getY() >= (long) minY + height) throw new IllegalArgumentException("CARVERS block entity outside saved height");
                if (!rawBlockState(position.getX() & 15, position.getY(), position.getZ() & 15).hasBlockEntity()) {
                    throw new IllegalArgumentException("CARVERS block-entity NBT has no corresponding native entity block at " + position);
                }
                if (!tag.contains("id", Tag.TAG_STRING) || tag.getString("id").isBlank()) throw new IllegalArgumentException("Missing CARVERS block-entity id");
                bytes = Math.addExact(bytes, checkedSize(tag));
                if (bytes > MAX_BLOCK_ENTITY_NBT_BYTES) throw new IllegalArgumentException("CARVERS block-entity NBT exceeds its saved budget");
                if (frozenEntities.putIfAbsent(position, tag.copy()) != null) throw new IllegalArgumentException("Duplicate CARVERS block-entity position");
            }
            blockEntities = Map.copyOf(frozenEntities);
            blockEntityNbtBytes = bytes;
            preserved = null; invalidReason = "";
        }

        private Baseline(Tag preserved, String reason) {
            chunkX = chunkZ = minY = height = 0;
            sections = List.of(); emptySections = new boolean[0]; blockEntities = Map.of(); blockEntityNbtBytes = 0;
            this.preserved = preserved.copy(); invalidReason = reason;
        }
        private static Baseline invalid(Tag tag, String reason) { return new Baseline(tag, reason); }
        private void requireHealthy() {
            if (preserved != null) throw new IllegalStateException("Original CARVERS payload is preserved but unusable: " + invalidReason);
        }
        private void requireOwner(ChunkAccess chunk) {
            requireHealthy();
            if (chunk.getPos().x != chunkX || chunk.getPos().z != chunkZ || chunk.getMinBuildHeight() != minY
                    || chunk.getHeight() != height || chunk.getSectionsCount() != sections.size()) {
                throw new IllegalStateException("Original CARVERS baseline does not match its native chunk identity or vertical envelope");
            }
        }
        private void requirePosition(BlockPos position) {
            if (Math.floorDiv(position.getX(), 16) != chunkX || Math.floorDiv(position.getZ(), 16) != chunkZ) {
                throw new IllegalArgumentException("Original CARVERS read belongs to another chunk: " + position);
            }
        }

        public ChunkPos position() { requireHealthy(); return new ChunkPos(chunkX, chunkZ); }
        public int minY() { requireHealthy(); return minY; }
        public int height() { requireHealthy(); return height; }
        public int sectionCount() { requireHealthy(); return sections.size(); }
        public int blockEntityCount() { requireHealthy(); return blockEntities.size(); }
        public long blockEntityNbtBytes() { requireHealthy(); return blockEntityNbtBytes; }

        /** Matches original ProtoChunk reads, including empty-section and outside-height behavior. */
        public BlockState blockState(BlockPos position) {
            requireHealthy();
            int y = position.getY();
            if (y < minY || y >= (long) minY + height) return Blocks.VOID_AIR.defaultBlockState();
            int index = (y - minY) >> 4;
            return emptySections[index] ? Blocks.AIR.defaultBlockState() : sections.get(index).get(position.getX() & 15, y & 15, position.getZ() & 15);
        }
        public FluidState fluidState(BlockPos position) {
            requireHealthy();
            if (position.getY() < minY || position.getY() >= (long) minY + height) return Fluids.EMPTY.defaultFluidState();
            return blockState(position).getFluidState();
        }
        /** Native ChunkAccess height: highest matching Y, or minY-1; input coordinates may be local. */
        public int height(Heightmap.Types type, int x, int z) {
            requireHealthy(); Objects.requireNonNull(type);
            return heights.computeIfAbsent(type, this::calculateHeights)[(z & 15) * 16 + (x & 15)];
        }
        private int[] calculateHeights(Heightmap.Types type) {
            var result = new int[256]; Arrays.fill(result, minY - 1);
            var predicate = type.isOpaque();
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                for (int y = minY + height - 1; y >= minY; y--) {
                    if (emptySections[(y - minY) >> 4]) { y = Math.floorDiv(y, 16) * 16; continue; }
                    if (predicate.test(rawBlockState(x, y, z))) { result[z * 16 + x] = y; break; }
                }
            }
            return result;
        }
        private BlockState rawBlockState(int x, int y, int z) { return sections.get((y - minY) >> 4).get(x, y & 15, z); }

        /** Exact native saved or pending NBT, including DUMMY tags; never a live block entity. */
        @Nullable public CompoundTag blockEntityNbt(BlockPos position) {
            requireHealthy();
            var tag = blockEntities.get(position);
            return tag == null ? null : tag.copy();
        }

        public LevelChunkSection section(int index, PalettedContainerRO<Holder<Biome>> currentImmutableBiomes) {
            requireHealthy(); Objects.checkIndex(index, sections.size()); Objects.requireNonNull(currentImmutableBiomes);
            return new ReadOnlySection(sections.get(index), currentImmutableBiomes);
        }

        /** Conservative native NBT object-size estimate, not an exact JVM heap measurement. */
        public long encodedNbtBytes() {
            requireHealthy();
            if (encodedNbtBytes < 0) encode();
            return encodedNbtBytes;
        }

        private synchronized CompoundTag encode() {
            requireHealthy();
            var cached=ENCODED.get(this);
            if (cached != null) return cached.copy();
            var tag = new CompoundTag();
            tag.putInt("schema", SCHEMA); tag.putString("policy", POLICY); tag.putInt("x", chunkX); tag.putInt("z", chunkZ);
            tag.putInt("min_y", minY); tag.putInt("height", height);
            var palettes = new ListTag();
            for (var section : sections) {
                Tag encoded = PALETTE_CODEC.encodeStart(NbtOps.INSTANCE, section).getOrThrow();
                if (!(encoded instanceof CompoundTag compound)) throw new IllegalStateException("Native section codec did not produce a compound");
                palettes.add(compound);
            }
            tag.put("sections", palettes);
            var entities = new ListTag();
            blockEntities.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> entities.add(entry.getValue().copy()));
            tag.put("block_entities", entities);
            long bytes = checkedSize(tag);
            if (bytes > MAX_ATTACHMENT_NBT_BYTES) throw new IllegalStateException("Original CARVERS attachment exceeds its saved budget");
            encodedNbtBytes = bytes;
            ENCODED.put(this,tag,bytes);
            return tag.copy();
        }
    }

    /** Actual native section interface with immutable terrain and permitted immutable biome reads. */
    private static final class ReadOnlySection extends LevelChunkSection {
        private ReadOnlySection(PalettedContainer<BlockState> states, PalettedContainerRO<Holder<Biome>> biomes) { super(states, biomes); }
        private UnsupportedOperationException immutable() { return new UnsupportedOperationException("Original CARVERS terrain is read-only"); }
        @Override public BlockState setBlockState(int x, int y, int z, BlockState state) { throw immutable(); }
        @Override public BlockState setBlockState(int x, int y, int z, BlockState state, boolean lock) { throw immutable(); }
        @Override public PalettedContainer<BlockState> getStates() { throw immutable(); }
        @Override public void read(FriendlyByteBuf buffer) { throw immutable(); }
        @Override public void readBiomes(FriendlyByteBuf buffer) { throw immutable(); }
        @Override public void fillBiomesFromNoise(BiomeResolver resolver, Climate.Sampler sampler, int x, int y, int z) { throw immutable(); }
        // Several origins may safely read the same frozen section concurrently.
        // Native BulkSectionAccess's exclusive mutable palette lock is unnecessary.
        @Override public void acquire() {}
        @Override public void release() {}
    }

    private static Baseline decode(CompoundTag tag) {
        if (checkedSize(tag) > MAX_ATTACHMENT_NBT_BYTES || !tag.getAllKeys().equals(FIELDS)) throw new IllegalArgumentException("Unexpected original CARVERS fields or size");
        for (String key : List.of("schema", "x", "z", "min_y", "height")) if (!tag.contains(key, Tag.TAG_INT)) throw new IllegalArgumentException("Invalid original CARVERS integer " + key);
        if (tag.getInt("schema") != SCHEMA || !tag.contains("policy", Tag.TAG_STRING) || !POLICY.equals(tag.getString("policy"))) throw new IllegalArgumentException("Unknown original CARVERS policy");
        if (!tag.contains("sections", Tag.TAG_LIST) || !tag.contains("block_entities", Tag.TAG_LIST)) throw new IllegalArgumentException("Missing original CARVERS lists");
        ListTag rawSections = (ListTag) tag.get("sections"), rawEntities = (ListTag) tag.get("block_entities");
        validateEnvelope(tag.getInt("min_y"), tag.getInt("height"), rawSections.size());
        if (rawSections.getElementType() != Tag.TAG_COMPOUND || rawEntities.size() > MAX_BLOCK_ENTITIES
                || !rawEntities.isEmpty() && rawEntities.getElementType() != Tag.TAG_COMPOUND) throw new IllegalArgumentException("Invalid original CARVERS list elements");
        var sections = new ArrayList<PalettedContainer<BlockState>>(rawSections.size());
        for (Tag raw : rawSections) {
            CompoundTag palette = (CompoundTag) raw;
            validatePackedSection(palette);
            var parsed = PALETTE_CODEC.parse(NbtOps.INSTANCE, palette);
            sections.add(parsed.result().orElseThrow(() -> new IllegalArgumentException(parsed.error().map(DataResult.Error::message).orElse("Invalid native section palette"))));
        }
        var entities = new ArrayList<CompoundTag>(rawEntities.size());
        for (Tag entity : rawEntities) entities.add((CompoundTag) entity);
        return new Baseline(tag.getInt("x"), tag.getInt("z"), tag.getInt("min_y"), tag.getInt("height"), sections, entities);
    }

    private static void validatePackedSection(CompoundTag section) {
        if (!section.getAllKeys().equals(Set.of("palette")) && !section.getAllKeys().equals(Set.of("palette", "data"))) throw new IllegalArgumentException("Unexpected native palette fields");
        if (!section.contains("palette", Tag.TAG_LIST)) throw new IllegalArgumentException("Missing native section palette");
        var palette = (ListTag) section.get("palette");
        if (palette.getElementType() != Tag.TAG_COMPOUND || palette.isEmpty() || palette.size() > 4096) throw new IllegalArgumentException("Invalid native palette length");
        var distinctStates = new HashSet<BlockState>();
        for (Tag entry : palette) {
            // Native BlockState codecs can accept a missing/default property or
            // ignore an unknown field without returning a hard error. Only the
            // exact native encoder's representation is a valid saved snapshot.
            var decoded = BlockState.CODEC.parse(NbtOps.INSTANCE, entry);
            var state = decoded.result().orElseThrow(() -> new IllegalArgumentException("Unknown or malformed native block state"));
            var canonical = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
            if (!entry.equals(canonical)) throw new IllegalArgumentException("Native palette state contains unknown, missing or noncanonical fields");
            if (!distinctStates.add(state)) throw new IllegalArgumentException("Native section palette contains duplicate states");
        }
        int bits = palette.size() == 1 ? 0 : Math.max(4, 32 - Integer.numberOfLeadingZeros(palette.size() - 1));
        if (bits == 0) {
            if (section.contains("data")) throw new IllegalArgumentException("Single-valued native palette has unexpected packed data");
            return;
        }
        if (!section.contains("data", Tag.TAG_LONG_ARRAY)) throw new IllegalArgumentException("Native palette has no packed block indices");
        long[] data = section.getLongArray("data");
        int perLong = 64 / bits, expected = (4096 + perLong - 1) / perLong;
        if (data.length != expected) throw new IllegalArgumentException("Native packed section has an incorrect length");
        long mask = (1L << bits) - 1;
        for (int i = 0; i < 4096; i++) if (((data[i / perLong] >>> ((i % perLong) * bits)) & mask) >= palette.size()) throw new IllegalArgumentException("Native packed section references a missing palette state");
    }

    private static void validateEnvelope(int minY, int height, int sections) {
        if ((minY & 15) != 0 || height <= 0 || (height & 15) != 0 || sections < 1 || sections > MAX_SECTIONS
                || height / 16 != sections || minY < DimensionType.MIN_Y || (long) minY + height > (long) DimensionType.MAX_Y + 1) {
            throw new IllegalArgumentException("Invalid original CARVERS vertical envelope");
        }
    }
    private static BlockPos entityPosition(CompoundTag tag) {
        for (String key : List.of("x", "y", "z")) if (!tag.contains(key, Tag.TAG_INT)) throw new IllegalArgumentException("Invalid CARVERS block-entity coordinate");
        return new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
    }
    private static long checkedSize(Tag tag) {
        long size = tag.sizeInBytes();
        if (size < 0) throw new IllegalArgumentException("Native NBT size overflow");
        return size;
    }
}
