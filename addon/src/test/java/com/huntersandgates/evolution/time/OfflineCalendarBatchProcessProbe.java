package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Disposable original-files protocol probe. Its filesystem owners are not native game-domain acceptance. */
public final class OfflineCalendarBatchProcessProbe {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Require stage and disposable directory");
        String stage = args[0]; Path directory = Path.of(args[1]);
        var store = new OfflineCalendarBatchStore(directory.resolve("work.nbt"), OfflineCalendarBatchTest.SEED);
        var source = new OfflineCalendarBatchTest.FileOwner(directory, "source", -1);
        var target = new OfflineCalendarBatchTest.FileOwner(directory, "target", 1);
        boolean resume = stage.equals("resume");
        if (!resume) {
            if (Files.exists(directory.resolve("work.nbt"))) throw new IllegalStateException("Crash stage requires fresh original owners");
            source.put(OfflineCalendarBatchTest.value(8)); target.put(OfflineCalendarBatchTest.value(0));
            store.commit(null, OfflineCalendarBatch.start(OfflineCalendarBatchTest.admitted(1), List.of("source", "target")));
        } else if (store.read() == null) throw new IllegalStateException("Resume cannot reconstruct missing original checkpoint");
        var coordinator = new OfflineCalendarBatchCoordinator(store,
                List.of(cutOwner(source, stage.equals("after_source_write")), cutOwner(target, stage.equals("after_target_write"))),
                OfflineCalendarBatchTest.SAFE);
        for (int step = 0; step < 20; step++) {
            var current = store.read();
            if (!resume && stage.equals("prepared_intent") && current.intent() != null && current.intent().applying()) halt();
            if (!resume && stage.equals("source_acknowledged") && current.intent() != null
                    && current.intent().owners().getFirst().installed()) halt();
            if (current.disposition() == OfflineCalendarBatch.Disposition.COMPLETED) {
                if (!resume && stage.equals("committed_cursor")) halt();
                if (!resume) throw new IllegalStateException("Requested crash barrier was not reached");
                if (current.committedNativeTicks() != 20 || source.readDurable().getInt("items") != 7
                        || target.readDurable().getInt("items") != 1)
                    throw new IllegalStateException("Original resources or cursor differ after process recovery");
                long revision = current.revision(); coordinator.step(1, 20);
                if (store.read().revision() != revision || source.installs > 1 || target.installs > 1)
                    throw new IllegalStateException("Completed offline receipt replayed");
                System.out.println("VERIFIED process=" + ProcessHandle.current().pid() + " cursor=20 source=7 target=1");
                return;
            }
            coordinator.step(1, 20);
        }
        throw new IllegalStateException("Bounded process probe did not terminate");
    }

    private static OfflineCalendarBatchCoordinator.Owner cutOwner(OfflineCalendarBatchTest.FileOwner owner, boolean cut) {
        return new OfflineCalendarBatchCoordinator.Owner() {
            public String id() { return owner.id(); }
            public CompoundTag readDurable() throws IOException { return owner.readDurable(); }
            public OfflineCalendarBatchCoordinator.Work plan(OfflineCalendarBatchCoordinator.Slice slice, CompoundTag staged, int budget) {
                return owner.plan(slice, staged, budget);
            }
            public void install(UUID batch, CompoundTag before, CompoundTag after) throws IOException {
                owner.install(batch, before, after);
                if (cut) halt();
            }
        };
    }
    private static void halt() { Runtime.getRuntime().halt(91); }
    private OfflineCalendarBatchProcessProbe() {}
}
