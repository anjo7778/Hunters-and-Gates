package com.huntersandgates.society;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;
import java.util.UUID;

/** A private authored opportunity, with no XP, money, item or family balance. */
public record NativeNpcSystemState(UUID hunter, long worldSeed, NativeMedicalSupportReceipt acquisition,
                                   NativeMedicalSupportReceipt observed, NativeMedicalSupportReceipt completion,
                                   Settlement settlement) {
    public static final String TEMPLATE = "clinical-v1";
    public static final int COHORT_DENOMINATOR = 256;
    /** Authored starting reward: the pinned rank-one native training minimum. */
    public static final int QUEST_RAW_XP = 28;
    public enum Settlement { ACTIVE, REWARDED, NATIVE_SETTLED, DISABLED, QUARANTINED }

    public NativeNpcSystemState {
        Objects.requireNonNull(hunter); Objects.requireNonNull(acquisition);
        Objects.requireNonNull(observed); Objects.requireNonNull(settlement);
        if (!hunter.equals(acquisition.hunter()) || !hunter.equals(observed.hunter())
                || !cohort(worldSeed, hunter) || !fullTreatment(acquisition)
                || observed.cycle() < acquisition.cycle()
                || observed.cycle() == acquisition.cycle() && !observed.equals(acquisition)
                || (settlement == Settlement.ACTIVE) != (completion == null))
            throw new IllegalArgumentException("Invalid native NPC System ownership");
        if (completion != null && (!completion.equals(observed) || !hunter.equals(completion.hunter())
                || !fullTreatment(completion) || completion.cycle() <= acquisition.cycle()
                || completion.patient().equals(acquisition.patient())
                || completion.wound().equals(acquisition.wound())))
            throw new IllegalArgumentException("Invalid prospective clinical objective completion");
    }

    /** Fixed identity cohort, independent of level, class, family, morality and repeated attempts. */
    public static boolean cohort(long seed, UUID hunter) {
        Objects.requireNonNull(hunter);
        try {
            var hash = MessageDigest.getInstance("SHA-256");
            hash.update(("huntersgates:npc-system:" + TEMPLATE + ":NATIVE_HUNTER:").getBytes(StandardCharsets.UTF_8));
            hash.update(ByteBuffer.allocate(24).putLong(seed).putLong(hunter.getMostSignificantBits())
                    .putLong(hunter.getLeastSignificantBits()).array());
            return hash.digest()[0] == 0;
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 unavailable", impossible); }
    }

    public static boolean fullTreatment(NativeMedicalSupportReceipt receipt) {
        return receipt != null && receipt.restoredMilliHealth() == NativeMedicalSupportReceipt.MAX_RESTORED_MILLI_HEALTH;
    }
    public static NativeNpcSystemState acquire(long seed, NativeMedicalSupportReceipt receipt) {
        return new NativeNpcSystemState(receipt.hunter(), seed, receipt, receipt, null, Settlement.ACTIVE);
    }
    public boolean active() { return settlement == Settlement.ACTIVE; }
    public boolean newSource(NativeMedicalSupportReceipt receipt) {
        if (receipt == null || !hunter.equals(receipt.hunter())) throw new IllegalArgumentException("Foreign clinical source");
        return active() && receipt.cycle() > observed.cycle() && !receipt.wound().equals(observed.wound());
    }
    public boolean completes(NativeMedicalSupportReceipt receipt) {
        return newSource(receipt) && fullTreatment(receipt) && receipt.cycle() > acquisition.cycle()
                && !receipt.patient().equals(acquisition.patient()) && !receipt.wound().equals(acquisition.wound());
    }
    public NativeNpcSystemState observe(NativeMedicalSupportReceipt receipt) {
        if (!newSource(receipt)) return this;
        return new NativeNpcSystemState(hunter, worldSeed, acquisition, receipt, null, Settlement.ACTIVE);
    }
    public NativeNpcSystemState finish(NativeMedicalSupportReceipt receipt, Settlement outcome) {
        if (outcome == null || outcome == Settlement.ACTIVE) throw new IllegalArgumentException("A terminal outcome is required");
        if (!completes(receipt)) return this;
        return new NativeNpcSystemState(hunter, worldSeed, acquisition, receipt, receipt, outcome);
    }
}
