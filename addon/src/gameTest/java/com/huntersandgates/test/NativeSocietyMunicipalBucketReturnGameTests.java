package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServicesCarrier;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native inventories, payment, attendance and Society NBT round trips.
 * Explicit endpoint positioning is not a native traveled route or process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalBucketReturnGameTests {
    private static final String BATCH="huntersgates_municipalbucketreturn";
    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void completedCisternReturnsOneBucketThroughSavedOriginalCourier(GameTestHelper helper)throws Exception{
        completedReturn(helper,InfrastructurePlan.RAIN_SUPPLIER_TEMPLATE_POLICY);
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void frozenReservoirAndPoweredReserveReturnOriginalBucketThroughSavedCourier(GameTestHelper helper)throws Exception{
        for(var policy:List.of(InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY,InfrastructurePlan.RESERVE_SUPPLIER_TEMPLATE_POLICY))
            completedReturn(helper,policy);
        helper.succeed();
    }

    private static void completedReturn(GameTestHelper helper,String policy)throws Exception{
        try(var run=new Refill(helper,policy)){
            run.finishRefill();
            var job=run.job();
            helper.assertTrue(job.complete()&&job.restored()==1&&job.bucketReturnPending()
                    &&run.workerId.equals(job.repairWorker())&&job.repairCargo()==null
                    &&count(run.destination,Items.BUCKET)==1,"Paid completed refill retains its original worker and one real civic bucket");
            run.duty();
            helper.assertTrue(job.bucketReturnPending()&&job.repairCargo()==null&&count(run.destination,Items.BUCKET)==1,
                    "Cistern attendance is not attendance at the physically distant civic locker");
            CityReconstruction.advance(run.level,run.state,run.cycle+31,8);
            helper.assertTrue(run.state.repairs().stream().anyMatch(j->j.id().equals(run.jobId)&&j.bucketReturnPending()),
                    "Old completed-job cleanup cannot discard outstanding bucket-return duty");
            run.reload();
            helper.assertTrue(run.job().bucketReturnPending()&&run.workerId.equals(run.job().repairWorker())
                    &&count(run.destination,Items.BUCKET)==1,"The native saved owner retains pending return without inventing item custody");
            run.stance(MunicipalRepairSupply.locker(run.civic));run.duty();
            job=run.job();var cargo=job.repairCargo();
            helper.assertTrue(!job.bucketReturnPending()&&job.repairWorker()==null&&cargo!=null&&cargo.item().equals("minecraft:bucket")
                    &&cargo.supplier().equals(run.source.id())&&cargo.carrier().equals(run.workerId)
                    &&count(run.destination,Items.BUCKET)==0&&run.state.publicBalance(0)==run.treasury-27,
                    "Actual attendance removes one bucket from civic inventory into original unpaid return cargo");
            run.reload();
            helper.assertTrue(cargo.equals(run.job().repairCargo())&&count(run.destination,Items.BUCKET)==0,
                    "Native serialization retains the exact reverse cargo after pickup");
            field(run.worker(),"location",run.source.id());run.stance(MunicipalRepairSupply.locker(run.source));
            for(int i=0;i<run.origin.getContainerSize();i++)run.origin.setItem(i,new ItemStack(Items.COBBLESTONE,64));
            run.duty();
            helper.assertTrue(cargo.equals(run.job().repairCargo())&&count(run.origin,Items.COBBLESTONE)==27*64
                    &&count(run.origin,Items.BUCKET)==0,"Full workshop storage retains original custody instead of discarding or duplicating a bucket");
            run.origin.setItem(7,ItemStack.EMPTY);run.duty();
            helper.assertTrue(run.job().repairCargo()==null&&count(run.origin,Items.BUCKET)==1
                    &&count(run.origin,Items.COBBLESTONE)==26*64&&count(run.destination,Items.BUCKET)==0
                    &&run.state.totalGold()==run.total&&run.state.publicBalance(0)==run.treasury-27,
                    "Physical return completes without a second payment or unrelated inventory mutation");
            CityReconstruction.advance(run.level,run.state,run.cycle+32,8);run.duty();
            helper.assertTrue(count(run.origin,Items.BUCKET)==1&&count(run.destination,Items.BUCKET)==0
                    &&run.state.publicBalance(0)==run.treasury-27,"Repeated work and ordinary expiry cannot create another returned container");
            // New genuine dry-cistern demand, with explicitly authored water
            // in the same saved layout. No additional bucket, iron or payment.
            var plan=InfrastructureServer.planFor(run.level).orElseThrow();
            var input=run.authorIntake();
            run.level.setBlock(run.tank,Blocks.CAULDRON.defaultBlockState(),3);
            var observe=MunicipalWaterMaintenance.class.getDeclaredMethod("observe",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,long.class);
            observe.setAccessible(true);observe.invoke(null,run.level,run.state,plan,run.cycle+32);
            var next=run.state.repairs().stream().filter(j->!j.complete()&&j.work()==CityLifeState.RepairWork.WATER_REFILL).findFirst().orElseThrow();
            CityReconstruction.advance(run.level,run.state,run.cycle+33,8);
            helper.assertTrue(run.workerId.equals(next.repairWorker()),"The original engineer can take a second real refill demand after return");
            run.stance(input.attended(),input.side());run.duty();
            helper.assertTrue(count(run.origin,Items.BUCKET)==0&&count(run.origin,Items.WATER_BUCKET)==1
                            &&count(run.origin,Items.IRON_INGOT)==0&&count(run.origin,Items.COBBLESTONE)==26*64
                            &&run.level.getBlockState(input.cell()).equals(input.empty())
                            &&next.repairCargo()==null&&run.state.totalGold()==run.total&&run.state.publicBalance(0)==run.treasury-27,
                    "The actual returned bucket can be filled a second time, without more iron or any extra payment");
        }
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void municipalBucketReturnRejectsUnavailableOrReplacedRemainder(GameTestHelper helper)throws Exception{
        try(var run=new Refill(helper)){
            run.finishRefill();
            helper.assertTrue(run.job().bucketReturnPending()&&count(run.destination,Items.BUCKET)==1,
                    "Actual completed refill reserves only physical return work");
            run.stance(MunicipalRepairSupply.locker(run.civic));
            var property=run.state.property(run.civic.id());
            field(property,"locked",true);run.duty();
            helper.assertTrue(run.job().bucketReturnPending()&&run.job().repairCargo()==null&&count(run.destination,Items.BUCKET)==1,
                    "A temporarily locked public worksite cannot surrender stock");
            field(property,"locked",false);
            var custom=new ItemStack(Items.BUCKET);
            custom.set(DataComponents.CUSTOM_NAME,Component.literal("Unrelated named container"));
            int slot=-1;
            for(int i=0;i<run.destination.getContainerSize();i++)if(run.destination.getItem(i).is(Items.BUCKET)){slot=i;break;}
            helper.assertTrue(slot>=0,"Original physical empty bucket exists");
            // Explicit external replacement, not a municipal transfer.
            run.destination.setItem(slot,custom);run.duty();
            helper.assertTrue(!run.job().bucketReturnPending()&&run.job().repairCargo()==null&&run.job().repairWorker()==null
                    &&ItemStack.matches(run.destination.getItem(slot),custom)&&count(run.origin,Items.BUCKET)==0
                    &&run.state.totalGold()==run.total&&run.state.publicBalance(0)==run.treasury-27,
                    "Absent plain remainder cancels only uncollected duty; a foreign component-bearing item is never taken or recreated");
            run.reload();run.duty();
            helper.assertTrue(!run.job().bucketReturnPending()&&run.job().repairCargo()==null
                    &&ItemStack.matches(run.destination.getItem(slot),custom),
                    "Canceled duty remains canceled after native owner reload");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void ordinaryRepairPassReleasesInvalidBucketReturnWithoutTakingItsRemainder(GameTestHelper helper)throws Exception{
        for(var policy:List.of(InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY,InfrastructurePlan.RAIN_SUPPLIER_TEMPLATE_POLICY,
                InfrastructurePlan.RESERVE_SUPPLIER_TEMPLATE_POLICY))try(var run=new Refill(helper,policy)){
            run.finishRefill();
            helper.assertTrue(run.job().bucketReturnPending()&&run.workerId.equals(run.job().repairWorker())
                    &&count(run.destination,Items.BUCKET)==1,"Paid refill leaves one uncollected bucket and its assigned return duty");
            long workerGold=run.worker().gold(),companyCash=run.state.business(run.source.id()).cash();
            // Explicit external employment change, in the same original saved
            // owners. The ordinary guarded repair pass must release this duty.
            var employees=CityLifeState.Business.class.getDeclaredField("employees");employees.setAccessible(true);
            @SuppressWarnings("unchecked") var staff=(Set<UUID>)employees.get(run.state.business(run.source.id()));
            helper.assertTrue(staff.remove(run.workerId),"The original employer actually loses this worker");
            field(run.worker(),"workplace","");run.state.changed();
            helper.assertTrue(CityReconstruction.advance(run.level,run.state,run.cycle+2,8)==0,
                    "Ordinary cleanup performs no new reconstruction or collection");
            helper.assertTrue(!run.job().bucketReturnPending()&&run.job().repairWorker()==null&&run.job().repairCargo()==null
                    &&count(run.destination,Items.BUCKET)==1&&count(run.origin,Items.BUCKET)==0
                    &&run.state.publicBalance(0)==run.treasury-27&&run.state.totalGold()==run.total
                    &&run.worker().gold()==workerGold&&run.state.business(run.source.id()).cash()==companyCash,
                    policy+": the shared guarded pass releases invalid work without moving the remainder or paying any account");
            run.reload();CityReconstruction.advance(run.level,run.state,run.cycle+3,8);run.duty();
            helper.assertTrue(!run.job().bucketReturnPending()&&run.job().repairWorker()==null&&run.job().repairCargo()==null
                    &&count(run.destination,Items.BUCKET)==1&&count(run.origin,Items.BUCKET)==0
                    &&run.worker().gold()==workerGold&&run.state.business(run.source.id()).cash()==companyCash
                    &&run.state.publicBalance(0)==run.treasury-27&&run.state.totalGold()==run.total,
                    policy+": cancellation survives the native owner reload without replaying collection or payment");
        }
        helper.succeed();
    }

    private record Intake(BlockPos cell,BlockPos attended,net.minecraft.world.level.block.state.BlockState empty,Direction side){}

    private static final class Refill implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility source,civic;
        final BlockPos tank;
        final BarrelBlockEntity origin,destination;
        final UUID workerId,jobId;
        final long cycle,treasury,total;
        final Method duty;
        final GameTestHelper helper;
        CityLifeState state;
        Villager body;
        Refill(GameTestHelper helper)throws Exception{this(helper,InfrastructurePlan.RAIN_SUPPLIER_TEMPLATE_POLICY);}
        Refill(GameTestHelper helper,String policy)throws Exception{
            this.helper=helper;
            fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                    policy,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
            level=fixture.level;state=fixture.state;
            try{
                var plan=InfrastructureServer.planFor(level).orElseThrow();
                source=plan.repairSupplier().orElseThrow();
                civic=plan.waterFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
                for(var f:plan.powerFacilities())for(var c:MunicipalPowerFixtures.cells(f))author(f,c.position());
                for(var f:plan.waterFacilities())for(var c:MunicipalWaterFixtures.cells(f))author(f,c.position());
                tank=MunicipalWaterFixtures.cells(civic).stream().filter(c->c.block()==Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
                origin=locker(source);destination=locker(civic);origin.clearContent();destination.clearContent();
                origin.setItem(0,new ItemStack(Items.WATER_BUCKET));
                var worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED
                        &&c.workplace().isEmpty()).findFirst().orElseThrow();
                workerId=worker.id();
                helper.assertTrue(state.employ(workerId,source.id()),"Existing civilian takes original workshop employment");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);
                cycle=CityLifeService.cycle(level.getServer());treasury=state.publicBalance(0);total=state.totalGold();
                level.setBlock(tank,Blocks.CAULDRON.defaultBlockState(),3);
                var observe=MunicipalWaterMaintenance.class.getDeclaredMethod("observe",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,long.class);
                observe.setAccessible(true);observe.invoke(null,level,state,plan,cycle);
                jobId=state.repairs().stream().filter(j->j.work()==CityLifeState.RepairWork.WATER_REFILL).findFirst().orElseThrow().id();
                duty=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
                duty.setAccessible(true);
                CityReconstruction.advance(level,state,cycle+1,8);
                helper.assertTrue(workerId.equals(job().repairWorker()),"Existing native procurement reserves the engineer against genuine dry-cistern demand");
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"Native engineer body exists");
                body.setUUID(workerId);body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                stance(MunicipalRepairSupply.locker(source));helper.assertTrue(level.addFreshEntity(body),"Actual body attends supplier locker");
            }catch(Exception|Error failure){close();throw failure;}
        }
        void finishRefill()throws Exception{
            duty();
            helper.assertTrue(job().repairCargo()!=null&&job().repairCargo().item().equals("minecraft:water_bucket")
                    &&count(origin,Items.WATER_BUCKET)==0&&state.publicBalance(0)==treasury,"Original courier collects sole real water bucket");
            field(worker(),"location",civic.id());stance(MunicipalRepairSupply.locker(civic));duty();
            helper.assertTrue(job().repairCargo()==null&&count(destination,Items.WATER_BUCKET)==1&&state.publicBalance(0)==treasury-26,
                    "Existing physical delivery pays original supplier exactly once");
            stance(tank);CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(MunicipalWaterFixtures.waterLevel(level.getBlockState(tank))==3
                    &&count(destination,Items.BUCKET)==1&&state.publicBalance(0)==treasury-27&&state.totalGold()==total,
                    "Original actual refill completes and preserves its native remainder and accounting");
        }
        Intake authorIntake(){
            if(source.municipalReserveSupplier()){
                for(var cell:MunicipalReserveIntake.waterCells(source))for(var side:Direction.values())author(source,cell.relative(side));
                for(var cell:MunicipalReserveIntake.waterCells(source))author(source,cell);
                author(source,MunicipalRainCollector.position(source));
                author(source,MunicipalReserveIntake.pump(source));author(source,MunicipalReserveIntake.power(source));
                return new Intake(MunicipalReserveIntake.waterCells(source).getFirst(),MunicipalReserveIntake.pump(source),
                        Blocks.AIR.defaultBlockState(),Direction.SOUTH);
            }
            var cell=source.municipalRainSupplier()?MunicipalRainCollector.position(source):MunicipalWaterReservoir.cells(source).getFirst();
            author(source,cell);
            level.setBlock(cell,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3),3);
            return new Intake(cell,cell,Blocks.CAULDRON.defaultBlockState(),source.municipalRainSupplier()?Direction.EAST:Direction.SOUTH);
        }
        CityLifeState.RepairJob job(){return state.repairs().stream().filter(j->j.id().equals(jobId)).findFirst().orElseThrow();}
        CityLifeState.Civilian worker(){return state.civilian(workerId);}
        void duty()throws Exception{duty.invoke(null,level,state,worker());}
        void reload()throws Exception{
            var restored=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                    fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            fixture.carrier.hg$setServices(restored.hg$getServices());
            state=CityLifeService.state(level.getServer());
            helper.assertTrue(state!=null&&state.civilian(workerId)!=null&&level.getEntity(workerId)==body,"Native owner decode retains the same existing body identity");
        }
        void author(InfrastructurePlan.Facility f,BlockPos p){level.setBlock(p,ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),3);}
        BarrelBlockEntity locker(InfrastructurePlan.Facility f){var p=MunicipalRepairSupply.locker(f);author(f,p);return (BarrelBlockEntity)level.getBlockEntity(p);}
        void stance(BlockPos target){stance(target,Direction.NORTH);}
        void stance(BlockPos target,Direction side){
            var feet=target.relative(side,2);level.setBlock(feet.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            for(int h=0;h<2;h++)for(int d=1;d<=2;d++)level.setBlock(target.relative(side,d).above(h),Blocks.AIR.defaultBlockState(),3);
            body.setPos(Vec3.atBottomCenterOf(feet));
        }
        @Override public void close(){if(body!=null)body.discard();fixture.close();}
    }
    private static int count(BarrelBlockEntity b,Item item){
        int n=0;for(int i=0;i<b.getContainerSize();i++)if(b.getItem(i).is(item))n+=b.getItem(i).getCount();return n;
    }
    private static void field(Object target,String name,Object value)throws Exception{
        var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);
    }
}
