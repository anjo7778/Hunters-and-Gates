package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.transport.service.TransportState.*;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Controlled original street, one actual floor item and one door item. Three ordinary
 * JVMs retain future-index cargo, then a paid support receipt, then finish the same door.
 * No generated-world startup, crash-atomicity, upstream production or saved body claim. */
public final class NativeSocietyRepairRestartGameTests {
    private static final long NBT_BUDGET=768L*1024*1024;
    private static final int JOURNEY_TICKS=NativeSocietyMunicipalJourneyGameTests.JOURNEY_TICKS;
    private static Scenario active;
    private NativeSocietyRepairRestartGameTests() {}

    public static void start(MinecraftServer server)throws Exception {
        check(active==null&&server.isDedicatedServer()&&!(server instanceof GameTestServer),"One ordinary dedicated server owns this component");
        active=new Scenario(server);RepairRestartServer.observe(active::tick);
        if(!active.stage.equals("cargo")){active.resume();return;}
        var test=new TestFunction("repair_restart","huntersgates:repair_restart_checkpoint","huntersgates:empty",
                NativeFixtureReadiness.SETUP_TICK_BACKSTOP+NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+JOURNEY_TICKS+2,
                0,true,active::prepare);
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),server.overworld())
                .newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo value) {}
            @Override public void testPassed(GameTestInfo value,GameTestRunner owner){active.fail(new AssertionError("An unfinished cargo checkpoint is not a completed GameTest"));}
            @Override public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("No rerun may replace this native world"));}
        });
        runner.start();
    }

    private static final class Scenario {
        final MinecraftServer server;final ServerLevel level;final Path directory,world;
        final String stage,run;final long bootTime;
        final Map<String,Object> report=new LinkedHashMap<>();
        final List<Map<String,Object>> events=new ArrayList<>();
        final List<ServerPlayer> players=new ArrayList<>();final List<EmbeddedChannel> channels=new ArrayList<>();
        final Set<Long> chunks=new TreeSet<>();
        NativeSocietyMunicipalJourneyGameTests.Journey journey;
        CityLifeState state;CityLifeState.RepairJob job;CityLifeState.Civilian worker;CityLifeState.Business company;
        InfrastructureSavedData infrastructure;RoadConstructionSavedData roads;RoadConstructionPlan road;
        InfrastructurePlan.Facility source,civic;RoadVehicleRoute.Path path;
        BarrelBlockEntity originStock,worksiteStock;BlockPos lower,floor;
        BlockState originalLower,originalUpper,originalFloor;List<CityLifeState.RepairBlock> records;
        CompoundTag witness,baseline,roadProofs,cellsAtStop;
        Villager body;Vec3 previousPosition;UUID ticketId;
        long cycleWaitStarted=-1,journeyStarted=-1,workCycle=-1;
        long pickupTick=-1,bookedTick=-1,arrivalTick=-1,deliveryTick=-1,supportTick=-1,completionTick=-1;
        double walkedBefore,walked,largestStep;int roadSamples;
        boolean armed,stopping,finished;

        Scenario(MinecraftServer server)throws Exception {
            this.server=server;level=server.overworld();bootTime=level.getGameTime();
            directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage=System.getProperty("huntersgates.repairRestartStage","");run=System.getProperty("huntersgates.repairRestartRun","");UUID.fromString(run);
            check(List.of("cargo","support","complete").contains(stage),"An exact host stage is required");
            check(Files.readString(directory.resolve("repair-restart-run.marker")).trim().equals(run),"Same isolated host run marker");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world"),"Only this disposable component world is in scope");
            check(server.tickRateManager().tickrate()==20F,"The ordinary 20-TPS native clock is unchanged");
            report.put("schema",1);report.put("run",run);report.put("stage",stage);report.put("pid",ProcessHandle.current().pid());
            report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());report.put("started",Instant.now().toString());
            report.put("world",world.toString());report.put("native_seed",level.getSeed());report.put("boot_time",bootTime);report.put("tick_rate",20);
            report.put("scope","Authored original-template street; real walking and normal stop/reopen of finite recorded repair; no generated-world, crash or upstream-production claim");
            report.put("events",events);check(!Files.exists(directory.resolve(stage+"-result.json")),"A process cannot replace a prior result");
        }

        @SuppressWarnings("unchecked") void prepare(GameTestHelper helper) {
            try {
                check(!Files.exists(directory.resolve("cargo.nbt"))&&!Files.exists(directory.resolve("support.nbt")),"Fresh setup refuses prior custody evidence");
                journey=new NativeSocietyMunicipalJourneyGameTests.Journey(helper,true);
                state=journey.state;source=journey.source;civic=journey.civic;worker=journey.worker;company=journey.company;
                originStock=journey.sourceStock;worksiteStock=journey.destinationStock;road=journey.road;path=journey.path;
                chunks.addAll(journey.chunks);for(var viewer:journey.viewers)players.add(viewer.player);
                check(path.distance()==108,"The unchanged authored street retains its exact original 108-block route");
                infrastructure=journey.society.active.get(level);
                roads=(RoadConstructionSavedData)value(journey.activeRoads.get(level),"data");
                check(infrastructure!=null&&roads!=null,"Fresh fixture uses its exact original native owners");
                level.getDataStorage().set(InfrastructureSavedData.NAME,infrastructure);level.getDataStorage().set(RoadConstructionSavedData.NAME,roads);
                lower=new BlockPos(civic.footprint().minX()+14,civic.groundY()+1,civic.footprint().minZ()+2);floor=lower.below();
                originalLower=ModernFacilityTemplates.block(civic,lower.getX(),lower.getY(),lower.getZ());
                originalUpper=ModernFacilityTemplates.block(civic,lower.getX(),lower.getY()+1,lower.getZ());
                originalFloor=ModernFacilityTemplates.block(civic,floor.getX(),floor.getY(),floor.getZ());
                check(civic.municipalStructuralRepairPilot()&&originalLower.is(Blocks.IRON_DOOR)&&originalUpper.is(Blocks.IRON_DOOR)
                        &&originalFloor.is(Blocks.SMOOTH_QUARTZ)&&matches(level.getBlockState(lower),originalLower)
                        &&matches(level.getBlockState(lower.above()),originalUpper)&&level.getBlockState(floor).equals(originalFloor),
                        "Selected side doorway and its quartz floor are actual original cells; the other entrance columns remain untouched");
                NativeFixtureReadiness.run(helper,"repair_restart_original_street",
                        ()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)
                                &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server)&&journey.society.data.isWorldAgeInitialized(),
                        NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS+JOURNEY_TICKS+1,
                        ()->{try{prepareReady();}catch(Throwable failure){fail(failure);}},()->{},this::diagnostic);
                armed=true;report.put("setup","Six unchanged original templates and 108-block street; one finite supplier quartz and one finite worksite door; fresh-only initial worker publication");
            } catch(Throwable failure){fail(failure);}
        }

        void prepareReady()throws Exception {
            if(stopping||journeyStarted>=0)return;
            long now=level.getGameTime();
            if(job==null){
                check(state.repairs().isEmpty(),"No unrelated municipal job competes with this declared repair");
                CityReconstruction.observe(level,List.of(lower,lower.above(),floor));
                check(state.repairs().size()==1,"The original observer admits exactly one recorded public repair");
                job=state.repairs().iterator().next();records=job.blocks();journey.job=job;
                check(records.size()==3&&records.get(0).position().equals(position(lower))
                        &&records.get(1).position().equals(position(lower.above()))&&records.get(2).position().equals(position(floor)),
                        "Immutable original order is lower door, upper door, then its recorded support");
                check(level.setBlock(lower,Blocks.AIR.defaultBlockState(),18)&&level.setBlock(lower.above(),Blocks.AIR.defaultBlockState(),18)
                        &&level.setBlock(floor,Blocks.AIR.defaultBlockState(),18),"Fresh component damages only its three originally observed cells");
                cycleWaitStarted=now;
            }
            check(now-cycleWaitStarted<=NativeSocietyMunicipalJourneyGameTests.NATIVE_CYCLE_TICKS,"Original 24000-tick maturity wait cannot be extended");
            if(CityLifeService.cycle(server)<=job.observedCycle())return;
            journey.publish();journeyStarted=journey.started;workCycle=CityLifeService.cycle(server);body=journey.body;previousPosition=body.position();
            check(worker.gold()==0&&company.cash()>=CityLifeState.wage(worker.job()),"Original finite provider can pay the one ordinary engineer wage");
            baseline=new CompoundTag();baseline.putLong("money",money());baseline.putLong("treasury",state.publicBalance(0));
            baseline.putLong("supplier_value",supplierValue());baseline.putLong("stock_value",stockValue());baseline.putLong("sales",company.totalSales());
            baseline.putLong("worker_gold",worker.gold());baseline.putLong("wages",company.totalWages());baseline.putLong("last_paid_cycle",number(worker,"lastPaidCycle"));
            baseline.putLong("wage",CityLifeState.wage(worker.job()));baseline.putLong("transport_settlement",settledFares());
            baseline.putLong("external_inflow",state.externalInflow());baseline.putLong("external_outflow",state.externalOutflow());
            baseline.putLong("journey_started",journeyStarted);baseline.putLong("work_cycle",workCycle);baseline.putLong("cycle_wait_started",cycleWaitStarted);
            baseline.putLong("observed_cycle",job.observedCycle());baseline.putString("plan",infrastructure.plan().fingerprint());
            baseline.putString("road",road.fingerprint());baseline.putString("route",path.fingerprint());baseline.putLong("route_distance",path.distance());
            baseline.putUUID("job",job.id());baseline.putUUID("worker",worker.id());baseline.putString("source",source.id());baseline.putString("civic",civic.id());
            baseline.putInt("lower_x",lower.getX());baseline.putInt("lower_y",lower.getY());baseline.putInt("lower_z",lower.getZ());
            event("published");
        }

        @SuppressWarnings("unchecked") void resume()throws Exception {
            String prior=stage.equals("support")?"cargo":"support";witness=read(directory.resolve(prior+".nbt"));
            check(witness.getString("run").equals(run)&&witness.getString("stage").equals(prior)&&level.getSeed()==witness.getLong("seed")
                    &&bootTime==witness.getLong("saved_time"),"Same native seed, world and saved clock reopen normally");
            var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
            check(carrier.hg$getQuarantinedServices()==null&&carrier.hg$getServices()!=null&&services().equals(witness.getCompound("services")),
                    "Native Society loads the exact job, future cargo or paid support, worker, ticket and account envelope before activation");
            baseline=witness.getCompound("baseline").copy();state=carrier.hg$getServices().cityLife();
            job=state.repairs().stream().filter(j->j.id().equals(baseline.getUUID("job"))).findFirst().orElseThrow();records=job.blocks();
            worker=state.civilian(baseline.getUUID("worker"));check(worker!=null,"The original biography is loaded, not constructed");
            var infraFactory=new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
            var roadFactory=new SavedData.Factory<RoadConstructionSavedData>(RoadConstructionSavedData::unreadableFile,RoadConstructionSavedData::load,null);
            infrastructure=level.getDataStorage().get(infraFactory,InfrastructureSavedData.NAME);roads=level.getDataStorage().get(roadFactory,RoadConstructionSavedData.NAME);
            check(infrastructure!=null&&infrastructure.healthy()&&roads!=null&&roads.healthy()
                    &&infrastructure.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("infrastructure"))
                    &&roads.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("roads")),"Exact native completed facility and road ledgers load without a new survey");
            check(infrastructure.plan().fingerprint().equals(baseline.getString("plan"))&&roads.snapshot().fingerprint().equals(baseline.getString("road")),"Original saved geometry identities are unchanged");
            source=infrastructure.plan().facility(baseline.getString("source")).orElseThrow();civic=infrastructure.plan().facility(baseline.getString("civic")).orElseThrow();company=state.business(source.id());
            lower=new BlockPos(baseline.getInt("lower_x"),baseline.getInt("lower_y"),baseline.getInt("lower_z"));floor=lower.below();
            originalLower=ModernFacilityTemplates.block(civic,lower.getX(),lower.getY(),lower.getZ());originalUpper=ModernFacilityTemplates.block(civic,lower.getX(),lower.getY()+1,lower.getZ());
            originalFloor=ModernFacilityTemplates.block(civic,floor.getX(),floor.getY(),floor.getZ());
            var forced=new TreeSet<Long>();for(long key:witness.getLongArray("chunks")){chunks.add(key);check(level.getForcedChunks().contains(key),"Resume creates no new fixture chunk ticket");level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));}
            for(long key:level.getForcedChunks())forced.add(key);
            check(forced.equals(longSet(witness.getLongArray("all_forced_chunks"))),"Exact original forced-ticket owner reopens unchanged");
            roadProofs=witness.getCompound("road_chunk_proofs");verifyProofs();
            originStock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));worksiteStock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(civic));
            check(originStock!=null&&worksiteStock!=null&&originStock.saveWithFullMetadata(level.registryAccess()).equals(witness.getCompound("source_barrel"))
                    &&worksiteStock.saveWithFullMetadata(level.registryAccess()).equals(witness.getCompound("worksite_barrel")),"Both native barrels reload exactly from actual saved chunks");
            check(cells().equals(witness.getCompound("cells")),"Actual loaded lower, upper and floor cells match the saved cut");
            journeyStarted=baseline.getLong("journey_started");workCycle=baseline.getLong("work_cycle");cycleWaitStarted=baseline.getLong("cycle_wait_started");
            ticketId=witness.getUUID("ticket");pickupTick=witness.getLong("pickup_tick");bookedTick=witness.getLong("booked_tick");arrivalTick=witness.getLong("arrival_tick");
            deliveryTick=witness.getLong("delivery_tick");supportTick=witness.getLong("support_tick");completionTick=witness.getLong("completion_tick");
            walkedBefore=witness.getDouble("walked");largestStep=witness.getDouble("largest_step");roadSamples=witness.getInt("road_samples");
            check(worker.position().equals(new CityLifeState.Position(witness.getInt("worker_x"),witness.getInt("worker_y"),witness.getInt("worker_z")))
                    &&number(worker,"lastPaidCycle")==witness.getLong("last_paid_cycle"),"Saved logical position and original wage cycle load exactly");
            check(level.getEntity(worker.id())==null,"Transient civilian view is absent; resume injects no entity or position");
            for(var raw:witness.getList("players",Tag.TAG_COMPOUND))loadPlayer((CompoundTag)raw);
            check(money()==baseline.getLong("money"),"Original native monetary custodians conserve all loaded money");
            assertBoundary(prior);report.put("initial_state",snapshot());report.put("initial_native_cells",cellRows());
            // Pure views of the actual loaded snapshots only. No writer, terrain survey,
            // facility registration, inventory operation, completion or new chunk ticket.
            var activeField=InfrastructureServer.class.getDeclaredField("ACTIVE");activeField.setAccessible(true);
            var active=(Map<ServerLevel,InfrastructureSavedData>)activeField.get(null);check(active.get(level)==null||active.get(level)==infrastructure,"No foreign infrastructure owner is replaced");
            RoadConstructionPlan.validate(roads.snapshot());var planConstructor=RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class);planConstructor.setAccessible(true);
            road=planConstructor.newInstance(roads.snapshot());
            var roadField=RoadConstructionServer.class.getDeclaredField("ACTIVE");roadField.setAccessible(true);var activeRoads=(Map<ServerLevel,Object>)roadField.get(null);
            check(activeRoads.get(level)==null,"A controlled resume cannot replace an existing physical-road owner");
            var activeConstructor=Class.forName(RoadConstructionServer.class.getName()+"$Active").getDeclaredConstructor(RoadConstructionPlan.class,RoadConstructionSavedData.class,RoadConstructionServer.Diagnostics.class,RoadSurfacePalette.class);
            activeConstructor.setAccessible(true);active.put(level,infrastructure);
            activeRoads.put(level,activeConstructor.newInstance(road,roads,new RoadConstructionServer.Diagnostics(false,0,0),RoadSurfacePalette.legacy()));
            var ticket=TransportService.trip(server,ticketId);var route=ticket==null?null:TransportService.state(server).route(ticket.currentRoute());
            path=route==null?null:TransportService.roadPath(level,route);
            check(path!=null&&path.fingerprint().equals(baseline.getString("route"))&&path.distance()==baseline.getLong("route_distance")
                    &&RoadConstructionServer.isReady(level,path.points()),"Exact saved road path is active before original walking; the direct-path fallback cannot qualify");
            check(services().equals(witness.getCompound("services")),"Read-only validation and view attachment do not hydrate or modify saved gameplay state");
            report.put("previous_witness_sha256",sha(directory.resolve(prior+".nbt")));report.put("exact_saved_services_loaded",true);
            report.put("exact_saved_infrastructure_loaded",true);report.put("exact_saved_road_view_loaded",true);report.put("exact_native_barrels_loaded",true);
            report.put("exact_native_cells_loaded",true);report.put("native_playerdata_loaded",true);report.put("original_body_absent",true);
            report.put("same_logical_worker",worker.id());report.put("original_forced_chunks_loaded",true);armed=true;
        }

        void tick() {
            if(!armed||stopping||journeyStarted<0)return;
            try {
                long now=level.getGameTime();check(server.tickRateManager().tickrate()==20F&&now-journeyStarted<JOURNEY_TICKS&&CityLifeService.cycle(server)==workCycle,
                        "Both restarts share the original 2400 actual journey ticks and original Society cycle");
                check(state==SocietyServices.state(server).cityLife()&&state.repairs().contains(job)&&job.blocks().equals(records)
                        &&job.id().equals(baseline.getUUID("job"))&&worker.id().equals(baseline.getUUID("worker"))&&job.observedCycle()==baseline.getLong("observed_cycle"),
                        "One original saved job, immutable records, worker and mature cycle remain authoritative");
                var entity=level.getEntity(worker.id());
                if(entity==null){check(body==null,"An observed native worker cannot disappear during this bounded component");assertMaterials();assertMoney();return;}
                check(entity instanceof Villager,"The original worker has an ordinary native civilian view");var current=(Villager)entity;
                check(current.isAlive()&&!current.isRemoved()&&!current.isNoAi()&&!current.isNoGravity()&&!current.isPassenger(),"No fixture movement override, surrogate or passenger performs repair");
                if(body==null){body=current;previousPosition=body.position();report.put("normal_view_materialized_tick",now);}
                check(body==current&&body.getUUID().equals(worker.id()),"Only the original logical UUID materializes in this process");
                double movement=body.position().distanceTo(previousPosition);walked+=movement;largestStep=Math.max(largestStep,movement);
                check(movement<=1.5,"Every observed running-process step obeys the unchanged native movement bound");
                var cargo=job.repairCargo();
                if(cargo!=null){check(cargo.carrier().equals(worker.id())&&cargo.supplier().equals(source.id())&&cargo.cursor()==2
                        &&cargo.item().equals("minecraft:smooth_quartz")&&job.supportIndex()==2&&job.cursor()==0,"One actual removed item retains the exact future original index");
                    if(pickupTick<0){pickupTick=now;event("pickup");}}
                if(ticketId==null&&worker.trip()!=null){check(pickupTick>=0,"Native booking follows actual pickup");ticketId=worker.trip();bookedTick=now;event("booked");}
                if(ticketId!=null)observeTicket(now);
                if(pickupTick>=0&&cargo==null&&deliveryTick<0){
                    check(arrivalTick>=0&&worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(civic.id())
                            &&count(worksiteStock,Items.SMOOTH_QUARTZ)==1&&job.paidAhead().isEmpty(),"Actual destination barrel receives the unpaid carried floor once before work");
                    deliveryTick=now;event("delivered");
                }
                if(job.paidAhead().contains(2)&&supportTick<0){check(deliveryTick>=0&&now>deliveryTick,"Support work follows its physical barrel delivery");supportTick=now;event("support_paid");}
                if(job.complete()&&completionTick<0){check(supportTick>=0&&now>supportTick,"Original door resumes on a later ordinary pass");completionTick=now;event("door_paid");}
                assertMaterials();assertMoney();
                previousPosition=body.position();
                if(stage.equals("cargo")&&ticketId!=null&&job.repairCargo()!=null&&roadSamples>=2&&TransportService.trip(server,ticketId).elapsed()>0){assertBoundary("cargo");stop();}
                else if(stage.equals("support")&&supportTick>=0){assertBoundary("support");stop();}
                else if(stage.equals("complete")&&job.complete()){assertBoundary("complete");stop();}
            }catch(Throwable failure){fail(failure);}
        }

        void observeTicket(long now) {
            var ticket=TransportService.trip(server,ticketId);check(ticket!=null&&ticket.actor().kind()==ActorKind.CIVILIAN&&ticket.actor().id().equals(worker.id())
                    &&ticket.origin().equals(source.id())&&ticket.destination().equals(civic.id())&&ticket.routes().size()==1&&ticket.paid()==0&&ticket.refundable()==0,
                    "Original zero-fare walking ticket retains its identity, endpoints and account custody");
            var route=TransportService.state(server).route(ticket.currentRoute());var actual=route==null?null:TransportService.roadPath(level,route);
            check(route!=null&&route.mode()==Mode.WALK&&route.status()==ServiceStatus.READY&&actual!=null&&actual.fingerprint().equals(baseline.getString("route"))
                    &&actual.distance()==baseline.getLong("route_distance")&&RoadConstructionServer.isReady(level,actual.points()),"Original verified physical route remains the actual walking authority");
            if(!ticket.terminal()){
                check(ticketId.equals(worker.trip())&&worker.location().equals(source.id())&&worker.destination().equals(civic.id())&&job.repairCargo()!=null
                        &&!CityLifeService.mayAdvanceOffscreen(server,ticketId),"Native observers hold abstract completion while the actual carrier walks");
                if(road.surface(body.getBlockX(),body.getBlockZ()).isPresent())roadSamples++;
            }else if(arrivalTick<0){
                check(ticket.status()==Status.ARRIVED&&now>bookedTick&&Math.min(body.position().distanceToSqr(Vec3.atBottomCenterOf(civic.entrance())),
                        previousPosition.distanceToSqr(Vec3.atBottomCenterOf(civic.entrance())))<=16&&walkedBefore+walked>32&&roadSamples>10,
                        "Actual native arrival follows the preserved road journey and entrance attendance");
                arrivalTick=now;event("arrived");
            }else check(ticket.status()==Status.ARRIVED,"The original finished ticket cannot be replaced or cancelled");
        }

        void assertMaterials() {
            check(originStock.getItem(4).is(Items.GOLD_INGOT)&&originStock.getItem(4).getCount()==5,"Unrelated finite native stock survives every tick and restart");
            int cargo=job.repairCargo()==null?0:1;boolean floorPresent=level.getBlockState(floor).equals(originalFloor);
            boolean doorPresent=matches(level.getBlockState(lower),originalLower)&&matches(level.getBlockState(lower.above()),originalUpper);
            check(floorPresent||level.getBlockState(floor).isAir(),"A foreign supporting fragment cannot qualify");
            check(doorPresent||level.getBlockState(lower).isAir()&&level.getBlockState(lower.above()).isAir(),"A partial or foreign door cannot qualify");
            check(count(originStock,Items.SMOOTH_QUARTZ)+count(worksiteStock,Items.SMOOTH_QUARTZ)+cargo+(floorPresent?1:0)==1
                    &&count(originStock,Items.IRON_DOOR)+count(worksiteStock,Items.IRON_DOOR)+(doorPresent?1:0)==1,
                    "Exactly one original quartz input and one door input remain in inventory, custody or actual installed units");
            check(stockContents(originStock).entrySet().stream().allMatch(e->Set.of("minecraft:gold_ingot","minecraft:smooth_quartz").contains(e.getKey()))
                    &&stockContents(worksiteStock).entrySet().stream().allMatch(e->Set.of("minecraft:iron_door","minecraft:smooth_quartz").contains(e.getKey())),
                    "No undeclared fixture material enters either native repair barrel");
        }

        void assertMoney() {
            long delivery=deliveryTick<0?0:12,fees=(supportTick<0?0:1)+(completionTick<0?0:1);
            long settled=settledFares()-baseline.getLong("transport_settlement");
            check(money()==baseline.getLong("money"),"Original city, native wallets, guilds, Commerce and transport custodians conserve joined money");
            check(state.publicBalance(0)==baseline.getLong("treasury")+stockValue()-baseline.getLong("stock_value")-delivery-fees+settled
                    &&supplierValue()==baseline.getLong("supplier_value")+delivery+fees&&company.totalSales()==baseline.getLong("sales")+delivery,
                    "Only one delivered quartz and the two original work fees settle, separately from actual funded stock and settled fares");
            check(state.externalInflow()==baseline.getLong("external_inflow")+settled&&state.externalOutflow()==baseline.getLong("external_outflow"),"No unexplained external account normalization qualifies");
            long wage=supportTick<0?0:baseline.getLong("wage");
            check(worker.gold()==baseline.getLong("worker_gold")+wage&&company.totalWages()==baseline.getLong("wages")+wage
                    &&numberUnchecked(worker,"lastPaidCycle")== (supportTick<0?baseline.getLong("last_paid_cycle"):workCycle),
                    "The actual completed floor pays one original daily wage; reopening or completing the door cannot replay it");
        }

        void assertBoundary(String cut) {
            boolean cargo=cut.equals("cargo"),complete=cut.equals("complete");
            check(job.work()==CityLifeState.RepairWork.RESTORE_BLOCK&&job.blocks().size()==3&&job.cursor()==(complete?3:0)
                    &&job.restored()==(complete?2:0)&&job.supportIndex()==(cargo?2:-1)
                    &&job.paidAhead().equals(cut.equals("support")?Set.of(2):Set.of())&&(job.repairCargo()!=null)==cargo,
                    "Exact original prefix, future cargo and paid-ahead boundary: "+cut);
            check((complete?job.repairWorker()==null:worker.id().equals(job.repairWorker()))&&ticketId!=null,"Original assigned engineer is released only after actual completion");
            check(count(originStock,Items.SMOOTH_QUARTZ)==0&&count(worksiteStock,Items.SMOOTH_QUARTZ)==0&&count(worksiteStock,Items.IRON_DOOR)==(complete?0:1),"Exact stopped native inventory boundary");
            var ticket=TransportService.trip(server,ticketId);check(ticket!=null&&(cargo?!ticket.terminal():ticket.status()==Status.ARRIVED),"Original ticket custody has the expected native status");
            check(cargo?worker.trip()!=null&&worker.trip().equals(ticketId):worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(civic.id()),"Original logical arrival remains consistent with the saved work");
            if(!cargo)check(level.getBlockState(floor).equals(originalFloor),"Paid native floor is present before and after the next door");
            if(complete)check(matches(level.getBlockState(lower),originalLower)&&matches(level.getBlockState(lower.above()),originalUpper),"Both original door halves physically exist");
            else check(level.getBlockState(lower).isAir()&&level.getBlockState(lower.above()).isAir(),"An unfinished checkpoint cannot pre-complete the door");
            assertMaterials();assertMoney();
        }

        void stop()throws Exception {
            stopping=true;roadProofs=new CompoundTag();
            for(long key:chunks){var chunk=level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));if(chunk.hasData(RoadConstructionServer.CHUNK_PROOF))roadProofs.putString(Long.toString(key),chunk.getData(RoadConstructionServer.CHUNK_PROOF));}
            cellsAtStop=cells();for(var player:players)playerStorage(server).save(player);
            report.put("stopped_state",snapshot());report.put("native_cells",cellRows());
            report.put("original_records",records.stream().map(r->Map.of("position",List.of(r.position().x(),r.position().y(),r.position().z()),"block",r.block(),"properties",r.properties())).toList());
            report.put("road_proof_count",roadProofs.getAllKeys().size());report.put("retained_chunks",chunks.size());
            report.put("players",players.stream().map(p->p.getUUID().toString()).sorted().toList());
            report.put("source_barrel_position",List.of(originStock.getBlockPos().getX(),originStock.getBlockPos().getY(),originStock.getBlockPos().getZ()));
            report.put("worksite_barrel_position",List.of(worksiteStock.getBlockPos().getX(),worksiteStock.getBlockPos().getY(),worksiteStock.getBlockPos().getZ()));
            // No fixture close/success callback runs: it would restore old Society/road
            // owners and erase the job before native shutdown could save it.
            NativeStopEvidence.observe(server,()->{try{finishSaved();}catch(Throwable failure){fail(failure);}});server.halt(false);
        }

        void finishSaved()throws Exception {
            check(state==SocietyServices.state(server).cityLife()&&state.repairs().contains(job)&&snapshot().equals(report.get("stopped_state")),"No trailing shutdown step changes the exact custody, payment or clock cut");
            check(read(world.resolve("level.dat")).getCompound("Data").getLong("Time")==level.getGameTime(),"Native level.dat owns the actual stopping clock");
            var nativeServices=read(ownerFile(societyName())).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            check(nativeServices.equals(services()),"Actual native Society file saves the complete service envelope including repair and ticket");
            check(read(ownerFile(InfrastructureSavedData.NAME)).getCompound("data").equals(infrastructure.save(new CompoundTag(),level.registryAccess()))
                    &&read(ownerFile(RoadConstructionSavedData.NAME)).getCompound("data").equals(roads.save(new CompoundTag(),level.registryAccess())),"Native DataStorage saves the exact existing infrastructure and roads");
            var tag=new CompoundTag();tag.putString("run",run);tag.putString("stage",stage);tag.putLong("seed",level.getSeed());tag.putLong("saved_time",level.getGameTime());
            tag.put("baseline",baseline.copy());tag.put("services",nativeServices.copy());tag.put("infrastructure",infrastructure.save(new CompoundTag(),level.registryAccess()));tag.put("roads",roads.save(new CompoundTag(),level.registryAccess()));
            tag.putUUID("ticket",ticketId);tag.putInt("worker_x",worker.position().x());tag.putInt("worker_y",worker.position().y());tag.putInt("worker_z",worker.position().z());tag.putLong("last_paid_cycle",number(worker,"lastPaidCycle"));
            tag.putLong("pickup_tick",pickupTick);tag.putLong("booked_tick",bookedTick);tag.putLong("arrival_tick",arrivalTick);tag.putLong("delivery_tick",deliveryTick);tag.putLong("support_tick",supportTick);tag.putLong("completion_tick",completionTick);
            tag.putDouble("walked",walkedBefore+walked);tag.putDouble("largest_step",largestStep);tag.putInt("road_samples",roadSamples);
            tag.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());var forced=new TreeSet<Long>();for(long key:level.getForcedChunks())forced.add(key);tag.putLongArray("all_forced_chunks",forced.stream().mapToLong(Long::longValue).toArray());
            tag.put("road_chunk_proofs",roadProofs.copy());tag.put("source_barrel",originStock.saveWithFullMetadata(level.registryAccess()));tag.put("worksite_barrel",worksiteStock.saveWithFullMetadata(level.registryAccess()));tag.put("cells",cellsAtStop.copy());
            var viewers=new ListTag();for(var player:players){var row=new CompoundTag();row.putUUID("id",player.getUUID());row.putString("name",player.getGameProfile().getName());row.putLong("gold",PlayerGuildFunds.balance(player));viewers.add(row);}tag.put("players",viewers);
            writeNbt(directory.resolve(stage+".nbt"),tag);
            report.put("status",stage.equals("complete")?"passed":stage+"_saved");report.put("native_stop_returned",true);report.put("witness_sha256",sha(directory.resolve(stage+".nbt")));
            report.put("saved_time",level.getGameTime());report.put("state",snapshot());report.put("owner_sha256",ownerHashes());report.put("finished",Instant.now().toString());writeReport();finished=true;
        }

        Map<String,Object> snapshot() {
            var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("job",job.id());row.put("worker",worker.id());row.put("ticket",ticketId);
            row.put("cursor",job.cursor());row.put("restored",job.restored());row.put("support_index",job.supportIndex());row.put("paid_ahead",job.paidAhead().stream().sorted().toList());
            row.put("cargo",job.repairCargo()==null?0:1);row.put("cargo_item",job.repairCargo()==null?"":job.repairCargo().item());row.put("cargo_index",job.repairCargo()==null?-1:job.repairCargo().cursor());
            row.put("repair_worker",job.repairWorker()==null?"":job.repairWorker().toString());row.put("money",money());row.put("treasury",state.publicBalance(0));row.put("supplier_value",supplierValue());row.put("stock_value",stockValue());
            row.put("sales",company.totalSales());row.put("worker_gold",worker.gold());row.put("wages",company.totalWages());row.put("last_paid_cycle",numberUnchecked(worker,"lastPaidCycle"));row.put("transport_settlement",settledFares());
            row.put("external_inflow",state.externalInflow());row.put("external_outflow",state.externalOutflow());row.put("source_quartz",count(originStock,Items.SMOOTH_QUARTZ));row.put("worksite_quartz",count(worksiteStock,Items.SMOOTH_QUARTZ));
            row.put("source_doors",count(originStock,Items.IRON_DOOR));row.put("worksite_doors",count(worksiteStock,Items.IRON_DOOR));row.put("source_gold_ingots",count(originStock,Items.GOLD_INGOT));
            row.put("journey_started",journeyStarted);row.put("work_cycle",workCycle);row.put("observed_cycle",job.observedCycle());row.put("cycle_wait_started",cycleWaitStarted);
            row.put("pickup_tick",pickupTick);row.put("booked_tick",bookedTick);row.put("arrival_tick",arrivalTick);row.put("delivery_tick",deliveryTick);row.put("support_tick",supportTick);row.put("completion_tick",completionTick);
            row.put("walked",walkedBefore+walked);row.put("process_walked",walked);row.put("largest_step",largestStep);row.put("road_samples",roadSamples);
            if(baseline!=null){row.put("baseline",Map.ofEntries(Map.entry("money",baseline.getLong("money")),Map.entry("treasury",baseline.getLong("treasury")),Map.entry("supplier_value",baseline.getLong("supplier_value")),Map.entry("stock_value",baseline.getLong("stock_value")),
                    Map.entry("sales",baseline.getLong("sales")),Map.entry("worker_gold",baseline.getLong("worker_gold")),Map.entry("wages",baseline.getLong("wages")),Map.entry("last_paid_cycle",baseline.getLong("last_paid_cycle")),Map.entry("wage",baseline.getLong("wage")),
                    Map.entry("transport_settlement",baseline.getLong("transport_settlement")),Map.entry("external_inflow",baseline.getLong("external_inflow")),Map.entry("external_outflow",baseline.getLong("external_outflow"))));
                row.put("plan",baseline.getString("plan"));row.put("road",baseline.getString("road"));row.put("route",baseline.getString("route"));row.put("route_distance",baseline.getLong("route_distance"));}
            return row;
        }

        void event(String name){var row=snapshot();row.put("event",name);events.add(row);check(events.size()<=7,"Bounded original transitions only");}
        List<Map<String,Object>> cellRows(){var rows=new ArrayList<Map<String,Object>>();for(var pos:List.of(lower,lower.above(),floor)){var block=level.getBlockState(pos);var properties=new TreeMap<String,String>();block.getValues().forEach((key,value)->properties.put(key.getName(),propertyValue(key,value)));rows.add(Map.of("position",List.of(pos.getX(),pos.getY(),pos.getZ()),"block",BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString(),"properties",properties));}return rows;}
        CompoundTag cells(){var tag=new CompoundTag();for(var entry:Map.of("lower",lower,"upper",lower.above(),"floor",floor).entrySet())tag.putString(entry.getKey(),level.getBlockState(entry.getValue()).toString());return tag;}
        void verifyProofs(){for(String id:roadProofs.getAllKeys()){long key=Long.parseLong(id);check(chunks.contains(key),"Saved road proof belongs to retained fixture chunks");var chunk=level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));check(chunk.hasData(RoadConstructionServer.CHUNK_PROOF)&&chunk.getData(RoadConstructionServer.CHUNK_PROOF).equals(roadProofs.getString(id))&&roadProofs.getString(id).equals(baseline.getString("road")),"Actual native chunk retains its original physical road proof");}}
        @SuppressWarnings("unchecked") void loadPlayer(CompoundTag saved)throws Exception {
            var profile=new GameProfile(saved.getUUID("id"),saved.getString("name"));var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);var player=new ServerPlayer(server,level,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);
            channels.add(new EmbeddedChannel(connection));NetworkRegistry.configureMockConnection(connection);player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
            check(server.getPlayerList().load(player).isPresent()&&PlayerGuildFunds.balance(player)==saved.getLong("gold")&&!player.isSpectator()&&!player.isCreative(),"Same native playerdata, survival observer and wallet reload without assignments");
            level.addNewPlayer(player);var field=PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);var accounts=(Map<UUID,ServerPlayer>)field.get(server.getPlayerList());check(accounts.putIfAbsent(player.getUUID(),player)==null,"One actual saved viewer reconnects once");players.add(player);
        }
        CompoundTag services(){var tag=new CompoundTag();SocietyServicesStorage.write((SocietyServicesCarrier)(Object)SocietyServices.nativeData(server),tag);return tag.getCompound(SocietyServicesStorage.TAG_KEY);}
        String societyName(){var data=SocietyServices.nativeData(server);var names=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==data).map(Map.Entry::getKey).toList();check(names.size()==1,"One original native Society file");return names.getFirst();}
        Path ownerFile(String name){return ((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$dataFile(name).toPath();}
        Map<String,String> ownerHashes()throws Exception {
            var paths=new TreeSet<Path>();paths.add(world.resolve("level.dat"));paths.add(ownerFile(societyName()));paths.add(ownerFile(InfrastructureSavedData.NAME));paths.add(ownerFile(RoadConstructionSavedData.NAME));
            // Hash every actual native SavedData file, including forced chunk tickets,
            // guilds and original account owners; no source or synthetic substitute.
            try(var files=Files.list(world.resolve("data"))){files.filter(p->p.getFileName().toString().endsWith(".dat")).forEach(paths::add);}
            for(var player:players)paths.add(world.resolve("playerdata").resolve(player.getUUID()+".dat"));
            for(long key:chunks){var p=new ChunkPos(key);var region=world.resolve("region").resolve("r."+p.getRegionX()+"."+p.getRegionZ()+".mca");paths.add(region);var entities=world.resolve("entities").resolve(region.getFileName());if(Files.isRegularFile(entities))paths.add(entities);}
            check(paths.size()<=1024,"Bounded original native owner manifest");var hashes=new TreeMap<String,String>();for(var path:paths)hashes.put(world.relativize(path.toAbsolutePath().normalize()).toString().replace('\\','/'),sha(path));return hashes;
        }
        long money(){
            long total=state.totalGold();var data=SocietyServices.nativeData(server);var ids=new HashSet<UUID>();
            for(var profile:data.allHunterProfiles())if(profile!=null&&profile.hunterId!=null){check(ids.add(profile.hunterId)&&profile.marketGold>=0,"Unique nonnegative original Hunter wallet");total=Math.addExact(total,profile.marketGold);}
            ids.clear();for(var player:players){check(ids.add(player.getUUID()),"Unique original native viewer");total=Math.addExact(total,PlayerGuildFunds.balance(player));}
            for(var guild:net.solocraft.guild.GuildSavedData.get(level).allGuilds())total=Math.addExact(total,com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,data));
            var transport=TransportService.state(server);check(transport!=null,"Original transport custodian is loaded");for(var trip:transport.trips())total=Math.addExact(total,trip.refundable());
            var encoded=TransportCodec.encode(transport);for(String account:List.of("revenue","refunds"))for(var raw:encoded.getList(account,Tag.TAG_COMPOUND))total=Math.addExact(total,((CompoundTag)raw).getLong("amount"));
            var commerce=SocietyServices.state(server).commerce();for(var lot:commerce.lots()){if(lot.status==CommerceState.LotStatus.AUCTION&&lot.bidder!=null)total=Math.addExact(total,lot.bid);else check(lot.bid==0&&lot.bidder==null,"Closed lot retains no currency custody");}
            for(var payment:commerce.payments())total=Math.addExact(total,payment.amount);for(var order:commerce.orders())if(order.status==CommerceState.OrderStatus.WORKING)total=Math.addExact(total,order.fee);
            for(var contract:commerce.contracts())total=Math.addExact(total,contract.escrow);return Math.addExact(total,commerce.insuranceReserve());
        }
        long settledFares(){long earned=0;var transport=TransportService.state(server);for(var ticket:transport.trips()){long remaining=ticket.paid();int complete=ticket.leg()+(ticket.status()==Status.ARRIVED?1:0);for(int i=0;i<complete;i++){var route=transport.route(ticket.routes().get(i));check(route!=null,"Original completed fare retains its route");long part=Math.min(remaining,route.fare());remaining-=part;if(route.country()==0)earned=Math.addExact(earned,part);}}return earned-transport.revenue(0);}
        long supplierValue(){return company.cash()+company.totalWages()+stockValue(company);}
        long stockValue(){return state.businesses().stream().mapToLong(Scenario::stockValue).sum();}
        static long stockValue(CityLifeState.Business company){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        String diagnostic(){return "stage="+stage+"/time="+level.getGameTime()+"/started="+journeyStarted+"/job="+(job==null?"none":job.id()+"/"+job.cursor()+"/support="+job.supportIndex()+"/paid="+job.paidAhead())+"/body="+(body==null?"none":body.position());}
        void writeReport()throws Exception{var path=directory.resolve(stage+"-result.json");Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n");force(path);}
        void fail(Throwable failure){if(finished)return;stopping=true;if(failure==null)failure=new AssertionError("Unknown native repair restart failure");failure.printStackTrace();try{report.put("status","failed");report.put("failure",failure.toString());report.put("diagnostic",diagnostic());writeReport();}catch(Throwable evidenceFailure){failure.addSuppressed(evidenceFailure);}Runtime.getRuntime().halt(74);}
    }

    private static Object value(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static long number(Object target,String name)throws Exception{return ((Number)value(target,name)).longValue();}
    private static long numberUnchecked(Object target,String name){try{return number(target,name);}catch(Exception failure){throw new IllegalStateException(failure);}}
    private static CityLifeState.Position position(BlockPos pos){return new CityLifeState.Position(pos.getX(),pos.getY(),pos.getZ());}
    private static Set<Long> longSet(long[] values){var result=new TreeSet<Long>();for(long value:values)check(result.add(value),"Unique saved chunk ticket");return result;}
    private static int count(BarrelBlockEntity barrel,Item item){int count=0;for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).is(item)){check(barrel.getItem(i).getComponentsPatch().isEmpty(),"Only original plain finite block items qualify");count+=barrel.getItem(i).getCount();}return count;}
    private static Map<String,Integer> stockContents(BarrelBlockEntity barrel){var result=new TreeMap<String,Integer>();for(int i=0;i<barrel.getContainerSize();i++){var stack=barrel.getItem(i);if(!stack.isEmpty())result.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount(),Integer::sum);}return result;}
    @SuppressWarnings({"rawtypes","unchecked"}) private static String propertyValue(net.minecraft.world.level.block.state.properties.Property property,Comparable value){return property.getName(value);}
    private static boolean matches(BlockState actual,BlockState expected){if(expected==null||!actual.is(expected.getBlock())||actual.hasBlockEntity()||!actual.getFluidState().isEmpty())return false;for(var property:expected.getProperties())if(!Set.of("open","powered").contains(property.getName())&&!actual.getValue(property).equals(expected.getValue(property)))return false;return true;}
    private static PlayerDataStorage playerStorage(MinecraftServer server)throws Exception{var field=PlayerList.class.getDeclaredField("playerIo");field.setAccessible(true);return (PlayerDataStorage)field.get(server.getPlayerList());}
    private static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(NBT_BUDGET));}
    private static void writeNbt(Path path,CompoundTag tag)throws Exception{check(!Files.exists(path),"A checkpoint witness is immutable");NbtIo.writeCompressed(tag,path);force(path);}
    private static void force(Path path)throws Exception{try(var channel=FileChannel.open(path,StandardOpenOption.WRITE)){channel.force(true);}}
    private static String sha(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
