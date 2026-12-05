package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Bounded source receipts within the original growth record; never a second XP balance. */
public record NativeGateSurveys(UUID hunter, List<UUID> gates, NativeGateSurveyReceipt latest) {
    public static final int CAPACITY = 256;

    public NativeGateSurveys {
        Objects.requireNonNull(hunter); Objects.requireNonNull(latest);
        gates = List.copyOf(Objects.requireNonNull(gates));
        if (gates.isEmpty() || gates.size() > CAPACITY || new HashSet<>(gates).size() != gates.size()
                || gates.size() > latest.workDaysAfter()
                || !hunter.equals(latest.hunter()) || !gates.contains(latest.gate()))
            throw new IllegalArgumentException("Invalid retained native Gate surveys");
    }

    public static NativeGateSurveys first(NativeGateSurveyReceipt receipt) {
        return new NativeGateSurveys(receipt.hunter(), List.of(receipt.gate()), receipt);
    }

    public boolean contains(UUID gate) { return gates.contains(gate); }
    public boolean full() { return gates.size() == CAPACITY; }

    /** No eviction or reset window can make a previously surveyed Gate rewardable again. */
    public NativeGateSurveys observe(NativeGateSurveyReceipt receipt) {
        Objects.requireNonNull(receipt);
        if (!hunter.equals(receipt.hunter())) throw new IllegalArgumentException("Gate survey belongs to another Hunter");
        if (receipt.cycle() <= latest.cycle() || receipt.previousWorkCycle() < latest.cycle()
                || receipt.workDaysBefore() < latest.workDaysAfter()
                || receipt.observedTick() < latest.observedTick()
                || receipt.policyRevision() < latest.policyRevision()) return this;
        if (contains(receipt.gate())) return new NativeGateSurveys(hunter, gates, receipt);
        if (full()) return this; // Capacity never pauses original work or other earned growth.
        var retained = new ArrayList<>(gates); retained.add(receipt.gate());
        return new NativeGateSurveys(hunter, retained, receipt);
    }
}
