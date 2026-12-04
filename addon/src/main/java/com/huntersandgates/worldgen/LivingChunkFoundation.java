package com.huntersandgates.worldgen;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Experimental per-chunk foundation provenance and construction receipt.
 * Only explicit callers can write this attachment. It is NOT a scheduler,
 * a live generation policy, a durable write-ahead log or a retrofit API.
 * In particular, captureOriginal must run at the original CARVERS publication
 * boundary, before ANY neighboring FEATURES writer can mutate this chunk.
 */
public final class LivingChunkFoundation {
    public static final int SCHEMA = 1;
    public static final String POLICY = "living_chunk_foundation_v1";
    public enum Stage { CAPTURED, WRITING, COMPLETE, EMPTY, FAILED }
    private static final int NONE = Integer.MIN_VALUE;
    private static final Set<String> FIELDS = Set.of("schema", "policy", "geometry",
            "x", "z", "min_y", "height", "anchors", "stage", "protect_min", "protect_max", "sha256");

    private LivingChunkFoundation() {}

    public static final class Receipt {
        private final String geometry;
        private final int x, z, minY, height, protectMin, protectMax;
        private final long[] anchors;
        private final Stage stage;
        private final Tag preserved;

        private Receipt(String geometry, int x, int z, int minY, int height,
                        long[] anchors, Stage stage, int protectMin, int protectMax) {
            if (geometry == null || !geometry.matches("[0-9a-f]{64}")
                    || height < 16 || height > 1024 || height % 16 != 0
                    || minY < -4096 || (long) minY + height > 4096
                    || anchors == null || anchors.length > height * 4
                    || anchors.length > 0 && anchors[anchors.length - 1] == 0
                    || stage == null)
                throw new IllegalArgumentException("Invalid local foundation receipt");
            if (stage == Stage.COMPLETE
                    ? protectMin < minY || protectMax >= minY + height || protectMin > protectMax
                    : protectMin != NONE || protectMax != NONE)
                throw new IllegalArgumentException("Invalid construction protection envelope");
            this.geometry = geometry;
            this.x = x; this.z = z; this.minY = minY; this.height = height;
            this.anchors = anchors.clone(); this.stage = stage;
            this.protectMin = protectMin; this.protectMax = protectMax;
            this.preserved = null;
        }

        private Receipt(Tag preserved) {
            this.preserved = preserved.copy();
            geometry = ""; x = z = minY = height = 0;
            anchors = new long[0]; stage = Stage.FAILED;
            protectMin = protectMax = NONE;
        }

        private void requireOwner(ChunkAccess chunk) {
            if (preserved != null) throw new IllegalStateException("Unusable local foundation receipt is preserved");
            if (x != chunk.getPos().x || z != chunk.getPos().z
                    || minY != chunk.getMinBuildHeight() || height != chunk.getHeight())
                throw new IllegalArgumentException("Local foundation receipt belongs to different native terrain");
        }

        public Stage stage() {
            if (preserved != null) throw new IllegalStateException("Unusable local foundation receipt");
            return stage;
        }

        private Receipt transition(Stage next, int low, int high) {
            return new Receipt(geometry, x, z, minY, height, anchors, next, low, high);
        }

        private String checksum() {
            try {
                var digest = MessageDigest.getInstance("SHA-256");
                digest.update(POLICY.getBytes(StandardCharsets.US_ASCII));
                digest.update(geometry.getBytes(StandardCharsets.US_ASCII));
                var header = ByteBuffer.allocate(8 * Integer.BYTES);
                header.putInt(SCHEMA).putInt(x).putInt(z).putInt(minY).putInt(height)
                        .putInt(protectMin).putInt(protectMax).putInt(anchors.length);
                digest.update(header.array());
                digest.update(stage.name().getBytes(StandardCharsets.US_ASCII));
                var data = ByteBuffer.allocate(anchors.length * Long.BYTES);
                for (long word : anchors) data.putLong(word);
                digest.update(data.array());
                return HexFormat.of().formatHex(digest.digest());
            } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
        }

        private CompoundTag encode() {
            var tag = new CompoundTag();
            tag.putInt("schema", SCHEMA); tag.putString("policy", POLICY);
            tag.putString("geometry", geometry); tag.putInt("x", x); tag.putInt("z", z);
            tag.putInt("min_y", minY); tag.putInt("height", height);
            tag.putLongArray("anchors", anchors.clone()); tag.putString("stage", stage.name());
            tag.putInt("protect_min", protectMin); tag.putInt("protect_max", protectMax);
            tag.putString("sha256", checksum());
            return tag;
        }
    }

    private static Receipt decode(Tag raw, ChunkAccess chunk) {
        if (!(raw instanceof CompoundTag tag) || !tag.getAllKeys().equals(FIELDS)
                || integer(tag, "schema") != SCHEMA || !POLICY.equals(string(tag, "policy"))
                || !tag.contains("anchors", Tag.TAG_LONG_ARRAY))
            throw new IllegalArgumentException("Unknown local foundation receipt");
        int height = integer(tag, "height");
        if (height < 16 || height > 1024 || tag.getLongArray("anchors").length > height * 4)
            throw new IllegalArgumentException("Oversized local foundation anchor mask");
        var receipt = new Receipt(string(tag, "geometry"), integer(tag, "x"), integer(tag, "z"),
                integer(tag, "min_y"), height, tag.getLongArray("anchors"),
                Stage.valueOf(string(tag, "stage")), integer(tag, "protect_min"), integer(tag, "protect_max"));
        receipt.requireOwner(chunk);
        if (!receipt.checksum().equals(string(tag, "sha256")))
            throw new IllegalArgumentException("Local foundation checksum mismatch");
        return receipt;
    }

    private static int integer(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_INT)) throw new IllegalArgumentException("Missing foundation integer");
        return tag.getInt(key);
    }
    private static String string(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_STRING) || tag.getString(key).length() > 128)
            throw new IllegalArgumentException("Invalid foundation string");
        return tag.getString(key);
    }

    private static final IAttachmentSerializer<Tag, Receipt> SERIALIZER = new IAttachmentSerializer<>() {
        @Override public Receipt read(IAttachmentHolder holder, Tag tag, HolderLookup.Provider provider) {
            try {
                if (!(holder instanceof ChunkAccess chunk))
                    throw new IllegalArgumentException("Local foundation receipt belongs to a chunk");
                return decode(tag, chunk);
            } catch (RuntimeException invalid) { return new Receipt(tag); }
        }
        @Override public Tag write(Receipt receipt, HolderLookup.Provider provider) {
            return receipt.preserved != null ? receipt.preserved.copy() : receipt.encode();
        }
    };

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<Receipt>> RECEIPT = ATTACHMENTS.register("living_foundation_receipt", () ->
            AttachmentType.<Receipt>builder(() -> { throw new IllegalStateException("Original foundation receipt is missing"); })
                    .serialize(SERIALIZER).build());

    private static void requireCity(ChunkAccess chunk, CitySitePlan geometry) {
        if (geometry.cityAtChunk(chunk.getPos().x, chunk.getPos().z).isEmpty())
            throw new IllegalArgumentException("Chunk is outside the canonical planned city");
    }

    private static Receipt required(ChunkAccess chunk, CitySitePlan geometry) {
        requireCity(chunk, geometry);
        if (!chunk.hasData(RECEIPT)) throw new IllegalStateException("Missing original foundation receipt");
        var receipt = chunk.getData(RECEIPT);
        receipt.requireOwner(chunk);
        if (!geometry.fingerprint().equals(receipt.geometry))
            throw new IllegalArgumentException("Foundation receipt belongs to different city geometry");
        ModernTerrainBaseline.required(chunk);
        return receipt;
    }

    private static void publish(ChunkAccess chunk, Receipt receipt) {
        chunk.setData(RECEIPT, receipt);
        chunk.setUnsaved(true);
    }

    /**
     * Capture both native original snapshots exactly once. A preexisting
     * baseline without a matching receipt is not authorization to recapture
     * anchors from possibly modified live CARVERS blocks.
     */
    public static void captureOriginal(ChunkAccess chunk, CitySitePlan geometry, HolderLookup.Provider registries) {
        synchronized (chunk) {
            requireCity(chunk, geometry);
            if (chunk.getPersistedStatus() != ChunkStatus.CARVERS
                    || chunk.hasData(RECEIPT) || chunk.hasData(ModernTerrainBaseline.BASELINE))
                throw new IllegalStateException("Foundation capture requires a fresh original CARVERS publication");
            int height = chunk.getHeight(), minY = chunk.getMinBuildHeight();
            if (height < 16 || height > 1024 || height % 16 != 0
                    || minY < -4096 || (long) minY + height > 4096)
                throw new IllegalArgumentException("Unsupported local foundation height envelope");
            var terrain = CityFoundations.captureTerrain(chunk);
            if (!ModernTerrainBaseline.capture(chunk, registries))
                throw new IllegalStateException("Original baseline was already captured");
            publish(chunk, new Receipt(geometry.fingerprint(), chunk.getPos().x, chunk.getPos().z,
                    chunk.getMinBuildHeight(), chunk.getHeight(), CityFoundations.anchorWords(terrain),
                    Stage.CAPTURED, NONE, NONE));
        }
    }

    /** Enter before any actual construction write; the future caller owns failure propagation. */
    public static void start(ChunkAccess chunk, CitySitePlan geometry) {
        synchronized (chunk) {
            var r = required(chunk, geometry);
            if (r.stage != Stage.CAPTURED || chunk.getPersistedStatus() != ChunkStatus.CARVERS)
                throw new IllegalStateException("Local construction cannot be replayed or started on generated terrain");
            publish(chunk, r.transition(Stage.WRITING, NONE, NONE));
        }
    }

    /** Use the same native support kernel with the original persisted anchor mask. */
    public static CityFoundations.Result finish(ChunkAccess chunk, CitySitePlan geometry,
                                                  int[] floors, String kind, int groundY, int maximumY) {
        synchronized (chunk) {
            var r = required(chunk, geometry);
            if (r.stage != Stage.WRITING) throw new IllegalStateException("No active local construction");
            try {
                if (chunk.getPersistedStatus() != ChunkStatus.CARVERS
                        || !("building".equals(kind) || "street".equals(kind))
                        || groundY < r.minY || groundY >= r.minY + r.height
                        || maximumY < groundY || maximumY >= r.minY + r.height
                        || floors == null || floors.length != 256)
                    throw new IllegalArgumentException("Invalid local construction output");
                int[] requested = floors.clone();
                for (int floor : requested) if (floor != CityFoundations.NO_FLOOR && floor > maximumY)
                    throw new IllegalArgumentException("Foundation floor exceeds its protection volume");
                var result = CityFoundations.support(chunk, CityFoundations.restoreAnchors(chunk, r.anchors),
                        requested, kind, groundY);
                if (result.supportedColumns() == 0)
                    throw new IllegalStateException("Native local construction has no supported floor");
                publish(chunk, r.transition(Stage.COMPLETE, result.minimumSupportY(), maximumY));
                return result;
            } catch (RuntimeException | Error failed) {
                publish(chunk, r.transition(Stage.FAILED, NONE, NONE));
                throw failed;
            }
        }
    }

    /** Only the actual native no-construction callback may report an empty output. */
    public static void finishEmpty(ChunkAccess chunk, CitySitePlan geometry) {
        synchronized (chunk) {
            var r = required(chunk, geometry);
            if (r.stage != Stage.WRITING || chunk.getPersistedStatus() != ChunkStatus.CARVERS)
                throw new IllegalStateException("No active local construction");
            publish(chunk, r.transition(Stage.EMPTY, NONE, NONE));
        }
    }

    public static void fail(ChunkAccess chunk, CitySitePlan geometry) {
        synchronized (chunk) {
            var r = required(chunk, geometry);
            if (r.stage != Stage.WRITING) throw new IllegalStateException("No active local construction");
            publish(chunk, r.transition(Stage.FAILED, NONE, NONE));
        }
    }

    /** Saved partial writes are not replayable. Completion must match native status. */
    public static Stage requireReopen(ChunkAccess chunk, CitySitePlan geometry) {
        var r = required(chunk, geometry);
        if (r.stage == Stage.CAPTURED && chunk.getPersistedStatus() == ChunkStatus.CARVERS) return r.stage;
        if ((r.stage == Stage.COMPLETE || r.stage == Stage.EMPTY)
                && !chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES)) return r.stage;
        throw new IllegalStateException("Local construction receipt and saved native status are incomplete or inconsistent");
    }

    /**
     * A read-only building-volume query for a future native generation guard.
     * Must NOT be used to block player actions. Incomplete writers fail closed.
     * The caller must enforce native scope/ownership and handle missing receipts.
     */
    public static boolean protects(ChunkAccess chunk, CitySitePlan geometry, int y) {
        var r = required(chunk, geometry);
        if (r.stage == Stage.WRITING || r.stage == Stage.FAILED)
            throw new IllegalStateException("Unfinished local construction must not be bypassed");
        return r.stage == Stage.COMPLETE && y >= r.protectMin && y <= r.protectMax;
    }
}
