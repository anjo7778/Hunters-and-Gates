package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Separate JVM checks; never registered as a Minecraft mod or fixture listener. */
public final class CityFixtureWatchdogChecks {
    private CityFixtureWatchdogChecks() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected check mode and disposable evidence directory");
        String mode = args[0];
        Path output = Path.of(args[1]);
        if (mode.equals("suite")) { runSeparateJvms(output); return; }
        if (mode.equals("atomic")) { atomicCompletionChecks(); return; }
        if (mode.equals("disabled")) {
            try {
                new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.SMOKE, output, System.nanoTime(), 1_000_000_000L, 100_000_000L);
                throw new AssertionError("Disabled fixture installed a watchdog");
            } catch (IllegalStateException expected) {
                require(!Files.exists(output.resolve("result.json")), "Disabled watchdog wrote evidence");
                System.out.println("CITY_WATCHDOG_DISABLED_CHECK_PASSED");
                return;
            }
        }
        if (mode.equals("completed") || mode.equals("completed-modern")) {
            var fixture = mode.equals("completed-modern") ? CityFixtureWatchdog.Fixture.MODERN : CityFixtureWatchdog.Fixture.SMOKE;
            var watchdog = new CityFixtureWatchdog(fixture, output, System.nanoTime(), 2_000_000_000L, 200_000_000L);
            watchdog.publishReport("{\"schema\":1,\"status\":\"running\",\"checks\":[\"preserved check\"]}");
            long token = watchdog.beginStep("completed save", System.nanoTime());
            require(watchdog.completeStep(token), "Completed step did not close");
            Thread.sleep(350); // Beyond the old step deadline, within the total deadline.
            require(watchdog.active(), "A completed step timed out");
            require(watchdog.finish(), "Completed fixture did not finish");
            watchdog.publishReport("{\"schema\":1,\"status\":\"passed\"}");
            watchdog.close();
            Thread.sleep(2_050); // A closed daemon must not terminate the JVM later.
            require(Thread.getAllStackTraces().keySet().stream().noneMatch(thread -> thread.isAlive()
                    && (thread.getName().equals("HuntersGates-city-fixture-watchdog")
                    || thread.getName().equals("HuntersGates-flight-slowdown-observer"))), "Watchdog daemon survived completion");
            require(!Files.exists(output.resolve("diagnostic-watchdog-city-smoke.txt")), "Completed fixture emitted a timeout dump");
            System.out.println("CITY_WATCHDOG_COMPLETION_CHECK_PASSED");
            return;
        }
        if (!mode.equals("blocked-step") && !mode.equals("blocked-total")) throw new IllegalArgumentException("Unknown watchdog check");
        long totalLimit = mode.equals("blocked-total") ? 500_000_000L : 5_000_000_000L;
        var watchdog = new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.SMOKE, output, System.nanoTime(), totalLimit, 500_000_000L);
        watchdog.publishReport("{\"schema\":1,\"status\":\"running\",\"source_commit\":\"watchdog-check\",\"checks\":[\"preserved check\"]}");
        if (mode.equals("blocked-step")) watchdog.beginStep("save and close actual city world", System.nanoTime());
        Thread.currentThread().setName("Render thread");
        var latch = new CountDownLatch(1);
        Thread server = new Thread(() -> await(latch), "Server thread");
        server.start();
        Thread unrelated = new Thread(() -> await(latch), "PRIVATE_UNRELATED_THREAD_NAME_MUST_BE_REDACTED");
        unrelated.setDaemon(true);
        unrelated.start();
        server.join(); // Deliberately blocked render thread; only the daemon can end this JVM.
        throw new AssertionError("Blocked test unexpectedly returned without watchdog termination");
    }

    private static void runSeparateJvms(Path output) throws Exception {
        Files.createDirectories(output);
        Path run = Files.createTempDirectory(output, "run-");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<Map<String, Object>> results = new ArrayList<>();
        for (String mode : List.of("atomic", "disabled", "completed", "completed-modern", "blocked-step", "blocked-total")) {
            Path evidence = run.resolve(mode);
            var command = new ArrayList<>(List.of(java));
            if (mode.equals("completed-modern")) command.add("-Dhuntersgates.modernSmoke=true");
            else if (!mode.equals("atomic") && !mode.equals("disabled")) command.add("-Dhuntersgates.citySmoke=true");
            command.addAll(List.of("-cp", System.getProperty("java.class.path"), CityFixtureWatchdogChecks.class.getName(), mode, evidence.toString()));
            Process child = new ProcessBuilder(command).redirectErrorStream(true).start();
            int exit;
            try {
                require(child.waitFor(15, TimeUnit.SECONDS), "Watchdog child JVM failed to exit within its bounded check");
                exit = child.exitValue();
                require(exit == (mode.startsWith("blocked-") ? 124 : 0), "Unexpected watchdog child exit for " + mode + ": " + exit);
            } finally {
                if (child.isAlive()) { child.destroyForcibly(); child.waitFor(5, TimeUnit.SECONDS); }
            }
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("mode", mode); result.put("exit_code", exit);
            if (mode.startsWith("blocked-")) {
                var report = JsonParser.parseString(Files.readString(evidence.resolve("result.json"))).getAsJsonObject();
                String dump = Files.readString(evidence.resolve("diagnostic-watchdog-city-smoke.txt"));
                require(report.get("status").getAsString().equals("failed"), "Timeout retained a nonfailed result");
                require(report.getAsJsonArray("checks").get(0).getAsString().equals("preserved check"), "Timeout discarded completed evidence");
                require(report.getAsJsonObject("watchdog").get("reason").getAsString().equals(mode.substring("blocked-".length())), "Wrong timeout reason");
                require(dump.contains("name=Render thread") && dump.contains("name=Server thread"), "Blocked core threads missing from dump");
                require(!dump.contains("PRIVATE_UNRELATED_THREAD_NAME_MUST_BE_REDACTED"), "Unrelated thread name was disclosed");
                long bytes = Files.size(evidence.resolve("diagnostic-watchdog-city-smoke.txt"));
                require(bytes <= 131_072, "Watchdog diagnostic exceeded its bound");
                result.put("diagnostic_bytes", bytes); result.put("failed_result_preserves_evidence", true);
                result.put("blocked_core_threads_captured", true); result.put("unrelated_thread_name_redacted", true);
            } else if (mode.equals("completed") || mode.equals("completed-modern")) {
                var report = JsonParser.parseString(Files.readString(evidence.resolve("result.json"))).getAsJsonObject();
                require(report.get("status").getAsString().equals("passed"), "Closed watchdog overwrote successful evidence");
            }
            results.add(result);
        }
        Files.writeString(output.resolve("checks.json"), new GsonBuilder().setPrettyPrinting().create().toJson(results));
        System.out.println("CITY_WATCHDOG_SEPARATE_JVM_CHECKS_PASSED: " + results.size() + " checks");
    }

    private static void atomicCompletionChecks() {
        var deadlines = new CityFixtureWatchdog.Deadlines(0, 1_000, 100);
        long first = deadlines.beginStep("first", 10);
        var stale = deadlines.snapshot();
        require(deadlines.completeStep(first, 50), "First step did not complete");
        require(deadlines.expire(stale, 200) == null, "Stale timeout failed an already completed step");
        long second = deadlines.beginStep("second", 210);
        require(second != first && !deadlines.completeStep(first, 220), "Stale completion cleared a later step");
        var secondSnapshot = deadlines.snapshot();
        require(deadlines.expire(stale, 500) == null, "Stale timeout failed a different step");
        var timeout = deadlines.expire(secondSnapshot, 311);
        require(timeout != null && timeout.reason().equals("step") && timeout.sequence() == second, "Current step did not expire");
        require(!deadlines.finish(312) && deadlines.beginStep("late", 313) == -1, "Timeout changed back to success");
        var completed = new CityFixtureWatchdog.Deadlines(0, 1_000, 100);
        completed.beginStep("finishing", 10);
        var old = completed.snapshot();
        require(completed.finish(20) && completed.expire(old, 2_000) == null, "Timeout overrode fixture completion");
        var total = new CityFixtureWatchdog.Deadlines(0, 100, 1_000);
        var totalTimeout = total.expire(total.snapshot(), 101);
        require(totalTimeout != null && totalTimeout.reason().equals("total"), "Between-step total deadline was omitted");
        var lateSuccess = new CityFixtureWatchdog.Deadlines(0, 100, 1_000);
        require(!lateSuccess.finish(101), "Late fixture completion extended its total deadline");
        var lateStep = new CityFixtureWatchdog.Deadlines(0, 1_000, 100);
        long token = lateStep.beginStep("late step", 10);
        require(!lateStep.completeStep(token, 111), "Late step completion extended its deadline");
        nativeClockChecks();
        FlightSlowdownObservationChecks.run();
        System.out.println("CITY_WATCHDOG_ATOMIC_CHECKS_PASSED");
    }

    private static void nativeClockChecks(){
        var nativeWait=new CityFixtureWatchdog.Deadlines(0,1_000,100);
        long token=nativeWait.beginNativeStep("actual native doors",10);
        require(nativeWait.nativeProgress(token,1_000,2_000,1_000,20),"Initial finite native clock rejected");
        var beforeProgress=nativeWait.snapshot();
        require(nativeWait.nativeProgress(token,1_000,2_000,1_050,90),"Actual native progress rejected");
        require(nativeWait.expire(beforeProgress,150)==null,"Stale wall snapshot overrode new native progress");
        require(nativeWait.nativeProgress(token,1_000,2_000,1_050,180),"Equal native observation rejected");
        require(!nativeWait.nativeProgress(token,1_000,2_000,1_100,191),"Late clock progress revived a stalled native wait");
        require(nativeWait.snapshot().timeout().reason().equals("native-clock-stall"),"Equal observations reset the original stall guard");
        var schedule=new CityFixtureWatchdog.Deadlines(0,1_000,100);
        token=schedule.beginNativeStep("native bound",1);
        require(schedule.nativeProgress(token,1_000,1_100,1_000,2),"Native entry rejected");
        require(!schedule.nativeProgress(token,1_000,1_100,1_150,3)&&!schedule.completeStep(token,4)&&!schedule.finish(5),
                "Crossed native bound completed or finished successfully");
        require(schedule.snapshot().timeout().reason().equals("native-schedule"),"Native bound did not expire");
        var total=new CityFixtureWatchdog.Deadlines(0,100,90);
        token=total.beginNativeStep("native progress keeps coming",1);
        require(total.nativeProgress(token,0,10_000,0,2)&&total.nativeProgress(token,0,10_000,50,80),"Valid native clock rejected");
        require(!total.nativeProgress(token,0,10_000,100,101),"Native progress escaped the unchanged total deadline");
        var identity=new CityFixtureWatchdog.Deadlines(0,1_000,100);
        token=identity.beginNativeStep("original wait",1);require(identity.nativeProgress(token,0,1_000,0,2),"Native entry missing");
        try{identity.nativeProgress(token,0,2_000,50,3);throw new AssertionError("Native bound grew after entry");}catch(IllegalArgumentException expected){}
        require(!identity.nativeProgress(token+1,0,1_000,50,4),"Stale token refreshed another step");
        require(identity.nativeProgress(token,0,1_000,50,5)&&identity.completeStep(token,6),"Valid native wait failed completion");
        long next=identity.beginStep("ordinary next step",7);
        require(!identity.nativeProgress(token,0,1_000,100,8)&&identity.completeStep(next,9),"Old native callback changed ordinary step");
        var phases=new CityFixtureWatchdog.Deadlines(0,1_000,100);
        long available=phases.beginNativeStep("charter availability",1);
        require(phases.nativeProgress(available,0,1_000,0,2)&&phases.nativeProgress(available,0,1_000,500,20)
                &&phases.completeStep(available,30),"Native availability did not retain its original bound");
        long board=phases.beginNativeStep("charter boarding",40);
        try{phases.nativeProgress(board,0,1_000,500,20,50);throw new AssertionError("Prior-step callback refreshed charter boarding");}
        catch(IllegalArgumentException expected){}
        require(phases.nativeProgress(board,0,1_000,600,50),"Fresh charter boarding rejected the original partially spent bound");
        require(!phases.nativeProgress(board,0,1_000,1_050,60)&&!phases.completeStep(board,61),
                "Charter boarding rebased a bound already spent during availability");
    }

    private static void await(CountDownLatch latch) {
        try { latch.await(); }
        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
