package com.huntersandgates.evolution.system;

import java.util.UUID;
import static com.huntersandgates.evolution.system.NpcSystemState.*;

public final class NativeNpcSystemEnrollmentCheck {
    private static int checks;
    private static final Policy ON = new Policy(true, 1_000_000), OFF = Policy.disabled();
    private static final Counters ZERO = new Counters(0, 0, 0);
    private static void check(boolean condition) { checks++; if (!condition) throw new AssertionError("Check " + checks); }
    private static void rejects(Runnable r) { checks++; try { r.run(); } catch (IllegalArgumentException | IllegalStateException expected) { return; } throw new AssertionError("Expected rejection " + checks); }
    private static NpcSystemEnrollment saved(NpcSystemEnrollment v) { var restored = NpcSystemEnrollment.decode(v.encode(), v.state().hunter()); check(v.equals(restored)); return restored; }
    public static void main(String[] args) {
        int training = 0, raids = 0;
        for (int i = 1; i <= 1000; i++) {
            var id = new UUID(81, i);
            var e = saved(NpcSystemEnrollment.register(id, 52, 1, ON, ZERO));
            boolean train = e.state().selection() == Selection.TRAINING;
            if (train) training++; else raids++;
            check(train || e.state().selection() == Selection.RAID);
            check(e.rewardXp(ON) == 0);
            check(e.state().quest().earned() == 0);
            var pause = saved(e.observe(2, OFF, new Counters(100, 100, 0), true));
            check(pause.state().quest().earned() == 0);
            var resumed = saved(pause.observe(3, ON, new Counters(200, 200, 0), true));
            check(resumed.state().quest().earned() == 0);
            var active = resumed.observe(3, ON, new Counters(201, 201, 0), true);
            check(active.state().quest().earned() == 1);
            var unavailable = active.observe(-1, OFF, new Counters(300, 300, 0), false);
            check(unavailable.state().quest().earned() == 1);
            var recovered = unavailable.observe(3, ON, new Counters(400, 400, 0), true);
            check(recovered.state().quest().earned() == 1);
            var ready = saved(recovered.observe(3, ON, new Counters(410, 410, 0), true));
            check(ready.state().quest().status() == Status.READY);
            check(ready.rewardXp(ON) == (train ? 400 : 1200));
            check(ready.rewardXp(OFF) == 0);
            var settled = saved(ready.acknowledge(ON));
            check(settled.rewardXp(ON) == 0);
            rejects(() -> settled.acknowledge(ON));
            var next = settled.observe(3, ON, settled.state().observed(), true);
            check(next.state().quest().serial() == 2 && next.state().quest().earned() == 0);
            check(next.observe(3, ON, next.state().observed(), true) == next);
            rejects(() -> NpcSystemEnrollment.decode(ready.encode(), new UUID(0, 0)));
            rejects(() -> NpcSystemEnrollment.decode("2" + ready.encode().substring(1), id));
            rejects(() -> next.observe(2, ON, next.state().observed(), true));
            rejects(() -> next.observe(3, ON, ZERO, true));
        }
        check(training > 0 && raids > 0);
        var ordinary = saved(NpcSystemEnrollment.register(new UUID(3, 4), 52, 1, OFF, ZERO));
        check(ordinary.state().selection() == Selection.NONE && ordinary.observe(2, ON, new Counters(100, 100, 0), true).state().quest() == null);
        System.out.println("PASS: " + checks + " native-enrollment rule assertions (not Minecraft execution)");
    }
}
