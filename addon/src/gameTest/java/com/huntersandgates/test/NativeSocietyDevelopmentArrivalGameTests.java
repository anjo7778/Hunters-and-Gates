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
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Component-authored original paid prefix and one finite carried glass item.
 * One initial pose reproduces the saved full-shop arrival/LOS mismatch. Every
 * later body position and the next paid block come from native owners. This
 * does not claim a full build, supplier journey or a fix for the earlier fall. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentArrivalGameTests {
    private NativeSocietyDevelopmentArrivalGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_arrival_los",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void arrivedButOccludedEngineerWalksToAnotherOriginalStanceAndBuilds(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=87;
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Business company;
        final List<DevelopmentBlueprint.Step> steps;
        final BarrelBlockEntity stock;
        final BlockPos point,arrived;
        final Method physical,stance,present;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final long setupStarted=System.nanoTime(),money,escrow,supplierValue;
        TestHunters observer;
        Villager body;
        Vec3 initial,previous;
        boolean walking,closed;
        long workStarted=-1;
        double walked;

        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;
            try{
                var state=fixture.state;state.density(0);
                int x=1_300_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_300_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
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
                arrived=new BlockPos(box.minX()+6,target.groundY()+1,box.minZ()+6);
                helper.assertTrue(point.equals(new BlockPos(box.minX()+2,target.groundY()+2,box.minZ()+10))
                        &&steps.get(PREFIX).item()==Items.LIGHT_BLUE_STAINED_GLASS,
                        "The regression retains the failed original step eighty-seven and its east-facing shop geometry");
                long fundedTotal=state.totalGold();
                for(int i=0;i<PREFIX;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared paid prefix uses only the original native block writer");
                company=state.business(source.id());
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-PREFIX);field(company,"cash",company.cash()+PREFIX);
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(stock!=null&&stock.isEmpty(),"The declared initial source contains no hidden component materials");
                stock.setItem(0,new ItemStack(Items.LIGHT_BLUE_STAINED_GLASS));var carried=stock.removeItem(0,1);stock.setChanged();
                helper.assertTrue(carried.getCount()==1&&stock.isEmpty(),"One declared glass item enters custody once from actual native source stock");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());field(project,"cargoCount",1);
                field(worker,"location",project.anchor());field(worker,"destination","");
                helper.assertTrue(state.totalGold()==fundedTotal,"The explicit paid prefix transfers existing escrow into supplier cash without minting money");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                stance=CityDevelopment.class.getDeclaredMethod("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);stance.setAccessible(true);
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
            NativeFixtureReadiness.run(helper,"development_arrival_los",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),200,
                    ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original identity receives one ordinary native body");
                body.setUUID(worker.id());body.setPersistenceRequired();
                initial=Vec3.atBottomCenterOf(arrived).add(-.0370667006,0,-.1722677867);body.setPos(initial);previous=initial;
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup places the body at the actual failed sub-block offset");
                // Ordinary native physics establishes support before the
                // component publishes the view through the original join owner.
                return;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&level.getEntity(worker.id())==body,
                    "The same original engineer remains an actual independently moving body");
            double delta=body.position().distanceTo(previous);walked+=delta;previous=body.position();
            helper.assertTrue(delta<=1.5,"Every position after initial setup comes from bounded ordinary native movement");
            if(!walking){
                if(!body.onGround())return;
                var actual=clip(body.getEyePosition());var centered=clip(Vec3.atBottomCenterOf(arrived).add(0,body.getEyeHeight(),0));
                helper.assertTrue(body.distanceToSqr(Vec3.atBottomCenterOf(arrived))<=.25*.25
                        &&body.distanceToSqr(Vec3.atCenterOf(point))<=36&&actual.getType()==HitResult.Type.BLOCK
                        &&actual.getBlockPos().equals(point.north())&&level.getBlockState(point.north()).is(Blocks.LIGHT_BLUE_STAINED_GLASS)
                        &&(centered.getType()==HitResult.Type.MISS||centered.getBlockPos().equals(point))
                        &&!(Boolean)present.invoke(null,level,body,point),
                        "The real eye is occluded by the preceding original glass despite arriving within the unchanged quarter-block radius of an ideal clear stance");
                Vec3 queryPosition=body.position();
                var selected=(BlockPos)stance.invoke(null,level,body,target,point);
                helper.assertTrue(selected!=null&&!selected.equals(arrived)&&selected.getY()==target.groundY()+1
                        &&target.footprint().contains(selected.getX(),selected.getZ())
                        &&level.getBlockState(selected.below()).is(Blocks.SMOOTH_QUARTZ),
                        "Production selects another original supported interior floor instead of accepting the unusable arrived stance");
                fixture.state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                physical.invoke(null,level,fixture.state,worker,body);
                var path=body.getNavigation().getPath();var actualTarget=path==null?null:path.getTarget();
                helper.assertTrue(actualTarget!=null&&!actualTarget.equals(arrived)&&exactPath(path,actualTarget)
                        &&actualTarget.getY()==target.groundY()+1&&target.footprint().contains(actualTarget.getX(),actualTarget.getZ())
                        &&body.position().equals(queryPosition)&&project.cursor()==PREFIX&&project.escrow()==escrow&&cargoCount()==1,
                        "The original work owner installs a different exact reachable floor path without moving, consuming or paying during selection");
                walking=true;workStarted=level.getGameTime();return;
            }
            if((level.getGameTime()-workStarted)%10==0)physical.invoke(null,level,fixture.state,worker,body);
            helper.assertTrue(fixture.state.totalGold()==money&&project.escrow()==escrow-(project.cursor()-PREFIX)
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+(project.cursor()-PREFIX),
                    "The original accounts conserve money and charge exactly the actual attended work, including ordinary wages and funded retail restocking");
            if(project.cursor()==PREFIX)return;
            helper.assertTrue(project.cursor()==PREFIX+1&&cargoCount()==0&&stock.isEmpty()
                    &&walked>0&&body.position().distanceToSqr(initial)>0
                    &&(Boolean)present.invoke(null,level,body,point),
                    "Actual native walking changes the eye pose before the one carried glass is consumed by attended paid placement");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matches(level.getBlockState(cell.position()),cell.state()),
                    "The original glass cell survives the native writer and neighbor updates");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,
                    "One successful local work step does not commission the incomplete shop");
            close();helper.succeed();
        }
        private net.minecraft.world.phys.BlockHitResult clip(Vec3 eye){
            return level.clip(new ClipContext(eye,Vec3.atCenterOf(point),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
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
                    +"/cursor="+project.cursor()+"/target="+point+"/arrived="+arrived+"/body="+(body==null?"absent":body.position())
                    +"/onGround="+(body==null?"unknown":body.onGround())+"/pathTarget="+(path==null?"none":path.getTarget())
                    +"/pathEnd="+(path==null?"none":path.getEndNode())+"/pathDone="+(body==null?"unknown":body.getNavigation().isDone())+"/walked="+walked;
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
