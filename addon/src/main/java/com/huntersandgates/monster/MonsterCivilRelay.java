package com.huntersandgates.monster;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Bounded, acknowledged handoff to a city ledger whose resolved incident IDs cannot reopen. */
final class MonsterCivilRelay {
    enum Status { MISSING, ACTIVE, RESOLVED }
    interface City {
        Status status(UUID id) throws ReflectiveOperationException;
        void observe(UUID id, MonsterDisasters.BlockAnchor anchor) throws ReflectiveOperationException;
        void resolve(UUID id) throws ReflectiveOperationException;
    }
    static final class Progress {
        int episode = -1, previous;
        boolean reconciled;
    }
    private MonsterCivilRelay() {}
    static UUID episodeId(UUID area, int episode) {
        if (episode < 0 || episode >= MonsterDisasters.MAX_MEMBERS_PER_INCIDENT)
            throw new IllegalArgumentException("Invalid civil episode");
        return episode == 0 ? area : UUID.nameUUIDFromBytes(("hg-civil-episode-1:" + area + ":" + episode).getBytes(StandardCharsets.UTF_8));
    }
    /** At most one old episode and one current episode are checked per visit. No void callback is an acknowledgement. */
    static boolean sync(Progress progress, UUID area, int episode, MonsterDisasters.BlockAnchor anchor,
                        boolean active, City city) throws ReflectiveOperationException {
        if (city == null) return false;
        UUID current = episodeId(area,episode);
        if (progress.episode != episode) {
            progress.episode = episode; progress.previous = 0; progress.reconciled = episode == 0;
        }
        if (episode > 0) {
            UUID old = episodeId(area,progress.previous);
            if (city.status(old) == Status.ACTIVE) {
                city.resolve(old);
                if (city.status(old) == Status.ACTIVE) return false;
            }
            if (++progress.previous == episode) { progress.previous = 0; progress.reconciled = true; }
            // Finish the initial reconciliation before opening a new city incident. Later visits keep
            // checking old IDs in case an independent native observation recreated an evicted record.
            if (!progress.reconciled) return false;
        }
        Status observed = city.status(current);
        if (active && observed == Status.MISSING) {
            city.observe(current,anchor); observed = city.status(current);
        } else if (!active && observed == Status.ACTIVE) {
            city.resolve(current); observed = city.status(current);
        }
        return active ? observed == Status.ACTIVE : observed != Status.ACTIVE;
    }
}
