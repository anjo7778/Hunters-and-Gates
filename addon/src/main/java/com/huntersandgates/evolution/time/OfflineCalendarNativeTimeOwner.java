package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.storage.ServerLevelData;

/** The original native solar fields; elapsed game time is an invariant, never advanced. */
public final class OfflineCalendarNativeTimeOwner implements OfflineCalendarBatchCoordinator.Owner {
    private static final Set<String> FIELDS = Set.of("schema", "world_seed", "game_time", "day_time", "fraction", "rate");
    private final Path file;
    private final long seed, nativeGameTime;
    private final OfflineCalendarJournal journal;
    private final BooleanSupplier exclusive;

    public OfflineCalendarNativeTimeOwner(Path worldRoot, long seed, OfflineCalendarJournal journal,
            long nativeGameTime, BooleanSupplier exclusive) {
        this.file = Objects.requireNonNull(worldRoot).resolve("level.dat");
        this.seed = seed; this.journal = Objects.requireNonNull(journal);
        this.nativeGameTime = nativeGameTime; this.exclusive = Objects.requireNonNull(exclusive);
        if (!journal.pending() || journal.worldSeed() != seed || nativeGameTime < 0)
            throw new IllegalArgumentException("Native solar owner requires this world's frozen admission");
    }

    @Override public String id() { return "calendar_native"; }
    @Override public CompoundTag readDurable() throws IOException {
        var value = snapshot(OfflineCalendarNativeFile.read(file), seed);
        if (value.getLong("game_time") != nativeGameTime) throw new IOException("Elapsed native time changed during offline recovery");
        return value;
    }

    @Override public OfflineCalendarBatchCoordinator.Work plan(OfflineCalendarBatchCoordinator.Slice slice,
            CompoundTag staged, int workBudget) throws IOException {
        if (workBudget < 1 || !journal.departure().equals(slice.departure())
                || slice.throughTicks() > journal.proposal().admittedNativeTicks())
            throw new IOException("Native solar slice differs from its admitted interval");
        validate(staged);
        if (!staged.equals(at(slice.from()))) throw new IOException("Native solar time differs from the committed cursor");
        return new OfflineCalendarBatchCoordinator.Work(at(slice.through()), 1, true, "");
    }

    @Override public void install(UUID batchId, CompoundTag expected, CompoundTag next) throws IOException {
        Objects.requireNonNull(batchId); validate(expected); validate(next);
        var root = OfflineCalendarNativeFile.read(file);
        var actual = snapshot(root, seed);
        if (actual.equals(next)) return;
        if (!actual.equals(expected)) throw new IOException("Original native solar fields diverged before installation");
        var replacement = root.copy();
        var data = replacement.getCompound("Data");
        data.putLong("DayTime", next.getLong("day_time"));
        data.putFloat("neoDayTimeFraction", next.getFloat("fraction"));
        data.putFloat("neoDayTimePerTick", next.getFloat("rate"));
        // Everything else, including Time, player data, weather, seed and mod extensions, remains byte-equivalent NBT.
        OfflineCalendarNativeFile.replace(file, root, replacement, exclusive);
        if (!readDurable().equals(next)) throw new IOException("Native solar installation did not verify");
    }

    public void synchronizeLoadedMetadata(ServerLevelData data) throws IOException {
        if (!exclusive.getAsBoolean()) throw new IOException("Native metadata synchronization lost exclusive ownership");
        var saved = readDurable();
        if (data.getGameTime() != nativeGameTime) throw new IOException("Loaded elapsed native time differs from its saved owner");
        data.setDayTime(saved.getLong("day_time"));
        data.setDayTimeFraction(saved.getFloat("fraction"));
        data.setDayTimePerTick(saved.getFloat("rate"));
    }

    /** The launcher already parsed level.dat before loadLevel; another provider may not change it underneath recovery. */
    public void verifyLoadedMetadata(ServerLevelData data) throws IOException {
        var saved = readDurable();
        if (data.getGameTime() != saved.getLong("game_time") || data.getDayTime() != saved.getLong("day_time")
                || Float.floatToIntBits(data.getDayTimeFraction()) != Float.floatToIntBits(saved.getFloat("fraction"))
                || Float.floatToIntBits(data.getDayTimePerTick()) != Float.floatToIntBits(saved.getFloat("rate")))
            throw new IOException("A native provider changed loaded world time before the exclusive recovery barrier");
    }

    public static CompoundTag snapshot(CompoundTag root, long seed) throws IOException {
        if (!root.contains("Data", Tag.TAG_COMPOUND)) throw new IOException("Missing original native level data");
        var data = root.getCompound("Data");
        if (!data.contains("Time", Tag.TAG_LONG) || !data.contains("DayTime", Tag.TAG_LONG)
                || !data.contains("neoDayTimeFraction", Tag.TAG_FLOAT) || !data.contains("neoDayTimePerTick", Tag.TAG_FLOAT)
                || !data.contains("WorldGenSettings", Tag.TAG_COMPOUND)
                || !data.getCompound("WorldGenSettings").contains("seed", Tag.TAG_LONG)
                || data.getCompound("WorldGenSettings").getLong("seed") != seed)
            throw new IOException("Native solar metadata or world identity is unavailable");
        var result = new CompoundTag();
        result.putInt("schema", 1); result.putLong("world_seed", seed);
        result.putLong("game_time", data.getLong("Time")); result.putLong("day_time", data.getLong("DayTime"));
        result.putFloat("fraction", data.getFloat("neoDayTimeFraction")); result.putFloat("rate", data.getFloat("neoDayTimePerTick"));
        if (result.getLong("game_time") < 0 || result.getLong("day_time") < 0
                || !Float.isFinite(result.getFloat("fraction")) || result.getFloat("fraction") < 0 || result.getFloat("fraction") >= 1
                || !Float.isFinite(result.getFloat("rate")) || result.getFloat("rate") <= 0)
            throw new IOException("Native solar metadata is outside the supported active-clock range");
        return result;
    }

    private CompoundTag at(CalendarPosition position) {
        var tag = new CompoundTag(); tag.putInt("schema", 1); tag.putLong("world_seed", seed);
        tag.putLong("game_time", nativeGameTime); tag.putLong("day_time", position.nativeDayTime());
        tag.putFloat("fraction", position.nativeFraction()); tag.putFloat("rate", position.nativeRate(journal.departure().settings()));
        return tag;
    }

    private void validate(CompoundTag tag) throws IOException {
        if (!tag.getAllKeys().equals(FIELDS) || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1
                || !tag.contains("world_seed", Tag.TAG_LONG) || tag.getLong("world_seed") != seed
                || !tag.contains("game_time", Tag.TAG_LONG) || tag.getLong("game_time") != nativeGameTime
                || !tag.contains("day_time", Tag.TAG_LONG) || tag.getLong("day_time") < 0
                || !tag.contains("fraction", Tag.TAG_FLOAT) || !Float.isFinite(tag.getFloat("fraction"))
                || tag.getFloat("fraction") < 0 || tag.getFloat("fraction") >= 1
                || !tag.contains("rate", Tag.TAG_FLOAT) || !Float.isFinite(tag.getFloat("rate")) || tag.getFloat("rate") <= 0)
            throw new IOException("Invalid native solar owner image");
    }
}
