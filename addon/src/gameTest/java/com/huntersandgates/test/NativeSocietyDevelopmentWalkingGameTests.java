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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Paid lower layers and an actual already-carried material stack are explicit
 * initial fixture inputs. After one entrance spawn, the existing engineer must
 * walk using the production native navigator. No inter-facility trip,
 * native pickup, full build, restart or generated-district pass is claimed. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentWalkingGameTests {
    private NativeSocietyDevelopmentWalkingGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_walking",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+2_401)
    public static void existingEngineerWalksAllOriginalUpperTrimAtNormalWorkCadence(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    /** Native path selection component: the paid original prefix supplies
     * both the unreachable wall top and the reachable forecourt floor. */
    @GameTest(template="empty",batch="huntersgates_development_reachable_stance",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void constructionStanceRejectsPartialWallTopPathAndKeepsReachableFloor(GameTestHelper helper)throws Exception{
        new Work(helper).startStanceRegression();
    }
    private static final class Work implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final List<DevelopmentBlueprint.Step> steps;
        final int first,last;
        final long money,escrow;
        final Method physical,duty,stance;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final long setupStarted=System.nanoTime();
        TestHunters observer;
        Villager body;
        Vec3 initial;
        long started=-1,lastPlacement=-1;
        int observedCursor;
        boolean closed;
        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;
            try{
                var state=fixture.state;state.density(0);
                int x=1_500_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_500_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var list=new ArrayList<InfrastructurePlan.Facility>();
                list.add(facility(FacilityKind.GOVERNMENT,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.WORKSHOP,x+48,z,InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.SHOP,x+96,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.SUPERMARKET,x+128,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.RESTAURANT,x+176,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY));
                list.add(facility(FacilityKind.APARTMENT,x+208,z,InfrastructurePlan.TEMPLATE_POLICY));
                var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
                var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),list,List.of(),List.of());
                var saved=InfrastructureSavedData.create(plan);fixture.active.put(level,saved);state.bind(plan.fingerprint());
                target=plan.facility("f/0/0/shop/0").orElseThrow();source=plan.repairSupplier().orElseThrow();
                for(var f:plan.facilities()){
                    var box=f.footprint();
                    for(int cx=Math.floorDiv(box.minX(),16);cx<=Math.floorDiv(box.maxX(),16);cx++)for(int cz=Math.floorDiv(box.minZ(),16);cz<=Math.floorDiv(box.maxZ(),16);cz++){
                        level.getChunk(cx,cz);saved.markComplete(cx,cz);
                    }
                    for(int px=box.minX();px<=box.maxX();px++)for(int pz=box.minZ();pz<=box.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                    if(!f.municipalDevelopmentLot())state.registerFacility(f.id(),f.kind().name(),0,0,f.address());
                    if(f.municipalPowerPilot()&&!f.municipalDevelopmentLot()){
                        for(var cell:MunicipalPowerFixtures.cells(f))retain(new ChunkPos(cell.position()));
                        for(var cell:MunicipalWaterFixtures.cells(f))retain(new ChunkPos(cell.position()));
                    }
                }
                var box=target.footprint();
                for(int cx=Math.floorDiv(box.minX(),16)-1;cx<=Math.floorDiv(box.maxX(),16)+1;cx++)for(int cz=Math.floorDiv(box.minZ(),16)-1;cz<=Math.floorDiv(box.maxZ(),16)+1;cz++)retain(new ChunkPos(cx,cz));
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int purchases=0;for(var person:state.civilians())if(purchases<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))purchases++;
                helper.assertTrue(purchases==16,"Project begins from actual funded civilian purchases");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"One existing resident fills the public workshop job");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,3);project=state.development();
                helper.assertTrue(project!=null&&worker.id().equals(project.worker()),"Existing demand, treasury, utility capacity and engineer admit one project");
                steps=DevelopmentBlueprint.steps(target);
                int begin=0;while(begin<steps.size()&&steps.get(begin).position().getY()!=target.groundY()+6)begin++;
                int end=begin;while(end<steps.size()&&steps.get(end).position().getY()==target.groundY()+6)end++;
                first=begin;last=end;observedCursor=first;
                helper.assertTrue(last-first==44&&steps.subList(first,last).stream().allMatch(s->s.item()==Items.SMOOTH_QUARTZ_SLAB),"Exactly the original forty-four upper trim cells are exercised");
                for(int i=0;i<first;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared initial lower-layer fixture obeys the original native writer");
                // Explicit already-funded prefix, with its existing escrow
                // transferred to the original company rather than minted.
                field(project,"cursor",first);field(project,"escrow",project.escrow()-first);var company=state.business(source.id());field(company,"cash",company.cash()+first);
                var stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                stock.setItem(0,new ItemStack(Items.SMOOTH_QUARTZ_SLAB,last-first));var carried=stock.removeItem(0,last-first);stock.setChanged();
                helper.assertTrue(carried.getCount()==last-first&&stock.getItem(0).isEmpty(),"Declared initial cargo is removed once from actual native source stock");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());field(project,"cargoCount",carried.getCount());
                field(worker,"location",project.anchor());field(worker,"destination","");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                duty=CityDevelopment.class.getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);duty.setAccessible(true);
                stance=CityDevelopment.class.getDeclaredMethod("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);stance.setAccessible(true);
                observer=TestHunters.unawakened(helper);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().offset(3,0,0)));level.addNewPlayer(observer.player);
                money=state.totalGold();escrow=project.escrow();
            }catch(Exception|Error failure){close();throw failure;}
        }
        private void retain(ChunkPos chunk){
            if(readiness.contains(chunk.toLong()))return;readiness.add(chunk.toLong());
            if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}
        }
        void start(){
            NativeFixtureReadiness.run(helper,"development_upper_trim_walk",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),2_400,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                    this::diagnostics);
        }
        void startStanceRegression(){
            NativeFixtureReadiness.run(helper,"development_reachable_stance",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),200,
                    ()->{try{stanceRegression();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,
                    this::diagnostics);
        }
        private void stanceRegression()throws ReflectiveOperationException{
            if(closed)return;
            var point=steps.get(first).position();
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"Native path probe body is available");
                // One declared component spawn at the failed doorway cell;
                // ordinary native gravity establishes support on a later tick.
                initial=Vec3.atBottomCenterOf(point.offset(4,-5,0));body.setPos(initial);
                helper.assertTrue(level.addFreshEntity(body),"The native path probe starts once beside the original three-block wall");
                return;
            }
            if(!body.onGround())return;
            Vec3 queryPosition=body.position();
            var wall=point.offset(3,-2,0);var floor=point.offset(0,-5,-1);
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
            helper.assertTrue(level.getBlockState(wall.below()).is(Blocks.WHITE_CONCRETE)
                    &&(Boolean)safe.invoke(null,level,wall,body)&&(Boolean)safe.invoke(null,level,floor,body)
                    &&body.distanceToSqr(Vec3.atBottomCenterOf(wall))<body.distanceToSqr(Vec3.atBottomCenterOf(floor)),
                    "The original wall top is supported, collision-free and closer than the original forecourt floor");
            for(var candidate:List.of(wall,floor)){
                var hit=level.clip(new ClipContext(Vec3.atBottomCenterOf(candidate).add(0,body.getEyeHeight(),0),Vec3.atCenterOf(point),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
                helper.assertTrue(Vec3.atBottomCenterOf(candidate).distanceToSqr(Vec3.atCenterOf(point))<=36
                        &&(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(point)),
                        "Both candidate stances retain original native reach and line of sight");
            }
            long funds=fixture.state.totalGold(),reserved=project.escrow();
            var wallPath=body.getNavigation().createPath(wall,0);
            helper.assertTrue(wallPath!=null&&!exactPath(wallPath,wall),"The original native solver can only approach the unreachable wall-top stance");
            helper.assertTrue(exactPath(body.getNavigation().createPath(floor,0),floor),"The existing native navigator reaches the original floor without adding stairs or scaffolding");
            var selected=(BlockPos)stance.invoke(null,level,body,target,point);
            helper.assertTrue(selected!=null&&selected.getY()==target.groundY()+1&&!selected.equals(wall)
                    &&exactPath(body.getNavigation().createPath(selected,0),selected),
                    "Production work selection rejects the partial wall-top route and selects a reachable original floor stance");
            // Retain the actual failed native route to exercise replacement
            // of an old active path after reachability queries change its cache.
            body.getNavigation().moveTo(wallPath,1.05);
            var navigate=CityDevelopment.class.getDeclaredMethod("navigate",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);navigate.setAccessible(true);
            navigate.invoke(null,level,body,target,point);
            helper.assertTrue(exactPath(body.getNavigation().getPath(),selected),"The original movement owner receives the selected reachable path rather than its stale partial route");
            helper.assertTrue(body.position().equals(queryPosition)&&project.cursor()==first&&project.escrow()==reserved
                    &&fixture.state.totalGold()==funds&&level.getBlockState(point).isAir(),
                    "Path selection neither relocates the native body nor places, consumes or pays for a construction step");
            close();helper.succeed();
        }
        private static boolean exactPath(net.minecraft.world.level.pathfinder.Path path,BlockPos destination){
            return path!=null&&path.canReach()&&path.getTarget().equals(destination)&&path.getEndNode()!=null
                    &&path.getEndNode().asBlockPos().equals(destination);
        }
        private String diagnostics(){
            var point=project.cursor()<steps.size()?steps.get(project.cursor()).position():null;
            var path=body==null?null:body.getNavigation().getPath();
            return NativeFixtureReadiness.describe(level,readiness,target.groundY()+1,setupStarted)+"/cursor="+project.cursor()+"/target="+point
                    +"/body="+(body==null?"absent":body.position())+"/distanceSquared="+(body==null||point==null?"unknown":body.distanceToSqr(Vec3.atCenterOf(point)))
                    +"/onGround="+(body==null?"unknown":body.onGround())+"/pathDone="+(body==null?"unknown":body.getNavigation().isDone())
                    +"/pathCanReach="+(path==null?"none":path.canReach())
                    +"/pathTarget="+(path==null?"none":path.getTarget())+"/pathEnd="+(path==null?"none":path.getEndNode())+"/lastPlacement="+lastPlacement;
        }
        void step()throws ReflectiveOperationException{
            if(closed)return;long tick=level.getGameTime();
            if(body==null){
                fixture.state.density(24);body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"Actual engineer body is available");
                body.setUUID(worker.id());body.setPersistenceRequired();body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                initial=Vec3.atBottomCenterOf(target.entrance());body.setPos(initial);helper.assertTrue(level.addFreshEntity(body),"The existing engineer starts once at the original shop entrance");started=tick;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger(),"Actual original engineer stays alive and independently mobile");
            if((tick-started)%10==0){physical.invoke(null,level,fixture.state,worker,body);duty.invoke(null,level,fixture.state,worker);}
            if(project.cursor()!=observedCursor){
                helper.assertTrue(project.cursor()==observedCursor+1,"One observed step consumes one material; no batch completion");
                helper.assertTrue(lastPlacement<0||tick-lastPlacement>=20,"Actual successive placements retain twenty elapsed native ticks");
                lastPlacement=tick;observedCursor=project.cursor();
            }
            helper.assertTrue(fixture.state.totalGold()==money&&project.escrow()==escrow-(project.cursor()-first),"Every real movement/placement conserves original funds and exact work escrow");
            if(project.cursor()<last)return;
            helper.assertTrue(project.cursor()==last&&body.position().distanceToSqr(initial)>16,"Native navigation actually carries the engineer away from the entrance through every original upper trim placement");
            for(var step:steps.subList(first,last))for(var cell:step.cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),"Every original upper trim cell exists after actual attended movement");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,"Local trim completion cannot certify the whole building or an inter-facility commute");
            close();helper.succeed();
        }
        @Override public void close(){
            if(closed)return;closed=true;if(body!=null)body.discard();for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
            if(observer!=null)observer.close();fixture.close();
        }
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,String template){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,Direction.NORTH,template,InfrastructurePlan.rooms(kind,box,80));
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
