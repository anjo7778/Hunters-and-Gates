package com.huntersandgates.test.client;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Pure controller and real platform-stack checks; no Minecraft process or acceptance fixture. */
final class FlightSlowdownObservationChecks {
    private static final long SECOND = 1_000_000_000L;
    private static final String TICKET = "00000000-0000-0000-0000-000000000001";
    private static int checks;
    private FlightSlowdownObservationChecks() {}

    static void run() {
        checks = 0;
        var state = step("passenger_flight leg 1 native movement checkpoint 512m");
        var absent = new FlightSlowdownObservation();
        check(absent.poll(state, 10 * SECOND) == null, "Missing actual tick/context created a diagnostic");
        var live = observation();
        check(live.poll(step("return_train movement"), 10 * SECOND) == null, "Unrelated journey armed AIR sampling");
        check(live.poll(state, 0) == null && live.poll(state, SECOND) == null, "Healthy initial tick interval sampled early");
        check(live.publish(tick(1, 7, 200, 10 * SECOND)), "Original tick publication failed");
        check(live.poll(state, 10 * SECOND) == null, "Twenty-TPS native progress was labelled slow");
        check(!live.publish(tick(1, 8, 201, 11 * SECOND)), "Foreign server thread replaced the original session");
        check(!live.publish(tick(1, 7, 199, 11 * SECOND)), "Regressing completed-call counter was accepted");
        check(!live.publish(tick(1, 7, 201, 9 * SECOND)), "Stale monotonic publication replaced current progress");
        check(live.poll(state, 9 * SECOND) == null, "Future tick data was sampled as current");

        var slow = observation();
        slow.poll(state, 0);
        slow.publish(tick(1, 7, 50, 10 * SECOND));
        var rate = slow.poll(state, 10 * SECOND);
        check(rate != null && rate.reason().equals("completed_tick_rate_below_ten_per_second")
                && rate.completedTicks() == 50 && rate.windowNanos() == 10 * SECOND,
                "Five-TPS progress did not retain its actual bounded window");
        check(rate.step() == state && rate.nativeContext().nativeMillis() == 1000
                && rate.progress().serverThread() == 7, "Capture lost original step, native clock or server identity");

        var stale = observation();
        var capture = stale.poll(state, 2 * SECOND);
        check(capture != null && capture.reason().equals("no_tick_head_or_return_for_two_seconds"),
                "Blocked tick did not produce its passive observation");
        check(stale.poll(state, 31 * SECOND) == null, "Diagnostic cadence exceeded one capture per thirty seconds");
        check(stale.poll(state, 32 * SECOND) != null, "Recurring original slowdown was not sampled");
        check(stale.publish(tick(2, 9, 0, 33 * SECOND)) && stale.poll(state, 36 * SECOND) == null,
                "Old flight context crossed an actual server session");
        check(!stale.publish(new FlightSlowdownObservation.NativeContext(1, 7, 1, 1000, 36 * SECOND, "-37", TICKET)),
                "Stale-session flight context was admitted");
        check(!stale.publish(new FlightSlowdownObservation.NativeContext(2, 7, 1, 1000, 36 * SECOND, "-37", TICKET)),
                "Wrong original server thread published flight context");
        check(!stale.publish(new FlightSlowdownObservation.NativeContext(2, 9, 1, 1000, 32 * SECOND, "-37", TICKET)),
                "Flight context predating its actual tick publication was admitted");
        check(stale.publish(new FlightSlowdownObservation.NativeContext(2, 9, 1, 1000, 36 * SECOND, "-37", TICKET)),
                "Actual replacement session could not publish its own context");
        stale.clearNativeContext();
        check(stale.poll(state, 70 * SECOND) == null, "Completed/disembarked flight context remained armed");
        stale.close();
        check(!stale.publish(tick(2, 9, 1, 71 * SECOND)) && stale.poll(state, 72 * SECOND) == null,
                "Closed observation resumed publication or sampling");

        var bounded = observation();
        String huge = "汉PRIVATE_DYNAMIC_PAYLOAD".repeat(10_000);
        for (int index = 0; index < 132; index++) {
            var sample = bounded.poll(state, (2L + 30L * index) * SECOND);
            if (sample != null) bounded.retain(sample, "2026-12-05T00:00:00Z", sample.observedAt(), sample.observedAt() + 1, huge);
        }
        String report = bounded.report("a".repeat(40), 123, "00000000-0000-0000-0000-000000000002");
        check(bounded.summary().get("capture_attempts").equals(128) && bounded.summary().get("retained").equals(4),
                "Total attempts or first-plus-latest retention exceeded its bound");
        check(report.contains("--- capture=1 ") && report.contains("--- capture=126 ")
                && report.contains("--- capture=127 ") && report.contains("--- capture=128 ")
                && !report.contains("--- capture=2 "), "Retention replaced the first capture or kept obsolete middle captures");
        check(report.getBytes(StandardCharsets.UTF_8).length <= 131_072 && !report.contains("汉"),
                "Unicode/huge diagnostic exceeded the original UTF-8 file bound");
        var badTime = observation();
        var timeCapture = badTime.poll(state, 2 * SECOND);
        badTime.retain(timeCapture, "2026-12-05T00:00:00Z", SECOND, SECOND, "unrelated");
        check(badTime.summary().get("retained").equals(0) && badTime.summary().get("observer_errors").equals(1),
                "A stack read predating its triggering snapshot was retained as current");
        var deadlines = new CityFixtureWatchdog.Deadlines(0, 100 * SECOND, SECOND);
        deadlines.beginStep("passenger_flight unchanged deadline", 0);
        var originalDeadline = deadlines.snapshot();
        observation().poll(originalDeadline, 2 * SECOND);
        check(deadlines.snapshot() == originalDeadline && deadlines.expire(originalDeadline, 2 * SECOND) != null,
                "Passive capture refreshed or replaced an original deadline");
        stackChecks();
        System.out.println("CITY_FLIGHT_SLOWDOWN_PURE_CHECKS_PASSED: " + checks);
    }

    private static void stackChecks() {
        Thread current = Thread.currentThread();
        String name = current.getName();
        try {
            current.setName("PRIVATE_UNRELATED_THREAD_" + "汉".repeat(20_000));
            String dump = CityFixtureWatchdog.threadSnapshot(ManagementFactory.getThreadMXBean(), current.threadId());
            check(dump.indexOf("thread_id=" + current.threadId()) >= 0 && dump.contains("name=<redacted>")
                    && !dump.contains("PRIVATE_UNRELATED") && !dump.contains("汉"), "Actual selected thread name was leaked");
            check(dump.getBytes(StandardCharsets.UTF_8).length <= 131_072, "Original real-thread stack exceeded its bound");
        } finally { current.setName(name); }
        ThreadMXBean failed = (ThreadMXBean) Proxy.newProxyInstance(ThreadMXBean.class.getClassLoader(),
                new Class<?>[]{ThreadMXBean.class}, (proxy, method, args) -> { throw new IllegalStateException("PRIVATE_MESSAGE"); });
        String failure = CityFixtureWatchdog.threadSnapshot(failed, current.threadId());
        check(failure.contains("capture_error_class=java.lang.IllegalStateException") && !failure.contains("PRIVATE_MESSAGE"),
                "Exceptional platform data leaked an error message or escaped isolation");
        check(CityFixtureWatchdog.threadSnapshot(null, current.threadId()).contains("capture_error_class="),
                "Missing platform data escaped diagnostic isolation");
        ThreadInfo original = ManagementFactory.getThreadMXBean().getThreadInfo(current.threadId(), 48);
        boolean[] selected = {false, false};
        ThreadMXBean many = (ThreadMXBean) Proxy.newProxyInstance(ThreadMXBean.class.getClassLoader(),
                new Class<?>[]{ThreadMXBean.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getAllThreadIds")) return java.util.stream.LongStream.range(100_000, 100_600).toArray();
                    if (method.getName().equals("getThreadInfo")) {
                        long[] ids = (long[]) args[0];
                        if (args.length == 2) selected[0] = ids.length <= 512 && Arrays.stream(ids).anyMatch(id -> id == current.threadId());
                        else selected[1] = ids.length <= 64 && (Integer) args[3] == 48 && ids[0] == current.threadId();
                        return new ThreadInfo[]{original};
                    }
                    if (method.getReturnType() == boolean.class) return false;
                    throw new IllegalStateException("Unexpected diagnostic API");
                });
        String bounded = CityFixtureWatchdog.threadSnapshot(many, current.threadId());
        check(selected[0] && selected[1] && bounded.contains("thread_id=" + current.threadId()),
                "Large candidate inventory omitted the actual server or widened thread/frame limits");
    }

    private static FlightSlowdownObservation observation() {
        var value = new FlightSlowdownObservation();
        value.publish(tick(1, 7, 0, 0));
        value.publish(new FlightSlowdownObservation.NativeContext(1, 7, 0, 1000, 0, "-37", TICKET));
        return value;
    }
    private static FlightSlowdownObservation.Progress tick(long session, long thread, long completed, long now) {
        return new FlightSlowdownObservation.Progress(session, thread, completed, completed, now, FlightSlowdownObservation.TickPhase.RETURN);
    }
    private static CityFixtureWatchdog.State step(String name) {
        return new CityFixtureWatchdog.State(42, name, 0, CityFixtureWatchdog.Phase.ACTIVE, null, null);
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
