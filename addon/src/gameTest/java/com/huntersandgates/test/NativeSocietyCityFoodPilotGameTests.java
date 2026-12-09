package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.FoodCollectionTeams;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.NativeCitySupplyEnrollment;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.CitySupplySchedule;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** An explicitly commissioned local fixture. The real server events own every
 * delivery transition, navigation request and checkpoint write after setup.
 * This does not qualify generated-city admission or a separate-process crash. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCityFoodPilotGameTests {
    private static final String BATCH="huntersgates_city_food_pilot";
    private static final String DISTRICT="city_cycle",STORE="f/0/0/shop/0",BREAD="minecraft:bread";
    private static final TicketType<UUID> TICKET=TicketType.create("hg_city_food_cycle_fixture",UUID::compareTo);

    @GameTest(template="empty",batch="huntersgates_city_food_automatic",timeoutTicks=6400)
    public static void nativeCityFoodSelectsAndSavesSupplierBeforeOriginalTwoDeliveryCycle(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper,helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("city-food-automatic-result.json"),false,true);
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){fixture.close();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){fixture.close();}
            @Override public void testAddedForRerun(GameTestInfo previous,GameTestInfo next,GameTestRunner runner){fixture.close();}
        });
        fixture.requestChunks();
        helper.startSequence().thenWaitUntil(()->helper.assertTrue(fixture.ready(),fixture.diagnostic()))
                .thenExecute(fixture::begin).thenExecuteFor(3000,fixture::observe)
                .thenExecute(()->helper.fail("Automatic supplier selection and original delivery cycle exceeded its ordinary cadence: "+fixture.diagnostic()));
    }

    @GameTest(template="empty",batch="huntersgates_city_food_enrollment",timeoutTicks=3200)
    public static void nativeCityFoodEnrollmentCommandsValidateAndPersistOriginalOwners(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper,helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("unused-enrollment-cycle.json"),false);
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){fixture.close();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){fixture.close();}
            @Override public void testAddedForRerun(GameTestInfo previous,GameTestInfo next,GameTestRunner runner){fixture.close();}
        });
        fixture.requestChunks();
        helper.startSequence().thenWaitUntil(()->helper.assertTrue(fixture.ready(),fixture.diagnostic()))
                .thenExecute(fixture::begin).thenExecute(fixture::enrollmentChecks)
                .thenExecute(()->{if(!fixture.enabled){fixture.close();helper.succeed();}})
                .thenExecuteFor(3000,fixture::observe)
                .thenExecute(()->helper.fail("Command-enrolled food cycle exceeded its ordinary cadence: "+fixture.diagnostic()));
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=3200)
    public static void nativeCityFoodPilotUsesAutomaticTwoDeliveryCycle(GameTestHelper helper)throws Exception{
        helper.assertTrue(ModList.get().isLoaded("hunter_society"),"The native city-supply qualification requires the original Society mod");
        var result=helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("city-food-pilot-result.json");
        Files.deleteIfExists(result); // A failed rerun cannot leave an earlier success artifact.
        var fixture=new Fixture(helper,result);
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){fixture.close();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){fixture.close();}
            @Override public void testAddedForRerun(GameTestInfo previous,GameTestInfo next,GameTestRunner runner){fixture.close();}
        });
        fixture.requestChunks();
        helper.startSequence().thenWaitUntil(()->helper.assertTrue(fixture.ready(),fixture.diagnostic()))
                .thenExecute(fixture::begin).thenExecuteFor(3000,fixture::observe)
                .thenExecute(()->helper.fail("Automatic local food cycle exceeded its original native cadence budget: "+fixture.diagnostic()));
    }

    static final class Journey {
        final FoodEconomy.CitySupplyManifest manifest;
        final long admitted;
        // First observer ticks, not filesystem-write timestamps. A normal
        // autosave and a scheduler visit can publish evidence between polls.
        long arrived=-1,readySaved=-1,receivedSaved=-1,paidSaved=-1,returned=-1;
        Vec3 arrivalPosition;
        Journey(FoodEconomy.CitySupplyManifest manifest,long admitted){this.manifest=manifest;this.admitted=admitted;}
        JsonObject json(){
            var value=new JsonObject();value.addProperty("sequence",manifest.sequence());value.addProperty("quantity",manifest.quantity());
            value.addProperty("payment",manifest.payment());value.addProperty("admitted_tick",admitted);value.addProperty("arrival_tick",arrived);
            value.addProperty("source_ready_saved_tick",readySaved);value.addProperty("receiver_saved_tick",receivedSaved);
            value.addProperty("source_paid_saved_tick",paidSaved);value.addProperty("return_to_dock_tick",returned);return value;
        }
    }

    static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final MinecraftServer server;
        final Path resultPath;
        final boolean enrollInitially;
        final boolean automatic,enabled;
        final UUID driver=UUID.randomUUID(),ticketOwner=UUID.randomUUID();
        final FoodSavedData.District district;
        final FoodDistrictPlan.Site source;
        final FoodDistrictPlan warehouse;
        final InfrastructurePlan.Facility shop;
        final InfrastructurePlan infrastructure;
        final List<ChunkPos> tickets=new ArrayList<>();
        int observedSearchChunks;
        final List<Long> movementChunks=new ArrayList<>();
        final List<Slot> slots=new ArrayList<>();
        final List<OwnerSnapshot> owners=new ArrayList<>();
        final Map<BlockPos,BlockState> scene=new LinkedHashMap<>();
        final List<Journey> journeys=new ArrayList<>();
        final long setupStarted=System.nanoTime();
        FoodSavedData foodOwner;
        HunterSocietySavedData societyOwner;
        CityLifeState city;
        Villager body;
        DestructionJournalFixtureScope destruction;
        MapSnapshot leases;
        Path dataDirectory,cityPath;
        long began=-1,lastCheckpoint=-1,lastDiagnostic=-1,initialFoodMoney,initialCityMoney;
        int initialSource,initialReceiver;
        Vec3 previousPosition;
        double walked;
        boolean closed,cleanupVerified,dispatchQualified;

        Fixture(GameTestHelper helper,Path resultPath)throws Exception{
            this(helper,resultPath,true);
        }
        Fixture(GameTestHelper helper,Path resultPath,boolean enrollInitially)throws Exception{
            this(helper,resultPath,enrollInitially,false);
        }
        Fixture(GameTestHelper helper,Path resultPath,boolean enrollInitially,boolean automatic)throws Exception{
            this.automatic=automatic;this.enabled=automatic||Boolean.getBoolean("huntersgates.cityFoodLocalPilot");
            this.enrollInitially=enrollInitially;
            this.helper=helper;level=helper.getLevel();server=level.getServer();this.resultPath=resultPath;
            var anchor=helper.absolutePos(BlockPos.ZERO);
            // The native runner may place structures beyond the infrastructure
            // coordinate bound. Reserve a deterministic scene in a separate
            // bounded fixture region, with anchors spaced 128 blocks apart.
            var floor=new BlockPos(1_000_000+Math.floorMod(anchor.getX(),1000)*128,
                    Math.max(80,anchor.getY()+8),1_000_000+Math.floorMod(anchor.getZ(),1000)*128);
            var zero=FoodSavedData.createPlan(DISTRICT,BlockPos.ZERO).sites().stream()
                    .filter(site->site.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
            district=new FoodSavedData.District(DISTRICT,level.dimension().location().toString(),floor.subtract(zero.floorOrigin()));
            source=district.plan().sites().stream().filter(site->site.kind().equals("WAREHOUSE")).findFirst().orElseThrow();
            warehouse=FoodDistrictPlan.plan(source.floorOrigin(),List.of(new FoodDistrictPlan.BusinessSpec(source.id(),source.kind(),source.name())));
            var door=source.loadingDock().offset(0,0,-12);
            var box=new InfrastructurePlan.Footprint(door.getX()-7,door.getZ()-15,door.getX()+8,door.getZ());
            shop=new InfrastructurePlan.Facility(STORE,new SiteKey(0,0),FacilityKind.SHOP,box,floor.getY(),Direction.SOUTH,
                    InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,box,floor.getY()));
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
            constructor.setAccessible(true);
            infrastructure=(InfrastructurePlan)constructor.newInstance(level.getSeed(),"a".repeat(64),"b".repeat(64),List.of(shop),List.of(),List.of());
            helper.assertTrue(shop.entrance().equals(door)&&source.loadingDock().distSqr(door)==144
                            &&warehouse.sites().getFirst().counter().equals(source.counter()),
                    "The declared fixture uses the exact original source and infrastructure endpoint geometry");
        }

        void requestChunks(){
            int minX=Math.min(source.floorOrigin().getX()-3,shop.footprint().minX()),maxX=Math.max(source.floorOrigin().getX()+19,shop.footprint().maxX());
            int minZ=Math.min(source.floorOrigin().getZ()-5,shop.footprint().minZ()),maxZ=Math.max(source.floorOrigin().getZ()+16,shop.footprint().maxZ());
            for(int x=Math.floorDiv(minX-48,16);x<=Math.floorDiv(maxX+48,16);x++)
                for(int z=Math.floorDiv(minZ-48,16);z<=Math.floorDiv(maxZ+48,16);z++){
                    var chunk=new ChunkPos(x,z);tickets.add(chunk);level.getChunkSource().addRegionTicket(TICKET,chunk,2,ticketOwner,true);
                }
            for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)
                for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)movementChunks.add(ChunkPos.asLong(x,z));
            com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_CYCLE_PREPARE pilot={} search_chunks={} source={} door={}",enabled,tickets.size(),source.loadingDock(),shop.entrance());
        }
        boolean ready(){
            if(observedSearchChunks<tickets.size()){
                // Observe at most one already-declared search chunk per
                // setup tick. Region tickets alone can leave FULL completion
                // behind accelerated GameTest ticks in the complete suite.
                // No actor or gameplay clock exists in this fixture yet.
                var chunk=tickets.get(observedSearchChunks++);
                level.getChunk(chunk.x,chunk.z,net.minecraft.world.level.chunk.status.ChunkStatus.FULL,true);
                return false;
            }
            return tickets.stream().allMatch(chunk->level.getChunkSource().getChunkNow(chunk.x,chunk.z)!=null)
                    &&NativeFixtureReadiness.ready(level,movementChunks,source.loadingDock().getY());
        }

        void begin(){
            try{
                if(automatic)helper.assertTrue(helper.getTick()<=3200,"Automatic supply fixture preparation has its own finite budget before the unchanged 3000-tick gameplay check");
                prepareScene();
                IOUtilities.waitUntilIOWorkerComplete();
                var cache=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$cachedData();
                var before=new HashMap<>(cache);
                var foodSlot=slot(FoodRuntime.class,"ACTIVE",server);
                slot(FoodRuntime.class,"BUILD_CURSOR",server).remove();
                slot(FoodRuntime.class,"ACTOR_CURSOR",server).remove();slot(FoodRuntime.class,"CROPS",server).remove();
                var leaseField=FoodRuntime.class.getDeclaredField("LEASES");leaseField.setAccessible(true);
                leases=new MapSnapshot((Map<?,?>)leaseField.get(null));leases.clear();
                slot(Class.forName("com.huntersandgates.food.NativeCitySupplyScheduler"),"CURSORS",server).remove();
                slot(Class.forName("com.huntersandgates.food.NativeCitySupplyScheduler"),"DISPATCH",server).remove();
                slot(Class.forName("com.huntersandgates.food.FoodSociety"),"OBSERVED",server).remove();
                slot(SocietyServices.class,"PUBLISHED",server).remove();
                slot(CityLifeService.class,"LAST_TICK",server).remove();slot(CityLifeService.class,"MATERIALIZED",server).remove();
                slot(com.huntersandgates.citylife.TrainingService.class,"ACTIVE",server).remove();
                slot(com.huntersandgates.transport.service.TransportService.class,"GEOMETRY",level).remove();
                slot(com.huntersandgates.society.commerce.WorkshopScheduler.class,"QUEUES",server).remove();
                var infrastructureSlot=slot(InfrastructureServer.class,"ACTIVE",level);
                var originalFood=FoodRuntime.data(server);
                helper.assertTrue(originalFood.healthy(),"The fixture cannot replace an unavailable original food owner");
                var originalSociety=HunterSocietySavedData.get(level);
                var names=cache.entrySet().stream().filter(entry->entry.getValue()==originalSociety).map(Map.Entry::getKey).toList();
                helper.assertTrue(names.size()==1,"The original native Society owner must have exactly one real storage identity");
                var societyName=names.getFirst();
                var access=(WorkshopDataStorageAccessor)(Object)level.getDataStorage();
                dataDirectory=access.huntersgates$dataFile(FoodSavedData.NAME).toPath().toAbsolutePath().normalize().getParent();
                cityPath=access.huntersgates$dataFile(societyName).toPath().toAbsolutePath().normalize();
                helper.assertTrue(dataDirectory.equals(server.getWorldPath(LevelResource.ROOT).resolve("data").toAbsolutePath().normalize()),
                        "Native pickup must read the same actual world primary written by the scheduler");
                captureOwner(cache,before,FoodSavedData.NAME,originalFood);
                captureOwner(cache,before,societyName,originalSociety);
                captureOwner(cache,before,InfrastructureSavedData.NAME,before.get(InfrastructureSavedData.NAME));
                // The clone retains native account/initialization fields; all
                // fixture service domains belong to its one native envelope.
                var loader=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);
                loader.setAccessible(true);
                societyOwner=(HunterSocietySavedData)loader.invoke(null,originalSociety.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
                var carrier=(SocietyServicesCarrier)(Object)societyOwner;
                carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);
                city=carrier.hg$getServices().cityLife();city.density(0);
                helper.assertTrue(city.bind(infrastructure.fingerprint())&&city.registerFacility(STORE,"SHOP",0,0,shop.address())
                                &&(!enrollInitially||city.bindFiniteFoodSupplier(STORE,source.id())),"The original receiver has its declared enrollment state");
                // Establish the current daily checkpoint without food before
                // observing prospective enrollment. This fixture begins with a
                // declared finite deficit; the test must not also run a legacy
                // startup replenishment while awaiting the bounded policy pass.
                if(automatic)city.restock(STORE,CityLifeService.cycle(server),CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY);
                foodOwner=foodFixture();
                var checkpoint=InfrastructureSavedData.create(infrastructure);
                for(int x=Math.floorDiv(shop.footprint().minX(),16);x<=Math.floorDiv(shop.footprint().maxX(),16);x++)
                    for(int z=Math.floorDiv(shop.footprint().minZ(),16);z<=Math.floorDiv(shop.footprint().maxZ(),16);z++)checkpoint.markComplete(x,z);
                destruction=DestructionJournalFixtureScope.open(level);
                level.getDataStorage().set(FoodSavedData.NAME,foodOwner);foodSlot.put(foodOwner);
                level.getDataStorage().set(societyName,societyOwner);
                level.getDataStorage().set(InfrastructureSavedData.NAME,checkpoint);infrastructureSlot.put(checkpoint);
                helper.assertTrue(SocietyServices.nativeData(server)==societyOwner
                                &&SocietyServices.publishedCityState(server).orElseThrow()==city,
                        "The automatic scheduler observes the same published native Society owner as storage");
                saveInitial(foodOwner,access.huntersgates$dataFile(FoodSavedData.NAME).toPath());
                saveInitial(societyOwner,cityPath);
                saveInitial(checkpoint,access.huntersgates$dataFile(InfrastructureSavedData.NAME).toPath());
                var spawned=FoodWorldActors.ensureOnce(level,driver,"Automatic city courier",source.id(),"DRIVER",source.loadingDock(),true);
                helper.assertTrue(spawned.created()&&spawned.actor()!=null,"The fixture starts with one original living courier at its source");
                body=spawned.actor();previousPosition=body.position();
                helper.assertTrue(FoodProductionSites.ready(level,source)&&InfrastructureServer.isReady(level,STORE)
                                &&FoodWorldActors.cityCourierAtDock(level,driver,source.id(),source.loadingDock(),shop.entrance()),
                        "Both published endpoints and the original paid docked driver are actually eligible");
                initialSource=foodOwner.economy().business(source.id()).stock().getOrDefault(BREAD,0);
                initialReceiver=city.business(STORE).stock().getOrDefault(CityLifeState.Good.BREAD,0);
                initialFoodMoney=foodOwner.economy().totalMoney();initialCityMoney=city.totalGold();
                if(automatic&&!enrollInitially)helper.assertTrue(new FoodRuntime.NativeGate(server,foodOwner)
                        .deliveryDispatchAllowed(foodOwner.economy().business(source.id()).workers().getFirst()),
                        "An unbound shop cannot hold a native Food dispatch opportunity");
                helper.assertTrue(initialSource==16&&initialReceiver==16,"Two ordinary eight-unit deficits are funded by sixteen existing source loaves");
                began=level.getGameTime();
                com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_CYCLE_READY pilot={} tick={} driver={} {}",enabled,began,driver,diagnostic());
            }catch(Exception|Error failure){
                try{close();}catch(Throwable cleanup){failure.addSuppressed(cleanup);}
                // Preserve the failed prerequisite as a reported native case;
                // an AssertionError here aborts the entire GameTest server.
                var reported=new net.minecraft.gametest.framework.GameTestAssertException("Could not prepare the native automatic food fixture: "+failure.getMessage());
                reported.initCause(failure);throw reported;
            }
        }

        void enrollmentChecks(){
            var previousOwner=server.getSingleplayerProfile();
            try(var owner=TestHunters.unawakened(helper);var visitor=TestHunters.unawakened(helper)){
                // GameTestServer is non-dedicated. Exercise the real integrated
                // owner guard synchronously, then restore before yielding.
                server.setSingleplayerProfile(owner.player.getGameProfile());
                var command=owner.player.createCommandSourceStack().withLevel(level).withSuppressedOutput();
                var denied=visitor.player.createCommandSourceStack().withPermission(4);
                var dispatcher=server.getCommands().getDispatcher();
                String arguments=" \""+STORE+"\" \""+source.id()+"\"";
                String before=CityLifeCodec.encode(city);var foodBefore=foodOwner.economy().toJson();
                byte[] primary=Files.readAllBytes(cityPath);
                helper.assertTrue(dispatcher.execute("cityfoodsupply inspect"+arguments,command)==1
                                &&before.equals(CityLifeCodec.encode(city))&&Arrays.equals(primary,Files.readAllBytes(cityPath)),
                        "Actual owner inspection is read-only on the original live owner and primary");
                helper.assertTrue(!NativeCitySupplyEnrollment.enroll(denied,STORE,source.id()).ok()
                                &&!NativeCitySupplyEnrollment.authorized(server.createCommandSourceStack().withPermission(4))
                                &&!dispatcher.getRoot().getChild("cityfoodsupply").canUse(denied)
                                &&!NativeCitySupplyEnrollment.enroll(command,STORE,"missing-supplier").ok()
                                &&before.equals(CityLifeCodec.encode(city)),"Unauthorized and unmapped supplier enrollment cannot mutate the owner");
                var initialSettings=foodOwner.settings();foodOwner.settings(new FoodSettings(false,initialSettings.hunger()));
                try{helper.assertTrue(dispatcher.execute("cityfoodsupply enroll"+arguments,command)==0&&before.equals(CityLifeCodec.encode(city)),
                        "A disabled food controller must not admit fresh finite-only supply authority");}
                finally{foodOwner.settings(initialSettings);}
                var held=cityPath.resolveSibling(cityPath.getFileName()+".enrollment-held");
                helper.assertTrue(!Files.exists(held),"The missing-primary control must not overwrite retained evidence");
                Files.move(cityPath,held);
                try{helper.assertTrue(dispatcher.execute("cityfoodsupply enroll"+arguments,command)==0
                                &&before.equals(CityLifeCodec.encode(city)),"A missing primary must not create an enrollment or new owner");}
                finally{Files.move(held,cityPath);}
                var door=shop.entrance();var original=level.getBlockState(door);
                level.setBlockAndUpdate(door,Blocks.STONE.defaultBlockState());
                try{helper.assertTrue(dispatcher.execute("cityfoodsupply enroll"+arguments,command)==0
                                &&before.equals(CityLifeCodec.encode(city)),"An obstructed original doorway cannot admit fresh enrollment");}
                finally{level.setBlockAndUpdate(door,original);}
                int result=dispatcher.execute("cityfoodsupply enroll"+arguments,command);
                if(!enabled){
                    helper.assertTrue(result==0&&before.equals(CityLifeCodec.encode(city))&&Arrays.equals(primary,Files.readAllBytes(cityPath)),
                            "Pilot-off enrollment must leave the original supplier authority and primary untouched");
                }else{
                    helper.assertTrue(result==1&&city.hasFiniteFoodSupplier(STORE,source.id())
                                    &&SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow().hasFiniteFoodSupplier(STORE,source.id()),
                            "The registered owner command saves and independently reads the exact original Society primary");
                    String bound=CityLifeCodec.encode(city);
                    var settings=foodOwner.settings();foodOwner.settings(new FoodSettings(false,settings.hunger()));
                    level.setBlockAndUpdate(door,Blocks.STONE.defaultBlockState());
                    try{helper.assertTrue(dispatcher.execute("cityfoodsupply enroll"+arguments,command)==1&&bound.equals(CityLifeCodec.encode(city)),
                            "Repeating the same binding can verify its owner save with food off and doorway blocked, without changing city state");}
                    finally{foodOwner.settings(settings);level.setBlockAndUpdate(door,original);}
                    helper.assertTrue(!NativeCitySupplyEnrollment.enroll(command,STORE,"missing-supplier").ok()
                                    &&bound.equals(CityLifeCodec.encode(city)),"An enrolled shop cannot switch suppliers");
                }
                helper.assertTrue(foodBefore.equals(foodOwner.economy().toJson())&&city.totalGold()==initialCityMoney
                                &&city.business(STORE).stock().get(CityLifeState.Good.BREAD)==initialReceiver
                                &&foodOwner.economy().pendingCitySupply(STORE)==null,
                        "Commands preserve finite stock, money and the original owners and never reserve a delivery");
                com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_ENROLLMENT_PASS source={} pilot={} same_owners=true read_only_inspection=true durable_binding={} no_shipment=true",
                        System.getenv().getOrDefault("GITHUB_SHA","local"),enabled,enabled);
            }catch(Exception failure){throw new AssertionError("Native enrollment command qualification failed",failure);}
            finally{server.setSingleplayerProfile(previousOwner);}
        }

        private FoodSavedData foodFixture(){
            var value=new FoodSavedData();value.settings(new FoodSettings(true,FoodSettings.Hunger.NORMAL));value.automaticCitySupply(automatic);
            var food=value.economy();food.tick(level.getGameTime(),0,FoodEconomy.UNLOADED);
            var position=FoodRuntime.position(level,source.counter());
            food.addBusiness(source.id(),FoodEconomy.BusinessKind.WAREHOUSE,"Automatic city warehouse",position,1000,128,0);
            food.addCitizen(driver,"Automatic city courier",FoodEconomy.CitizenKind.CIVILIAN,FoodRuntime.position(level,source.loadingDock()),100);
            helper.assertTrue(food.assignWorker(driver,source.id(),FoodEconomy.WorkerRole.DRIVER,0,0)
                            &&food.importStock(source.id(),BREAD,16),"The declared fixture owns a finite shipment stock and original employee");
            // Initial paid employment is setup. No shipment, receiver receipt,
            // supplier acknowledgement or simulated physical arrival is made.
            food.tick(level.getGameTime(),128,FoodEconomy.UNLOADED);
            var envelope=value.save(new CompoundTag(),level.registryAccess());var row=new CompoundTag();
            row.putString("id",district.id);row.putString("dimension",district.dimension);row.putLong("origin",district.origin.asLong());
            row.putString("fingerprint",district.fingerprint);row.putInt("cursor",district.plan().placements().size());row.putBoolean("commissioned",true);
            envelope.getList("districts",Tag.TAG_COMPOUND).add(row);
            envelope.getList("materialized",Tag.TAG_STRING).add(StringTag.valueOf(driver.toString()));
            var result=FoodSavedData.load(envelope,level.registryAccess());
            helper.assertTrue(result.healthy()&&result.economy().business(source.id()).workers().getFirst().onDuty(),
                    "The fixture uses a normally decoded commissioned owner and an actually paid worker");return result;
        }

        private void prepareScene(){
            var placements=new LinkedHashMap<BlockPos,BlockState>();
            for(var block:warehouse.placements())placements.put(block.position(),block.state());
            for(int x=shop.footprint().minX();x<=shop.footprint().maxX();x++)for(int z=shop.footprint().minZ();z<=shop.footprint().maxZ();z++)
                for(int y=shop.minimumY();y<=shop.maximumY();y++){
                    var state=ModernFacilityTemplates.block(shop,x,y,z);if(state!=null)placements.put(new BlockPos(x,y,z),state);
                }
            // A short public footpath joins the existing front service lane
            // to the actual shop entrance; there are no hidden arrival pads.
            for(int x=source.loadingDock().getX()-2;x<=source.loadingDock().getX()+2;x++)
                for(int z=shop.entrance().getZ()+1;z<source.floorOrigin().getZ()-5;z++)
                    placements.put(new BlockPos(x,source.floorOrigin().getY(),z),Blocks.SMOOTH_STONE.defaultBlockState());
            for(var entry:placements.entrySet()){
                var pos=entry.getKey();var original=level.getBlockState(pos);
                helper.assertTrue(level.getBlockEntity(pos)==null&&(original.isAir()||original.canBeReplaced())&&original.getFluidState().isEmpty(),
                        "The disposable fixture must not replace an occupied scene: "+pos);
                scene.put(pos.immutable(),original);
            }
            helper.assertTrue(FoodDistrictBuilder.preflight(level,warehouse).allowed(),"The actual warehouse template passes its native whole-site preflight");
            int cursor=0;
            while(cursor<warehouse.placements().size()){
                var progress=FoodDistrictBuilder.placeStep(level,warehouse,cursor,FoodDistrictBuilder.MAX_BLOCKS_PER_STEP);
                helper.assertTrue(progress.nextBlock()>cursor,"The original bounded warehouse construction must progress");cursor=progress.nextBlock();
            }
            for(var entry:placements.entrySet())if(!level.getBlockState(entry.getKey()).equals(entry.getValue()))
                helper.assertTrue(level.setBlock(entry.getKey(),entry.getValue(),2),"Native fixture block placement was refused");
        }

        void observe(){
            if(closed||began<0)return;
            try{
                long now=level.getGameTime();var food=foodOwner.economy();
                helper.assertTrue(FoodRuntime.data(server)==foodOwner&&SocietyServices.publishedNativeOwner(server).orElseThrow()==societyOwner
                                &&SocietyServices.publishedCityState(server).orElseThrow()==city,"Automatic work must retain both original fixture owner identities");
                helper.assertTrue(level.getEntity(driver)==body&&body.isAlive()&&!body.isPassenger()&&!body.isNoAi(),
                        "Every leg uses the same living native courier body");
                double movement=body.position().distanceTo(previousPosition);
                helper.assertTrue(movement<1,"A courier tick must follow native walking, without relocating its body");
                walked+=movement;previousPosition=body.position();
                helper.assertTrue(food.citizens().size()==1,"The isolated food fixture must not adopt unrelated actors");
                boolean docked=FoodWorldActors.cityCourierAtDock(level,driver,source.id(),source.loadingDock(),shop.entrance());
                for(var journey:journeys)if(journey.paidSaved>=0&&journey.returned<0&&docked){
                    helper.assertTrue(now>journey.paidSaved&&journey.arrivalPosition!=null&&body.position().distanceToSqr(journey.arrivalPosition)>25,
                            "A paid courier must physically return from the receiver before another pickup");
                    journey.returned=now;com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_CYCLE_RETURN sequence={} tick={}",journey.manifest.sequence(),now);
                }
                var pending=food.pendingCitySupply(STORE);
                if(automatic&&!dispatchQualified&&pending==null&&city.hasFiniteFoodSupplier(STORE,source.id())){
                    var worker=food.business(source.id()).workers().getFirst();
                    var before=food.toJson();String beforeCity=CityLifeCodec.encode(city);
                    helper.assertTrue(!new FoodRuntime.NativeGate(server,foodOwner).deliveryDispatchAllowed(worker),
                            "An eligible funded City order gets a returning native driver's next dispatch opportunity");
                    var door=shop.entrance();var original=level.getBlockState(door);
                    level.setBlockAndUpdate(door,Blocks.STONE.defaultBlockState());
                    try{helper.assertTrue(new FoodRuntime.NativeGate(server,foodOwner).deliveryDispatchAllowed(worker),
                            "A blocked City doorway cannot hold the native Food dispatcher");}
                    finally{level.setBlockAndUpdate(door,original);}
                    var settings=foodOwner.settings();foodOwner.settings(new FoodSettings(false,settings.hunger()));
                    try{helper.assertTrue(new FoodRuntime.NativeGate(server,foodOwner).deliveryDispatchAllowed(worker),
                            "A disabled City supply controller cannot hold the native Food dispatcher");}
                    finally{foodOwner.settings(settings);}
                    helper.assertTrue(before.equals(food.toJson())&&beforeCity.equals(CityLifeCodec.encode(city)),
                            "Dispatch preflights never reserve cargo, change balances or allocate a sequence");
                    dispatchQualified=true;
                }
                if(pending!=null&&journeys.stream().noneMatch(journey->journey.manifest.equals(pending))){
                    helper.assertTrue(enabled&&journeys.size()<2&&docked&&food.now()%CitySupplySchedule.INTERVAL_TICKS==0,
                            "Only the native bounded scheduler can admit a docked local order");
                    if(!journeys.isEmpty())helper.assertTrue(journeys.getLast().paidSaved>=0&&journeys.getLast().returned>=0,
                            "A subsequent shipment must follow the previous saved payment and physical return");
                    helper.assertTrue(pending.commodity().equals(BREAD)&&pending.quantity()==8&&pending.source().equals(source.id())
                                    &&pending.position().equals(FoodRuntime.position(level,shop.entrance()))
                                    &&food.shipments().size()==1&&food.shipments().getFirst().courier().equals(driver)
                                    &&food.shipments().getFirst().status()==FoodEconomy.ShipmentStatus.WAITING_FOR_PICKUP
                                    &&FoodSavedData.primaryCitySupplyEvidence(dataDirectory,level.registryAccess(),pending)==CitySupplyRecovery.Source.RESERVED,
                            "Each admitted original cargo is saved before the actual pickup gate can release it");
                    if(automatic)helper.assertTrue(city.hasFiniteFoodSupplier(STORE,source.id())
                            &&SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow().hasFiniteFoodSupplier(STORE,source.id())
                            &&FoodSavedData.readPrimary(dataDirectory,level.registryAccess()).orElseThrow().automaticCitySupply(),
                            "Automatic selection must independently persist the original binding and policy before cargo exists");
                    journeys.add(new Journey(pending,now));
                    com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_CYCLE_ADMIT sequence={} tick={} commodity={} quantity={}",pending.sequence(),now,pending.commodity(),pending.quantity());
                }
                for(var journey:journeys)if(journey.manifest.equals(pending)&&journey.arrived<0
                        &&body.distanceToSqr(Vec3.atBottomCenterOf(shop.entrance()))<=FoodWorldActors.CITY_ARRIVAL_RADIUS*FoodWorldActors.CITY_ARRIVAL_RADIUS){
                    helper.assertTrue(body.distanceToSqr(Vec3.atBottomCenterOf(source.loadingDock()))>25,
                            "The original body must leave the dock and physically reach the real receiver entrance");
                    journey.arrived=now;journey.arrivalPosition=body.position();
                    com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_CYCLE_ARRIVE sequence={} tick={}",journey.manifest.sequence(),now);
                }
                if(food.now()!=lastCheckpoint){
                    lastCheckpoint=food.now();checkSavedStages(now);
                }
                long received=journeys.stream().filter(j->j.receivedSaved>=0).mapToLong(j->j.manifest.payment()).sum();
                long paid=journeys.stream().filter(j->j.paidSaved>=0).mapToLong(j->j.manifest.payment()).sum();
                int receivedUnits=journeys.stream().filter(j->j.receivedSaved>=0).mapToInt(j->j.manifest.quantity()).sum();
                helper.assertTrue(food.business(source.id()).stock().getOrDefault(BREAD,0)==initialSource-journeys.size()*8
                                &&city.business(STORE).stock().getOrDefault(CityLifeState.Good.BREAD,0)==initialReceiver+receivedUnits,
                        "Source reservation and receiver intake must account for every original loaf");
                helper.assertTrue(food.totalMoney()==initialFoodMoney+paid&&city.totalGold()==initialCityMoney-received
                                &&city.externalOutflow()==received&&food.completedDeliveries()==journeys.stream().filter(j->j.paidSaved>=0).count(),
                        "Each exact saved invoice pays once; ordinary worker wages conserve the original food accounts");
                if(now-began>=200&&(now-began)/200!=lastDiagnostic){
                    lastDiagnostic=(now-began)/200;com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_CYCLE_PROGRESS {}",diagnostic());
                }
                if(!enabled&&now-began>=440){
                    helper.assertTrue(food.now()>began&&journeys.isEmpty()&&pending==null&&food.latestCitySupplyAcknowledgement(STORE)==null
                                    &&city.business(STORE).lastFoodIntake()==null&&docked,
                            "The default-off pilot remains inert across two real scheduler intervals with an eligible original driver");
                    finish(now);return;
                }
                if(enabled&&journeys.size()==2&&journeys.getLast().returned>=0&&now-journeys.getLast().paidSaved>=220){
                    helper.assertTrue(pending==null&&food.completedDeliveries()==2&&walked>36
                                    &&food.business(source.id()).stock().getOrDefault(BREAD,0)==0
                                    &&city.business(STORE).stock().getOrDefault(CityLifeState.Good.BREAD,0)==32
                                    &&food.totalMoney()+city.totalGold()==initialFoodMoney+initialCityMoney,
                            "Two automatic settlements and real returns conserve all food and money without another reservation");
                    finish(now);
                }
            }catch(Exception|Error failure){
                com.mojang.logging.LogUtils.getLogger().error("HG_CITY_FOOD_CYCLE_FAILED {}",diagnostic(),failure);
                try{close();}catch(Throwable cleanup){failure.addSuppressed(cleanup);}
                throw new AssertionError("Automatic city-food cycle failed",failure);
            }
        }

        private void checkSavedStages(long now){
            var food=foodOwner.economy();var diskFood=FoodSavedData.readPrimary(dataDirectory,level.registryAccess()).orElseThrow();
            var diskCity=SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow();
            for(var journey:journeys){
                var manifest=journey.manifest;var receipt=CitySupplyCoordinator.receipt(manifest);
                var evidence=diskFood.economy().citySupplyEvidence(manifest);
                if(journey.readySaved<0&&evidence==CitySupplyRecovery.Source.READY){
                    helper.assertTrue(journey.arrived>=0&&now>=journey.arrived&&manifest.equals(food.readyCitySupply(manifest.shipmentId())),
                            "The saved ready checkpoint follows the observed real arrival and original travel timer");journey.readySaved=now;
                }
                if(journey.receivedSaved<0&&receipt.equals(city.business(STORE).lastFoodIntake())){
                    // Autosave can persist READY immediately before the
                    // scheduler saves the receiver, so both durable states
                    // may first be observed in this same helper tick.
                    helper.assertTrue(journey.readySaved>=0&&now>=journey.readySaved&&journey.arrived>=0
                                    &&receipt.equals(diskCity.business(STORE).lastFoodIntake())&&evidence==CitySupplyRecovery.Source.READY,
                            "Receiver stock, debit and receipt retain exact primary READY evidence and observed physical arrival before supplier payment");
                    journey.receivedSaved=now;
                }
                if(journey.paidSaved<0&&manifest.equals(food.latestCitySupplyAcknowledgement(STORE))){
                    helper.assertTrue(journey.receivedSaved>=0&&now>journey.receivedSaved&&receipt.equals(diskCity.business(STORE).lastFoodIntake())
                                    &&evidence==CitySupplyRecovery.Source.RETIRED&&food.pendingCitySupply(STORE)==null,
                            "The automatic acknowledgement retires and saves original cargo after its matching saved receiver receipt");
                    journey.paidSaved=now;
                    com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_CYCLE_PAID sequence={} tick={}",manifest.sequence(),now);
                }
            }
        }

        private void finish(long now)throws Exception{
            var value=new JsonObject();value.addProperty("source_sha",System.getProperty("huntersgates.roadHandlingSource","local"));
            value.addProperty("scenario","commissioned_local_automatic_cycle");value.addProperty("pilot_enabled",Boolean.getBoolean("huntersgates.cityFoodLocalPilot"));
            value.addProperty("automatic_selection",automatic);value.addProperty("effective_delivery_enabled",enabled);
            value.addProperty("automatic_supplier_saved",automatic&&city.hasFiniteFoodSupplier(STORE,source.id())
                    &&SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow().hasFiniteFoodSupplier(STORE,source.id()));
            value.addProperty("completed_deliveries",foodOwner.economy().completedDeliveries());
            value.addProperty("source_initial",initialSource);value.addProperty("source_final",foodOwner.economy().business(source.id()).stock().getOrDefault(BREAD,0));
            value.addProperty("receiver_initial",initialReceiver);value.addProperty("receiver_final",city.business(STORE).stock().getOrDefault(CityLifeState.Good.BREAD,0));
            value.addProperty("money_initial",initialFoodMoney+initialCityMoney);value.addProperty("money_final",foodOwner.economy().totalMoney()+city.totalGold());
            value.addProperty("original_driver_uuid",driver.toString());value.addProperty("original_driver_preserved",level.getEntity(driver)==body);
            value.addProperty("actual_return_observed",!journeys.isEmpty()&&journeys.stream().allMatch(journey->journey.returned>=0));
            value.addProperty("walked_distance",walked);value.addProperty("began_world_tick",began);value.addProperty("finished_world_tick",now);
            value.addProperty("elapsed_world_ticks",now-began);value.addProperty("scheduler_interval_ticks",CitySupplySchedule.INTERVAL_TICKS);
            if(automatic)helper.assertTrue(dispatchQualified,"Automatic supply must exercise native dispatch eligibility and closure controls");
            value.addProperty("native_dispatch_controls",dispatchQualified);
            value.addProperty("checkpoint_tick_semantics","first_observed_world_ticks_not_write_timestamps");
            var observations=new JsonArray();journeys.forEach(journey->observations.add(journey.json()));value.add("journeys",observations);
            close();helper.assertTrue(cleanupVerified,"The fixture must restore its original owners, files, publications, scene and tickets before success");
            value.addProperty("cleanup_verified",true);
            Files.writeString(resultPath,new GsonBuilder().setPrettyPrinting().create().toJson(value)+"\n");
            com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_PILOT_RESULT {}",value);
            helper.succeed();
        }

        String diagnostic(){
            long missing=tickets.stream().filter(chunk->level.getChunkSource().getChunkNow(chunk.x,chunk.z)==null).count();
            return "pilot="+enabled+" tick="+level.getGameTime()+" began="+began+" setup="+helper.getTick()+" missing="+missing
                    +" readiness="+NativeFixtureReadiness.describe(level,movementChunks,source.loadingDock().getY(),setupStarted)
                    +" journeys="+journeys.stream().map(j->j.json().toString()).toList()
                    +" body="+(body==null?"absent":body.position()+"/alive="+body.isAlive()+"/noAI="+body.isNoAi()+"/passenger="+body.isPassenger())
                    +" shipment="+(foodOwner==null?"unprepared":foodOwner.economy().shipments());
        }

        private Slot slot(Class<?> type,String name,Object key)throws Exception{
            var field=type.getDeclaredField(name);field.setAccessible(true);var result=new Slot((Map<?,?>)field.get(null),key);
            slots.add(result);return result;
        }
        private void captureOwner(Map<String,SavedData> cache,Map<String,SavedData> before,String name,SavedData original)throws Exception{
            slots.add(new Slot(cache,name,before.containsKey(name),before.get(name)));
            var path=((WorkshopDataStorageAccessor)(Object)level.getDataStorage()).huntersgates$dataFile(name).toPath();
            owners.add(new OwnerSnapshot(original,original==null?null:original.save(new CompoundTag(),level.registryAccess()),
                    original!=null&&original.isDirty(),FileState.capture(path),FileState.capture(path.resolveSibling(path.getFileName()+"_old"))));
        }
        private void saveInitial(SavedData owner,Path path)throws Exception{
            owner.setDirty();owner.save(path.toFile(),level.registryAccess());IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(!owner.isDirty()&&Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS),"The original native save must create the fixture's primary checkpoint");
        }

        @Override public void close(){
            if(closed)return;closed=true;
            Throwable failure=null;
            try{IOUtilities.waitUntilIOWorkerComplete();}catch(Throwable error){failure=error;}
            if(foodOwner!=null)FoodCollectionTeams.clear(foodOwner);
            if(body!=null)body.discard();
            for(int i=slots.size()-1;i>=0;i--)try{slots.get(i).restore();}catch(Throwable error){failure=append(failure,error);}
            if(leases!=null)try{leases.restore();}catch(Throwable error){failure=append(failure,error);}
            for(var owner:owners)try{owner.primary.restore();owner.backup.restore();}catch(Throwable error){failure=append(failure,error);}
            for(var entry:scene.entrySet())try{level.setBlock(entry.getKey(),entry.getValue(),2);}catch(Throwable error){failure=append(failure,error);}
            for(var chunk:tickets)try{level.getChunkSource().removeRegionTicket(TICKET,chunk,2,ticketOwner,true);}catch(Throwable error){failure=append(failure,error);}
            if(destruction!=null)try{destruction.close();}catch(Throwable error){failure=append(failure,error);}
            try{
                for(var slot:slots)if(!slot.restored())throw new AssertionError("An original runtime/cache/publication slot was not restored");
                if(leases!=null&&!leases.restored())throw new AssertionError("Original food menu lease entries were not restored");
                for(var owner:owners)owner.verify(level.registryAccess());
                for(var entry:scene.entrySet())if(!level.getBlockState(entry.getKey()).equals(entry.getValue()))
                    throw new AssertionError("An original native scene block was not restored: "+entry.getKey());
                if(body!=null&&!body.isRemoved())throw new AssertionError("The fixture courier body was not removed");
            }catch(Throwable error){failure=append(failure,error);}
            if(failure!=null)throw new AssertionError("Native city-food fixture cleanup failed",failure);
            cleanupVerified=true;
        }
    }

    private static Throwable append(Throwable first,Throwable next){if(first==null)return next;first.addSuppressed(next);return first;}
    private static final class MapSnapshot {
        final Map<Object,Object> map,previous;
        @SuppressWarnings("unchecked") MapSnapshot(Map<?,?> map){
            this.map=(Map<Object,Object>)(Map<?,?>)map;previous=new LinkedHashMap<>(this.map);
        }
        void clear(){map.clear();}
        void restore(){map.clear();map.putAll(previous);}
        boolean restored(){return map.size()==previous.size()&&previous.entrySet().stream()
                .allMatch(entry->map.containsKey(entry.getKey())&&map.get(entry.getKey())==entry.getValue());}
    }
    private static final class Slot {
        final Map<Object,Object> map;
        final Object key,previous;
        final boolean present;
        Slot(Map<?,?> map,Object key){this(map,key,map.containsKey(key),map.get(key));}
        @SuppressWarnings("unchecked") Slot(Map<?,?> map,Object key,boolean present,Object previous){
            this.map=(Map<Object,Object>)(Map<?,?>)map;this.key=key;this.present=present;this.previous=previous;
        }
        void put(Object value){map.put(key,value);}
        void remove(){map.remove(key);}
        void restore(){if(present)map.put(key,previous);else map.remove(key);}
        boolean restored(){return map.containsKey(key)==present&&map.get(key)==previous;}
    }
    private record FileState(Path path,byte[] bytes,FileTime modified){
        static FileState capture(Path path)throws Exception{
            if(Files.notExists(path,LinkOption.NOFOLLOW_LINKS))return new FileState(path,null,null);
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>768L*1024*1024)
                throw new AssertionError("Cannot preserve the original native checkpoint "+path);
            return new FileState(path,Files.readAllBytes(path),Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS));
        }
        void restore()throws Exception{
            if(bytes==null)Files.deleteIfExists(path);else{Files.write(path,bytes);Files.setLastModifiedTime(path,modified);}
        }
        boolean restored()throws Exception{
            return bytes==null?Files.notExists(path,LinkOption.NOFOLLOW_LINKS)
                    :Arrays.equals(bytes,Files.readAllBytes(path))&&modified.equals(Files.getLastModifiedTime(path,LinkOption.NOFOLLOW_LINKS));
        }
    }
    private record OwnerSnapshot(SavedData original,CompoundTag tag,boolean dirty,FileState primary,FileState backup){
        void verify(HolderLookup.Provider registries)throws Exception{
            if(original!=null&&(!tag.equals(original.save(new CompoundTag(),registries))||dirty!=original.isDirty()))
                throw new AssertionError("An original native owner changed during the isolated cycle");
            if(!primary.restored()||!backup.restored())throw new AssertionError("Original native primary or backup bytes/mtime were not restored");
        }
    }
}
