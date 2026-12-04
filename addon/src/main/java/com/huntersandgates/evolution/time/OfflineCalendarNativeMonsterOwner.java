package com.huntersandgates.evolution.time;

import com.huntersandgates.monster.MonsterSocietySavedData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.IOUtilities;

/**
 * Production bridge to the original native ecology file, used only before its
 * world is loaded. The external startup barrier owns exclusion of level-load
 * listeners, native ticks, player admission and new queued writes. This bridge
 * drains pre-existing native IO before every durable observation/install and
 * rechecks the same barrier immediately before any replacement.
 */
public final class OfflineCalendarNativeMonsterOwner implements OfflineCalendarMonsterBatchOwner.NativeSnapshotOwner {
    private final Path file;
    private final long seed;
    private final BooleanSupplier exclusiveLease;

    private OfflineCalendarNativeMonsterOwner(Path file, long seed, BooleanSupplier exclusiveLease) {
        this.file = file; this.seed = seed; this.exclusiveLease = exclusiveLease;
    }

    /** An absent, unreadable or noncanonical selected ecology is a blocker, never a new empty owner. */
    public static OfflineCalendarNativeMonsterOwner beforeLevelLoad(Path worldRoot, long seed,
            BooleanSupplier exclusiveLease) throws IOException {
        Path root = Objects.requireNonNull(worldRoot).toAbsolutePath().normalize();
        Objects.requireNonNull(exclusiveLease);
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)
                || !Files.isDirectory(root.resolve("data"), LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Existing native world and data directory are required");
        var result = new OfflineCalendarNativeMonsterOwner(
                root.resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat"), seed, exclusiveLease);
        result.readDurable();
        return result;
    }

    @Override public CompoundTag readDurable() throws IOException {
        drain();
        var snapshot = MonsterSocietySavedData.readOfflineSnapshot(file, seed);
        requireLease();
        return snapshot;
    }

    @Override public void install(UUID batchId, CompoundTag expected, CompoundTag next) throws IOException {
        drain();
        MonsterSocietySavedData.installOfflineSnapshot(file, seed, batchId, expected, next, exclusiveLease);
        requireLease();
    }

    private void drain() throws IOException {
        requireLease();
        try { IOUtilities.waitUntilIOWorkerComplete(); }
        catch (RuntimeException failure) { throw new IOException("Pending native saves could not be drained", failure); }
        requireLease();
    }

    private void requireLease() throws IOException {
        if (!exclusiveLease.getAsBoolean()) throw new IOException("Native ecology access requires the exclusive startup barrier");
    }
}
