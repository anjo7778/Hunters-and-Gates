package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.Objects;

/** Policy-specific state stored inside the existing native character growth tag. */
public record BoundedNpcProgress(HumanRank rawGrowthTarget, NpcMonarchProgress monarch,
                                 long deferredRaid, int deferredGateRank, long closedTrainingThrough) {
    public BoundedNpcProgress(HumanRank rawGrowthTarget, NpcMonarchProgress monarch,
                              long deferredRaid, int deferredGateRank) {
        this(rawGrowthTarget, monarch, deferredRaid, deferredGateRank, 0);
    }

    public BoundedNpcProgress(HumanRank rawGrowthTarget, NpcMonarchProgress monarch) {
        this(rawGrowthTarget, monarch, 0, 0);
    }

    public BoundedNpcProgress {
        Objects.requireNonNull(rawGrowthTarget, "rawGrowthTarget");
        Objects.requireNonNull(monarch, "monarch");
        if (closedTrainingThrough < 0 || monarch.bound() && closedTrainingThrough != 0)
            throw new IllegalArgumentException("Invalid closed human training range");
        if (deferredRaid < 0 || deferredGateRank < 0 || deferredGateRank > 9
                || deferredRaid == 0 && deferredGateRank != 0 || monarch.bound() && deferredRaid != 0)
            throw new IllegalArgumentException("Invalid deferred human raid evidence");
    }

    public static BoundedNpcProgress adopt(NpcGrowthProfile growth) {
        return new BoundedNpcProgress(growth.currentRank(), NpcMonarchProgress.NONE);
    }

    public BoundedNpcProgress withTarget(HumanRank target) {
        return new BoundedNpcProgress(target, monarch, deferredRaid, deferredGateRank, closedTrainingThrough);
    }

    /** Only the latest unprocessed raid can carry evidence. Zero rank bars a breakthrough. */
    BoundedNpcProgress withDeferredRaid(long raid, int rank) {
        if (deferredRaid == raid && deferredGateRank == rank) return this;
        return new BoundedNpcProgress(rawGrowthTarget, monarch, raid, rank, closedTrainingThrough);
    }

    /** Last session already observed at a closed target, still awaiting bounded processing. */
    BoundedNpcProgress withClosedTrainingThrough(long session) {
        if (closedTrainingThrough == session) return this;
        return new BoundedNpcProgress(rawGrowthTarget, monarch, deferredRaid, deferredGateRank, session);
    }

    public BoundedNpcProgress withMonarch(NpcMonarchProgress value) {
        return new BoundedNpcProgress(rawGrowthTarget, value);
    }
}
