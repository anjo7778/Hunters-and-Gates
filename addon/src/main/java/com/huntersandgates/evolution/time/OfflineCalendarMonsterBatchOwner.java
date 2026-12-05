package com.huntersandgates.evolution.time;

import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.MonsterDifficultyPolicy;
import com.huntersandgates.monster.MonsterEssenceGrowth;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Connects the detached ecology planner to the process-recovery protocol.
 * The startup barrier supplies the original SavedData persistence backend,
 * which forces and verifies its real save path. The coordinator also requires
 * both calendar owners, saved player/world protection and exclusive world access.
 */
public final class OfflineCalendarMonsterBatchOwner implements OfflineCalendarBatchCoordinator.Owner {
    private static final Set<String> NATIVE_KEYS = Set.of("schema", "state");

    public interface NativeSnapshotOwner {
        CompoundTag readDurable() throws IOException;
        /** Atomically install this exact original-owner record, force it and verify it through the native save path. */
        void install(UUID batchId, CompoundTag expected, CompoundTag next) throws IOException;
    }

    private final NativeSnapshotOwner nativeOwner;
    private final long seed;
    private final OfflineCalendarJournal journal;
    private final EcologyDayAnchor ecologyAnchor;
    private final boolean ecologySelected, growthEnabled;
    private final MonsterDifficultyPolicy difficulty;
    private final MonsterEssenceGrowth.Policy essence;
    private final String id;

    public OfflineCalendarMonsterBatchOwner(NativeSnapshotOwner nativeOwner, long expectedSeed,
            OfflineCalendarJournal admitted, long departureEcologyDay, boolean ecologySelected, boolean growthEnabled) {
        this(nativeOwner, expectedSeed, admitted, departureEcologyDay, ecologySelected, growthEnabled, MonsterDifficultyPolicy.legacy());
    }
    public OfflineCalendarMonsterBatchOwner(NativeSnapshotOwner nativeOwner, long expectedSeed,
            OfflineCalendarJournal admitted, long departureEcologyDay, boolean ecologySelected, boolean growthEnabled,
            MonsterDifficultyPolicy difficulty) {
        this(nativeOwner, expectedSeed, admitted, departureEcologyDay, ecologySelected, growthEnabled,
                difficulty, MonsterEssenceGrowth.Policy.absent());
    }
    public OfflineCalendarMonsterBatchOwner(NativeSnapshotOwner nativeOwner, long expectedSeed,
            OfflineCalendarJournal admitted, long departureEcologyDay, boolean ecologySelected, boolean growthEnabled,
            MonsterDifficultyPolicy difficulty, MonsterEssenceGrowth.Policy essence) {
        this.nativeOwner = Objects.requireNonNull(nativeOwner);
        this.journal = Objects.requireNonNull(admitted);
        if (!admitted.pending() || admitted.worldSeed() != expectedSeed)
            throw new IllegalArgumentException("Ecology adapter requires this world's frozen admitted interval");
        this.seed = expectedSeed;
        this.ecologyAnchor = new EcologyDayAnchor(departureEcologyDay, 0,
                admitted.departure().position().civilDay(), true);
        this.ecologySelected = ecologySelected; this.growthEnabled = growthEnabled;
        this.difficulty = Objects.requireNonNull(difficulty); this.essence = Objects.requireNonNull(essence);
        if (difficulty.selectedAfterDay() > departureEcologyDay || essence.selectedAfterDay() > departureEcologyDay)
            throw new IllegalArgumentException("Monster development policy was selected after the admitted departure");
        // The coordinator freezes its roster durably. Binding all injected
        // policy there also detects a changed policy between batches, when no
        // partial-planning wrapper exists. A different binding must fail closed.
        this.id = bindingId(admitted, departureEcologyDay, ecologySelected, growthEnabled, difficulty, essence);
    }

    @Override public String id() { return id; }

    @Override public CompoundTag readDurable() throws IOException {
        var tag = Objects.requireNonNull(nativeOwner.readDurable()).copy();
        validateNative(tag);
        return tag;
    }

    @Override public OfflineCalendarBatchCoordinator.Work plan(OfflineCalendarBatchCoordinator.Slice slice,
            CompoundTag staged, int workBudget) {
        Objects.requireNonNull(slice); Objects.requireNonNull(staged);
        if (!journal.departure().equals(slice.departure())
                || slice.throughTicks() > journal.proposal().admittedNativeTicks())
            return blocked(staged, "Ecology slice differs from the frozen admission");
        OfflineCalendarMonsterPlanner.Snapshot snapshot;
        try {
            var request = new OfflineCalendarMonsterPlanner.Request(slice.departure().policy().mode(), ecologySelected,
                    ecologyAnchor.day(0, slice.from().civilDay()), ecologyAnchor.day(0, slice.through().civilDay()), growthEnabled, difficulty, essence);
            if (staged.getAllKeys().equals(NATIVE_KEYS)) {
                validateNative(staged);
                snapshot = new OfflineCalendarMonsterPlanner.Snapshot(request, 0, staged);
            } else {
                snapshot = OfflineCalendarMonsterPlanner.Snapshot.fromTag(staged);
                if (!request.equals(snapshot.request()))
                    return blocked(staged, "Ecology planning request changed after its durable checkpoint");
                validateNative(snapshot.nativeOwner());
            }
        } catch (IOException | RuntimeException invalid) {
            return blocked(staged, "Ecology snapshot, seed or calendar mapping is unavailable");
        }
        var work = OfflineCalendarMonsterPlanner.stage(snapshot, workBudget);
        if (!work.check().clear()) return new OfflineCalendarBatchCoordinator.Work(staged, work.workUnits(), false,
                "Ecology " + work.check().code().name() + ": " + work.check().reason());
        // Prepared after-images must be exactly what readDurable will return.
        // Only an unfinished plan carries the frozen request/cursor wrapper.
        return new OfflineCalendarBatchCoordinator.Work(work.ready() ? work.snapshot().nativeOwner()
                : work.snapshot().toTag(), work.workUnits(), work.ready(), "");
    }

    @Override public void install(UUID batchId, CompoundTag expected, CompoundTag next) throws IOException {
        Objects.requireNonNull(batchId);
        var before = validateNative(expected); var after = validateNative(next);
        if (before.summary().pending() || after.summary().pending() || after.completedDay() < before.completedDay())
            throw new IOException("Ecology installation requires a complete forward native snapshot");
        var actual = readDurable();
        if (actual.equals(next)) return; // Native persistence completed before a process interruption.
        if (!actual.equals(expected)) throw new IOException("Original ecology owner changed before installation");
        nativeOwner.install(batchId, expected.copy(), next.copy());
        if (!readDurable().equals(next)) throw new IOException("Native ecology installation did not verify");
    }

    private MonsterSocietyState validateNative(CompoundTag tag) throws IOException {
        try {
            if (tag == null || !tag.getAllKeys().equals(NATIVE_KEYS) || !tag.contains("schema", Tag.TAG_INT)
                    || tag.getInt("schema") != 1 || !tag.contains("state", Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Unsupported native ecology owner");
            var state = MonsterSocietyState.decode(tag.getByteArray("state"));
            if (state.seed() != seed) throw new IllegalArgumentException("Foreign ecology seed");
            if (!state.difficulty().equals(difficulty)) throw new IllegalArgumentException("Frozen monster difficulty changed");
            if (!state.essenceGrowth().policy().equals(essence)) throw new IllegalArgumentException("Frozen essence growth changed");
            return state;
        } catch (RuntimeException invalid) {
            throw new IOException("Native ecology snapshot preserved read-only", invalid);
        }
    }

    private static OfflineCalendarBatchCoordinator.Work blocked(CompoundTag original, String reason) {
        return new OfflineCalendarBatchCoordinator.Work(original, 0, false, reason);
    }

    private static String bindingId(OfflineCalendarJournal journal, long day, boolean selected, boolean growth,
                                    MonsterDifficultyPolicy difficulty, MonsterEssenceGrowth.Policy essence) {
        // These are immutable records with canonical scalar components. Include
        // the admission version so a future representation change fails closed.
        // Preserve the original seven-component representation when the journal
        // grows terminal receipt fields. Existing pending owner IDs must not
        // change merely because a newer reader supports consumption.
        String originalJournal = "OfflineCalendarJournal[worldSeed=" + journal.worldSeed() + ", journalId=" + journal.journalId()
                + ", sequence=" + journal.sequence() + ", priorSealedThrough=" + journal.priorSealedThrough()
                + ", departure=" + journal.departure() + ", firstReturn=" + journal.firstReturn() + ", status=" + journal.status() + "]";
        String binding = (essence.adopted() ? "ecology-owner-v3\n" : difficulty.adopted() ? "ecology-owner-v2\n" : "ecology-owner-v1\n") + OfflineCalendarAdmission.VERSION + "\n" + originalJournal
                + "\n" + day + "\n" + selected + "\n" + growth;
        if (difficulty.adopted()) binding += "\n" + difficulty.revision() + "\n" + difficulty.mode().name() + "\n" + difficulty.selectedAfterDay();
        if (essence.adopted()) binding += "\n" + MonsterEssenceGrowth.PROFILE + "\n" + essence.revision() + "\n" + essence.enabled()
                + "\n" + essence.adoptedAfterDay() + "\n" + essence.selectedAfterDay();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(binding.getBytes(StandardCharsets.UTF_8));
            return "monster_ecology_" + HexFormat.of().formatHex(digest, 0, 16);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is required for the frozen ecology binding", unavailable);
        }
    }
}
