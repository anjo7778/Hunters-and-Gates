package com.huntersandgates.progression;

import java.math.BigDecimal;
import java.util.Random;
import static com.huntersandgates.progression.NativeLevelBatchPlan.*;
import static com.huntersandgates.progression.UncappedProgressionRules.requiredBetween;

/** Pure adapter contract tests, not a transformed Mixin or Minecraft execution. */
public final class NativeLevelBatchPlanProbe {
    private static int checks;
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Check " + (++checks)); checks++; }
    private static Snapshot snapshot(double level, double xp) {
        return new Snapshot(level, xp, 0, 10, 20, 30, 40, 50, 60, 7);
    }
    private static Snapshot after(Snapshot s, Plan p) {
        if (!p.ready()) return s;
        int n = p.gained();
        return new Snapshot(p.level(), p.remainingXp(), s.rank(), s.strength()+n, s.agility()+n,
                s.perception()+n, s.vitality()+n, s.intelligence()+n, s.durability()+n, s.skillPoints()+p.skillPoints());
    }
    public static void main(String[] args) {
        checks = 0;
        var random = new Random(20261209L);
        for (int i=0; i<8000; i++) {
            int start = random.nextInt(600), cap = random.nextBoolean() ? 0 : 1 + random.nextInt(400);
            // Binary fractions exactly representable in native storage.
            double bank = random.nextInt(10_000_000) / 8.0;
            int expected = start; double left = bank;
            while ((cap <= 0 || expected < Math.min(300,cap)) && left >= 16L*expected+8L) {
                left -= 16L*expected+8L; expected++;
            }
            Snapshot s = snapshot(start,bank); Plan p = plan(s,cap); Snapshot result = after(s,p);
            check(result.level()==expected); check(result.xp()==left);
            check(result.skillPoints()==s.skillPoints()+3L*(expected-start));
            check(result.strength()==s.strength()+expected-start && result.agility()==s.agility()+expected-start);
            check(result.perception()==s.perception()+expected-start && result.vitality()==s.vitality()+expected-start);
            check(result.intelligence()==s.intelligence()+expected-start && result.durability()==s.durability()+expected-start);
            check(plan(result,cap).status()==Status.NO_GAIN);
        }
        for (int level : new int[]{1, 100, 250, 1000, 10000, 100000, 1000000}) {
            double bank = requiredBetween(0,level).doubleValue()+.125;
            Plan p=plan(snapshot(0,bank),0);
            check(p.ready() && p.level()==level && p.remainingXp()==.125 && p.skillPoints()==3*level);
            check(plan(snapshot(0,Math.nextDown(requiredBetween(0,level).doubleValue())),0).level()==level-1);
        }
        // Native signed-int multiplication starts overflowing at this level. Use a few exact next costs.
        int boundary=134_217_728;
        double bank=requiredBetween(boundary,boundary+4).doubleValue()+.25;
        Plan p=plan(snapshot(boundary,bank),0);
        check(p.ready() && p.gained()==4 && p.remainingXp()==.25 && p.skillPoints()==12);
        check(plan(snapshot(boundary,0),0).status()==Status.NO_GAIN);
        // Wide awards remain banked and the original native signed-int reward never wraps.
        int target=2 * MAX_LEVELS_PER_BATCH; // two exact, maximum safe tranches
        double huge=requiredBetween(0,target).doubleValue();
        Snapshot s=snapshot(0,huge); BigDecimal consumed=BigDecimal.ZERO;
        int batches=0;
        while (true) {
            p=plan(s,0);
            if(!p.ready()) { check(p.status()==Status.NO_GAIN); break; }
            check(p.gained()<=MAX_LEVELS_PER_BATCH && p.skillPoints()>0);
            BigDecimal delta=new BigDecimal(s.xp()).subtract(new BigDecimal(p.remainingXp()));
            check(delta.compareTo(requiredBetween((int)s.level(),p.level()))==0);
            consumed=consumed.add(delta); s=after(s,p); batches++; check(batches<=4);
        }
        check(s.level()==target);
        check(batches==2);
        check(s.skillPoints()==7+3L*(long)s.level());
        check(consumed.add(new BigDecimal(s.xp())).compareTo(new BigDecimal(huge))==0);
        check(plan(snapshot(1000,1e6),150).status()==Status.NO_GAIN);
        check(plan(snapshot(1,Double.NaN),0).status()==Status.INVALID_STATE);
        check(plan(snapshot(1.5,100),0).status()==Status.INVALID_STATE);
        check(plan(snapshot(-1,100),0).status()==Status.INVALID_STATE);
        check(plan(snapshot(1,-1),0).status()==Status.INVALID_STATE);
        check(plan(snapshot(1,Double.POSITIVE_INFINITY),0).status()==Status.INVALID_STATE);
        check(plan(snapshot(1,Double.MAX_VALUE),2).status()==Status.UNREPRESENTABLE_XP);
        check(plan(new Snapshot(0,8,0,Double.NaN,0,0,0,0,0,0),0).status()==Status.UNREPRESENTABLE_REWARD);
        check(plan(new Snapshot(0,8,0,0,0,0,0,0,0,UncappedProgressionRules.MAX_EXACT_INTEGER_STAT),0).status()==Status.UNREPRESENTABLE_REWARD);
        check(plan(new Snapshot(0,8,0,0,0,0,0,0,0,.1),0).ready());
        check(plan(new Snapshot(0,8,0,UncappedProgressionRules.MAX_EXACT_INTEGER_STAT,0,0,0,0,0,0),0).status()==Status.UNREPRESENTABLE_REWARD);
        System.out.println("Native level batch planner checks passed: "+checks);
    }
}
