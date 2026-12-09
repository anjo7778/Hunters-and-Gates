package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite endpoint components for the native development writer's material
 * boundary. The declared prefix and positioned NoAI view do not certify
 * construction travel, a complete shop, natural demand or process restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentWriteGameTests {
    private static final String BATCH="huntersgates_city_development_write";
    private NativeSocietyDevelopmentWriteGameTests() {}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void ordinaryDevelopmentDoorConsumesOneActualInputAndOneFee(GameTestHelper h)throws Exception {
        try(var f=new Fixture(h)) {
            f.work();f.record("ordinary",false,null);
            h.assertTrue(f.project.cursor()==f.prefix+1&&f.cargo()==0&&f.project.escrow()==f.escrow-1
                    &&f.step.cells().stream().allMatch(c->DevelopmentBlueprint.matches(f.level.getBlockState(c.position()),c.state()))
                    &&f.stock.isEmpty()&&f.state.totalGold()==f.money
                    &&f.company.cash()+f.company.totalWages()==f.providerValue+1,
                    "An attended original native door consumes one carried item and one funded work payment");
            f.work();
            h.assertTrue(f.project.cursor()==f.prefix+1&&f.cargo()==0&&f.project.escrow()==f.escrow-1,
                    "Repeated same-tick work cannot repeat the door material or work payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void changedOpenDoorRollbackRetainsOnlyTheOriginalCarriedInput(GameTestHelper h)throws Exception {
        try(var f=new Fixture(h)) {
            boolean[] fired={false};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.point)&&f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)) {
                    fired[0]=true;
                    f.level.setBlock(f.point,f.step.cells().getFirst().state().cycle(DoorBlock.OPEN),18);
                    f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            f.record("changed-open",fired[0],null);
            h.assertTrue(fired[0]&&f.level.getBlockState(f.point).isAir()&&f.level.getBlockState(f.point.above()).isAir()
                    &&f.cargo()==1&&f.unchangedPayment(),
                    "A verified full native rollback removes an owned changed-open half before retaining the one unpaid carried door");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void foreignDevelopmentDoorFragmentKeepsItsConsumedInputWithoutPayment(GameTestHelper h)throws Exception {
        try(var f=new Fixture(h)) {
            boolean[] fired={false};var original=f.step.cells().getFirst().state();
            var changed=original.setValue(DoorBlock.FACING,original.getValue(DoorBlock.FACING).getClockWise());
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.point)&&f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)) {
                    fired[0]=true;f.level.setBlock(f.point,changed,18);f.level.setBlock(f.point.above(),Blocks.AIR.defaultBlockState(),18);
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            f.record("foreign-facing",fired[0],null);
            h.assertTrue(fired[0]&&f.level.getBlockState(f.point).equals(changed)&&f.level.getBlockState(f.point.above()).isAir()
                    &&f.cargo()==0&&f.unchangedPayment()&&f.stock.isEmpty(),
                    "A changed native fragment retains its real consumed material while the original cursor and all work payments remain unsettled");
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development();
            h.assertTrue(saved.cursor()==f.prefix&&saved.escrow()==f.escrow&&((Number)read(saved,"cargoCount")).intValue()==0,
                    "The existing saved owner cannot recreate the input retained by the foreign native fragment");
            f.work();f.work();
            h.assertTrue(f.level.getBlockState(f.point).equals(changed)&&f.cargo()==0&&f.unchangedPayment()&&f.stock.isEmpty(),
                    "Later ordinary calls neither overwrite the foreign fragment nor replay consumed material or payment");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void throwingDevelopmentCallbackCannotLeaveBothInputAndWrittenDoor(GameTestHelper h)throws Exception {
        try(var f=new Fixture(h)) {
            boolean[] fired={false};Throwable caught=null;
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.point)&&f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)) {
                    fired[0]=true;throw new IllegalStateException("declared development callback failure");
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}catch(InvocationTargetException failure){caught=failure.getCause();}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            f.record("throwing-callback",fired[0],caught);
            h.assertTrue(fired[0]&&caught!=null&&f.level.getBlockState(f.point).isAir()&&f.level.getBlockState(f.point.above()).isAir()
                    &&f.cargo()==1&&f.unchangedPayment(),
                    "A native callback exception must complete verified rollback before the same input can remain carried");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void callbackChangedCopperIsNotRollbackOwnedDespiteInstalledSurfaceCompatibility(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,Items.COPPER_BLOCK)){
            boolean[] fired={false};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.point)&&f.level.getBlockState(f.point).is(Blocks.COPPER_BLOCK)){
                    fired[0]=true;f.level.setBlock(f.point,Blocks.EXPOSED_COPPER.defaultBlockState(),18);
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            f.record("changed-copper",fired[0],null);
            h.assertTrue(fired[0]&&f.level.getBlockState(f.point).is(Blocks.EXPOSED_COPPER)
                    &&f.cargo()==0&&f.unchangedPayment(),
                    "Callback-changed block identity cannot authorize immediate success or rollback refund even though its surface can serve installed utilities");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void nestedDevelopmentWorkCannotReplayOneNativePlacementOrFee(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h)){
            boolean[] fired={false};
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(f.point)&&f.level.getBlockState(f.point).is(Blocks.IRON_DOOR)){
                    fired[0]=true;
                    try{f.work();}catch(Exception failure){throw new IllegalStateException(failure);}
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}finally{NeoForge.EVENT_BUS.unregister(callback);}
            h.assertTrue(fired[0]&&f.project.cursor()==f.prefix+1&&f.cargo()==0&&f.project.escrow()==f.escrow-1
                    &&f.state.totalGold()==f.money&&f.company.cash()+f.company.totalWages()==f.providerValue+1
                    &&f.step.cells().stream().allMatch(c->DevelopmentBlueprint.matches(f.level.getBlockState(c.position()),c.state())),
                    "A nested native callback cannot replay the same reserved item, placement or labor fee");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH+"_death_floor",timeoutTicks=160)
    public static void declaredBuilderDeathStanceRequiresItsCompleteOriginalNativeFloor(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h,true)){
            var feet=f.body.blockPosition();
            h.assertTrue(originalDropFloor(f.level,f.target,feet),"The declared initial endpoint has original native support for the unchanged drop area");
            var edge=feet.below().offset(4,0,4);var original=f.level.getBlockState(edge);
            try{
                f.level.setBlock(edge,Blocks.AIR.defaultBlockState(),18);
                h.assertTrue(!originalDropFloor(f.level,f.target,feet),"An actual hole within that original support area cannot qualify the death endpoint");
            }finally{f.level.setBlock(edge,original,18);}
            h.assertTrue(originalDropFloor(f.level,f.target,feet)&&f.cargo()==1&&f.unchangedPayment(),"Restoring original native support neither changes carried material nor funds or construction progress");
        }h.succeed();
    }
    /** Setup admission only: actual original floor over the unchanged native
     * item count box. No extra block, frozen drop, movement or larger area. */
    private static boolean originalDropFloor(net.minecraft.server.level.ServerLevel level,InfrastructurePlan.Facility target,BlockPos feet){
        if(feet.getY()!=target.groundY()+1)return false;
        for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
            var pos=feet.below().offset(dx,0,dz);
            if(!target.footprint().contains(pos.getX(),pos.getZ()))return false;
            var expected=ModernFacilityTemplates.block(target,pos.getX(),pos.getY(),pos.getZ());var actual=level.getBlockState(pos);
            if(expected==null||!actual.equals(expected)||!actual.isFaceSturdy(level,pos,net.minecraft.core.Direction.UP))return false;
        }
        return true;
    }

    private static final class Fixture implements AutoCloseable {
        final NativeSocietyCityLifeGameTests.Fixture original;
        final net.minecraft.server.level.ServerLevel level;
        final CityLifeState state;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Civilian worker;
        final CityLifeState.Business company;
        final DevelopmentBlueprint.Step step;
        final BlockPos point;
        final BarrelBlockEntity stock;
        final Villager body;
        final Method physical;
        final int prefix;
        final long escrow,money,providerValue,workerGold,wages;

        Fixture(GameTestHelper h)throws Exception {this(h,Items.IRON_DOOR);}
        Fixture(GameTestHelper h,boolean supportedDeathFloor)throws Exception {this(h,Items.IRON_DOOR,supportedDeathFloor);}
        Fixture(GameTestHelper h,net.minecraft.world.item.Item input)throws Exception {this(h,input,false);}
        Fixture(GameTestHelper h,net.minecraft.world.item.Item input,boolean supportedDeathFloor)throws Exception {
            original=new NativeSocietyCityLifeGameTests.Fixture(h,false);level=original.level;state=original.state;
            try {
                state.density(0);
                int x=1_100_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_100_000+Math.floorMod(h.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
                var makePlan=NativeSocietyCityDevelopmentGameTests.class.getDeclaredMethod("plan",int.class,int.class,String.class);makePlan.setAccessible(true);
                var plan=(InfrastructurePlan)makePlan.invoke(null,x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);
                var saved=InfrastructureSavedData.create(plan);original.active.put(level,saved);state.bind(plan.fingerprint());
                target=plan.facility("f/0/0/shop/0").orElseThrow();source=plan.repairSupplier().orElseThrow();
                for(var f:plan.facilities()) {
                    var b=f.footprint();
                    for(int cx=Math.floorDiv(b.minX(),16);cx<=Math.floorDiv(b.maxX(),16);cx++)for(int cz=Math.floorDiv(b.minZ(),16);cz<=Math.floorDiv(b.maxZ(),16);cz++) {
                        level.getChunk(cx,cz);saved.markComplete(cx,cz);
                    }
                    for(int px=b.minX();px<=b.maxX();px++)for(int pz=b.minZ();pz<=b.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)
                        level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                    if(!f.municipalDevelopmentLot())state.registerFacility(f.id(),f.kind().name(),0,0,f.address());
                }
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                int purchases=0;for(var person:state.civilians())if(purchases<16&&state.purchaseNecessities(person.id(),"f/0/0/supermarket/0",2))purchases++;
                h.assertTrue(purchases==16,"The original demand owner receives sixteen actual funded fixture purchases");
                worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT).findFirst().orElseThrow();
                h.assertTrue(state.employ(worker.id(),source.id()),"The component uses an existing original engineer");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                CityDevelopment.advance(level,state,3);project=state.development();
                h.assertTrue(project!=null&&worker.id().equals(project.worker()),"Original utility, land, treasury and worker gates admit this controlled project");
                var steps=DevelopmentBlueprint.steps(target);int door=0;
                while(door<steps.size()&&steps.get(door).item()!=input)door++;
                h.assertTrue(door<steps.size(),"Original blueprint contains the actual declared native material");
                prefix=door;step=steps.get(prefix);point=step.position();
                long total=state.totalGold();
                for(int i=0;i<prefix;i++)h.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared paid prefix uses only the original native writer");
                company=state.business(source.id());field(project,"cursor",prefix);field(project,"escrow",project.escrow()-prefix);field(company,"cash",company.cash()+prefix);
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                h.assertTrue(stock!=null&&stock.isEmpty(),"This fixture has no hidden native material stock");
                stock.setItem(0,new ItemStack(input));var cargo=stock.removeItem(0,1);stock.setChanged();
                h.assertTrue(cargo.is(input)&&cargo.getCount()==1&&stock.isEmpty(),"One declared real input enters existing carried custody once");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(cargo.getItem()).toString());field(project,"cargoCount",1);
                field(worker,"location",project.anchor());field(worker,"destination","");
                h.assertTrue(state.totalGold()==total,"The declared prefix transfers original escrow and cannot mint funds");
                body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"A native endpoint view exists");body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
                var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",net.minecraft.server.level.ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                var present=CityDevelopment.class.getDeclaredMethod("present",net.minecraft.server.level.ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                boolean attended=false;var b=target.footprint();
                for(int pz=b.minZ();pz<=b.maxZ()&&!attended;pz++)for(int px=b.minX();px<=b.maxX()&&!attended;px++) {
                    var feet=new BlockPos(px,target.groundY()+1,pz);if(!(boolean)safe.invoke(null,level,feet,body))continue;
                    if(supportedDeathFloor&&!originalDropFloor(level,target,feet))continue;
                    body.setPos(Vec3.atBottomCenterOf(feet));
                    if(step.cells().stream().noneMatch(c->new AABB(c.position()).intersects(body.getBoundingBox()))&&(boolean)present.invoke(null,level,body,point))attended=true;
                }
                h.assertTrue(attended&&level.addFreshEntity(body),"The explicitly positioned component worker has original safe supported attendance");
                physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
                escrow=project.escrow();money=state.totalGold();providerValue=company.cash()+company.totalWages();
                workerGold=worker.gold();wages=company.totalWages();
            }catch(Exception|Error failure){original.close();throw failure;}
        }
        void work()throws Exception{physical.invoke(null,level,state,worker,body);}
        int cargo()throws Exception{return ((Number)read(project,"cargoCount")).intValue();}
        boolean unchangedPayment(){return project.cursor()==prefix&&project.escrow()==escrow&&state.totalGold()==money
                &&company.cash()+company.totalWages()==providerValue&&worker.gold()==workerGold&&company.totalWages()==wages&&stock.isEmpty();}
        void record(String label,boolean callback,Throwable caught)throws Exception {
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","Finite endpoint callback component; no travel or full-build claim");
            row.put("case",label);row.put("callback_fired",callback);row.put("caught",caught==null?null:caught.toString());row.put("tick",level.getGameTime());
            row.put("prefix",prefix);row.put("cursor",project.cursor());row.put("cargo",cargo());row.put("escrow",project.escrow());row.put("initial_escrow",escrow);
            row.put("money",state.totalGold());row.put("initial_money",money);row.put("provider_value",company.cash()+company.totalWages());row.put("initial_provider_value",providerValue);
            row.put("worker_gold",worker.gold());row.put("initial_worker_gold",workerGold);row.put("wages",company.totalWages());row.put("initial_wages",wages);
            row.put("target",List.of(point.getX(),point.getY(),point.getZ()));row.put("lower",level.getBlockState(point).toString());row.put("upper",level.getBlockState(point.above()).toString());
            row.put("source_empty",stock.isEmpty());row.put("worker",worker.id());row.put("body",List.of(body.getX(),body.getY(),body.getZ()));
            var path=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-write-evidence").resolve(label+".json");
            Files.createDirectories(path.getParent());if(Files.exists(path))throw new IllegalStateException("A callback receipt cannot overwrite a previous test");
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
        }
        @Override public void close(){body.discard();original.close();}
    }
    private static Object read(Object target,String name)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
}
