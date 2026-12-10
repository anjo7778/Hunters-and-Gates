package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.Objects;

/** Policy-specific state stored inside the existing native character growth tag. */
public record BoundedNpcProgress(HumanRank rawGrowthTarget, NpcMonarchProgress monarch) {
    public BoundedNpcProgress {
        Objects.requireNonNull(rawGrowthTarget, "rawGrowthTarget");
        Objects.requireNonNull(monarch, "monarch");
    }

    public static BoundedNpcProgress adopt(NpcGrowthProfile growth) {
        return new BoundedNpcProgress(growth.currentRank(), NpcMonarchProgress.NONE);
    }

    public BoundedNpcProgress withTarget(HumanRank target) {
        return new BoundedNpcProgress(target, monarch);
    }

    public BoundedNpcProgress withMonarch(NpcMonarchProgress value) {
        return new BoundedNpcProgress(rawGrowthTarget, value);
    }
}
