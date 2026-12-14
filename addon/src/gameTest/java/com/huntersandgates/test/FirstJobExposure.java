package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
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
    private UUID previous;
    private long retryAt,joinedAt;
    private int lockedTicks;
    private int steps;
    private double walked;
    private net.minecraft.world.phys.Vec3 entrance;

    private BlockPos entryBars;
    private int sequence,startedMining=-1;
    private boolean released;
    private int opened;

    // The original corridor has a grille. Use only ordinary empty-hand
    // inputs on two visible bars in a single column. The game owns break
    // speed, permissions, drops, block updates and any damage to the player.
    private boolean openPassage(ServerPlayer p,int elapsed,java.util.Map<String,Object> report){
        var level=p.serverLevel();
        if(entryBars==null){
            var feet=p.blockPosition();
            // The entry offset can face the pillar at the edge of a
            // grille. Inspect a small forward fan and align with a visible
            // interior column before starting either mining input.
            int best=Integer.MAX_VALUE;
            for(int dz=1;dz<=4;dz++)for(int dx=-4;dx<=4;dx++){
                var candidate=feet.offset(dx,0,dz);
                if(!level.hasChunkAt(candidate)||!level.hasChunkAt(candidate.west())
                        ||!level.hasChunkAt(candidate.east()))continue;
                if(!level.getBlockState(candidate).is(Blocks.IRON_BARS)
                        ||!level.getBlockState(candidate.above()).is(Blocks.IRON_BARS))continue;
                var ray=level.clip(new ClipContext(p.getEyePosition(),candidate.above().getCenter(),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                if(ray.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK
                        ||!ray.getBlockPos().equals(candidate.above()))continue;
                int cost=Math.abs(dx)+dz;
                if(!level.getBlockState(candidate.west()).is(Blocks.IRON_BARS)
                        ||!level.getBlockState(candidate.east()).is(Blocks.IRON_BARS))cost+=12;
                if(cost<best){best=cost;entryBars=candidate;}
            }
            if(entryBars!=null){
                report.put("grille",entryBars.toShortString());
                report.put("grille_seen_from",p.position().toString());
                report.put("straight_ahead",level.getBlockState(new BlockPos(
                        feet.getX(),feet.getY(),entryBars.getZ())).toString());
            }
        }
        if(entryBars==null||opened==2)return false;
        if(startedMining<0&&(Math.abs(entryBars.getX()+.5-p.getX())>.10
                ||entryBars.getZ()+.5-p.getZ()>2.3))return false;
        var cell=opened==0?entryBars.above():entryBars;
        if(!level.hasChunkAt(cell))return true;
        if(!level.getBlockState(cell).is(Blocks.IRON_BARS)){
            require(startedMining>=0&&released&&level.getBlockState(cell).isAir(),
                    "Only the native break following a complete held input can open this cell");
            report.put("opened_"+opened,elapsed);
            opened++;
            startedMining=-1;
            released=false;
            return true;
        }
        var eye=p.getEyePosition();
        var delta=cell.getCenter().subtract(eye);
        var hit=level.clip(new ClipContext(eye,cell.getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        require(delta.lengthSqr()<=16&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK
                &&hit.getBlockPos().equals(cell)&&p.getMainHandItem().isEmpty()
                &&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Visible empty-hand Survival reach");
        if(startedMining<0){
            float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
            float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                    p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
            p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,cell,hit.getDirection(),++sequence));
            startedMining=elapsed;
            report.put("start_"+opened,elapsed);
        }
        require(elapsed-startedMining<700,"A held bare-hand interaction must finish or refuse");
        if(!released&&(elapsed-startedMining+1)*level.getBlockState(cell).getDestroyProgress(p,level,cell)>=1){
            p.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,cell,hit.getDirection(),++sequence));
            released=true;
            report.put("stop_"+opened,elapsed);
        }
        return true;
    }

    // Walk under normal packet validation. Never issue an attack or
    // target an unseen enemy. Recheck floor and body clearance each step.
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
        if(openPassage(p,elapsed,report))return;
        var nearest=observed.stream().filter(m->m.tickCount>0 && m.level()==level && m.isAlive() && !m.isRemoved()
                && level.getEntity(m.getUUID())==m && !(m instanceof net.solocraft.entity.Portal12Entity)
                && !(m instanceof net.solocraft.entity.PortalJobChangeEntity)
                && !(m instanceof net.solocraft.entity.SpawnerPortalEntity)
                && !(m instanceof net.solocraft.entity.IgrisDeadBodyEntity)
                && JobChangeQuestManager.matchesActiveAttempt(p,m)
                && p.distanceToSqr(m)<24*24 && p.hasLineOfSight(m))
                .min(java.util.Comparator.comparingDouble(m->p.distanceToSqr(m))).orElse(null);
        if(nearest!=null&&p.distanceToSqr(nearest)<2.25&&opened==2)return;
        var from=p.position();
        var goal=nearest!=null?nearest.position():entrance.add(0,0,12);
        if(entryBars!=null&&from.z<entryBars.getZ()+1.4){
            double x=entryBars.getX()+.5;
            double z=opened<2?entryBars.getZ()-1.5:entryBars.getZ()+1.5;
            if(opened<2&&Math.abs(x-from.x)>.10)z=from.z;
            goal=new net.minecraft.world.phys.Vec3(x,from.y,z);
        }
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

    private net.minecraft.server.level.ServerLevel deathWorld;
    private net.minecraft.world.level.ChunkPos deathChunk;

    // A visible holder lookup reads the existing map. No chunk tickets,
    // synchronous generation, save requests or scheduling changes.
    java.util.Map<String,Object> observeShutdown(ServerPlayer player,int elapsed){
        var row=new java.util.LinkedHashMap<String,Object>();
        row.put("offline_ticks",elapsed);
        for(String key:java.util.List.of("death","respawn")){
            var level=key.equals("death")?deathWorld:player.serverLevel();
            var center=key.equals("death")?deathChunk:player.chunkPosition();
            var source=level.getChunkSource();
            int visible=0,generating=0,waiting=0;
            for(int x=center.x-12;x<=center.x+12;x++)for(int z=center.z-12;z<=center.z+12;z++){
                var holder=source.chunkMap.getVisibleChunkIfPresent(net.minecraft.world.level.ChunkPos.asLong(x,z));
                if(holder==null)continue;
                visible++;
                if(holder.getGenerationRefCount()>0)generating++;
                if(!holder.isReadyForSaving())waiting++;
            }
            row.put(key,java.util.Map.of("world",level.dimension().location().toString(),"center",center.toString(),
                    "visible",visible,"generating",generating,"waiting",waiting,"pending_tasks",source.getPendingTasksCount()));
        }
        return row;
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

    // Reload only. Deliberately never invoke the controlled starting constructor.
    FirstJobExposure(NativeSansRangedJourneyServer.Player body,com.google.gson.JsonObject prior,java.util.Map<String,Object> report){
        var p=body.p;
        start=p.tickCount;role=HunterClassAccess.role(p);state=variables(p);
        previous=UUID.fromString(prior.get("attempt").getAsString());
        joinedAt=p.server.overworld().getGameTime();
        retryAt=prior.get("retry_deadline").getAsLong();
        int remaining=JobChangeQuestManager.retryDelayTicks(p);
        report.put("first_attempt",previous);report.put("joined_at",joinedAt);report.put("remaining_at_login",remaining);
        require(connected(body)&&role.isPresent()&&state.Player&&state.Level==threshold&&state.Xp==.25&&state.SkillPoints==10
                &&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.isAlive()&&p.serverLevel()==p.server.overworld()
                &&p.getPersistentData().getCompound("PlayerPersisted").getLong("slr_job_change_retry_after")==retryAt
                &&retryAt==prior.get("death_time").getAsLong()+200&&remaining==retryAt-joinedAt&&remaining>1&&remaining<=200
                &&JobChangeQuestManager.isUnlocked(p)&&JobChangeQuestManager.activeAttemptId(p)==null
                &&!JobChangeQuestManager.isAttemptActive(p.server,previous),"Original retry deadline on disk and at login");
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
            if(previous!=null){
                long now=level.getGameTime();
                int remaining=JobChangeQuestManager.retryDelayTicks(p);
                require(now==joinedAt+lockedTicks+1&&remaining==retryAt-now&&state.Level==threshold
                        &&state.Xp==.25&&state.SkillPoints==10&&JobChangeQuestManager.isUnlocked(p)
                        &&JobChangeQuestManager.activeAttemptId(p)==null&&!JobChangeQuestManager.isAttemptActive(server,previous),
                        "Original retry must advance exactly once per real world tick");
                if(remaining>0){
                    if(remaining==1){
                        require(!net.solocraft.procedures.JobChangeQuestEntryProcedure.execute(level,p)
                                &&JobChangeQuestManager.activeAttemptId(p)==null&&JobChangeQuestManager.retryDelayTicks(p)==1,
                                "Ordinary quest entry remains blocked on the last locked tick");
                        report.put("denied_at",now);
                    }
                    report.put("locked_ticks",++lockedTicks);return false;
                }
                require(report.containsKey("denied_at")&&now==retryAt,"No early, missing or delayed unlock");
                report.put("unlocked_at",now);
            }else if(ticks<5)return false;
            require((previous!=null||ticks <= 25) && state.Level == threshold && state.Xp == .25 && state.SkillPoints == 10
                    && JobChangeQuestManager.isUnlocked(p) && JobChangeQuestManager.isVisible(p),
                    "Automatic threshold=" + threshold + " ticks=" + ticks + " level=" + state.Level + " xp=" + state.Xp
                            + " points=" + state.SkillPoints + " quest=" + state.unlocked_quests);
            // Walk and mine entrance bars. No target assignment, artificial damage,
            // inventory, destination, AI or player-stat changes after entry.
            require(net.solocraft.procedures.JobChangeQuestEntryProcedure.execute(level,p),
                    "Enter with the same original procedure as the quest UI");
            this.attempt = JobChangeQuestManager.activeAttemptId(p);
            this.entered = server.getTickCount();
            require(this.attempt != null && JobChangeQuestManager.isAttemptActive(server,this.attempt)
                    && JobChangeQuestManager.isDungeonActive(p), "Native attempt and active dungeon");
            require(!attempt.equals(previous),"A failed attempt ID cannot be reused");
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
                var center=p.blockPosition();
                var nearbyCells=new java.util.ArrayList<String>();
                for(int dx=-4;dx<=4;dx++){
                    var sample=center.offset(dx,0,1);
                    if(p.serverLevel().hasChunkAt(sample))
                        nearbyCells.add(sample.toShortString()+" "+p.serverLevel().getBlockState(sample).getBlock());
                }
                report.put("front_row",nearbyCells);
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
        deathWorld=p.serverLevel();
        deathChunk=p.chunkPosition();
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
        report.put("death_time",level.getGameTime());
        report.put("retry_deadline",replacement.getPersistentData().getCompound("PlayerPersisted").getLong("slr_job_change_retry_after"));
        report.put("retry",remaining);
        report.put("bodies",observed.size());
        return true;
    }
}
