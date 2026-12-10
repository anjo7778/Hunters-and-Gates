package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import com.huntersandgates.worldgen.*;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Real dedicated stop during excavation, native continuation and a third
 * completed-owner reopen. Only the first process may construct the fixture.
 * This walking component supplements the separately qualified paid journey. */
public final class NativeSocietyMunicipalRoadWorkRestartGameTests {
    private static final long NBT_BUDGET=128L*1024*1024;
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static Scenario active;
    public static void start(MinecraftServer server)throws Exception{
        check(active==null&&server.isDedicatedServer()&&!(server instanceof GameTestServer),"One ordinary dedicated native process required");
        active=new Scenario(server);DevelopmentRestartServer.observe(active::tick);
        if(!active.stage.equals("checkpoint")){active.resume();return;}
        var test=new TestFunction("municipal_road_work_restart","huntersgates:municipal_road_work_checkpoint","huntersgates:empty",
                NativeFixtureReadiness.SETUP_TICK_BACKSTOP+32_002,0,true,active::prepare);
        var runner=GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test),server.overworld()),server.overworld())
                .newStructureSpawner(new StructureGridSpawner(new BlockPos(0,80,0),1,false)).build();
        for(var info:runner.getTestInfos())info.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo value){}
            public void testPassed(GameTestInfo value,GameTestRunner owner){active.fail(new AssertionError("An intentional checkpoint is not a completed test"));}
            public void testFailed(GameTestInfo value,GameTestRunner owner){active.fail(value.getError());}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner owner){active.fail(new AssertionError("Never reuse a failed native world"));}
        });runner.start();
    }
    static class Scenario {
        final MinecraftServer server;final ServerLevel level;final Path directory,world;
        final String stage,run;final long bootTime;final Map<String,Object> report=new LinkedHashMap<>();
        final List<EmbeddedChannel> channels=new ArrayList<>();final List<ServerPlayer> players=new ArrayList<>();final Set<Long> chunks=new TreeSet<>();
        final List<Map<String,Object>> milestones=new ArrayList<>();
        NativeSocietyRoadWorkJourneyGameTests.Work fresh;
        CityLifeState state;CityLifeState.RepairJob job;CityLifeState.Civilian worker;CityLifeState.Business company;
        InfrastructureSavedData infrastructure;RoadConstructionSavedData roads;
        InfrastructurePlan.Facility source;BarrelBlockEntity stock;Villager body;
        CompoundTag witness;NativeSocietyPaidHunterIncomeObservation income;
        long started,bootMoney,lastTick;Vec3 previous;double walked,largestStep;boolean armed,stopping,bodyObserved;
        Scenario(MinecraftServer server)throws Exception{
            this.server=server;level=server.overworld();bootTime=level.getGameTime();directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage=System.getProperty("huntersgates.developmentRestartStage","");run=System.getProperty("huntersgates.developmentRestartRun","");
            check((Boolean.getBoolean("huntersgates.municipalRoadCasualtyRestart")?Set.of("checkpoint","published","resume","verify"):Set.of("checkpoint","resume","verify")).contains(stage)&&run.equals(UUID.fromString(run).toString()),"Explicit original stage/run required");
            check(world.startsWith(directory)&&world.getFileName().toString().equals("native-world"),"Only isolated native-world allowed");
            check(!Files.exists(directory.resolve("municipal-road-work-"+stage+".json")),"A stage cannot overwrite an earlier receipt");
            report.put("schema",1);report.put("run",run);report.put("stage",stage);report.put("pid",ProcessHandle.current().pid());report.put("started",Instant.now().toString());
            report.put("scope","Authored original native road worker: finite raw production, native excavation custody across actual normal dedicated stop, original continuation/backfill/tool return, third owner reopen. No natural generation, crash atomicity, death or long-range replacement claim.");
        }
        void prepare(GameTestHelper h){try{
            check(!Files.exists(directory.resolve("road-work-checkpoint.nbt")),"Fresh-only native work fixture");
            var factory=new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null);
            check(level.getDataStorage().get(factory,ModernWorldSavedData.NAME)==null
                    &&!com.huntersandgates.integration.SaveCheckpointGuard.hasModernDependents(world.resolve("data")),"No original component or dependent save can be overwritten");
            var activation=ModernWorldSavedData.disabled();level.getDataStorage().set(ModernWorldSavedData.NAME,activation);
            activation.save(ownerFile(ModernWorldSavedData.NAME).toFile(),level.registryAccess());net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            fresh=new NativeSocietyRoadWorkJourneyGameTests.Work(h);var j=fresh.j;state=j.state;worker=j.worker;source=j.source;company=j.company;stock=j.sourceStock;
            // Declared initial fixture budget transfer, using original accounts.
            // Native walking remains a real service with its original zero fare.
            long budget=worker.gold(),total=state.totalGold(),treasury=state.publicBalance(0);
            check(CityLifeService.spendCivilian(server,worker.id(),budget)&&CityLifeService.creditPublic(server,0,budget)
                    &&worker.gold()==0&&state.publicBalance(0)==treasury+budget&&state.totalGold()==total,"Conserved declared initial walking budget");
            report.put("initial_conserved_budget_transfer",budget);
            infrastructure=j.society.active.get(level);roads=(RoadConstructionSavedData)value(j.activeRoads.get(level),"data");
            level.getDataStorage().set(InfrastructureSavedData.NAME,infrastructure);level.getDataStorage().set(RoadConstructionSavedData.NAME,roads);
            chunks.addAll(j.chunks);for(var viewer:j.viewers)players.add(viewer.player);
            witness=new CompoundTag();witness.putInt("schema",1);witness.putString("run",run);witness.putLong("world_seed",level.getSeed());
            witness.putByteArray("country_decisions",new Gson().toJson(j.workCountries).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            witness.put("terrain_decisions",WorldCitySavedData.createSurvey(j.workCities,j.workTerrain).save(new CompoundTag(),level.registryAccess()));
            witness.putByteArray("graph_decisions",new Gson().toJson(j.workGraph.snapshot()).getBytes(java.nio.charset.StandardCharsets.UTF_8));witness.putLong("planning_seed",j.workGraph.snapshot().seed());
            witness.put("activation",activation.save(new CompoundTag(),level.registryAccess()));witness.putLongArray("chunks",chunks.stream().mapToLong(Long::longValue).toArray());
            armed=true;
            NativeFixtureReadiness.run(h,"municipal_road_work_restart_checkpoint",()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)
                    &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server)&&j.society.data.isWorldAgeInitialized(),32_001,
                    ()->{try{if(stopping)return;fresh.step();job=fresh.job;if(job==null||fresh.started<0)return;
                        var a=fresh.access();if(a.get("harvested").getAsLong()!=0&&!a.get("placed").getAsBoolean()&&job.repairCargo()!=null&&fresh.body.onGround()&&!fresh.body.isPassenger()){
                            body=fresh.body;started=fresh.started;check(body.onGround()&&!body.isPassenger()&&CityLifeService.persistedNativeView(body),"Actual native custody checkpoint requires its original grounded body");
                            check(MunicipalRoadTool.ownership(body.getMainHandItem()).isPresent(),"Original actually worn finite tool accompanies native recovered material");
                            witness.putUUID("job",job.id());witness.putUUID("worker",worker.id());witness.putLong("work_started",started);witness.putLong("baseline_company",fresh.baselineCompany);witness.putLong("baseline_sales",fresh.baselineSales);stop();
                        }
                    }catch(Exception error){throw new IllegalStateException(error);}},fresh::close,fresh::diagnostic);
        }catch(Throwable error){fail(error);}}
        @SuppressWarnings("unchecked") void resume()throws Exception{
            witness=read(directory.resolve("road-work-checkpoint.nbt"));
            check(witness.getInt("schema")==1&&run.equals(witness.getString("run"))&&level.getSeed()==witness.getLong("world_seed")
                    &&bootTime==witness.getLong("saved_time"),"Original world identity and native stopping clock reload exactly");
            var carrier=(SocietyServicesCarrier)(Object)SocietyServices.nativeData(server);
            check(carrier.hg$getServices()!=null&&carrier.hg$getQuarantinedServices()==null,"Original services load without quarantine or replacement");state=carrier.hg$getServices().cityLife();
            check(services().equals(witness.getCompound("services"))&&CityLifeCodec.encode(state).equals(new String(witness.getByteArray("citylife"),java.nio.charset.StandardCharsets.UTF_8)),"Exact complete original service and custody owners reload before continuation");
            infrastructure=level.getDataStorage().get(new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null),InfrastructureSavedData.NAME);
            roads=level.getDataStorage().get(new SavedData.Factory<RoadConstructionSavedData>(RoadConstructionSavedData::unreadableFile,RoadConstructionSavedData::load,null),RoadConstructionSavedData.NAME);
            check(infrastructure!=null&&infrastructure.healthy()&&roads!=null&&roads.healthy()
                    &&infrastructure.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("infrastructure"))
                    &&roads.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("roads")),"Actual original native infrastructure and road owners reload without generation");
            var activation=level.getDataStorage().get(new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null),ModernWorldSavedData.NAME);
            check(activation!=null&&activation.healthy()&&!activation.enabled()&&activation.save(new CompoundTag(),level.registryAccess()).equals(witness.getCompound("activation")),"Original disabled controlled-component activation remains exact");
            var countries=List.of(new Gson().fromJson(new String(witness.getByteArray("country_decisions"),java.nio.charset.StandardCharsets.UTF_8),CountryModel.Country[].class));var survey=WorldCitySavedData.load(witness.getCompound("terrain_decisions"),level.registryAccess());
            check(!countries.isEmpty()&&survey.healthy(),"Original declared component planning decisions readable");var terrain=survey.restoreSurvey(witness.getLong("planning_seed"),countries);var cities=CitySitePlan.of(terrain.seed(),terrain.countries());
            var graph=RoadNetworkPlan.restore(new Gson().fromJson(new String(witness.getByteArray("graph_decisions"),java.nio.charset.StandardCharsets.UTF_8),RoadNetworkPlan.Snapshot.class),terrain.countries(),cities,terrain);
            var plan=roads.restore(graph,cities,terrain,roads.snapshot().access(),roads.snapshot().streets());
            var infrastructureActive=InfrastructureServer.class.getDeclaredField("ACTIVE");infrastructureActive.setAccessible(true);((Map<ServerLevel,InfrastructureSavedData>)infrastructureActive.get(null)).put(level,infrastructure);
            var activeRoads=RoadConstructionServer.class.getDeclaredField("ACTIVE");activeRoads.setAccessible(true);var roadMap=(Map<ServerLevel,Object>)activeRoads.get(null);
            var activeType=Class.forName(RoadConstructionServer.class.getName()+"$Active");var constructor=activeType.getDeclaredConstructor(RoadConstructionPlan.class,RoadConstructionSavedData.class,RoadConstructionServer.Diagnostics.class,RoadSurfacePalette.class);constructor.setAccessible(true);
            check(roadMap.putIfAbsent(level,constructor.newInstance(plan,roads,new RoadConstructionServer.Diagnostics(false,0,0),RoadSurfacePalette.legacy()))==null,"Original road owner publishes once");MunicipalDistributionServer.initialize(level,infrastructure.plan(),plan,graph,cities);
            job=state.repairs().stream().filter(j->j.id().equals(witness.getUUID("job"))).findFirst().orElseThrow();worker=state.civilian(witness.getUUID("worker"));source=infrastructure.plan().repairSupplier().orElseThrow();company=state.business(source.id());
            check(worker!=null&&company!=null&&job.complete()==stage.equals("verify"),"Original worker/job completion stage is exact");started=witness.getLong("work_started");
            for(long key:witness.getLongArray("chunks")){chunks.add(key);check(level.getForcedChunks().contains(key),"Only original persisted native scene tickets reload");level.getChunk(ChunkPos.getX(key),ChunkPos.getZ(key));}
            stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));check(stock!=null&&stock.saveWithFullMetadata(level.registryAccess()).equals(witness.getCompound("source_barrel")),"Original actual source inventory reloads exactly");
            for(var raw:witness.getList("players",Tag.TAG_COMPOUND))loadPlayer((CompoundTag)raw);
            bootMoney=money();check(bootMoney==witness.getLong("money"),"All original city, player, Hunter, guild and escrow accounts reload exactly");
            var data=SocietyServices.nativeData(server);var focus=data.allHunterProfiles().stream().filter(p->p!=null&&p.hunterId!=null&&p.marketGold>0).findFirst().orElseThrow();income=new NativeSocietyPaidHunterIncomeObservation(server,data,focus,focus.marketGold,true);
            report.put("exact_saved_owners_loaded",true);armed=true;lastTick=level.getGameTime();
        }
        void tick(){if(!armed||stopping||stage.equals("checkpoint"))return;try{
            check(server.tickRateManager().tickrate()==20F,"Original native clock remains twenty TPS");
            long now=level.getGameTime();check(now>=lastTick&&now-bootTime<8_000,"Finite original native restart observation budget");
            if(stage.equals("verify")){check(job.complete()&&company.totalSales()==witness.getLong("sales")&&company.cash()==witness.getLong("cash")&&worker.gold()==witness.getLong("worker_gold"),"Completed native work never settles twice");verifySurface();stop();return;}
            check(now-started<8_000,"Actual full work clock spans both JVMs without reset");
            var actual=level.getEntity(worker.id());
            if(actual==null){check(now-bootTime<200,"Original native carrier must actually reload; no replacement view or inventory is created");return;}
            check(actual instanceof Villager&&actual.isAlive()&&!actual.isRemoved()&&!actual.isNoGravity()&&!((Villager)actual).isNoAi()&&!actual.isPassenger(),"Same original native walking worker reloads with ordinary physics");
            if(!bodyObserved){body=(Villager)actual;check(body.saveWithoutId(new CompoundTag()).get("Inventory").equals(witness.getCompound("native_body").get("Inventory"))
                    &&body.getMainHandItem().save(level.registryAccess()).equals(witness.getCompound("tool_stack")),"Actual native inventory and exact worn leased tool reload from their entity owner");previous=body.position();bodyObserved=true;report.put("actual_native_custody_body_loaded",true);}
            else{check(actual==body,"No replacement native body during continuation");double step=body.position().distanceTo(previous);check(step<=1.5,"Original walking worker cannot relocate across a restart observation");walked+=step;largestStep=Math.max(largestStep,step);previous=body.position();}
            check(income.problem()==null&&money()==bootMoney+income.totalCredited(),"Original whole-account money changes only by actually observed native market income");lastTick=now;
            if(!job.complete())return;
            check(worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id())&&!CityLifeService.persistedNativeView(body)&&body.getMainHandItem().isEmpty(),"Actual original worker finishes backfill and returns the real tool before retiring custody");
            check(company.totalSales()==witness.getLong("baseline_sales")+18&&company.cash()+company.totalWages()==witness.getLong("baseline_company")+19&&worker.gold()==0,"Original material price/work fee, actual wages and zero-fare walking remain exact");
            check(countTools()==1&&toolDamage()>0,"Exactly the real worn original finite tool returns to native stock");verifySurface();report.put("actual_continuation_complete",true);stop();
        }catch(Throwable error){fail(error);}}
        void verifySurface(){var encoded=JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();JsonObject access=null;
            for(var raw:encoded.getAsJsonArray("repairs")){var row=raw.getAsJsonObject();if(row.get("id").getAsString().equals(job.id().toString()))access=row.getAsJsonObject("roadAccess");}
            check(access!=null&&access.get("backfill").getAsInt()==access.getAsJsonArray("parts").size(),"Original completed saved backfill is exact");
            for(var raw:access.getAsJsonArray("parts")){var part=raw.getAsJsonObject();var expected=part.getAsJsonObject("after");var point=expected.getAsJsonObject("position");var pos=new BlockPos(point.get("x").getAsInt(),point.get("y").getAsInt(),point.get("z").getAsInt());
                check(level.hasChunkAt(pos)&&net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(expected.get("block").getAsString()),"Actual original native cover remains physically restored");}
            var target=job.blocks().getFirst();var p=target.position();check(level.getBlockState(new BlockPos(p.x(),p.y(),p.z())).is(net.minecraft.world.level.block.Blocks.COPPER_BLOCK),"Actual restored original copper conduit remains present");
        }
        int countTools(){int n=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.IRON_PICKAXE))n+=stock.getItem(i).getCount();return n;}
        int toolDamage(){for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.IRON_PICKAXE))return stock.getItem(i).getDamageValue();return -1;}
        void stop()throws Exception{stopping=true;for(var player:players)playerStorage(server).save(player);NativeStopEvidence.observe(server,()->{try{saved();}catch(Throwable error){fail(error);}});server.halt(false);}
        void saved()throws Exception{
            check(read(world.resolve("level.dat")).getCompound("Data").getLong("Time")==level.getGameTime(),"Actual stopped level.dat owns the exact native clock");
            check(state==SocietyServices.state(server).cityLife(),"Original exact stopped state remains authoritative");
            var service=services();String city=CityLifeCodec.encode(state);String society=societyName();
            check(read(ownerFile(society)).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY).equals(service),"Actual native primary stores the complete service envelope");
            witness.put("services",service);witness.putByteArray("citylife",city.getBytes(java.nio.charset.StandardCharsets.UTF_8));witness.put("infrastructure",infrastructure.save(new CompoundTag(),level.registryAccess()));witness.put("roads",roads.save(new CompoundTag(),level.registryAccess()));
            witness.putLong("saved_time",level.getGameTime());witness.putLong("money",money());witness.putString("society_file",society);witness.put("source_barrel",stock.saveWithFullMetadata(level.registryAccess()));
            witness.putLong("sales",company.totalSales());witness.putLong("cash",company.cash());witness.putLong("worker_gold",worker.gold());
            if(body!=null){witness.put("native_body",body.saveWithoutId(new CompoundTag()));if(!body.getMainHandItem().isEmpty())witness.put("tool_stack",body.getMainHandItem().save(level.registryAccess()));}
            var viewers=new ListTag();for(var player:players){var row=new CompoundTag();row.putUUID("id",player.getUUID());row.putString("name",player.getGameProfile().getName());row.putLong("gold",PlayerGuildFunds.balance(player));viewers.add(row);}witness.put("players",viewers);
            NbtIo.writeCompressed(witness,directory.resolve("road-work-checkpoint.nbt"));
            report.put("status",stage.equals("checkpoint")?"checkpoint_saved":"passed");report.put("native_stop_returned",true);report.put("saved_time",level.getGameTime());report.put("world_seed",level.getSeed());report.put("gold",state.totalGold());report.put("money",money());
            report.put("work_started",started);report.put("job",job.id());report.put("worker",worker.id());report.put("complete",job.complete());report.put("walked_after_reload",walked);report.put("largest_ordinary_step",largestStep);report.put("owner_sha256",ownerHashes());report.put("witness_sha256",sha(directory.resolve("road-work-checkpoint.nbt")));writeReport();
        }
        // Native player persistence and complete accounting helpers are copied
        // byte-for-byte from the existing dedicated development restart owner.
        void loadPlayer(CompoundTag saved) throws Exception {
            var profile=new GameProfile(saved.getUUID("id"),saved.getString("name"));
            var initial=CommonListenerCookie.createInitial(profile,false);
            var cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            var player=new ServerPlayer(server,level,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);
            channels.add(new EmbeddedChannel(connection));NetworkRegistry.configureMockConnection(connection);
            player.connection=new ServerGamePacketListenerImpl(server,connection,player,cookie);
            check(server.getPlayerList().load(player).isPresent()&&PlayerGuildFunds.balance(player)==saved.getLong("gold"),"Same UUID reloads actual native playerdata and wallet");
            check(!player.isSpectator()&&!player.isCreative(),"Original survival observers reload without mode assignment");
            level.addNewPlayer(player);var field=PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);
            var accounts=(Map<UUID,ServerPlayer>)field.get(server.getPlayerList());check(accounts.putIfAbsent(player.getUUID(),player)==null,"One saved native player identity reconnects once");players.add(player);
        }
        CompoundTag services(){var tag=new CompoundTag();SocietyServicesStorage.write((SocietyServicesCarrier)(Object)SocietyServices.nativeData(server),tag);return tag.getCompound(SocietyServicesStorage.TAG_KEY);}
        String societyName(){var data=SocietyServices.nativeData(server);var names=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$cachedData().entrySet().stream().filter(e->e.getValue()==data).map(Map.Entry::getKey).toList();check(names.size()==1,"One native Society SavedData file");return names.getFirst();}
        Path ownerFile(String name){return ((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$dataFile(name).toPath();}
        Map<String,String> ownerHashes()throws Exception {
            var paths=new TreeSet<Path>();paths.add(world.resolve("level.dat"));paths.add(ownerFile(societyName()));paths.add(ownerFile(InfrastructureSavedData.NAME));paths.add(ownerFile(RoadConstructionSavedData.NAME));
            for(var player:players)paths.add(world.resolve("playerdata").resolve(player.getUUID()+".dat"));
            for(long key:chunks){var p=new ChunkPos(key);var region=world.resolve("region").resolve("r."+p.getRegionX()+"."+p.getRegionZ()+".mca");paths.add(region);var entities=world.resolve("entities").resolve(region.getFileName());if(Files.isRegularFile(entities))paths.add(entities);}
            var hashes=new TreeMap<String,String>();for(var path:paths)hashes.put(world.relativize(path.toAbsolutePath().normalize()).toString().replace('\\','/'),sha(path));return hashes;
        }
        long money(){
            long total=state.totalGold();var data=SocietyServices.nativeData(server);var ids=new HashSet<UUID>();
            for(var profile:data.allHunterProfiles())if(profile!=null&&profile.hunterId!=null){check(ids.add(profile.hunterId)&&profile.marketGold>=0,"Unique nonnegative original Hunter wallet");total=Math.addExact(total,profile.marketGold);}
            ids.clear();for(var player:players){check(ids.add(player.getUUID()),"Unique actual player wallet");total=Math.addExact(total,PlayerGuildFunds.balance(player));}
            for(var guild:net.solocraft.guild.GuildSavedData.get(level).allGuilds())total=Math.addExact(total,com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,data));
            var transport=TransportService.state(server);check(transport!=null,"Original transport custodian is loaded");
            for(var trip:transport.trips())total=Math.addExact(total,trip.refundable());
            var encoded=TransportCodec.encode(transport);for(String account:List.of("revenue","refunds"))for(var raw:encoded.getList(account,Tag.TAG_COMPOUND))total=Math.addExact(total,((CompoundTag)raw).getLong("amount"));
            var commerce=SocietyServices.state(server).commerce();for(var lot:commerce.lots()){if(lot.status==CommerceState.LotStatus.AUCTION&&lot.bidder!=null)total=Math.addExact(total,lot.bid);else check(lot.bid==0&&lot.bidder==null,"Closed lot cannot retain currency custody");}
            for(var payment:commerce.payments())total=Math.addExact(total,payment.amount);for(var order:commerce.orders())if(order.status==CommerceState.OrderStatus.WORKING)total=Math.addExact(total,order.fee);
            for(var contract:commerce.contracts())total=Math.addExact(total,contract.escrow);return Math.addExact(total,commerce.insuranceReserve());
        }
        void writeReport()throws Exception{Files.writeString(directory.resolve("municipal-road-work-"+stage+".json"),JSON.toJson(report)+"\n");}
        void fail(Throwable error){error.printStackTrace();report.put("status","failed");report.put("failure",error.toString());try{writeReport();}catch(Exception other){error.addSuppressed(other);}Runtime.getRuntime().halt(74);}
    }
    private static Object value(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static PlayerDataStorage playerStorage(MinecraftServer server)throws Exception{var field=PlayerList.class.getDeclaredField("playerIo");field.setAccessible(true);return (PlayerDataStorage)field.get(server.getPlayerList());}
    private static CompoundTag read(Path path)throws Exception{return NbtIo.readCompressed(path,NbtAccounter.create(NBT_BUDGET));}
    private static String sha(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));}
    private static void check(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
