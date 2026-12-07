package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Additional finite endpoint controls for write custody and synchronous
 * callbacks. The four original writer probes remain byte-for-byte unchanged.
 * Explicit fixture attendance and the declared high-cash boundary do not
 * certify ordinary travel, naturally earned capital or process recovery. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentCustodyGameTests {
    private static final String BATCH="huntersgates_city_development_custody";
    private NativeSocietyDevelopmentCustodyGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void throwingForeignInventoryRetainsInputAndBlocksNewSupply(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var seller=TestHunters.awakened(h)){
            boolean[] fired={false};Throwable caught=null;
            long money=f.state.totalGold(),provider=f.providerValue(),wages=f.company.totalWages(),gold=f.worker.gold();
            long changes=f.state.changes();f.original.data.setDirty(false);
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.step.position())
                        &&f.level.getBlockState(f.step.position()).is(Blocks.IRON_DOOR)){
                    fired[0]=true;
                    // A declared external inventory replaces the in-flight
                    // lower half. Its actual item must never be rolled back.
                    f.level.setBlock(f.step.position(),Blocks.BARREL.defaultBlockState(),18);
                    var foreign=(BarrelBlockEntity)f.level.getBlockEntity(f.step.position());
                    if(foreign==null)throw new AssertionError("Declared native inventory did not exist");
                    foreign.setItem(0,new ItemStack(Items.EMERALD));
                    f.level.setBlock(f.step.position().above(),Blocks.AIR.defaultBlockState(),18);
                    throw new IllegalStateException("Declared foreign-inventory callback failure");
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}catch(InvocationTargetException failure){caught=failure.getCause();}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            var foreign=f.level.getBlockEntity(f.step.position());
            h.assertTrue(fired[0]&&caught!=null&&foreign instanceof BarrelBlockEntity barrel
                    &&barrel.getItem(0).is(Items.EMERALD)&&barrel.getItem(0).getCount()==1
                    &&f.level.getBlockState(f.step.position().above()).isAir()&&f.cargo()==0
                    &&f.project.cursor()==f.prefix&&f.project.escrow()==f.escrow&&f.project.repairIndex()==-1
                    &&f.state.totalGold()==money&&f.providerValue()==provider&&f.company.totalWages()==wages&&f.worker.gold()==gold
                    &&f.state.changes()>changes&&f.original.data.isDirty()&&!f.guarded(),
                    "An exceptional foreign inventory keeps its consumed door input and actual contents, receives no payment, persists custody and releases the shared guard");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development();
            h.assertTrue(saved.cursor()==f.prefix&&saved.escrow()==f.escrow&&number(saved,"cargoCount")==0,
                    "The existing codec cannot recreate material retained by a failed native write");

            // A second declared finite door is available in the real supplier
            // barrel. The worker is physically at that original source now.
            f.stock.setItem(0,new ItemStack(Items.IRON_DOOR));
            f.atSource();f.work();f.work();
            seller.player.setPos(Vec3.atBottomCenterOf(f.source.terminal().north(2)));
            seller.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_DOOR));
            var quote=MunicipalSupplyIntake.quote(seller.player,f.source.id());
            f.record("foreign-inventory",Map.of("callback",fired[0],"caught",caught.toString(),"quote_available",quote.available()));
            h.assertTrue(f.cargo()==0&&count(f.stock,Items.IRON_DOOR)==1&&!quote.available()
                    &&seller.player.getMainHandItem().getCount()==1&&f.level.getBlockEntity(f.step.position())==foreign
                    &&((BarrelBlockEntity)foreign).getItem(0).is(Items.EMERALD)&&f.state.totalGold()==money
                    &&f.providerValue()==provider&&f.company.totalWages()==wages&&f.worker.gold()==gold
                    &&f.project.cursor()==f.prefix&&f.project.escrow()==f.escrow&&!f.guarded()
                    &&CityDevelopment.status(f.level,f.state,f.source).stream().anyMatch(s->s.contains("awaiting site inspection")),
                    "A retained fragment holds both actual source pickup and funded intake without consuming a second input or overwriting the foreign inventory");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void callbackCannotChangeTheSameProjectsPendingWork(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var installed=DevelopmentBlueprint.steps(f.target).getFirst();
            h.assertTrue(installed.cells().stream().allMatch(c->DevelopmentBlueprint.matches(f.level.getBlockState(c.position()),c.state()))
                    &&installed.position().distSqr(f.step.position())>4,"A distinct real paid prefix cell exists before declared callback damage");
            long money=f.state.totalGold(),provider=f.providerValue();boolean[] fired={false},nestedDuty={false};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.step.position())
                        &&f.level.getBlockState(f.step.position()).is(Blocks.IRON_DOOR)){
                    fired[0]=true;
                    for(var cell:installed.cells())f.level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),18);
                    try{
                        CityDevelopment.advance(f.level,f.state,CityLifeService.cycle(f.level.getServer()));
                        nestedDuty[0]=(boolean)invoke(CityDevelopment.class,"duty",
                                new Class<?>[]{ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class},f.level,f.state,f.worker);
                        f.work();
                    }catch(Exception failure){throw new AssertionError("Nested original project entry failed",failure);}
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&nestedDuty[0]&&f.project.cursor()==f.prefix+1&&f.project.repairIndex()==-1
                    &&f.project.escrow()==f.escrow-1&&f.cargo()==0&&f.state.totalGold()==money
                    &&f.providerValue()==provider+1&&!f.guarded()
                    &&f.step.cells().stream().allMatch(c->DevelopmentBlueprint.matches(f.level.getBlockState(c.position()),c.state())),
                    "Nested advance, duty and physical callbacks cannot redirect an in-flight funded placement into a different replacement receipt");
            CityDevelopment.advance(f.level,f.state,CityLifeService.cycle(f.level.getServer()));
            f.record("same-project",Map.of("callback",fired[0],"nested_duty",nestedDuty[0]));
            h.assertTrue(f.project.cursor()==f.prefix+1&&f.project.repairIndex()==0&&f.project.escrow()==f.escrow-1
                    &&f.cargo()==0&&f.state.totalGold()==money&&f.providerValue()==provider+1
                    &&CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development().repairIndex()==0,
                    "The next ordinary call observes genuine paid-prefix damage under the original receipt without another fee or input");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void developmentCallbackCannotSpendRepairsFinalTreasuryGold(GameTestHelper h)throws Exception{
        sharedLastGold(h,false);h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void repairCallbackCannotSpendDevelopmentsFinalTreasuryGold(GameTestHelper h)throws Exception{
        sharedLastGold(h,true);h.succeed();
    }

    private static void sharedLastGold(GameTestHelper h,boolean repairFirst)throws Exception{
        try(var f=new Fixture(h)){
            var replacement=f.prepareReplacement();var repair=f.repair(false);
            f.moveTreasury(1);long money=f.state.totalGold(),provider=f.providerValue(),escrow=f.project.escrow();
            int[] nested={-1};boolean[] fired={false};var trigger=repairFirst?repair.point:replacement.position();
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(trigger)&&!f.level.getBlockState(trigger).isAir()){
                    fired[0]=true;
                    try{
                        if(repairFirst){f.work();nested[0]=f.project.repairIndex()==0?0:1;}
                        else nested[0]=CityReconstruction.advance(f.level,f.state,repair.cycle,1);
                    }catch(Exception failure){throw new AssertionError("Nested original shared-ledger work failed",failure);}
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{
                if(repairFirst)h.assertTrue(CityReconstruction.advance(f.level,f.state,repair.cycle,1)==1,"The original repair owns the outer one-item pass");
                else f.work();
            }finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&nested[0]==0&&f.state.publicBalance(0)==0&&f.state.totalGold()==money
                    &&f.providerValue()==provider+1&&f.project.cursor()==f.prefix&&f.project.escrow()==escrow&&!f.guarded(),
                    "Both directions share the same finite final gold without a nested debit, extra fee or retained guard");
            if(repairFirst){
                h.assertTrue(repair.job.complete()&&repair.job.restored()==1&&count(repair.stock,repair.item)==0
                        &&f.project.repairIndex()==0&&f.cargo()==1&&f.level.getBlockState(replacement.position()).isAir(),
                        "Outer repair completion preserves the exact unpaid development replacement input and receipt");
            }else{
                h.assertTrue(repair.job.cursor()==0&&repair.job.restored()==0&&count(repair.stock,repair.item)==1
                        &&f.level.getBlockState(repair.point).isAir()&&f.project.repairIndex()==-1&&f.cargo()==0,
                        "Outer development completion preserves the other repair's actual stock and original cursor");
            }
            // Move one already-existing provider gold back; do not create a
            // test grant or change the native clock for the positive control.
            f.moveTreasury(1);
            long beforeSecond=f.providerValue();
            if(repairFirst)f.work();else h.assertTrue(CityReconstruction.advance(f.level,f.state,repair.cycle,1)==1,"The released ordinary repair pass remains eligible");
            f.record(repairFirst?"repair-then-development":"development-then-repair",Map.of("callback",fired[0],"nested",nested[0]));
            h.assertTrue(repair.job.complete()&&repair.job.restored()==1&&count(repair.stock,repair.item)==0
                    &&f.project.repairIndex()==-1&&f.cargo()==0&&f.project.cursor()==f.prefix&&f.project.escrow()==escrow
                    &&DevelopmentBlueprint.matches(f.level.getBlockState(replacement.position()),replacement.cells().getFirst().state())
                    &&f.state.publicBalance(0)==0&&f.state.totalGold()==money&&f.providerValue()==beforeSecond+1&&!f.guarded(),
                    "After the outer call returns, the same native inputs complete sequentially for one original fee each with no starvation or replay");
        }
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void courierCallbackCannotFillTheProvidersLastCashCapacity(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            var repair=f.repair(true);
            h.assertTrue(f.state.payWork(f.worker.id(),CityLifeService.cycle(f.level.getServer())),
                    "An actual original work payment settles this cycle before the explicit cash-cap boundary");
            f.declaredProviderCapital(CityLifeState.MAX_MONEY-repair.price);
            long money=f.state.totalGold(),treasury=f.state.publicBalance(0),sales=f.company.totalSales(),wages=f.company.totalWages();
            boolean[] fired={false},nested={false};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.step.position())
                        &&f.level.getBlockState(f.step.position()).is(Blocks.IRON_DOOR)){
                    fired[0]=true;
                    try{nested[0]=f.crewDuty(repair.worker);}catch(Exception failure){throw new AssertionError("Original courier callback failed",failure);}
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&nested[0]&&f.company.cash()==CityLifeState.MAX_MONEY-repair.price+1
                    &&f.company.totalSales()==sales&&f.company.totalWages()==wages&&f.state.publicBalance(0)==treasury
                    &&f.state.totalGold()==money&&repair.job.repairCargo()!=null&&repair.job.repairCargo().carrier().equals(repair.worker.id())
                    &&count(repair.stock,repair.item)==0&&count(f.stock,repair.item)==0
                    &&f.project.cursor()==f.prefix+1&&f.project.escrow()==f.escrow-1&&f.cargo()==0&&!f.guarded(),
                    "A real already-carried delivery cannot fill the supplier's last cash capacity inside the pending construction payment");
            f.moveTreasury(treasury+1); // Transfer the outer fee back, restoring exactly one cash slot.
            h.assertTrue(f.crewDuty(repair.worker),"The ordinary original courier remains assigned after the commit returns");
            f.crewDuty(repair.worker);
            f.record("courier-capacity",Map.of("callback",fired[0],"nested_duty",nested[0],"delivery_price",repair.price));
            h.assertTrue(repair.job.repairCargo()==null&&count(repair.stock,repair.item)==1&&count(f.stock,repair.item)==0
                    &&repair.job.cursor()==0&&repair.job.restored()==0&&f.level.getBlockState(repair.point).isAir()
                    &&f.company.cash()==CityLifeState.MAX_MONEY&&f.company.totalSales()==sales+repair.price
                    &&f.company.totalWages()==wages&&f.state.publicBalance(0)==treasury+1-repair.price
                    &&f.state.totalGold()==money&&f.project.cursor()==f.prefix+1&&f.project.escrow()==f.escrow-1&&!f.guarded(),
                    "The next funded native delivery settles once within the original cap, without replaying pickup, construction, wages or payment");
        }h.succeed();
    }

    /** Reflectively reuse the unchanged original probe fixture rather than
     * weaken its assertions, clock allowance or declared paid prefix. */
    private static final class Fixture implements AutoCloseable{
        final AutoCloseable owner;final NativeSocietyCityLifeGameTests.Fixture original;final GameTestHelper helper;
        final ServerLevel level;final CityLifeState state;final InfrastructurePlan.Facility target,source;
        final CityLifeState.DevelopmentProject project;final CityLifeState.Civilian worker;final CityLifeState.Business company;
        final DevelopmentBlueprint.Step step;final BarrelBlockEntity stock;final Villager body;final Method physical;
        final int prefix;final long escrow;
        Fixture(GameTestHelper h)throws Exception{
            helper=h;var type=Class.forName(NativeSocietyDevelopmentWriteGameTests.class.getName()+"$Fixture");
            var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);var fixture=constructor.newInstance(h);
            owner=(AutoCloseable)fixture;original=(NativeSocietyCityLifeGameTests.Fixture)read(fixture,"original");
            level=(ServerLevel)read(fixture,"level");state=(CityLifeState)read(fixture,"state");
            target=(InfrastructurePlan.Facility)read(fixture,"target");source=(InfrastructurePlan.Facility)read(fixture,"source");
            project=(CityLifeState.DevelopmentProject)read(fixture,"project");worker=(CityLifeState.Civilian)read(fixture,"worker");
            company=(CityLifeState.Business)read(fixture,"company");step=(DevelopmentBlueprint.Step)read(fixture,"step");
            stock=(BarrelBlockEntity)read(fixture,"stock");body=(Villager)read(fixture,"body");physical=(Method)read(fixture,"physical");
            prefix=((Number)read(fixture,"prefix")).intValue();escrow=project.escrow();
        }
        void work()throws Exception{physical.invoke(null,level,state,worker,body);}
        int cargo()throws Exception{return number(project,"cargoCount");}
        long providerValue(){return company.cash()+company.totalWages();}
        boolean guarded()throws Exception{return (boolean)read(state,"reconstructionCommit");}
        boolean crewDuty(CityLifeState.Civilian person)throws Exception{
            return (boolean)invoke(Class.forName("com.huntersandgates.citylife.CityRepairCrew"),"duty",
                    new Class<?>[]{ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class},level,state,person);
        }
        void atSource()throws Exception{attend(worker,body,source,MunicipalRepairSupply.locker(source),false);}
        void attend(CityLifeState.Civilian person,Villager view,InfrastructurePlan.Facility facility,BlockPos point,boolean development)throws Exception{
            helper.assertTrue(person.trip()==null,"A declared endpoint cannot erase an original active trip");
            field(person,"location",development?project.anchor():facility.id());field(person,"destination","");field(person,"routine",CityLifeState.Routine.WORKING);
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
            var present=development?CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class)
                    :Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);
            present.setAccessible(true);boolean found=false;var box=facility.footprint();
            for(int z=box.minZ();z<=box.maxZ()&&!found;z++)for(int x=box.minX();x<=box.maxX()&&!found;x++){
                var feet=new BlockPos(x,facility.groundY()+1,z);if(!(boolean)safe.invoke(null,level,feet,view))continue;
                view.setPos(Vec3.atBottomCenterOf(feet));view.setDeltaMovement(Vec3.ZERO);
                if(new AABB(point).intersects(view.getBoundingBox()))continue;
                found=(boolean)(development?present.invoke(null,level,view,point):present.invoke(null,level,view,facility,point));
            }
            helper.assertTrue(found,"The declared endpoint uses actual original supported native attendance without adding terrain");
        }
        DevelopmentBlueprint.Step prepareReplacement()throws Exception{
            var first=DevelopmentBlueprint.steps(target).getFirst();
            helper.assertTrue(first.item()!=Items.IRON_DOOR&&first.cells().size()==1&&!first.cells().getFirst().state().hasBlockEntity(),
                    "A distinct original paid block can exercise replacement funding");
            for(var cell:first.cells())level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),18);
            stock.setItem(0,new ItemStack(first.item()));
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));
            helper.assertTrue(project.repairIndex()==0&&(boolean)read(project,"cargoReturn")&&cargo()==1,
                    "Original paid-prefix recovery retains the already-carried door until physical source return");
            atSource();work();
            helper.assertTrue(cargo()==0&&count(stock,Items.IRON_DOOR)==1&&count(stock,first.item())==1,
                    "Both declared actual inputs remain conserved across the real native return");
            CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));work();
            helper.assertTrue(project.repairIndex()==0&&cargo()==1&&count(stock,first.item())==0&&count(stock,Items.IRON_DOOR)==1,
                    "The exact finite replacement is collected through original source attendance");
            attend(worker,body,target,first.position(),true);return first;
        }
        Repair repair(boolean courier)throws Exception{
            var site=InfrastructureServer.planFor(level).orElseThrow().facility("f/0/0/government/0").orElseThrow();
            var point=new BlockPos(site.footprint().minX()+8,site.groundY(),site.footprint().minZ()+8);
            var block=level.getBlockState(point);var item=block.getBlock().asItem();
            helper.assertTrue(!block.isAir()&&!block.hasBlockEntity()&&block.equals(ModernFacilityTemplates.block(site,point.getX(),point.getY(),point.getZ())),
                    "The other job records one actual original non-inventory floor");
            var before=state.repairs().stream().map(CityLifeState.RepairJob::id).collect(Collectors.toSet());
            CityReconstruction.observe(level,List.of(point));
            var job=state.repairs().stream().filter(j->!before.contains(j.id())).findFirst().orElseThrow();
            level.setBlock(point,Blocks.AIR.defaultBlockState(),18);
            var destination=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(site));
            helper.assertTrue(destination!=null&&destination.isEmpty(),"The second job has an actual empty original worksite barrel");
            var person=state.civilians().stream().filter(c->!c.id().equals(worker.id())&&c.workplace().isEmpty()
                    &&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            helper.assertTrue(state.employ(person.id(),source.id()),"The second duty uses a distinct existing engineer of the same provider");
            var view=EntityType.VILLAGER.create(level);helper.assertTrue(view!=null,"A distinct native courier body exists");
            view.setUUID(person.id());view.setNoAi(true);view.setNoGravity(true);view.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            attend(person,view,source,MunicipalRepairSupply.locker(source),false);
            helper.assertTrue(level.addFreshEntity(view),"The second duty preserves its original civilian identity");
            (courier?stock:destination).setItem(courier?5:0,new ItemStack(item));
            long cycle=job.observedCycle()+1;
            helper.assertTrue(CityReconstruction.advance(level,state,cycle,1)==0&&person.id().equals(job.repairWorker()),
                    "Ordinary repair admission reserves that real engineer without remote completion");
            long price=(long)invoke(Class.forName("com.huntersandgates.citylife.RepairMaterialPolicy"),"price",new Class<?>[]{String.class},BuiltInRegistries.ITEM.getKey(item).toString());
            if(courier){
                helper.assertTrue(crewDuty(person)&&job.repairCargo()!=null&&job.repairCargo().carrier().equals(person.id())
                        &&job.repairCargo().item().equals(BuiltInRegistries.ITEM.getKey(item).toString())&&count(stock,item)==0,
                        "The original courier really collects the declared single item from native stock before reentry");
                attend(person,view,site,MunicipalRepairSupply.locker(site),false);
            }else attend(person,view,site,point,false);
            return new Repair(job,person,point,block,item,destination,cycle,price);
        }
        @SuppressWarnings("unchecked") void moveTreasury(long amount)throws Exception{
            long money=state.totalGold(),cash=company.cash()+state.publicBalance(0)-amount;
            helper.assertTrue(amount>=0&&amount<=CityLifeState.MAX_MONEY&&cash>=0&&cash<=CityLifeState.MAX_MONEY,
                    "Fixture treasury/provider transfer remains finite and within both original account bounds");
            field(company,"cash",cash);((Map<Integer,Long>)read(state,"publicFunds")).put(0,amount);
            helper.assertTrue(state.totalGold()==money,"The boundary transfer moves existing money without creating any");
        }
        void declaredProviderCapital(long target)throws Exception{
            moveTreasury(1_000);
            long amount=target-company.cash(),money=state.totalGold(),inflow=state.externalInflow();
            helper.assertTrue(amount>0&&state.creditPublic(0,amount),
                    "This explicit high-cash component records its finite external capital through the existing fixture ledger");
            moveTreasury(1_000);
            helper.assertTrue(company.cash()==target&&state.totalGold()==money+amount&&state.externalInflow()==inflow+amount,
                    "The declared cap fixture is reconciled before the measured callback and cannot hide later overpayment");
        }
        void record(String label,Map<String,?> details)throws Exception{
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","Finite endpoint custody component; no ordinary journey or process restart claim");
            row.put("case",label);row.put("details",details);row.put("tick",level.getGameTime());row.put("cursor",project.cursor());
            row.put("repair_index",project.repairIndex());row.put("cargo_count",cargo());row.put("escrow",project.escrow());
            row.put("provider_cash",company.cash());row.put("provider_sales",company.totalSales());row.put("provider_wages",company.totalWages());
            row.put("treasury",state.publicBalance(0));row.put("total_gold",state.totalGold());row.put("external_inflow",state.externalInflow());
            row.put("commit_guard",guarded());row.put("worker",worker.id());row.put("native_dirty",original.data.isDirty());
            var path=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-custody-evidence").resolve(label+".json");
            Files.createDirectories(path.getParent());if(Files.exists(path))throw new IllegalStateException("A native custody receipt cannot overwrite previous evidence");
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
        }
        @Override public void close()throws Exception{owner.close();}
    }
    private record Repair(CityLifeState.RepairJob job,CityLifeState.Civilian worker,BlockPos point,BlockState block,
                          Item item,BarrelBlockEntity stock,long cycle,long price){}
    private static int count(BarrelBlockEntity barrel,Item item){int count=0;for(int i=0;i<barrel.getContainerSize();i++)if(barrel.getItem(i).is(item))count+=barrel.getItem(i).getCount();return count;}
    private static int number(Object object,String name)throws Exception{return ((Number)read(object,name)).intValue();}
    private static Object read(Object object,String name)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(object);}
    private static void field(Object object,String name,Object value)throws Exception{var field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);}
    private static Object invoke(Class<?> owner,String name,Class<?>[] parameters,Object...arguments)throws Exception{
        var method=owner.getDeclaredMethod(name,parameters);method.setAccessible(true);return method.invoke(null,arguments);
    }
}
