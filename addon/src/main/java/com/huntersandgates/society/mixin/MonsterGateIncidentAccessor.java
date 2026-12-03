package com.huntersandgates.society.mixin;

import com.huntersandgates.monster.NativeMonsterIncident;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateBreakResponseManager$Incident", remap = false)
public interface MonsterGateIncidentAccessor extends NativeMonsterIncident {
    @Accessor("id") UUID hg$monsterId();
    @Accessor("origin") BlockPos hg$monsterOrigin();
    @Accessor("rank") int hg$monsterRank();
    @Accessor("guildId") UUID hg$monsterGuild();
    @Accessor("guildId") void hg$monsterSetGuild(UUID value);
    @Accessor("teamId") void hg$monsterSetTeam(UUID value);
    @Accessor("operationId") void hg$monsterSetOperation(UUID value);
    @Accessor("guildName") void hg$monsterSetGuildName(String value);
    @Accessor("teamName") void hg$monsterSetTeamName(String value);
    @Accessor("responders") List<UUID> hg$monsterResponders();
    @Accessor("historicalResponders") List<UUID> hg$monsterHistoricalResponders();
    @Accessor("resolved") boolean hg$monsterResolved();
    @Accessor("resolved") void hg$monsterSetResolved(boolean resolved);
    @Accessor("resolvedAt") void hg$monsterSetResolvedAt(long tick);
}
