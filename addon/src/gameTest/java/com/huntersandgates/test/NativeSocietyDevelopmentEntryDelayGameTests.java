package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite causal components for the two observed long holds in candidate19.
 * Original six-template/road geometry, paid prefix and one initial body pose
 * are declared inputs. All later motion, pickup, attendance and one paid
 * placement use original owners. No completed shop, natural prefix, native
 * profession/schedule reproduction or full-world generation is claimed for
 * the original45/105 controls. The separate54 control explicitly supplies
 * the observed librarian job memory once during the actual native WORK
 * window; it does not claim to replay the historical Brain instance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentEntryDelayGameTests {
    private NativeSocietyDevelopmentEntryDelayGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_wall_corner_delay",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void actualWallCornerPoseMustReachOnePaidCellThroughNativeMovement(GameTestHelper helper)throws Exception{
        new Work(helper,45).start();
    }
    @GameTest(template="empty",batch="huntersgates_development_supplier_entry_delay",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void supplierPickupMustReachOriginalEntranceAndOnePaidCell(GameTestHelper helper)throws Exception{
        new Work(helper,105).start();
    }
    /** Declared native Brain inputs reproduce the observed work-path conflict;
     * its schedule and every subsequent movement remain ordinary native ticks. */
    @GameTest(template="empty",batch="huntersgates_development_brain_arrival",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void retiredWorkEndpointMustFinishWhileNativeVillagerWorkBrainRemainsActive(GameTestHelper helper)throws Exception{
        new Work(helper,54).start();
    }
    @GameTest(template="empty",batch="huntersgates_development_brain_endpoint_handoff",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void initiallySelectedWorkEndpointMustFinishAcrossNativeBrainHandoff(GameTestHelper helper)throws Exception{
        if(Boolean.getBoolean("huntersgates.developmentEntryNaturalLateSetup")){
            // Focused diagnostic: wait for an actual native late-day phase.
            // No clock, original readiness window or gameplay budget changes.
            helper.startSequence().thenWaitUntil(()->{
                long phase=Math.floorMod(helper.getLevel().getDayTime(),24_000);
                long minimum=Math.clamp(Long.getLong("huntersgates.developmentEntryNaturalSetupMinimumTick",0L),0,200_000);
                helper.assertTrue(helper.getLevel().getGameTime()>=minimum&&phase>=9_000&&phase<10_000,
                        "Await original native late-day preparation phase and declared diagnostic age");
            }).thenExecute(()->{try{new Work(helper,54,true).start();}catch(Exception failure){throw new IllegalStateException(failure);}});
        }else new Work(helper,54,true).start();
    }
    private static final class Work implements AutoCloseable {
        final GameTestHelper helper;
        final int prefix,inputs;
        final boolean initialWorkSelection;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final CityLifeState state;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final List<Map<String,Object>> early=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final long setupStarted=System.nanoTime();
        // Passive preparation operands only. The original readiness predicate,
        // 30-second wall guard, native clocks and 600-tick gameplay stay unchanged.
        long readinessStartedNanos=-1,readinessInitialGame=-1,readinessInitialDay=-1;
        long readinessChecks,readinessGame=-1,readinessDay=-1,firstReadyGame=-1;
        boolean readinessChunks,readinessWorkWindow,readinessAll;
        InfrastructurePlan plan;
        InfrastructureSavedData infrastructure;
        RoadConstructionPlan road;
        RoadVehicleRoute.Path path;
        InfrastructurePlan.Facility source,civic,target,supermarket,restaurant;
        Map<ServerLevel,Object> activeRoads;
        Object previousRoads;
        boolean roadsInstalled,closed,passed,published,pickedUp,sawEntrancePath,entered,entranceArrived;
        List<DevelopmentBlueprint.Step> steps;
        CityLifeState.Civilian worker;
        CityLifeState.DevelopmentProject project;
        CityLifeState.Business company;
        BarrelBlockEntity stock,commissioningCustody;
        ItemStack commissionedTool=ItemStack.EMPTY;
        TestHunters observer;
        Villager body;
        Vec3 initial,previous;
        Method present;
        long money,escrow,supplierValue,inflow,outflow,started=-1;
        Map<String,Long> initialFinancialBoundary=Map.of();
        double walked,largestStep;
        int observations;
        boolean competingBrainObserved;
        Path selectedBeforeBrain;

        Work(GameTestHelper helper,int prefix)throws Exception{this(helper,prefix,false);}
        Work(GameTestHelper helper,int prefix,boolean initialWorkSelection)throws Exception{
            this.helper=helper;this.prefix=prefix;this.initialWorkSelection=initialWorkSelection;inputs=prefix==105?4:1;
            fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;state=fixture.state;
            try{
                state.density(0);createPlans();buildOriginalGeometry();state.bind(plan.fingerprint());
                for(var f:plan.facilities())if(!f.municipalDevelopmentLot()){
                    helper.assertTrue(InfrastructureServer.isReady(level,f.id()),"Every existing facility retains original physical readiness");
                    helper.assertTrue(state.registerFacility(f.id(),f.kind().name(),0,0,f.address()),"Original owners register the declared existing facilities once");
                }
                steps=DevelopmentBlueprint.steps(target);
                helper.assertTrue(steps.size()==393&&InfrastructureGeneration.developmentClear(level,target,steps,0),
                        "The original reserved shop begins without any paid superstructure");
                for(var c:state.civilians())field(c,"routine",CityLifeState.Routine.SHELTERED);
                int sales=0;for(var c:state.civilians())if(sales<16&&state.purchaseNecessities(c.id(),supermarket.id(),2))sales++;
                helper.assertTrue(sales==16,"Finite existing resident funds and original retail goods produce actual development demand");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"The workforce is an existing original resident employed by the original workshop");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);
                field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));project=state.development();company=state.business(source.id());
                helper.assertTrue(project!=null&&worker.id().equals(project.worker())&&project.anchor().equals(source.id())&&project.escrow()==5393,
                        "Original demand, utilities, public funds and worker selection admit the unchanged local project");
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                if(stock!=null){
                    int existing=0;for(int slot=0;slot<stock.getContainerSize();slot++)existing+=stock.getItem(slot).getCount();
                    helper.assertTrue(existing==1&&stock.getItem(0).getCount()==1
                                    &&ItemStack.isSameItemSameComponents(stock.getItem(0),new ItemStack(Items.IRON_PICKAXE)),
                            "Original native generation contributes exactly its one plain commissioned pickaxe before declared construction inputs");
                    var retained=new BlockPos(source.footprint().minX()+4,source.groundY()+1,source.footprint().maxZ()-3);
                    commissioningCustody=level.getBlockEntity(retained) instanceof BarrelBlockEntity barrel?barrel:null;
                    helper.assertTrue(commissioningCustody!=null&&commissioningCustody!=stock&&commissioningCustody.isEmpty(),
                            "A distinct existing original workshop barrel provides empty native custody for the commissioned tool");
                    commissionedTool=stock.getItem(0).copy();
                    commissioningCustody.setItem(0,stock.removeItem(0,1));stock.setChanged();commissioningCustody.setChanged();
                }
                helper.assertTrue(stock!=null&&stock.isEmpty(),"The original supplier barrel starts empty before declared finite inputs");
                var materials=new LinkedHashMap<Item,Integer>();for(int i=0;i<prefix;i++)materials.merge(steps.get(i).item(),1,Integer::sum);
                materials.merge(steps.get(prefix).item(),inputs,Integer::sum);int slot=0;
                for(var e:materials.entrySet())for(int left=e.getValue();left>0;left-=e.getKey().getDefaultMaxStackSize())
                    stock.setItem(slot++,new ItemStack(e.getKey(),Math.min(left,e.getKey().getDefaultMaxStackSize())));
                helper.assertTrue(slot<=stock.getContainerSize(),"Only exact finite prefix and next-batch input items enter original native storage");
                long before=state.totalGold();
                for(int i=0;i<prefix;i++){
                    var item=removeOne(steps.get(i).item());
                    helper.assertTrue(item.getCount()==1&&InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),
                            "Each explicitly declared paid-prefix step consumes one native item through the original writer");
                }
                field(project,"cursor",prefix);field(project,"escrow",project.escrow()-prefix);field(company,"cash",company.cash()+prefix);
                helper.assertTrue(state.totalGold()==before,"Declared prefix labor transfers actual escrow into the original supplier account");
                if(prefix==45||prefix==54){
                    var held=removeOne(Items.WHITE_CONCRETE);helper.assertTrue(held.getCount()==1,"One actual remaining source item becomes the declared carried component input");
                    field(project,"cargoItem",key(held.getItem()));field(project,"cargoCount",1);pickedUp=true;
                }
                helper.assertTrue((prefix==45&&steps.get(prefix).position().equals(new BlockPos(target.footprint().minX()+2,target.groundY()+1,target.footprint().minZ()+12)))
                        ||(prefix==54&&steps.get(prefix).position().equals(new BlockPos(target.footprint().minX()+8,target.groundY()+1,target.footprint().minZ()+13)))
                        ||(prefix==105&&steps.get(prefix).position().equals(new BlockPos(target.footprint().minX()+1,target.groundY()+2,target.footprint().minZ()+14))),
                        "The diagnostic retains the exact original wall or iron-bar step from the archived failed journey");
                present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(0,0,-4)));level.addNewPlayer(observer.player);
                money=state.totalGold();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();inflow=state.externalInflow();outflow=state.externalOutflow();
                if(initialWorkSelection){initialFinancialBoundary=financialBoundary();CityExternalFlowObservation.begin(state);}
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void createPlans() throws ReflectiveOperationException {
            int x = 1_220_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 128) * 1_024;
            int z = 1_220_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 128) * 1_024;
            var countries = List.of(new Country(0, "Full shop fixture", "Council", "Association",
                    new Bounds(x - 1_024, z - 1_024, x + 1_024, z + 1_024),
                    List.of(new City(0, "Declared component street", x + 8, z + 8, 64, true)), Policy.defaults()));
            var terrain = CityTerrainSurvey.survey(23, countries, (px, pz) -> new CityTerrainSurvey.Heights(72, 72));
            var cities = CitySitePlan.of(23, terrain.countries());
            var graph = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain);
            int grade = InfrastructurePlan.initialCityGrade(terrain.decisions().getFirst());
            var facilities = new ArrayList<InfrastructurePlan.Facility>();
            facilities.add(facility(FacilityKind.WORKSHOP, x + 24, z - 8, grade, Direction.WEST, InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.SHOP, x - 16, z, grade, Direction.EAST, InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.GOVERNMENT, x + 24, z + 64, grade, Direction.NORTH, InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.SUPERMARKET, x - 128, z + 112, grade, Direction.NORTH, InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.RESTAURANT, x + 128, z + 112, grade, Direction.NORTH, InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.APARTMENT, x + 192, z + 112, grade, Direction.NORTH, InfrastructurePlan.TEMPLATE_POLICY));
            facilities.sort(Comparator.comparing(InfrastructurePlan.Facility::id));
            var constructor = InfrastructurePlan.class.getDeclaredConstructor(long.class, String.class, String.class, List.class, List.class, List.class);
            constructor.setAccessible(true);
            plan = (InfrastructurePlan)constructor.newInstance(23L, cities.fingerprint(), graph.fingerprint(), facilities, List.of(), List.of());
            plan = RoadGradeAdmission.fit(plan, graph, cities, terrain, List.of(), terrain.countries());
            var access = RoadAccessPlanner.create(graph, List.of(), plan, terrain.countries(), terrain);
            road = RoadConstructionPlan.create(graph, cities, terrain, access, List.of(), (px, pz) -> new CityTerrainSurvey.Heights(70, 70));
            source = plan.repairSupplier().orElseThrow();
            civic = ofKind(FacilityKind.GOVERNMENT); target = ofKind(FacilityKind.SHOP);
            supermarket = ofKind(FacilityKind.SUPERMARKET); restaurant = ofKind(FacilityKind.RESTAURANT);
            path = new RoadVehicleRoute(road).route(point(source), point(target)).orElseThrow();
            helper.assertTrue(path.distance() == 25 && source.entrance().distSqr(target.entrance()) == 625,
                    "Original planners admit the unchanged 25-block road between original workshop and reserved shop entrances");
        }

        private InfrastructurePlan.Facility ofKind(FacilityKind kind) {
            return plan.facilities().stream().filter(f -> f.kind() == kind).findFirst().orElseThrow();
        }

        @SuppressWarnings("unchecked") private void buildOriginalGeometry() throws ReflectiveOperationException {
            chunks.addAll(RoadConstructionServer.requiredChunks(path.points()));
            for (var facility : plan.facilities()) {
                var box = facility.footprint();
                for (int x = Math.floorDiv(box.minX(), 16); x <= Math.floorDiv(box.maxX(), 16); x++)
                    for (int z = Math.floorDiv(box.minZ(), 16); z <= Math.floorDiv(box.maxZ(), 16); z++) chunks.add(ChunkPos.asLong(x, z));
            }
            // Loaded native pathfinding neighbors are an explicit fixture
            // prerequisite, not a production force-load or extra path surface.
            for (long key : List.copyOf(chunks)) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                chunks.add(ChunkPos.asLong(ChunkPos.getX(key) + dx, ChunkPos.getZ(key) + dz));
            infrastructure = InfrastructureSavedData.create(plan);
            var roads = RoadConstructionSavedData.create(road);
            int top = plan.facilities().stream().mapToInt(InfrastructurePlan.Facility::maximumY).max().orElseThrow();
            for (long key : chunks) {
                var position = new ChunkPos(key);
                if (!level.getForcedChunks().contains(key)) { level.setChunkForced(position.x, position.z, true); forced.add(key); }
                var chunk = RoadFurnitureGameTests.chunk(level, position);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                    for (int y = 64; y < 70; y++) chunk.setBlockState(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), false);
                RoadConstruction.build(chunk, road); InfrastructureGeneration.build(chunk, plan);
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++) {
                    final int px = x, pz = z;
                    if (road.surface(x, z).isEmpty() && plan.facilities().stream().noneMatch(f -> f.footprint().contains(px, pz))) continue;
                    for (int y = 64; y <= top; y++) {
                        var at = new BlockPos(x, y, z); level.setBlock(at, chunk.getBlockState(at), 2);
                        var original = chunk.getBlockEntity(at); var live = level.getBlockEntity(at);
                        if (original != null && live != null) live.loadWithComponents(original.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                    }
                }
                if (road.reservesChunk(position.x, position.z)) {
                    roads.markComplete(position.x, position.z, road);
                    level.getChunk(position.x, position.z).setData(RoadConstructionServer.CHUNK_PROOF, road.fingerprint());
                }
                if (plan.reservesChunk(position.x, position.z)) infrastructure.markComplete(position.x, position.z);
            }
            fixture.active.put(level, infrastructure);
            var field = RoadConstructionServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            activeRoads = (Map<ServerLevel, Object>)field.get(null);
            var constructor = Class.forName(RoadConstructionServer.class.getName() + "$Active").getDeclaredConstructor(
                    RoadConstructionPlan.class, RoadConstructionSavedData.class, RoadConstructionServer.Diagnostics.class, RoadSurfacePalette.class);
            constructor.setAccessible(true);
            previousRoads = activeRoads.put(level, constructor.newInstance(road, roads, new RoadConstructionServer.Diagnostics(true, 0, 0), RoadSurfacePalette.legacy()));
            roadsInstalled = true;
            TransportService.stopped(level.getServer());
            helper.assertTrue(RoadConstructionServer.isReady(level, path.points()), "Original physical road writes and exact chunk proofs satisfy ordinary route readiness");
        }

        private ItemStack removeOne(Item item){
            for(int slot=0;slot<stock.getContainerSize();slot++)if(stock.getItem(slot).is(item)){var taken=stock.removeItem(slot,1);stock.setChanged();return taken;}
            return ItemStack.EMPTY;
        }
        void start(){
            readinessStartedNanos=System.nanoTime();readinessInitialGame=level.getGameTime();readinessInitialDay=level.getDayTime();
            NativeFixtureReadiness.run(helper,"development_entry_delay_"+prefix,this::ready,600,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private boolean ready(){
            readinessChunks=NativeFixtureReadiness.ready(level,chunks,target.groundY()+1);
            readinessGame=level.getGameTime();readinessDay=level.getDayTime();readinessChecks++;
            long phase=Math.floorMod(readinessDay,24_000);
            readinessWorkWindow=prefix!=54||phase>=2_000&&phase<=8_000;
            readinessAll=readinessChunks&&readinessWorkWindow;
            if(readinessAll&&firstReadyGame<0)firstReadyGame=readinessGame;
            return readinessAll;
        }
        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"One ordinary native body represents the original engineer");
                body.setUUID(worker.id());body.setPersistenceRequired();
                initial=prefix==45?new Vec3(target.footprint().minX()+6.1104766182,target.groundY()+1,target.footprint().minZ()+8.371740481)
                        :prefix==54?new Vec3(target.footprint().minX()+7.0531960828,target.groundY()+1,target.footprint().minZ()+12.3287666843)
                        :new Vec3(source.footprint().minX()+2.0663698986,source.groundY()+1,source.footprint().minZ()+14.512499988);
                body.setPos(initial);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial fixture publication places the original worker at the captured pose");
                observe("initial_publication");return;
            }
            observe("before_step");
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()&&level.getEntity(worker.id())==body,
                    "The same original worker keeps ordinary independent native physics throughout the component");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            helper.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001,"Every later motion is bounded native movement above the original authored floor");
            helper.assertTrue(commissioningCustody!=null&&commissioningCustody.getItem(0).getCount()==1
                            &&ItemStack.isSameItemSameComponents(commissioningCustody.getItem(0),commissionedTool),
                    "The original commissioned pickaxe remains intact in separate native custody throughout the component");
            if(!published){
                if(!body.onGround())return;
                helper.assertTrue(body.position().distanceToSqr(initial)<1e-8,"Ordinary native gravity establishes the captured supported initial pose");
                if(prefix==45||prefix==54){
                    var at=prefix==45?new BlockPos(target.footprint().minX()+6,target.groundY()+1,target.footprint().minZ()+8)
                            :new BlockPos(target.footprint().minX()+7,target.groundY()+1,target.footprint().minZ()+12);
                    var center=Vec3.atBottomCenterOf(at);var goal=steps.get(prefix).position();
                    var hit=level.clip(new ClipContext(center.add(0,body.getEyeHeight(),0),Vec3.atCenterOf(goal),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
                    helper.assertTrue(!(Boolean)present.invoke(null,level,body,goal)&&center.distanceToSqr(Vec3.atCenterOf(goal))<=36
                                    &&body.distanceToSqr(center)>.25*.25&&(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(goal)),
                            "The actual recorded eye is obstructed while the nearby ideal center remains an original valid work stance");
                }else helper.assertTrue(!target.footprint().contains(body.getBlockX(),body.getBlockZ())&&cargo()==0&&remaining()==inputs,
                        "The original supplier pose starts outside the worksite with its four real items still in native storage");
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                if(prefix==54){
                    var jobSite=target.terminal();
                    helper.assertTrue(level.getBlockState(jobSite).is(Blocks.LECTERN)
                                    &&level.getPoiManager().exists(jobSite,poi->poi.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.LIBRARIAN)),
                            "The declared competing native job memory points at the actual original paid lectern and its real POI");
                    body.setVillagerData(body.getVillagerData().setProfession(VillagerProfession.LIBRARIAN));
                    body.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(level.dimension(),jobSite));
                    body.refreshBrain(level);
                    body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(jobSite,.5F,9));
                    helper.assertTrue(body.getBrain().isActive(Activity.WORK),
                            "The current unmodified native day schedule admits the declared librarian WORK Brain");
                    if(initialWorkSelection){
                        var physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                        var before=body.position();physical.invoke(null,level,state,worker,body);selectedBeforeBrain=body.getNavigation().getPath();
                        var endpoint=new BlockPos(target.footprint().minX()+7,target.groundY()+1,target.footprint().minZ()+12);
                        helper.assertTrue(selectedBeforeBrain!=null&&selectedBeforeBrain.canReach()&&!selectedBeforeBrain.isDone()
                                        &&selectedBeforeBrain.getNodeCount()==1&&selectedBeforeBrain.getTarget().equals(endpoint)
                                        &&selectedBeforeBrain.getEndNode().asBlockPos().equals(endpoint)&&body.position().equals(before)
                                        &&project.cursor()==prefix&&project.escrow()==escrow&&cargo()==1,
                                "One initial original work-owner selection installs the actual one-node floor path without movement, material consumption or payment");
                    }
                }
                published=true;started=level.getGameTime();
                observe("after_publication");return;
            }
            if(prefix==105&&cargo()>0)pickedUp=true;
            if(prefix==54){
                var brain=body.getBrain();var nativePath=brain.getMemory(MemoryModuleType.PATH).orElse(null);
                if(nativePath!=null&&nativePath.getTarget().equals(target.terminal().above()))competingBrainObserved=true;
                helper.assertTrue(brain.isActive(Activity.WORK)&&body.getVillagerData().getProfession()==VillagerProfession.LIBRARIAN
                                &&brain.getMemory(MemoryModuleType.JOB_SITE).map(p->p.pos().equals(target.terminal())).orElse(false),
                        "Native WORK activity, profession and original job-site memory remain active throughout local construction travel");
            }
            var active=body.getNavigation().getPath();
            if(active!=null&&active.getTarget().equals(target.entrance())&&active.canReach()&&active.getEndNode()!=null
                    &&active.getEndNode().asBlockPos().equals(target.entrance()))sawEntrancePath=true;
            if(target.footprint().contains(body.getBlockX(),body.getBlockZ()))entered=true;
            if(body.distanceToSqr(Vec3.atBottomCenterOf(target.entrance()))<=.25*.25)entranceArrived=true;
            helper.assertTrue(project.cursor()>=prefix&&project.cursor()<=prefix+1&&remaining()+cargo()+project.cursor()-prefix==inputs,
                    "Exact original source, sole carried custody and the one paid cell conserve all finite component inputs");
            helper.assertTrue(state.totalGold()==money&&state.externalInflow()==inflow&&state.externalOutflow()==outflow
                            &&project.escrow()==escrow-(project.cursor()-prefix)
                            &&company.cash()+company.totalWages()+stockValue()==supplierValue+(project.cursor()-prefix),
                    "Original city funds and supplier value settle only actual attended work, retaining ordinary wages and restock costs; "+financialObservation());
            helper.assertTrue(worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id()),
                    "The original supplier anchor keeps this component local without synthetic transport or arrival");
            if(project.cursor()==prefix)return;
            helper.assertTrue(pickedUp&&project.cursor()==prefix+1&&cargo()==inputs-1&&remaining()==0&&walked>0
                            &&body.onGround()&&(Boolean)present.invoke(null,level,body,steps.get(prefix).position()),
                    "Actual native movement reaches stable attendance before exactly one original item and one labor gold are consumed");
            if(prefix==105)helper.assertTrue(sawEntrancePath&&entranceArrived&&entered,
                    "An admitted exact original entrance path and actual arrival precede the native floor approach and paid work");
            if(prefix==54)helper.assertTrue(competingBrainObserved,
                    "The native Brain actually selected its competing lectern route before the construction endpoint finished");
            if(initialWorkSelection)helper.assertTrue(selectedBeforeBrain.isDone(),
                    "Native navigation actually retires the original selected endpoint without synthetic node advancement");
            for(var cell:steps.get(prefix).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The one paid original block survives native placement and neighbor updates");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null,
                    "A short causal component cannot commission the incomplete shop");
            passed=true;observe("one_paid_cell");close();helper.succeed();
        }
        private int cargo()throws ReflectiveOperationException{return ((Number)value(project,"cargoCount")).intValue();}
        private int remaining(){int count=0;for(int slot=0;slot<stock.getContainerSize();slot++)count+=stock.getItem(slot).getCount();return count;}
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        /** Read-only counterpart of the already reviewed original municipal
         * journey boundary. The original assertion below is unchanged: these
         * records diagnose a real outside payer, never excuse a new credit. */
        private Map<String,Long> financialBoundary(){
            long hunters=0,held=0,earnedCountryZero=0;
            for(var profile:fixture.data.allHunterProfiles())if(profile!=null&&profile.hunterId!=null)
                hunters=Math.addExact(hunters,profile.marketGold);
            long player=observer==null?0:com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player);
            var transport=TransportService.state(level.getServer());
            if(transport==null)throw new IllegalStateException("Original transport boundary disappeared during financial observation");
            for(var ticket:transport.trips()){
                held=Math.addExact(held,ticket.refundable());long remaining=ticket.paid();
                int completed=ticket.leg()+(ticket.status()==com.huntersandgates.transport.service.TransportState.Status.ARRIVED?1:0);
                for(int leg=0;leg<completed;leg++){
                    var route=transport.route(ticket.routes().get(leg));
                    if(route==null)throw new IllegalStateException("A completed paid native leg lost its original route");
                    long earned=Math.min(remaining,route.fare());remaining-=earned;
                    if(route.country()==0)earnedCountryZero=Math.addExact(earnedCountryZero,earned);
                }
            }
            var encoded=com.huntersandgates.transport.service.TransportCodec.encode(transport);
            for(String account:List.of("revenue","refunds"))
                for(var raw:encoded.getList(account,net.minecraft.nbt.Tag.TAG_COMPOUND))
                    held=Math.addExact(held,((net.minecraft.nbt.CompoundTag)raw).getLong("amount"));
            var result=new LinkedHashMap<String,Long>();result.put("city",state.totalGold());result.put("native_hunter_wallets",hunters);
            result.put("observer_wallet",player);result.put("transport_held",held);
            result.put("settled_completed_paid_legs_country_zero",earnedCountryZero-transport.revenue(0));
            result.put("total",Math.addExact(Math.addExact(state.totalGold(),hunters),Math.addExact(player,held)));
            return Map.copyOf(result);
        }
        private Map<String,Object> financialObservation(){
            var row=new LinkedHashMap<String,Object>();
            row.put("initial_money",money);row.put("current_money",state.totalGold());
            row.put("initial_inflow",inflow);row.put("current_inflow",state.externalInflow());
            row.put("initial_outflow",outflow);row.put("current_outflow",state.externalOutflow());
            row.put("initial_escrow",escrow);row.put("current_escrow",project.escrow());
            row.put("paid_cells",project.cursor()-prefix);row.put("initial_supplier_value",supplierValue);
            row.put("current_supplier_cash",company.cash());row.put("current_supplier_wages",company.totalWages());
            row.put("current_supplier_stock_value",stockValue());row.put("native_cycle",CityLifeService.cycle(level.getServer()));
            row.put("readiness_initial_game",readinessInitialGame);row.put("first_ready_game",firstReadyGame);
            row.put("original_external_flow_changes",CityExternalFlowObservation.snapshot(state));
            if(!initialFinancialBoundary.isEmpty()&&(state.totalGold()!=money||state.externalInflow()!=inflow||state.externalOutflow()!=outflow)){
                row.put("initial_original_account_boundary",initialFinancialBoundary);
                row.put("current_original_account_boundary",financialBoundary());
                var transport=TransportService.state(level.getServer());
                row.put("original_trip_count",transport.trips().size());
                row.put("original_paid_trip_samples",transport.trips().stream().filter(t->t.paid()>0).limit(8)
                        .map(t->Map.of("id",t.id().toString(),"actor",t.actor().toString(),"paid",t.paid(),
                                "refundable",t.refundable(),"status",t.status().name(),"leg",t.leg(),"routes",t.routes())).toList());
            }
            return row;
        }
        private void observe(String phase){
            if(body==null)return;
            var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("tick",level.getGameTime());row.put("day_time",level.getDayTime());row.put("entity_tick",body.tickCount);
            row.put("navigation_tick",readDiagnostic(body.getNavigation(),"tick"));row.put("no_ai",body.isNoAi());row.put("no_gravity",body.isNoGravity());
            row.put("position",vector(body.position()));row.put("delta",vector(body.getDeltaMovement()));row.put("on_ground",body.onGround());
            row.put("yaw",body.getYRot());row.put("forward",readDiagnostic(body,"zza"));row.put("jumping",readDiagnostic(body,"jumping"));
            row.put("cursor",project.cursor());row.put("escrow",project.escrow());row.put("cargo",readDiagnostic(project,"cargoCount"));row.put("source_count",remaining());
            row.put("profession",String.valueOf(BuiltInRegistries.VILLAGER_PROFESSION.getKey(body.getVillagerData().getProfession())));
            row.put("cache_target",String.valueOf(body.getNavigation().getTargetPos()));row.put("path",pathObservation(body.getNavigation().getPath()));
            var work=steps.get(Math.min(project.cursor(),steps.size()-1)).position();
            var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(work),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
            row.put("work_target",position(work));row.put("eye_hit",Map.of("kind",hit.getType().toString(),"block",position(hit.getBlockPos())));
            var move=body.getMoveControl();row.put("move",Map.of("operation",readDiagnostic(move,"operation"),"wanted",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()),"speed",move.getSpeedModifier()));
            var brain=body.getBrain();var walk=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            row.put("brain_walk",walk==null?Map.of("present",false):Map.of("present",true,"point",vector(walk.getTarget().currentPosition()),"close",walk.getCloseEnoughDist(),"speed",walk.getSpeedModifier()));
            var brainPath=brain.getMemory(MemoryModuleType.PATH).orElse(null);row.put("brain_path",pathObservation(brainPath));
            row.put("brain_path_is_navigation",brainPath!=null&&brainPath==body.getNavigation().getPath());
            var poi=brain.getMemory(MemoryModuleType.JOB_SITE).orElse(null);row.put("brain_job",poi==null?"":poi.toString());
            row.put("brain_cannot_reach",brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L));
            row.put("brain_activities",String.valueOf(brain.getActiveActivities()));
            observations++;if(early.size()<256)early.add(row);tail.addLast(row);while(tail.size()>256)tail.removeFirst();
        }
        private String diagnostics(){
            return NativeFixtureReadiness.describe(level,chunks,target.groundY()+1,setupStarted)+"/prefix="+prefix+"/cursor="+(project==null?-1:project.cursor())
                    +"/body="+(body==null?"absent":body.position())+"/path="+(body==null?"none":pathObservation(body.getNavigation().getPath()))
                    +"/pickedUp="+pickedUp+"/entrancePath="+sawEntrancePath+"/entranceArrived="+entranceArrived+"/entered="+entered+"/walked="+walked+"/largestStep="+largestStep
                    +(prefix!=54?"":"/readiness_initial_game="+readinessInitialGame+"/readiness_initial_day="+readinessInitialDay
                            +"/readiness_game="+readinessGame+"/readiness_day="+readinessDay+"/readiness_phase="+Math.floorMod(readinessDay,24_000)
                            +"/daylight_cycle="+level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)
                            +"/readiness_checks="+readinessChecks+"/readiness_chunks="+readinessChunks+"/readiness_work_window="+readinessWorkWindow
                            +"/readiness_all="+readinessAll+"/first_ready_game="+firstReadyGame
                            +"/readiness_wall_ms="+(readinessStartedNanos<0?-1:(System.nanoTime()-readinessStartedNanos)/1_000_000));
        }
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException receiptFailure=null;
            try{
                observe("before_cleanup");var report=new LinkedHashMap<String,Object>();report.put("passed",passed);report.put("scope","Finite original paid prefix and initial pose; actual native movement, stock custody and one paid cell only");
                report.put("prefix",prefix);report.put("budget",600);report.put("original_road_distance",path==null?-1:path.distance());
                if(prefix==54){report.put("declared_brain_input","Actual original lectern JOB_SITE, librarian profession, WALK_TARGET speed0.5/close9, current native WORK schedule; installed once at initial publication only.");report.put("competing_brain_path_observed",competingBrainObserved);}
                report.put("initial_original_work_selection",initialWorkSelection);
                if(selectedBeforeBrain!=null)report.put("initial_work_path_at_cleanup",pathObservation(selectedBeforeBrain));
                report.put("diagnostic",target==null?"setup_not_complete":diagnostics());report.put("total_observations",observations);
                if(company!=null&&project!=null)report.put("financial_observation",financialObservation());
                report.put("commissioned_tool_transfer",commissioningCustody==null?Map.of():Map.of(
                        "source",position(stock.getBlockPos()),"retained_barrel",position(commissioningCustody.getBlockPos()),
                        "item",key(commissionedTool.getItem()),"count",commissionedTool.getCount(),
                        "retained_count",commissioningCustody.getItem(0).getCount(),
                        "same_item_components",ItemStack.isSameItemSameComponents(commissioningCustody.getItem(0),commissionedTool)));
                report.put("early",early);report.put("last",List.copyOf(tail));report.put("observations_read_only",true);
                var directory=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("development-entry-delay-evidence");
                Files.createDirectories(directory);Files.writeString(directory.resolve("prefix-"+prefix+(initialWorkSelection?"-selected":"")+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }catch(Exception failure){
                receiptFailure=new IllegalStateException("Could not preserve native entry-delay diagnostic",failure);
                com.mojang.logging.LogUtils.getLogger().error("Native entry-delay receipt failed",failure);
            }finally{
                var failures=new ArrayList<Throwable>();
                CityExternalFlowObservation.end(state);
                cleanup(failures,()->{if(body!=null)body.discard();});cleanup(failures,()->{if(observer!=null)observer.close();});
                cleanup(failures,()->{if(roadsInstalled){if(previousRoads==null)activeRoads.remove(level);else activeRoads.put(level,previousRoads);}});
                cleanup(failures,()->TransportService.stopped(level.getServer()));
                cleanup(failures,()->{for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);});
                cleanup(failures,fixture::close);
                if(!failures.isEmpty()){var failure=new IllegalStateException("Failed to restore native entry-delay fixture owners");failures.forEach(failure::addSuppressed);if(receiptFailure!=null)failure.addSuppressed(receiptFailure);throw failure;}
            }
            if(passed&&receiptFailure!=null)throw receiptFailure;
        }
    }
    private static void cleanup(List<Throwable> failures,Runnable action){try{action.run();}catch(RuntimeException|Error failure){failures.add(failure);}}
    private static Map<String,Object> pathObservation(Path path){
        if(path==null)return Map.of("present",false);
        var result=new LinkedHashMap<String,Object>();result.put("present",true);result.put("identity",System.identityHashCode(path));
        result.put("target",position(path.getTarget()));result.put("end",path.getEndNode()==null?List.of():position(path.getEndNode().asBlockPos()));
        result.put("done",path.isDone());result.put("can_reach",path.canReach());result.put("index",path.getNextNodeIndex());result.put("count",path.getNodeCount());
        var nodes=new ArrayList<Object>();for(int i=0;i<Math.min(path.getNodeCount(),128);i++)nodes.add(position(path.getNode(i).asBlockPos()));
        result.put("nodes",nodes);result.put("all_nodes_recorded",path.getNodeCount()<=128);return result;
    }
    private static List<Integer> position(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}
    private static List<Double> vector(Vec3 v){return List.of(v.x,v.y,v.z);}
    private static Object readDiagnostic(Object owner,String name){
        try{for(Class<?> type=owner.getClass();type!=null;type=type.getSuperclass())try{var field=type.getDeclaredField(name);field.setAccessible(true);Object result=field.get(owner);return result==null?"null":result instanceof Number||result instanceof Boolean?result:result.toString();}catch(NoSuchFieldException ignored){}return "unavailable";}
        catch(ReflectiveOperationException|RuntimeException failure){return "unavailable:"+failure.getClass().getSimpleName();}
    }
    private static Object value(Object owner,String name)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
    private static void field(Object owner,String name,Object value)throws ReflectiveOperationException{var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);field.set(owner,value);}
    private static String key(Item item){return BuiltInRegistries.ITEM.getKey(item).toString();}
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,int grade,Direction facing,String template){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,grade,facing,template,InfrastructurePlan.rooms(kind,box,grade));
    }
    private static Point point(InfrastructurePlan.Facility facility){return new Point(facility.entrance().getX(),facility.entrance().getZ());}
}
