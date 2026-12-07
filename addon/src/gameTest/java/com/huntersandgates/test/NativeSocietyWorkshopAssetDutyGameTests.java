package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.TransportState;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native duty and custody components. Original template geometry, finite
 * stock, sixteen real purchases and positioned NoAI endpoints are declared
 * inputs. These cases prove no walking, elapsed cooking, full building or
 * process restart. The production owners admit the project, transfer duty,
 * write the missing asset, pay, reacquire work and process native stock. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkshopAssetDutyGameTests {
    private static final String BATCH="huntersgates_workshop_asset_duty";
    private NativeSocietyWorkshopAssetDutyGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void soleEngineerYieldsEmptyDevelopmentDutyAndResumesItsOriginalRecipe(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            f.at(f.bench);var stalled=f.accounts();f.work();
            h.assertTrue(f.count(Items.IRON_INGOT)==6&&f.count(Items.IRON_BARS)==0&&f.cargo()==0
                    &&f.worker.id().equals(f.project.worker())&&f.project.escrow()==f.escrow&&f.accounts().equals(stalled),
                    "The original assigned engineer cannot process its six real ingots while the canonical bench is missing");
            f.at(MunicipalRepairSupply.locker(f.source));
            h.assertTrue(!f.present(f.bench),"The declared original locker endpoint cannot remotely attend the missing bench");
            var before=f.accounts();var position=f.body.position();
            h.assertTrue(f.repair()==0&&f.project.worker()==null&&f.worker.id().equals(f.job.repairWorker())
                    &&f.job.cursor()==0&&f.job.restored()==0&&f.job.repairCargo()==null
                    &&f.body.position().equals(position)&&f.count(Items.CRAFTING_TABLE)==1
                    &&f.cargo()==0&&f.project.escrow()==f.escrow&&f.accounts().equals(before),
                    "The real reconstruction entry transfers only the original empty-handed duty; remote attendance earns no write, item movement, fee or wage");
            CityDevelopment.advance(f.level,f.state,f.cycle+1);
            h.assertTrue(f.project.worker()==null&&f.worker.id().equals(f.job.repairWorker()),
                    "Ordinary development cannot reacquire its engineer while the original repair owns that duty");
            var decoded=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(decoded.development().worker()==null&&decoded.repairs().stream().anyMatch(j->j.id().equals(f.job.id())
                    &&f.worker.id().equals(j.repairWorker())&&j.cursor()==0&&j.repairCargo()==null),
                    "The existing Society codec preserves one repair owner and the waiting original project");

            f.at(f.bench);boolean[] observed={false};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(observed[0]||event.getLevel()!=f.level||!event.getPos().equals(f.bench)
                        ||!f.level.getBlockState(f.bench).is(Blocks.CRAFTING_TABLE))return;
                observed[0]=true;CityDevelopment.advance(f.level,f.state,f.cycle+1);
                h.assertTrue(f.project.worker()==null&&f.worker.id().equals(f.job.repairWorker())
                        &&f.project.escrow()==f.escrow&&f.accounts().equals(before),
                        "The actual native block callback sees only repair duty and cannot reacquire development or prepay work");
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{h.assertTrue(f.repair()==1,"The actually attended original repair writes its one supplied asset");}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            var paid=f.accounts();
            h.assertTrue(observed[0]&&f.job.complete()&&f.job.restored()==1&&f.job.repairWorker()==null
                    &&f.project.worker()==null&&f.job.repairCargo()==null&&f.count(Items.CRAFTING_TABLE)==0
                    &&paid.treasury()==before.treasury()-1&&paid.cash()+paid.wages()==before.cash()+before.wages()+1
                    &&paid.wages()==before.wages()+45&&paid.workerGold()==before.workerGold()+45
                    &&paid.sales()==before.sales()&&paid.total()==before.total()
                    &&paid.inflow()==before.inflow()&&paid.outflow()==before.outflow(),
                    "One finished native bench settles one original repair fee and one wage, then releases the engineer without a self-sale or duplicate custody");
            CityDevelopment.advance(f.level,f.state,f.cycle+1);f.work();
            h.assertTrue(f.state.development()==f.project&&f.worker.id().equals(f.project.worker())
                    &&f.job.repairWorker()==null&&f.count(Items.IRON_INGOT)==0&&f.count(Items.IRON_BARS)==16
                    &&f.cargo()==0&&f.project.cursor()==0&&f.project.escrow()==f.escrow&&f.accounts().equals(paid),
                    "Ordinary development reacquires the same worker and its real native bench recipe turns six original ingots into sixteen bars without another payment");
            f.at(MunicipalRepairSupply.locker(f.source));f.work();
            h.assertTrue(f.cargo()==2&&"minecraft:iron_bars".equals(read(f.project,"cargoItem"))
                    &&f.count(Items.IRON_BARS)==14&&f.project.cursor()==0&&f.project.escrow()==f.escrow
                    &&f.accounts().equals(paid)&&f.level.getEntity(f.worker.id())==f.body,
                    "The original unpaid development pickup owns two actual bars and leaves fourteen in native stock, with the same body and unchanged labor escrow");
            f.repair();CityDevelopment.advance(f.level,f.state,f.cycle+1);
            h.assertTrue(f.worker.id().equals(f.project.worker())&&f.job.repairWorker()==null&&f.cargo()==2
                    &&f.count(Items.IRON_BARS)==14&&f.accounts().equals(paid),
                    "Repeated ordinary passes cannot replay hardware, wages or duty ownership");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void carriedReturningTravellingPassengerAndIncidentDutyCannotBeTaken(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            f.at(f.bench);
            f.stock.setItem(2,new ItemStack(Items.IRON_BARS));var carried=f.stock.removeItem(2,1);
            field(f.project,"cargoItem","minecraft:iron_bars");field(f.project,"cargoCount",carried.getCount());
            f.assertHeld("Actual existing development cargo cannot be transferred to repair duty");
            field(f.project,"cargoReturn",true);f.assertHeld("Returning original cargo keeps its original duty and custody");
            f.stock.setItem(2,carried);field(f.project,"cargoCount",0);field(f.project,"cargoItem","");
            f.assertHeld("Even an empty pending return flag cannot be silently retired by hardware repair");
            field(f.project,"cargoReturn",false);

            var transport=SocietyServices.state(f.level.getServer()).transport();
            var route=new TransportState.Route("fixture/workshop_duty/"+UUID.randomUUID(),f.source.id(),"f/0/0/supermarket/0",
                    TransportState.Mode.WALK,0,112,0,1,1,TransportState.ServiceStatus.READY,"declared_native_duty_control",List.of());
            transport.register(route);var actor=new TransportState.Actor(TransportState.ActorKind.CIVILIAN,f.worker.id());
            var ticket=transport.book(UUID.randomUUID(),actor,TransportState.Purpose.COMMUTE,List.of(route),f.cycle,"");
            field(f.worker,"trip",ticket.id());f.assertHeld("An original actually booked trip cannot be cancelled or stolen by duty transfer");
            h.assertTrue(ticket.equals(transport.trip(ticket.id())),"Denied transfer leaves the original booked transport owner intact");
            h.assertTrue(transport.cancel(actor,ticket.id(),f.cycle),"Only explicit control cleanup cancels its declared zero-fare ticket");
            field(f.worker,"trip",null);field(f.worker,"destination","f/0/0/supermarket/0");
            f.assertHeld("An existing destination without a settled trip also retains development duty");field(f.worker,"destination","");

            var vehicle=EntityType.BOAT.create(f.level);h.assertTrue(vehicle!=null,"A real native passenger control exists");
            try{
                vehicle.setPos(f.body.position());h.assertTrue(f.level.addFreshEntity(vehicle)&&f.body.startRiding(vehicle,true),
                        "The original engineer actually becomes a native passenger for this denial control");
                f.assertHeld("A live native passenger cannot be reassigned through a saved workplace address");
                h.assertTrue(f.body.getVehicle()==vehicle,"Denied transfer preserves the actual native mount");
            }finally{f.body.stopRiding();vehicle.discard();}
            f.at(f.bench);
            var incident=f.state.reportIncident(UUID.randomUUID(),CityLifeState.IncidentKind.FIRE,0,0,"declared_duty_control",
                    new CityLifeState.Position(f.bench.getX(),f.bench.getY(),f.bench.getZ()),f.cycle);
            @SuppressWarnings("unchecked") var affected=(Set<UUID>)read(incident,"affected");affected.add(f.worker.id());
            f.assertHeld("An actual open incident affecting the original engineer retains its existing priority");
            h.assertTrue(incident.affected().contains(f.worker.id())&&incident.status()!=CityLifeState.IncidentStatus.CLOSED,
                    "Denied transfer cannot resolve or erase the original incident");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void unreadyHardwareCannotDisplaceDevelopmentAndFreeCrewKeepsPriority(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY)){
            f.at(f.bench);var hardware=f.stock.removeItem(0,1);
            f.assertHeld("Without the actual finished hardware, repair cannot take an assigned development engineer");
            f.stock.setItem(0,hardware);
            @SuppressWarnings("unchecked") var treasury=(Map<Integer,Long>)read(f.state,"publicFunds");
            long funds=f.state.publicBalance(0),cash=f.company.cash(),total=f.state.totalGold();
            treasury.put(0,0L);field(f.company,"cash",cash+funds);
            f.assertHeld("Conserved but unavailable public labor funding cannot trigger the duty handover");
            h.assertTrue(f.state.totalGold()==total,"The funding control moves existing gold instead of deleting it");
            treasury.put(0,funds);field(f.company,"cash",cash);
            var spare=f.state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED
                    &&c.workplace().isEmpty()).findFirst().orElseThrow();
            h.assertTrue(f.state.employ(spare.id(),f.source.id()),"The separate priority control declares one existing free engineer");
            field(spare,"location",f.source.id());field(spare,"routine",CityLifeState.Routine.WORKING);
            var before=f.accounts();
            h.assertTrue(f.repair()==0&&spare.id().equals(f.job.repairWorker())&&f.worker.id().equals(f.project.worker())
                    &&f.level.getEntity(spare.id())==null&&f.count(Items.CRAFTING_TABLE)==1&&f.accounts().equals(before),
                    "Ordinary free-crew reservation wins first; its absent native body earns no work and never displaces the development engineer");
            CityDevelopment.advance(f.level,f.state,f.cycle+1);
            h.assertTrue(f.worker.id().equals(f.project.worker())&&spare.id().equals(f.job.repairWorker()),
                    "The two distinct original engineers keep separate existing duties");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void soleEngineerYieldsOnlyForCompleteFiniteFurnaceProduction(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.WORKSHOP_ASSET_TEMPLATE_POLICY,true)){
            var furnace=MunicipalOreYard.furnace(f.source);
            var before=f.accounts();var bodyPosition=f.body.position();
            f.stock.setItem(0,new ItemStack(Items.COBBLESTONE,7));
            h.assertTrue(f.repair()==0&&f.worker.id().equals(f.project.worker())&&f.job.repairWorker()==null
                    &&f.count(Items.COBBLESTONE)==7&&f.count(Items.FURNACE)==0
                    &&f.body.position().equals(bodyPosition)&&f.accounts().equals(before),
                    "An incomplete finite recipe cannot displace the original development assignment");
            f.stock.setItem(0,new ItemStack(Items.COBBLESTONE,8));
            field(f.project,"cargoReturn",true);
            h.assertTrue(f.repair()==0&&f.worker.id().equals(f.project.worker())&&f.job.repairWorker()==null
                    &&f.count(Items.COBBLESTONE)==8&&f.count(Items.FURNACE)==0&&f.accounts().equals(before),
                    "Even a complete production path cannot take an engineer with an existing return obligation");
            field(f.project,"cargoReturn",false);
            h.assertTrue(f.repair()==0&&f.project.worker()==null&&f.worker.id().equals(f.job.repairWorker())
                    &&f.body.position().equals(bodyPosition)&&f.job.cursor()==0&&f.job.repairCargo()==null
                    &&f.cargo()==0&&f.project.escrow()==f.escrow&&f.count(Items.COBBLESTONE)==8
                    &&f.count(Items.FURNACE)==0&&f.accounts().equals(before),
                    "The original guarded repair pass yields the settled idle-handed engineer without advancing work, consuming stock or paying");
            CityDevelopment.advance(f.level,f.state,f.cycle+1);
            h.assertTrue(f.project.worker()==null&&f.worker.id().equals(f.job.repairWorker()),
                    "The original development owner cannot reacquire its reserved engineer");
            var decoded=CityLifeCodec.decode(CityLifeCodec.encode(f.state));
            h.assertTrue(decoded.development().worker()==null&&decoded.repairs().stream().anyMatch(j->j.id().equals(f.job.id())
                    &&f.worker.id().equals(j.repairWorker())&&j.cursor()==0&&j.repairCargo()==null),
                    "Original save decoding retains the exclusive production duty");
            f.at(f.bench);f.repairDuty();
            h.assertTrue(f.project.worker()==null&&f.worker.id().equals(f.job.repairWorker())
                    &&f.job.cursor()==0&&f.job.restored()==0&&f.count(Items.COBBLESTONE)==0&&f.count(Items.FURNACE)==1
                    &&f.level.getBlockState(furnace).isAir()&&f.accounts().equals(before),
                    "The yielded engineer makes the actual furnace at the surviving original bench; no fee, sale or repair credit");
            f.at(furnace);
            h.assertTrue(f.repair()==1&&f.job.complete()&&f.job.restored()==1&&f.job.repairWorker()==null
                    &&f.project.worker()==null&&f.count(Items.FURNACE)==0
                    &&f.level.getBlockEntity(furnace) instanceof net.minecraft.world.level.block.entity.FurnaceBlockEntity restored&&restored.isEmpty(),
                    "The subsequent original attended repair installs the one produced pristine native furnace");
            var paid=f.accounts();
            h.assertTrue(paid.treasury()==before.treasury()-1&&paid.cash()+paid.wages()==before.cash()+before.wages()+1
                    &&paid.wages()==before.wages()+45&&paid.workerGold()==before.workerGold()+45
                    &&paid.sales()==before.sales()&&paid.total()==before.total()
                    &&paid.inflow()==before.inflow()&&paid.outflow()==before.outflow(),
                    "The existing repair fee and wage are paid once, without a self-sale");
            CityDevelopment.advance(f.level,f.state,f.cycle+1);f.at(f.bench);f.work();
            h.assertTrue(f.worker.id().equals(f.project.worker())&&f.state.development()==f.project
                    &&f.project.cursor()==0&&f.project.escrow()==f.escrow&&f.cargo()==0
                    &&f.count(Items.IRON_INGOT)==0&&f.count(Items.IRON_BARS)==16
                    &&f.level.getEntity(f.worker.id())==f.body&&f.accounts().equals(paid),
                    "The same original engineer resumes the unchanged funded development recipe after repair");
            f.repair();CityDevelopment.advance(f.level,f.state,f.cycle+1);
            h.assertTrue(f.job.repairWorker()==null&&f.worker.id().equals(f.project.worker())&&f.accounts().equals(paid),
                    "Repeated passes cannot reclaim completed production or duplicate settlement");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void savedEarlierSupplierRepairDoesNotTakeItsDevelopmentEngineer(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,InfrastructurePlan.RAIN_WATER_SUPPLIER_TEMPLATE_POLICY)){
            var before=f.accounts();var position=f.body.position();
            h.assertTrue(f.repair()==1&&f.job.complete()&&f.job.restored()==1&&f.job.repairWorker()==null
                    &&f.worker.id().equals(f.project.worker())&&f.project.cursor()==0&&f.project.escrow()==f.escrow
                    &&f.cargo()==0&&f.count(Items.CRAFTING_TABLE)==1&&f.body.position().equals(position),
                    "The earlier saved supplier keeps its original noncontainer repair contract and never yields the development assignment");
            var after=f.accounts();
            h.assertTrue(after.treasury()==before.treasury()-1&&after.cash()==before.cash()+1
                    &&after.wages()==before.wages()&&after.workerGold()==before.workerGold()
                    &&after.sales()==before.sales()&&after.total()==before.total(),
                    "The old repair contract charges only its original work fee, without new hardware, crew wages or sales");
        }h.succeed();
    }

    private record Accounts(long treasury,long total,long cash,long sales,long wages,long workerGold,long inflow,long outflow){}
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;final NativeSocietyCityLifeGameTests.Fixture original;final ServerLevel level;final CityLifeState state;
        final InfrastructurePlan.Facility source;final CityLifeState.DevelopmentProject project;final CityLifeState.Civilian worker;
        final CityLifeState.Business company;final CityLifeState.RepairJob job;final BarrelBlockEntity stock;final BlockPos bench;
        final Method physical,present,safe;final long cycle,escrow;Villager body;
        Fixture(GameTestHelper h,String supplierPolicy)throws Exception{
            this(h,supplierPolicy,false);
        }
        Fixture(GameTestHelper h,String supplierPolicy,boolean furnaceDamage)throws Exception{
            this.h=h;original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            try{
                state.density(0);int x=1_600_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_600_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var facilities=List.of(facility(FacilityKind.GOVERNMENT,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY),
                        facility(FacilityKind.WORKSHOP,x+48,z,supplierPolicy),facility(FacilityKind.SHOP,x+88,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY),
                        facility(FacilityKind.SUPERMARKET,x+160,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY),
                        facility(FacilityKind.RESTAURANT,x+208,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY),
                        facility(FacilityKind.APARTMENT,x+256,z,InfrastructurePlan.TEMPLATE_POLICY));
                var make=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);make.setAccessible(true);
                var plan=(InfrastructurePlan)make.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
                var saved=InfrastructureSavedData.create(plan);original.active.put(level,saved);state.bind(plan.fingerprint());source=plan.repairSupplier().orElseThrow();
                for(var f:facilities){
                    var b=f.footprint();for(int cx=Math.floorDiv(b.minX(),16);cx<=Math.floorDiv(b.maxX(),16);cx++)for(int cz=Math.floorDiv(b.minZ(),16);cz<=Math.floorDiv(b.maxZ(),16);cz++){
                        level.getChunk(cx,cz);saved.markComplete(cx,cz);
                    }
                    for(int px=b.minX();px<=b.maxX();px++)for(int pz=b.minZ();pz<=b.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                    if(!f.municipalDevelopmentLot())h.assertTrue(state.registerFacility(f.id(),f.kind().name(),0,0,f.address()),"Original finite fixture facilities register once");
                }
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int purchases=0;for(var person:state.civilians())if(purchases<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))purchases++;
                h.assertTrue(purchases==16,"Sixteen actual finite resident purchases supply the original funded development demand");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                h.assertTrue(state.employ(worker.id(),source.id()),"The original supplier employs one existing engineer");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                cycle=CityLifeService.cycle(level.getServer());CityDevelopment.advance(level,state,cycle);project=state.development();company=state.business(source.id());
                h.assertTrue(project!=null&&worker.id().equals(project.worker())&&source.id().equals(project.anchor())
                        &&project.cursor()==0&&project.escrow()==5393&&company.employees().equals(Set.of(worker.id())),
                        "Actual original utility, land, demand and treasury admission assigns the sole supplier engineer to the funded project");
                escrow=project.escrow();bench=new BlockPos(source.footprint().minX()+9,source.groundY()+1,source.footprint().maxZ()-4);
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));h.assertTrue(stock!=null&&stock.isEmpty(),"Original native stock starts empty");
                stock.setItem(0,new ItemStack(Items.CRAFTING_TABLE));stock.setItem(1,new ItemStack(Items.IRON_INGOT,6));
                physical=method(CityDevelopment.class,"physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);
                present=method(Class.forName("com.huntersandgates.citylife.CityRepairCrew"),"present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);
                safe=method(CityLifeService.class,"safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);
                body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"The original engineer has one declared native endpoint body");
                body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                at(MunicipalRepairSupply.locker(source));h.assertTrue(level.addFreshEntity(body),"The actual body publishes under its original civilian identity");
                var damaged=furnaceDamage?MunicipalOreYard.furnace(source):bench;
                h.assertTrue(level.getBlockState(damaged).is(furnaceDamage?Blocks.FURNACE:Blocks.CRAFTING_TABLE),
                        "Only the declared authored original canonical hardware is threatened");
                CityReconstruction.observe(level,List.of(damaged));level.setBlock(damaged,Blocks.AIR.defaultBlockState(),18);
                job=state.repairs().stream().filter(j->j.facility().equals(source.id())&&!j.complete()).findFirst().orElseThrow();
            }catch(Exception|Error failure){close();throw failure;}
        }
        int repair(){return CityReconstruction.advance(level,state,cycle+1,8);}
        void work()throws Exception{h.assertTrue((Boolean)physical.invoke(null,level,state,worker,body),"The original development owner handles its assigned native body");}
        void repairDuty()throws Exception{
            var duty=method(Class.forName("com.huntersandgates.citylife.CityRepairCrew"),"duty",
                    ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
            h.assertTrue((Boolean)duty.invoke(null,level,state,worker),"The existing repair owner handles the assigned engineer");
        }
        boolean present(BlockPos point)throws Exception{return (Boolean)present.invoke(null,level,body,source,point);}
        void at(BlockPos point)throws Exception{
            h.assertTrue(worker.trip()==null&&!body.isPassenger(),"Declared endpoint setup never interrupts an existing trip or passenger");
            var candidates=new ArrayList<BlockPos>();var b=source.footprint();
            for(int z=b.minZ();z<=b.maxZ();z++)for(int x=b.minX();x<=b.maxX();x++)candidates.add(new BlockPos(x,source.groundY()+1,z));
            candidates.sort(Comparator.comparingDouble(point::distSqr));
            for(var feet:candidates){
                if(!(Boolean)safe.invoke(null,level,feet,body))continue;
                body.setPos(Vec3.atBottomCenterOf(feet));
                if(!body.getBoundingBox().intersects(new AABB(point))&&present(point))return;
            }
            throw new IllegalStateException("No original supported native endpoint at "+point);
        }
        Accounts accounts(){return new Accounts(state.publicBalance(0),state.totalGold(),company.cash(),company.totalSales(),company.totalWages(),worker.gold(),state.externalInflow(),state.externalOutflow());}
        int cargo()throws Exception{return ((Number)read(project,"cargoCount")).intValue();}
        int count(Item item){int n=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(item))n+=stock.getItem(i).getCount();return n;}
        void assertHeld(String reason)throws Exception{
            var money=accounts();var items=stock.saveWithoutMetadata(level.registryAccess());var position=body.position();var vehicle=body.getVehicle();
            int cargo=cargo();var item=read(project,"cargoItem");var returning=read(project,"cargoReturn");var trip=worker.trip();var destination=worker.destination();
            h.assertTrue(repair()==0&&state.development()==project&&worker.id().equals(project.worker())&&job.repairWorker()==null
                    &&!job.complete()&&job.cursor()==0&&job.restored()==0&&job.repairCargo()==null&&level.getBlockState(bench).isAir()
                    &&project.cursor()==0&&project.escrow()==escrow&&cargo()==cargo&&Objects.equals(item,read(project,"cargoItem"))
                    &&Objects.equals(returning,read(project,"cargoReturn"))&&Objects.equals(trip,worker.trip())&&destination.equals(worker.destination())
                    &&body.position().equals(position)&&body.getVehicle()==vehicle&&items.equals(stock.saveWithoutMetadata(level.registryAccess()))
                    &&accounts().equals(money),reason);
        }
        @Override public void close(){try{if(body!=null)body.discard();}finally{original.close();}}
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,String policy){
        var b=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,b,80,Direction.NORTH,policy,InfrastructurePlan.rooms(kind,b,80));
    }
    private static Method method(Class<?> owner,String name,Class<?>...types)throws Exception{var m=owner.getDeclaredMethod(name,types);m.setAccessible(true);return m;}
    private static Object read(Object owner,String name)throws Exception{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
    private static void field(Object owner,String name,Object value)throws Exception{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);f.set(owner,value);}
}
