package com.huntersandgates.society.raid;

import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import static com.huntersandgates.society.raid.RaidInstanceScope.Point;

/** Read only the exact native instance exit metadata. No portal activation or teleport request. */
public final class NativeRaidExitStatus {
    private NativeRaidExitStatus() {}

    public static RaidExitEvidence.NativeExit read(DungeonInstanceSavedData.Instance instance){
        if(instance==null)return null;
        var exit=instance.exit().orElse(null);
        return new RaidExitEvidence.NativeExit(instance.completed(),instance.returnPortalSuppressed(),
                instance.returnPortalDeferred(),exit==null?null:new Point(exit.getX(),exit.getY(),exit.getZ()));
    }
}
