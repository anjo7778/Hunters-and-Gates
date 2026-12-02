package com.huntersandgates.monster;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;

/** A view of the native incident, not a second roster or result owner. */
public interface NativeMonsterIncident {
    UUID hg$monsterId();
    BlockPos hg$monsterOrigin();
    int hg$monsterRank();
    UUID hg$monsterGuild();
    List<UUID> hg$monsterResponders();
    List<UUID> hg$monsterHistoricalResponders();
    boolean hg$monsterResolved();
    void hg$monsterSetResolved(boolean resolved);
    void hg$monsterSetResolvedAt(long tick);
}
