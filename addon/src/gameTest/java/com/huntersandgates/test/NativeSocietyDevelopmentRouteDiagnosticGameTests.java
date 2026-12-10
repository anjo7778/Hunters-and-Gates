package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.nio.file.Files;
import com.google.gson.GsonBuilder;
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
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Diagnostic only: an explicitly authored original prefix and finite unpaid
 * cargo reproduce the preserved cursor-178 pose. Native path queries remain
 * observational; no movement, payment, arrival or construction is asserted. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDevelopmentRouteDiagnosticGameTests {
    private NativeSocietyDevelopmentRouteDiagnosticGameTests(){}
    @GameTest(template="empty",batch="huntersgates_development_route_diagnostic",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+201)
    public static void recordsOriginalNativeRoutesAtThePreservedUpperTrimStall(GameTestHelper helper)throws Exception{
        new Work(helper).start();
    }
    private static final class Work implements AutoCloseable {
        static final int PREFIX=178;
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
        final Method stance,present,safe;
        final List<ChunkPos> forced=new ArrayList<>();
        final List<Long> readiness=new ArrayList<>();
        final long setupStarted=System.nanoTime(),money,escrow,supplierValue;
        TestHunters observer;
        Villager body;
        Vec3 initial;
        boolean closed;
        final Map<String,Object> report=new LinkedHashMap<>();

        Work(GameTestHelper helper)throws Exception{
            this.helper=helper;fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,false);level=fixture.level;
            try{
                var state=fixture.state;state.density(0);
                int x=1_380_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*256;
                int z=1_380_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*256;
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
                helper.assertTrue(point.equals(new BlockPos(box.minX()+13,target.groundY()+6,box.minZ()+9))
                        &&steps.get(PREFIX).item()==Items.SMOOTH_QUARTZ_SLAB,
                        "The diagnostic retains original step one hundred seventy-eight and its east-facing shop geometry");
                long fundedTotal=state.totalGold();
                for(int i=0;i<PREFIX;i++)helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,steps.get(i)),"Declared paid prefix uses only the original native block writer");
                company=state.business(source.id());
                field(project,"cursor",PREFIX);field(project,"escrow",project.escrow()-PREFIX);field(company,"cash",company.cash()+PREFIX);
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                helper.assertTrue(stock!=null&&stock.isEmpty(),"The declared initial source contains no hidden component materials");
                stock.setItem(0,new ItemStack(Items.SMOOTH_QUARTZ_SLAB,19));var carried=stock.removeItem(0,19);stock.setChanged();
                helper.assertTrue(carried.getCount()==19&&stock.isEmpty(),"Nineteen declared slabs enter unpaid custody once from actual native source stock");
                field(project,"cargoItem",BuiltInRegistries.ITEM.getKey(carried.getItem()).toString());field(project,"cargoCount",19);
                field(worker,"location",project.anchor());field(worker,"destination","");
                helper.assertTrue(state.totalGold()==fundedTotal,"The explicit paid prefix transfers existing escrow into supplier cash without minting money");
                stance=CityDevelopment.class.getDeclaredMethod("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);stance.setAccessible(true);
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
            NativeFixtureReadiness.run(helper,"development_route_diagnostic",()->NativeFixtureReadiness.ready(level,readiness,target.groundY()+1),200,
                    ()->{try{step();}catch(Exception failure){throw new IllegalStateException(failure);}},this::close,this::diagnostics);
        }
        private void step()throws Exception{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);helper.assertTrue(body!=null,"The original identity receives one ordinary native body");
                body.setUUID(worker.id());body.setPersistenceRequired();
                var box=target.footprint();
                initial=new Vec3(box.minX()+4.1093256054,target.groundY()+1,box.minZ()+9.6273475725);
                body.setPos(initial);body.setYRot(79.499954F);
                helper.assertTrue(level.addFreshEntity(body),"Only initial setup places the untagged diagnostic body at the preserved local pose");
                return;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity()
                    &&level.getEntity(worker.id())==body,"Native physics establishes a real grounded diagnostic pose");
            if(!body.onGround())return;
            Vec3 queryPosition=body.position();
            var existing=body.getNavigation().getPath();
            helper.assertTrue(existing==null||existing.isDone(),"No preinstalled native route obscures the original candidate queries");
            report.put("schema",1);report.put("scope","Diagnostic only: authored prefix178 and finite unpaid cargo19; no journey progress or chained route claim");
            report.put("tick",level.getGameTime());report.put("initial_position",vector(initial));report.put("query_position",vector(queryPosition));
            report.put("native_grounded",body.onGround());report.put("worker",worker.id());report.put("cursor",project.cursor());
            report.put("cargo",cargoCount());report.put("escrow",project.escrow());report.put("work_target",position(point));
            report.put("body_work_distance_squared",body.distanceToSqr(Vec3.atCenterOf(point)));
            report.put("actually_attended",present.invoke(null,level,body,point));
            var selected=(BlockPos)stance.invoke(null,level,body,target,point);
            report.put("production_selected_stance",selected==null?null:position(selected));
            var candidates=new ArrayList<BlockPos>();
            for(int rise=0;rise>=-5;rise--)for(int dz=-4;dz<=4;dz++)for(int dx=-4;dx<=4;dx++){
                if(dx==0&&dz==0)continue;
                var at=point.offset(dx,rise,dz);
                if(!target.footprint().contains(at.getX(),at.getZ())||!(Boolean)safe.invoke(null,level,at,body)
                        ||Vec3.atBottomCenterOf(at).distanceToSqr(Vec3.atCenterOf(point))>36
                        ||body.distanceToSqr(Vec3.atBottomCenterOf(at))<=.25*.25)continue;
                var eye=Vec3.atBottomCenterOf(at).add(0,body.getEyeHeight(),0);
                var hit=level.clip(new ClipContext(eye,Vec3.atCenterOf(point),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
                if(hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(point))continue;
                candidates.add(at);
            }
            helper.assertTrue(candidates.size()<=486,"The diagnostic retains the original bounded candidate volume");
            candidates.sort(Comparator.comparingDouble(at->body.distanceToSqr(Vec3.atBottomCenterOf(at))));
            var candidateRows=new ArrayList<Map<String,Object>>();
            for(var at:candidates)candidateRows.add(query("work_stance",at));
            report.put("candidate_paths",candidateRows);
            var box=target.footprint();int y=target.groundY()+1;
            var approaches=List.of(new BlockPos(box.minX()+4,y,box.minZ()+10),new BlockPos(box.minX()+6,y,box.minZ()+10),
                    new BlockPos(box.minX()+10,y,box.minZ()+8),new BlockPos(box.minX()+11,y,box.minZ()+8));
            var approachRows=new ArrayList<Map<String,Object>>();for(var at:approaches)approachRows.add(query("independent_original_floor_endpoint",at));
            report.put("independent_approach_paths",approachRows);
            report.put("approach_query_origin","Every native endpoint query uses the same actual body pose; no path from a hypothetical relocated body is asserted");
            helper.assertTrue(body.position().equals(queryPosition)&&fixture.state.totalGold()==money&&project.cursor()==PREFIX
                    &&project.escrow()==escrow&&cargoCount()==19&&stock.isEmpty()
                    &&company.cash()+company.totalWages()+stockValue()==supplierValue,
                    "Diagnostic queries do not move the body, mutate material custody, pay labor or claim construction progress");
            helper.assertTrue(!InfrastructureServer.isReady(level,target.id())&&fixture.state.business(target.id())==null,
                    "Diagnostic success cannot commission or open the unfinished shop");
            report.put("status","diagnostic_recorded");report.put("gameplay_progress",false);
            var path=level.getServer().getWorldPath(LevelResource.ROOT).resolve("development-journey-evidence/upper-trim-route-diagnostic.json");
            Files.createDirectories(path.getParent());helper.assertTrue(!Files.exists(path),"A new diagnostic preserves any prior receipt");
            var encoded=new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n";
            helper.assertTrue(encoded.length()<=8*1024*1024,"The bounded native route receipt remains within its declared output limit");
            Files.writeString(path,encoded);
            close();helper.succeed();
        }
        private Map<String,Object> query(String purpose,BlockPos endpoint)throws Exception{
            var row=new LinkedHashMap<String,Object>();row.put("purpose",purpose);row.put("endpoint",position(endpoint));
            row.put("endpoint_safe",safe.invoke(null,level,endpoint,body));
            var path=body.getNavigation().createPath(endpoint,0);row.put("path_present",path!=null);
            if(path==null)return row;
            helper.assertTrue(path.getNodeCount()<=512,"Each observed native path has bounded retained nodes");
            row.put("target",position(path.getTarget()));row.put("end",path.getEndNode()==null?null:position(path.getEndNode().asBlockPos()));
            row.put("can_reach",path.canReach());row.put("exact",path.canReach()&&path.getTarget().equals(endpoint)
                    &&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(endpoint));
            row.put("next_index",path.getNextNodeIndex());row.put("node_count",path.getNodeCount());
            var nodes=new ArrayList<Map<String,Object>>();Map<String,Object> firstFailure=null;
            for(int i=0;i<path.getNodeCount();i++){
                var node=path.getNode(i);var at=node.asBlockPos();var detail=new LinkedHashMap<String,Object>();
                detail.put("index",i);detail.put("position",position(at));detail.put("type",node.type.toString());
                boolean supported=(Boolean)safe.invoke(null,level,at,body);detail.put("supported_clear_body",supported);nodes.add(detail);
                if(i>=Math.max(0,path.getNextNodeIndex()-1)&&!supported&&firstFailure==null){
                    firstFailure=new LinkedHashMap<>(detail);var below=at.below();
                    boolean loaded=level.hasChunkAt(at)&&level.hasChunkAt(at.above())&&level.hasChunkAt(below);firstFailure.put("loaded",loaded);
                    if(loaded){
                        firstFailure.put("feet_state",level.getBlockState(at).toString());firstFailure.put("support_state",level.getBlockState(below).toString());
                        firstFailure.put("sturdy_support",level.getBlockState(below).isFaceSturdy(level,below,Direction.UP));
                        var bounds=new net.minecraft.world.phys.AABB(at.getX()+.2,at.getY(),at.getZ()+.2,at.getX()+.8,at.getY()+1.95,at.getZ()+.8);
                        firstFailure.put("collision_clear",level.noCollision(body,bounds));firstFailure.put("liquid",level.containsAnyLiquid(bounds));
                        firstFailure.put("living_body_count",level.getEntities(body,bounds,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).size());
                    }
                }
            }
            row.put("nodes",nodes);row.put("first_unsupported_node",firstFailure);row.put("all_active_nodes_supported",firstFailure==null);
            return row;
        }
        private static List<Integer> position(BlockPos at){return List.of(at.getX(),at.getY(),at.getZ());}
        private static List<Double> vector(Vec3 at){return List.of(at.x,at.y,at.z);}
        private int cargoCount()throws ReflectiveOperationException{
            var field=project.getClass().getDeclaredField("cargoCount");field.setAccessible(true);return field.getInt(project);
        }
        private long stockValue(){
            return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();
        }
        private String diagnostics(){
            return NativeFixtureReadiness.describe(level,readiness,target.groundY()+1,setupStarted)
                    +"/cursor="+project.cursor()+"/target="+point+"/body="+(body==null?"absent":body.position())
                    +"/onGround="+(body==null?"unknown":body.onGround())+"/recordedCandidatePaths="+report.get("candidate_paths");
        }
        @Override public void close(){
            if(closed)return;closed=true;if(body!=null)body.discard();
            for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
            if(observer!=null)observer.close();fixture.close();
        }
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z,Direction facing,String policy){
        var box=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,box,80,facing,policy,InfrastructurePlan.rooms(kind,box,80));
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
}
