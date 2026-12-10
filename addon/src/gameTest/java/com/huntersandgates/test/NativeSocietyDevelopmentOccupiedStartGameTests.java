package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finite authored prefix314 and two unpaid original quartz inputs. One
 * initial native pose reproduces the observed stair-edge hold. After actual
 * grounding, the original tagged worker's normal hooks alone select travel
 * and settle one attended block. No manual movement or extra work driver.
 * This is a local component, not full construction or supplier qualification. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentOccupiedStartGameTests {
    private NativeSocietyDevelopmentOccupiedStartGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_occupied_start",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void groundedNativeStairStartKeepsFutureSupportAndReachesOnePaidCell(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=314;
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
        final Method supported,present,safe;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final long setupStarted=System.nanoTime(),money,escrow,supplierValue;
        final List<Map<String,Object>> observations=new ArrayList<>();
        final Map<String,Object> proof=new LinkedHashMap<>();
        TestHunters observer;
        Villager body;
        Vec3 initial,previous;
        boolean joined,descended,closed,receiptWritten;
        long started=-1;
        double walked,largestStep,minimumY=Double.POSITIVE_INFINITY;
        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;
            try{
                var state=fixture.state;state.density(0);
                int x=1_320_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_320_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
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
                helper.assertTrue(point.equals(new BlockPos(box.minX()+11,target.groundY()+5,box.minZ()+11))
                        &&steps.get(PREFIX).item()==Items.SMOOTH_QUARTZ,
                        "The component retains exact original step314 and its east-facing shop geometry");
                long fundedTotal=state.totalGold();company=state.business(source.id());
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(stock!=null&&stock.isEmpty(),"The authored native source begins without hidden materials");
                var manifest=new java.util.LinkedHashMap<net.minecraft.world.item.Item,Integer>();
                for(int i=0;i<PREFIX;i++)manifest.merge(steps.get(i).item(),1,Integer::sum);
                manifest.merge(Items.SMOOTH_QUARTZ,2,Integer::sum);int slot=0;
                for(var input:manifest.entrySet())for(int remaining=input.getValue();remaining>0;){
                    int amount=Math.min(remaining,input.getKey().getDefaultMaxStackSize());
                    helper.assertTrue(slot<stock.getContainerSize(),"Finite declared paid-prefix and retained-cargo inputs fit the original native barrel");
                    stock.setItem(slot++,new ItemStack(input.getKey(),amount));remaining-=amount;
                }
                for(int i=0;i<PREFIX;i++){
                    var next=steps.get(i);ItemStack taken=ItemStack.EMPTY;
                    for(int at=0;at<stock.getContainerSize();at++)if(stock.getItem(at).is(next.item())){taken=stock.removeItem(at,1);break;}
                    helper.assertTrue(taken.is(next.item())&&taken.getCount()==1&&InfrastructureGeneration.placeDevelopmentStep(level,target,next),
                            "Every authored paid-prefix cell consumes its one finite native item through the original writer");
                    field(project,"cursor",i+1);field(project,"escrow",project.escrow()-1);field(company,"cash",company.cash()+1);
                }
                ItemStack carried=ItemStack.EMPTY;for(int at=0;at<stock.getContainerSize();at++)if(stock.getItem(at).is(Items.SMOOTH_QUARTZ)){carried=stock.removeItem(at,2);break;}stock.setChanged();
                helper.assertTrue(carried.is(Items.SMOOTH_QUARTZ)&&carried.getCount()==2&&stock.isEmpty(),"Two finite original quartz items enter unpaid retained custody once");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());field(project,"cargoCount",2);
                field(worker,"location",project.anchor());field(worker,"destination","");
                helper.assertTrue(state.totalGold()==fundedTotal,"The explicit paid prefix transfers existing escrow into supplier cash without minting money");
                supported=CityDevelopment.class.getDeclaredMethod("supportedPath",ServerLevel.class,Villager.class,net.minecraft.world.level.pathfinder.Path.class);supported.setAccessible(true);
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,net.minecraft.world.entity.Entity.class);safe.setAccessible(true);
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
            NativeFixtureReadiness.run(helper,"development_occupied_native_start",
                    ()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),600,
                    ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws Exception{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"One native body retains the original engineer identity");
                body.setUUID(worker.id());body.setPersistenceRequired();
                var box=target.footprint();initial=new Vec3(box.minX()+8.9952649008,target.groundY()+2,box.minZ()+9.472204702);previous=initial;
                body.setVillagerData(body.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN));
                body.setPos(initial);body.setYRot(277.43658F);
                helper.assertTrue(level.addFreshEntity(body),"Only the initial declared setup places the actual body");
                started=level.getGameTime();observe("initial_publication");return;
            }
            observe("before_step");
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()
                    &&level.getEntity(worker.id())==body,"The same original engineer retains ordinary native AI, gravity and body custody");
            double delta=body.position().distanceTo(previous);walked+=delta;largestStep=Math.max(largestStep,delta);previous=body.position();
            minimumY=Math.min(minimumY,body.getY());
            helper.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001,
                    "Every observed motion remains ordinary native movement above the original full floor");
            if(!joined){
                if(!body.onGround())return;
                helper.assertTrue(body.position().equals(initial)&&!(Boolean)safe.invoke(null,level,body.blockPosition(),body)
                        &&!(Boolean)present.invoke(null,level,body,point),
                        "Actual grounding reproduces the saved partial stair support and obstructed work attendance");
                var box=target.footprint();var floor=new BlockPos(box.minX()+9,target.groundY()+1,box.minZ()+10);
                var positive=body.getNavigation().createPath(floor,0);
                helper.assertTrue(exact(positive,floor)&&positive.getNodeCount()==2
                        &&!(Boolean)safe.invoke(null,level,positive.getNode(0).asBlockPos(),body)
                        &&(Boolean)safe.invoke(null,level,positive.getNode(1).asBlockPos(),body)
                        &&(Boolean)supported.invoke(null,level,body,positive),
                        "A genuine exact native path admits only its already occupied first contact and a supported adjacent floor");
                proof.put("occupied_start_route",pathObservation(positive));
                var laterStair=new BlockPos(box.minX()+12,target.groundY()+1,box.minZ()+10);
                var negative=body.getNavigation().createPath(laterStair,0);boolean laterUnsupported=false;
                if(negative!=null)for(int i=1;i<negative.getNodeCount();i++)
                    if(!(Boolean)safe.invoke(null,level,negative.getNode(i).asBlockPos(),body))laterUnsupported=true;
                helper.assertTrue(exact(negative,laterStair)&&laterUnsupported&&!(Boolean)supported.invoke(null,level,body,negative),
                        "The actual native route crossing another unsupported stair remains rejected after the occupied start");
                proof.put("later_unsupported_route",pathObservation(negative));
                helper.assertTrue(body.position().equals(initial)&&body.getNavigation().getPath()==null
                        &&project.cursor()==PREFIX&&project.escrow()==escrow&&cargoCount()==2&&stock.isEmpty(),
                        "Read-only native route predicates neither install travel nor change physical material or paid progress");
                fixture.state.density(1);body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);CityLifeService.joined(level,body);
                joined=true;observe("joined_original_owner");return;
            }
            if(body.onGround()&&Math.abs(body.getY()-(target.groundY()+1))<.01)descended=true;
            helper.assertTrue(worker.id().equals(project.worker())&&worker.trip()==null&&worker.destination().isEmpty(),
                    "The original assigned worker keeps its existing local work duty without a synthetic trip or replacement");
            int paid=project.cursor()-PREFIX;
            helper.assertTrue(paid>=0&&paid<=1&&cargoCount()==2-paid&&stock.isEmpty()
                    &&project.escrow()==escrow-paid&&fixture.state.totalGold()==money
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue+paid,
                    "One observed native placement is the only material and labor settlement; original wage and stock transfers conserve value");
            if(paid==0)return;
            helper.assertTrue(body.onGround()&&(Boolean)present.invoke(null,level,body,point)&&walked>.05
                    &&body.position().distanceToSqr(initial)>.0025,
                    "Normal original hooks move the captured worker into actual stable attendance before settling one paid quartz cell");
            for(var cell:steps.get(PREFIX).cells())helper.assertTrue(DevelopmentBlueprint.matchesInstalled(level.getBlockState(cell.position()),cell.state()),
                    "The paid original cell survives native placement and neighbor updates");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,
                    "One local resumed cell cannot commission the unfinished shop");
            observe("paid_native_cell");writeReceipt(true);close();helper.succeed();
        }
        private void observe(String stage){
            if(body==null)return;
            long elapsed=level.getGameTime()-started;
            if(stage.equals("before_step")&&elapsed>32&&elapsed%10!=0)return;
            if(observations.size()>=128)return;
            var row=new LinkedHashMap<String,Object>();row.put("stage",stage);row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);
            row.put("position",List.of(body.getX(),body.getY(),body.getZ()));row.put("on_ground",body.onGround());
            row.put("delta",List.of(body.getDeltaMovement().x,body.getDeltaMovement().y,body.getDeltaMovement().z));
            row.put("cursor",project.cursor());row.put("escrow",project.escrow());row.put("path",pathObservation(body.getNavigation().getPath()));
            var move=body.getMoveControl();row.put("move_wanted",move.hasWanted());row.put("wanted",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()));
            var walk=body.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            row.put("brain_walk",walk==null?"none":walk.getTarget().currentBlockPosition().toShortString());
            observations.add(row);
        }
        private static Map<String,Object> pathObservation(Path path){
            if(path==null)return Map.of("present",false);
            var row=new LinkedHashMap<String,Object>();row.put("present",true);row.put("identity",System.identityHashCode(path));
            row.put("target",path.getTarget().toShortString());row.put("end",path.getEndNode()==null?"none":path.getEndNode().asBlockPos().toShortString());
            row.put("can_reach",path.canReach());row.put("done",path.isDone());row.put("index",path.getNextNodeIndex());row.put("count",path.getNodeCount());
            var nodes=new ArrayList<String>();for(int i=0;i<Math.min(64,path.getNodeCount());i++)nodes.add(path.getNode(i).asBlockPos().toShortString());
            row.put("nodes",nodes);row.put("all_nodes_recorded",path.getNodeCount()<=64);return row;
        }
        private void writeReceipt(boolean success)throws Exception{
            if(receiptWritten)return;
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("status",success?"one_paid_cell_observed":"stopped_before_paid_cell");
            report.put("scope","Finite authored314-step prefix and2quartz; actual normal worker hooks move and settle one cell; full construction, supplier journey and restart not qualified");
            report.put("proof",proof);report.put("observations",observations);report.put("descended_to_original_floor",descended);
            report.put("walked",walked);report.put("largest_step",largestStep);report.put("minimum_y",Double.isFinite(minimumY)?minimumY:0);
            report.put("diagnostic",diagnostics());
            var path=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence/occupied-start-movement.json");
            Files.createDirectories(path.getParent());
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n",java.nio.file.StandardOpenOption.CREATE_NEW);
            receiptWritten=true;
        }
        private int cargoCount()throws ReflectiveOperationException{
            var field=project.getClass().getDeclaredField("cargoCount");field.setAccessible(true);return field.getInt(project);
        }
        private long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        private String diagnostics(){
            return "cursor="+(project==null?"absent":project.cursor())+"/target="+point+"/body="+(body==null?"absent":body.position())
                    +"/onGround="+(body==null?"unknown":body.onGround())+"/joined="+joined+"/descended="+descended+"/walked="+walked;
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{observe("before_cleanup");writeReceipt(false);}
            catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not preserve occupied-start component receipt",failure);}
            finally{
                try{if(body!=null)body.discard();}
                finally{try{for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);}
                    finally{try{if(observer!=null)observer.close();}finally{fixture.close();}}}
            }
        }
    }
    private static boolean exact(Path path,BlockPos point){return path!=null&&path.canReach()&&path.getTarget().equals(point)
            &&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(point);}
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,Direction facing,String policy){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,facing,policy,InfrastructurePlan.rooms(kind,box,80));
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
}
