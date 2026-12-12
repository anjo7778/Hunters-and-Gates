package com.huntersandgates.families.sans.ranged;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** Original private encounter capability, not a career, player resource owner
 * or caller-constructible boss profile. Only the two live encounter owners can
 * issue a permit, and their private constructors bind one actual body. */
public sealed interface RangedJudgmentOpponentPermit
        permits RangedLastJudgmentTrial.BossPermit, RangedAscensionTrials.EnemyPermit {
    Mob boss();
    ServerPlayer challenger();
    UUID attempt();
    int baseline();
    boolean current();
    boolean mayAct();
}
