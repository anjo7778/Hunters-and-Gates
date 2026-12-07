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
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Declared original paid prefix 104 and one carried glass from the unchanged
 * 393-step shop. The initial pose is translated from the first recorded b12
 * stall at native tick 36038. Its actual body overlaps the next unpaid cell
 * while standing on the adjacent original paid white-concrete wall edge.
 * This does not replay the earlier journey or its historical Brain state. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentOccupiedCellGameTests {
    private NativeSocietyDevelopmentOccupiedCellGameTests(){}

    @GameTest(template="empty",batch="huntersgates_development_occupied_cell",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void engineerClearsOwnNextGlassCellBeforeOriginalPaidPlacement(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }

    private static final class Work implements AutoCloseable {
        static final int PREFIX=104;
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final CityLifeState state;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final List<Map<String,Object>> routeObservations=new ArrayList<>(),trace=new ArrayList<>(),writeObservations=new ArrayList<>();
        final Consumer<NeighborNotifyEvent> writeObserver=this::observeWrite;
        final long setupStarted=System.nanoTime();
        InfrastructurePlan plan;
        InfrastructureSavedData infrastructure;
        RoadConstructionPlan road;
        RoadVehicleRoute.Path roadPath;
        InfrastructurePlan.Facility target,source;
        List<DevelopmentBlueprint.Step> steps;
        CityLifeState.Civilian worker;
        CityLifeState.DevelopmentProject project;
        CityLifeState.Business company;
        BarrelBlockEntity stock;
        Map<String,Integer> remaining;
        Map<ServerLevel,Object> activeRoads;
        Object previousRoads;
        TestHunters observer;
        Method physical,present,candidates,support,safe;
        Villager body;
        Vec3 initial,previous;
        BlockPos firstEndpoint;
        Map<String,Object> originObservation=Map.of();
        int exactCandidates,supportedCandidates,unsafeFutureRejections;
        long started=-1,money,escrow,supplierValue;
        double walked,largestStep;
        boolean roadsInstalled,walking,closed,passed,writeObserverInstalled;

        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);
            level=fixture.level;state=fixture.state;
            try{
                state.density(0);createPlans();buildOriginalGeometry();state.bind(plan.fingerprint());
                for(var facility:plan.facilities())if(!facility.municipalDevelopmentLot()){
                    helper.assertTrue(InfrastructureServer.isReady(level,facility.id()),"Original native facilities are intact before registration");
                    helper.assertTrue(state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address()),
                            "The original property owner registers each completed fixture facility once");
                }
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int purchases=0;
                for(var person:state.civilians())if(purchases<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))purchases++;
                helper.assertTrue(purchases==16,"Existing funded residents supply the original development demand threshold");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED
                        &&c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"The existing resident retains original workshop employment");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);
                field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));project=state.development();
                helper.assertTrue(project!=null&&project.anchor().equals(source.id())&&worker.id().equals(project.worker()),
                        "Original demand, utility, funding and workforce owners admit the same source-anchored project");
                steps=DevelopmentBlueprint.steps(target);var box=target.footprint();
                helper.assertTrue(steps.size()==393&&steps.get(PREFIX).item()==Items.LIGHT_BLUE_STAINED_GLASS
                        &&steps.get(PREFIX).cells().size()==1
                        &&steps.get(PREFIX).position().equals(new BlockPos(box.minX()+13,target.groundY()+2,box.minZ()+13)),
                        "The control retains original cursor104, its single next glass cell and the original east-facing shop geometry");
                company=state.business(source.id());long funded=state.totalGold();
                for(int i=0;i<PREFIX;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),
                        "The explicitly declared paid prefix uses only original native template writes");
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-PREFIX);field(company,"cash",company.cash()+PREFIX);
                helper.assertTrue(project.escrow()==5289&&state.totalGold()==funded
                        &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                        "The declared paid prefix transfers104 existing escrow gold and leaves every unpaid original cell clear");
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(stock!=null,"The original supplier barrel exists before declaring the component's finite suffix stock");
                stock.clearContent();remaining=new TreeMap<>();
                for(int i=PREFIX;i<steps.size();i++)remaining.merge(BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString(),1,Integer::sum);
                helper.assertTrue(remaining.values().stream().mapToInt(Integer::intValue).sum()==289
                        &&remaining.get("minecraft:light_blue_stained_glass")==37,
                        "The original unbuilt suffix contains289 already owned items including37 glass blocks");
                int slot=0;
                for(var item:remaining.entrySet()){
                    int left=item.getValue();var nativeItem=BuiltInRegistries.ITEM.get(ResourceLocation.parse(item.getKey()));
                    while(left>0){int amount=Math.min(left,new ItemStack(nativeItem).getMaxStackSize());
                        stock.setItem(slot++,new ItemStack(nativeItem,amount));left-=amount;}
                }
                stock.setChanged();
                helper.assertTrue(sourceMaterials().equals(remaining),"Every original suffix item remains once in real native supplier stock");
                for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.LIGHT_BLUE_STAINED_GLASS)){
                    var carried=stock.removeItem(i,1);stock.setChanged();
                    helper.assertTrue(carried.is(Items.LIGHT_BLUE_STAINED_GLASS)&&carried.getCount()==1,
                            "One declared glass block enters existing carried custody once from native stock");
                    field(project,"cargoItem","minecraft:light_blue_stained_glass");field(project,"cargoCount",1);break;
                }
                remaining.put("minecraft:light_blue_stained_glass",36);
                helper.assertTrue(cargoCount()==1&&sourceMaterials().equals(remaining)
                        &&remaining.values().stream().mapToInt(Integer::intValue).sum()==288,
                        "The recorded custody retains one carried glass and exactly288 separate supplier items");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                candidates=CityDevelopment.class.getDeclaredMethod("workCandidates",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,boolean.class);candidates.setAccessible(true);
                support=CityDevelopment.class.getDeclaredMethod("supportedPath",ServerLevel.class,Villager.class,Path.class);support.setAccessible(true);
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(0,0,-4)));
                level.addNewPlayer(observer.player);fixture.registerPlayer(observer.player);
            }catch(Exception|Error failure){close();throw failure;}
        }

        private void createPlans()throws ReflectiveOperationException{
            int x=2_500_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),128)*1_024;
            int z=2_500_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),128)*1_024;
            var countries=List.of(new Country(0,"Full shop fixture","Council","Association",
                    new Bounds(x-1_024,z-1_024,x+1_024,z+1_024),
                    List.of(new City(0,"Declared component street",x+8,z+8,64,true)),Policy.defaults()));
            var terrain=CityTerrainSurvey.survey(23,countries,(px,pz)->new CityTerrainSurvey.Heights(72,72));
            var cities=CitySitePlan.of(23,terrain.countries());
            var graph=RoadNetworkPlan.create(23,terrain.countries(),cities,terrain);
            int grade=InfrastructurePlan.initialCityGrade(terrain.decisions().getFirst());
            var facilities=new ArrayList<InfrastructurePlan.Facility>();
            facilities.add(facility(FacilityKind.WORKSHOP,x+24,z-8,grade,Direction.WEST,InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.SHOP,x-16,z,grade,Direction.EAST,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.GOVERNMENT,x+24,z+64,grade,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.SUPERMARKET,x-128,z+112,grade,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.RESTAURANT,x+128,z+112,grade,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
            facilities.add(facility(FacilityKind.APARTMENT,x+192,z+112,grade,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY));
            facilities.sort(Comparator.comparing(InfrastructurePlan.Facility::id));
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
            constructor.setAccessible(true);
            plan=(InfrastructurePlan)constructor.newInstance(23L,cities.fingerprint(),graph.fingerprint(),facilities,List.of(),List.of());
            plan=RoadGradeAdmission.fit(plan,graph,cities,terrain,List.of(),terrain.countries());
            var access=RoadAccessPlanner.create(graph,List.of(),plan,terrain.countries(),terrain);
            road=RoadConstructionPlan.create(graph,cities,terrain,access,List.of(),(px,pz)->new CityTerrainSurvey.Heights(70,70));
            source=plan.repairSupplier().orElseThrow();target=plan.facility("f/0/0/shop/0").orElseThrow();
            roadPath=new RoadVehicleRoute(road).route(point(source),point(target)).orElseThrow();
            helper.assertTrue(roadPath.distance()==25&&source.entrance().distSqr(target.entrance())==625,
                    "Original planners preserve the full journey's 25-block shop-to-workshop street");
        }

        @SuppressWarnings("unchecked") private void buildOriginalGeometry()throws ReflectiveOperationException{
            chunks.addAll(RoadConstructionServer.requiredChunks(roadPath.points()));
            for(var facility:plan.facilities()){
                var box=facility.footprint();
                for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)
                    for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)chunks.add(ChunkPos.asLong(x,z));
            }
            for(long key:List.copyOf(chunks))for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
                chunks.add(ChunkPos.asLong(ChunkPos.getX(key)+dx,ChunkPos.getZ(key)+dz));
            infrastructure=InfrastructureSavedData.create(plan);var roads=RoadConstructionSavedData.create(road);
            int top=plan.facilities().stream().mapToInt(InfrastructurePlan.Facility::maximumY).max().orElseThrow();
            for(long key:chunks){
                var position=new ChunkPos(key);
                if(!level.getForcedChunks().contains(key)){level.setChunkForced(position.x,position.z,true);forced.add(key);}
                var chunk=RoadFurnitureGameTests.chunk(level,position);
                for(int x=position.getMinBlockX();x<=position.getMaxBlockX();x++)for(int z=position.getMinBlockZ();z<=position.getMaxBlockZ();z++)
                    for(int y=64;y<70;y++)chunk.setBlockState(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState(),false);
                RoadConstruction.build(chunk,road);InfrastructureGeneration.build(chunk,plan);
                for(int x=position.getMinBlockX();x<=position.getMaxBlockX();x++)for(int z=position.getMinBlockZ();z<=position.getMaxBlockZ();z++){
                    final int px=x,pz=z;
                    if(road.surface(x,z).isEmpty()&&plan.facilities().stream().noneMatch(f->f.footprint().contains(px,pz)))continue;
                    for(int y=64;y<=top;y++){
                        var at=new BlockPos(x,y,z);level.setBlock(at,chunk.getBlockState(at),2);
                        var original=chunk.getBlockEntity(at);var live=level.getBlockEntity(at);
                        if(original!=null&&live!=null)live.loadWithComponents(original.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
                    }
                }
                if(road.reservesChunk(position.x,position.z)){
                    roads.markComplete(position.x,position.z,road);
                    level.getChunk(position.x,position.z).setData(RoadConstructionServer.CHUNK_PROOF,road.fingerprint());
                }
                if(plan.reservesChunk(position.x,position.z))infrastructure.markComplete(position.x,position.z);
            }
            fixture.active.put(level,infrastructure);
            var field=RoadConstructionServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);activeRoads=(Map<ServerLevel,Object>)field.get(null);
            var constructor=Class.forName(RoadConstructionServer.class.getName()+"$Active").getDeclaredConstructor(
                    RoadConstructionPlan.class,RoadConstructionSavedData.class,RoadConstructionServer.Diagnostics.class,RoadSurfacePalette.class);
            constructor.setAccessible(true);
            previousRoads=activeRoads.put(level,constructor.newInstance(road,roads,new RoadConstructionServer.Diagnostics(true,0,0),RoadSurfacePalette.legacy()));
            roadsInstalled=true;TransportService.stopped(level.getServer());
            helper.assertTrue(RoadConstructionServer.isReady(level,roadPath.points()),"Original physical roads and chunk proofs retain ordinary route readiness");
        }

        void start(){
            NeoForge.EVENT_BUS.addListener(NeighborNotifyEvent.class,writeObserver);writeObserverInstalled=true;
            NativeFixtureReadiness.run(helper,"development_occupied_cell_104",
                    ()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)
                            &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())&&fixture.data.isWorldAgeInitialized(),
                    600,()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original engineer receives one actual native body");
                body.setUUID(worker.id());body.setPersistenceRequired();var box=target.footprint();
                initial=new Vec3(box.minX()+14.0035467455,target.groundY()+2,box.minZ()+13.4773739867);
                body.setPos(initial);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup supplies the recorded prefix104 wall-edge pose");
                money=state.totalGold();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();return;
            }
            helper.assertTrue(level.getEntity(worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()
                    &&!body.isNoAi()&&!body.isNoGravity(),"The same actual engineer retains ordinary native AI, gravity and movement");
            double distance=body.position().distanceTo(previous);walked+=distance;largestStep=Math.max(largestStep,distance);previous=body.position();
            helper.assertTrue(distance<=1.5&&body.getY()>=target.groundY()+1-.001,
                    "Every movement after initial publication is bounded native motion above the original floor");
            int placed=project.cursor()-PREFIX;
            helper.assertTrue(state.development()==project&&worker.id().equals(project.worker())&&worker.location().equals(source.id())
                    &&worker.destination().isEmpty()&&worker.trip()==null&&placed>=0&&placed<=1&&project.repairIndex()==-1
                    &&project.escrow()==escrow-placed&&state.totalGold()==money
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+placed&&sourceMaterials().equals(remaining),
                    "Only an original attended placement can consume one glass and settle one existing labor gold; source stock and city funds stay exact");
            if(!walking){
                if(!body.onGround())return;
                helper.assertTrue(body.position().distanceToSqr(initial)<1e-8&&cargoCount()==1,
                        "Ordinary native gravity establishes the exact recorded grounded pose without fixture movement");
                var point=steps.get(PREFIX).position();var paidSupport=point.below();var supportState=level.getBlockState(paidSupport);
                helper.assertTrue(overlapsWorkCells()&&level.getBlockState(point).isAir()
                        &&supportState.is(Blocks.WHITE_CONCRETE)&&paidOriginal(paidSupport)
                        &&body.getBoundingBox().minY==paidSupport.getY()+1
                        &&body.getBoundingBox().maxX>paidSupport.getX()&&body.getBoundingBox().minX<paidSupport.getX()+1
                        &&body.getBoundingBox().maxZ>paidSupport.getZ()&&body.getBoundingBox().minZ<paidSupport.getZ()+1,
                        "The actual body overlaps its next unpaid glass cell while supported by the original paid white-concrete top");
                helper.assertTrue(level.getBlockState(body.blockPosition().below()).isAir()
                        &&!(Boolean)safe.invoke(null,level,body.blockPosition(),body)&&level.noCollision(body,body.getBoundingBox())
                        &&(Boolean)present.invoke(null,level,body,point),
                        "Actual edge support is distinct from the adjacent feet-cell spawn predicate, while original reach and native sight already attend the work");
                helper.assertTrue(level.getEntities((net.minecraft.world.entity.Entity)null,new AABB(point),
                        e->e instanceof net.minecraft.world.entity.LivingEntity||e.canBeCollidedWith()).contains(body),
                        "The original infrastructure cell query sees this same engineer as the actual placement obstruction");
                var attempt=InfrastructureGeneration.developmentAttempt(level,target,steps.get(PREFIX));
                helper.assertTrue(attempt.write()==InfrastructureGeneration.DevelopmentWriteOutcome.ROLLED_BACK
                        &&level.getBlockState(point).isAir()&&project.cursor()==PREFIX&&cargoCount()==1&&project.escrow()==escrow,
                        "The original native writer refuses the occupied cell without consuming cargo, paying labor or changing terrain");
                var origin=new LinkedHashMap<String,Object>();origin.put("position",vector(body.position()));origin.put("body_box",box(body.getBoundingBox()));
                origin.put("on_ground",body.onGround());origin.put("next_cell",position(point));origin.put("occupied",overlapsWorkCells());
                origin.put("paid_support",position(paidSupport));origin.put("paid_support_state",supportState.toString());
                origin.put("block_position",position(body.blockPosition()));origin.put("feet_column_underfoot",level.getBlockState(body.blockPosition().below()).toString());
                originObservation=origin;queryRoutes();
                helper.assertTrue(exactCandidates>0,"Actual native queries expose at least one exact route from this recorded body: "+routeObservations);
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                walking=true;started=level.getGameTime();Vec3 before=body.position();physical.invoke(null,level,state,worker,body);
                var selected=body.getNavigation().getPath();firstEndpoint=selected==null?null:selected.getTarget().immutable();capture("initial_owner_selection");
                helper.assertTrue(body.position().equals(before)&&cargoCount()==1&&project.cursor()==PREFIX&&project.escrow()==escrow,
                        "Initial owner selection cannot move the engineer, consume its glass or pay for an occupied cell");
                helper.assertTrue(selected!=null&&firstEndpoint!=null&&exactPath(selected,firstEndpoint)
                        &&(Boolean)support.invoke(null,level,body,selected)&&!overlapsAt(Vec3.atBottomCenterOf(firstEndpoint)),
                        "An eligible grounded engineer obstructing its own cell must retain a real supported native route toward a clear stance: "+diagnostics());
                return;
            }
            capture("native_tick");
            if(placed==0){helper.assertTrue(cargoCount()==1,"Native clearance travel cannot consume the original carried glass");return;}
            helper.assertTrue(cargoCount()==0&&walked>.1&&body.position().distanceToSqr(initial)>.01&&!overlapsWorkCells(),
                    "The same body actually leaves its own cell before one original glass and one labor gold are spent");
            helper.assertTrue(writeObservations.size()==1&&Boolean.TRUE.equals(writeObservations.getFirst().get("on_ground"))
                    &&Boolean.FALSE.equals(writeObservations.getFirst().get("overlaps_work_cells"))
                    &&Boolean.TRUE.equals(writeObservations.getFirst().get("original_attendance")),
                    "The actual native glass write observes grounded original attendance and positive clearance before payment settlement");
            long paid=(long)value(project,"lastBuildTick");
            helper.assertTrue(paid>=level.getGameTime()-1&&paid<=level.getGameTime(),
                    "The observed paid placement belongs to the current or preceding native server phase");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The one original paid glass survives native placement");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(state)).development();
            helper.assertTrue(saved!=null&&saved.cursor()==PREFIX+1&&saved.escrow()==escrow-1&&worker.id().equals(saved.worker())
                    &&(int)value(saved,"cargoCount")==0&&value(saved,"cargoItem").equals(""),
                    "The original codec retains exact paid progress and empty original carried custody");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null
                    &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX+1),
                    "One native placement cannot commission the remaining incomplete original shop");
            passed=true;close();helper.succeed();
        }
        private boolean paidOriginal(BlockPos point){
            var nativeState=level.getBlockState(point);
            for(int i=0;i<PREFIX;i++)for(var cell:steps.get(i).cells())if(cell.position().equals(point)&&cell.state().equals(nativeState))return true;
            return false;
        }
        private boolean overlapsWorkCells(){
            return steps.get(PREFIX).cells().stream().anyMatch(c->body.getBoundingBox().intersects(new AABB(c.position())));
        }
        private boolean overlapsAt(Vec3 feet){
            var shifted=body.getBoundingBox().move(feet.subtract(body.position()));
            return steps.get(PREFIX).cells().stream().anyMatch(c->shifted.intersects(new AABB(c.position())));
        }
        @SuppressWarnings("unchecked") private void queryRoutes()throws ReflectiveOperationException{
            var point=steps.get(PREFIX).position();
            var goals=(List<BlockPos>)candidates.invoke(null,level,body,target,point,false);
            for(var goal:goals){
                var path=body.getNavigation().createPath(goal,0);var row=new LinkedHashMap<String,Object>();
                row.put("candidate",position(goal));row.put("path",pathSummary(path));row.put("destination_clear",!overlapsAt(Vec3.atBottomCenterOf(goal)));
                var unsafe=new ArrayList<Integer>();
                if(path!=null)for(int i=0;i<path.getNodeCount();i++)if(!(Boolean)safe.invoke(null,level,path.getNode(i).asBlockPos(),body))unsafe.add(i);
                row.put("strict_unsafe_indices",unsafe);boolean accepted=path!=null&&(Boolean)support.invoke(null,level,body,path);row.put("owner_supported",accepted);
                if(exactPath(path,goal)){exactCandidates++;if(accepted)supportedCandidates++;}
                if(unsafe.stream().anyMatch(i->i>0)){
                    unsafeFutureRejections++;helper.assertTrue(!accepted,"The occupied origin cannot authorize an unsafe future native path node: "+row);
                }
                routeObservations.add(row);
            }
        }
        private Map<String,Integer> sourceMaterials(){
            if(remaining==null||stock==null)return Map.of();var result=new TreeMap<String,Integer>();remaining.keySet().forEach(k->result.put(k,0));
            for(int i=0;i<stock.getContainerSize();i++)if(!stock.getItem(i).isEmpty())
                result.merge(BuiltInRegistries.ITEM.getKey(stock.getItem(i).getItem()).toString(),stock.getItem(i).getCount(),Integer::sum);
            return result;
        }
        private int cargoCount()throws ReflectiveOperationException{return (int)value(project,"cargoCount");}
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private void observeWrite(NeighborNotifyEvent event){
            if(closed||!walking||body==null||event.getLevel()!=level||writeObservations.size()>=4
                    ||!event.getPos().equals(steps.get(PREFIX).position())||!level.getBlockState(event.getPos()).is(Blocks.LIGHT_BLUE_STAINED_GLASS))return;
            var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
            row.put("position",vector(body.position()));row.put("body_box",box(body.getBoundingBox()));row.put("delta",vector(body.getDeltaMovement()));
            row.put("on_ground",body.onGround());row.put("overlaps_work_cells",overlapsWorkCells());
            row.put("cursor_before_settlement",project.cursor());row.put("escrow_before_settlement",project.escrow());
            try{row.put("original_attendance",present.invoke(null,level,body,steps.get(PREFIX).position()));
                row.put("last_paid_tick_before_settlement",value(project,"lastBuildTick"));row.put("reserved_cargo",cargoCount());}
            catch(ReflectiveOperationException failure){row.put("observation_error",failure.toString());}
            writeObservations.add(row);
        }
        private void capture(String event)throws ReflectiveOperationException{
            if(trace.size()>=602)return;
            var row=new LinkedHashMap<String,Object>();row.put("event",event);row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
            row.put("position",vector(body.position()));row.put("body_box",box(body.getBoundingBox()));row.put("delta",vector(body.getDeltaMovement()));
            row.put("on_ground",body.onGround());row.put("overlaps_work_cells",overlapsWorkCells());row.put("path",pathSummary(body.getNavigation().getPath()));
            row.put("cursor",project.cursor());row.put("cargo",cargoCount());row.put("escrow",project.escrow());row.put("last_paid_tick",value(project,"lastBuildTick"));trace.add(row);
        }
        private String diagnostics(){
            return NativeFixtureReadiness.describe(level,chunks,source==null?72:source.groundY()+1,setupStarted)
                    +"/cursor="+(project==null?-1:project.cursor())+"/body="+(body==null?"absent":body.position())
                    +"/overlap="+(body!=null&&steps!=null&&overlapsWorkCells())+"/path="+(body==null?"absent":pathSummary(body.getNavigation().getPath()))
                    +"/exactRoutes="+exactCandidates+"/supportedRoutes="+supportedCandidates+"/walked="+walked+"/largestStep="+largestStep;
        }
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException receiptFailure=null;
            try{
                var receipt=new LinkedHashMap<String,Object>();receipt.put("passed",passed);
                receipt.put("scope","Declared original paid prefix104, one carried glass, original finite suffix stock and first recorded b12 occupied wall-edge pose; actual native clearance and one paid placement only. Historical Brain state is not replayed.");
                receipt.put("source_pose_receipt_sha256","010922530cf81e95be5946ff38021b44ec92ad84c19ac99726067ce9945c200b");
                receipt.put("source_pose_tick",36038);receipt.put("paid_prefix",PREFIX);receipt.put("gameplay_tick_budget",600);
                receipt.put("declared_remaining_materials",remaining);receipt.put("observed_origin",originObservation);
                receipt.put("native_route_queries",routeObservations);receipt.put("exact_candidates",exactCandidates);receipt.put("supported_candidates",supportedCandidates);
                receipt.put("unsafe_future_routes_rejected",unsafeFutureRejections);receipt.put("native_write_observations",writeObservations);
                receipt.put("original_street_distance",roadPath==null?-1:roadPath.distance());receipt.put("diagnostic",diagnostics());receipt.put("trace",trace);
                var folder=java.nio.file.Path.of("development-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("occupied-cell-104.json"),new GsonBuilder().setPrettyPrinting().create().toJson(receipt));
            }catch(Exception failure){
                com.mojang.logging.LogUtils.getLogger().error("Could not preserve occupied-cell component receipt",failure);
                if(passed)receiptFailure=new IllegalStateException("A completed occupied-cell component requires its diagnostic receipt",failure);
            }finally{
                if(writeObserverInstalled)NeoForge.EVENT_BUS.unregister(writeObserver);
                if(body!=null)body.discard();
                if(roadsInstalled){if(previousRoads==null)activeRoads.remove(level);else activeRoads.put(level,previousRoads);}
                TransportService.stopped(level.getServer());
                for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
                if(observer!=null)observer.close();fixture.close();
            }
            if(receiptFailure!=null)throw receiptFailure;
        }
    }
    private static Map<String,Object> pathSummary(Path path){
        if(path==null)return Map.of("present",false);
        var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("target",position(path.getTarget()));
        row.put("reachable",path.canReach());row.put("done",path.isDone());row.put("node_count",path.getNodeCount());row.put("next_node_index",path.getNextNodeIndex());
        var nodes=new ArrayList<List<Integer>>();for(int i=0;i<path.getNodeCount();i++)nodes.add(position(path.getNode(i).asBlockPos()));row.put("nodes",nodes);
        row.put("end",path.getEndNode()==null?List.of():position(path.getEndNode().asBlockPos()));return row;
    }
    private static boolean exactPath(Path path,BlockPos destination){
        return path!=null&&path.canReach()&&path.getTarget().equals(destination)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(destination);
    }
    private static List<Double> vector(Vec3 p){return List.of(p.x,p.y,p.z);}
    private static List<Integer> position(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}
    private static List<Double> box(AABB p){return List.of(p.minX,p.minY,p.minZ,p.maxX,p.maxY,p.maxZ);}
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,int grade,Direction facing,String policy){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,grade,facing,policy,InfrastructurePlan.rooms(kind,box,grade));
    }
    private static Point point(InfrastructurePlan.Facility facility){return new Point(facility.entrance().getX(),facility.entrance().getZ());}
    private static Object value(Object target,String name)throws ReflectiveOperationException{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
}
