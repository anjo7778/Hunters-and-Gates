package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.citylife.MunicipalPlantCustody;
import com.huntersandgates.citylife.MunicipalWaterMaintenance;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native admission controls for the shared engineer. The declared repair
 * record is observed in the current or previous native cycle; this component
 * does not replace the separate real cycle-maturity or attended work tests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalPlantPriorityGameTests {
    private NativeSocietyMunicipalPlantPriorityGameTests(){}

    @GameTest(template="empty",batch="huntersgates_plant_immature_repair_priority",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+21)
    public static void newlyObservedRefillCannotSuppressAvailablePlantWork(GameTestHelper helper)throws Exception{
        new Priority(helper,false).start();
    }

    @GameTest(template="empty",batch="huntersgates_plant_mature_repair_priority",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+21)
    public static void matureActionableRefillRetainsPriorityOverNewPlantWork(GameTestHelper helper)throws Exception{
        new Priority(helper,true).start();
    }

    private static final class Priority {
        final GameTestHelper h;
        final NativeSocietyMunicipalPlantOperationsGameTests.PlantFixture f;
        final boolean mature;
        boolean ran;
        Priority(GameTestHelper h,boolean mature)throws Exception{
            this.h=h;this.mature=mature;
            f=new NativeSocietyMunicipalPlantOperationsGameTests.PlantFixture(h);
            try{
                // Declare only one later empty-cistern demand. Other initial
                // cisterns and residents cannot introduce competing jobs while
                // the original entity IO reaches readiness.
                for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)
                    f.level.setBlock(MunicipalWaterFixtures.cistern(f.source,i),MunicipalWaterFixtures.contents(3),3);
                for(var person:f.state.civilians())if(person!=f.worker)
                    NativeSocietyMunicipalGenerationGameTests.OperatingFixture.field(person,"routine",CityLifeState.Routine.SHELTERED);
            }catch(Exception|Error failure){f.close();throw failure;}
        }
        void start(){NativeFixtureReadiness.run(h,"plant_repair_cycle_priority_"+mature,
                ()->NativeFixtureReadiness.ready(f.level,f.chunks,81)&&CityLifeService.cycle(f.level.getServer())>0,20,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},f::close,
                ()->"mature="+mature+"/cycle="+CityLifeService.cycle(f.level.getServer())+"/game_tick="+f.level.getGameTime()+"/ran="+ran);}
        List<CompoundTag> nativeOwners(){
            var tags=new ArrayList<CompoundTag>();var access=f.level.registryAccess();
            tags.add(f.stock.saveWithoutMetadata(access));tags.add(f.workshopStock.saveWithoutMetadata(access));
            tags.add(f.filter.saveWithoutMetadata(access));
            for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++)tags.add(f.furnace(bank).saveWithoutMetadata(access));
            return List.copyOf(tags);
        }
        void step()throws ReflectiveOperationException{
            if(ran)return;ran=true;
            h.assertTrue(f.state.repairs().isEmpty()&&f.job()==null,"Fresh component has no pre-existing repair or plant custody");
            f.declareDutyAt(f.employer);
            var cistern=MunicipalWaterFixtures.cistern(f.source,0);
            f.level.setBlock(cistern,Blocks.CAULDRON.defaultBlockState(),3);
            f.stock.setItem(0,new ItemStack(Items.OAK_LOG,8));
            f.stock.setItem(1,new ItemStack(Items.WATER_BUCKET));f.stock.setChanged();
            long cycle=CityLifeService.cycle(f.level.getServer()),tick=f.level.getGameTime();
            long observedCycle=mature?cycle-1:cycle;
            // Only this declared input record differs. The original native
            // cycle and world time are read, never written or advanced here.
            var observe=MunicipalWaterMaintenance.class.getDeclaredMethod("observe",ServerLevel.class,
                    CityLifeState.class,InfrastructurePlan.class,long.class);
            observe.setAccessible(true);observe.invoke(null,f.level,f.state,f.plan,observedCycle);
            h.assertTrue(f.state.repairs().size()==1,"Exactly the authored empty cistern creates refill demand");
            var repair=f.state.repairs().iterator().next();
            h.assertTrue(repair.work()==CityLifeState.RepairWork.WATER_REFILL&&repair.facility().equals(f.source.id())
                            &&repair.observedCycle()==observedCycle&&repair.repairWorker()==null&&repair.repairCargo()==null,
                    "Declared refill starts with its original observation cycle and no reserved worker or extracted cargo");
            var nativeBefore=nativeOwners();var company=f.state.business(f.employer.id());
            long treasury=f.state.publicBalance(f.source.countryId()),total=f.state.totalGold(),gold=f.worker.gold();
            long cash=company.cash(),sales=company.totalSales(),wages=company.totalWages();

            // Call plant admission first: an already reserved repair worker
            // would conceal whether unassigned repair demand has priority.
            f.advance();
            h.assertTrue(repair.repairWorker()==null&&repair.repairCargo()==null,
                    "Plant priority inspection cannot reserve a repair worker or manufacture bucket custody");
            if(mature)h.assertTrue(f.job()==null,"Mature actionable refill suppresses a competing new plant reservation");
            else assertPlant("Newly observed refill leaves the original engineer available for real plant input demand");

            int written=CityReconstruction.advance(f.level,f.state,cycle,8);
            h.assertTrue(written==0&&!repair.complete()&&repair.cursor()==0&&repair.restored()==0
                            &&repair.repairCargo()==null&&!repair.bucketReturnPending()
                            &&f.level.getBlockState(cistern).is(Blocks.CAULDRON),
                    "Admission alone performs no refill, extraction, restoration or bucket return without native attendance");
            if(mature)h.assertTrue(f.worker.id().equals(repair.repairWorker())&&f.job()==null,
                    "The original reconstruction owner reserves the same on-duty engineer for mature refill work");
            else{
                h.assertTrue(repair.repairWorker()==null,"The reconstruction owner leaves current-cycle demand unreserved");
                assertPlant("Immature reconstruction cannot release or steal the current plant reservation");
            }
            h.assertTrue(nativeOwners().equals(nativeBefore)&&f.state.publicBalance(f.source.countryId())==treasury
                            &&f.state.totalGold()==total&&f.worker.gold()==gold&&company.cash()==cash
                            &&company.totalSales()==sales&&company.totalWages()==wages,
                    "Both priority outcomes preserve exact native inventories, furnace progress, public funds, wages and sales");
            h.assertTrue(f.level.getGameTime()==tick&&CityLifeService.cycle(f.level.getServer())==cycle
                            &&f.level.getEntity(f.worker.id())==null&&f.worker.trip()==null,
                    "Priority reads the unchanged native clocks and creates no body or journey");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            var retained=saved.repairs().stream().filter(job->job.id().equals(repair.id())).findFirst().orElseThrow();
            h.assertTrue(retained.observedCycle()==observedCycle&&Objects.equals(retained.repairWorker(),repair.repairWorker())
                            &&retained.repairCargo()==null&&retained.cursor()==0&&!retained.complete(),
                    "The original Society codec retains repair maturity and exactly its admitted worker reservation");
            var plants=NativeSocietyMunicipalPlantOperationsGameTests.PlantFixture.jobs(saved);
            h.assertTrue(mature?plants.isEmpty():plants.size()==1&&plants.getFirst().worker().equals(f.worker.id())
                            &&plants.getFirst().phase()==MunicipalPlantCustody.Phase.PICKUP&&plants.getFirst().count()==0,
                    "Saved plant custody remains exclusive with repair duty and contains no unearned cargo");
            f.close();h.succeed();
        }
        void assertPlant(String message){
            var plant=f.job();
            h.assertTrue(plant!=null&&plant.worker().equals(f.worker.id())&&plant.work()==MunicipalPlantCustody.Work.INPUT
                            &&plant.item().equals("minecraft:oak_log")&&plant.phase()==MunicipalPlantCustody.Phase.PICKUP&&plant.count()==0,message);
        }
    }
}
