package com.huntersandgates.families.sans.gametest.mixin;

import com.huntersandgates.families.sans.JudgmentTrialRules;
import java.util.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only observation of authored cues and live room state, never objective mutation. */
@Mixin(targets="com.huntersandgates.families.sans.JudgmentHall$Session",remap=false)
public interface JudgmentSessionTestAccess {
    @Accessor("chamber") JudgmentTrialRules.Chamber chamber();
    @Accessor("enemies") Map<UUID,Mob> enemies();
    @Accessor("paidBones") Set<String> paidBones();
    @Accessor("soulTargets") Set<UUID> soulTargets();
    @Accessor("visitedSeals") Set<Integer> visitedSeals();
    @Accessor("hazard") Vec3 hazard();
    @Accessor("guards") int guards();
    @Accessor("phase") int phase();
    @Accessor("killed") Set<UUID> killed();
    @Accessor("bossAttacked") boolean bossAttacked();
    @Accessor("phaseThreeSweep") boolean phaseThreeSweep();
    @Accessor("phaseThreeRings") boolean phaseThreeRings();
    @Accessor("boneStrike") long boneStrike();
    @Accessor("boneLane") double boneLane();
    @Accessor("boneEvasions") int boneEvasions();
    @Accessor("formationOutcomes") int formationOutcomes();
    @Accessor("heals") int heals();
    @Accessor("channelTarget") UUID channelTarget();
    @Accessor("attackAt") long attackAt();
    @Accessor("sweepStart") long sweepStart();
    @Accessor("eruptionAt") long eruptionAt();
    @Accessor("preparations") Map<UUID,?> preparations();
    @Accessor("sanctuaryActive") boolean sanctuaryActive();
    @Accessor("sanctuaries") int sanctuaries();
    @Accessor("secondBeamAt") long secondBeamAt();
    @Accessor("duelistStrike") long duelistStrike();
    @Accessor("duelistAim") Vec3 duelistAim();
}
