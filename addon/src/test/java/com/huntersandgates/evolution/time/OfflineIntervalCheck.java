package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import java.util.UUID;
import static com.huntersandgates.evolution.time.OfflineIntervalJournal.*;
import static com.huntersandgates.evolution.time.OfflineProgressionPolicy.Mode.*;

/** Standalone Java 21 regression harness; no native simulation or Minecraft runtime. */
public final class OfflineIntervalCheck {
    private static int checks;
    private static final UUID WORLD = new UUID(1, 1), EPOCH = new UUID(2, 2), ID = new UUID(3, 3);
    private static final long DAY = 105L * 60 * 1000, YEAR = 365L * 24 * 60 * 60 * 1000;
    private static final Stamp CLOCK = new Stamp(EPOCH, 7, 120, LivingTimeSettings.defaults().withEnabled(true));
    private static void check(boolean condition) { checks++; if (!condition) throw new AssertionError("Check " + checks); }
    private static void rejects(Runnable r) { checks++; try { r.run(); } catch (IllegalArgumentException | IllegalStateException expected) { return; } throw new AssertionError("Expected rejection at " + checks); }
    private static Departure departure(OfflineProgressionPolicy.Mode mode, String cap) {
        return new Departure(ID, 5000, CLOCK, new OfflineProgressionPolicy(mode, cap == null ? null : new BigDecimal(cap)));
    }
    private static OfflineIntervalJournal closed(OfflineProgressionPolicy.Mode mode, String cap) {
        return OfflineIntervalJournal.create(WORLD, 0).close(departure(mode, cap));
    }
    private static OfflineIntervalJournal roundTrip(OfflineIntervalJournal j) {
        var decoded = OfflineIntervalCodec.decode(OfflineIntervalCodec.encode(j)); check(j.equals(decoded)); return decoded;
    }
    public static void main(String[] args) {
        var disabled = roundTrip(closed(DISABLED, null)).open(5000 + YEAR);
        check(disabled.claim().admittedTicks() == 0 && disabled.claim().excludedMillis() == YEAR && disabled.claim().status() == Status.COMPLETED);
        check(disabled.open(5000 + YEAR * 2) == disabled);
        var pending = roundTrip(closed(LIMITED, "3.5").open(5000 + YEAR));
        check(pending.claim().admittedTicks() == 441_000 && pending.claim().excludedMillis() == YEAR - DAY * 7 / 2);
        check(pending.open(5000 + YEAR * 2) == pending);
        rejects(() -> pending.close(new Departure(new UUID(4, 4), 5000 + YEAR * 2, CLOCK, new OfflineProgressionPolicy(FULL, BigDecimal.ONE))));
        rejects(() -> pending.observeCommitted(new Commit(ID, EPOCH, 7, 1, 2)));
        rejects(() -> pending.observeCommitted(new Commit(ID, EPOCH, 8, 0, 1)));
        rejects(() -> pending.observeCommitted(new Commit(ID, EPOCH, 7, 0, 1201)));
        rejects(() -> pending.observeCommitted(new Commit(new UUID(9, 9), EPOCH, 7, 0, 1)));
        var advanced = roundTrip(pending.observeCommitted(new Commit(ID, EPOCH, 7, 0, 1200)));
        check(advanced.claim().committedTicks() == 1200);
        check(advanced.observeCommitted(new Commit(ID, EPOCH, 7, 0, 1200)) == advanced);
        rejects(() -> advanced.observeCommitted(new Commit(ID, EPOCH, 7, 1199, 1201)));
        var cancelled = roundTrip(advanced.cancel(ID));
        check(cancelled.claim().abandonedTicks() == 439_800 && cancelled.claim().committedTicks() == 1200);
        rejects(() -> cancelled.observeCommitted(new Commit(ID, EPOCH, 7, 1200, 1201)));
        var nextDeparture = new Departure(new UUID(5, 5), 5000 + YEAR + 100, CLOCK, new OfflineProgressionPolicy(FULL, BigDecimal.ONE));
        var next = roundTrip(cancelled.close(nextDeparture)).open(nextDeparture.closedAtMillis() + 151);
        check(next.claim().admittedTicks() == 3 && next.claim().excludedMillis() == 1);
        next = roundTrip(next.observeCommitted(new Commit(nextDeparture.id(), EPOCH, 7, 0, 3)));
        check(next.claim().status() == Status.COMPLETED);
        rejects(() -> closed(PASSIVE, "1").open(4999));
        rejects(() -> closed(FULL, null));
        rejects(() -> new Departure(ID, 0, new Stamp(EPOCH, 0, 0, LivingTimeSettings.defaults()), new OfflineProgressionPolicy(FULL, BigDecimal.ONE)));
        check(roundTrip(closed(FULL, "1E+12").open(5000 + YEAR)).claim().admittedTicks() == YEAR / 50);
        var nearEnd = new Departure(ID, 5000, new Stamp(EPOCH, 7, Long.MAX_VALUE - 2, CLOCK.settings()), new OfflineProgressionPolicy(FULL, BigDecimal.ONE));
        check(admission(nearEnd, 5000 + YEAR) == 2);
        var tiny = roundTrip(closed(LIMITED, "0.000000000001").open(5000 + YEAR)); check(tiny.claim().admittedTicks() == 0);
        var encoded = OfflineIntervalCodec.encode(advanced);
        rejects(() -> OfflineIntervalCodec.decode(encoded.replaceFirst("1\\|", "2|")));
        rejects(() -> OfflineIntervalCodec.decode(encoded + "\n"));
        rejects(() -> OfflineIntervalCodec.decode(encoded.replace("|441000|", "|441001|")));
        rejects(() -> OfflineIntervalCodec.decode(encoded.replace("|1200|PENDING", "|1200|COMPLETED")));
        rejects(() -> OfflineIntervalCodec.decode("x".repeat(2049)));
        // Exact admission across all modes, many elapsed values, fractional ticks and caps.
        for (var mode : OfflineProgressionPolicy.Mode.values()) for (int n = 1; n <= 500; n++) {
            BigDecimal cap = BigDecimal.valueOf(n, 3);
            long elapsed = n * 125_003L;
            var d = departure(mode, cap.toPlainString());
            var j = roundTrip(OfflineIntervalJournal.create(WORLD, 0).close(d)).open(5000 + elapsed);
            long expected = mode == DISABLED ? 0 : Math.min(elapsed / 50, n * 126L);
            check(j.claim().admittedTicks() == expected && j.claim().excludedMillis() == elapsed - expected * 50);
            check(roundTrip(j).open(5000 + elapsed + DAY).equals(j));
        }
        System.out.println("PASS: " + checks + " offline journal assertions (pure Java; no world effects executed)");
    }
}
