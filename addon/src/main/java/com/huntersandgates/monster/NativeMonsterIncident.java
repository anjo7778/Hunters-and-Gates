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
    void hg$monsterSetGuild(UUID value);
    void hg$monsterSetTeam(UUID value);
    void hg$monsterSetOperation(UUID value);
    void hg$monsterSetGuildName(String value);
    void hg$monsterSetTeamName(String value);
    List<UUID> hg$monsterResponders();
    List<UUID> hg$monsterHistoricalResponders();
    boolean hg$monsterResolved();
    void hg$monsterSetResolved(boolean resolved);
    void hg$monsterSetResolvedAt(long tick);
}
