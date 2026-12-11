package com.huntersandgates.progression;

import java.math.BigDecimal;
import java.util.Random;
import static com.huntersandgates.progression.UncappedProgressionRules.*;

/** Standalone Java 21 regression probe; a JUnit wrapper also runs it in the addon suite. */
public final class UncappedProgressionRulesProbe {
    private static int checks;
    private static void check(boolean condition) { checks++; if (!condition) throw new AssertionError("Check " + checks); }
    private static void close(double expected, double actual) {
        check(Math.abs(expected - actual) <= Math.max(1e-9, Math.abs(expected) * 1e-12));
    }
    private static void rejects(Runnable r) {
        boolean rejected = false;
        try { r.run(); } catch (IllegalArgumentException e) { rejected = true; }
        check(rejected);
    }
    public static void main(String[] args) {
        checks = 0;
        Random random = new Random(692601L);
        // Match a direct native-formula loop for ordinary XP, including decimal rewards and caps.
        for (int i = 0; i < 4_000; i++) {
            int start = random.nextInt(450), cap = random.nextBoolean() ? 0 : 1 + random.nextInt(500);
            BigDecimal bank = BigDecimal.valueOf(random.nextInt(500_000), 1);
            int expected = start;
            BigDecimal remaining = bank;
            while ((cap <= 0 || expected < Math.min(300, cap))
                    && remaining.compareTo(BigDecimal.valueOf(16L * expected + 8)) >= 0) {
                remaining = remaining.subtract(BigDecimal.valueOf(16L * expected + 8)); expected++;
            }
            var result = advance(start, bank, cap);
            check(result.level() == expected);
            check(result.remainingXp().compareTo(remaining) == 0);
            check(result.levelsGained() == expected - start);
            check(result.skillPointsGained() == 3L * (expected - start));
        }
        for (int level : new int[]{1, 100, 150, 1_000, 10_000, 100_000, 1_000_000, 134_217_728, NATIVE_TECHNICAL_LEVEL_LIMIT}) {
            var result = advance(0, requiredBetween(0, level).add(new BigDecimal("0.125")), 0);
            check(result.level() == level);
            check(result.remainingXp().compareTo(new BigDecimal("0.125")) == 0);
            check(result.skillPointsGained() == 3L * level);
            var below = advance(0, requiredBetween(0, level).subtract(new BigDecimal("0.125")), 0);
            check(below.level() == level - 1);
        }
        check(requiredNext(134_217_728) == 2_147_483_656L);
        check(advance(1000, BigDecimal.TEN, 150).level() == 1000);
        check(advance(150, BigDecimal.TEN, 150).remainingXp().compareTo(BigDecimal.TEN) == 0);
        rejects(() -> advance(-1, BigDecimal.ZERO, 0));
        rejects(() -> advance(0, new BigDecimal("-1"), 0));
        rejects(() -> requiredNext(NATIVE_TECHNICAL_LEVEL_LIMIT));
        for (double knee : new double[]{100, 1_000, 10_000}) {
            close(knee, effectiveStat(knee, knee));
            close(knee / 2, effectiveStat(knee / 2, knee));
            double previous = 0;
            for (int i = 1; i <= 10_000; i++) {
                double raw = i * 100.0;
                double value = effectiveStat(raw, knee);
                check(value > previous && value <= raw + 1e-9 && Double.isFinite(value));
                previous = value;
            }
            check(effectiveStat(MAX_EXACT_INTEGER_STAT, knee) > previous);
        }
        close(3_000, effectiveStat(4_000, 1_000));
        close(11_000, manaBasis(100));
        close(200, potentialRegenPerSecond(100, 0));
        close(220, potentialRegenPerSecond(100, 1));
        close(0, potentialRegenPerSecond(100, -20));
        rejects(() -> effectiveStat(Double.NaN, 1_000));
        rejects(() -> effectiveStat(-1, 1_000));
        rejects(() -> effectiveStat(10, 0));
        for (Band band : Band.values()) {
            int low = quote(band, 100, 100, 1).orElseThrow();
            int cheap = quote(band, 1_000_000, 100, 1).orElseThrow();
            check(low == cheap);
            int heavy = quote(band, 1_000_000, 100, 3).orElseThrow();
            check(heavy >= low * 3 - 2);
            check(quote(band, 1_000_000, 1_000_000, 1).orElseThrow() > cheap);
            check(quote(band, 100, 101, 1).isEmpty());
            check(quote(band, 100, 100, Double.POSITIVE_INFINITY).isEmpty());
            check(quote(band, MAX_EXACT_INTEGER_STAT, MAX_EXACT_INTEGER_STAT, 1).isEmpty());
        }
        check(quote(Band.NOMINAL, 0, 0, 1).orElseThrow() == 20);
        check(quote(Band.NOMINAL, 100, 100, .5).isEmpty());
        for (double regen : new double[]{0, 1, 100, 10_000, 1e12}) {
            for (double upkeep : new double[]{0, 100, 500, 1e8}) {
                double bonus = manifestationBonus(regen, upkeep, .5);
                check(bonus <= upkeep * .5 && bonus <= regen * .5);
                if (upkeep > 0) check(bonus < upkeep);
            }
        }
        close(1, agilitySprintFactor(100_000, 0, 4));
        close(1.5, agilitySprintFactor(100, 100, 4));
        close(4, agilitySprintFactor(1_000_000, 100, 4));
        System.out.println("Uncapped progression pure-rule checks passed: " + checks);
    }
}
