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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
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

/** Observation-only reproduction of the raised empty-cargo return hold at paid
 * prefix60. The six original templates, original road, finite393-item stock
 * and one captured pose are declared inputs. Native endpoint queries do not
 * establish actual travel, pickup, placement or completed construction. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentRaisedReturnDiagnosticGameTests {
    private NativeSocietyDevelopmentRaisedReturnDiagnosticGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_raised_return_diagnostic",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void recordsActualRaisedContactAndNativeReturnPathsAtEmptyCargo60(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=60;
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final CityLifeState state;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final Map<String,Object> report=new LinkedHashMap<>();
        final long setupStarted=System.nanoTime();
        InfrastructurePlan plan;
        InfrastructureSavedData infrastructure;
        RoadConstructionPlan road;
        RoadVehicleRoute.Path path;
        InfrastructurePlan.Facility source,civic,target,supermarket,restaurant;
        Map<ServerLevel,Object> activeRoads;
        Object previousRoads;
        boolean roadsInstalled,closed,recorded;
        List<DevelopmentBlueprint.Step> steps;
        CityLifeState.Civilian worker;
        CityLifeState.DevelopmentProject project;
        CityLifeState.Business company;
        BarrelBlockEntity stock,commissioningCustody;
        ItemStack commissionedTool=ItemStack.EMPTY;
        TestHunters observer;
        Villager body;
        Vec3 initial;
        Method safe,crewNavigate,crewPresent,supported,occupied;
        final List<Map<String,Object>> initialFrames=new ArrayList<>();

        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;state=fixture.state;
            try{
                state.density(0);createPlans();buildOriginalGeometry();state.bind(plan.fingerprint());
                for(var f:plan.facilities())if(!f.municipalDevelopmentLot()){
                    helper.assertTrue(InfrastructureServer.isReady(level,f.id()),"All declared existing facilities retain original physical readiness");
                    helper.assertTrue(state.registerFacility(f.id(),f.kind().name(),0,0,f.address()),"Existing owners register each original facility once");
                }
                steps=DevelopmentBlueprint.steps(target);
                helper.assertTrue(steps.size()==393&&InfrastructureGeneration.developmentClear(level,target,steps,0),"The same original shop starts with no paid superstructure");
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int sales=0;for(var person:state.civilians())if(sales<16&&state.purchaseNecessities(person.id(),supermarket.id(),2))sales++;
                helper.assertTrue(sales==16,"Original finite resident purchases create actual development demand");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"The diagnostic retains an existing resident and original workshop employer");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));project=state.development();company=state.business(source.id());
                helper.assertTrue(project!=null&&worker.id().equals(project.worker())&&project.anchor().equals(source.id())&&project.escrow()==5393,
                        "Original demand, funding, utility, supplier and worker owners admit the exact project");
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(stock!=null&&stock.getItem(0).getCount()==1&&remaining()==1
                                &&ItemStack.isSameItemSameComponents(stock.getItem(0),new ItemStack(Items.IRON_PICKAXE)),
                        "Native generation contributes exactly its original commissioned pickaxe");
                var retained=new BlockPos(source.footprint().minX()+4,source.groundY()+1,source.footprint().maxZ()-3);
                commissioningCustody=level.getBlockEntity(retained) instanceof BarrelBlockEntity barrel?barrel:null;
                helper.assertTrue(commissioningCustody!=null&&commissioningCustody!=stock&&commissioningCustody.isEmpty(),"A distinct original barrel holds the finite commissioning tool");
                commissionedTool=stock.getItem(0).copy();commissioningCustody.setItem(0,stock.removeItem(0,1));stock.setChanged();commissioningCustody.setChanged();
                helper.assertTrue(stock.isEmpty(),"No unexplained source stock is hidden before declared construction inputs");
                var materials=new LinkedHashMap<Item,Integer>();for(var step:steps)materials.merge(step.item(),1,Integer::sum);int slot=0;
                for(var input:materials.entrySet())for(int left=input.getValue();left>0;left-=input.getKey().getDefaultMaxStackSize()){
                    helper.assertTrue(slot<stock.getContainerSize(),"Exact original393-item inputs fit finite native storage");
                    stock.setItem(slot++,new ItemStack(input.getKey(),Math.min(left,input.getKey().getDefaultMaxStackSize())));
                }
                helper.assertTrue(remaining()==393,"The initial native material quantity is exactly the original complete blueprint");
                long before=state.totalGold();
                for(int i=0;i<PREFIX;i++){
                    var taken=removeOne(steps.get(i).item());
                    helper.assertTrue(taken.getCount()==1&&InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Every declared paid-prefix cell consumes its actual item through the original writer");
                }
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-PREFIX);field(company,"cash",company.cash()+PREFIX);
                helper.assertTrue(state.totalGold()==before&&project.escrow()==5333&&cargo()==0
                                &&sourceMaterials().equals(expectedRemaining())&&remaining()==333,
                        "The exact 60 paid prefix conserves labor money and leaves the archived 333 native inputs with no carried material");
                var box=target.footprint();
                helper.assertTrue(steps.get(PREFIX).item()==Items.IRON_BARS&&steps.get(PREFIX).position().equals(new BlockPos(box.minX()+1,target.groundY()+1,box.minZ()+14)),
                        "The next original work cell remains the exact archived 60 iron-bars step");
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                var crew=Class.forName("com.huntersandgates.citylife.CityRepairCrew");
                crewNavigate=crew.getDeclaredMethod("navigate",ServerLevel.class,CityLifeState.Civilian.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);crewNavigate.setAccessible(true);
                crewPresent=crew.getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);crewPresent.setAccessible(true);
                supported=CityDevelopment.class.getDeclaredMethod("supportedPath",ServerLevel.class,Villager.class,Path.class);supported.setAccessible(true);
                occupied=CityDevelopment.class.getDeclaredMethod("occupiedPathStart",ServerLevel.class,Villager.class,Path.class);occupied.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(0,0,-4)));level.addNewPlayer(observer.player);
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void createPlans() throws ReflectiveOperationException {
            int x = 1_330_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(), 128) * 1_024;
            int z = 1_330_000 + Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(), 128) * 1_024;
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
            NativeFixtureReadiness.run(helper,"development_raised_return_diagnostic",
                    ()->NativeFixtureReadiness.ready(level,chunks,target.groundY()+1),200,
                    ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws Exception{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original worker receives one normal native body");
                body.setUUID(worker.id());body.setPersistenceRequired();
                initial=new Vec3(target.footprint().minX()+11.6334629736,target.groundY()+2,target.footprint().minZ()+10.087280691);
                body.setVillagerData(body.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN));
                body.setPos(initial);body.setYRot(114.3049F);
                helper.assertTrue(level.addFreshEntity(body),"Only setup places the untagged observation body at the actual final captured pose");
                initialFrames.add(frame());return;
            }
            if(initialFrames.size()<64)initialFrames.add(frame());
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()&&level.getEntity(worker.id())==body,
                    "The observation uses the same ordinary native body and gravity");
            if(!body.onGround())return;
            helper.assertTrue(body.position().equals(initial)&&body.getNavigation().getPath()==null,
                    "Ordinary native grounding preserves the exact captured pose before any route query");
            helper.assertTrue(InfrastructureGeneration.developmentClear(level,target,steps,PREFIX)&&sourceMaterials().equals(expectedRemaining())
                            &&cargo()==0&&project.cursor()==PREFIX&&project.escrow()==5333&&worker.trip()==null
                            &&worker.destination().isEmpty()&&worker.location().equals(source.id()),
                    "Original prefix inspection and exact source/cargo ownership admit the empty return boundary");
            var locker=MunicipalRepairSupply.locker(source);
            helper.assertTrue(locker.equals(new BlockPos(target.footprint().minX()+46,target.groundY()+1,target.footprint().minZ()+4))
                            &&source.entrance().equals(target.entrance().offset(25,0,0)),
                    "The supplier and its native locker retain the original second-building relative targets");
            long money=state.totalGold(),escrow=project.escrow(),supplier=company.cash()+company.totalWages()+stockValue();
            var inventory=sourceMaterials();long tick=level.getGameTime();
            report.put("schema",1);report.put("status","queries_started");report.put("gameplay_progress",false);
            report.put("scope","Exact original six-template street, paid-prefix60, 333 finite remaining inputs and cargo0 at the captured raised contact. One original Crew admission and bounded same-pose native endpoint queries only; no return journey or paid progress is claimed.");
            report.put("archived_source_receipt_sha256","ce81968b1958cf76bd9a1ba9828a86e795c8f56779cd386ffae0dfea7ba12494");
            report.put("last_paid_pose_local",List.of(11.641819555,2.0,12.499126226));
            report.put("queried_final_pose_local",List.of(11.6334629736,2.0,10.087280691));
            report.put("initial_native_frames",List.copyOf(initialFrames));report.put("actual_contact_boxes",contacts());
            report.put("floor_height",target.groundY()+1);report.put("actual_height",body.getY());
            report.put("nominal_start_safe",safe.invoke(null,level,body.blockPosition(),body));
            report.put("infrastructure",plan.fingerprint());report.put("roads",road.fingerprint());report.put("original_road_distance",path.distance());
            report.put("target_entrance",position(target.entrance()));report.put("source_entrance",position(source.entrance()));report.put("source_locker",position(locker));
            report.put("native_entrance_boundaries",List.of(entranceBoundary(target),entranceBoundary(source)));
            report.put("prefix",PREFIX);report.put("escrow",escrow);report.put("cargo",cargo());report.put("source_native_materials",inventory);
            report.put("original_accounts",Map.of("city_total",money,"public_country_zero",state.publicBalance(0),"supplier_cash",company.cash(),"supplier_wages",company.totalWages(),"supplier_stock_value",stockValue(),"worker_gold",worker.gold()));
            report.put("worker",Map.of("id",worker.id().toString(),"location",worker.location(),"destination",worker.destination(),"trip",String.valueOf(worker.trip())));
            var sourceChunk=level.getChunkSource().getChunkNow(Math.floorDiv(locker.getX(),16),Math.floorDiv(locker.getZ(),16));
            report.put("source_storage_is_original",sourceChunk!=null&&sourceChunk.getBlockEntities().get(locker)==stock);
            report.put("original_prefix_inspection",InfrastructureGeneration.developmentClear(level,target,steps,PREFIX));
            report.put("supplier_attendance",crewPresent.invoke(null,level,body,source,locker));
            report.put("before_original_crew_admission",frame());
            // This is the one original owner invocation, not a second movement
            // scheduler. The same synchronous native frame is observed before
            // any later entity tick, and no coordinate/AI/clock override occurs.
            report.put("original_crew_claimed",crewNavigate.invoke(null,level,worker,body,source,locker));
            report.put("after_original_crew_admission",frame());
            var installed=body.getNavigation().getPath();
            report.put("crew_candidate_queries",crewQueries(locker));
            var endpoints=new LinkedHashSet<BlockPos>();endpoints.add(target.entrance());endpoints.add(source.entrance());endpoints.add(locker);
            for(var facility:List.of(target,source)){var door=facility.entrance().relative(facility.facing().getOpposite(),2);endpoints.add(door.relative(facility.facing().getOpposite()));endpoints.add(door.relative(facility.facing()));}
            var floorClass=Class.forName("com.huntersandgates.citylife.DevelopmentFloorApproach$Floor");
            var capture=floorClass.getDeclaredMethod("capture",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class);capture.setAccessible(true);
            var floor=capture.invoke(null,level,body,target);
            var routeMethod=floorClass.getDeclaredMethod("route",Villager.class,List.class);routeMethod.setAccessible(true);
            @SuppressWarnings("unchecked") var floorRoute=floor==null?List.<BlockPos>of():(List<BlockPos>)routeMethod.invoke(floor,body,List.of(target.entrance()));
            helper.assertTrue(floorRoute.size()<=256,"The original floor graph remains bounded to the reserved16-by16 site");
            report.put("original_floor_graph_to_entrance",floorRoute.stream().map(NativeSocietyDevelopmentRaisedReturnDiagnosticGameTests::position).toList());
            if(!floorRoute.isEmpty()){
                endpoints.add(floorRoute.getLast());endpoints.add(floorRoute.get(floorRoute.size()/2));
                if(floorRoute.size()>1)endpoints.add(floorRoute.get(1));
                if(floorRoute.size()>2)endpoints.add(floorRoute.get(2));
            }
            // Query actual nearby original ground cells and neighbouring
            // existing tops; no endpoint, path node or arrival is authored.
            var feet=body.blockPosition();
            for(int dz=-2;dz<=2;dz++)for(int dx=-2;dx<=2;dx++){
                var at=new BlockPos(feet.getX()+dx,target.groundY()+1,feet.getZ()+dz);
                if(target.footprint().contains(at.getX(),at.getZ())&&(Boolean)safe.invoke(null,level,at,body))endpoints.add(at);
            }
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                var at=feet.offset(dx,0,dz);
                if(target.footprint().contains(at.getX(),at.getZ())&&(Boolean)safe.invoke(null,level,at,body))endpoints.add(at);
            }
            helper.assertTrue(endpoints.size()<=48,"Only bounded original entrances, ground cells and existing tops are queried");
            var approaches=new ArrayList<Map<String,Object>>();for(var endpoint:endpoints)approaches.add(query("original_entrance_or_floor_endpoint",endpoint));
            report.put("independent_endpoint_queries",approaches);report.put("after_queries",frame());
            helper.assertTrue(body.position().equals(initial)&&level.getGameTime()==tick&&body.getNavigation().getPath()==installed
                            &&state.totalGold()==money&&project.escrow()==escrow&&project.cursor()==PREFIX&&cargo()==0
                            &&company.cash()+company.totalWages()+stockValue()==supplier&&sourceMaterials().equals(inventory)
                            &&worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(source.id()),
                    "The synchronous diagnostic neither moves nor settles work, cargo, arrival, money or native clock, and endpoint queries do not install another path");
            helper.assertTrue(commissioningCustody.getItem(0).getCount()==1&&ItemStack.isSameItemSameComponents(commissioningCustody.getItem(0),commissionedTool),
                    "The original commissioned tool remains intact in its declared separate native custody");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null,
                    "Diagnostic success cannot commission an incomplete building");
            report.put("status","diagnostic_recorded");report.put("limits",Map.of("query_frame_ticks",0,"readiness_gameplay_ticks",200,"path_nodes",512,"floor_cells",256,"endpoint_queries",48,"initial_frames",64));
            writeReport();recorded=true;close();helper.succeed();
        }
        private List<Map<String,Object>> crewQueries(BlockPos locker)throws Exception{
            var rows=new ArrayList<Map<String,Object>>();var accepted=new ArrayList<BlockPos>();
            int[] rises=source.municipalStructuralRepairPilot()?new int[]{0,1,-1,-2,-3,-4}:new int[]{0};
            for(int rise:rises)for(Direction direction:Direction.Plane.HORIZONTAL)for(int distance=2;distance<=4;distance++){
                var at=locker.relative(direction,distance).above(rise);var feet=Vec3.atBottomCenterOf(at);
                boolean within=source.usableBounds().contains(feet),range=feet.distanceToSqr(Vec3.atCenterOf(locker))<=36;
                boolean clear=(Boolean)safe.invoke(null,level,at,body),loaded=loadedBetween(at,locker);
                var hit=within&&range&&clear&&loaded?level.clip(new ClipContext(feet.add(0,body.getEyeHeight(),0),Vec3.atCenterOf(locker),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body)):null;
                boolean sight=hit!=null&&(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(locker));
                var row=new LinkedHashMap<String,Object>();row.put("endpoint",position(at));row.put("inside_source",within);row.put("range",range);row.put("safe",clear);row.put("loaded",loaded);row.put("sight",sight);
                if(hit!=null)row.put("eye_hit",Map.of("kind",hit.getType().toString(),"block",position(hit.getBlockPos())));
                row.put("admitted_candidate",within&&range&&clear&&loaded&&sight);rows.add(row);
                if(within&&range&&clear&&loaded&&sight)accepted.add(at);
            }
            helper.assertTrue(rows.size()<=72,"The diagnostic preserves the original Crew candidate volume");
            accepted.sort(Comparator.comparingDouble(at->body.distanceToSqr(Vec3.atBottomCenterOf(at))));
            int order=0;for(var at:accepted){
                var row=rows.stream().filter(r->r.get("endpoint").equals(position(at))).findFirst().orElseThrow();
                row.put("original_sorted_order",order++);row.put("native_query",query("original_crew_candidate",at));
            }
            return rows;
        }
        private boolean loadedBetween(BlockPos first,BlockPos last){
            for(int x=Math.floorDiv(Math.min(first.getX(),last.getX()),16);x<=Math.floorDiv(Math.max(first.getX(),last.getX()),16);x++)
                for(int z=Math.floorDiv(Math.min(first.getZ(),last.getZ()),16);z<=Math.floorDiv(Math.max(first.getZ(),last.getZ()),16);z++)if(!level.hasChunk(x,z))return false;
            return true;
        }
        private Map<String,Object> query(String purpose,BlockPos endpoint)throws Exception{
            var row=new LinkedHashMap<String,Object>();row.put("purpose",purpose);row.put("endpoint",position(endpoint));row.put("origin",vector(body.position()));
            row.put("endpoint_safe",safe.invoke(null,level,endpoint,body));row.put("native_cache_before",String.valueOf(body.getNavigation().getTargetPos()));
            var observed=body.getNavigation().createPath(endpoint,0);row.put("path",pathObservation(observed));
            if(observed==null)return row;
            helper.assertTrue(observed.getNodeCount()<=512,"Every observed native path retains all its bounded nodes");
            row.put("exact",observed.canReach()&&observed.getTarget().equals(endpoint)&&observed.getEndNode()!=null&&observed.getEndNode().asBlockPos().equals(endpoint));
            row.put("development_supported",supported.invoke(null,level,body,observed));
            boolean startAllowed=(Boolean)occupied.invoke(null,level,body,observed);row.put("occupied_start_exception",startAllowed);
            var failures=new ArrayList<Map<String,Object>>();Object firstRejected=null;
            for(int i=Math.max(0,observed.getNextNodeIndex()-1);i<observed.getNodeCount();i++){
                var at=observed.getNode(i).asBlockPos();if((Boolean)safe.invoke(null,level,at,body))continue;
                var below=at.below();var detail=new LinkedHashMap<String,Object>();detail.put("index",i);detail.put("node",position(at));
                boolean loaded=level.hasChunkAt(at)&&level.hasChunkAt(at.above())&&level.hasChunkAt(below);detail.put("loaded",loaded);
                if(loaded){detail.put("feet_state",level.getBlockState(at).toString());detail.put("support_state",level.getBlockState(below).toString());detail.put("sturdy_up",level.getBlockState(below).isFaceSturdy(level,below,Direction.UP));}
                detail.put("rejected_by_current_support_predicate",i!=0||!startAllowed);
                if(firstRejected==null&&(i!=0||!startAllowed))firstRejected=detail;
                failures.add(detail);
            }
            row.put("unsupported_nodes",failures);row.put("first_rejected_support",firstRejected);return row;
        }
        private List<Map<String,Object>> contacts(){
            var actual=body.getBoundingBox();var result=new ArrayList<Map<String,Object>>();int supportY=(int)Math.floor(actual.minY)-1;
            for(int x=(int)Math.floor(actual.minX);x<=(int)Math.floor(actual.maxX);x++)for(int z=(int)Math.floor(actual.minZ);z<=(int)Math.floor(actual.maxZ);z++){
                var at=new BlockPos(x,supportY,z);var row=new LinkedHashMap<String,Object>();row.put("block",position(at));row.put("loaded",level.hasChunkAt(at));
                if(level.hasChunkAt(at)){
                    var state=level.getBlockState(at);row.put("state",state.toString());row.put("sturdy_up",state.isFaceSturdy(level,at,Direction.UP));
                    var boxes=new ArrayList<Map<String,Object>>();
                    for(var local:state.getCollisionShape(level,at,net.minecraft.world.phys.shapes.CollisionContext.of(body)).toAabbs()){
                        var box=local.move(at);boolean overlap=box.maxX>actual.minX&&box.minX<actual.maxX&&box.maxZ>actual.minZ&&box.minZ<actual.maxZ;
                        boolean top=Math.abs(box.maxY-body.getY())<.01;
                        boxes.add(Map.of("box",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ),"overlaps_actual_footprint",overlap,"top_at_actual_feet",top,"actual_contact",overlap&&top));
                    }
                    row.put("native_collision_boxes",boxes);
                }
                result.add(row);
            }
            helper.assertTrue(result.size()<=9,"Actual support observation is bounded to the native body footprint");return result;
        }
        private Map<String,Object> entranceBoundary(InfrastructurePlan.Facility facility){
            var result=new LinkedHashMap<String,Object>();result.put("facility",facility.id());result.put("entrance",position(facility.entrance()));
            var center=facility.entrance().relative(facility.facing().getOpposite(),2);var across=facility.facing().getClockWise();
            var cells=new ArrayList<Map<String,Object>>();
            for(int lane=-1;lane<=1;lane++)for(int depth=-1;depth<=1;depth++)for(int rise=-1;rise<=1;rise++){
                var at=center.relative(across,lane).relative(facility.facing(),depth).above(rise);
                var row=new LinkedHashMap<String,Object>();row.put("position",position(at));row.put("loaded",level.hasChunkAt(at));
                if(level.hasChunkAt(at)){var actual=level.getBlockState(at);row.put("state",actual.toString());row.put("sturdy_up",actual.isFaceSturdy(level,at,Direction.UP));}
                cells.add(row);
            }
            result.put("door_and_adjacent_floor_cells",cells);return result;
        }
        private Map<String,Object> frame(){
            var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);row.put("position",vector(body.position()));
            var box=body.getBoundingBox();row.put("body_box",List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ));
            row.put("delta",vector(body.getDeltaMovement()));row.put("on_ground",body.onGround());row.put("navigation_tick",readDiagnostic(body.getNavigation(),"tick"));
            row.put("native_follow_range",body.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE));
            row.put("cache_target",String.valueOf(body.getNavigation().getTargetPos()));row.put("active_path",pathObservation(body.getNavigation().getPath()));
            var move=body.getMoveControl();row.put("move",Map.of("operation",readDiagnostic(move,"operation"),"wanted",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()),"speed",move.getSpeedModifier()));
            var brain=body.getBrain();var walk=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);var brainPath=brain.getMemory(MemoryModuleType.PATH).orElse(null);
            row.put("brain_walk",walk==null?Map.of("present",false):Map.of("present",true,"target",vector(walk.getTarget().currentPosition()),"speed",walk.getSpeedModifier(),"close",walk.getCloseEnoughDist()));
            row.put("brain_path",pathObservation(brainPath));row.put("brain_path_is_active",brainPath!=null&&brainPath==body.getNavigation().getPath());
            return row;
        }
        private int cargo()throws ReflectiveOperationException{return ((Number)value(project,"cargoCount")).intValue();}
        private int remaining(){int count=0;if(stock!=null)for(int slot=0;slot<stock.getContainerSize();slot++)count+=stock.getItem(slot).getCount();return count;}
        private Map<String,Integer> sourceMaterials(){
            var result=new TreeMap<String,Integer>();for(int slot=0;slot<stock.getContainerSize();slot++){var held=stock.getItem(slot);if(!held.isEmpty())result.merge(key(held.getItem()),held.getCount(),Integer::sum);}return result;
        }
        private static Map<String,Integer> expectedRemaining(){return Map.of("minecraft:gray_concrete",44,"minecraft:iron_bars",10,"minecraft:light_blue_stained_glass",72,"minecraft:sea_lantern",9,"minecraft:smooth_quartz",100,"minecraft:smooth_quartz_slab",44,"minecraft:white_concrete",54);}
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private String diagnostics(){return target==null?"setup_not_complete":NativeFixtureReadiness.describe(level,chunks,target.groundY()+1,setupStarted)
                +"/cursor="+(project==null?-1:project.cursor())+"/body="+(body==null?"absent":body.position())+"/source_count="+remaining();}
        private void writeReport()throws Exception{
            var file=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("development-journey-evidence/raised-supplier-return-route-diagnostic.json");
            Files.createDirectories(file.getParent());helper.assertTrue(!Files.exists(file),"The diagnostic never overwrites a previous receipt");
            var encoded=new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n";
            helper.assertTrue(encoded.length()<=8*1024*1024,"The complete bounded route diagnostic fits its explicit receipt limit");
            Files.writeString(file,encoded,java.nio.file.StandardOpenOption.CREATE_NEW);
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                if(!recorded){report.put("status","stopped_before_diagnostic_completion");report.put("gameplay_progress",false);report.put("diagnostic",diagnostics());if(body!=null)report.put("last_frame",frame());writeReport();}
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve raised supplier-return diagnostic failure",failure);
            }finally{
                var failures=new ArrayList<Throwable>();
                cleanup(failures,()->{if(body!=null)body.discard();});cleanup(failures,()->{if(observer!=null)observer.close();});
                cleanup(failures,()->{if(roadsInstalled){if(previousRoads==null)activeRoads.remove(level);else activeRoads.put(level,previousRoads);}});
                cleanup(failures,()->TransportService.stopped(level.getServer()));
                cleanup(failures,()->{for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);});
                cleanup(failures,fixture::close);
                if(!failures.isEmpty()){var failure=new IllegalStateException("Failed to restore raised supplier-return diagnostic owners");failures.forEach(failure::addSuppressed);throw failure;}
            }
        }
    }
    private static void cleanup(List<Throwable> failures,Runnable action){try{action.run();}catch(RuntimeException|Error failure){failures.add(failure);}}
    private static Map<String,Object> pathObservation(Path path){
        if(path==null)return Map.of("present",false);
        var result=new LinkedHashMap<String,Object>();result.put("present",true);result.put("identity",System.identityHashCode(path));
        result.put("target",position(path.getTarget()));result.put("end",path.getEndNode()==null?List.of():position(path.getEndNode().asBlockPos()));
        result.put("done",path.isDone());result.put("can_reach",path.canReach());result.put("index",path.getNextNodeIndex());result.put("count",path.getNodeCount());
        var nodes=new ArrayList<Object>();for(int i=0;i<Math.min(path.getNodeCount(),512);i++)nodes.add(position(path.getNode(i).asBlockPos()));
        result.put("nodes",nodes);result.put("all_nodes_recorded",path.getNodeCount()<=512);return result;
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
