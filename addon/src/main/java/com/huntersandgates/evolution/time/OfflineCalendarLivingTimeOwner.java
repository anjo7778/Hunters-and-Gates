package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Original Living Time SavedData participant, loaded only after all owners commit. */
public final class OfflineCalendarLivingTimeOwner implements OfflineCalendarBatchCoordinator.Owner {
    private final Path file;
    private final long seed, nativeGameTime, departureEcologyDay;
    private final OfflineCalendarJournal journal;
    private final BooleanSupplier exclusive;

    public OfflineCalendarLivingTimeOwner(Path worldRoot, long seed, OfflineCalendarJournal journal,
            long nativeGameTime, long departureEcologyDay, BooleanSupplier exclusive) {
        this.file = Objects.requireNonNull(worldRoot).resolve("data").resolve(LivingTimeSavedData.NAME + ".dat");
        this.seed = seed; this.journal = Objects.requireNonNull(journal);
        this.nativeGameTime = nativeGameTime; this.departureEcologyDay = departureEcologyDay;
        this.exclusive = Objects.requireNonNull(exclusive);
        if (!journal.pending() || journal.worldSeed() != seed || nativeGameTime < 0 || departureEcologyDay < 0)
            throw new IllegalArgumentException("Living Time owner requires this world's frozen admission");
    }

    @Override public String id() { return "calendar_saved"; }

    @Override public CompoundTag readDurable() throws IOException {
        var root = OfflineCalendarNativeFile.read(file);
        if (!root.contains("data", Tag.TAG_COMPOUND)) throw new IOException("Missing original calendar SavedData envelope");
        var tag = root.getCompound("data"); validate(tag); return tag.copy();
    }

    @Override public OfflineCalendarBatchCoordinator.Work plan(OfflineCalendarBatchCoordinator.Slice slice,
            CompoundTag staged, int workBudget) throws IOException {
        if (workBudget < 1 || !journal.departure().equals(slice.departure())
                || slice.throughTicks() > journal.proposal().admittedNativeTicks())
            throw new IOException("Living Time slice differs from its frozen admission");
        var before = validate(staged);
        if (!before.position().equals(slice.from())) throw new IOException("Living Time differs from its committed cursor");
        var next = new LivingTimeState(seed, before.epoch(), before.settingsRevision(), before.settings(), slice.through(),
                nativeGameTime, slice.through().nativeDayTime(), LivingTimeState.PauseReason.NONE, before.ecology(), before.nativeBaseline());
        var tag = LivingTimeSavedData.create(next).save(new CompoundTag(), null);
        return new OfflineCalendarBatchCoordinator.Work(tag, 1, true, "");
    }

    @Override public void install(UUID batchId, CompoundTag expected, CompoundTag next) throws IOException {
        Objects.requireNonNull(batchId); validate(expected); validate(next);
        var root = OfflineCalendarNativeFile.read(file);
        var actual = root.getCompound("data");
        if (actual.equals(next)) return;
        if (!actual.equals(expected)) throw new IOException("Original Living Time owner diverged before installation");
        var replacement = root.copy(); replacement.put("data", next.copy());
        OfflineCalendarNativeFile.replace(file, root, replacement, exclusive);
        if (!readDurable().equals(next)) throw new IOException("Living Time owner failed durable readback");
    }

    private LivingTimeState validate(CompoundTag tag) throws IOException {
        var saved = LivingTimeSavedData.load(tag, null);
        if (!saved.healthy(seed)) throw new IOException("Original Living Time data is preserved read-only");
        var state = saved.state(); var departure = journal.departure();
        if (!state.settings().enabled() || state.pauseReason() != LivingTimeState.PauseReason.NONE
                || !state.epoch().equals(departure.clockEpoch()) || state.settingsRevision() != departure.settingsRevision()
                || !state.settings().equals(departure.settings()) || state.lastGameTime() != nativeGameTime
                || state.ecology().day(nativeGameTime, departure.position().civilDay()) != departureEcologyDay)
            throw new IOException("Original Living Time data differs from the frozen departure settings");
        return state;
    }
}
