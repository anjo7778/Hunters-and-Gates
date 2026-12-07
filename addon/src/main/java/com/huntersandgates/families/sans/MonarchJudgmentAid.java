package com.huntersandgates.families.sans;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Transient witnessed ally wounds. One attempt per attacker, at most three per paid field. */
public final class MonarchJudgmentAid {
    public static final int MAX_ATTEMPTS = 3, MAX_PENDING = 8, WOUND_TICKS = 40;
    public record Wound(UUID patient, double harm, long tick) {}
    private final Map<UUID, Wound> pending = new HashMap<>();
    private final Set<UUID> spent = new HashSet<>();

    public void observe(UUID attacker, UUID patient, double harm, long tick) {
        if (attacker == null || patient == null || attacker.equals(patient)
                || !Double.isFinite(harm) || harm <= 0 || tick < 0
                || spent.size() >= MAX_ATTEMPTS || spent.contains(attacker)
                || pending.size() >= MAX_PENDING && !pending.containsKey(attacker)) return;
        // The latest genuine wound replaces, rather than accumulates, a previous patient record.
        pending.put(attacker, new Wound(patient, Math.min(4, harm), tick));
    }

    public Wound wound(UUID attacker) { return pending.get(attacker); }
    public void forget(UUID attacker) { pending.remove(attacker); }
    public Set<UUID> attackers() { return Set.copyOf(pending.keySet()); }

    public double quote(UUID attacker, UUID patient, long now, double missing, double reserve) {
        var wound = pending.get(attacker);
        if (wound == null || !wound.patient().equals(patient) || spent.contains(attacker)
                || spent.size() >= MAX_ATTEMPTS || now < wound.tick() || now - wound.tick() > WOUND_TICKS
                || !Double.isFinite(missing) || missing <= 0 || !Double.isFinite(reserve) || reserve <= 0) return 0;
        return Math.min(2, Math.min(wound.harm(), Math.min(missing, reserve)));
    }

    public boolean commit(UUID attacker, UUID patient, long now, double missing, double reserve, double amount) {
        if (!Double.isFinite(amount) || amount <= 0 || amount > quote(attacker, patient, now, missing, reserve)) return false;
        pending.remove(attacker);
        spent.add(attacker);
        return true;
    }
    public void clear() { pending.clear(); spent.clear(); }
}
