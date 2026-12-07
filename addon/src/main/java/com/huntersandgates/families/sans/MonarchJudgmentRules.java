package com.huntersandgates.families.sans;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Bounded confirmed-harm receipts. A quotation has no effect until an actual paid-source hit commits it. */
public final class MonarchJudgmentRules {
    public static final int MAXIMUM_TARGETS = 8;
    public static final double MAXIMUM_DEBT = 12;
    private final LinkedHashMap<UUID, Double> debts = new LinkedHashMap<>();
    private double remainingReturn;

    public MonarchJudgmentRules(boolean masteredVerdict) { remainingReturn = masteredVerdict ? 32 : 24; }

    public void observe(UUID attacker, double actualDamage) {
        if (attacker == null || !Double.isFinite(actualDamage) || actualDamage <= 0 || remainingReturn <= 0
                || debts.size() >= MAXIMUM_TARGETS && !debts.containsKey(attacker)) return;
        debts.put(attacker, Math.min(MAXIMUM_DEBT, debts.getOrDefault(attacker, 0D) + actualDamage));
    }
    public double quote(UUID attacker) { return Math.min(remainingReturn, debts.getOrDefault(attacker, 0D) * .5); }
    public boolean commit(UUID attacker, double returned) {
        if (!Double.isFinite(returned) || returned <= 0 || returned > quote(attacker)) return false;
        remainingReturn = Math.max(0, remainingReturn - returned);
        double balance = debts.getOrDefault(attacker, 0D) - returned * 2;
        if (balance > .0001) debts.put(attacker, balance); else debts.remove(attacker);
        return true;
    }
    public List<UUID> targets() { return List.copyOf(debts.keySet()); }
    public void retain(Set<UUID> visibleHostiles) { debts.keySet().retainAll(visibleHostiles); }
    /** Aid consumes the very same source reserve; it cannot generate or refill retaliation. */
    public boolean spendAid(double amount) {
        if (!Double.isFinite(amount) || amount <= 0 || amount > 2 || amount > remainingReturn) return false;
        remainingReturn = Math.max(0, remainingReturn - amount);
        return true;
    }
    public double remainingReturn() { return remainingReturn; }
    public void clear() { debts.clear(); }
}
