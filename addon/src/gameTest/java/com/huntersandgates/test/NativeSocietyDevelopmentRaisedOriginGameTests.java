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
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Declared original paid prefix 376, two carried sea lanterns and the
 * recorded grounded pose on its original north-facing bottom quartz stair.
 * Native route queries distinguish an invalid future stance from the one
 * already occupied nonsturdy origin. Only initial setup positions the body;
 * later movement, attendance, material use and payment use original owners.
 * This does not replay the preceding construction or its native schedule. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentRaisedOriginGameTests {
    private NativeSocietyDevelopmentRaisedOriginGameTests(){}

    @GameTest(template="empty",batch="huntersgates_development_raised_origin",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void engineerLeavesOriginalOccupiedStairAndPerformsOnePaidPlacement(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }

    private static final class Work implements AutoCloseable {
        static final int PREFIX=376;
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final CityLifeState state;
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();
        final List<Map<String,Object>> rejectedRoutes=new ArrayList<>(),trace=new ArrayList<>(),writeObservations=new ArrayList<>();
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
        Method physical,present,candidates,stance,support,safe;
        Villager body;
        Vec3 initial,previous;
        BlockPos firstEndpoint;
        String originalStance="unqueried";
        Map<String,Object> originObservation=Map.of();
        int exactCandidates,originOnlyRejections,futureSupportRejections;
        long started=-1,money,escrow,supplierValue,workerGold;
        double walked,largestStep;
        boolean roadsInstalled,walking,firstReached,closed,passed,writeObserverInstalled;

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
                helper.assertTrue(steps.size()==393&&steps.get(PREFIX).item()==Items.SEA_LANTERN
                        &&steps.get(PREFIX).position().equals(new BlockPos(box.minX()+4,target.groundY()+4,box.minZ()+12)),
                        "The component retains original cursor 376, its next material and original east-facing shop geometry");
                company=state.business(source.id());long funded=state.totalGold();
                for(int i=0;i<PREFIX;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),
                        "The explicitly declared paid prefix uses only original native template writes");
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-PREFIX);field(company,"cash",company.cash()+PREFIX);
                helper.assertTrue(project.escrow()==5017&&state.totalGold()==funded
                        &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                        "The declared paid prefix transfers 376 existing escrow gold and leaves all future cells clear");
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(stock!=null,"The original supplier barrel exists before declaring the component's finite inputs");
                // Match the original full-shop fixture's authored input
                // reset, then retain only its already owned suffix stock.
                stock.clearContent();
                remaining=new TreeMap<>();
                for(int i=PREFIX;i<steps.size();i++)remaining.merge(BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString(),1,Integer::sum);
                helper.assertTrue(remaining.equals(Map.of("minecraft:sea_lantern",4,"minecraft:white_concrete",13)),
                        "Exactly the recorded 17 already owned supplier items remain for the original unbuilt suffix");
                int slot=0;
                for(var item:remaining.entrySet())stock.setItem(slot++,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item.getKey())),item.getValue()));
                stock.setChanged();
                helper.assertTrue(sourceMaterials().equals(remaining)&&sourceMaterials().values().stream().mapToInt(Integer::intValue).sum()==17,
                        "The original fixture input reset leaves exactly the declared 17 suffix items and no extra native stock");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);
                physical.setAccessible(true);
                present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                candidates=CityDevelopment.class.getDeclaredMethod("workCandidates",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,boolean.class);candidates.setAccessible(true);
                stance=CityDevelopment.class.getDeclaredMethod("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);stance.setAccessible(true);
                support=CityDevelopment.class.getDeclaredMethod("supportedPath",ServerLevel.class,Villager.class,Path.class);support.setAccessible(true);
                for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.SEA_LANTERN)){
                    var carried=stock.removeItem(i,2);stock.setChanged();
                    helper.assertTrue(carried.is(Items.SEA_LANTERN)&&carried.getCount()==2,"Two declared lanterns enter the original carried custody once from real stock");
                    field(project,"cargoItem","minecraft:sea_lantern");field(project,"cargoCount",2);break;
                }
                remaining.put("minecraft:sea_lantern",2);
                helper.assertTrue(cargoCount()==2&&sourceMaterials().equals(remaining),"The recorded state retains two carried lanterns and the separate two lanterns plus thirteen concrete blocks in the source");
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(0,0,-4)));
                level.addNewPlayer(observer.player);fixture.registerPlayer(observer.player);
            }catch(Exception|Error failure){close();throw failure;}
        }

        private void createPlans()throws ReflectiveOperationException{
            int x=1_800_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),128)*1_024;
            int z=1_800_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),128)*1_024;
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
            NativeFixtureReadiness.run(helper,"development_raised_origin_376",
                    ()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1)
                            &&com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(level.getServer())&&fixture.data.isWorldAgeInitialized(),
                    600,()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }

        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original engineer receives one actual native body");
                body.setUUID(worker.id());body.setPersistenceRequired();var box=target.footprint();
                initial=new Vec3(box.minX()+9.5696316438,target.groundY()+2,box.minZ()+9.5757215072);
                body.setPos(initial);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup supplies the recorded prefix 376 stair-supported pose");
                money=state.totalGold();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();workerGold=worker.gold();
                return;
            }
            helper.assertTrue(level.getEntity(worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()
                    &&!body.isNoAi()&&!body.isNoGravity(),"The same actual engineer retains ordinary native AI, gravity and independent motion");
            double distance=body.position().distanceTo(previous);walked+=distance;largestStep=Math.max(largestStep,distance);previous=body.position();
            helper.assertTrue(distance<=1.5&&body.getY()>=target.groundY()+1-.001,"Every movement after initial publication is bounded native motion above the original ground");
            int placed=project.cursor()-PREFIX;
            helper.assertTrue(state.development()==project&&worker.id().equals(project.worker())&&worker.location().equals(source.id())
                    &&worker.destination().isEmpty()&&worker.trip()==null&&placed>=0&&placed<=1&&project.repairIndex()==-1
                    &&project.escrow()==escrow-placed&&state.totalGold()==money
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+placed&&sourceMaterials().equals(remaining),
                    "Only an original attended placement can consume one lantern and settle one existing labor gold; supplier stock and total city funds remain exact");
            if(!walking){
                if(!body.onGround())return;
                helper.assertTrue(body.position().distanceToSqr(initial)<1e-8&&cargoCount()==2,
                        "Ordinary native gravity establishes the exact recorded supported pose without a fixture movement");
                var under=body.blockPosition().below();var block=level.getBlockState(under);
                originObservation=Map.of("position",List.of(body.getX(),body.getY(),body.getZ()),"on_ground",body.onGround(),
                        "underfoot",under.toShortString(),"state",block.toString(),"sturdy_up",block.isFaceSturdy(level,under,Direction.UP),
                        "spawn_safe",safe.invoke(null,level,body.blockPosition(),body));
                helper.assertTrue(block.is(Blocks.SMOOTH_QUARTZ_STAIRS)
                        &&block.getValue(net.minecraft.world.level.block.StairBlock.FACING)==Direction.NORTH
                        &&block.getValue(net.minecraft.world.level.block.StairBlock.HALF)==net.minecraft.world.level.block.state.properties.Half.BOTTOM
                        &&block.getValue(net.minecraft.world.level.block.StairBlock.SHAPE)==net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT
                        &&!block.isFaceSturdy(level,under,Direction.UP)&&!(Boolean)safe.invoke(null,level,body.blockPosition(),body),
                        "The already occupied original bottom stair is grounded but fails the existing sturdy-face spawn predicate");
                var point=steps.get(PREFIX).position();
                helper.assertTrue(!(Boolean)present.invoke(null,level,body,point)&&body.distanceToSqr(Vec3.atCenterOf(point))>36,
                        "The recorded body must really move before the original six-block work attendance can authorize payment");
                queryOriginRoutes();Vec3 before=body.position();
                originalStance=String.valueOf(stance.invoke(null,level,body,target,point));
                helper.assertTrue(exactCandidates>0&&originOnlyRejections>0,
                        "An exact native work route exists whose only nonsturdy node is the already occupied original stair: "+rejectedRoutes);
                helper.assertTrue(futureSupportRejections>0,
                        "The same original geometry retains native routes with an unsupported future node that the work owner must still reject");
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                physical.invoke(null,level,state,worker,body);
                var path=body.getNavigation().getPath();firstEndpoint=path==null?null:path.getTarget().immutable();
                helper.assertTrue(firstEndpoint!=null&&exactPath(path,firstEndpoint)&&(Boolean)support.invoke(null,level,body,path)
                        &&firstEndpoint.getY()==target.groundY()+1&&futureSupported(path)&&body.position().equals(before)
                        &&cargoCount()==2&&project.cursor()==PREFIX&&project.escrow()==escrow&&sourceMaterials().equals(remaining),
                        "The original owner admits a real native descent route with safe future floor nodes without moving, consuming or paying during selection");
                walking=true;started=level.getGameTime();capture();return;
            }
            if(body.distanceToSqr(Vec3.atBottomCenterOf(firstEndpoint))<=.25*.25)firstReached=true;
            // Only the original joined-body scheduler drives further motion
            // and work after the one declared initial selection diagnostic.
            capture();
            if(placed==0){helper.assertTrue(cargoCount()==2,"Travel cannot consume either original carried lantern");return;}
            helper.assertTrue(cargoCount()==1&&walked>.1&&body.position().distanceToSqr(initial)>.01&&body.onGround()
                    &&(Boolean)present.invoke(null,level,body,steps.get(PREFIX).position()),
                    "Actual native movement reaches original supported attendance before one carried lantern and one labor gold are spent");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The one original paid sea lantern survives the native placement");
            var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state)).development();
            helper.assertTrue(loaded!=null&&loaded.cursor()==PREFIX+1&&loaded.escrow()==escrow-1&&worker.id().equals(loaded.worker())
                    &&value(loaded,"cargoItem").equals("minecraft:sea_lantern")&&(int)value(loaded,"cargoCount")==1,
                    "The existing owner codec retains exact paid progress and the one remaining carried lantern");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null
                    &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX+1),
                    "One native placement cannot commission the remaining incomplete shop");
            passed=true;close();helper.succeed();
        }

        @SuppressWarnings("unchecked") private void queryOriginRoutes()throws ReflectiveOperationException{
            var point=steps.get(PREFIX).position();
            var goals=(List<BlockPos>)candidates.invoke(null,level,body,target,point,false);
            for(var goal:goals){
                var path=body.getNavigation().createPath(goal,0);var row=new LinkedHashMap<String,Object>();
                row.put("kind","work_candidate");row.put("candidate",goal.toShortString());row.put("path",pathSummary(path));
                row.put("native_origin",path==null||path.getNodeCount()==0?"none":path.getNode(0).asBlockPos().toShortString());
                var unsafe=new ArrayList<String>();
                boolean unsafeFuture=false;
                if(path!=null)for(int i=0;i<path.getNodeCount();i++)if(!(Boolean)safe.invoke(null,level,path.getNode(i).asBlockPos(),body))
                    {unsafe.add(i+":"+path.getNode(i).asBlockPos().toShortString());if(i>0)unsafeFuture=true;}
                row.put("strict_unsafe_nodes",unsafe);
                boolean admitted=path!=null&&(Boolean)support.invoke(null,level,body,path);row.put("owner_supported",admitted);
                if(unsafeFuture){
                    futureSupportRejections++;
                    helper.assertTrue(!admitted,"Leaving the actual origin cannot authorize an unsupported future lectern, stair or post node: "+row);
                }
                if(exactPath(path,goal)){
                    exactCandidates++;
                    if(path.getNodeCount()>1&&path.getNode(0).asBlockPos().equals(body.blockPosition())&&unsafe.size()==1
                            &&unsafe.getFirst().equals("0:"+body.blockPosition().toShortString())&&futureSupported(path))originOnlyRejections++;
                }
                rejectedRoutes.add(row);
            }
            for(Direction direction:Direction.Plane.HORIZONTAL){
                var goal=body.blockPosition().below().relative(direction);var row=new LinkedHashMap<String,Object>();
                row.put("kind","adjacent_floor");row.put("candidate",goal.toShortString());
                row.put("safe_floor",safe.invoke(null,level,goal,body));row.put("path",pathSummary(body.getNavigation().createPath(goal,0)));rejectedRoutes.add(row);
            }
        }
        private boolean futureSupported(Path path)throws ReflectiveOperationException{
            for(int i=1;i<path.getNodeCount();i++)if(!(Boolean)safe.invoke(null,level,path.getNode(i).asBlockPos(),body))return false;
            return path.getNodeCount()>1;
        }
        private Map<String,Integer> sourceMaterials(){
            var result=new TreeMap<String,Integer>();remaining.keySet().forEach(k->result.put(k,0));
            for(int i=0;i<stock.getContainerSize();i++)if(!stock.getItem(i).isEmpty())
                result.merge(BuiltInRegistries.ITEM.getKey(stock.getItem(i).getItem()).toString(),stock.getItem(i).getCount(),Integer::sum);
            return result;
        }
        private int cargoCount()throws ReflectiveOperationException{return (int)value(project,"cargoCount");}
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        /** Read-only observation at the exact native write, before the
         * infrastructure writer returns and the city owner settles payment.
         * It cannot steer the body, query a path or change any assertion. */
        private void observeWrite(NeighborNotifyEvent event){
            if(closed||!walking||body==null||event.getLevel()!=level||writeObservations.size()>=4
                    ||!event.getPos().equals(steps.get(PREFIX).position())
                    ||!level.getBlockState(event.getPos()).is(Blocks.SEA_LANTERN))return;
            var row=new LinkedHashMap<String,Object>();
            row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
            row.put("position",List.of(body.getX(),body.getY(),body.getZ()));row.put("on_ground",body.onGround());
            var motion=body.getDeltaMovement();row.put("delta",List.of(motion.x,motion.y,motion.z));
            var below=body.blockPosition().below();var supportState=level.getBlockState(below);
            row.put("underfoot",below.toShortString());row.put("underfoot_state",supportState.toString());
            row.put("sturdy_up",supportState.isFaceSturdy(level,below,Direction.UP));
            row.put("cursor_before_settlement",project.cursor());row.put("escrow_before_settlement",project.escrow());
            row.put("path",pathSummary(body.getNavigation().getPath()));
            row.put("owner_callers",StackWalker.getInstance().walk(frames->frames
                    .filter(f->f.getClassName().startsWith("com.huntersandgates."))
                    .limit(12).map(f->f.getClassName()+"."+f.getMethodName()).toList()));
            try{row.put("last_paid_tick_before_settlement",value(project,"lastBuildTick"));row.put("reserved_cargo",cargoCount());}
            catch(ReflectiveOperationException failure){row.put("observation_error",failure.toString());}
            writeObservations.add(row);
        }
        private void capture()throws ReflectiveOperationException{
            if(trace.size()>=602)return;
            var row=new LinkedHashMap<String,Object>();row.put("tick",level.getGameTime());row.put("position",List.of(body.getX(),body.getY(),body.getZ()));
            row.put("entity_tick",body.tickCount);row.put("last_paid_tick",value(project,"lastBuildTick"));
            var motion=body.getDeltaMovement();row.put("delta",List.of(motion.x,motion.y,motion.z));
            row.put("on_ground",body.onGround());row.put("path",pathSummary(body.getNavigation().getPath()));row.put("cursor",project.cursor());
            row.put("cargo",cargoCount());row.put("escrow",project.escrow());row.put("first_endpoint_reached",firstReached);trace.add(row);
        }
        private String diagnostics(){
            return NativeFixtureReadiness.describe(level,chunks,source==null?72:source.groundY()+1,setupStarted)
                    +"/cursor="+(project==null?-1:project.cursor())+"/body="+(body==null?"absent":body.position())
                    +"/path="+(body==null?"absent":pathSummary(body.getNavigation().getPath()))+"/originalStance="+originalStance+"/firstEndpoint="+firstEndpoint
                    +"/firstReached="+firstReached+"/walked="+walked+"/largestStep="+largestStep+"/rejected="+rejectedRoutes;
        }
        @Override public void close(){
            if(closed)return;closed=true;RuntimeException receiptFailure=null;
            try{
                var receipt=new LinkedHashMap<String,Object>();receipt.put("passed",passed);
                receipt.put("scope","Declared original paid prefix 376, recorded original occupied stair, two carried lanterns and fifteen source items; native route selection, movement and one original paid placement only.");
                receipt.put("paid_prefix",PREFIX);receipt.put("declared_remaining_materials",remaining);receipt.put("native_route_queries",rejectedRoutes);
                receipt.put("exact_candidates",exactCandidates);receipt.put("origin_only_rejections",originOnlyRejections);receipt.put("owner_stance",originalStance);
                receipt.put("future_support_rejections",futureSupportRejections);
                receipt.put("observed_origin",originObservation);
                receipt.put("native_write_observations",writeObservations);
                receipt.put("observation_scope","At most four native write callbacks and 602 per-tick rows; read-only body/owner fields, no path query, movement, clock or assertion change.");
                receipt.put("original_street_distance",roadPath==null?-1:roadPath.distance());receipt.put("diagnostic",diagnostics());receipt.put("trace",trace);
                var folder=java.nio.file.Path.of("development-journey-evidence");Files.createDirectories(folder);
                Files.writeString(folder.resolve("raised-origin-376.json"),new GsonBuilder().setPrettyPrinting().create().toJson(receipt));
            }catch(Exception failure){
                com.mojang.logging.LogUtils.getLogger().error("Could not preserve raised-origin component receipt",failure);
                if(passed)receiptFailure=new IllegalStateException("A completed raised-origin component requires its diagnostic receipt",failure);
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
        var end=path.getEndNode();var result=new LinkedHashMap<String,Object>();result.put("present",true);
        result.put("target",path.getTarget().toShortString());result.put("end",end==null?"none":end.asBlockPos().toShortString());
        result.put("first",path.getNodeCount()<1?"none":path.getNode(0).asBlockPos().toShortString());
        result.put("next",path.getNodeCount()<2?"none":path.getNode(1).asBlockPos().toShortString());
        result.put("reachable",path.canReach());result.put("nodes",path.getNodeCount());result.put("done",path.isDone());
        if(end!=null){result.put("end_walked_distance",end.walkedDistance);result.put("end_distance_to_target",end.asBlockPos().distSqr(path.getTarget()));}
        return result;
    }
    private static boolean exactPath(Path path,BlockPos destination){
        return path!=null&&path.canReach()&&path.getTarget().equals(destination)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(destination);
    }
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
