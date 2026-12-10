package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.AuthorityLedger.Stage;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.Portal12Entity;
import static com.huntersandgates.monarch.MonarchSoloTrialState.*;

/** Actual single-owner chambers using the native instance, encounter, spawn and damage owners. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonarchSoloTrials {
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("huntersgates:monarch_trials"));
    public static final ResourceLocation DUNGEON=ResourceLocation.parse("huntersgates:monarch_solo_trial");
    private static final TicketType<UUID> TICKET=TicketType.create("huntersgates_monarch_solo",UUID::compareTo);
    private static final Map<MinecraftServer,Map<UUID,Run>> RUNS=new IdentityHashMap<>();
    private static final Map<LivingEntity,Terminal> DEATHS=new IdentityHashMap<>();
    private static final Map<MinecraftServer,Set<UUID>> RECOVERING=new IdentityHashMap<>();
    private static final class Run {
        final ServerLevel level;final Visit visit;final LivingEntity actor;
        final Set<ChunkPos> chunks=new HashSet<>();final Set<UUID> mobs=new HashSet<>();
        final Map<UUID,LivingEntity> vanguard=new HashMap<>();
        final Map<UUID,Long> ownedFire=new HashMap<>();
        UUID boss;boolean returning;
        Run(ServerLevel level,Visit visit,LivingEntity actor){this.level=level;this.visit=visit;this.actor=actor;}
    }
    /** Callback-local death/drop capability. No command or saved entity tag can construct one. */
    public static final class Terminal {
        private final Run run;private final LivingEntity boss;private final long tick;private boolean active;
        private Terminal(Run run,LivingEntity boss){this.run=run;this.boss=boss;tick=run.level.getGameTime();}
        public LivingEntity actor(){return run.actor;}
        public UUID instance(){return run.visit.instance();}
        public UUID bossId(){return boss.getUUID();}
        public boolean valid(){return active&&tick==run.level.getGameTime()&&run.boss.equals(boss.getUUID())
                &&boss.isDeadOrDying()&&!run.returning&&runs(run.level.getServer()).get(instance())==run&&authenticated(run,true);}
    }
    private MonarchSoloTrials(){}
    private static Map<UUID,Run> runs(MinecraftServer server){return RUNS.computeIfAbsent(server,s->new HashMap<>());}
    private static Run run(LivingEntity actor){
        if(actor==null||actor.getServer()==null)return null;
        return runs(actor.getServer()).values().stream().filter(r->r.actor==actor).findFirst().orElse(null);
    }
    public static UUID instance(LivingEntity actor){var run=run(actor);return run==null?null:run.visit.instance();}
    public static boolean active(LivingEntity actor){var run=run(actor);return run!=null&&!run.returning&&authenticated(run,false);}
    static boolean originalOpponentDamage(LivingEntity actor,net.minecraft.world.damagesource.DamageSource source){
        var run=run(actor);var enemy=source.getEntity();
        return run!=null&&!run.returning&&authenticated(run,false)&&enemy!=null&&enemy.level()==run.level&&run.mobs.contains(enemy.getUUID());
    }
    public static DungeonInstanceSavedData.Instance admitted(LivingEntity actor,UUID id,boolean terminal){
        var run=run(actor);
        return run!=null&&run.visit.instance().equals(id)&&!run.returning&&authenticated(run,terminal)
                ?DungeonInstanceSavedData.get(run.level).getInstance(id).orElse(null):null;
    }
    public static boolean retained(MinecraftServer server,UUID id,PowerHolder holder,String monarch,Stage stage){
        var data=MonarchSoloTrialSavedData.get(server);var visit=data.state().visits().get(id);
        return data.healthy()&&visit!=null&&visit.holder().equals(holder)&&visit.monarch().equals(monarch)&&visit.stage()==stage
                &&visit.victory()&&(visit.status()==Status.RETURNING||visit.status()==Status.CLOSED);
    }
    /** Native chunk/entity visibility settles on ordinary server ticks.
     * Warm only the available private room with expiring vanilla portal
     * tickets before transferring an NPC; never accept an unregistered body. */
    public static boolean prepareAvailableRoom(MinecraftServer server){
        if(server==null||!server.isSameThread())return false;
        var level=server.getLevel(DIMENSION);var data=MonarchSoloTrialSavedData.get(server);
        if(level==null||!data.healthy())return false;
        int slot=data.state().availableSlot();if(slot<0)return false;
        int origin=MonarchSoloTrialLayout.origin(slot);boolean ready=true;
        for(int x=origin>>4;x<=(origin+31)>>4;x++)for(int z=0;z<=1;z++){
            var chunk=new ChunkPos(x,z);var position=chunk.getMiddleBlockPosition(81);
            level.getChunkSource().addRegionTicket(TicketType.PORTAL,chunk,2,position);
            level.getChunkAt(position);
            ready&=level.isPositionEntityTicking(position)&&level.areEntitiesLoaded(chunk.toLong());
        }
        return ready;
    }
    public static String enter(LivingEntity actor,Stage stage){
        String denied=MonarchAuthorityTrials.entryBlocker(actor,stage);if(!denied.isEmpty())return denied;
        var server=actor.getServer();var level=server.getLevel(DIMENSION);var data=MonarchSoloTrialSavedData.get(server);
        if(level==null||level.getDifficulty()==Difficulty.PEACEFUL)return "The solo trial realm requires hostile difficulty and its registered dimension.";
        if(!data.healthy())return "Your private trial return journal is unavailable; its original is preserved.";
        if(level.getEntity(actor.getUUID())!=null)return "Your previous dimension transfer is settling. Try again in a moment.";
        var holder=AuthorityFragmentCustody.holder(actor);var state=data.state();int slot=state.availableSlot();
        if(state.active(holder).isPresent()||slot<0)return "A solo trial or return recovery is already reserved. Return or abandon it first.";
        if(!actor.level().dimension().equals(Level.OVERWORLD)||actor.isPassenger()||actor.isVehicle()
                ||actor instanceof ServerPlayer p&&(p.isCreative()||p.isSpectator())||!safe((ServerLevel)actor.level(),actor,actor.position()))
            return "Enter alone from supported Overworld ground, without passengers, in survival.";
        if(actor.getPersistentData().hasUUID("hs_party_owner"))return "Leave your ordinary raid party before beginning your personal trial.";
        if(actor.getPersistentData().getBoolean("hs_active_gate_entered")||!actor.getPersistentData().getString("slr_dungeon_instance").isBlank())
            return "Finish or leave your current dungeon journey before beginning your personal trial.";
        if(actor instanceof HunterEntity&&!prepareAvailableRoom(server))
            return "Your solo trial chamber is preparing. Try again in a moment.";
        var home=new ReturnPoint(actor.level().dimension().location().toString(),actor.getX(),actor.getY(),actor.getZ(),actor.getYRot(),actor.getXRot());
        var visit=new Visit(UUID.randomUUID(),holder,MonarchNativeAccess.identity(actor).orElseThrow(),stage,actor.getUUID(),slot,home,
                server.overworld().getGameTime(),Status.PREPARING,false);
        data.update(state,state.reserve(visit));server.overworld().getDataStorage().save();
        Run run=null;
        try{
            if(actor instanceof HunterEntity hunter)com.huntersandgates.society.NativeSocietyMonarchAccess.holdSolo(hunter,visit.instance(),true);
            server.overworld().getDataStorage().save();
            build(level,visit);
            var entry=point(MonarchSoloTrialLayout.entry(slot));
            var moved=move(actor,level,entry,0,0);
            if(moved==null||moved.level()!=level)throw new IllegalStateException("Original body did not enter");
            run=new Run(level,visit,moved);runs(server).put(visit.instance(),run);tickets(run,true);
            var result=DungeonInstanceSavedData.get(level).create(visit.instance(),DUNGEON,DIMENSION,level.getSeed(),stage==Stage.PARTIAL?75:100,level.getGameTime());
            if(!result.success())throw new IllegalStateException(result.message());
            var instance=result.value();instance.setReturnPortalSuppressed(true);instance.setReturnPortalDeferred(true);
            // NPC ownership is the canonical holder, never a surrogate player participant.
            instance.addParticipant(holder.id());instance.setPlayerStart(BlockPos.containing(entry));
            instance.addRoom("personal_trial",DUNGEON,Rotation.NONE,new DungeonInstanceSavedData.Bounds(
                    new BlockPos(MonarchSoloTrialLayout.origin(slot),80,0),new BlockPos(MonarchSoloTrialLayout.origin(slot)+31,92,31)));
            createEncounter(instance,"vanguard",false);createEncounter(instance,"sovereign",true);
            state=data.state();data.update(state,state.transition(visit.instance(),Status.PREPARING,Status.ACTIVE,false));
            String message=MonarchAuthorityTrials.beginAdmitted(moved,stage);
            if(!MonarchAuthorityTrials.observing(moved)){
                var current=data.state().visits().get(visit.instance());
                com.mojang.logging.LogUtils.getLogger().error("Personal admission rejected instance={} active={} registered={} holder={} expected={} inside={} completed={} alive={} removed={}",
                        visit.instance(),current.status(),level.getEntity(visit.body())==moved,AuthorityFragmentCustody.holder(moved),visit.holder(),
                        MonarchSoloTrialLayout.inside(visit.slot(),moved.getX(),moved.getY(),moved.getZ()),instance.completed(),moved.isAlive(),moved.isRemoved());
                throw new IllegalStateException(message);
            }
            spawn(run,"vanguard",false);server.overworld().getDataStorage().save();return message;
        }catch(RuntimeException rejected){
            com.mojang.logging.LogUtils.getLogger().error("Personal Monarch trial admission failed; return journal retained",rejected);
            if(run!=null)finish(run,false);else recover(server,visit,actor);
            return "The solo trial could not open. Your original return journal is retained for recovery; no power or resources were granted.";
        }
    }
    private static Vec3 point(MonarchSoloTrialLayout.Point point){return new Vec3(point.x()+.5,point.y(),point.z()+.5);}
    private static void createEncounter(DungeonInstanceSavedData.Instance instance,String key,boolean boss){
        var result=instance.createEncounter(key,DUNGEON,boss,true,instance.effectiveLevel(),instance.effectiveLevel());
        if(!result.success())throw new IllegalStateException(result.message());
        // Explicit owner activation only; no other participant can trigger the personal boss.
        result.value().setTriggerBounds(new DungeonInstanceSavedData.Bounds(new BlockPos(0,250,0),new BlockPos(1,251,1)));
    }
    private static void spawn(Run run,String key,boolean boss){
        var instance=DungeonInstanceSavedData.get(run.level).getInstance(run.visit.instance()).orElseThrow();
        var encounter=instance.encounter(key).orElseThrow();if(!encounter.activate())throw new IllegalStateException("Encounter already activated");
        var positions=boss?List.of(MonarchSoloTrialLayout.boss(run.visit.slot())):MonarchSoloTrialLayout.guards(run.visit.slot());
        int index=0;
        for(var position:positions){
            String marker=key+"_"+index++;encounter.addMarker(marker,boss?"boss":"elite",BlockPos.containing(point(position)));
            var spec=new DungeonMobLevelAdapter.SpawnSpec(instance.id().toString(),key,marker,
                    boss?DungeonMobLevelAdapter.MobRole.BOSS:DungeonMobLevelAdapter.MobRole.ELITE,instance.effectiveLevel(),instance.id().toString(),0);
            var result=DungeonMobLevelAdapter.spawnExact(run.level,boss?EntityType.RAVAGER:EntityType.VINDICATOR,BlockPos.containing(point(position)),180,spec);
            if(!result.succeeded())throw new IllegalStateException(result.message());
            var mob=result.mob();mob.setPersistenceRequired();encounter.trackMob(mob.getUUID());run.mobs.add(mob.getUUID());
            if(!boss)run.vanguard.put(mob.getUUID(),mob);
            com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_SOLO_ORIGINAL_SPAWN instance={} body={} encounter={} marker={} role={} level={} type={}",
                    instance.id(),mob.getUUID(),key,marker,spec.role(),result.appliedLevel(),net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()));
            if(boss)run.boss=mob.getUUID();mob.setTarget(run.actor);
        }
    }
    private static void build(ServerLevel level,Visit visit){
        if(!level.dimension().equals(DIMENSION))throw new IllegalArgumentException("Private dimension only");
        int origin=MonarchSoloTrialLayout.origin(visit.slot());
        for(int x=origin;x<origin+32;x++)for(int z=0;z<32;z++)for(int y=80;y<=92;y++){
            boolean shell=x==origin||x==origin+31||z==0||z==31||y==80||y==92;
            level.setBlock(new BlockPos(x,y,z),(shell?Blocks.BEDROCK:Blocks.AIR).defaultBlockState(),2);
        }
        for(int x:new int[]{origin+4,origin+27})for(int z:new int[]{4,27})level.setBlock(new BlockPos(x,91,z),Blocks.SEA_LANTERN.defaultBlockState(),2);
    }
    private static void tickets(Run run,boolean add){
        int origin=MonarchSoloTrialLayout.origin(run.visit.slot());
        for(int x=origin>>4;x<=(origin+31)>>4;x++)for(int z=0;z<=1;z++){
            var chunk=new ChunkPos(x,z);
            if(add){if(run.chunks.add(chunk))run.level.getChunkSource().addRegionTicket(TICKET,chunk,2,run.visit.instance());}
            else if(run.chunks.remove(chunk))run.level.getChunkSource().removeRegionTicket(TICKET,chunk,2,run.visit.instance());
        }
    }
    private static boolean authenticated(Run run,boolean terminal){
        var actor=run.actor;var data=MonarchSoloTrialSavedData.get(run.level.getServer());var visit=data.state().visits().get(run.visit.instance());
        var instance=DungeonInstanceSavedData.get(run.level).getInstance(run.visit.instance()).orElse(null);
        return data.healthy()&&visit!=null&&visit.status()==Status.ACTIVE&&actor.level()==run.level&&actor.isAlive()&&!actor.isRemoved()
                &&run.level.getEntity(visit.body())==actor&&visit.holder().equals(AuthorityFragmentCustody.holder(actor))
                &&MonarchSoloTrialLayout.inside(visit.slot(),actor.getX(),actor.getY(),actor.getZ())
                &&instance!=null&&DUNGEON.equals(instance.dungeonId())&&DIMENSION.equals(instance.dimension())
                &&(terminal||!instance.completed())&&instance.participants().equals(Set.of(visit.holder().id()));
    }
    public static boolean leave(LivingEntity actor){var run=run(actor);if(run==null)return false;finish(run,false);return true;}
    private static void finish(Run run,boolean victory){
        if(run.returning)return;run.returning=true;
        if(!victory)MonarchAuthorityTrials.abandonJournal(run.actor);
        var server=run.level.getServer();var data=MonarchSoloTrialSavedData.get(server);var state=data.state();var visit=state.visits().get(run.visit.instance());
        com.mojang.logging.LogUtils.getLogger().info("Monarch solo return instance={} victory={} body={} alive={} removed={} position={} dimension={} observing={}",
                run.visit.instance(),victory,run.actor.getUUID(),run.actor.isAlive(),run.actor.isRemoved(),run.actor.position(),run.actor.level().dimension().location(),MonarchAuthorityTrials.observing(run.actor));
        if(visit!=null&&(visit.status()==Status.ACTIVE||visit.status()==Status.PREPARING))
            data.update(state,state.transition(visit.instance(),visit.status(),Status.RETURNING,victory));
        server.overworld().getDataStorage().save();
        try{recover(server,data.state().visits().get(run.visit.instance()),run.actor);}
        finally{
            for(UUID id:run.mobs){var mob=run.level.getEntity(id);if(mob!=null&&!mob.isRemoved())mob.discard();}
            DEATHS.values().removeIf(t->t.run==run);
            DungeonInstanceSavedData.get(run.level).getInstance(run.visit.instance()).ifPresent(i->i.setCompleted(true));
            tickets(run,false);runs(server).remove(run.visit.instance());
        }
    }
    private static LivingEntity move(LivingEntity actor,ServerLevel level,Vec3 at,float yaw,float pitch){
        actor.stopRiding();
        if(actor instanceof ServerPlayer player){player.teleportTo(level,at.x,at.y,at.z,yaw,pitch);player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;return player;}
        return actor.changeDimension(new DimensionTransition(level,at,Vec3.ZERO,yaw,pitch,DimensionTransition.DO_NOTHING)) instanceof LivingEntity moved?moved:null;
    }
    private static boolean safe(ServerLevel level,LivingEntity actor,Vec3 at){
        var feet=BlockPos.containing(at);if(!Double.isFinite(at.lengthSqr())||!level.getWorldBorder().isWithinBounds(feet)
                ||feet.getY()<level.getMinBuildHeight()+1||feet.getY()>level.getMaxBuildHeight()-3)return false;
        level.getChunkAt(feet);var box=actor.getBoundingBox().move(at.subtract(actor.position()));
        return level.noCollision(actor,box)&&!level.containsAnyLiquid(box)&&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP);
    }
    private static void recover(MinecraftServer server,Visit visit,LivingEntity actor){
        if(visit==null||actor==null||!actor.getUUID().equals(visit.body()))return;
        if(visit.holder().npc()&&!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))return;
        var data=MonarchSoloTrialSavedData.get(server);var state=data.state();visit=state.visits().get(visit.instance());
        if(visit==null||visit.status()==Status.CLOSED)return;
        if(visit.status()!=Status.RETURNING){
            boolean committed=visit.status()==Status.ACTIVE&&MonarchAuthorityTrials.committedSoloAward(server,visit);
            if(!committed&&!MonarchAuthorityTrials.abandonInterrupted(server,visit.holder()))return;
            data.update(state,state.transition(visit.instance(),visit.status(),Status.RETURNING,committed));state=data.state();visit=state.visits().get(visit.instance());
        }
        if(!actor.isAlive()&&actor.isDeadOrDying()){
            if(actor instanceof HunterEntity hunter&&!com.huntersandgates.society.NativeSocietyMonarchAccess.releaseSolo(hunter,visit.holder(),visit.instance()))return;
            state=data.state();data.update(state,state.transition(visit.instance(),Status.RETURNING,Status.CLOSED,visit.victory()));
            retireNativeInstance(server,visit);server.overworld().getDataStorage().save();return;
        }
        if(actor.isRemoved()||!actor.isAlive())return;
        LivingEntity returned=actor;boolean rescued=false;
        if(actor.level().dimension().equals(DIMENSION)){
            var home=visit.home();var destination=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(home.dimension())));
            if(destination==null)return;Vec3 at=new Vec3(home.x(),home.y(),home.z());
            if(!safe(destination,actor,at)){
                Vec3 found=null;
                for(int dy=0;dy<=8&&found==null;dy++)for(int dx=-3;dx<=3&&found==null;dx++)for(int dz=-3;dz<=3&&found==null;dz++){
                    var candidate=at.add(dx,dy,dz);if(safe(destination,actor,candidate))found=candidate;
                }
                if(found==null){
                    destination=server.overworld();found=safeSpawn(destination,actor);
                    if(found==null)return;rescued=true;
                }
                at=found;
            }
            returned=move(actor,destination,at,home.yaw(),home.pitch());if(returned==null||returned.level()!=destination)return;
        }
        if(returned instanceof HunterEntity hunter){
            if(rescued)com.huntersandgates.society.NativeSocietyMonarchAccess.checkpointSafeReturn(hunter);
            if(!com.huntersandgates.society.NativeSocietyMonarchAccess.releaseSolo(hunter,visit.holder(),visit.instance()))return;
        }
        if(rescued&&returned instanceof ServerPlayer player)player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Your return point was unsafe. You returned near world spawn."));
        state=data.state();data.update(state,state.transition(visit.instance(),Status.RETURNING,Status.CLOSED,visit.victory()));
        retireNativeInstance(server,visit);
        server.overworld().getDataStorage().save();
    }
    private static Vec3 safeSpawn(ServerLevel level,LivingEntity actor){
        var spawn=level.getSharedSpawnPos();
        for(int dx:new int[]{0,4,-4,8,-8})for(int dz:new int[]{0,4,-4,8,-8}){
            int x=spawn.getX()+dx,z=spawn.getZ()+dz;
            if(!level.getWorldBorder().isWithinBounds(new BlockPos(x,spawn.getY(),z)))continue;
            int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            var at=new Vec3(x+.5,y,z+.5);if(safe(level,actor,at))return at;
        }
        return null;
    }
    private static void retireNativeInstance(MinecraftServer server,Visit visit){
        var data=MonarchSoloTrialSavedData.get(server);var saved=data.state().visits().get(visit.instance());
        if(!data.healthy()||saved==null||saved.status()!=Status.CLOSED)return;
        var owner=DungeonInstanceSavedData.get(server);var instance=owner.getInstance(visit.instance()).orElse(null);
        if(instance!=null&&instance.dungeonId().equals(DUNGEON)&&instance.dimension().equals(DIMENSION))owner.remove(visit.instance());
        var realm=server.getLevel(DIMENSION);if(realm==null)return;
        int x=MonarchSoloTrialLayout.origin(visit.slot());
        for(var portal:realm.getEntitiesOfClass(Portal12Entity.class,new AABB(x,80,0,x+32,93,32),
                entity->visit.instance().toString().equals(entity.getPersistentData().getString("slr_dungeon_instance"))))portal.discard();
    }
    /** These chambers return through their saved owner, never a party portal. The original
     * instance ID authenticates both late boss portals and an old portal loaded on recovery. */
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void nativeExitPortal(EntityJoinLevelEvent event){
        if(!(event.getEntity() instanceof Portal12Entity portal)||!(event.getLevel() instanceof ServerLevel level)
                ||!level.dimension().equals(DIMENSION))return;
        String raw=portal.getPersistentData().getString("slr_dungeon_instance");UUID instance;
        try{instance=UUID.fromString(raw);if(!instance.toString().equals(raw))return;}catch(IllegalArgumentException invalid){return;}
        var data=MonarchSoloTrialSavedData.get(level.getServer());
        if(data.healthy()&&data.state().visits().containsKey(instance))event.setCanceled(true);
    }
    private static void focus(Run run){
        if(!(run.actor instanceof HunterEntity hunter))return;
        var rule=MonarchAuthorityTrials.npcTrialTargetRule(hunter).orElse(null);var current=hunter.getTarget();
        if(current!=null&&current.isAlive()&&run.mobs.contains(current.getUUID())&&(rule==null||rule.matches(current.getUUID())))return;
        var target=run.mobs.stream().map(run.level::getEntity).filter(e->e instanceof LivingEntity).map(e->(LivingEntity)e)
                .filter(e->e.isAlive()&&!e.isRemoved()&&(rule==null||rule.matches(e.getUUID()))
                    &&com.huntersandgates.society.SocietyPowerAccess.validTarget(hunter,e)&&PowerCombat.hasLoadedLineOfSight(hunter,e))
                .min(Comparator.comparingDouble(hunter::distanceToSqr)).orElse(null);
        if(target!=null)hunter.setTarget(target);
    }
    /** Attribute only the exact finite ignition installed by a completed paid native cast.
     * No entity tag, new damage or additional fire duration is created here. */
    public static void ignited(LivingEntity actor,LivingEntity target,com.huntersandgates.platform.PowerEngine.StepLease lease){
        var run=run(actor);
        if(run==null||run.returning||target.level()!=run.level||!run.mobs.contains(target.getUUID())
                ||!target.isOnFire()||!com.huntersandgates.power.NativeCastCommits.paidLease(actor,lease))return;
        run.ownedFire.put(target.getUUID(),run.level.getGameTime()+target.getRemainingFireTicks());
    }
    private static boolean ownedIndirectDamage(Run run,LivingEntity victim,net.minecraft.world.damagesource.DamageSource source){
        if(source.getEntity()!=null)return false;
        if(source.is(net.neoforged.neoforge.common.NeoForgeMod.POISON_DAMAGE))
            return PowerRuntime.ownsPhysicalStatus(run.actor,victim,net.minecraft.world.effect.MobEffects.POISON);
        var until=run.ownedFire.get(victim.getUUID());long now=run.level.getGameTime();
        return source.is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE)&&until!=null&&now<=until
                &&victim.isOnFire()&&victim.getRemainingFireTicks()<=until-now+1;
    }
    /** Region tickets own only our four chunks. Keep vanilla's empty-dimension timer from
     * suspending an actual NPC encounter; all entity, AI and cooldown ticks remain native. */
    @SubscribeEvent public static void keepNpcRealmTicking(ServerTickEvent.Pre event){
        var server=event.getServer();var active=RUNS.get(server);var recovering=RECOVERING.get(server);
        if(active!=null&&active.values().stream().anyMatch(run->run.actor instanceof HunterEntity)
                ||recovering!=null&&!recovering.isEmpty()){
            var level=server.getLevel(DIMENSION);if(level!=null)level.resetEmptyTime();
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        for(var run:List.copyOf(runs(server).values())){
            if(!authenticated(run,false)||!MonarchAuthorityTrials.observing(run.actor)){
                com.mojang.logging.LogUtils.getLogger().warn("Monarch solo invalid instance={} authentication={} observing={} health={}",run.visit.instance(),authenticated(run,false),MonarchAuthorityTrials.observing(run.actor),run.actor.getHealth());
                finish(run,false);continue;
            }
            var summons=PowerRuntime.liveOwnedSummons(run.actor);
            var outsiders=run.level.getEntitiesOfClass(LivingEntity.class,new AABB(MonarchSoloTrialLayout.origin(run.visit.slot())+1,81,1,
                    MonarchSoloTrialLayout.origin(run.visit.slot())+31,92,31),e->e!=run.actor&&!run.mobs.contains(e.getUUID())&&!summons.contains(e));
            if(!outsiders.isEmpty()){
                com.mojang.logging.LogUtils.getLogger().warn("Monarch solo foreign presence instance={} bodies={}",run.visit.instance(),outsiders);
                finish(run,false);continue;
            }
            // Finish the first native encounter before opening the guardian.
            // Original body references distinguish a real death from a fresh
            // entity which has not joined the loaded UUID index yet.
            boolean vanguardDefeated=run.boss==null&&run.vanguard.size()==4
                    &&run.vanguard.values().stream().allMatch(LivingEntity::isDeadOrDying);
            if(vanguardDefeated){
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_SOLO_BOSS_GATE instance={} original_vanguard=4 confirmed_dead=4",run.visit.instance());
                spawn(run,"sovereign",true);
            }
            if(run.boss!=null&&run.level.getEntity(run.boss) instanceof LivingEntity boss&&!boss.isAlive()){
                finish(run,false);continue;
            }
            if(server.getTickCount()%10==0)focus(run);
            for(UUID id:run.mobs)if(run.level.getEntity(id) instanceof Mob mob&&mob.isAlive()&&mob.getTarget()==null)mob.setTarget(run.actor);
            if(server.getTickCount()%20==0&&run.actor instanceof HunterEntity hunter)com.huntersandgates.society.NativeSocietyMonarchAccess.checkpointSolo(hunter);
        }
        if(server.getTickCount()%20==0){
            var data=MonarchSoloTrialSavedData.get(server);if(!data.healthy())return;
            for(var visit:List.copyOf(data.state().visits().values()))if(visit.open()&&!runs(server).containsKey(visit.instance())){
                if(visit.holder().npc())recoveryTickets(server,visit,true);
                LivingEntity actor=null;
                for(var level:server.getAllLevels())if(level.getEntity(visit.body()) instanceof LivingEntity living){actor=living;break;}
                if(actor!=null){recover(server,visit,actor);if(data.state().visits().get(visit.instance()).status()==Status.CLOSED)recoveryTickets(server,visit,false);}
            }
        }
    }
    private static void recoveryTickets(MinecraftServer server,Visit visit,boolean add){
        var level=server.getLevel(DIMENSION);if(level==null)return;
        var held=RECOVERING.computeIfAbsent(server,s->new HashSet<>());
        if(add?!held.add(visit.instance()):!held.remove(visit.instance()))return;
        int origin=MonarchSoloTrialLayout.origin(visit.slot());
        for(int x=origin>>4;x<=(origin+31)>>4;x++)for(int z=0;z<2;z++){
            var chunk=new ChunkPos(x,z);
            if(add){level.getChunkSource().addRegionTicket(TICKET,chunk,2,visit.instance());level.getChunk(x,z);}
            else level.getChunkSource().removeRegionTicket(TICKET,chunk,2,visit.instance());
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void foreignAid(LivingIncomingDamageEvent event){
        var victim=event.getEntity();if(!(victim.level() instanceof ServerLevel level)||!level.dimension().equals(DIMENSION))return;
        var source=event.getSource().getEntity();
        for(var run:List.copyOf(runs(level.getServer()).values()))if(run.mobs.contains(victim.getUUID())){
            if(source!=null&&run.mobs.contains(source.getUUID())&&source.level()==level)return;
            if(ownedIndirectDamage(run,victim,event.getSource()))return;
            if(source!=run.actor&&!PowerRuntime.liveOwnedSummons(run.actor).contains(source)){
                com.mojang.logging.LogUtils.getLogger().warn("Monarch solo foreign damage instance={} victim={} uuid={} source={} type={} key={} poison={} physicalOwned={} path={}",
                        run.visit.instance(),victim,victim.getUUID(),source,event.getSource().type(),event.getSource().typeHolder().unwrapKey(),victim.getEffect(net.minecraft.world.effect.MobEffects.POISON),
                        PowerRuntime.ownsPhysicalStatus(run.actor,victim,net.minecraft.world.effect.MobEffects.POISON),
                        StackWalker.getInstance().walk(frames->frames.limit(20).map(f->f.getClassName()+"."+f.getMethodName()+":"+f.getLineNumber()).toList()));
                event.setCanceled(true);finish(run,false);
            }return;
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(LivingDeathEvent event){
        var boss=event.getEntity();if(!(boss.level() instanceof ServerLevel level)||!level.dimension().equals(DIMENSION))return;
        for(var run:runs(level.getServer()).values())if(boss.getUUID().equals(run.boss)&&authenticated(run,true)
                &&(event.getSource().getEntity()==run.actor||PowerRuntime.liveOwnedSummons(run.actor).contains(event.getSource().getEntity())||ownedIndirectDamage(run,boss,event.getSource()))
                &&MonarchAuthorityTrials.readyForSoloBoss(run.actor))DEATHS.put(boss,new Terminal(run,boss));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void drops(LivingDropsEvent event){
        var terminal=DEATHS.remove(event.getEntity());if(terminal==null)return;
        terminal.active=true;
        try{if(terminal.valid()&&MonarchAuthorityTrials.soloDefeat(terminal))finish(terminal.run,true);}
        finally{terminal.active=false;}
    }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent event){if(event.getLevel() instanceof ServerLevel level&&level.dimension().equals(DIMENSION))event.setCanceled(true);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){leave(event.getEntity());}
    @SubscribeEvent public static void stopping(ServerStoppingEvent event){for(var run:List.copyOf(runs(event.getServer()).values()))finish(run,false);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){RUNS.remove(event.getServer());RECOVERING.remove(event.getServer());DEATHS.keySet().removeIf(e->e.getServer()==event.getServer());}
}
