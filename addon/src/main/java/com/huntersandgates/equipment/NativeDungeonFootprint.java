package com.huntersandgates.equipment;

import net.minecraft.core.BlockPos;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;

/** Read-only geometry of one native instance; not participant, party or reward authorization. */
public final class NativeDungeonFootprint {
    private NativeDungeonFootprint() {}
    public static boolean contains(DungeonInstanceSavedData.Instance instance, BlockPos point) {
        return instance!=null && point!=null && (instance.rooms().stream().anyMatch(room->room.bounds().contains(point))
                ||instance.carvedConnections().stream().anyMatch(bounds->bounds.contains(point)));
    }
    /** Planning view only; every actual foot point still needs full bounds and collision checks. */
    public static boolean containsColumn(DungeonInstanceSavedData.Instance instance, BlockPos point) {
        return instance!=null && point!=null && (instance.rooms().stream().anyMatch(room->column(room.bounds(),point))
                ||instance.carvedConnections().stream().anyMatch(bounds->column(bounds,point)));
    }
    private static boolean column(DungeonInstanceSavedData.Bounds bounds,BlockPos point) {
        return point.getX()>=bounds.min().getX() && point.getX()<=bounds.max().getX()
                &&point.getZ()>=bounds.min().getZ() && point.getZ()<=bounds.max().getZ();
    }
}
