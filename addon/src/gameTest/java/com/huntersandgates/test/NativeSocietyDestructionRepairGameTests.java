package com.huntersandgates.test;

import com.huntersandgates.destruction.DestructionCityBridge;
import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.DestructionProfile;
import com.huntersandgates.destruction.DestructionSavedData;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.NativeMonsterGateBridge;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Paid repairs through actual world writes, native wallets, player login and gate reconciliation. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDestructionRepairGameTests {
    private static final String BATCH="huntersgates_destruction_repairs";
    private NativeSocietyDestructionRepairGameTests() {}

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void nativeWalletPaysForActualRestorationExactlyOnce(GameTestHelper h){
        try(var f=new Fixture(h,20,true)){
            f.clearGate();f.sponsor();
            long before=PlayerGuildFunds.balance(f.hunter.player);
            h.assertTrue(before==20&&f.level.getBlockState(f.wall).isAir(),"Sponsorship alone does not charge or restore");
            f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).is(Blocks.STONE)&&f.entry().status()==DestructionLedger.Status.RESTORED,
                    "The real journaled block is restored after native clearance");
            h.assertTrue(PlayerGuildFunds.balance(f.hunter.player)==before-1,"One actual block restoration spends one native gold");
            h.assertTrue(f.job().credited()==1&&f.job().spent()==1&&f.job().available()==0,"The receipt matches exactly one committed paid repair");
            f.repairs();f.repairs();
            h.assertTrue(PlayerGuildFunds.balance(f.hunter.player)==before-1&&f.job().spent()==1,"Reprocessing cannot bill the completed repair twice");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void emptyWalletLeavesDamagePendingUntilRealFundsBecomeAvailable(GameTestHelper h){
        try(var f=new Fixture(h,0,true)){
            f.clearGate();f.sponsor();f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).isAir()&&f.entry().status()==DestructionLedger.Status.DAMAGED,
                    "An empty native wallet cannot receive a free restoration");
            h.assertTrue(PlayerGuildFunds.balance(f.hunter.player)==0&&f.job().credited()==0&&f.job().spent()==0,
                    "An unsuccessful payment creates no credit or spending receipt");
            PlayerGuildFunds.add(f.hunter.player,3);
            h.assertTrue(PlayerGuildFunds.balance(f.hunter.player)==3,"The native wallet accepted actual funding");
            f.repairs();
            if(!(f.level.getBlockState(f.wall).is(Blocks.STONE)&&PlayerGuildFunds.balance(f.hunter.player)==2&&f.job().spent()==1))f.observeFailedRepair(2);
            h.assertTrue(f.level.getBlockState(f.wall).is(Blocks.STONE)&&PlayerGuildFunds.balance(f.hunter.player)==2
                    &&f.job().spent()==1,"The existing pending job resumes once its real wallet can pay");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void failingNativePlacementListenerCannotLeaveAFreeRestoration(GameTestHelper h){
        try(var f=new Fixture(h,20,true)){
            f.clearGate();f.sponsor();
            Consumer<BlockEvent.EntityPlaceEvent> failure=event->{
                if(event.getLevel()==f.level&&event.getPos().equals(f.wall))
                    throw new IllegalStateException("Intentional native reconstruction placement failure");
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class,failure);
            try{f.repairs();}finally{NeoForge.EVENT_BUS.unregister(failure);}
            boolean committed=f.level.getBlockState(f.wall).is(Blocks.STONE)
                    &&f.entry().status()==DestructionLedger.Status.RESTORED
                    &&PlayerGuildFunds.balance(f.hunter.player)==19&&f.job().spent()==1;
            boolean compensated=f.level.getBlockState(f.wall).isAir()
                    &&f.entry().status()==DestructionLedger.Status.DAMAGED
                    &&PlayerGuildFunds.balance(f.hunter.player)==20&&f.job().spent()==0;
            h.assertTrue(committed||compensated,"A native placement exception settles the observed world state: paid restoration or refunded pending damage");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void editedThenRemovedPositionCannotBeRestoredOrCharged(GameTestHelper h){
        try(var f=new Fixture(h,20,true)){
            f.clearGate();f.sponsor();
            f.level.setBlock(f.wall,Blocks.OAK_PLANKS.defaultBlockState(),3);
            f.level.setBlock(f.wall,Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(f.entry().status()==DestructionLedger.Status.CONFLICT,"Real chunk writes retain the intervening replacement");
            f.repairs();f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).isAir()&&PlayerGuildFunds.balance(f.hunter.player)==20,
                    "An edited cell remains untouched even after it becomes air again");
            h.assertTrue(f.job().credited()==0&&f.job().spent()==0,"No wallet debit is recorded for a conflicted cell");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void clearedPopulationStillWaitsForNativeIncidentResolution(GameTestHelper h){
        try(var f=new Fixture(h,20,true)){
            f.defeatSource();f.sponsor();
            h.assertTrue(MonsterSocietyServer.canResolveIncident(f.server,f.incident)
                    &&DestructionCityBridge.clearance(f.server,f.incident).name().equals("ACTIVE"),
                    "No surviving escaped population does not fabricate native incident resolution");
            f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).isAir()&&PlayerGuildFunds.balance(f.hunter.player)==20,
                    "An unresolved known gate stays pending without a charge");
            f.clearGate();f.repairs();
            f.observeFailedRepair();
            h.assertTrue(f.level.getBlockState(f.wall).is(Blocks.STONE)&&PlayerGuildFunds.balance(f.hunter.player)==19,
                    "The same paid job resumes after the actual native response marks the gate resolved");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void unknownNativeGateProvenanceRemainsPendingAfterSourceDisappears(GameTestHelper h){
        try(var f=new Fixture(h,20,false)){
            f.actor.discard();f.sponsor();
            h.assertTrue(f.saved.isGateIncident(f.incident)&&DestructionCityBridge.clearance(f.server,f.incident).name().equals("UNKNOWN"),
                    "The attack keeps its native gate origin even without a corresponding live native incident");
            f.repairs();
            h.assertTrue(f.level.getBlockState(f.wall).isAir()&&f.entry().status()==DestructionLedger.Status.DAMAGED
                    &&PlayerGuildFunds.balance(f.hunter.player)==20,"Unknown gate provenance cannot be treated as a cleared local accident");
            var roundTrip=DestructionSavedData.load(f.saved.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
            h.assertTrue(roundTrip.isGateIncident(f.incident),"Native gate provenance survives restart with the damage journal");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch="huntersgates_repair_idle_hunter")
    public static void knownIdleNativeHunterDoesNotBlockClearedPaidReconstruction(GameTestHelper h){hunterObstruction(h,0);}
    @GameTest(template="empty",timeoutTicks=60,batch="huntersgates_repair_active_hunter")
    public static void knownCombatHunterStillBlocksClearedPaidReconstruction(GameTestHelper h){hunterObstruction(h,1);}
    @GameTest(template="empty",timeoutTicks=60,batch="huntersgates_repair_escape_hunter")
    public static void gateMarkedHunterStillBlocksClearedPaidReconstruction(GameTestHelper h){hunterObstruction(h,2);}
    @GameTest(template="empty",timeoutTicks=60,batch="huntersgates_repair_unknown_hunter")
    public static void unknownIdleHunterStillBlocksClearedPaidReconstruction(GameTestHelper h){hunterObstruction(h,3);}
    @GameTest(template="empty",timeoutTicks=60,batch="huntersgates_repair_occupied_hunter")
    public static void knownIdleHunterInActualRepairCellStillBlocksItsReplacement(GameTestHelper h){hunterObstruction(h,4);}
    private static void hunterObstruction(GameTestHelper h,int mode){
        net.solocraft.entity.HunterEntity body=null;
        net.minecraft.world.entity.monster.Zombie opponent=null;
        com.nexshey.huntersociety.data.SocietyHunterProfile profile=null;
        var data=com.huntersandgates.society.SocietyServices.nativeData(h.getLevel().getServer());
        try(var f=new Fixture(h,20,true)){
            f.defeatSource();
            body=(net.solocraft.entity.HunterEntity)net.solocraft.init.SololevelingModEntities.HUNTER.get().create(f.level);
            h.assertTrue(body!=null,"A declared real native Hunter supplies the observed category boundary");
            body.setPos(Vec3.atBottomCenterOf(mode==4?f.wall:f.wall.east(8)));
            if(mode!=3){
                profile=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),null,"Repair-boundary observer","E","Fighter");
                profile.ambition=50;profile.markIndependent();data.putHunterProfile(profile);
                com.nexshey.huntersociety.presence.HunterPresenceManager.syncIdentity(profile,body,f.level.getGameTime());
                profile.presenceEntityId=body.getUUID();
            }
            if(mode==2)body.getPersistentData().putUUID("hs_gate_break_id",UUID.randomUUID());
            h.assertTrue(f.level.addFreshEntity(body)&&body.isAlive()&&body.getType().getCategory()==MobCategory.MONSTER,
                    "The unchanged native Hunter type is genuinely in the monster category, with its declared initial pose and intent");
            f.sponsor();f.clearGate();
            if(mode==1){
                opponent=EntityType.ZOMBIE.create(f.level);h.assertTrue(opponent!=null,"A declared hostile target exists outside the repair exclusion radius");
                opponent.setPos(Vec3.atBottomCenterOf(f.wall.east(24)));f.level.getChunkAt(opponent.blockPosition());
                h.assertTrue(f.level.addFreshEntity(opponent),"The combat target is an actual living published native monster");
                body.setTarget(opponent);h.assertTrue(body.getTarget()==opponent,"The known Hunter genuinely retains an active hostile target at repair time");
            }
            f.repairs();
            if(mode==0)h.assertTrue(f.level.getBlockState(f.wall).is(Blocks.STONE)&&PlayerGuildFunds.balance(f.hunter.player)==19,
                    "A known idle Hunter outside the actual cell does not prevent the original funded repair after native gate clearance");
            else h.assertTrue(f.level.getBlockState(f.wall).isAir()&&PlayerGuildFunds.balance(f.hunter.player)==20,
                    "Combat, escape provenance, unknown identity or actual occupancy retains the original unpaid reconstruction hold");
        }finally{
            if(body!=null&&!body.isRemoved())body.discard();
            if(opponent!=null&&!opponent.isRemoved())opponent.discard();
            if(profile!=null)data.allHunterProfiles().remove(profile);
        }
        h.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final MinecraftServer server;
        final DestructionOrdinaryWorldScope ordinaryWorld;
        TestHunters hunter;
        DestructionSavedData saved;
        DestructionPolicy previous;
        final BlockPos wall;
        final UUID incident=UUID.randomUUID();
        final boolean observedGate;
        Zombie actor;
        boolean defeated,closed;
        long entryId;
        Fixture(GameTestHelper helper,long funds,boolean observedGate){
            this.helper=helper;this.observedGate=observedGate;
            level=helper.getLevel();server=level.getServer();wall=helper.absolutePos(new BlockPos(5,3,5));
            ordinaryWorld=DestructionOrdinaryWorldScope.enter(helper,wall);
            try{
                saved=DestructionService.data(server);previous=saved.ledger().policy();hunter=TestHunters.opposing(helper);
                hunter.observeNativePresences();
                BlockPos standing=helper.absolutePos(new BlockPos(1,2,2));
                hunter.player.setPos(standing.getX()+.5,standing.getY(),standing.getZ()+.5);hunter.player.setNoGravity(true);
                hunter.state().golds=funds;
                helper.assertTrue(server.getPlayerList().getPlayer(hunter.player.getUUID())==hunter.player
                        &&PlayerGuildFunds.balance(hunter.player)==funds,"Repair sponsor is a real logged-in player with a native wallet");
                actor=helper.spawnWithNoFreeWill(EntityType.ZOMBIE,new BlockPos(1,2,1));actor.setNoGravity(true);
                var tag=actor.getPersistentData();
                tag.putUUID(NativeMonsterGateBridge.INCIDENT,incident);tag.putInt("hs_gate_break_rank",5);
                tag.putString("hs_gate_break_name","Destruction repair fixture");
                tag.putInt("hs_gate_break_origin_x",standing.getX());tag.putInt("hs_gate_break_origin_y",standing.getY());tag.putInt("hs_gate_break_origin_z",standing.getZ());
                if(observedGate)NativeMonsterGateBridge.observed(actor,incident,5,"Destruction repair fixture",standing);
                saved.ledger().policy(DestructionPolicy.defaults().withMode(DestructionPolicy.Mode.REALISTIC).withPlayerProperty(true)
                        .withAutomaticPublicRepairs(false).withBudgets(256,4096).withRepairDelay(0));saved.setDirty();
                level.setBlock(wall.below(),Blocks.AIR.defaultBlockState(),3);
                level.setBlock(wall,Blocks.STONE.defaultBlockState(),3);
                DestructionService.impact(actor,UUID.randomUUID(),Vec3.atCenterOf(wall),DestructionProfile.COLOSSUS,.25,1024);
                DestructionService.process(server);
                var entry=saved.ledger().activeEntry(DestructionService.key(level,wall)).orElse(null);
                helper.assertTrue(entry!=null&&entry.incident().equals(incident)&&level.getBlockState(wall).isAir(),
                        "An actual tagged native attack writes and attributes this fixture's unique damage");
                entryId=entry.id();
            }catch(RuntimeException|Error failure){
                try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }
        DestructionLedger.Entry entry(){return saved.ledger().entry(entryId).orElseThrow();}
        DestructionLedger.RepairJob job(){
            return saved.ledger().jobs().stream().filter(job->job.incident().equals(incident)&&job.funder().equals(hunter.player.getUUID()))
                    .findFirst().orElseThrow(()->new AssertionError("Missing real sponsor job"));
        }
        void sponsor(){
            var result=DestructionService.sponsor(hunter.player,incident);
            helper.assertTrue(saved.ledger().jobs().stream().anyMatch(job->job.incident().equals(incident)&&job.funder().equals(hunter.player.getUUID())),
                    "Native sponsorship accepted the journaled incident: "+result);
        }
        void defeatSource(){
            if(defeated)return;
            actor.kill();NativeMonsterGateBridge.tick(server);actor.discard();defeated=true;
            if(observedGate)helper.assertTrue(MonsterSocietyServer.canResolveIncident(server,incident),
                    "The actual lethal native lifecycle reconciles the last tracked escapee");
        }
        void clearGate(){
            defeatSource();
            MonsterSocietyServer.nativeResponse(server,incident,List.of(hunter.player.getUUID()),true);
            helper.assertTrue(DestructionCityBridge.clearance(server,incident).name().equals("CLEARED"),"Native population and response both confirm clearance");
        }
        void repairs(){
            // Visit the finite journal without changing world time; every pass shares the server's per-tick hard budget.
            int passes=(saved.ledger().entries().size()+31)/32+1;
            for(int i=0;i<passes;i++)DestructionService.processRepairs(server);
        }
        void observeFailedRepair(){observeFailedRepair(19);}
        void observeFailedRepair(long expectedWallet){
            var observation=new NativeFailureObservation("paid_repair_native_clearance",
                    line->com.mojang.logging.LogUtils.getLogger().info(line));
            try{
                if(DestructionService.loaded(level,wall)&&level.getBlockState(wall).is(Blocks.STONE)
                        &&PlayerGuildFunds.balance(hunter.player)==expectedWallet)return;
                observation.capture(()->{
                    var facts=new LinkedHashMap<String,Object>();
                    var ledger=saved.ledger();var policy=ledger.policy();var entries=ledger.entries();var jobs=ledger.jobs();
                    var entry=ledger.entry(entryId).orElse(null);
                    var job=jobs.stream().filter(j->j.incident().equals(incident)&&j.funder().equals(hunter.player.getUUID())).findFirst().orElse(null);
                    boolean loaded=DestructionService.loaded(level,wall);
                    facts.put("incident",incident.toString());facts.put("player",hunter.player.getUUID().toString());
                    facts.put("wall",List.of(wall.getX(),wall.getY(),wall.getZ()));facts.put("dimension",level.dimension().location().toString());
                    facts.put("wall_loaded",loaded);facts.put("wall_state",loaded?level.getBlockState(wall).toString():"unobserved_unloaded");
                    facts.put("wallet",PlayerGuildFunds.balance(hunter.player));
                    facts.put("player_registered",server.getPlayerList().getPlayer(hunter.player.getUUID())==hunter.player);
                    facts.put("game_tick",level.getGameTime());facts.put("budget_game_tick",server.overworld().getGameTime());
                    facts.put("clearance",DestructionCityBridge.clearance(server,incident).name());facts.put("known_gate",saved.isGateIncident(incident));
                    facts.put("ledger_healthy",saved.healthy(server.overworld().getSeed()));
                    facts.put("policy",Map.of("mutations",policy.perTickMutations(),"inspections",policy.perTickInspections(),
                            "repair_delay",policy.repairDelayTicks(),"mode",policy.mode().name(),"automatic_public_repairs",policy.automaticPublicRepairs()));
                    facts.put("journal",Map.of("entries",entries.size(),"jobs",jobs.size(),"entry_index",entry==null?-1:entries.indexOf(entry),
                            "entry_limit",DestructionLedger.MAX_ENTRIES,"job_limit",DestructionLedger.MAX_JOBS));
                    facts.put("entry_identity",entry==null?"missing":Map.of("id",entry.id(),"incident",entry.incident().toString(),
                            "actor",entry.actor().toString(),"dimension",entry.key().dimension(),"position",entry.key().position()));
                    facts.put("entry_state",entry==null?"missing":Map.of("status",entry.status().name(),"original",entry.original(),
                            "damaged",entry.damaged(),"created_tick",entry.createdTick(),"last_damage_tick",entry.lastDamageTick()));
                    facts.put("job",job==null?"missing":Map.of("id",job.id().toString(),"incident",job.incident().toString(),
                            "funder",job.funder().toString(),"credited",job.credited(),"spent",job.spent(),"refunded",job.refunded(),
                            "available",job.available(),"cursor",job.cursor(),"closed",job.closed()));
                    var sections=saved.sections();
                    facts.put("sections",Map.of("total",sections.size(),"limit",DestructionSavedData.MAX_SECTIONS,
                            "matching_unfinished",sections.stream().filter(s->s.triggered&&!s.cancelled&&s.cursor<s.volume()&&incident.equals(s.incident)).count()));
                    observeRepairSession(facts);observeRepairBlockers(facts);
                    return facts;
                });
            }catch(RuntimeException failure){observation.capture(()->Map.of("observation_read_failure",failure.getClass().getName()));}
        }
        private void observeRepairSession(Map<String,Object> facts){
            try{
                var field=DestructionService.class.getDeclaredField("SESSIONS");field.setAccessible(true);
                Object session=((Map<?,?>)field.get(null)).get(server);
                if(session==null){facts.put("shared_session","missing");return;}
                var state=new LinkedHashMap<String,Object>();
                for(String name:List.of("tick","inspected","mutated","repairCursor","sectionCursor","refundCursor",
                        "queued","repairing","observations","observationCursor","policyRevision"))state.put(name,readRepairField(session,name));
                facts.put("shared_session",state);
                var pending=(java.util.Collection<?>)readRepairField(session,"pending");int inspected=0,matching=0;
                for(Object queued:pending){if(inspected>=128)break;inspected++;if(incident.equals(readRepairField(queued,"incident")))matching++;}
                facts.put("pending_jobs",Map.of("total",pending.size(),"inspected",inspected,"inspection_limit",128,
                        "matching_incident",matching,"complete",pending.size()<=128));
            }catch(ReflectiveOperationException|RuntimeException failure){facts.put("session_read_failure",failure.getClass().getName());}
        }
        private static Object readRepairField(Object owner,String name)throws ReflectiveOperationException{
            var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);
        }
        private void observeRepairBlockers(Map<String,Object> facts){
            // Only accessible sections are visited: at most 64 bodies, four detailed samples per predicate, and 40 total fields.
            int[] counts={0,0,0};AABB cell=new AABB(wall);
            try{
                // NeoForge's public getter lazily creates this tag; inspect the existing field without allocating native state.
                var tags=Entity.class.getDeclaredField("persistentData");tags.setAccessible(true);
                level.getEntities().get(EntityTypeTest.forClass(Entity.class),cell.inflate(16),entity->{
                    counts[0]++;
                    CompoundTag tag;
                    try{tag=(CompoundTag)tags.get(entity);}catch(IllegalAccessException failure){throw new IllegalStateException(failure);}
                    boolean nearby=entity instanceof Mob mob&&mob.isAlive()&&(mob.getTarget()!=null
                            ||mob.getType().getCategory()==MobCategory.MONSTER||tag!=null&&tag.hasUUID("hs_gate_break_id"));
                    boolean occupant=cell.intersects(entity.getBoundingBox())&&(entity instanceof LivingEntity||entity.canBeCollidedWith());
                    if(nearby&&++counts[1]<=4){facts.put("nearby_blocker_"+counts[1],repairBlocker(entity,tag));
                        facts.put("nearby_blocker_"+counts[1]+"_type",EntityType.getKey(entity.getType()).toString());}
                    if(occupant&&++counts[2]<=4){facts.put("cell_occupant_"+counts[2],repairBlocker(entity,tag));
                        facts.put("cell_occupant_"+counts[2]+"_type",EntityType.getKey(entity.getType()).toString());}
                    return counts[0]>=64?AbortableIterationConsumer.Continuation.ABORT:AbortableIterationConsumer.Continuation.CONTINUE;
                });
            }catch(ReflectiveOperationException|RuntimeException failure){facts.put("blocker_read_failure",failure.getClass().getName());}
            facts.put("blocker_scan",Map.of("radius",16,"inspected",counts[0],"inspection_limit",64,"stopped_at_limit",counts[0]>=64,
                    "nearby_observed",counts[1],"cell_occupants_observed",counts[2],"record_limit_per_predicate",4));
        }
        private Map<String,Object> repairBlocker(Entity body,CompoundTag tag){
            var target=body instanceof Mob mob?mob.getTarget():null;var chunk=body.chunkPosition();
            var facts=new LinkedHashMap<String,Object>(Map.of("uuid",body.getUUID().toString(),"category",body.getType().getCategory().name(),
                    "position",List.of(body.getX(),body.getY(),body.getZ()),"alive",body.isAlive(),"removed",body.isRemoved(),
                    "target",target==null?"none":target.getUUID().toString(),
                    "gate_incident",tag!=null&&tag.hasUUID("hs_gate_break_id")?tag.getUUID("hs_gate_break_id").toString():"none",
                    "chunk_loaded",level.getChunkSource().getChunkNow(chunk.x,chunk.z)!=null,"public_same_body",level.getEntity(body.getUUID())==body));
            facts.put("known_idle_exemption",DestructionCityBridge.idleKnownHunter(body));
            if(body instanceof net.solocraft.entity.HunterEntity hunterBody){
                var owner=com.huntersandgates.society.SocietyServices.publishedNativeOwner(server).orElse(null);
                var profile=owner==null?null:com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(owner,hunterBody);
                facts.put("native_owner_published",owner!=null);facts.put("native_profile_found",profile!=null);
                if(profile!=null){facts.put("native_profile_id",profile.hunterId.toString());facts.put("native_status",profile.status.name());
                    facts.put("native_presence",String.valueOf(profile.presenceEntityId));facts.put("native_operationally_idle",profile.isOperationallyIdle());}
            }
            return facts;
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                if(actor!=null){
                    if(observedGate){
                        if(!defeated){actor.kill();NativeMonsterGateBridge.tick(server);}
                        MonsterSocietyServer.nativeResponse(server,incident,List.of(),true);
                    }
                    actor.discard();
                }
            }finally{
                try{
                    try{if(saved!=null&&previous!=null){saved.ledger().policy(previous);saved.setDirty();}}
                    finally{if(hunter!=null)hunter.close();}
                }finally{ordinaryWorld.close();}
            }
        }
    }
}
