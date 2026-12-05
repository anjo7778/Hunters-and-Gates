package com.huntersandgates.society;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/** One completed original local delivery, never an inventory, shipment or XP balance. */
public record NativeLocalLogisticsReceipt(UUID hunter, UUID body, UUID guild, UUID gate,
                                         long claimTick, long sessionCycle, long lastMineTick,
                                         long collectedTick, long cycle, long previousWorkCycle,
                                         long policyRevision, int rank, String crystal,
                                         int offered, int delivered, int storedBefore, int storedAfter,
                                         int storageBefore, int storageAfter, int reserve,
                                         int sessionCrystals, long treasury) {
    public static final String RULE = "native-local-porter-v1";
    public static final int MAX_DELIVERY = 64;
    public static final int MAX_RAW_XP = 7;

    public NativeLocalLogisticsReceipt {
        Objects.requireNonNull(hunter); Objects.requireNonNull(body);
        Objects.requireNonNull(guild); Objects.requireNonNull(gate); Objects.requireNonNull(crystal);
        if (claimTick < 0 || lastMineTick < claimTick || collectedTick < lastMineTick
                || cycle < 0 || sessionCycle < -1 || sessionCycle > cycle
                || previousWorkCycle < -1 || previousWorkCycle >= cycle || policyRevision < 1
                || rank < 1 || rank > 6 || !crystal.equals(crystalForRank(rank))
                || offered < 1 || offered > MAX_DELIVERY || delivered < 1 || delivered > offered
                || storedBefore < offered || storedAfter < 0 || storageBefore < 0 || storageAfter < 0
                || (long) storedBefore - storedAfter != delivered
                || (long) storageAfter - storageBefore != delivered
                || reserve < 0 || sessionCrystals < 0 || treasury < 0)
            throw new IllegalArgumentException("Invalid completed native local delivery");
    }

    /** Exact pinned native E..S mapping; exceptional ranks are not silently clamped. */
    public static String crystalForRank(int rank) {
        return switch (rank) {
            case 1 -> "sololeveling:mana_crystal_e";
            case 2 -> "sololeveling:mana_crystal_d";
            case 3 -> "sololeveling:mana_crystal_c";
            case 4 -> "sololeveling:mana_crystal_b";
            case 5 -> "sololeveling:mana_crystal_a";
            case 6 -> "sololeveling:mana_crystal_s";
            default -> throw new IllegalArgumentException("Unsupported original crystal rank");
        };
    }

    public UUID event() {
        String source = "huntersgates:" + RULE + ":" + hunter + ":" + body + ":" + guild + ":" + gate
                + ":" + claimTick + ":" + sessionCycle + ":" + lastMineTick + ":" + collectedTick
                + ":" + cycle + ":" + previousWorkCycle + ":" + policyRevision + ":" + rank + ":" + crystal
                + ":" + offered + ":" + delivered + ":" + storedBefore + ":" + storedAfter
                + ":" + storageBefore + ":" + storageAfter + ":" + reserve + ":" + sessionCrystals + ":" + treasury;
        return UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8));
    }

    /** Provisional conservative tuning: at most a quarter of the native minimum 28-XP lesson. */
    public long rawXp() { return Math.min(MAX_RAW_XP, delivered); }
}
