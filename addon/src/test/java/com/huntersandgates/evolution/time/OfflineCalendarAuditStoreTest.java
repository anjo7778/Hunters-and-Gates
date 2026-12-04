package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarAuditStoreTest {
    @TempDir Path folder;
    private static final long SEED = 42;
    private static final Instant STOP = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID EPOCH = new UUID(1, 2);
    private static final LivingTimeSettings SETTINGS = LivingTimeSettings.defaults().withEnabled(true);
    private static final CalendarPosition POINT = CalendarPosition.fromNativeDayTime(18_000).advance(1, SETTINGS);

    private Path file() { return folder.resolve("data").resolve(OfflineCalendarAuditStore.FILE_NAME); }
    private static OfflineCalendarAuditStore.Checkpoint fresh() {
        return OfflineCalendarAuditStore.Checkpoint.create(SEED, new UUID(3, 4));
    }
    private static OfflineCalendarAuditStore.Checkpoint stop(OfflineCalendarAuditStore.Checkpoint before, Instant time) {
        return before.stopped(time, EPOCH, 3, POINT, SETTINGS);
    }

    @Test void untouchedWorldHasNoFileAndEnablingDoesNotBackfill() throws IOException {
        assertNull(OfflineCalendarAuditStore.read(file(), SEED));
        assertFalse(Files.exists(file().getParent()));
        var next = fresh();
        OfflineCalendarAuditStore.commit(file(), SEED, null, next);
        assertEquals(next, OfflineCalendarAuditStore.read(file(), SEED));
        assertSame(next, next.opened(STOP.plusSeconds(31_536_000)));
        assertEquals(OfflineCalendarJournal.Status.EMPTY, next.journal().status());
    }

    @Test void actualDiskReopenSealsFirstReturnAndNeverReusesExcludedTime() throws IOException {
        var initial = fresh(); OfflineCalendarAuditStore.commit(file(), SEED, null, initial);
        var stopped = stop(initial, STOP); OfflineCalendarAuditStore.commit(file(), SEED, initial, stopped);
        var loaded = OfflineCalendarAuditStore.read(file(), SEED);
        assertEquals(stopped, loaded);
        var first = loaded.opened(STOP.plusSeconds(86_400));
        OfflineCalendarAuditStore.commit(file(), SEED, loaded, first);
        var reopened = OfflineCalendarAuditStore.read(file(), SEED);
        assertEquals(first, reopened);
        assertSame(reopened, reopened.opened(STOP.plusSeconds(999_999)));
        assertEquals(OfflineCalendarJournal.Status.EXCLUDED, reopened.journal().status());
        assertEquals(0L, reopened.journal().proposal().admittedNativeTicks());
        assertEquals(1_728_000L, reopened.journal().proposal().excludedNativeTicks());
        assertThrows(IllegalArgumentException.class, () -> stop(reopened, STOP.plusSeconds(60)));
        var nextStop = stop(reopened, STOP.plusSeconds(86_401));
        assertEquals(2, nextStop.journal().sequence());
        assertNotEquals(stopped.journal().departure().operationId(), nextStop.journal().departure().operationId());
    }

    @Test void disabledCaptureAndUncleanRestartDoNotInventDepartures() throws IOException {
        var first = fresh(); OfflineCalendarAuditStore.commit(file(), SEED, null, first);
        assertSame(first, first.opened(STOP)); // no native stop, no absence
        var disabled = first.withCapture(false);
        OfflineCalendarAuditStore.commit(file(), SEED, first, disabled);
        var after = OfflineCalendarAuditStore.read(file(), SEED);
        assertSame(after, stop(after, STOP)); assertSame(after, after.opened(STOP.plusSeconds(1)));
        assertEquals(OfflineCalendarJournal.Status.EMPTY, after.journal().status());
    }

    @Test void staleCommitAndForeignWorldCannotOverwriteOriginalDiskBytes() throws IOException {
        var original = fresh(); OfflineCalendarAuditStore.commit(file(), SEED, null, original);
        var stopped = stop(original, STOP); OfflineCalendarAuditStore.commit(file(), SEED, original, stopped);
        byte[] bytes = Files.readAllBytes(file());
        assertThrows(IOException.class, () -> OfflineCalendarAuditStore.commit(file(), SEED, original, original.withCapture(false)));
        assertThrows(IOException.class, () -> OfflineCalendarAuditStore.read(file(), SEED + 1));
        assertThrows(IOException.class, () -> OfflineCalendarAuditStore.commit(file(), SEED + 1, null, original));
        assertArrayEquals(bytes, Files.readAllBytes(file()));
    }

    @Test void corruptUnknownOrNoncanonicalFilesStayReadOnly() throws IOException {
        Files.createDirectories(file().getParent());
        var invalid = new CompoundTag(); invalid.putInt("schema", 99);
        NbtIo.writeCompressed(invalid, file());
        byte[] bytes = Files.readAllBytes(file());
        assertThrows(IOException.class, () -> OfflineCalendarAuditStore.read(file(), SEED));
        assertThrows(IOException.class, () -> OfflineCalendarAuditStore.commit(file(), SEED, null, fresh()));
        assertArrayEquals(bytes, Files.readAllBytes(file()));
    }

    @Test void runtimeAuditRejectsNonDisabledPoliciesAndCannotDropUnsealedStop() {
        var pendingStop = OfflineCalendarJournal.empty(SEED, new UUID(5, 6)).begin(STOP, EPOCH, 3, POINT, SETTINGS,
                new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.LIMITED, java.math.BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> new OfflineCalendarAuditStore.Checkpoint(true, pendingStop));
        assertThrows(IllegalStateException.class, () -> stop(fresh(), STOP).withCapture(false));
    }

    @Test void backwardHostTimeRetainsRejectedReceiptAndMonotonicWatermark() throws IOException {
        var stopped = stop(fresh(), STOP);
        OfflineCalendarAuditStore.commit(file(), SEED, null, stopped);
        var rejected = stopped.opened(STOP.minusSeconds(1));
        OfflineCalendarAuditStore.commit(file(), SEED, stopped, rejected);
        var loaded = OfflineCalendarAuditStore.read(file(), SEED);
        assertEquals(OfflineCalendarJournal.Status.REJECTED_CLOCK, loaded.journal().status());
        assertEquals(STOP, loaded.journal().sealedThrough());
        assertSame(loaded, loaded.opened(STOP.plusSeconds(60)));
        assertThrows(IllegalArgumentException.class, () -> stop(loaded, STOP.minusSeconds(1)));
    }
}
