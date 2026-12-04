package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.SansGodQualification;
import com.huntersandgates.families.sans.SansGodQualificationQuest;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/**
 * Test-only source for exercising the actual quest journal and claim gates.
 * Synthetic observations here are not natural-world gameplay acceptance. Tests
 * must establish real native prerequisites and learned skills first, then let
 * ordinary server ticks advance; this helper never seeds a production grant.
 */
public final class SansGodQualificationFixture {
    private SansGodQualificationFixture() {}
    public static void observeGoal(ServerPlayer player, String goalId, UUID encounter, UUID target) {
        var goal = SansGodQualificationQuest.goals().stream().filter(g -> g.challenge().id().equals(goalId)).findFirst().orElseThrow();
        var definition = goal.challenge();
        String ability = goalId.equals("sans_god_quest_spatial") ? "shortcut"
                : definition.abilities().stream().sorted().findFirst().orElseThrow();
        var kind = goalId.equals("sans_god_quest_spatial") ? MasteryEvidence.Kind.TELEPORT
                : definition.kinds().stream().min(java.util.Comparator.comparing(MasteryEvidence.Kind::name)).orElseThrow();
        SansGodQualification.observe(player, new MasteryEvidence(UUID.randomUUID(), encounter, target,
                ability, kind, player.getServer().overworld().getGameTime(), 4,
                kind != MasteryEvidence.Kind.HEAL, false, false, definition.tactics()));
    }
}
