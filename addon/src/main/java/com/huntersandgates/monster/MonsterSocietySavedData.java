package com.huntersandgates.monster;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Store the simulation and unfinished day cursor in the same Minecraft save record. */
public final class MonsterSocietySavedData extends SavedData {
    public static final String NAME = "huntersgates_monster_society";
    private static final long OFFLINE_FILE_BYTES = MonsterSocietyState.MAX_BYTES + 65_536L;
    private static final Set<String> NATIVE_ENVELOPE_KEYS = Set.of("data", "DataVersion");
    private static final Set<String> NATIVE_PAYLOAD_KEYS = Set.of("schema", "state");
    private final MonsterSocietyState state;
    private final CompoundTag quarantine;
    public MonsterSocietySavedData(MonsterSocietyState state) { this(state, null); setDirty(); }
    private MonsterSocietySavedData(MonsterSocietyState state, CompoundTag quarantine) {
        this.state = state; this.quarantine = quarantine;
    }
    public static MonsterSocietySavedData unreadable() { return new MonsterSocietySavedData(null, null); }
    public boolean healthy(long seed) { return state != null && state.seed() == seed; }
    public MonsterSocietyState state() {
        if (state == null) throw new IllegalStateException("Monster society data is read-only");
        return state;
    }
    public static MonsterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            if (!tag.getAllKeys().equals(NATIVE_PAYLOAD_KEYS) || !tag.contains("schema", Tag.TAG_INT)
                    || tag.getInt("schema") != 1 || !tag.contains("state", Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Unknown monster society schema");
            return new MonsterSocietySavedData(MonsterSocietyState.decode(tag.getByteArray("state")), null);
        } catch (RuntimeException invalid) {
            LogUtils.getLogger().error("Hunters & Gates preserved invalid monster society data: {}", invalid.getMessage());
            return new MonsterSocietySavedData(null, tag.copy());
        }
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (quarantine != null) return quarantine.copy();
        if (state == null) throw new IllegalStateException("Cannot overwrite unreadable monster society file");
        tag.putInt("schema", 1); tag.putByteArray("state", state.encode()); return tag;
    }

    /**
     * Reads the existing native owner without loading a world cache, recovering
     * physical leases or creating an absent ecology. Offline admission is only
     * allowed after an ordinary native save has produced the current canonical
     * payload. Older valid native schemas remain available to normal loading;
     * they are not silently migrated by this recovery path.
     */
    public static CompoundTag readOfflineSnapshot(Path nativeFile, long seed) throws IOException {
        return readOfflineEnvelope(nativeFile, seed).getCompound("data").copy();
    }

    /**
     * Synchronous installation owned by this same SavedData record, at its
     * original native path. The caller must hold the exclusive pre-level-load
     * barrier and drain older native IO before entering. No in-memory native
     * owner exists during this operation; normal level loading subsequently
     * reads this exact replacement into its original cache.
     *
     * Unlike the generic native asynchronous save helper, this transaction
     * refuses filesystems that cannot atomically replace the existing file.
     * Forced contents and atomic replacement qualify process interruption;
     * they do not claim portable directory/power-loss durability.
     */
    public static void installOfflineSnapshot(Path nativeFile, long seed, UUID batchId,
            CompoundTag expected, CompoundTag next, BooleanSupplier exclusiveLease) throws IOException {
        Objects.requireNonNull(batchId); Objects.requireNonNull(exclusiveLease);
        requireOfflineLease(exclusiveLease);
        var beforeState = validateOfflinePayload(expected, seed);
        var afterState = validateOfflinePayload(next, seed);
        if (beforeState.summary().pending() || afterState.summary().pending()
                || afterState.completedDay() < beforeState.completedDay()
                || !beforeState.difficulty().equals(afterState.difficulty())
                || !beforeState.essenceGrowth().policy().equals(afterState.essenceGrowth().policy())
                || beforeState.physicalGuards() != 0 || afterState.physicalGuards() != 0)
            throw new IOException("Native ecology installation requires complete, forward, unleased snapshots");
        var original = readOfflineEnvelope(nativeFile, seed);
        var actual = original.getCompound("data");
        if (actual.equals(next)) return;
        if (!actual.equals(expected)) throw new IOException("Native ecology changed before offline installation");
        var replacement = original.copy(); replacement.put("data", next.copy());
        Path temporary = Files.createTempFile(nativeFile.getParent(), NAME + "-offline-" + batchId + "-", ".tmp");
        try {
            NbtIo.writeCompressed(replacement, temporary);
            try (var channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
            if (!replacement.equals(readOfflineEnvelope(temporary, seed)))
                throw new IOException("Native ecology temporary snapshot failed exact readback");
            requireOfflineLease(exclusiveLease);
            if (!original.equals(readOfflineEnvelope(nativeFile, seed)))
                throw new IOException("Native ecology changed before atomic replacement");
            Files.move(temporary, nativeFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            if (!replacement.equals(readOfflineEnvelope(nativeFile, seed)))
                throw new IOException("Native ecology durable snapshot failed exact readback");
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static CompoundTag readOfflineEnvelope(Path file, long seed) throws IOException {
        Objects.requireNonNull(file);
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                || !Files.isDirectory(file.getParent(), LinkOption.NOFOLLOW_LINKS)
                || Files.size(file) > OFFLINE_FILE_BYTES)
            throw new IOException("Existing bounded native ecology save is required");
        try {
            var root = NbtIo.readCompressed(file, NbtAccounter.create(OFFLINE_FILE_BYTES));
            if (!root.getAllKeys().equals(NATIVE_ENVELOPE_KEYS)
                    || !root.contains("data", Tag.TAG_COMPOUND)
                    || !root.contains("DataVersion", Tag.TAG_INT) || root.getInt("DataVersion") <= 0)
                throw new IllegalArgumentException("Unknown native ecology envelope");
            validateOfflinePayload(root.getCompound("data"), seed);
            return root;
        } catch (RuntimeException invalid) {
            throw new IOException("Native ecology save preserved read-only", invalid);
        }
    }

    private static MonsterSocietyState validateOfflinePayload(CompoundTag tag, long seed) throws IOException {
        try {
            if (tag == null || !tag.getAllKeys().equals(NATIVE_PAYLOAD_KEYS)
                    || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1
                    || !tag.contains("state", Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Unknown native ecology payload");
            byte[] encoded = tag.getByteArray("state");
            var decoded = MonsterSocietyState.decode(encoded);
            if (decoded.seed() != seed || !Arrays.equals(encoded, decoded.encode()))
                throw new IllegalArgumentException("Foreign or noncanonical native ecology payload");
            return decoded;
        } catch (RuntimeException invalid) {
            throw new IOException("Native ecology payload preserved read-only", invalid);
        }
    }

    private static void requireOfflineLease(BooleanSupplier exclusiveLease) throws IOException {
        if (!exclusiveLease.getAsBoolean()) throw new IOException("Offline native ecology requires the exclusive startup barrier");
    }
}
