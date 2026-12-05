package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.immersion.NativeMiningWork;
import com.huntersandgates.immersion.NativeNpcMiningAdmission;
import com.huntersandgates.immersion.NativeNpcMiningCarrier;
import com.huntersandgates.immersion.NativeNpcMiningSession;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.compat.NativeNpcMiningBytecode;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildTeam;
import net.solocraft.init.SololevelingModEntities;

/**
 * Actual paid native mining and physical local work. Setup supplies a finite NPC guild,
 * existing original team, lawful professions, a real portal, safe stone enclosure and
 * stone-filled storage. No crystal, mining output, award, work receipt or mining clock
 * is assigned. Each batch waits its original 6,000 ticks. A separately disclosed
 * nextSimulationCycle call allows the ordinary Life cursor to consume actual cargo;
 * this does not qualify the natural 24,000-tick scheduling interval or a JVM restart.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyLocalLogisticsGameTests {
    private static final String EARNED="huntersgates_local_logistics_earned";
    private static final String PAUSED="huntersgates_local_logistics_paused";
    private static final String GUARDS="huntersgates_local_logistics_guards";
    private static final List<Fixture> ACTIVE=new ArrayList<>();
    @BeforeBatch(batch=EARNED) public static void prepareEarned(ServerLevel level){prepare(level);}
    @BeforeBatch(batch=PAUSED) public static void preparePaused(ServerLevel level){prepare(level);}
    @BeforeBatch(batch=GUARDS) public static void prepareGuards(ServerLevel level){prepare(level);}
    @AfterBatch(batch=EARNED) public static void closeEarned(ServerLevel level){cleanup(level);}
    @AfterBatch(batch=PAUSED) public static void closePaused(ServerLevel level){cleanup(level);}
    @AfterBatch(batch=GUARDS) public static void closeGuards(ServerLevel level){cleanup(level);}
    private static void prepare(ServerLevel level){NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);}
    private static void cleanup(ServerLevel level){
        for(var f:List.copyOf(ACTIVE))f.closeUnchecked();
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    @GameTest(template="empty",batch=EARNED,timeoutTicks=20_000)
    public static void realPaidLocalPorterWorkUsesOneNativeXpOwnerAndFileReceipt(GameTestHelper helper){open(helper,"earned",9_000);}
    @GameTest(template="empty",batch=PAUSED,timeoutTicks=30_000)
    public static void pausedLocalPorterWorkStaysConsumedBeforeAFreshPaidBatch(GameTestHelper helper){open(helper,"paused",9_000);}
    @GameTest(template="empty",batch=GUARDS,timeoutTicks=12_000)
    public static void localPorterEvidenceRejectsReplacedOwnersAndPublicTransfer(GameTestHelper helper){open(helper,"guards",9_000);}

    private static void open(GameTestHelper helper,String mode,int remaining){
        var level=helper.getLevel();var server=level.getServer();var data=HunterSocietySavedData.get(server.overworld());
        var countries=new CountryState(56,new CountryConfig(1,65_536,0));var city=countries.country(0).cities().getFirst();
        var center=new ChunkPos(new BlockPos(city.x(),80,city.z()));boolean ready=true;
        for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++)
            ready&=level.areEntitiesLoaded(ChunkPos.asLong(x,z))&&level.isPositionEntityTicking(new ChunkPos(x,z).getMiddleBlockPosition(80));
        if(!ready||!NpcGuildBootstrap.isComplete(server)||!data.isWorldAgeInitialized()||data.getInitialWorldDay()!=-1){
            helper.assertTrue(remaining>0,"Original owners and native entity-ticking fixture chunks settle before local logistics setup");
            helper.runAfterDelay(1,()->open(helper,mode,remaining-1));return;
        }
        try{var fixture=new Fixture(helper,mode);ACTIVE.add(fixture);fixture.start();fixture.later();}
        catch(Exception error){throw new IllegalStateException(error);}
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;final String mode;final NativeSocietyGateRightsGameTests.Fixture base;
        final Path directory;final Map<String,Object> report=new LinkedHashMap<>();
        final Map<String,Object> phases=new LinkedHashMap<>();final Map<EvolutionPolicy.Feature,Boolean> previous=new EnumMap<>(EvolutionPolicy.Feature.class);
        final List<UUID> actors=new ArrayList<>();final List<UUID> observers=new ArrayList<>();final boolean mobs;
        GuildData guild;SocietyGuildProfile account;GuildTeam team;UUID porter;HunterEntity initialBody;
        GateMiningOperation operation;TestHunters observer;BlockPos chest;
        NativeNpcMiningSession claimedSession;
        SocietyServicesState claimedServices;SocietyHunterProfile claimedPorter;
        NativeGrowthState baseline,completed;long claimTick,paidBalance,initialExpenses,initialMining,initialWork,deliveredAt=-1;
        int reserve,produced,phase,batch=1;long productionAt=-1,consumerCycle=-1;boolean moved,closed,baselineSaved;

        Fixture(GameTestHelper helper,String mode)throws Exception{
            this.helper=helper;this.mode=mode;this.base=new NativeSocietyGateRightsGameTests.Fixture(helper);
            directory=Path.of("local-logistics-evidence",mode+"-"+UUID.randomUUID()).toAbsolutePath();Files.createDirectories(directory);
            for(var feature:List.of(EvolutionPolicy.Feature.NPC_GROWTH,EvolutionPolicy.Feature.NPC_LOGISTICS))
                previous.put(feature,EvolutionPolicyServer.enabled(base.server,feature));
            mobs=helper.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
            report.put("schema",1);report.put("mode",mode);report.put("status","running");report.put("pid",ProcessHandle.current().pid());
            report.put("kind","original-native-file-snapshots");report.put("natural_society_cycle_cadence_qualified",false);
            report.put("process_restart_claimed",false);report.put("phases",phases);
            report.put("setup","Finite original NPC guild and existing four-member team, public professions, original portal and original physical porter factory; ordinary stone fills storage and a stone enclosure limits the local workspace. No crystal, work, XP or mining timestamp is assigned. The body may dematerialize headlessly; only native presence rematerializes it after actual production.");
            report.put("consumer_prerequisite","After each real paid 6000-tick extraction, one original nextSimulationCycle call lets the ordinary Life cursor visit the real porter. This is a disclosed scheduling prerequisite, not elapsed-cycle or JVM-restart evidence.");
        }
        SocietyServicesState services(){return ((SocietyServicesCarrier)(Object)base.data).hg$getServices();}
        SocietyHunterProfile porter(){return base.data.getHunterProfile(porter);}
        NativeGrowthState growth(){return ((NativeGrowthCarrier)(Object)porter()).hg$getGrowth();}
        long now(){return base.server.overworld().getGameTime();}
        long balance(){return GuildTreasuryManager.balance(guild,base.data);}
        void check(boolean good,String message){
            if(!good&&!report.containsKey("failure_live_observation")){
                try{report.put("failure_live_observation",liveObservation());}
                catch(Exception diagnostic){report.put("failure_observation_error",diagnostic.toString());}
            }
            helper.assertTrue(good,message);
        }

        /** Failure-only reads. These observations cannot authorize billing, work or a replacement owner. */
        Map<String,Object> liveObservation()throws Exception{
            var value=new LinkedHashMap<String,Object>();
            value.put("scope","original live state before fixture cleanup; no native callback attribution");
            value.put("game_time",now());value.put("native_day",now()/24_000L);value.put("cycle",base.data.getSimulationCycle());
            value.put("batch",batch);value.put("claim_tick",claimTick);value.put("production_at",productionAt);value.put("delivered_at",deliveredAt);
            value.put("initial_reserve",reserve);value.put("paid_balance",paidBalance);value.put("initial_operating_expenses",initialExpenses);
            value.put("initial_mining_crystals",initialMining);value.put("initial_work",initialWork);
            var currentServices=services();var currentPorter=porter==null?null:porter();
            value.put("claimed_services_identity",System.identityHashCode(claimedServices));
            value.put("current_services_identity",System.identityHashCode(currentServices));
            value.put("same_claimed_services",currentServices==claimedServices);
            value.put("claimed_porter_identity",System.identityHashCode(claimedPorter));
            value.put("current_porter_identity",System.identityHashCode(currentPorter));
            value.put("same_claimed_porter",currentPorter==claimedPorter);
            if(currentServices!=null){value.put("autonomous_mining",currentServices.autonomousMining());value.put("mining_policy_revision",currentServices.miningPolicyRevision());}
            value.put("account",scalarFields(account));value.put("guild",scalarFields(guild));
            if(guild!=null)value.put("native_treasury_balance",balance());
            if(operation!=null){
                var current=base.data.getGateMiningOperation(operation.gateId);
                value.put("captured_operation",scalarFields(operation));value.put("current_operation",scalarFields(current));
                value.put("captured_operation_identity",System.identityHashCode(operation));value.put("current_operation_identity",System.identityHashCode(current));
                value.put("same_current_operation",current==operation);value.put("billing_player_is_null",operation.billingPlayerId==null);
                var permission=((NativeNpcMiningCarrier)(Object)operation).hg$getNpcMining();
                value.put("permission_present",permission!=null);
                if(permission!=null){
                    value.put("permission_absent",permission.absent());value.put("permission_quarantined",permission.quarantined());
                    value.put("session",permission.session()==null?null:permission.session().toString());
                    value.put("session_active",permission.session()!=null&&permission.session().active());
                }
                value.put("native_notice",NativeNpcMiningAdmission.status(base.server));
                value.put("crew_count",operation.crewIds.size());
                value.put("crew",operation.crewIds.stream().limit(64).map(id->Map.of("id",id.toString(),"profile",scalarFields(base.data.getHunterProfile(id)))).toList());
            }
            if(currentServices!=null&&currentPorter!=null&&currentServices.life().person(porter)!=null){
                var life=currentServices.life().person(porter);value.put("work_days",life.workDays());value.put("last_work_cycle",life.lastWorkCycle());
            }
            return value;
        }
        static Map<String,Object> scalarFields(Object owner){
            var value=new LinkedHashMap<String,Object>();if(owner==null)return value;
            var fields=owner.getClass().getFields();java.util.Arrays.sort(fields,java.util.Comparator.comparing(java.lang.reflect.Field::getName));
            int inspected=0;
            for(var field:fields){
                if(java.lang.reflect.Modifier.isStatic(field.getModifiers()))continue;
                if(++inspected>128){value.put("_truncated",true);break;}
                try{Object item=field.get(owner);
                    if(item==null||item instanceof Number||item instanceof Boolean)value.put(field.getName(),item);
                    else if(item instanceof UUID||item instanceof Enum<?>)value.put(field.getName(),item.toString());
                    else if(item instanceof String text)value.put(field.getName(),text.length()>1024?text.substring(0,1024)+" [truncated]":text);
                }catch(IllegalAccessException error){value.put(field.getName()+"_read_error",error.toString());}
            }
            return value;
        }
        void option(EvolutionPolicy.Feature feature,boolean enabled){
            var view=EvolutionPolicyServer.snapshot(base.server);
            if(view.policy().enabled(feature)!=enabled)EvolutionPolicyServer.edit(base.server.createCommandSourceStack().withPermission(4),view.policy().revision(),feature,enabled);
        }
        void mining(boolean enabled){services().autonomousMining(enabled);base.data.setDirty();NativeNpcMiningAdmission.policyChanged(base.server);}

        void start()throws Exception{
            option(EvolutionPolicy.Feature.NPC_GROWTH,true);option(EvolutionPolicy.Feature.NPC_LOGISTICS,true);
            if(mode.equals("paused"))option(EvolutionPolicy.Feature.NPC_LOGISTICS,false);
            helper.getLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,base.server);
            guild=base.guilds.createGuild("Local learning "+UUID.randomUUID().toString().substring(0,8),UUID.randomUUID(),"Original NPC master");
            check(guild!=null&&guild.hunters.isEmpty()&&!guild.teams.isEmpty(),"An original native factory provides the guild and its existing empty team");
            base.createdGuilds.add(guild);guild.level=10;
            account=new SocietyGuildProfile(guild.id,"hg_local_learning_"+guild.id,GuildStrategy.ECONOMIC,1_000_000,90);
            account.targetRosterSize=5;base.data.putProfile(account);base.countries.registerGuild(guild.id,0);team=guild.teams.getFirst();
            for(int i=0;i<4;i++)team.memberIds.add(person("Native local miner "+i,LifeState.Career.GATE_MINER).hunterId);
            porter=person("Native local learning porter",LifeState.Career.PORTER).hunterId;
            mining(true);claim();workspace();
            report.put("guild",guild.id.toString());report.put("guild_owner",guild.ownerUUID.toString());report.put("team",team.id.toString());
            report.put("porter",porter.toString());report.put("actors",actors.stream().map(UUID::toString).toList());
            report.put("crew",team.memberIds.stream().map(UUID::toString).toList());report.put("initial_treasury",1_000_000);
            report.put("chest",List.of(chest.getX(),chest.getY(),chest.getZ()));write();
        }
        SocietyHunterProfile person(String name,LifeState.Career career){
            var p=new SocietyHunterProfile(UUID.randomUUID(),null,name,"E","Fighter");p.createdCycle=base.cycle();
            p.level=1;p.potential=50;p.awakeningPower=100;p.powerCeiling=200;
            HunterReputationManager.ensureNpcDossier(p);p.ambition=1;p.discipline=10;p.joinGuild(guild.id,base.cycle());
            HunterProgressionRules.recalculatePower(p);base.data.putHunterProfile(p);NativeSocietyGrowthBridge.enroll(p);
            var member=new GuildHunter(p.hunterId,p.name,p.rank,p.hunterClass);member.status="idle";guild.hunters.add(member);
            services().life().enroll(p.hunterId,career,LifeState.Specialty.GENERAL,"Local learning fixture",false,25,false,base.cycle(),0,0);
            base.countries.enroll(p.hunterId,false,"",base.fixtureOrigin.getX(),base.fixtureOrigin.getZ(),true,null,base.cycle());
            base.countries.observe(p.hunterId,guild.id,true,true,p.ambition,0);
            services().civic().observe(p.hunterId,false,p.name,0,p.rank,CivicState.LicenseStatus.ACTIVE,base.cycle());actors.add(p.hunterId);return p;
        }
        void claim(){
            claimedServices=services();claimedPorter=porter();
            Entity gate=base.gate();long before=balance();
            check(GateOperationsManager.claimForNpc(base.server,guild,account,gate),"Only the actual successful native paid NPC claim admits a batch");
            operation=base.data.getGateMiningOperation(gate.getUUID());
            var permission=((NativeNpcMiningCarrier)(Object)operation).hg$getNpcMining();
            check(operation.active&&operation.billingPlayerId==null&&operation.teamId.equals(team.id)
                            &&operation.crewIds.equals(team.memberIds)&&permission.session()!=null&&permission.session().active()
                            &&before-balance()==GateOperationsManager.claimCost(operation.gateRank),
                    "The exact original paid claim owns its current four-person team without a billing player");
            claimedSession=permission.session();
            claimTick=operation.claimedAtTick;paidBalance=balance();reserve=operation.reserve;
            initialExpenses=account.totalOperatingExpenses;initialMining=account.miningCrystals;
            initialWork=services().life().person(porter).workDays();
            check(operation.lastMineTick==claimTick&&operation.stored==0&&operation.sessionCrystals==0
                            &&reserve==GateOperationsManager.reserveForRank(operation.gateRank),"Fresh original claims contain finite reserve but no produced cargo");
            report.put("batch_"+batch,Map.of("gate",operation.gateId.toString(),"claim_tick",claimTick,"rank",operation.gateRank,
                    "balance_before_claim",before,"balance_after_claim",paidBalance,"initial_work",initialWork));
        }
        void workspace(){
            var level=base.server.overworld();var origin=base.fixtureOrigin;
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)for(int y=-1;y<=3;y++){
                boolean solid=y==-1||Math.abs(x)==5||Math.abs(z)==5;
                level.setBlockAndUpdate(origin.offset(x,y,z),solid?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
            }
            initialBody=(HunterEntity)SololevelingModEntities.HUNTER.get().create(level);
            check(initialBody!=null,"The real original porter body factory exists");
            initialBody.setPos(operation.x-1,operation.y,operation.z+1.5);initialBody.setNoAi(true);initialBody.setNoGravity(true);initialBody.setPersistenceRequired();
            var p=porter();p.presenceEntityId=initialBody.getUUID();p.presenceAnchored=true;p.presenceAmbient=false;
            p.presenceX=initialBody.getX();p.presenceY=initialBody.getY();p.presenceZ=initialBody.getZ();p.presenceLastSeenTick=now();p.presenceExpiresTick=0;
            HunterPresenceManager.syncIdentity(p,initialBody,now());check(level.addFreshEntity(initialBody),"The native body is registered under the actual original profile");
            for(int i=0;i<guild.storageItems.size();i++)GuildStorageManager.insert(base.server,guild,new ItemStack(Items.STONE,64));
            check(!guild.storageItems.isEmpty()&&guild.storageItems.stream().allMatch(s->s.is(Items.STONE)&&s.getCount()==64),"Only ordinary stone occupies original storage before real mining");
            chest=origin.offset(-3,0,1);level.setBlockAndUpdate(chest,Blocks.CHEST.defaultBlockState());
            check(level.getBlockEntity(chest) instanceof ChestBlockEntity,"A real saved chest owns later capacity inputs");
            base.data.setDirty();base.guilds.markDirty();
        }
        void later(){helper.runAfterDelay(1,()->{
            if(closed)return;
            try{if(tick()){report.put("status","passed");write();close();helper.succeed();}else later();}
            catch(Throwable failure){report.put("status","failed");report.put("failure",failure.toString());report.put("failure_tick",now());
                try{if(!report.containsKey("failure_live_observation"))report.put("failure_live_observation",liveObservation());}
                catch(Exception diagnostic){report.put("failure_observation_error",diagnostic.toString());failure.addSuppressed(diagnostic);}
                try{snapshot("failure-native");}
                catch(Exception diagnostic){report.put("failure_native_save_error",diagnostic.toString());failure.addSuppressed(diagnostic);}
                try{write();close();}catch(Exception close){failure.addSuppressed(close);}failure.printStackTrace();
                throw failure instanceof RuntimeException r?r:new IllegalStateException(failure);}
        });}
        boolean tick()throws Exception{
            if(!baselineSaved){
                boolean adopted=actors.stream().map(base.data::getHunterProfile).map(p->((NativeGrowthCarrier)(Object)p).hg$getGrowth())
                        .allMatch(s->s!=null&&s.evolution()!=null);
                if(!adopted){check(now()-claimTick<1_000,"The original bounded continuation pass adopts these registered settled actors before production");return false;}
                check(NativeSocietyGrowthBridge.evolutionGrowthActive(base.server,porter()),"Original NPC growth and native dynamic progression admit this existing actor");
                baseline=growth();baselineSaved=true;
                if(mode.equals("guards")){productionAt=now();return false;}
                snapshot("batch-"+batch+"-baseline");return false;
            }
            if(mode.equals("guards")){if(!presence())return false;guardControls();return true;}
            check(base.data.getGateMiningOperation(operation.gateId)==operation,
                    "The exact original operation remains current throughout collection and its terminal replay observation");
            if(deliveredAt<0){
                check(operation.billingPlayerId==null,
                        "Actual production and delivery remain unbilled; no real observer substitutes for an NPC payer");
            }else{
                var permission=((NativeNpcMiningCarrier)(Object)operation).hg$getNpcMining();
                check(permission!=null&&!permission.absent()&&!permission.quarantined()
                                &&claimedSession.closed(NativeNpcMiningSession.End.POLICY_CHANGED).equals(permission.session())
                                &&!services().autonomousMining()&&!operation.active&&operation.startCycle==-1&&operation.crewIds.isEmpty()
                                &&operation.stored==0&&operation.sessionCrystals==0&&operation.sessionAccidents==0
                                &&operation.lastMineTick==deliveredAt
                                &&(operation.billingPlayerId==null||operation.billingPlayerId.equals(guild.ownerUUID)),
                        "The original stopped session stays terminal; native guild-owner billing default cannot authorize renewed work or an observer payer");
            }
            if(productionAt<0){
                check(growth().equals(baseline),"Waiting and actual mining cannot grant a local delivery award");
                check(services().life().person(porter).workDays()==initialWork,"No idle or headless porter observation creates work");
                if(operation.reserve==reserve){
                    check(now()-claimTick<6_400,"The original native 6000-tick paid producer must reach output within its actual cadence");
                    check(operation.stored==0&&operation.sessionCrystals==0&&balance()==paidBalance&&operation.lastMineTick==claimTick,
                            "Before real output there is no stock, payment, clock reset or synthetic work");return false;
                }
                produced=reserve-operation.reserve;productionAt=now();
                check(produced>0&&produced<=64&&operation.stored==produced&&operation.sessionCrystals==produced
                                &&GuildStorageManager.countCrystals(base.server,guild,operation.gateRank)==0,
                        "Only original paid extraction supplies real overflow because original storage is full");
                long cost=GateOperationsManager.miningOperatingCost(operation.gateRank,4);
                check(now()-claimTick>=6000&&now()-claimTick<6400&&operation.lastMineTick==claimTick+6000
                                &&paidBalance-balance()==cost&&account.totalOperatingExpenses-initialExpenses==cost
                                &&account.miningCrystals-initialMining==produced,
                        "Exactly one real original interval spends native funds and produces the finite measured crystals");
                check(base.server.getPlayerList().getPlayers().isEmpty()&&porter().presenceEntityId==null
                                &&base.server.overworld().getEntity(initialBody.getUUID())==null,
                        "Actual production is headless; original presence has dematerialized the body without a fake or connected billing player");
                snapshot("batch-"+batch+"-extracted");return false;
            }
            if(consumerCycle<0){
                if(!presence())return false;
                var storage=(ChestBlockEntity)base.server.overworld().getBlockEntity(chest);
                check(!moved&&storage.getItem(0).isEmpty()&&guild.storageItems.getFirst().is(Items.STONE)
                                &&guild.storageItems.getFirst().getCount()==64,"The original stone capacity prerequisite remains in native custody");
                ItemStack stone=guild.storageItems.getFirst();guild.storageItems.set(0,ItemStack.EMPTY);storage.setItem(0,stone);storage.setChanged();base.guilds.markDirty();moved=true;
                long old=base.data.getSimulationCycle();base.data.nextSimulationCycle();base.data.setDirty();consumerCycle=base.data.getSimulationCycle();
                check(consumerCycle==old+1,"One disclosed original consumer-cycle prerequisite precedes the ordinary Life cursor");
                report.put("batch_"+batch+"_consumer_cycle",Map.of("before",old,"after",consumerCycle));return false;
            }
            check(balance()==paidBalance-GateOperationsManager.miningOperatingCost(operation.gateRank,4)
                            &&operation.reserve==reserve-produced&&(deliveredAt>=0||operation.lastMineTick==claimTick+6000),
                    "Collection cannot extract, charge, or advance another mining interval");
            int stored=GuildStorageManager.countCrystals(base.server,guild,operation.gateRank);
            check(stored+operation.stored==produced,"Original inventory plus original operation conserves the produced cargo");
            if(deliveredAt<0){
                if(operation.stored!=0){check(now()-productionAt<2_000,"The real native porter is reached by the original bounded Life cursor");return false;}
                check(stored==produced&&services().life().person(porter).workDays()==initialWork+1,
                        "Actual physical local collection commits exactly one original professional work checkpoint");
                completed=growth();var receipt=completed.evolution().localLogistics();
                check(receipt!=null&&receipt.hunter().equals(porter)&&receipt.guild().equals(guild.id)&&receipt.gate().equals(operation.gateId)
                                &&receipt.body().equals(porter().presenceEntityId)&&receipt.delivered()==produced
                                &&receipt.cycle()==consumerCycle&&receipt.previousWorkCycle()<consumerCycle,
                        "The canonical growth owner holds the exact original body, gate, cargo and work completion");
                boolean earn=!mode.equals("paused")||batch==2;
                var expected=earn?baseline.evolution().progress().award(Math.min(7,produced),baseline.evolution().efficiencyPermille()):baseline.evolution().progress();
                check(completed.evolution().progress().equals(expected)&&completed.trainingSessions()==baseline.trainingSessions()
                                &&completed.raids()==baseline.raids()&&completed.wins()==baseline.wins()
                                &&completed.growth().equals(baseline.growth())&&completed.evolution().talents()==baseline.evolution().talents(),
                        "Only one canonical original-curve award is possible; paused work consumes its receipt without XP or synthetic activity");
                deliveredAt=now();snapshot("batch-"+batch+"-delivered");
                mining(false);reopen();
                if(mode.equals("paused")&&batch==1)option(EvolutionPolicy.Feature.NPC_LOGISTICS,true);
                return false;
            }
            check(growth().equals(completed)&&services().life().person(porter).workDays()==initialWork+1,
                    "Actual file reopen and later ordinary ticks cannot replay the completed local work");
            ProfessionDutyService.observeDaily(base.server,base.data,porter,consumerCycle);
            check(growth().equals(completed)&&operation.stored==0,"An explicit duplicate original observer call cannot recreate a delivery");
            if(now()-deliveredAt<40)return false;
            snapshot("batch-"+batch+"-replayed");
            if(mode.equals("paused")&&batch==1){
                prepareSecondBatch();return false;
            }
            report.put("completed_batches",batch);return true;
        }

        boolean presence(){
            if(observer==null){
                observer=TestHunters.unawakened(helper);observers.add(observer.player.getUUID());observer.observeNativePresences();observer.observeNativePlayerTicks();
                observer.player.setGameMode(GameType.SURVIVAL);observer.player.connection.teleport(operation.x+.5,operation.y,operation.z+3.5,0,0);observer.acknowledgeNativeTeleports();
                check(!observer.player.getUUID().equals(guild.ownerUUID)&&!actors.contains(observer.player.getUUID()),"A genuinely connected unrelated observer is never a billing player or a worker");return false;
            }
            observer.acknowledgeNativeTeleports();check(now()-productionAt<400,"Original presence rematerializes this saved anchored porter within its native cadence");
            if(porter().presenceEntityId==null)return false;
            Entity entity=base.server.overworld().getEntity(porter().presenceEntityId);
            if(!(entity instanceof HunterEntity body))return false;
            check(body.isAlive()&&!body.isRemoved()&&HunterPresenceManager.profileFor(base.data,body)==porter()
                            &&body.distanceToSqr(base.server.overworld().getEntity(operation.gateId))<=16*16
                            &&body.hasLineOfSight(base.server.overworld().getEntity(operation.gateId))
                            &&base.server.getPlayerList().getPlayer(observer.player.getUUID())==observer.player
                            &&base.server.getConnection().getConnections().stream().anyMatch(c->c.getPacketListener()==observer.player.connection),
                    "The actual current body and canonical connected observer establish physical local work without inserting a replacement body");
            return true;
        }
        void prepareSecondBatch(){
            var inventory=(ChestBlockEntity)base.server.overworld().getBlockEntity(chest);
            var crystal=guild.storageItems.getFirst();
            check(GuildStorageManager.crystalRank(crystal)==operation.gateRank&&crystal.getCount()==produced
                            &&inventory.getItem(1).isEmpty()&&inventory.getItem(0).is(Items.STONE),"The first real crystals and original stone are available for the next capacity prerequisite");
            guild.storageItems.set(0,ItemStack.EMPTY);inventory.setItem(1,crystal);
            ItemStack stone=inventory.removeItemNoUpdate(0);guild.storageItems.set(0,stone);inventory.setChanged();base.guilds.markDirty();
            check(stone.getCount()==64&&GuildStorageManager.countCrystals(base.server,guild,operation.gateRank)==0,
                    "All first output moves into real chest custody; the same original stone restores full native storage without fabrication");
            observer.close();observer=null;
            batch=2;productionAt=-1;deliveredAt=-1;consumerCycle=-1;moved=false;baselineSaved=false;phase=0;
            mining(true);claim();
        }

        @SuppressWarnings("unchecked") void reopen()throws Exception{
            String name="batch-"+batch+"-delivered";Path saved=directory.resolve(name).resolve("data");
            var field=HunterSocietySavedData.class.getDeclaredField("FACTORY");field.setAccessible(true);
            var factory=(SavedData.Factory<HunterSocietySavedData>)field.get(null);
            var reader=new DimensionDataStorage(saved.toFile(),DataFixers.getDataFixer(),base.server.registryAccess());
            var reopened=reader.get(factory,"hunter_society");
            check(reopened!=null&&reopened.getSimulationCycle()==consumerCycle
                            &&((SocietyServicesCarrier)(Object)reopened).hg$getQuarantinedServices()==null,
                    "The actual original SavedData factory reopens the native file without replacing unreadable owners");
            var restored=reopened.getHunterProfile(porter);
            check(restored!=null&&completed.equals(((NativeGrowthCarrier)(Object)restored).hg$getGrowth()),
                    "Original native file reload retains the exact canonical XP and consumed local source");
            // Install only this original same-ID profile and its original Life snapshot.
            // Stop the actual old mining binding before replacing any original actor.
            base.data.putHunterProfile(restored);
            var loaded=((SocietyServicesCarrier)(Object)reopened).hg$getServices();
            // The delivered file predates the explicit stop. Preserve the stopped
            // live operation and restore only the original service/profile owners;
            // pausing the loaded policy cannot re-authorize that terminal session.
            ((SocietyServicesCarrier)(Object)base.data).hg$setServices(loaded);
            mining(false);
            base.data.setDirty();
            check(growth().equals(completed)&&services().life().person(porter).lastWorkCycle()==consumerCycle,
                    "Current native actor and professional-work owner both retain the file's replay checkpoint");
        }

        void guardControls()throws Exception{
            var holder=Class.forName("com.huntersandgates.immersion.NativeMiningWork$LocalWork");
            var begin=holder.getDeclaredMethod("begin",net.minecraft.server.MinecraftServer.class,HunterSocietySavedData.class,SocietyServicesState.class,
                    SocietyHunterProfile.class,HunterEntity.class,GuildData.class,GateMiningOperation.class,int.class,long.class);begin.setAccessible(true);
            var current=holder.getDeclaredMethod("current",boolean.class);current.setAccessible(true);
            var body=(HunterEntity)base.server.overworld().getEntity(porter().presenceEntityId);
            check(body!=null,"Guard controls use the real current native body before any positive work");
            var context=begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle());
            check(context!=null&&(boolean)current.invoke(context,false),"A real existing original context is initially current without a fabricated completion");
            var original=porter();var replacement=SocietyHunterProfile.load(original.save());base.data.putHunterProfile(replacement);
            check(!(boolean)current.invoke(context,false),"A same-ID replacement invalidates the observed exact original profile lease");
            base.data.putHunterProfile(original);
            check(!(boolean)current.invoke(context,false),"Restoring the original profile cannot revive an observed invalid local completion scope");
            context=begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle());
            check(context!=null,"A new synchronous original context is independent of the retired scope");
            var swapped=GateMiningOperation.load(operation.save());base.data.putGateMiningOperation(swapped);
            check(!(boolean)current.invoke(context,false),"A replacement original operation cannot borrow the old work scope");
            base.data.putGateMiningOperation(operation);check(!(boolean)current.invoke(context,false),"Restoring the operation does not revive its observed invalid scope");
            context=begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle());
            check(context!=null,"The exact original visible gate admits the physical lease before movement");
            var originalPosition=body.position();var gate=base.server.overworld().getEntity(operation.gateId);
            body.setPos(originalPosition.add(40,0,0));
            try{
                report.put("physical_range_control",Map.of("native_distance_squared",body.distanceToSqr(gate),"gate",gate.getUUID().toString()));write();
                check(body.distanceToSqr(gate)>16*16&&!(boolean)current.invoke(context,false),
                        "Actual native movement outside the original gate scanner range invalidates the current work scope");
            }finally{body.setPos(originalPosition);}
            check(!(boolean)current.invoke(context,false),"Restoring the same actual body's position cannot revive an observed invalid work scope");
            context=begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle());
            check(context!=null&&body.hasLineOfSight(gate),"A fresh current lease sees the original unobstructed gate after position restoration");
            var midpoint=BlockPos.containing(body.getEyePosition().lerp(gate.getEyePosition(),.5));
            var oldBlocks=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
                var pos=midpoint.offset(x,y,z);check(base.server.overworld().getBlockEntity(pos)==null,"The bounded obstruction control cannot replace an original container");
                oldBlocks.put(pos,base.server.overworld().getBlockState(pos));
            }
            try{
                oldBlocks.keySet().forEach(pos->base.server.overworld().setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState()));
                report.put("physical_sight_control",Map.of("native_line_of_sight",body.hasLineOfSight(gate),"blocks",oldBlocks.size()));write();
                check(!body.hasLineOfSight(gate)&&!(boolean)current.invoke(context,false),
                        "An actual bounded block obstruction denies the original gate measurement before any completion");
            }finally{oldBlocks.forEach((pos,state)->base.server.overworld().setBlockAndUpdate(pos,state));}
            check(body.hasLineOfSight(gate)&&!(boolean)current.invoke(context,false),
                    "Restoring actual sight cannot revive a scope that observed its physical gate become unavailable");
            context=begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle());
            check(context!=null,"A new lease sees the original body and account before the negative control");
            UUID originalBody=porter().presenceEntityId;porter().presenceEntityId=UUID.randomUUID();
            try{check(!(boolean)current.invoke(context,false),"Losing the original current body invalidates its local work scope");}
            finally{porter().presenceEntityId=originalBody;}
            check(!(boolean)current.invoke(context,false),"Restoring the body binding cannot revive an observed invalid lease");
            context=begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle());
            check(context!=null,"A new original lease does not inherit a previous denial");
            base.data.putProfile(SocietyGuildProfile.load(account.save()));
            try{check(!(boolean)current.invoke(context,false),"A same-ID replacement financial owner cannot authorize old local work");}
            finally{base.data.putProfile(account);}
            check(!(boolean)current.invoke(context,false),"Restoring the financial owner does not revive the denied lease");
            context=begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle());
            check(context!=null,"The actual current original guild member initially authorizes its own context");
            var originalMember=guild.getHunter(porter);int memberIndex=guild.hunters.indexOf(originalMember);
            check(memberIndex>=0,"The original member object belongs to this native guild");
            guild.hunters.set(memberIndex,new GuildHunter(porter,porter().name,porter().rank,porter().hunterClass));
            try{check(!(boolean)current.invoke(context,false),"A replaced native GuildHunter cannot borrow the old member's capability");}
            finally{guild.hunters.set(memberIndex,originalMember);}
            check(!(boolean)current.invoke(context,false),"Restoring the original native member cannot revive an invalidated lease");
            var carrier=(NativeGrowthCarrier)(Object)porter();var existing=carrier.hg$getGrowth();
            carrier.hg$setGrowth(null);
            try{check(begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle())==null
                            &&carrier.hg$getGrowth()==null,"Read-only local source admission cannot enroll an absent continuation");}
            finally{carrier.hg$setGrowth(existing);}
            var unreadable=new CompoundTag();unreadable.putInt("schema",Integer.MAX_VALUE);var exactRaw=unreadable.copy();
            carrier.hg$setQuarantinedGrowth(unreadable);
            try{check(begin.invoke(null,base.server,base.data,services(),porter(),body,guild,operation,0,base.cycle())==null
                            &&carrier.hg$getQuarantinedGrowth().equals(exactRaw)&&carrier.hg$getGrowth()==existing,
                    "An unknown original growth extension is preserved without enrollment, award or repair");}
            finally{carrier.hg$setQuarantinedGrowth(null);}
            var before=growth();long work=services().life().person(porter).workDays();
            check(NativeMiningWork.transferStored(base.server,base.data,guild,operation)==0&&growth().equals(before)
                            &&services().life().person(porter).workDays()==work,"The public helper cannot mint XP, cargo or a professional receipt from an empty original operation");
            report.put("guard_scope_disclosure","Reflection stages read-only private lease contexts for replacement negative controls only; no completion, cargo, work checkpoint or positive award is constructed.");
            report.put("profile_replacement_latched",true);report.put("operation_replacement_latched",true);report.put("public_helper_no_work",true);
            report.put("body_loss_latched",true);report.put("financial_owner_replacement_latched",true);report.put("native_member_replacement_latched",true);
            report.put("absent_growth_not_enrolled",true);report.put("unknown_growth_preserved",true);
            report.put("physical_range_loss_latched",true);report.put("physical_sight_loss_latched",true);
        }

        void snapshot(String name)throws Exception{
            base.data.setDirty();base.guilds.markDirty();base.server.saveEverything(false,true,true);IOUtilities.waitUntilIOWorkerComplete();
            Path destination=directory.resolve(name);Files.createDirectory(destination);var files=new LinkedHashMap<String,String>();
            Path world=base.server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            copy(world,world.resolve("level.dat"),destination,files);
            copy(world,ownerFile(base.data),destination,files);copy(world,ownerFile(base.guilds),destination,files);
            copy(world,world.resolve("data/huntersgates_evolution_policy.dat"),destination,files);
            var chunk=new ChunkPos(chest);String region="r."+chunk.getRegionX()+"."+chunk.getRegionZ()+".mca";
            copy(world,world.resolve("region").resolve(region),destination,files);
            copy(world,world.resolve("entities").resolve(region),destination,files);
            if(observer!=null)copy(world,world.resolve("playerdata").resolve(observer.player.getUUID()+".dat"),destination,files);
            var row=new LinkedHashMap<String,Object>();row.put("game_time",now());row.put("cycle",base.data.getSimulationCycle());
            row.put("gate",operation.gateId.toString());row.put("native_files",files);row.put("observer",observer==null?null:observer.player.getUUID().toString());
            row.put("body",porter().presenceEntityId==null?null:porter().presenceEntityId.toString());
            phases.put(name,row);write();
        }
        Path ownerFile(Object owner){
            var storage=(WorkshopDataStorageAccessor)(Object)base.server.overworld().getDataStorage();
            var names=storage.huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==owner).map(Map.Entry::getKey).toList();
            check(names.size()==1,"Exactly one original native SavedData file owns the live state");return storage.huntersgates$dataFile(names.getFirst()).toPath().toAbsolutePath().normalize();
        }
        void copy(Path world,Path source,Path destination,Map<String,String> files)throws Exception{
            check(Files.isRegularFile(source)&&source.startsWith(world),"The actual native save supplies the original owner file: "+source);
            String relative=world.relativize(source).toString().replace('\\','/');Path target=destination.resolve(relative);Files.createDirectories(target.getParent());
            Files.copy(source,target,StandardCopyOption.COPY_ATTRIBUTES);files.put(relative,HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(target))));
        }
        void write()throws Exception{
            var installed=NativeNpcMiningBytecode.installed();var billing=NativeNpcMiningBytecode.installedBilling();
            if(installed!=null)report.put("transform",Map.of("method",installed.method(),"before_sha256",installed.beforeSha256(),"after_sha256",installed.afterSha256(),"original_calls_sha256",installed.originalCallsSha256(),"patched_comparisons",installed.patchedComparisons()));
            if(billing!=null)report.put("billing_transform",Map.of("method",billing.method(),"before_sha256",billing.beforeSha256(),"after_sha256",billing.afterSha256(),"original_calls_sha256",billing.originalCallsSha256(),"guarded_defaults",billing.guardedDefaults()));
            Files.writeString(directory.resolve("result.json"),new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report)+"\n");
        }
        @Override public void close()throws Exception{
            if(closed)return;closed=true;ACTIVE.remove(this);
            try{mining(false);if(observer!=null)observer.close();
                if(porter!=null&&porter()!=null&&porter().presenceEntityId!=null){var body=base.server.overworld().getEntity(porter().presenceEntityId);if(body!=null)body.discard();}
                if(initialBody!=null)initialBody.discard();
                for(UUID id:actors)base.data.allHunterProfiles().removeIf(p->p.hunterId.equals(id));
                base.data.allPlayerProfiles().removeIf(p->observers.contains(p.playerId));
            }finally{
                previous.forEach(this::option);helper.getLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(mobs,base.server);base.close();
            }
        }
        void closeUnchecked(){try{close();}catch(Exception failure){throw new IllegalStateException(failure);}}
    }
}
