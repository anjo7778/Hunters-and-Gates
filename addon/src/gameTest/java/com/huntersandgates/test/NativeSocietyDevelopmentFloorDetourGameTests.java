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
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored prefix-178 component with nineteen finite unpaid carried slabs.
 * Only the initial body pose is supplied; subsequent intermediate navigation,
 * stable attendance, material consumption and the one labor fee are native.
 * This does not qualify demand maturation, supplier travel or full commissioning. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentFloorDetourGameTests {
    private NativeSocietyDevelopmentFloorDetourGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_floor_detour",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void engineerWalksOriginalFloorDetourAroundLecternToPaidUpperTrim(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    @GameTest(template="empty",batch="huntersgates_development_shallow_descent",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void engineerFinishesRetiredFloorEndpointAfterShallowLecternDescent(GameTestHelper helper)throws Exception{
        new Work(helper).startDescent();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=178;
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Business company;
        final List<DevelopmentBlueprint.Step> steps;
        final BarrelBlockEntity stock;
        final BlockPos point;
        final Method physical,present,safe,stance;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final long setupStarted=System.nanoTime(),money,escrow,supplierValue;
        TestHunters observer;
        Villager body;
        Vec3 initial,previous;
        boolean walking,closed,firstReached;
        BlockPos firstEndpoint;
        long workStarted=-1;
        double walked,largestStep,minimumY=Double.POSITIVE_INFINITY;
        String rejectedRoute="unqueried",admittedRoute="unselected";
        final List<BlockPos> destinations=new ArrayList<>();

        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;
            try{
                var state=fixture.state;state.density(0);
                int x=1_420_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_420_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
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
                helper.assertTrue(point.equals(new BlockPos(box.minX()+13,target.groundY()+6,box.minZ()+9))
                        &&steps.get(PREFIX).item()==Items.SMOOTH_QUARTZ_SLAB,
                        "The regression retains original step one hundred seventy eight and its east-facing shop geometry");
                long fundedTotal=state.totalGold();
                for(int i=0;i<PREFIX;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared paid prefix uses only the original native block writer");
                company=state.business(source.id());
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-PREFIX);field(company,"cash",company.cash()+PREFIX);
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(stock!=null&&stock.isEmpty(),"The declared initial source contains no hidden component materials");
                stock.setItem(0,new ItemStack(Items.SMOOTH_QUARTZ_SLAB,19));var carried=stock.removeItem(0,19);stock.setChanged();
                helper.assertTrue(carried.getCount()==19&&stock.isEmpty(),"Nineteen declared slabs enter custody once from actual native source stock");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());field(project,"cargoCount",19);
                field(worker,"location",project.anchor());field(worker,"destination","");
                helper.assertTrue(state.totalGold()==fundedTotal,"The explicit paid prefix transfers existing escrow into supplier cash without minting money");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                stance=CityDevelopment.class.getDeclaredMethod("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);stance.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(3,0,0)));level.addNewPlayer(observer.player);
                money=state.totalGold();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void retain(ChunkPos chunk){
            if(readiness.contains(chunk.toLong()))return;readiness.add(chunk.toLong());
            if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}
        }
        void start(){
            NativeFixtureReadiness.run(helper,"development_floor_detour",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),600,
                    ()->{
                        try{step();}
                        catch(ReflectiveOperationException failure){
                            com.mojang.logging.LogUtils.getLogger().error("HG_DEVELOPMENT_FLOOR_DETOUR_FAILURE {}",diagnostics());
                            throw new IllegalStateException(failure);
                        }catch(RuntimeException|Error failure){
                            com.mojang.logging.LogUtils.getLogger().error("HG_DEVELOPMENT_FLOOR_DETOUR_FAILURE {}",diagnostics());throw failure;
                        }
                    },this::close,this::diagnostics);
        }
        /** Explicit paid prefix and a completed native path are component
         * inputs. The body starts at the saved sub-block pose on the lectern
         * edge; every subsequent motion uses the existing native controller. */
        void startDescent(){
            NativeFixtureReadiness.run(helper,"development_shallow_descent",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),600,
                    ()->{try{stepDescent();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},
                    this::close,this::diagnostics);
        }
        private void stepDescent()throws ReflectiveOperationException{
            if(closed)return;
            var box=target.footprint();
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original engineer has a real native body");
                body.setUUID(worker.id());body.setPersistenceRequired();
                initial=new Vec3(box.minX()+5.9275028568,target.groundY()+1.125,box.minZ()+10.121599719);
                body.setPos(initial);previous=initial;
                firstEndpoint=new BlockPos(box.minX()+5,target.groundY()+1,box.minZ()+10);
                helper.assertTrue(level.addFreshEntity(body),"Initial placement reproduces the retained shallow-edge pose");
                return;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&level.getEntity(worker.id())==body,
                    "The same actual native engineer remains independently mobile");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            minimumY=Math.min(minimumY,body.getY());
            helper.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001,"No teleport or fall replaces ordinary native descent");
            var navigate=com.huntersandgates.citylife.HunterCityTravel.class.getDeclaredMethod("navigateTransit",ServerLevel.class,
                    net.minecraft.world.entity.Mob.class,BlockPos.class,double.class);navigate.setAccessible(true);
            if(!walking){
                if(!body.onGround())return;
                var center=Vec3.atBottomCenterOf(firstEndpoint);
                helper.assertTrue(Math.abs(body.getY()-center.y-.125)<.01
                        &&body.distanceToSqr(center)>.25*.25&&body.distanceToSqr(center)<=1
                        &&(Boolean)safe.invoke(null,level,firstEndpoint,body)
                        &&!(Boolean)present.invoke(null,level,body,point),
                        "The actual grounded shallow-edge pose is outside precise arrival and work reach, with an intact clear floor endpoint");
                var path=body.getNavigation().createPath(firstEndpoint,0);
                helper.assertTrue(exactPath(path,firstEndpoint)&&supported(path),"The original native navigator reaches the exact supported floor node");
                helper.assertTrue(body.getNavigation().moveTo(path,1.05),"The exact native path is installed before declaring its retired endpoint");
                // Component input only: reproduce the original completed
                // native path without replaying earlier construction travel.
                path.setNextNodeIndex(path.getNodeCount());
                helper.assertTrue(body.getNavigation().getPath()==path&&body.getNavigation().isDone(),"The actual completed path remains available for the final native movement");
                Vec3 query=body.position();navigate.invoke(null,level,body,firstEndpoint,.25);
                helper.assertTrue(body.position().equals(query)&&project.cursor()==PREFIX&&cargoCount()==19&&project.escrow()==escrow,
                        "Finishing selection itself neither relocates the body nor pays for work");
                walking=true;workStarted=level.getGameTime();return;
            }
            if(!firstReached){
                helper.assertTrue(project.cursor()==PREFIX&&cargoCount()==19&&project.escrow()==escrow&&fixture.state.totalGold()==money,
                        "Intermediate descent cannot consume materials or settle work");
                var center=Vec3.atBottomCenterOf(firstEndpoint);
                if(body.onGround()&&Math.abs(body.getY()-center.y)<.01&&body.distanceToSqr(center)<=.25*.25){
                    firstReached=true;
                    helper.assertTrue(walked>0,"The same engineer physically descends onto the original floor");
                    fixture.state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                }else if((level.getGameTime()-workStarted)%10==0&&body.onGround())navigate.invoke(null,level,body,firstEndpoint,.25);
                return;
            }
            if((level.getGameTime()-workStarted)%10==0)physical.invoke(null,level,fixture.state,worker,body);
            helper.assertTrue(fixture.state.totalGold()==money&&project.escrow()==escrow-(project.cursor()-PREFIX)
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+(project.cursor()-PREFIX),
                    "Native work following descent retains exact original funds and material accounting");
            if(project.cursor()==PREFIX)return;
            helper.assertTrue(project.cursor()==PREFIX+1&&cargoCount()==18&&stock.isEmpty()&&body.onGround()
                    &&(Boolean)present.invoke(null,level,body,point),
                    "After the real descent and subsequent original work approach, exactly one paid placement consumes one slab");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The original paid upper slab actually survives the native write");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,
                    "A local resumed work step does not commission the incomplete building");
            close();helper.succeed();
        }
        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original identity receives one ordinary native body");
                body.setUUID(worker.id());body.setPersistenceRequired();
                var box=target.footprint();
                initial=new Vec3(box.minX()+4.1093256054,target.groundY()+1,box.minZ()+9.6273475725);body.setPos(initial);body.setYRot(79.499954F);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup places the body at the preserved original floor pose before the recorded lectern obstruction");
                // Ordinary native physics establishes support before the
                // component publishes the view through the original join owner.
                return;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&level.getEntity(worker.id())==body,
                    "The same original engineer remains an actual independently moving body");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            minimumY=Math.min(minimumY,body.getY());
            helper.assertTrue(delta<=1.5,"Every position after initial setup comes from bounded ordinary native movement");
            helper.assertTrue(body.getY()>=target.groundY()+1-.001,
                    "Actual ordinary motion remains above the original foundation without falling through its unsupported outer edge");
            if(!walking){
                if(!body.onGround())return;
                Vec3 queryPosition=body.position();
                var direct=(BlockPos)stance.invoke(null,level,body,target,point);rejectedRoute=String.valueOf(direct);
                helper.assertTrue(direct==null,
                        "The preserved native pose offers no exact supported final work route before the floor detour");
                helper.assertTrue(!(Boolean)present.invoke(null,level,body,point),
                        "The original engineer must actually travel before the next original step can be attended");
                fixture.state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                physical.invoke(null,level,fixture.state,worker,body);
                var path=body.getNavigation().getPath();var actualTarget=path==null?null:path.getTarget();admittedRoute=pathSummary(path);
                if(actualTarget!=null){firstEndpoint=actualTarget.immutable();destinations.add(firstEndpoint);}
                com.mojang.logging.LogUtils.getLogger().info("HG_DEVELOPMENT_FLOOR_DETOUR_SELECTION {}",
                        diagnostics()+"/queryPosition="+queryPosition+"/poseUnchanged="+body.position().equals(queryPosition)
                                +"/nodesSupported="+(path!=null&&supported(path))+"/escrow="+project.escrow()+"/cargo="+cargoCount());
                helper.assertTrue(actualTarget!=null&&exactPath(path,actualTarget)&&supported(path)
                        &&actualTarget.getY()==target.groundY()+1&&target.footprint().contains(actualTarget.getX(),actualTarget.getZ())
                        &&body.position().equals(queryPosition)&&project.cursor()==PREFIX&&project.escrow()==escrow&&cargoCount()==19,
                        "The original work owner admits an exact supported native floor endpoint without moving, consuming or paying during selection");
                helper.assertTrue(!attendsFromCenter(actualTarget),
                        "The first accepted native endpoint is intermediate floor rather than a fabricated final work arrival");
                walking=true;workStarted=level.getGameTime();return;
            }
            if(body.distanceToSqr(Vec3.atBottomCenterOf(firstEndpoint))<=.25*.25)firstReached=true;
            if((level.getGameTime()-workStarted)%10==0)physical.invoke(null,level,fixture.state,worker,body);
            var observedPath=body.getNavigation().getPath();
            if(observedPath!=null&&(destinations.isEmpty()||!destinations.getLast().equals(observedPath.getTarget())))
                destinations.add(observedPath.getTarget().immutable());
            helper.assertTrue(fixture.state.totalGold()==money&&project.escrow()==escrow-(project.cursor()-PREFIX)
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+(project.cursor()-PREFIX),
                    "The original accounts conserve money and charge exactly the actual attended work, including ordinary wages and funded retail restocking");
            if(project.cursor()==PREFIX)return;
            helper.assertTrue(project.cursor()==PREFIX+1&&cargoCount()==18&&stock.isEmpty()
                    &&walked>3&&body.position().distanceToSqr(initial)>9&&body.onGround()&&firstReached&&destinations.size()>=2
                    &&(Boolean)present.invoke(null,level,body,point),
                    "Actual chained native movement reaches stable supported attendance before one of nineteen carried slabs is consumed by exactly one paid placement");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The original upper slab survives the native writer and neighbor updates");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,
                    "One successful local work step does not commission the incomplete shop");
            com.mojang.logging.LogUtils.getLogger().info("HG_DEVELOPMENT_FLOOR_DETOUR_COMPLETED {}",
                    diagnostics()+"/workTicks="+(level.getGameTime()-workStarted)+"/cargo="+cargoCount());
            close();helper.succeed();
        }
        private boolean attendsFromCenter(BlockPos stance){
            var feet=Vec3.atBottomCenterOf(stance);
            if(feet.distanceToSqr(Vec3.atCenterOf(point))>36)return false;
            var hit=level.clip(new net.minecraft.world.level.ClipContext(feet.add(0,body.getEyeHeight(),0),Vec3.atCenterOf(point),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,body));
            return hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS||hit.getBlockPos().equals(point);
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
                    +"/cursor="+project.cursor()+"/target="+point+"/firstEndpoint="+firstEndpoint+"/firstReached="+firstReached+"/destinations="+destinations+"/body="+(body==null?"absent":body.position())
                    +"/onGround="+(body==null?"unknown":body.onGround())+"/pathTarget="+(path==null?"none":path.getTarget())
                    +"/pathEnd="+(path==null?"none":path.getEndNode())+"/pathDone="+(body==null?"unknown":body.getNavigation().isDone())+"/walked="+walked
                    +"/largestStep="+largestStep+"/minimumY="+minimumY+"/escrow="+project.escrow()+"/cityGold="+fixture.state.totalGold()
                    +"/supplierCash="+company.cash()+"/supplierWages="+company.totalWages()+"/rejected="+rejectedRoute+"/admitted="+admittedRoute;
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
