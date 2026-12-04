package com.huntersandgates.evolution.system;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import static com.huntersandgates.evolution.system.NpcSystemState.*;

/** Private native registration checkpoint. No physical item or player System is owned here. */
public record NpcSystemEnrollment(long policyRevision, NpcSystemState state) {
    public NpcSystemEnrollment {
        Objects.requireNonNull(state);
        if (policyRevision < -1 || !registrationId(state.hunter()).equals(state.awakening())
                || state.selection() == Selection.SUPPORT || state.observed().support() != 0)
            throw new IllegalArgumentException("Invalid native NPC System enrollment");
    }
    /** Stable native profile identity, not evidence of a witnessed civilian awakening. */
    public static UUID registrationId(UUID hunter) {
        return UUID.nameUUIDFromBytes(("huntersgates:npc-system-registration:v1:" + hunter).getBytes(StandardCharsets.UTF_8));
    }
    public static NpcSystemEnrollment register(UUID hunter, long worldSeed, long revision, Policy policy, Counters baseline) {
        if (revision < 0 || baseline.support() != 0) throw new IllegalArgumentException("Invalid registration baseline");
        var state = NpcSystemState.select(hunter, registrationId(hunter), worldSeed, policy, baseline, false);
        return new NpcSystemEnrollment(revision, state.issue(policy, baseline));
    }
    /** A setting revision change consumes unsampled counters without retroactive quest credit. */
    public NpcSystemEnrollment observe(long revision, Policy policy, Counters totals, boolean eligible) {
        if (revision < -1 || revision >= 0 && policyRevision >= 0 && revision < policyRevision)
            throw new IllegalArgumentException("Regressed NPC System settings");
        var effective = eligible && revision >= 0 ? policy : Policy.disabled();
        var next = state.observe(revision == policyRevision ? effective : Policy.disabled(), totals);
        next = next.issue(effective, totals);
        var result = new NpcSystemEnrollment(revision, next);
        return result.equals(this) ? this : result;
    }
    /** Fixed authored bonus; its native growth owner must commit this together with the settled quest. */
    public long rewardXp(Policy policy) {
        if (state.pendingReward(policy) == null) return 0;
        return switch (state.selection()) {
            case TRAINING -> 400;
            case RAID -> 1_200;
            default -> throw new IllegalStateException("Unsupported native quest reward");
        };
    }
    public NpcSystemEnrollment acknowledge(Policy policy) {
        var key = state.pendingReward(policy);
        if (key == null) throw new IllegalStateException("No available native System reward");
        return new NpcSystemEnrollment(policyRevision, state.acknowledgeCommitted(key));
    }
    public String encode() { return "1|" + policyRevision + "\n" + NpcSystemCodec.encode(state); }
    public static NpcSystemEnrollment decode(String payload, UUID hunter) {
        if (payload == null || payload.length() > 600) throw new IllegalArgumentException("Invalid enrollment payload");
        int end = payload.indexOf('\n');
        if (end < 3 || !payload.startsWith("1|")) throw new IllegalArgumentException("Unknown enrollment schema");
        var decoded = new NpcSystemEnrollment(Long.parseLong(payload.substring(2, end)), NpcSystemCodec.decode(payload.substring(end + 1), hunter));
        if (!decoded.encode().equals(payload)) throw new IllegalArgumentException("Noncanonical enrollment payload");
        return decoded;
    }
}
