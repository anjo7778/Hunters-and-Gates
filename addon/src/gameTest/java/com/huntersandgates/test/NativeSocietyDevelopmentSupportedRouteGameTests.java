package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Component-authored original paid prefix and four finite carried bars.
 * The initial pose lies on the original shop forecourt before its narrow
 * corner post. Every later position and paid block use native owners. This
 * proves one supported local work route, not full construction or supply. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentSupportedRouteGameTests {
    private NativeSocietyDevelopmentSupportedRouteGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_supported_route",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void engineerRejectsCornerPostAndWalksOriginalSupportedFloorToPaidWork(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    /** One declared competing request installs the existing original
     * reachable native shortcut. No body pose/velocity, AI/Brain, path nodes,
     * clocks, material, payment or successful outcome is assigned. */
    @GameTest(template="empty",batch="huntersgates_development_unsupported_replacement",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void paidWorkNeverTraversesOriginalUnsupportedNativeReplacementPath(GameTestHelper helper)throws Exception{
        new Work(helper,true).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=105;
        final GameTestHelper helper;
        final boolean replaceUnsupported;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Business company;
        final List<DevelopmentBlueprint.Step> steps;
        final BarrelBlockEntity stock;
        final BlockPos point,cornerTop,oldStance;
        final Method physical,present,safe;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final long setupStarted=System.nanoTime(),money,escrow,supplierValue;
        TestHunters observer;
        Villager body;
        Vec3 initial,previous;
        boolean walking,closed;
        long workStarted=-1;
        double walked,largestStep,minimumY=Double.POSITIVE_INFINITY;
        String rejectedRoute="unqueried",admittedRoute="unselected";

        Work(GameTestHelper helper)throws Exception{this(helper,false);}
        Work(GameTestHelper helper,boolean replaceUnsupported)throws Exception{
            this.helper=helper;this.replaceUnsupported=replaceUnsupported;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;
            try{
                var state=fixture.state;state.density(0);
                int x=1_350_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_350_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var facilities=new ArrayList<InfrastructurePlan.Facility>();
                facilities.add(facility(FacilityKind.GOVERNMENT,x,z,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.WORKSHOP,x+48,z,Direction.NORTH,InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.SHOP,x+96,z,Direction.EAST,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.SUPERMARKET,x+128,z,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.RESTAURANT,x+176,z,Direction.NORTH,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                facilities.add(facility(FacilityKind.APARTMENT,x+208,z,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY));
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
                helper.assertTrue(state.employ(worker.id(),source.id()),"The component uses an existing resident and original public workshop employment");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,3);project=state.development();
                helper.assertTrue(project!=null&&worker.id().equals(project.worker()),"Original utility, treasury and worker gates admit the project");
                steps=DevelopmentBlueprint.steps(target);point=steps.get(PREFIX).position();
                cornerTop=new BlockPos(box.maxX()-1,target.groundY()+2,box.maxZ()-1);
                oldStance=new BlockPos(box.minX()+5,target.groundY()+1,box.maxZ()-1);
                helper.assertTrue(point.equals(new BlockPos(box.minX()+1,target.groundY()+2,box.maxZ()-1))
                        &&steps.get(PREFIX).item()==Items.IRON_BARS,
                        "The regression retains original step one hundred five and its east-facing shop geometry");
                long fundedTotal=state.totalGold();
                for(int i=0;i<PREFIX;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared paid prefix uses only the original native block writer");
                company=state.business(source.id());
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-PREFIX);field(company,"cash",company.cash()+PREFIX);
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(stock!=null&&stock.isEmpty(),"The declared initial source contains no hidden component materials");
                stock.setItem(0,new ItemStack(Items.IRON_BARS,4));var carried=stock.removeItem(0,4);stock.setChanged();
                helper.assertTrue(carried.getCount()==4&&stock.isEmpty(),"Four declared bars enter custody once from actual native source stock");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());field(project,"cargoCount",4);
                field(worker,"location",project.anchor());field(worker,"destination","");
                helper.assertTrue(state.totalGold()==fundedTotal,"The explicit paid prefix transfers existing escrow into supplier cash without minting money");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(3,0,0)));level.addNewPlayer(observer.player);
                money=state.totalGold();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void retain(ChunkPos chunk){
            if(readiness.contains(chunk.toLong()))return;readiness.add(chunk.toLong());
            if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}
        }
        void start(){
            NativeFixtureReadiness.run(helper,"development_supported_route",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),600,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original identity receives one ordinary native body");
                body.setUUID(worker.id());body.setPersistenceRequired();
                var box=target.footprint();
                initial=new Vec3(box.maxX()+.434978264,target.groundY()+1,box.maxZ()-1.4623766234);body.setPos(initial);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup places the body on the original forecourt before the recorded corner-post approach");
                // Ordinary native physics establishes support before the
                // component publishes the view through the original join owner.
                return;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&level.getEntity(worker.id())==body,
                    "The same original engineer remains an actual independently moving body");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            minimumY=Math.min(minimumY,body.getY());
            helper.assertTrue(delta<=1.5,"Every position after initial setup comes from bounded ordinary native movement");
            helper.assertTrue(body.getY()>=target.groundY()+1-.001&&body.fallDistance<.1,
                    "Actual ordinary motion remains above the original foundation without falling through its unsupported outer edge; "+diagnostics()
                            +"/velocity="+body.getDeltaMovement()+"/fallDistance="+body.fallDistance+"/tick="+level.getGameTime());
            if(!walking){
                if(!body.onGround())return;
                Vec3 queryPosition=body.position();
                var unfiltered=body.getNavigation().createPath(oldStance,0);rejectedRoute=pathSummary(unfiltered);
                boolean touchesPost=false;
                if(unfiltered!=null)for(int i=0;i<unfiltered.getNodeCount();i++)
                    if(unfiltered.getNode(i).asBlockPos().equals(cornerTop))touchesPost=true;
                helper.assertTrue(exactPath(unfiltered,oldStance)&&touchesPost
                        &&level.getBlockState(cornerTop.below()).is(Blocks.IRON_BARS)
                        &&!level.getBlockState(cornerTop.below()).isFaceSturdy(level,cornerTop.below(),Direction.UP)
                        &&!(Boolean)safe.invoke(null,level,cornerTop,body),
                        "The original native shortcut is reachable but jumps onto the same narrow unsupported corner post as the preserved failure");
                helper.assertTrue(!(Boolean)present.invoke(null,level,body,point),
                        "The original engineer must actually travel before the next original step can be attended");
                fixture.state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                physical.invoke(null,level,fixture.state,worker,body);
                var path=body.getNavigation().getPath();var actualTarget=path==null?null:path.getTarget();admittedRoute=pathSummary(path);
                com.mojang.logging.LogUtils.getLogger().info("HG_DEVELOPMENT_SUPPORTED_ROUTE_SELECTION {}",
                        diagnostics()+"/queryPosition="+queryPosition+"/poseUnchanged="+body.position().equals(queryPosition)
                                +"/nodesSupported="+(path!=null&&supported(path))+"/floorY="+(target.groundY()+1)
                                +"/targetInFootprint="+(actualTarget!=null&&target.footprint().contains(actualTarget.getX(),actualTarget.getZ()))
                                +"/escrow="+project.escrow()+"/expectedEscrow="+escrow+"/cargo="+cargoCount());
                helper.assertTrue(actualTarget!=null&&exactPath(path,actualTarget)&&supported(path)
                        &&actualTarget.getY()==target.groundY()+1&&target.footprint().contains(actualTarget.getX(),actualTarget.getZ())
                        &&body.position().equals(queryPosition)&&project.cursor()==PREFIX&&project.escrow()==escrow&&cargoCount()==4,
                        "The original work owner admits an actual supported native alternate route without moving, consuming or paying during selection");
                if(replaceUnsupported){
                    var before=body.position();
                    helper.assertTrue(body.getNavigation().moveTo(unfiltered,1.05)
                                    &&body.getNavigation().getPath()==unfiltered&&!unfiltered.isDone()
                                    &&body.position().equals(before)&&project.cursor()==PREFIX
                                    &&project.escrow()==escrow&&cargoCount()==4,
                            "A declared competing request installs the actual original unsupported native path without movement, node advancement or payment");
                }
                walking=true;workStarted=level.getGameTime();return;
            }
            if((level.getGameTime()-workStarted)%10==0)physical.invoke(null,level,fixture.state,worker,body);
            helper.assertTrue(fixture.state.totalGold()==money&&project.escrow()==escrow-(project.cursor()-PREFIX)
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+(project.cursor()-PREFIX),
                    "The original accounts conserve money and charge exactly the actual attended work, including ordinary wages and funded retail restocking");
            if(project.cursor()==PREFIX)return;
            helper.assertTrue(project.cursor()==PREFIX+1&&cargoCount()==3&&stock.isEmpty()
                    &&walked>4&&body.position().distanceToSqr(initial)>16&&body.onGround()
                    &&(Boolean)present.invoke(null,level,body,point),
                    "Actual native walking reaches stable supported attendance before one of the four carried bars is consumed by exactly one paid placement");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The original bar cell survives the native writer and neighbor updates");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,
                    "One successful local work step does not commission the incomplete shop");
            close();helper.succeed();
        }
        private boolean supported(Path path)throws ReflectiveOperationException{
            for(int i=0;i<path.getNodeCount();i++)if(!(Boolean)safe.invoke(null,level,path.getNode(i).asBlockPos(),body))return false;
            return true;
        }
        private String pathSummary(Path path){
            if(path==null)return "none";
            var nodes=new ArrayList<BlockPos>();for(int i=0;i<path.getNodeCount();i++)nodes.add(path.getNode(i).asBlockPos());
            return "target="+path.getTarget()+"/end="+path.getEndNode()+"/reachable="+path.canReach()+"/nodes="+nodes;
        }
        private int cargoCount()throws ReflectiveOperationException{
            var field=project.getClass().getDeclaredField("cargoCount");field.setAccessible(true);return field.getInt(project);
        }
        private long stockValue(){
            return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();
        }
        private String diagnostics(){
            var path=body==null?null:body.getNavigation().getPath();
            return NativeFixtureReadiness.describe(level,readiness,target.groundY()+1,setupStarted)
                    +"/cursor="+project.cursor()+"/target="+point+"/corner="+cornerTop+"/body="+(body==null?"absent":body.position())
                    +"/onGround="+(body==null?"unknown":body.onGround())+"/pathTarget="+(path==null?"none":path.getTarget())
                    +"/pathEnd="+(path==null?"none":path.getEndNode())+"/pathDone="+(body==null?"unknown":body.getNavigation().isDone())+"/walked="+walked
                    +"/largestStep="+largestStep+"/minimumY="+minimumY+"/rejected="+rejectedRoute+"/admitted="+admittedRoute
                    +"/workerRoutine="+worker.routine()+"/workerLocation="+worker.location()+"/workerDestination="+worker.destination()
                    +"/workerTrip="+worker.trip()+"/originalProjectCurrent="+(fixture.state.development()==project)
                    +"/brainWalk="+(body==null?"none":body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET))
                    +"/brainPath="+(body==null?"none":body.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH)
                        .map(p->p.getTarget().toString()).orElse("none"));
        }
        @Override public void close(){
            if(closed)return;closed=true;if(body!=null)body.discard();
            for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
            if(observer!=null)observer.close();fixture.close();
        }
    }
    private static boolean exactPath(Path path,BlockPos point){
        return path!=null&&path.canReach()&&path.getTarget().equals(point)&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(point);
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,Direction facing,String policy){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,facing,policy,InfrastructurePlan.rooms(kind,box,80));
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
}
