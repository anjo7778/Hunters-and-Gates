package com.huntersandgates.monster;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/** Loaded-area physical ecology. Automatic admission requires a real, persisted native breach origin. */
public final class MonsterGuardRuntime {
    private static final int DURATION_TICKS = 6000, MAX_CORES = 16;
    private record Active(MonsterGuardEntity entity, UUID observer, UUID faction, long started, boolean automatic) {}
    private record Core(MonsterSettlementEntity entity, UUID observer, boolean automatic) {}
    private static final Map<MinecraftServer, Map<UUID, Active>> ACTIVE = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<MonsterSocietyState.Region, Core>> CORES = new WeakHashMap<>();
    private static final int[][] OFFSETS = {{6,0},{-6,0},{0,6},{0,-6},{8,0},{0,8},{-8,0},{0,-8}};
    private MonsterGuardRuntime() {}
    /** Durable identity is authenticated by the current physical lease, not an entity tag alone. */
    public static Optional<UUID> activeIdentity(MonsterGuardEntity guard) {
        if(!(guard.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!guard.isAlive()||guard.isRemoved()||!guard.isAddedToLevel()||guard.lease()==null)return Optional.empty();
        var records=ACTIVE.get(level.getServer());var active=records==null?null:records.get(guard.lease().id());
        var saved=MonsterSocietyServer.existingData(level.getServer());
        if(active==null||active.entity()!=guard||level.getEntity(guard.getUUID())!=guard
                ||saved==null||!saved.healthy(level.getServer().overworld().getSeed())
                ||saved.state().presence(guard.lease().home()).filter(guard.lease()::equals).isEmpty())return Optional.empty();
        return saved.state().presenceVitals(guard.lease().home()).map(MonsterPresences.Vitals::individualId)
                .filter(guard.individualId()::equals);
    }
    private static boolean authorized(ServerPlayer player, MonsterSocietySavedData saved) {
        MinecraftServer server=player.getServer();
        return server!=null && server.isSameThread() && com.huntersandgates.country.CountryServer.canEdit(player)
                && player.level().dimension().equals(Level.OVERWORLD) && saved!=null && saved.healthy(server.overworld().getSeed());
    }
    public static String project(ServerPlayer player, MonsterSocietySavedData saved) {
        if (!authorized(player,saved)) return "Projection requires the integrated world owner and healthy ecology in the overworld.";
        if (player.level().getDifficulty()==Difficulty.PEACEFUL) return "Physical guard projection is disabled on Peaceful.";
        var pos=player.blockPosition(); var home=MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ());
        var guard=admitGuard(player,saved,home,pos,false);
        return guard==null ? "No supplied ordinary guard, free projection slot or safe loaded location in this colony region."
                : "Projected an existing "+guard.species()+" "+guard.role()+" guard. Its wounds persist when released.";
    }
    public static String projectCore(ServerPlayer player, MonsterSocietySavedData saved) {
        if (!authorized(player,saved)) return "Core projection requires the integrated world owner and healthy overworld ecology.";
        if(player.level().getDifficulty()==Difficulty.PEACEFUL)return "Physical core projection is disabled on Peaceful.";
        var pos=player.blockPosition(); var home=MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ());
        var core=admitCore(player,saved,home,pos,false);
        return core==null ? "No established living core, free core slot or safe loaded nest location."
                : "Projected the colony's existing living core. Killing it kills its leader; surviving inhabitants disperse.";
    }
    private static MonsterGuardEntity admitGuard(ServerPlayer observer, MonsterSocietySavedData saved,
            MonsterSocietyState.Region home, BlockPos origin, boolean automatic) {
        var level=observer.serverLevel(); var server=level.getServer(); var state=saved.state();
        if (automatic && !state.disasters().hasBreach(home) || state.colony(home).filter(c->!c.extinct()).isEmpty()) return null;
        var lease=state.reservePresence(home).orElse(null); if (lease==null) return null;
        saved.setDirty(); MonsterGuardEntity guard=null; boolean committed=false;
        try {
            guard=MonsterGuardEntity.create(level,lease,state.presenceHealth(home));
            guard.individualId(state.presenceVitals(home).orElseThrow().individualId());
            if(automatic){var profile=state.disasters().combatProfile(home).orElse(null);if(profile!=null)guard.nativeProfile(profile,state.presenceHealth(home));}
            if (lease.role()==MonsterPresences.Role.EXCEPTIONAL) guard.setCustomName(net.minecraft.network.chat.Component.literal(
                    state.elite(home).orElseThrow().trait().name().toLowerCase(Locale.ROOT).replace('_',' ')));
            for (int[] offset:OFFSETS) for (int dy:new int[]{0,1,-1}) {
                BlockPos pos=origin.offset(offset[0],dy,offset[1]);
                if (automatic) { pos=MonsterTerrain.surface(level,pos.getX(),pos.getZ()); if (pos==null) continue; }
                if (!MonsterTerrain.place(level,guard,pos,home)) continue;
                guard.setHome(origin);
                refreshExceptionalTactics(state,guard);
                if (!level.addFreshEntity(guard)) return null;
                UUID faction=state.controller(home);
                ACTIVE.computeIfAbsent(server,ignored->new LinkedHashMap<>()).put(lease.id(),new Active(guard,observer.getUUID(),faction,level.getGameTime(),automatic));
                if (automatic) attachThreat(state,home,guard);
                if (MonsterTerrain.survey(level,state,home,pos)) saved.setDirty();
                committed=true; return guard;
            }
            return null;
        } finally {
            if (!committed) {
                if (guard!=null) guard.discard();
                state.cancelPresence(home,lease.id()); saved.setDirty();
            }
        }
    }
    private static MonsterSettlementEntity admitCore(ServerPlayer observer, MonsterSocietySavedData saved,
            MonsterSocietyState.Region home, BlockPos origin, boolean automatic) {
        var level=observer.serverLevel(); var server=level.getServer(); var state=saved.state();
        var cores=CORES.computeIfAbsent(server,ignored->new LinkedHashMap<>());
        if (cores.containsKey(home) || cores.size()>=MAX_CORES || automatic && !state.disasters().hasBreach(home)) return null;
        var c=state.colony(home).orElse(null); var settlement=state.settlement(home).orElse(null);
        if (c==null || c.extinct() || settlement==null || settlement.destroyed()) return null;
        var core=MonsterSettlementEntity.create(level,c,settlement); boolean committed=false;
        if(automatic)state.disasters().combatProfile(home).ifPresent(core::nativeProfile);
        core.savedIntegrity(state.settlementIntegrity(home),settlement.maxIntegrity());
        try {
            int[][] offsets=automatic ? new int[][]{{0,0},{4,0},{0,4},{-4,0},{0,-4},{8,0},{0,8}}
                    : new int[][]{{8,0},{0,8},{-8,0},{0,-8}};
            for (int[] offset:offsets) {
                BlockPos pos=automatic ? MonsterTerrain.surface(level,origin.getX()+offset[0],origin.getZ()+offset[1])
                        : origin.offset(offset[0],0,offset[1]);
                if (pos==null || !MonsterTerrain.place(level,core,pos,home)) continue;
                boolean support=true;
                for (int dx:new int[]{-1,1}) for (int dz:new int[]{-1,1}) {
                    BlockPos floor=pos.offset(dx,-1,dz);
                    if (!level.getBlockState(floor).isFaceSturdy(level,floor,net.minecraft.core.Direction.UP)) support=false;
                }
                if (!support || !level.addFreshEntity(core)) continue;
                cores.put(home,new Core(core,observer.getUUID(),automatic));
                if (automatic) attachThreat(state,home,core);
                if (MonsterTerrain.survey(level,state,home,pos)) saved.setDirty();
                committed=true; return core;
            }
            return null;
        } finally { if (!committed) core.discard(); }
    }
    private static void attachThreat(MonsterSocietyState state, MonsterSocietyState.Region home, Mob entity) {
        if (!net.neoforged.fml.ModList.get().isLoaded("hunter_society")) return;
        state.disasters().incidentFor(home).ifPresent(incident->
            NativeMonsterGateBridge.attachColonyThreat(entity,incident.id(),incident.rank(),incident.name(),
                    new BlockPos(incident.anchor().x(),incident.anchor().y(),incident.anchor().z())));
    }
    /** Actual current lease and stable exceptional identity only. A body never
     * gains an elite posture from a copied name, forged role or a stale lease. */
    public static boolean refreshExceptionalTactics(MonsterSocietyState state,MonsterGuardEntity guard){
        if(state==null||guard==null||guard.lease()==null||guard.role()!=MonsterPresences.Role.EXCEPTIONAL
                ||!guard.isAlive()||guard.isRemoved()||!(guard.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread())return false;
        var lease=guard.lease();
        if(state.presence(lease.home()).filter(lease::equals).isEmpty())return false;
        var elite=state.elite(lease.home()).filter(e->e.alive()&&e.id().equals(guard.individualId())).orElse(null);
        var colony=state.colony(lease.home()).orElse(null);
        if(elite==null||colony==null||colony.extinct())return false;
        var campaign=state.campaign(lease.home()).map(MonsterCampaigns.Plan::objective).orElse(MonsterCampaigns.Objective.SUSTAIN);
        var next=EliteTactics.choose(elite.trait(),campaign,guard.getHealth()/guard.getMaxHealth(),
            colony.stock(),colony.population());
        var personal=state.objectives().current(elite.id()).filter(p->!p.terminal()).orElse(null);
        guard.personalRecovery(personal!=null&&personal.goal()==EliteObjectives.Goal.RECOVER);
        if(personal!=null)next=personal.goal()==EliteObjectives.Goal.RECOVER?EliteTactics.Posture.RECOVER:
            personal.status()==EliteObjectives.Status.ACTIVE?EliteTactics.Posture.PURSUE:EliteTactics.Posture.WATCH;
        guard.elitePosture(next);
        return true;
    }

    /** The personal planner may control only the exact live body admitted by this owner. */
    static MonsterSocietySavedData exceptionalOwner(MonsterGuardEntity guard){
        if(guard==null||guard.lease()==null||guard.role()!=MonsterPresences.Role.EXCEPTIONAL
                ||!guard.isAlive()||guard.isRemoved()||!(guard.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||level!=level.getServer().overworld()
                ||level.getEntity(guard.getUUID())!=guard)return null;
        var active=ACTIVE.get(level.getServer());var record=active==null?null:active.get(guard.lease().id());
        var saved=MonsterSocietyServer.existingData(level.getServer());
        if(record==null||record.entity()!=guard||saved==null)return null;
        var state=saved.state();var lease=guard.lease();
        if(state.presence(lease.home()).filter(lease::equals).isEmpty()
                ||!state.controller(lease.home()).equals(record.faction())
                ||state.colony(lease.home()).filter(c->!c.extinct()).isEmpty()
                ||state.elite(lease.home()).filter(e->e.alive()&&e.id().equals(guard.individualId())).isEmpty())return null;
        return saved;
    }
    static boolean threatensHome(MonsterGuardEntity guard,LivingEntity target){
        if(!(target instanceof Mob mob))return false;
        if(mob.getTarget()==guard)return true;
        var cores=CORES.get(guard.level().getServer());var core=cores==null?null:cores.get(guard.lease().home());
        return core!=null&&core.entity().isAlive()&&!core.entity().isRemoved()&&mob.getTarget()==core.entity();
    }

    /** Called with the actual native entity. A canceled death is not a confirmed casualty. */
    public static boolean finish(MonsterSocietyState state, MonsterGuardEntity guard) {
        var lease=guard.lease(); if (lease==null) return false;
        boolean dead=guard.confirmedDead();
        if(!dead)com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.debrief(state,guard);
        if (!dead) state.updatePresenceHealth(lease.home(),lease.id(),Math.max(Float.MIN_VALUE,guard.getHealth()/guard.getMaxHealth()));
        if(dead){
            var killer=guard.getLastHurtByMob();
            var enemy=killer instanceof MonsterGuardEntity other && hostile(other,guard) ? other.lease().home() : null;
            return state.settleDefeatedPresence(lease.home(),lease.id(),enemy);
        }
        return state.settlePresence(lease.home(),lease.id(),true);
    }
    /** Persists only real accepted native damage. A surviving release never destroys its core. */
    public static boolean synchronizeCore(MonsterSocietyState state, MonsterSettlementEntity core) {
        if (core.home()==null || core.coreId()==null) return false;
        var current=state.settlement(core.home()).orElse(null); var colony=state.colony(core.home()).orElse(null);
        if (current==null || colony==null || current.destroyed() || !current.id().equals(core.coreId())) return false;
        // A canceled native death may temporarily leave zero health. Wait for its owner to restore health or finish removal.
        if(core.isDeadOrDying()&&!core.confirmedDead())return false;
        double savedIntegrity=state.settlementIntegrity(core.home());
        double sampled=(double)core.getHealth()/core.getMaxHealth()*current.maxIntegrity();
        double adjusted=sampled+savedIntegrity-core.committedIntegrity();
        double lost=core.confirmedDead() ? savedIntegrity : Math.max(0,savedIntegrity-adjusted);
        // Ignore only float reconstruction noise in native health, not a gameplay-sized damage quantum.
        double epsilon=Math.ulp(core.getHealth())*2.0/core.getMaxHealth()*current.maxIntegrity();
        boolean changed=(core.confirmedDead()||lost>epsilon)&&state.damageSettlementFraction(core.home(),core.coreId(),lost,colony.lastDay());
        double integrity=state.settlementIntegrity(core.home());
        core.committedIntegrity(integrity);
        // Include paid abstract repairs and damage without interpreting a repair as a new native hit.
        if (!core.confirmedDead()) core.setHealth((float)(Math.max(Float.MIN_VALUE,integrity)/current.maxIntegrity()*core.getMaxHealth()));
        return changed;
    }
    /** A live combatant is retained while an actual loaded enemy is still fighting it. */
    private static boolean locallyEngaged(LivingEntity entity) {
        if(!(entity.level() instanceof ServerLevel level)||!entity.isAlive()||entity.isRemoved())return false;
        if(entity instanceof Mob mob&&nearLiving(entity,mob.getTarget(),32))return true;
        if(entity.tickCount-entity.getLastHurtByMobTimestamp()<=100&&nearLiving(entity,entity.getLastHurtByMob(),32))return true;
        for(var enemy:level.getEntitiesOfClass(Mob.class,entity.getBoundingBox().inflate(24),mob->mob.isAlive()&&mob.getTarget()==entity))
            if(nearLiving(entity,enemy,24))return true;
        return false;
    }
    private static boolean nearLiving(LivingEntity entity,LivingEntity other,int range){
        return other!=null&&other!=entity&&other.isAlive()&&!other.isRemoved()&&other.level()==entity.level()
                &&entity.distanceToSqr(other)<=range*range&&MonsterTerrain.loadedArea(entity.level(),other.blockPosition(),1);
    }
    private static ServerPlayer observer(MinecraftServer server, LivingEntity entity, UUID requested, boolean automatic, double radius) {
        var chosen=server.getPlayerList().getPlayer(requested);
        if (chosen!=null && chosen.isAlive() && !chosen.isSpectator() && chosen.level()==entity.level() && chosen.distanceToSqr(entity)<=radius*radius) return chosen;
        if (automatic) for (var player:server.getPlayerList().getPlayers())
            if (player.isAlive() && !player.isSpectator() && player.level()==entity.level() && player.distanceToSqr(entity)<=radius*radius) return player;
        return null;
    }
    public static void tick(MinecraftServer server, MonsterSocietySavedData saved) {
        if (!server.isSameThread()) throw new IllegalStateException("Physical ecology requires server thread");
        boolean healthy=saved!=null && saved.healthy(server.overworld().getSeed());
        var active=ACTIVE.get(server);
        if (active!=null) {
            for (var it=active.entrySet().iterator();it.hasNext();) {
                var record=it.next().getValue(); var guard=record.entity(); var lease=guard.lease();
                var viewer=observer(server,guard,record.observer(),record.automatic(),64);
                boolean admitted=healthy && saved.state().presence(lease.home()).filter(lease::equals).isPresent();
                boolean outside=guard.level()!=server.overworld() || !MonsterSocietyState.Region.atBlock(guard.getBlockX(),guard.getBlockZ()).equals(lease.home())
                        || admitted&&!saved.state().controller(lease.home()).equals(record.faction());
                if (admitted && !guard.isRemoved() && !guard.confirmedDead() && guard.getHealth()>0) {
                    if (saved.state().updatePresenceHealth(lease.home(),lease.id(),guard.getHealth()/guard.getMaxHealth())) saved.setDirty();
                    if(!outside&&guard.role()==MonsterPresences.Role.EXCEPTIONAL&&guard.tickCount%20==0){
                        EliteObjectiveRuntime.observe(guard);
                        refreshExceptionalTactics(saved.state(),guard);
                    }
                    if (!outside && viewer!=null && viewer.distanceToSqr(guard)<=32*32
                            && com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(viewer,guard)) {
                        if (saved.state().observePresence(lease.home(),lease.id(),guard.getBlockX(),guard.getBlockZ())) saved.setDirty();
                        if (saved.state().disasters().observeTerritory(lease.home(),server.overworld().getGameTime()/24_000L)) saved.setDirty();
                    }
                }
                boolean pendingDeath=guard.isDeadOrDying()&&!guard.confirmedDead();
                boolean retiring=!pendingDeath&&(viewer==null||server.overworld().getGameTime()-record.started()>=DURATION_TICKS)&&!locallyEngaged(guard);
                if (!admitted || guard.isRemoved() || guard.confirmedDead() || outside || retiring
                        || server.overworld().getDifficulty()==Difficulty.PEACEFUL
                        ) {
                    if (admitted && finish(saved.state(),guard)) saved.setDirty();
                    guard.discard(); it.remove();
                }
            }
            if (active.isEmpty()) ACTIVE.remove(server);
        }
        var cores=CORES.get(server);
        if (cores!=null) {
            for (var it=cores.entrySet().iterator();it.hasNext();) {
                var record=it.next().getValue(); var core=record.entity();
                boolean admitted=healthy && saved.state().colony(core.home()).filter(c->!c.extinct()).isPresent()
                        && saved.state().settlement(core.home()).filter(s->!s.destroyed() && s.id().equals(core.coreId())).isPresent();
                if (admitted && synchronizeCore(saved.state(),core)) saved.setDirty();
                var witness=observer(server,core,record.observer(),record.automatic(),32);
                if (admitted && !core.isRemoved() && !core.confirmedDead() && witness!=null
                        && com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(witness,core)
                        && saved.state().disasters().observeTerritory(core.home(),server.overworld().getGameTime()/24_000L)) saved.setDirty();
                if (!admitted || core.isRemoved() || core.confirmedDead() || server.overworld().getDifficulty()==Difficulty.PEACEFUL
                        || !core.isDeadOrDying()&&observer(server,core,record.observer(),record.automatic(),96)==null&&!locallyEngaged(core)) { core.discard(); it.remove(); }
            }
            if (cores.isEmpty()) CORES.remove(server);
        }
        if (healthy && server.overworld().getGameTime()%40==0) automatic(server,saved);
    }
    private static void automatic(MinecraftServer server, MonsterSocietySavedData saved) {
        if (server.overworld().getDifficulty()==Difficulty.PEACEFUL) return;
        var state=saved.state(); var level=server.overworld(); int admitted=0;
        // At most 1,024 saved colonies and sixteen observers; two materializations per sweep.
        var viewers=server.getPlayerList().getPlayers().stream().filter(p->p.level()==level && p.isAlive() && !p.isSpectator()).limit(16).toList();
        if (viewers.isEmpty()) return;
        for (var colony:state.colonies()) {
            if (admitted>=2) break;
            var home=colony.region(); if (colony.extinct() || !state.disasters().hasBreach(home)) continue;
            var supplied=state.disasters().anchor(home).orElse(null);
            int x=home.x()*MonsterSocietyState.REGION_SIZE+128, z=home.z()*MonsterSocietyState.REGION_SIZE+128;
            if (supplied!=null && MonsterSocietyState.Region.atBlock(supplied.x(),supplied.z()).equals(home)) { x=supplied.x(); z=supplied.z(); }
            BlockPos origin=MonsterTerrain.surface(level,x,z); if (origin==null) continue;
            ServerPlayer viewer=null;
            for (var candidate:viewers) if (candidate.blockPosition().distSqr(origin)<=80*80) { viewer=candidate; break; }
            if (viewer==null) continue;
            var cores=CORES.getOrDefault(server,Map.of());
            if (!cores.containsKey(home) && state.settlement(home).filter(s->!s.destroyed()).isPresent()
                    && admitCore(viewer,saved,home,origin,true)!=null) admitted++;
            if (admitted<2 && state.presence(home).isEmpty() && admitGuard(viewer,saved,home,origin,true)!=null) admitted++;
        }
    }
    /** Nearby members of the same faction can share a visible threat; no remote faction telepathy. */
    static boolean hostile(MonsterGuardEntity first,MonsterGuardEntity second) {
        if(first==second||first.lease()==null||second.lease()==null||first.level()!=second.level()
                ||!(first.level() instanceof ServerLevel level))return false;
        var active=ACTIVE.get(level.getServer());if(active==null)return false;
        var a=active.get(first.lease().id());var b=active.get(second.lease().id());
        if(a==null||b==null||a.entity()!=first||b.entity()!=second||a.faction().equals(b.faction()))return false;
        var saved=MonsterSocietyServer.existingData(level.getServer());
        return saved!=null&&saved.state().factionsHostile(first.lease().home(),second.lease().home());
    }
    /** Nearby members of the same faction can share a visible threat; no remote faction telepathy. */
    static void rally(MonsterGuardEntity source, LivingEntity target) {
        if (!(source.level() instanceof ServerLevel level) || source.lease()==null) return;
        var active=ACTIVE.get(level.getServer()); if (active==null) return;
        var from=active.get(source.lease().id()); if (from==null || from.entity()!=source) return;
        for (var record:active.values()) {
            var ally=record.entity();
            if (ally==source || !record.faction().equals(from.faction()) || !ally.isAlive() || ally.retreating()
                    || ally.level()!=level || ally.distanceToSqr(source)>24*24 || !ally.isWithinRestriction(target.blockPosition())
                    || !com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(ally,target)) continue;
            ally.setTarget(target);
        }
    }
    public static void stopped(MinecraftServer server) { ACTIVE.remove(server); CORES.remove(server); }
}
