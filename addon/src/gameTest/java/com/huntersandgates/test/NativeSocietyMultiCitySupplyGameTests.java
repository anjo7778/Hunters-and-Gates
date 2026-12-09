package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.citylife.CityLifeState.*;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Declared native supply components at two saved sites. Existing employees,
 * finite fixture inputs, real native attendance and original custody owners
 * are retained. These tests do not claim naturally generated mines or travel. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMultiCitySupplyGameTests {
    private NativeSocietyMultiCitySupplyGameTests(){}

    @GameTest(template="empty",batch="huntersgates_multi_city_supply",timeoutTicks=300)
    public static void secondCityRepairCollectsAndReturnsOnlyItsOriginalNativeStock(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h)){
            var source=f.site(1,FacilityKind.WORKSHOP);var civic=f.site(1,FacilityKind.GOVERNMENT);
            var conductor=MunicipalPowerFixtures.cells(civic).stream().filter(c->c.block()==Blocks.COPPER_BLOCK).findFirst().orElseThrow();
            var original=f.level.getBlockState(conductor.position());
            long money=f.state.totalGold(),treasury=f.state.publicBalance(0);
            CityReconstruction.observe(f.level,List.of(conductor.position()));
            f.level.setBlock(conductor.position(),Blocks.AIR.defaultBlockState(),18);
            var job=f.state.repairs().stream().filter(j->j.facility().equals(civic.id())).findFirst().orElseThrow();
            var owner=Class.forName("com.huntersandgates.citylife.CityRepairProcurement");
            Method request=owner.getDeclaredMethod("request",ServerLevel.class,CityLifeState.class,RepairJob.class);
            Method duty=owner.getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,RepairJob.class,Civilian.class);
            request.setAccessible(true);duty.setAccessible(true);
            f.stock(0).setItem(0,new ItemStack(Items.COPPER_BLOCK,3));
            h.assertTrue(!(Boolean)request.invoke(null,f.level,f.state,job)&&job.repairWorker()==null,
                    "Another city's real stock cannot authorize a repair collection at the empty local workshop");
            f.stock(1).setItem(0,new ItemStack(Items.COPPER_BLOCK));
            h.assertTrue((Boolean)request.invoke(null,f.level,f.state,job)&&f.worker(1).id().equals(job.repairWorker()),
                    "The local original stock reserves only its own city's existing engineer");
            f.body(f.worker(1),MunicipalRepairSupply.locker(source).east(2));
            h.assertTrue((Boolean)duty.invoke(null,f.level,f.state,job,f.worker(1))&&f.stock(1).isEmpty()
                    &&job.repairCargo()!=null&&job.repairCargo().supplier().equals(source.id())
                    &&job.repairCargo().carrier().equals(f.worker(1).id())&&f.stock(0).getItem(0).getCount()==3,
                    "Actual local attendance transfers exactly one native item into the original job's unpaid cargo");
            var copied=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            var retained=copied.repairs().stream().filter(j->j.id().equals(job.id())).findFirst().orElseThrow();
            h.assertTrue(retained.repairCargo()!=null&&retained.repairCargo().supplier().equals(source.id())&&copied.totalGold()==money,
                    "Reload retains the second site's exact original supplier and unpaid cargo without changing money");
            // Declared external-restoration control: no delivery has occurred.
            f.level.setBlock(conductor.position(),original,18);
            h.assertTrue((Boolean)duty.invoke(null,f.level,f.state,job,f.worker(1))&&job.repairCargo()==null
                    &&f.stock(1).getItem(0).is(Items.COPPER_BLOCK)&&f.stock(1).getItem(0).getCount()==1
                    &&f.stock(0).getItem(0).getCount()==3&&f.state.publicBalance(0)==treasury&&f.state.totalGold()==money,
                    "Superseded work returns the same unpaid input to its original local barrel without a fee or cross-city deposit");
        }h.succeed();
    }

    /** Both damaged districts share the same reconstruction pass, not a
     * second budget. Declared endpoint attendance is not a travel claim. */
    @GameTest(template="empty",batch="huntersgates_multi_city_supply",timeoutTicks=300)
    public static void simultaneousDistrictDamageRetainsBothOriginalCustodiesAndPaysOnlyActualRepair(GameTestHelper h)throws Exception{
        try(var f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h)){
            var owner=Class.forName("com.huntersandgates.citylife.CityRepairProcurement");
            Method request=owner.getDeclaredMethod("request",ServerLevel.class,CityLifeState.class,RepairJob.class);
            Method duty=owner.getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,RepairJob.class,Civilian.class);
            request.setAccessible(true);duty.setAccessible(true);
            var civics=List.of(f.site(0,FacilityKind.GOVERNMENT),f.site(1,FacilityKind.GOVERNMENT));
            var positions=civics.stream().map(c->MunicipalPowerFixtures.cells(c).stream()
                    .filter(cell->cell.block()==Blocks.COPPER_BLOCK).findFirst().orElseThrow().position()).toList();
            var originals=positions.stream().map(f.level::getBlockState).toList();
            long total=f.state.totalGold(),treasury=f.state.publicBalance(0),cycle=CityLifeService.cycle(f.level.getServer());
            CityReconstruction.observe(f.level,positions);
            CityReconstruction.observe(f.level,List.of(positions.get(0),positions.get(1),positions.get(0)));
            h.assertTrue(f.state.repairs().size()==2,"Overlapping district incidents preserve exactly two original claims");
            for(var point:positions)f.level.setBlock(point,Blocks.AIR.defaultBlockState(),18);
            var jobs=civics.stream().map(c->f.state.repairs().stream().filter(j->j.facility().equals(c.id())).findFirst().orElseThrow()).toList();
            for(int city=0;city<2;city++){
                var source=f.site(city,FacilityKind.WORKSHOP);
                f.stock(city).setItem(0,new ItemStack(Items.COPPER_BLOCK));
                h.assertTrue((Boolean)request.invoke(null,f.level,f.state,jobs.get(city))
                                &&f.worker(city).id().equals(jobs.get(city).repairWorker()),
                        "Each district independently reserves its own original worker");
                f.body(f.worker(city),MunicipalRepairSupply.locker(source).east(2));
                h.assertTrue((Boolean)duty.invoke(null,f.level,f.state,jobs.get(city),f.worker(city))
                                &&f.stock(city).isEmpty()&&jobs.get(city).repairCargo()!=null
                                &&jobs.get(city).repairCargo().supplier().equals(source.id()),
                        "Each real local attendance takes exactly one actual unpaid material");
            }
            var reloaded=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(reloaded.totalGold()==total&&reloaded.repairs().size()==2
                            &&jobs.stream().allMatch(j->reloaded.repairs().stream().anyMatch(saved->saved.id().equals(j.id())
                                &&j.repairCargo().equals(saved.repairCargo()))),
                    "A strict shared save retains both original independent claims and physical custody records");
            h.assertTrue(CityReconstruction.advance(f.level,f.state,cycle+1,8)==0
                            &&f.state.publicBalance(0)==treasury&&positions.stream().allMatch(p->f.level.getBlockState(p).isAir()),
                    "No district receives a repair or pays a fee while its material remains in transit custody");
            f.level.setBlock(positions.get(0),originals.get(0),18);
            h.assertTrue((Boolean)duty.invoke(null,f.level,f.state,jobs.get(0),f.worker(0))
                            &&jobs.get(0).repairCargo()==null&&f.stock(0).getItem(0).is(Items.COPPER_BLOCK)
                            &&f.stock(0).getItem(0).getCount()==1&&jobs.get(1).repairCargo()!=null
                            &&f.stock(1).isEmpty()&&f.state.publicBalance(0)==treasury,
                    "External restoration retires only the first district's unpaid cargo back into its original stock");
            // Explicit fixture arrival: normal duty still checks the actual
            // original locker, source identity, physical item and funding.
            var civic=civics.get(1);var worker=f.worker(1);var body=f.bodies.get(1);
            var locker=MunicipalRepairSupply.locker(civic);var stance=locker.east(2);
            NativeSocietyMultiCityDevelopmentGameTests.field(worker,"location",civic.id());
            body.moveTo(stance.getX()+.5,stance.getY(),stance.getZ()+.5,0,0);
            h.assertTrue((Boolean)duty.invoke(null,f.level,f.state,jobs.get(1),worker)
                            &&jobs.get(1).repairCargo()==null&&f.state.publicBalance(0)==treasury-18,
                    "The second original district accepts its own actual input and pays exactly the existing material price");
            var work=positions.get(1).south(2);
            body.moveTo(work.getX()+.5,work.getY(),work.getZ()+.5,0,0);
            h.assertTrue(CityReconstruction.advance(f.level,f.state,cycle+1,8)==1
                            &&jobs.stream().allMatch(RepairJob::complete)
                            &&f.level.getBlockState(positions.get(1)).equals(originals.get(1))
                            &&f.state.publicBalance(0)==treasury-19&&f.state.totalGold()==total,
                    "Only the second district performs a paid native repair; external restoration adds no invoice");
            h.assertTrue(CityReconstruction.advance(f.level,f.state,cycle+1,8)==0
                            &&f.state.publicBalance(0)==treasury-19&&f.stock(0).getItem(0).getCount()==1,
                    "Repeated scheduling cannot replay the payment or consume the other district's returned item");
        }h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_multi_city_raw_supply",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+91)
    public static void twoCityEngineersMineIndependentFiniteInputsDuringTheSameNativeTicks(GameTestHelper h)throws Exception{
        new ConcurrentMining(h).start();
    }

    private static final class ConcurrentMining implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyMultiCityDevelopmentGameTests.Fixture f;
        final List<DevelopmentProject> projects=new ArrayList<>();final List<Long> escrows=new ArrayList<>();
        final List<MunicipalOreYard.Cell> ores=new ArrayList<>();
        final Set<Long> chunks=new TreeSet<>(),forced=new TreeSet<>();final List<TestHunters> observers=new ArrayList<>();final Method work;
        final boolean mobGriefing;final long money,setupStarted=System.nanoTime();
        long started=-1;boolean closed;
        ConcurrentMining(GameTestHelper h)throws Exception{
            this.h=h;f=new NativeSocietyMultiCityDevelopmentGameTests.Fixture(h);
            mobGriefing=f.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            try{
                f.fundRetailDemand(h,0);f.fundRetailDemand(h,1);
                CityDevelopment.advance(f.level,f.state,3);
                // Current-demand admission reinspects the complete original
                // target, so retain those fixture chunks as well as the yard.
                for(var facility:f.plan.facilities()){
                    var b=facility.footprint();
                    for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)
                        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)retain(x,z);
                }
                for(int city=0;city<2;city++){
                    var source=f.site(city,FacilityKind.WORKSHOP);var project=f.state.development(f.site(city,FacilityKind.SHOP).id());
                    h.assertTrue(project!=null&&f.worker(city).id().equals(project.worker()),"Each current funded native project owns its existing local engineer");
                    h.assertTrue(DevelopmentBlueprint.steps(f.site(city,FacilityKind.SHOP)).getFirst().item()==Items.IRON_BARS,
                            "Each declared immediate demand needs the original finite iron input");
                    projects.add(project);escrows.add(project.escrow());var b=source.footprint();
                    for(int x=Math.floorDiv(b.minX(),16)-1;x<=Math.floorDiv(b.maxX(),16)+1;x++)
                        for(int z=Math.floorDiv(b.minZ(),16)-1;z<=Math.floorDiv(b.maxZ(),16)+1;z++){
                            retain(x,z);
                        }
                    // The original civilian lifecycle retains native bodies
                    // only near a real observer with positive local density.
                    var observer=TestHunters.unawakened(h);observers.add(observer);
                    var entrance=source.entrance().east(3);
                    observer.player.setPos(entrance.getX()+.5,entrance.getY(),entrance.getZ()+.5);
                    f.level.addNewPlayer(observer.player);
                    var stock=f.stock(city);h.assertTrue(stock!=null&&stock.isEmpty(),"Both native fixture workshops start without hidden input stock");
                    stock.setItem(0,new ItemStack(Items.IRON_PICKAXE));stock.setItem(1,new ItemStack(Items.IRON_INGOT,5));
                    stock.setItem(2,new ItemStack(Items.COAL));
                    ores.add(MunicipalOreYard.cells(source).stream().filter(c->c.resource()==MunicipalOreYard.Resource.IRON).findFirst().orElseThrow());
                }
                var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
                work=raw.getDeclaredMethod("workDevelopment",ServerLevel.class,CityLifeState.class,DevelopmentProject.class,
                        InfrastructurePlan.Facility.class,Civilian.class);work.setAccessible(true);
                f.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,f.level.getServer());money=f.state.totalGold();
            }catch(Exception|Error failure){close();throw failure;}
        }
        void start(){NativeFixtureReadiness.run(h,"two_city_native_finite_mining",
                ()->NativeFixtureReadiness.ready(f.level,chunks,81),90,
                ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,
                this::diagnostics);}
        void step()throws Exception{
            if(closed)return;
            if(started<0){
                for(int city=0;city<2;city++)f.body(f.worker(city),ores.get(city).position().south()).setPersistenceRequired();
                f.state.density(2);started=f.level.getGameTime();
            }
            long elapsed=f.level.getGameTime()-started;int completed=0;
            for(int city=0;city<2;city++){
                var source=f.site(city,FacilityKind.WORKSHOP);var project=projects.get(city);var ore=ores.get(city);
                var body=CityLifeService.transitBody(f.level,f.worker(city).id());
                h.assertTrue(body!=null&&body==f.bodies.get(city)&&body.isAlive()&&!body.isRemoved(),
                        "Each original worker retains the same native body under ordinary local visibility admission");
                if(f.state.municipalOreMask(source.id())==0){
                    work.invoke(null,f.level,f.state,project,source,f.worker(city));
                    work.invoke(null,f.level,f.state,project,source,f.worker(city));
                }
                long mask=f.state.municipalOreMask(source.id());
                h.assertTrue(elapsed>=60||mask==0,"Same-tick repeated attendance cannot shorten either original sixty-tick mining requirement");
                h.assertTrue(mask==0||mask==(1L<<ore.index()),"Each source can deplete only its own exact original iron cell");
                h.assertTrue(project.cursor()==0&&project.escrow()==escrows.get(city)
                        &&((Number)NativeSocietyMultiCityDevelopmentGameTests.read(project,"cargoCount")).intValue()==0,
                        "Raw extraction alone cannot claim construction, custody or paid placement");
                if(mask!=0){
                    completed++;
                    var stock=f.stock(city);int raw=0;for(int slot=0;slot<stock.getContainerSize();slot++)if(stock.getItem(slot).is(Items.RAW_IRON))raw+=stock.getItem(slot).getCount();
                    h.assertTrue(raw==1&&stock.getItem(0).is(Items.IRON_PICKAXE)&&stock.getItem(0).getDamageValue()==1
                            &&stock.getItem(1).getCount()==5&&stock.getItem(2).getCount()==1&&f.level.getBlockState(ore.position()).isAir(),
                            "One real finite cell and one tool wear produce exactly one native iron item at each independent workshop");
                }
            }
            if(elapsed==0||elapsed==30||elapsed==60)com.mojang.logging.LogUtils.getLogger().info("HG_MULTI_MINING {}",diagnostics());
            h.assertTrue(f.state.totalGold()==money,"Concurrent native material work preserves the existing economy owner");
            if(completed!=2)return;
            h.assertTrue(elapsed<=61,"Both independent workers progress during the same native ticks instead of serially borrowing global attendance");
            var restored=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            for(int city=0;city<2;city++)h.assertTrue(restored.municipalOreMask(f.site(city,FacilityKind.WORKSHOP).id())==(1L<<ores.get(city).index()),
                    "Both independent finite depletion receipts survive the same strict saved state");
            close();h.succeed();
        }
        private void retain(int x,int z){
            var key=ChunkPos.asLong(x,z);chunks.add(key);f.level.getChunk(x,z);
            if(!f.level.getForcedChunks().contains(key)){f.level.setChunkForced(x,z,true);forced.add(key);}
        }
        private String diagnostics(){
            var rows=new ArrayList<String>();
            try{
                var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
                var task=raw.getDeclaredMethod("developmentTask",ServerLevel.class,CityLifeState.class,DevelopmentProject.class,
                        InfrastructurePlan.Facility.class,Civilian.class);task.setAccessible(true);
                var workField=raw.getDeclaredField("WORK");workField.setAccessible(true);
                var attendance=((java.util.Map<?,?>)workField.get(null)).get(f.level);
                for(int city=0;city<2;city++){
                    var source=f.site(city,FacilityKind.WORKSHOP);var target=f.site(city,FacilityKind.SHOP);var worker=f.worker(city);
                    var body=f.level.getEntity(worker.id());var box=target.footprint();boolean loaded=true;
                    for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)
                        for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)loaded&=f.level.hasChunk(x,z);
                    rows.add("city="+city+"/target_loaded="+loaded+"/worker="+worker.routine()+":"+worker.location()
                            +"/project_worker="+projects.get(city).worker()+"/body="+(body==null?"absent":body.position()+":"+body.isAlive()+":"+body.isRemoved())
                            +"/ore="+f.level.getBlockState(ores.get(city).position())+"/mask="+f.state.municipalOreMask(source.id())
                            +"/task="+task.invoke(null,f.level,f.state,projects.get(city),source,worker));
                }
                rows.add("attendance="+attendance);
            }catch(Exception failure){rows.add("diagnostic_error="+failure);}
            return NativeFixtureReadiness.describe(f.level,chunks,81,setupStarted)+"/elapsed="+(started<0?-1:f.level.getGameTime()-started)+"/"+String.join(";",rows);
        }
        @Override public void close(){if(closed)return;closed=true;
            try{f.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(mobGriefing,f.level.getServer());
                for(long key:forced)f.level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
            }finally{try{for(var observer:observers)observer.close();}finally{f.close();}}
        }
    }
}
