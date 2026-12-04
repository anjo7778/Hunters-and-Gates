package com.huntersandgates.evolution.system;

import java.util.UUID;
import static com.huntersandgates.evolution.system.NpcSystemState.*;

/** Standalone Java 21 rule/serialization check, independent of native Minecraft. */
public final class NpcSystemCheck {
    private static int checks;
    private static final Policy ON = new Policy(true, 1_000_000), OFF = Policy.disabled();
    private static final Counters BASE = new Counters(30, 20, 10);
    private static void check(boolean value) { checks++; if (!value) throw new AssertionError("Check " + checks); }
    private static void rejects(Runnable test) { checks++; try { test.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; } throw new AssertionError("Expected rejection " + checks); }
    private static NpcSystemState roundTrip(NpcSystemState s) { var result = NpcSystemCodec.decode(NpcSystemCodec.encode(s), s.hunter()); check(result.equals(s)); return result; }
    public static void main(String[] args) {
        var owner = new UUID(1, 2); var awakening = new UUID(3, 4);
        var none = roundTrip(NpcSystemState.select(owner, awakening, 5, OFF, BASE));
        check(none.selection() == Selection.NONE && none.issue(ON, BASE) == none);
        check(NpcSystemState.select(owner, awakening, 5, new Policy(true, 0), BASE).selection() == Selection.NONE);
        rejects(() -> new Policy(true, -1)); rejects(() -> new Policy(true, 1_000_001));
        for (int i = 1; i <= 1000; i++) {
            var id = new UUID(10, i); var selected = roundTrip(NpcSystemState.select(id, awakening, 5, ON, BASE));
            check(selected.selection() != Selection.NONE && selected.equals(NpcSystemState.select(id, awakening, 5, ON, BASE)));
            var issued = roundTrip(selected.issue(ON, BASE));
            check(issued.quest().earned() == 0 && issued.pendingReward(ON) == null);
            check(issued.issue(ON, BASE) == issued);
            var unrelated = switch (issued.selection()) {
                case TRAINING -> new Counters(30, 21, 11);
                case RAID -> new Counters(31, 20, 11);
                case SUPPORT -> new Counters(31, 21, 10);
                case NONE -> throw new AssertionError();
            };
            check(issued.observe(ON, unrelated).quest().earned() == 0);
            rejects(() -> new NpcSystemState(id, awakening, issued.selection(), 1, BASE,
                    new Quest(1, issued.quest().startTotal(), issued.quest().target() + 1, 0, Status.ACTIVE)));
            var paused = roundTrip(issued.observe(OFF, new Counters(100, 100, 100)));
            check(paused.quest().earned() == 0 && paused.observe(ON, paused.observed()) == paused);
            var ready = roundTrip(paused.observe(ON, new Counters(120, 120, 120)));
            check(ready.quest().status() == Status.READY && ready.pendingReward(OFF) == null);
            var key = ready.pendingReward(ON);
            check(key.equals(new RewardKey(id, 1)) && ready.issue(ON, ready.observed()) == ready);
            check(ready.abandonActive() == ready);
            rejects(() -> ready.acknowledgeCommitted(new RewardKey(owner, 1)));
            rejects(() -> issued.acknowledgeCommitted(key));
            var settled = roundTrip(ready.acknowledgeCommitted(key));
            check(settled.pendingReward(ON) == null && settled.acknowledgeCommitted(key) == settled);
            var next = roundTrip(settled.issue(ON, settled.observed()));
            check(next.quest().serial() == 2 && next.quest().earned() == 0 && next.observe(ON, next.observed()) == next);
            rejects(() -> next.acknowledgeCommitted(key));
            rejects(() -> next.observe(ON, BASE));
            var abandoned = roundTrip(next.abandonActive()); check(abandoned.quest().status() == Status.ABANDONED);
            check(abandoned.issue(ON, abandoned.observed()).quest().serial() == 3);
            rejects(() -> NpcSystemCodec.decode(NpcSystemCodec.encode(ready), owner));
            rejects(() -> NpcSystemCodec.decode(NpcSystemCodec.encode(ready) + "|x", id));
            rejects(() -> NpcSystemCodec.decode("2" + NpcSystemCodec.encode(ready).substring(1), id));
        }
        System.out.println("PASS: " + checks + " NPC System assertions (pure Java; no native rewards)");
    }
}
