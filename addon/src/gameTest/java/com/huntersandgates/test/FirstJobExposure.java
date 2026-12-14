package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;

/** Dedicated server only. GameTestServer's three vanilla dimensions omit the
 * original Job dungeon. The Fighter, System and starting XP bank are controlled. */
final class FirstJobExposure {
    private static final int threshold = 40;
    private final int start;
    private final java.util.Optional<?> role;
    private final SololevelingModVariables.PlayerVariables state;
    private UUID attempt;
    private int entered;
    private int steps;
    private double walked;
    private net.minecraft.world.phys.Vec3 entrance;

    // Walk the original flat entry corridor under normal packet validation.
    // Never target an unseen enemy, break a block or issue an attack. Stop
    // once in contact, during knockback, or when floor/body checks fail.
    private void approach(ServerPlayer p,int elapsed,java.util.Map<String,Object> report){
        var level=p.serverLevel();
        if(elapsed<60 || p.isChangingDimension() || p.isNoGravity() || p.isPassenger()
                || p.hurtTime>0 || p.getDeltaMovement().y>.01 || level==p.server.overworld())return;
        var at=p.blockPosition();
        if(!level.hasChunkAt(at)||!level.getBlockState(at.below()).isFaceSturdy(level,at.below(),net.minecraft.core.Direction.UP))return;
        if(entrance==null){
            entrance=p.position();
            report.put("entrance",entrance.toString());
        }
        var nearest=observed.stream().filter(m->m.tickCount>0 && m.level()==level && m.isAlive() && !m.isRemoved()
                && level.getEntity(m.getUUID())==m && m instanceof net.minecraft.world.entity.monster.Enemy
                && p.distanceToSqr(m)<24*24 && p.hasLineOfSight(m))
                .min(java.util.Comparator.comparingDouble(m->p.distanceToSqr(m))).orElse(null);
        if(nearest!=null&&p.distanceToSqr(nearest)<2.25)return;
        var from=p.position();
        var goal=nearest!=null?nearest.position():entrance.add(0,0,12);
        var toward=goal.subtract(from).multiply(1,0,1);
        if(toward.lengthSqr()<.01 || walked>=36)return;
        for(int angle:new int[]{0,30,-30,60,-60}){
            var delta=toward.normalize().yRot((float)Math.toRadians(angle)).scale(.14);
            var to=from.add(delta);
            var floor=net.minecraft.core.BlockPos.containing(to).below();
            var box=p.getBoundingBox().expandTowards(delta);
            if(!level.hasChunkAt(floor)||!level.getWorldBorder().isWithinBounds(box)
                    ||!level.getBlockState(floor).isFaceSturdy(level,floor,net.minecraft.core.Direction.UP)
                    ||!level.noCollision(p,box))continue;
            float yaw=(float)Math.toDegrees(Math.atan2(-toward.x,toward.z));
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                    to.x,to.y,to.z,yaw,0,true));
            if(p.position().distanceToSqr(to)<1e-8){
                steps++;
                walked+=p.position().distanceTo(from);
                report.put("accepted_steps",steps);
                report.put("distance",walked);
            }
            return;
        }
    }

    private final java.util.Set<net.minecraft.world.entity.Mob> observed =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    private static void require(boolean ok,String message) {
        if(!ok) throw new AssertionError(message);
    }

    private static SololevelingModVariables.PlayerVariables variables(ServerPlayer p) {
        return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
    }

    private static boolean connected(NativeSansRangedJourneyServer.Player body) {
        return body.transport.isConnected() && body.transport.getPacketListener()==body.p.connection
                && body.p.connection.player==body.p && body.p.server.getConnection().getConnections().contains(body.transport);
    }

    FirstJobExposure(NativeSansRangedJourneyServer.Player body) {
        var p=body.p;
        require(connected(body) && p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Original Survival owner");
        start=p.tickCount;
        require(HunterClassRegistry.assign(p,HunterClassRegistry.FIGHTER), "Ordinary native Fighter");
        role = HunterClassAccess.role(p);
        state = variables(p);
        state.Player = true;
        state.Level = state.prevLevel = threshold - 1;
        state.Strength = 10; state.Speed = 20; state.perception = 30;
        state.Vitality = 40; state.Intelligence = 50; state.Durability = 60;
        state.SkillPoints = 7;
        state.Xp = UncappedProgressionRules.requiredBetween(threshold-1,threshold).doubleValue() + .25;
        require(role.isPresent() && !JobChangeQuestManager.isUnlocked(p) && !JobChangeQuestManager.isVisible(p)
                && JobChangeQuestManager.activeAttemptId(p) == null, "No early first Job");
    }

    boolean tick(NativeSansRangedJourneyServer.Player body, java.util.Map<String,Object> report) {
        var p=body.p;
        var server=p.server;
        var level=server.overworld();
        var rule=level.getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL);
        int ticks=p.tickCount-start;
        if(attempt==null){
            require(connected(body) && p.isAlive() && server.getPlayerList().getPlayer(p.getUUID()) == p
                    && variables(p) == state && state.Player && !HunterMana.isFree(p) && rule.get() == threshold
                    && role.equals(HunterClassAccess.role(p)) && VesselRegistry.of(p).isEmpty()
                    && state.JOB == 0 && state.jobadvpoint == 0 && !JobChangeQuestManager.isFinished(p)
                    && !JobChangeQuestManager.isSelectionPending(p), "One original Survival Fighter with no Job or Vessel");
            if(ticks<5)return false;
            require(ticks <= 25 && state.Level == threshold && state.Xp == .25 && state.SkillPoints == 10
                    && JobChangeQuestManager.isUnlocked(p) && JobChangeQuestManager.isVisible(p),
                    "Automatic threshold=" + threshold + " ticks=" + ticks + " level=" + state.Level + " xp=" + state.Xp
                            + " points=" + state.SkillPoints + " quest=" + state.unlocked_quests);
            // Ordinary walking only. No target assignment, artificial damage,
            // inventory, destination, AI or player-stat changes after entry.
            require(net.solocraft.procedures.JobChangeQuestEntryProcedure.execute(level,p),
                    "Enter with the same original procedure as the quest UI");
            this.attempt = JobChangeQuestManager.activeAttemptId(p);
            this.entered = server.getTickCount();
            require(this.attempt != null && JobChangeQuestManager.isAttemptActive(server,this.attempt)
                    && JobChangeQuestManager.isDungeonActive(p), "Native attempt and active dungeon");
            report.put("attempt",attempt);
            return false;
        }
        require(connected(body) && server.getPlayerList().getPlayer(p.getUUID()) == p,
                "Original connected Hunter during the native dungeon attempt");
        int elapsed=server.getTickCount()-entered;
        if (p.isAlive()) {
            require(this.attempt.equals(JobChangeQuestManager.activeAttemptId(p))
                    && !JobChangeQuestManager.isSelectionPending(p) && !JobChangeQuestManager.isFinished(p),
                    "Surviving failed-attempt control cannot earn a Job");
            if (elapsed%5 == 1) {
                var nearby = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                        p.getBoundingBox().inflate(48), m -> m.isAlive() && !m.isNoAi()
                                && JobChangeQuestManager.matchesActiveAttempt(p, m));
                this.observed.addAll(nearby);
                require(this.observed.size() <= 128, "Bounded original attempt bodies");
            }
            approach(p,elapsed,report);
            if (elapsed%100 == 0){
                report.put("position",p.position().toString());
                report.put("last_living_tick",elapsed);
                report.put("last_hp",p.getHealth());
                report.put("nearby_attempt_bodies",observed.size());
                System.out.println("HG_JOB_EXPOSURE ticks=" + elapsed + " bodies="
                        + this.observed.size() + " hp=" + p.getHealth() + " world=" + p.level().dimension().location()+" steps="+steps+" pos="+p.position());
            }
            return false;
        }
        require(steps>0 && walked>0 && elapsed>0 && elapsed<1500,"Original physical approach before death");
        var lethal = p.getLastDamageSource();
        var attacker = lethal == null ? null : lethal.getEntity();
        var remaining = JobChangeQuestManager.retryDelayTicks(p);
        require(attacker != null && this.observed.contains(attacker) && p.isDeadOrDying()
                && remaining > 0 && remaining <= 200 && JobChangeQuestManager.activeAttemptId(p) == null
                && !JobChangeQuestManager.isAttemptActive(server, this.attempt),
                "Death must come from a previously seen original attempt mob and revoke the attempt. Source="
                        + lethal + " bodies=" + this.observed.size() + " retry=" + remaining);
        body.respawnRetainingMode();
        var replacement = body.p;
        var restored = replacement.getCapability(
                net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        require(replacement != p && replacement.isAlive() && replacement.getUUID().equals(p.getUUID())
                && replacement.serverLevel() == server.overworld() && replacement.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                && restored.Player && restored.Level == threshold && restored.Xp == .25 && restored.SkillPoints == 10
                && role.equals(HunterClassAccess.role(replacement)) && restored.JOB == 0 && restored.jobadvpoint == 0
                && VesselRegistry.of(replacement).isEmpty() && !JobChangeQuestManager.isFinished(replacement)
                && !JobChangeQuestManager.isSelectionPending(replacement) && JobChangeQuestManager.isUnlocked(replacement)
                && JobChangeQuestManager.activeAttemptId(replacement) == null
                && JobChangeQuestManager.retryDelayTicks(replacement) == remaining
                && !JobChangeQuestManager.startDungeonRun(replacement)
                && JobChangeQuestManager.activeAttemptId(replacement) == null,
                "Same native bank and retry after ordinary respawn. Level=" + restored.Level + " XP=" + restored.Xp
                        + " points=" + restored.SkillPoints + " retry=" + JobChangeQuestManager.retryDelayTicks(replacement));
        System.out.println("HG_JOB_DEATH owner=" + replacement.getUUID() + " attempt=" + this.attempt
                + " attacker=" + attacker.getUUID() + " bodies=" + this.observed.size()
                + " elapsed=" + elapsed + " retry=" + remaining);
        report.put("attacker",attacker.getUUID());
        report.put("elapsed",elapsed);
        report.put("retry",remaining);
        report.put("bodies",observed.size());
        return true;
    }
}
