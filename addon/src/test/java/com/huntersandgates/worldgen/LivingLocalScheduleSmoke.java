package com.huntersandgates.worldgen;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernFeatureOrder.Coordinate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Standalone Java 21 test of the exact production ordering dependency and scheduling kernel. */
public final class LivingLocalScheduleSmoke {
    private LivingLocalScheduleSmoke() {}
    public static void main(String[] args) throws Exception {
        var a = target(-17, 24);
        var b = target(-16, 24);
        var c = origin(-15, 24);
        var forward = execute(List.of(a, b, c));
        var reverse = execute(List.of(c, b, a));
        check(forward.equals(reverse), "Simultaneously admitted requests have stable canonical order");
        var schedule = new LivingLocalSchedule();
        check(schedule.admit(a, x -> false) == LivingLocalSchedule.Admission.ACCEPTED, "First demand");
        check(schedule.admit(a, x -> { throw new AssertionError("Duplicate probe"); })
                == LivingLocalSchedule.Admission.ALREADY_PENDING, "Duplicate demand");
        for (int i = 1; i < LivingLocalSchedule.MAX_DEMANDS; i++)
            check(schedule.admit(target(i * 100, 100), x -> false) == LivingLocalSchedule.Admission.ACCEPTED, "Bounded admission");
        var before = schedule.counts();
        check(schedule.admit(target(999, 999), x -> { throw new AssertionError("Backpressure probe"); })
                == LivingLocalSchedule.Admission.BACKPRESSURE && before.equals(schedule.counts()), "Backpressure is atomic");
        check(before.origins() <= LivingLocalSchedule.MAX_ORIGINS, "Bounded live origins");
        var claim = schedule.claimNext().orElseThrow();
        check(schedule.claimNext().isEmpty(), "One journaled writer at a time");
        reject(() -> schedule.committed(null));
        schedule.failed(claim);
        reject(schedule::collectReady);
        reject(schedule::claimNext);
        reject(() -> schedule.admit(b, x -> false));
        check(schedule.counts().failed(), "Failed world remains blocked");

        var restore = new LivingLocalSchedule();
        var full = ModernFeatureOrder.orderedWritersForTarget(a.coordinate().x(), a.coordinate().z());
        var last = full.getLast();
        reject(() -> restore.admit(a, last::equals));
        check(restore.counts().origins() == 0 && restore.counts().demands() == 0, "Inconsistent durable state cannot partially admit");
        reject(() -> restore.admit(a, p -> { restore.claimNext(); return false; }));
        check(restore.counts().origins() == 0, "Reentrant probe cannot mutate queue");
        Set<Coordinate> saved = new HashSet<>(full.subList(0, 25));
        check(restore.admit(a, saved::contains) == LivingLocalSchedule.Admission.ACCEPTED, "Durable prefix restores");
        check(restore.counts().outstanding() == full.size() - 25, "No durable prefix replay");
        while (true) {
            var next = restore.claimNext();
            if (next.isEmpty()) break;
            check(saved.add(next.get().origin()), "Restored writer not replayed");
            restore.committed(next.get());
        }
        check(restore.collectReady().equals(List.of(a)), "Restored demand completes");
        restore.admit(a, saved::contains);
        check(restore.claimNext().isEmpty() && restore.collectReady().equals(List.of(a)), "Reopened durable target needs no writer");
        var foreign = new FutureTask<Boolean>(() -> {
            try { restore.claimNext(); return false; } catch (IllegalStateException expected) { return true; }
        });
        new Thread(foreign).start();
        check(foreign.get(5, TimeUnit.SECONDS), "Foreign worker cannot advance server queue");
        System.out.println("LivingLocalSchedule smoke passed; shared writers=" + forward.size());
    }

    private static List<Coordinate> execute(List<LivingLocalSchedule.Demand> demands) {
        var schedule = new LivingLocalSchedule();
        var expected = new TreeSet<Coordinate>();
        for (var d : demands) {
            var p = d.coordinate();
            expected.addAll(d.kind() == LivingLocalSchedule.Kind.ORIGIN
                    ? ModernFeatureOrder.closureForOrigin(p.x(), p.z())
                    : ModernFeatureOrder.orderedWritersForTarget(p.x(), p.z()));
            schedule.admit(d, x -> false);
        }
        check(schedule.counts().origins() == expected.size(), "Shared origins deduplicated");
        var completed = new HashSet<Coordinate>();
        var published = new HashSet<LivingLocalSchedule.Demand>();
        var order = new ArrayList<Coordinate>();
        check(schedule.collectReady().isEmpty(), "Nothing publishes prematurely");
        while (true) {
            var claim = schedule.claimNext();
            if (claim.isEmpty()) break;
            var c = claim.get().origin();
            check(completed.containsAll(ModernFeatureOrder.dependencies(c.x(), c.z())), "Prerequisites committed");
            check(completed.add(c), "One execution per origin");
            order.add(c);
            schedule.committed(claim.get());
            reject(() -> schedule.committed(claim.get()));
            for (var d : schedule.collectReady()) {
                var p = d.coordinate();
                check(completed.containsAll(d.kind() == LivingLocalSchedule.Kind.ORIGIN
                        ? ModernFeatureOrder.closureForOrigin(p.x(), p.z())
                        : ModernFeatureOrder.orderedWritersForTarget(p.x(), p.z())), "Complete closure before publication");
                check(published.add(d), "One publication per demand");
            }
        }
        check(completed.equals(expected) && published.equals(new HashSet<>(demands)), "All and only requested writers and demands");
        check(schedule.counts().origins() == 0 && schedule.counts().demands() == 0, "Shared claims released");
        return List.copyOf(order);
    }
    private static LivingLocalSchedule.Demand target(int x, int z) {
        return new LivingLocalSchedule.Demand(LivingLocalSchedule.Kind.FINAL_TARGET, new Coordinate(x, z));
    }
    private static LivingLocalSchedule.Demand origin(int x, int z) {
        return new LivingLocalSchedule.Demand(LivingLocalSchedule.Kind.ORIGIN, new Coordinate(x, z));
    }
    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalStateException expected) { return; }
        throw new AssertionError("Expected rejection");
    }
    private static void check(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }
}
