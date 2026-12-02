package com.huntersandgates.monster;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Per-recipient sound pacing only. The existing incident receipts still own text warnings. */
public final class GateWarningAudio {
    public static final long MIN_INTERVAL_TICKS = 100;
    private final Map<UUID,Long> last = new HashMap<>();

    public boolean allow(UUID player, long now) {
        if (player == null || now < 0) return false;
        Long previous = last.get(player);
        if (previous != null && now >= previous && now - previous < MIN_INTERVAL_TICKS) return false;
        last.put(player, now);
        return true;
    }

    public void prune(Set<UUID> online) {
        last.keySet().retainAll(online);
    }
}
