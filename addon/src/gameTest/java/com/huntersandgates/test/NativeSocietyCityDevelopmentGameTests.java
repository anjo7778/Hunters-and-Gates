package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Component fixtures author source stock and explicitly position a native
 * engineer. They prove construction custody/writes and saved readiness, not
 * an autonomous commute, full build, generated district or disk restart. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCityDevelopmentGameTests {
    private NativeSocietyCityDevelopmentGameTests(){}
    @GameTest(template="empty",batch="huntersgates_city_development_geometry",timeoutTicks=600)
    public static void deferredShopHasNoFreeSuperstructureAndRetainsFrozenLegacyPolicy(GameTestHelper helper)throws Exception{
        var modern=plan(0,0,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);var shop=modern.facility("f/0/0/shop/0").orElseThrow();
        Method chunkMethod=InfrastructureConstructionGameTests.class.getDeclaredMethod("chunk",GameTestHelper.class,ChunkPos.class,int.class);chunkMethod.setAccessible(true);
        var chunk=(ProtoChunk)chunkMethod.invoke(null,helper,new ChunkPos(shop.entrance()),60);
        InfrastructureGeneration.build(chunk,modern);
        var steps=DevelopmentBlueprint.steps(shop);
        helper.assertTrue(steps.size()>300&&steps.size()<2048,"Original shop has a bounded full native build, not a decorative completion counter");
        var price=CityDevelopment.class.getDeclaredMethod("intakePrice",String.class);price.setAccessible(true);
        for(var step:steps)helper.assertTrue((Long)price.invoke(null,net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(step.item()).toString())>0,
                "Every original construction item has an explicit funded intake policy");
        for(var step:steps)for(var cell:step.cells())helper.assertTrue(chunk.getBlockState(cell.position()).isAir(),"Fresh lot cannot generate a funded superstructure cell for free");
        helper.assertTrue(chunk.getBlockState(shop.terminal()).is(Blocks.LECTERN)
                &&chunk.getBlockEntities().get(DevelopmentBlueprint.locker(shop)) instanceof BarrelBlockEntity,
                "Actual surveyed foundation has an original public terminal and empty worksite locker");
        long doorSteps=steps.stream().filter(s->s.item()==net.minecraft.world.item.Items.IRON_DOOR).count();
        long doorCells=steps.stream().flatMap(s->s.cells().stream()).filter(c->c.state().getBlock() instanceof DoorBlock).count();
        helper.assertTrue(doorSteps==3&&doorCells==6,"Three original two-half doors cost three actual door items");
        var save=InfrastructureSavedData.create(modern);save.markComplete(chunk.getPos().x,chunk.getPos().z);
        helper.assertTrue(save.landReady(shop.id())&&!save.ready(shop.id()),"Native foundation receipt must not commission a business");
        var restored=InfrastructureSavedData.load(save.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
        helper.assertTrue(restored.healthy()&&restored.landReady(shop.id())&&!restored.ready(shop.id()),"Deferred readiness survives the exact native save codec");
        var legacy=plan(0,0,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY);
        helper.assertTrue(modern.withSavedTemplatePolicies(legacy).fingerprint().equals(legacy.fingerprint()),"Saved previous policy is reopened without retagging geometry");
        boolean rejected=false;try{plan(16,0,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY).withSavedTemplatePolicies(legacy);}catch(IllegalArgumentException expected){rejected=true;}
        helper.assertTrue(rejected,"Preserving template lineage must not hide moved land");helper.succeed();
    }
    // This fixture owns the Society service and its original engineer across
    // 21 live ticks. The synchronous custody fixtures reuse those civilian
    // UUIDs and discard their views on close, so they cannot share this batch.
    @GameTest(template="empty",batch="huntersgates_city_development_demand_recovery",timeoutTicks=600)
    public static void realDemandFundsAttendedConstructionAndCannotReplayOrOverwrite(GameTestHelper helper)throws Exception{
        var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);var retained=new RetainedConstructionFixture(fixture);boolean scheduled=false;
        try{
            var level=fixture.level;var state=fixture.state;
            int x=800_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
            int z=800_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
            var plan=plan(x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);var saved=InfrastructureSavedData.create(plan);
            fixture.active.put(level,saved);state.bind(plan.fingerprint());state.density(0);
            var target=plan.facility("f/0/0/shop/0").orElseThrow();var supplier=plan.repairSupplier().orElseThrow();
            for(var f:plan.facilities()){
                var box=f.footprint();for(int cx=Math.floorDiv(box.minX(),16);cx<=Math.floorDiv(box.maxX(),16);cx++)for(int cz=Math.floorDiv(box.minZ(),16);cz<=Math.floorDiv(box.maxZ(),16);cz++){
                    level.getChunk(cx,cz);saved.markComplete(cx,cz);
                    if(f.municipalPowerPilot()||f.equals(supplier))retained.retain(new ChunkPos(cx,cz));
                }
                for(int px=box.minX();px<=box.maxX();px++)for(int pz=box.minZ();pz<=box.maxZ();pz++)for(int y=f.minimumY();y<=f.maximumY();y++)
                    level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(f,px,y,pz),18);
                if(!f.municipalDevelopmentLot())state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.address());
            }
            CityDevelopment.advance(level,state,1);helper.assertTrue(state.development()==null,"Timer and ready land alone do not create demand");
            String supermarket="f/0/0/supermarket/0";int purchased=0;
            for(var citizen:state.civilians())if(purchased<16&&state.purchaseNecessities(citizen.id(),supermarket,2))purchased++;
            helper.assertTrue(purchased==16,"Demand uses sixteen real funded resident transactions");
            long total=state.totalGold(),treasury=state.publicBalance(0);
            var worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT).findFirst().orElseThrow();
            helper.assertTrue(state.employ(worker.id(),supplier.id()),"Construction uses an existing household identity and employer");
            field(worker,"location",supplier.id());field(worker,"routine",CityLifeState.Routine.WORKING);
            var civic=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var cisterns=MunicipalWaterFixtures.cells(civic).stream().filter(cell->cell.block()==Blocks.WATER_CAULDRON).toList();
            var originalWater=cisterns.stream().map(cell->level.getBlockState(cell.position())).toList();
            for(var cell:cisterns)level.setBlock(cell.position(),Blocks.WATER_CAULDRON.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL,1),18);
            CityDevelopment.advance(level,state,3);
            helper.assertTrue(MunicipalWaterService.reading(level.getServer(),"f/0/0/restaurant/0").status()==MunicipalWaterService.Status.CAPACITY_LIMIT
                    &&state.development()==null&&state.publicBalance(0)==treasury&&state.totalGold()==total,
                    "Two native water units may serve a small shop after skipping the restaurant, but must not admit expansion or reserve funds");
            for(int i=0;i<cisterns.size();i++)level.setBlock(cisterns.get(i).position(),originalWater.get(i),18);
            CityDevelopment.advance(level,state,3);
            var project=state.development();helper.assertTrue(project!=null&&project.worker().equals(worker.id())&&project.escrow()>5000,"Actual demand reserves existing funds and an engineer");
            helper.assertTrue(state.totalGold()==total&&state.publicBalance(0)==treasury-project.escrow(),"Construction commitment transfers money into saved escrow without a mint");
            var steps=DevelopmentBlueprint.steps(target);var first=steps.getFirst();var stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(supplier));
            stock.setItem(0,new ItemStack(first.item(),2));
            Villager body=EntityType.VILLAGER.create(level);body.setUUID(worker.id());body.setNoAi(true);
            retained.body=body;
            var locker=MunicipalRepairSupply.locker(supplier);body.moveTo(locker.getX()+2.5,locker.getY(),locker.getZ()+.5,0,0);
            helper.assertTrue(level.addFreshEntity(body)&&level.getEntity(worker.id())==body,
                    "The retained construction engineer must be admitted with the original worker identity");
            Method physical=CityDevelopment.class.getDeclaredMethod("physicalResponse",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);physical.setAccessible(true);
            physical.invoke(null,level,state,worker,body);
            helper.assertTrue(stock.getItem(0).isEmpty(),"Actual native source stock enters the engineer's bounded project custody");
            field(worker,"location",project.anchor());
            var firstPoint=first.position();body.moveTo(firstPoint.getX()+2.5,firstPoint.getY(),firstPoint.getZ()+.5,0,0);
            long escrow=project.escrow();physical.invoke(null,level,state,worker,body);
            helper.assertTrue(project.cursor()==1&&project.escrow()==escrow-1&&level.getBlockState(firstPoint).is(first.cells().getFirst().state().getBlock()),"Attended native placement consumes one carried material and one existing labor gold");
            helper.assertTrue(state.totalGold()==total&&!saved.ready(target.id())&&!InfrastructureServer.isReady(level,target.id())&&state.business(target.id())==null,
                    "Physical partial work is not a ready business and money remains conserved");
            var second=steps.get(1).position();body.moveTo(second.getX()-1.5,second.getY(),second.getZ()+.5,0,0);
            physical.invoke(null,level,state,worker,body);helper.assertTrue(project.cursor()==1&&level.getBlockState(second).isAir(),"Repeated same-tick calls cannot accelerate funded work");
            var decoded=CityLifeCodec.decode(CityLifeCodec.encode(state));helper.assertTrue(decoded.development().cursor()==1&&decoded.totalGold()==total,"Partial native work retains escrow and exact cursor through Society codec");
            level.setBlock(second,Blocks.DIAMOND_BLOCK.defaultBlockState(),3);
            helper.assertTrue(!InfrastructureGeneration.developmentClear(level,target,steps,project.cursor()),"Player replacement blocks pause the original blueprint without overwrite");
            level.setBlock(second,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(firstPoint,Blocks.AIR.defaultBlockState(),3);
            CityDevelopment.advance(level,state,4);
            helper.assertTrue(project.repairIndex()==0&&project.cursor()==1&&project.escrow()==escrow-1,
                    "Destroyed paid work records replacement demand without restoring its settled budget or cursor");
            helper.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(state)).development().repairIndex()==0,
                    "Interrupted construction damage persists in the original Society owner");
            body.moveTo(firstPoint.getX()+2.5,firstPoint.getY(),firstPoint.getZ()+.5,0,0);
            helper.runAfterDelay(21,()->{
                try{
                    long beforeRepair=state.publicBalance(0);long committed=project.escrow();
                    String beforeWork=recoveryDiagnostics(fixture,target,supplier,worker,body,first);
                    helper.assertTrue(NativeFixtureReadiness.ready(level,retained.chunks,target.groundY()+1)&&level.getEntity(worker.id())==body,
                            "Delayed component work retains actual native chunks and the original engineer body/"+retained.describe()+"/"+beforeWork);
                    physical.invoke(null,level,state,worker,body);
                    helper.assertTrue(project.cursor()==1&&project.repairIndex()==-1&&project.escrow()==committed
                                    &&state.publicBalance(0)==beforeRepair-1&&state.totalGold()==total
                                    &&level.getBlockState(firstPoint).is(first.cells().getFirst().state().getBlock()),
                            "After ordinary elapsed ticks, the actual retained material repairs lost work for one additional funded labor gold"
                                    +"/expectedPublic="+(beforeRepair-1)+"/expectedEscrow="+committed+"/expectedTotal="+total
                                    +"/before="+beforeWork+"/after="+recoveryDiagnostics(fixture,target,supplier,worker,body,first));
                    retainedFinalReplacementReturnsAfterExternalRestoration(helper,fixture,target,supplier,worker,body,physical);
                    helper.succeed();
                }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                finally{retained.close();}
            });
            scheduled=true;
        }finally{if(!scheduled)retained.close();}
    }
    /** Keep only this component's source, target and observed utility cells
     * available across its unchanged twenty-one native tick delay. */
    private static final class RetainedConstructionFixture implements AutoCloseable{
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final List<ChunkPos> forced=new ArrayList<>();final List<Long> chunks=new ArrayList<>();
        final long started=System.nanoTime();Villager body;boolean closed;
        RetainedConstructionFixture(NativeSocietyCityLifeGameTests.Fixture fixture){this.fixture=fixture;}
        void retain(ChunkPos chunk){
            if(chunks.contains(chunk.toLong()))return;chunks.add(chunk.toLong());
            if(!fixture.level.getForcedChunks().contains(chunk.toLong())){fixture.level.setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}
        }
        String describe(){return NativeFixtureReadiness.describe(fixture.level,chunks,81,started);}
        @Override public void close(){
            if(closed)return;closed=true;if(body!=null)body.discard();
            for(var chunk:forced)fixture.level.setChunkForced(chunk.x,chunk.z,false);
            fixture.close();
        }
    }
    /** Read-only failure context: no chunk requests, utility refresh, extra
     * placement attempts or changes to the original elapsed-time assertion. */
    private static String recoveryDiagnostics(NativeSocietyCityLifeGameTests.Fixture fixture,InfrastructurePlan.Facility target,
                                              InfrastructurePlan.Facility source,CityLifeState.Civilian worker,Villager body,
                                              DevelopmentBlueprint.Step broken)throws ReflectiveOperationException{
        var level=fixture.level;var state=fixture.state;var project=state.development();
        var present=CityDevelopment.class.getDeclaredMethod("present",net.minecraft.server.level.ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
        var eligible=CityDevelopment.class.getDeclaredMethod("eligible",CityLifeState.class,CityLifeState.Civilian.class,CityLifeState.Business.class);eligible.setAccessible(true);
        var sourceReady=CityDevelopment.class.getDeclaredMethod("sourceReady",net.minecraft.server.level.ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class);sourceReady.setAccessible(true);
        var steps=DevelopmentBlueprint.steps(target);var position=broken.position();boolean loaded=level.hasChunkAt(position);
        var observations=InfrastructureServer.planFor(level).orElseThrow().powerFacilities().stream()
                .map(f->f.id()+":"+state.municipalPowerObservation(f.id())+":"+state.municipalWaterObservation(f.id())).toList();
        return "tick="+level.getGameTime()+"/lastBuild="+read(project,"lastBuildTick")+"/cursor="+project.cursor()+"/repair="+project.repairIndex()
                +"/cargo="+read(project,"cargoItem")+":"+read(project,"cargoCount")+"/return="+read(project,"cargoReturn")
                +"/public="+state.publicBalance(source.countryId())+"/escrow="+project.escrow()+"/total="+state.totalGold()
                +"/assigned="+project.worker()+"/routine="+worker.routine()+"/location="+worker.location()+"/destination="+worker.destination()+"/trip="+worker.trip()
                +"/nativeBody="+(level.getEntity(worker.id())==body)+"/alive="+body.isAlive()+"/removed="+body.isRemoved()+"/body="+body.position()
                +"/targetLoaded="+loaded+"/targetState="+(loaded?level.getBlockState(position):"unloaded")
                +"/sourceLoaded="+level.hasChunkAt(MunicipalRepairSupply.locker(source))+"/sourceReady="+sourceReady.invoke(null,level,state,source)
                +"/eligible="+eligible.invoke(null,state,worker,state.business(source.id()))+"/attended="+present.invoke(null,level,body,position)
                +"/clear="+InfrastructureGeneration.developmentClear(level,target,steps,project.cursor(),project.repairIndex())+"/utilities="+observations;
    }
    private static Object read(Object target,String name)throws ReflectiveOperationException{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);
    }
    @GameTest(template="empty",batch="huntersgates_city_development_reach",timeoutTicks=1200)
    public static void everyOriginalBuildStepHasNativeReachBeforeTheRoofCloses(GameTestHelper helper)throws Exception{
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false)){
            var level=fixture.level;
            int x=1_200_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
            int z=1_200_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
            var plan=plan(x,z,InfrastructurePlan.DEVELOPMENT_TEMPLATE_POLICY);var saved=InfrastructureSavedData.create(plan);
            fixture.active.put(level,saved);fixture.state.bind(plan.fingerprint());
            var target=plan.facility("f/0/0/shop/0").orElseThrow();var box=target.footprint();
            for(int cx=Math.floorDiv(box.minX(),16);cx<=Math.floorDiv(box.maxX(),16);cx++)for(int cz=Math.floorDiv(box.minZ(),16);cz<=Math.floorDiv(box.maxZ(),16);cz++){
                level.getChunk(cx,cz);saved.markComplete(cx,cz);
            }
            for(int px=box.minX();px<=box.maxX();px++)for(int pz=box.minZ();pz<=box.maxZ();pz++)for(int y=target.minimumY();y<=target.maximumY();y++)
                level.setBlock(new BlockPos(px,y,pz),DevelopmentBlueprint.initialBlock(target,px,y,pz),18);
            var body=EntityType.VILLAGER.create(level);body.setNoAi(true);
            body.moveTo(box.minX()+7.5,target.groundY()+1,box.minZ()+7.5,0,0);level.addFreshEntity(body);
            try{
                var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",net.minecraft.server.level.ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
                var present=CityDevelopment.class.getDeclaredMethod("present",net.minecraft.server.level.ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
                var steps=DevelopmentBlueprint.steps(target);int index=0;
                for(var step:steps){
                    boolean stance=false;var point=step.position();
                    for(int y=target.groundY()+1;y<=target.groundY()+3&&!stance;y++)for(int pz=Math.max(box.minZ(),point.getZ()-4);pz<=Math.min(box.maxZ(),point.getZ()+4)&&!stance;pz++)
                        for(int px=Math.max(box.minX(),point.getX()-4);px<=Math.min(box.maxX(),point.getX()+4)&&!stance;px++){
                            var feet=new BlockPos(px,y,pz);if(!(Boolean)safe.invoke(null,level,feet,body))continue;
                            body.moveTo(px+.5,y,pz+.5,0,0);
                            if(step.cells().stream().anyMatch(c->new net.minecraft.world.phys.AABB(c.position()).intersects(body.getBoundingBox())))continue;
                            if((Boolean)present.invoke(null,level,body,point))stance=true;
                        }
                    helper.assertTrue(stance,"Native reach/line of sight blocked at step "+index+" "+point+" "+step.item());
                    var stanceMethod=CityDevelopment.class.getDeclaredMethod("workStance",net.minecraft.server.level.ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);stanceMethod.setAccessible(true);
                    helper.assertTrue(stanceMethod.invoke(null,level,body,target,point)!=null,"Runtime work stance must also find clear native reach for step "+index);
                    helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,step),"Native survival/collision denied reachable original step "+index+" "+point);
                    index++;
                }
                helper.assertTrue(InfrastructureGeneration.developmentClear(level,target,steps,steps.size()),"Every actual original cell must survive the complete native placement order");
                helper.assertTrue(!saved.ready(target.id())&&fixture.state.business(target.id())==null,"Even a component-authored full shell is not a funded commissioned business");
            }finally{body.discard();}
            helper.succeed();
        }
    }
    /** Explicit full-cursor fixture isolates a save boundary that can occur
     * after external restoration. It is not evidence of an autonomous build. */
    private static void retainedFinalReplacementReturnsAfterExternalRestoration(GameTestHelper helper,
            NativeSocietyCityLifeGameTests.Fixture fixture,InfrastructurePlan.Facility target,InfrastructurePlan.Facility supplier,
            CityLifeState.Civilian worker,Villager body,Method physical)throws ReflectiveOperationException{
        var state=fixture.state;var level=fixture.level;var project=state.development();var steps=DevelopmentBlueprint.steps(target);
        long remaining=project.steps()-project.cursor();var company=state.business(supplier.id());
        field(company,"cash",company.cash()+remaining);field(project,"escrow",5000L);field(project,"cursor",project.steps());
        for(var step:steps)for(var cell:step.cells())level.setBlock(cell.position(),cell.state(),18);
        var first=steps.getFirst();var point=first.position();level.setBlock(point,Blocks.AIR.defaultBlockState(),3);field(project,"repairIndex",0);
        var locker=MunicipalRepairSupply.locker(supplier);var stock=(BarrelBlockEntity)level.getBlockEntity(locker);stock.setItem(0,new ItemStack(first.item()));
        field(worker,"location",supplier.id());field(worker,"destination","");body.moveTo(locker.getX()+2.5,locker.getY(),locker.getZ()+.5,0,0);
        physical.invoke(null,level,state,worker,body);helper.assertTrue(stock.getItem(0).isEmpty(),"Real replacement enters custody after the final construction cursor");
        level.setBlock(point,first.cells().getFirst().state(),18);CityDevelopment.advance(level,state,5);
        var json=com.google.gson.JsonParser.parseString(CityLifeCodec.encode(state)).getAsJsonObject();var savedProject=json.getAsJsonObject("development");
        helper.assertTrue(savedProject.get("cargoReturn").getAsBoolean()&&savedProject.get("cargoCount").getAsInt()==1
                        &&CityLifeCodec.decode(json.toString()).development().repairIndex()==0,
                "External restoration retains the exact replacement and receipt through a save before physical return");
        physical.invoke(null,level,state,worker,body);
        helper.assertTrue(stock.getItem(0).is(first.item())&&stock.getItem(0).getCount()==1
                        &&CityLifeCodec.decode(CityLifeCodec.encode(state)).development().repairIndex()==-1,
                "Only actual source attendance returns the retained native item and clears the repair receipt");
    }
    private static InfrastructurePlan plan(int x,int z,String policy)throws Exception{
        var list=new ArrayList<InfrastructurePlan.Facility>();
        list.add(facility(FacilityKind.GOVERNMENT,x,z,policy));
        list.add(facility(FacilityKind.WORKSHOP,x+48,z,InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY));
        list.add(facility(FacilityKind.SHOP,x+96,z,policy));
        list.add(facility(FacilityKind.SUPERMARKET,x+128,z,policy));
        list.add(facility(FacilityKind.RESTAURANT,x+176,z,policy));
        list.add(facility(FacilityKind.APARTMENT,x+208,z,InfrastructurePlan.TEMPLATE_POLICY));
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        return (InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),list,List.of(),List.of());
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,String template){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,Direction.NORTH,template,InfrastructurePlan.rooms(kind,box,80));
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
}
