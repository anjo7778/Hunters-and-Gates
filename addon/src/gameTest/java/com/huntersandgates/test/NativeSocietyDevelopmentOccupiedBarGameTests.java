package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One original prefix-142 bar departure, using the pose actually recorded at
 * tick 32499 in the isolated full-shop run. This does not diagnose a CI timeout. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentOccupiedBarGameTests {
    private NativeSocietyDevelopmentOccupiedBarGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_occupied_bar",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void engineerLeavesOriginalOccupiedIronBarAndPerformsOnePaidPlacement(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=142;
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final CityLifeState state;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Business company;
        final List<DevelopmentBlueprint.Step> steps;
        final BarrelBlockEntity stock;
        final Method physical,safe,support,present;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final Map<String,Integer> remaining=new TreeMap<>();
        final Map<String,Object> observations=new LinkedHashMap<>();
        final List<Map<String,Object>> trace=new ArrayList<>();
        final long setupStarted=System.nanoTime();
        TestHunters observer;
        Villager body;
        Vec3 initial,previous;
        long money,escrow,supplierValue;
        double walked,largestStep;
        boolean walking,closed,passed;
        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;state=fixture.state;
            try{
                state.density(0);
                int x=1_400_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_400_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var facilities=List.of(facility(FacilityKind.GOVERNMENT,x,z,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY),
                        facility(FacilityKind.WORKSHOP,x+48,z,Direction.NORTH,InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY),
                        facility(FacilityKind.SHOP,x+96,z,Direction.EAST,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY),
                        facility(FacilityKind.SUPERMARKET,x+128,z,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY),
                        facility(FacilityKind.RESTAURANT,x+176,z,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY),
                        facility(FacilityKind.APARTMENT,x+208,z,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY));
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
                var saved=InfrastructureSavedData.create(plan);fixture.active.put(level,saved);state.bind(plan.fingerprint());
                target=plan.facility("f/0/0/shop/0").orElseThrow();source=plan.repairSupplier().orElseThrow();
                for(var facility:plan.facilities()){
                    var box=facility.footprint();
                    for(int cx=Math.floorDiv(box.minX(),16);cx<=Math.floorDiv(box.maxX(),16);cx++)for(int cz=Math.floorDiv(box.minZ(),16);cz<=Math.floorDiv(box.maxZ(),16);cz++){
                        level.getChunk(cx,cz);saved.markComplete(cx,cz);
                    }
                    for(int px=box.minX();px<=box.maxX();px++)for(int pz=box.minZ();pz<=box.maxZ();pz++)for(int y=facility.minimumY();y<=facility.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(facility,px,y,pz),18);
                    if(!facility.municipalDevelopmentLot())state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address());
                    if(facility.municipalPowerPilot()&&!facility.municipalDevelopmentLot()){
                        for(var cell:MunicipalPowerFixtures.cells(facility))retain(new ChunkPos(cell.position()));
                        for(var cell:MunicipalWaterFixtures.cells(facility))retain(new ChunkPos(cell.position()));
                    }
                }
                var box=target.footprint();
                for(int cx=Math.floorDiv(box.minX(),16)-1;cx<=Math.floorDiv(box.maxX(),16)+1;cx++)for(int cz=Math.floorDiv(box.minZ(),16)-1;cz<=Math.floorDiv(box.maxZ(),16)+1;cz++)retain(new ChunkPos(cx,cz));
                var sourceBox=source.footprint();
                for(int cx=Math.floorDiv(sourceBox.minX(),16);cx<=Math.floorDiv(sourceBox.maxX(),16);cx++)for(int cz=Math.floorDiv(sourceBox.minZ(),16);cz<=Math.floorDiv(sourceBox.maxZ(),16);cz++)retain(new ChunkPos(cx,cz));
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int purchases=0;for(var person:state.civilians())if(purchases<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))purchases++;
                helper.assertTrue(purchases==16,"Actual funded resident purchases admit the original demand-backed project");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"An existing resident retains original public workshop employment");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,3);project=state.development();company=state.business(source.id());
                helper.assertTrue(project!=null&&worker.id().equals(project.worker()),"Original utility, treasury and worker gates admit the project");
                steps=DevelopmentBlueprint.steps(target);
                helper.assertTrue(steps.size()==393&&steps.get(PREFIX).item()==Items.LIGHT_BLUE_STAINED_GLASS
                        &&steps.get(PREFIX).position().equals(new BlockPos(box.minX()+5,target.groundY()+3,box.minZ()+13)),"The component retains original prefix 142 and its next original glass cell");
                long fundedTotal=state.totalGold();
                for(int i=0;i<PREFIX;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"The paid prefix uses the original native writer");
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-PREFIX);field(company,"cash",company.cash()+PREFIX);
                helper.assertTrue(state.totalGold()==fundedTotal&&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),"The declared prefix transfers existing escrow without minting funds or later cells");
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));helper.assertTrue(stock!=null&&stock.isEmpty(),"Original source storage contains no hidden component inputs");
                for(int i=PREFIX;i<steps.size();i++)remaining.merge(BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString(),1,Integer::sum);
                int slot=0;for(var entry:remaining.entrySet())for(int count=entry.getValue();count>0;){var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry.getKey()));int n=Math.min(count,item.getDefaultMaxStackSize());stock.setItem(slot++,new ItemStack(item,n));count-=n;}
                for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.LIGHT_BLUE_STAINED_GLASS)){
                    var carried=stock.removeItem(i,3);helper.assertTrue(carried.getCount()==3,"Three original glass items transfer once from native source stock");field(project,"cargoItem","minecraft:light_blue_stained_glass");field(project,"cargoCount",3);break;
                }
                stock.setChanged();remaining.merge("minecraft:light_blue_stained_glass",-3,Integer::sum);
                helper.assertTrue(cargoCount()==3&&sourceMaterials().equals(remaining)&&remaining.values().stream().mapToInt(Integer::intValue).sum()==248,"The exact original suffix has three carried items and 248 source items");
                field(worker,"location",project.anchor());field(worker,"destination","");
                physical=method(CityDevelopment.class,"physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);
                safe=method(CityLifeService.class,"safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);
                support=method(CityDevelopment.class,"supportedPath",ServerLevel.class,Villager.class,Path.class);
                present=method(CityDevelopment.class,"present",ServerLevel.class,Villager.class,BlockPos.class);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(3,0,0)));level.addNewPlayer(observer.player);
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void retain(ChunkPos chunk){if(!readiness.contains(chunk.toLong())){readiness.add(chunk.toLong());if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}}}
        void start(){NativeFixtureReadiness.run(helper,"development_occupied_bar_142",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),600,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);}
        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original worker receives one ordinary native body");body.setUUID(worker.id());body.setPersistenceRequired();
                var box=target.footprint();initial=new Vec3(box.minX()+11.452437159,target.groundY()+2,box.minZ()+10.3985276287);body.setPos(initial);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup supplies the original recorded occupied-bar pose");money=state.totalGold();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();return;
            }
            helper.assertTrue(level.getEntity(worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity(),"The same native identity retains ordinary AI, gravity and independent motion");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            helper.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001,"Every later position uses bounded native movement above the original floor");
            int placed=project.cursor()-PREFIX;
            helper.assertTrue(state.development()==project&&worker.id().equals(project.worker())&&worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(project.anchor())
                    &&placed>=0&&placed<=1&&project.repairIndex()==-1&&project.escrow()==escrow-placed&&state.totalGold()==money
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+placed&&sourceMaterials().equals(remaining)&&cargoCount()==3-placed,
                    "Only one attended original placement can consume one carried glass and settle one existing labor gold; exact source stock and all funds remain conserved");
            if(!walking){
                if(!body.onGround())return;
                var box=target.footprint();var under=new BlockPos(box.minX()+11,target.groundY()+1,box.minZ()+10);var original=ModernFacilityTemplates.block(target,under.getX(),under.getY(),under.getZ());
                var feet=body.getBoundingBox();var contact=new AABB(feet.minX,feet.minY-1.0E-6,feet.minZ,feet.maxX,feet.minY,feet.maxZ);
                helper.assertTrue(body.position().distanceToSqr(initial)<1e-8&&body.blockPosition().below().equals(under)
                        &&original.is(Blocks.IRON_BARS)&&DevelopmentBlueprint.matchesInstalled(level.getBlockState(under),original)&&paidOriginal(under)
                        &&level.findSupportingBlock(body,contact).filter(under::equals).isPresent()&&level.noCollision(body,body.getBoundingBox())
                        &&!level.containsAnyLiquid(body.getBoundingBox())&&!(Boolean)safe.invoke(null,level,body.blockPosition(),body),"Current native contact supports the exact recorded pose on the already-paid original bar, despite its nonsturdy spawn predicate");
                var point=steps.get(PREFIX).position();
                helper.assertTrue(body.distanceToSqr(Vec3.atCenterOf(point))>36&&!(Boolean)present.invoke(null,level,body,point),"Original six-block attendance requires real travel from the recorded bar pose");
                var goal=new BlockPos(box.minX()+9,target.groundY()+1,box.minZ()+10);var path=body.getNavigation().createPath(goal,0);observations.put("original_floor_route",pathSummary(path));
                helper.assertTrue(exactPath(path,goal)&&path.getNodeCount()>1&&path.getNode(0).asBlockPos().equals(body.blockPosition())
                        &&path.getNode(1).y==target.groundY()+1&&futureSupported(path),"The actual native route descends from the occupied bar and every future node passes the unchanged full support predicate");
                var futureStair=new BlockPos(box.minX()+9,target.groundY()+2,box.minZ()+9);var denied=body.getNavigation().createPath(futureStair,0);observations.put("unsafe_future_stair_route",pathSummary(denied));
                helper.assertTrue(exactPath(denied,futureStair)&&!futureSupported(denied)&&!(Boolean)support.invoke(null,level,body,denied),"An occupied origin never authorizes an unsupported future original stair node");
                observations.put("origin_contact",under.toShortString());observations.put("origin_live_state",level.getBlockState(under).toString());observations.put("origin_route_owner_supported",support.invoke(null,level,body,path));
                helper.assertTrue((Boolean)support.invoke(null,level,body,path),"An exact native descent route must not be rejected solely because its already-occupied paid bar origin is not a new spawn surface");
                state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                Vec3 before=body.position();physical.invoke(null,level,state,worker,body);var installed=body.getNavigation().getPath();observations.put("initial_owner_route",pathSummary(installed));
                helper.assertTrue(installed!=null&&exactPath(installed,installed.getTarget())&&futureSupported(installed)&&(Boolean)support.invoke(null,level,body,installed)
                        &&installed.getTarget().getY()==target.groundY()+1&&body.position().equals(before)&&project.cursor()==PREFIX&&cargoCount()==3&&project.escrow()==escrow,
                        "The existing work owner installs a real supported floor route without moving the body or settling cargo during selection");
                walking=true;return;
            }
            // Only ordinary joined-body owners act after that single selection diagnostic.
            trace.add(Map.of("tick",level.getGameTime(),"entity_tick",body.tickCount,"cursor",project.cursor(),"position",List.of(body.getX(),body.getY(),body.getZ()),"on_ground",body.onGround(),"path",pathSummary(body.getNavigation().getPath())));
            if(placed==0)return;
            helper.assertTrue(walked>.1&&body.position().distanceToSqr(initial)>.01&&body.onGround()&&(Boolean)present.invoke(null,level,body,steps.get(PREFIX).position()),"Native departure reaches original supported attendance before one paid glass placement");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),"The original paid glass survives its native write");
            var loaded=CityLifeCodec.decode(CityLifeCodec.encode(state)).development();
            helper.assertTrue(loaded!=null&&loaded.cursor()==PREFIX+1&&loaded.escrow()==escrow-1&&(int)value(loaded,"cargoCount")==2&&value(loaded,"cargoItem").equals("minecraft:light_blue_stained_glass"),"The original codec preserves one paid step and two unconsumed carried glass items");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&state.property(target.id())==null&&state.business(target.id())==null&&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX+1),"One component placement cannot commission the incomplete original shop");
            passed=true;close();helper.succeed();
        }
        private boolean paidOriginal(BlockPos point){for(int i=0;i<PREFIX;i++)for(var cell:steps.get(i).cells())if(cell.position().equals(point)&&DevelopmentBlueprint.matchesInstalled(level.getBlockState(point),cell.state()))return true;return false;}
        private boolean futureSupported(Path path)throws ReflectiveOperationException{if(path==null||path.getNodeCount()<2)return false;for(int i=1;i<path.getNodeCount();i++)if(!(Boolean)safe.invoke(null,level,path.getNode(i).asBlockPos(),body))return false;return true;}
        private int cargoCount()throws ReflectiveOperationException{return (int)value(project,"cargoCount");}
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private Map<String,Integer> sourceMaterials(){var result=new TreeMap<String,Integer>();remaining.keySet().forEach(k->result.put(k,0));for(int i=0;i<stock.getContainerSize();i++){var stack=stock.getItem(i);if(!stack.isEmpty())result.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount(),Integer::sum);}return result;}
        private String diagnostics(){return NativeFixtureReadiness.describe(level,readiness,target.groundY()+1,setupStarted)+"/cursor="+project.cursor()+"/body="+(body==null?"absent":body.position())+"/walked="+walked+"/largest_step="+largestStep+"/observations="+observations;}
        @Override public void close(){
            if(closed)return;closed=true;
            try{var dir=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("development-journey-evidence");Files.createDirectories(dir);
                Files.writeString(dir.resolve("occupied-bar-142.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("passed",passed,"scope","Declared original paid prefix142, exact recorded bar pose, finite suffix and one ordinary paid placement only; no full-shop deadline claim","observations",observations,"trace",trace,"walked",walked)));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve occupied-bar component receipt",failure);if(passed)throw new IllegalStateException(failure);}
            finally{if(body!=null)body.discard();for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);if(observer!=null)observer.close();fixture.close();}
        }
    }
    private static boolean exactPath(Path path,BlockPos goal){return path!=null&&path.canReach()&&path.getTarget().equals(goal)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(goal);}
    private static Map<String,Object> pathSummary(Path path){if(path==null)return Map.of("present",false);var nodes=new ArrayList<String>();for(int i=0;i<path.getNodeCount();i++)nodes.add(path.getNode(i).asBlockPos().toShortString());return Map.of("present",true,"target",path.getTarget().toShortString(),"reachable",path.canReach(),"next_index",path.getNextNodeIndex(),"nodes",nodes);}
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,Direction facing,String policy){var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,71,facing,policy,InfrastructurePlan.rooms(kind,box,71));}
    private static Method method(Class<?> owner,String name,Class<?>...args)throws ReflectiveOperationException{var method=owner.getDeclaredMethod(name,args);method.setAccessible(true);return method;}
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
    private static Object value(Object target,String name)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
}
