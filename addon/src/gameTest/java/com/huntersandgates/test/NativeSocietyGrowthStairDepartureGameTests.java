package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The original annex's declared finite paid prefix and captured stair-edge
 * pose isolate work-route descent. Only initial publication places the body;
 * the existing work navigation owner runs at its ordinary ten-tick cadence.
 * This component proves physical work attendance, not automatic reservation,
 * new paid construction or a completed journey. Those remain separate tests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGrowthStairDepartureGameTests {
    private NativeSocietyGrowthStairDepartureGameTests(){}

    @GameTest(template="empty",batch="huntersgates_growth_stair_departure",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+601)
    public static void capturedAnnexStairEdgeReachesOriginalWorkByNativeDescent(GameTestHelper helper)throws Exception{
        new Departure(helper).start();
    }

    private static final class Departure implements AutoCloseable {
        static final int PREFIX=347,BUDGET=600;
        final GameTestHelper h;
        final NativeSocietyGrowthAdmissionGameTests.Fixture f;
        final ServerLevel level;
        final InfrastructurePlan.Facility target,source;
        final CityLifeState.Civilian worker;
        final CityLifeState.DevelopmentProject project;
        final CityLifeState.Business company;
        final BarrelBlockEntity stock;
        final List<DevelopmentBlueprint.Step> steps;
        final DevelopmentBlueprint.Step next;
        final Method navigate,stance,candidates,supported,present,contact,safe;
        final Set<Long> chunks=new LinkedHashSet<>(),forced=new LinkedHashSet<>();
        final Map<String,Object> queries=new LinkedHashMap<>();
        final List<Map<String,Object>> early=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final long setupStarted=System.nanoTime(),money,inflow,outflow,escrow,supplierValue;
        TestHunters observer;
        Villager body;
        Vec3 initial,previous;
        long started=-1,nextNavigationTick=-1;
        boolean closed,probed,passed,landed,sawFloorPath;
        double walked,largestStep;

        @SuppressWarnings("unchecked") Departure(GameTestHelper helper)throws Exception{
            h=helper;f=new NativeSocietyGrowthAdmissionGameTests.Fixture(h,-19,true);level=f.level;
            try{
                target=f.proposal.facility();source=f.plan.facility(f.proposal.anchor()).orElseThrow();f.state.density(0);
                String residence="f/"+source.countryId()+"/"+source.cityId()+"/apartment/0";
                h.assertTrue(f.state.registerFacility(residence,"APARTMENT",source.countryId(),source.cityId(),"Declared original resident fixture"),
                        "The existing baseline household enrollment supplies the original component worker");
                for(var citizen:f.state.civilians())field(citizen,"routine",CityLifeState.Routine.SHELTERED);
                worker=f.state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
                h.assertTrue(f.state.employ(worker.id(),source.id()),"Only original public workshop employment supplies the engineer identity");
                field(worker,"location",source.id());field(worker,"destination","");
                h.assertTrue(InfrastructureServer.reserveLoaded(level,f.proposal).filter(f.proposal::equals).isPresent(),
                        "Original native road proof and clear land admit the exact declared annex before its paid prefix");
                steps=DevelopmentBlueprint.steps(target);next=steps.get(PREFIX);
                var box=target.footprint();
                h.assertTrue(steps.size()==651&&next.item()==Items.LIGHT_BLUE_STAINED_GLASS
                                &&next.position().equals(new BlockPos(box.minX()+2,target.groundY()+2,box.minZ()+11)),
                        "The component retains the original west-facing annex step347 and its actual next glass cell");
                var constructor=CityLifeState.DevelopmentProject.class.getDeclaredConstructor(String.class,String.class,String.class,long.class,long.class,int.class,UUID.class,String.class);
                constructor.setAccessible(true);
                project=constructor.newInstance(target.id(),source.id(),source.id(),128L,CityLifeService.cycle(level.getServer()),steps.size(),null,f.proposal.fingerprint());
                var add=CityLifeState.class.getDeclaredMethod("addDevelopment",CityLifeState.DevelopmentProject.class);add.setAccessible(true);
                long before=f.state.totalGold();var funds=(Map<Integer,Long>)value(f.state,"publicFunds");
                h.assertTrue(f.state.publicBalance(source.countryId())>=project.escrow()+100&&(Boolean)add.invoke(f.state,project),
                        "The explicit paid-prefix component holds its existing public commitment in the original project owner");
                funds.put(source.countryId(),f.state.publicBalance(source.countryId())-project.escrow());field(project,"worker",worker.id());
                company=f.state.business(source.id());stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                h.assertTrue(stock!=null&&stock.isEmpty(),"The original native source begins without hidden construction inputs");
                var bill=new LinkedHashMap<Item,Integer>();for(int i=0;i<PREFIX;i++)bill.merge(steps.get(i).item(),1,Integer::sum);
                bill.merge(Items.LIGHT_BLUE_STAINED_GLASS,2,Integer::sum);int slot=0;
                for(var entry:bill.entrySet())for(int left=entry.getValue();left>0;){int amount=Math.min(left,entry.getKey().getDefaultMaxStackSize());
                    h.assertTrue(slot<stock.getContainerSize(),"Only the finite original prefix and two retained inputs enter native source slots");
                    stock.setItem(slot++,new ItemStack(entry.getKey(),amount));left-=amount;}
                for(int i=0;i<PREFIX;i++){
                    var step=steps.get(i);
                    h.assertTrue(removeOne(step.item()).getCount()==1&&InfrastructureGeneration.placeDevelopmentStep(level,target,step),
                            "Each declared paid-prefix cell consumes one finite native item through the original writer");
                    field(project,"cursor",i+1);field(project,"escrow",project.escrow()-1);field(company,"cash",company.cash()+1);
                }
                h.assertTrue(removeOne(Items.LIGHT_BLUE_STAINED_GLASS).getCount()==1&&removeOne(Items.LIGHT_BLUE_STAINED_GLASS).getCount()==1&&stock.isEmpty(),
                        "Exactly two original remaining glass items transfer once into retained project custody");
                field(project,"cargoItem","minecraft:light_blue_stained_glass");field(project,"cargoCount",2);stock.setChanged();
                h.assertTrue(f.state.totalGold()==before&&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                        "The intact347-step prefix and retained inputs conserve the original public and supplier accounts");
                h.assertTrue(CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development(target.id()).cursor()==PREFIX,
                        "The original strict city codec accepts the exact declared project and retained custody");
                navigate=method("navigate",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,Object.class,DevelopmentBlueprint.Step.class);
                stance=method("workStance",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,DevelopmentBlueprint.Step.class);
                candidates=method("workCandidates",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class,boolean.class,DevelopmentBlueprint.Step.class);
                supported=method("supportedPath",ServerLevel.class,Villager.class,Path.class);
                present=method("present",ServerLevel.class,Villager.class,BlockPos.class);contact=method("actualFootContact",ServerLevel.class,Villager.class);
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
                for(var at:f.blocks.keySet())retain(at.getX()>>4,at.getZ()>>4);
                for(int x=(box.minX()>>4)-1;x<=(box.maxX()>>4)+1;x++)for(int z=(box.minZ()>>4)-1;z<=(box.maxZ()>>4)+1;z++)retain(x,z);
                observer=TestHunters.unawakened(h);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().relative(target.facing(),4).below()));level.addNewPlayer(observer.player);
                money=f.state.totalGold();inflow=f.state.externalInflow();outflow=f.state.externalOutflow();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();
            }catch(Exception|Error failure){close();throw failure;}
        }
        void retain(int x,int z){long key=ChunkPos.asLong(x,z);if(!chunks.add(key))return;level.getChunk(x,z);
            if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}}
        void start(){NativeFixtureReadiness.run(h,"growth_stair_departure",()->NativeFixtureReadiness.ready(level,chunks,target.groundY()+1),BUDGET,
                ()->{try{step();}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}},this::close,this::diagnostic);}

        void step()throws ReflectiveOperationException{
            if(closed)return;
            if(body==null){
                body=EntityType.VILLAGER.create(level);h.assertTrue(body!=null,"One ordinary native body represents the original worker");
                body.setUUID(worker.id());body.setPersistenceRequired();
                var box=target.footprint();initial=new Vec3(box.minX()+9.220880193003,target.groundY()+1.5,box.minZ()+10.288328459723);
                body.setPos(initial);previous=initial;started=level.getGameTime();
                h.assertTrue(level.addFreshEntity(body),"Only initial publication places the body at the recorded annex stair-edge pose");
                observe("initial_publication");return;
            }
            observe("native_tick");
            h.assertTrue(level.getEntity(worker.id())==body&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&!body.isNoAi()&&!body.isNoGravity(),
                    "The same original body retains ordinary native AI, gravity and identity throughout descent");
            double delta=body.position().distanceTo(previous);previous=body.position();walked+=delta;largestStep=Math.max(largestStep,delta);
            h.assertTrue(delta<=1.5&&body.getY()>=target.groundY()+1-.001&&body.getY()<=initial.y+.001,
                    "Every later position is bounded native descent and walking above the unchanged original floor");
            h.assertTrue(project.cursor()==PREFIX&&project.escrow()==escrow&&worker.id().equals(project.worker())&&cargo()==2
                            &&"minecraft:light_blue_stained_glass".equals(value(project,"cargoItem"))&&stock.isEmpty()
                            &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX),
                    "The path component neither installs a new paid cell nor consumes or duplicates the two retained glass inputs");
            h.assertTrue(f.state.totalGold()-f.state.externalInflow()+f.state.externalOutflow()==money-inflow+outflow
                            &&company.cash()+company.totalWages()+stockValue()==supplierValue,
                    "Work-route selection creates no money, supplier sale, wage or new construction payment");
            if(!probed){
                if(!body.onGround())return;
                h.assertTrue(body.position().equals(initial)&&(Boolean)contact.invoke(null,level,body)&&!(Boolean)present.invoke(null,level,body,next.position()),
                        "Actual native grounding preserves the captured fractional stair contact outside real work attendance");
                probe();
                navigate.invoke(null,level,body,target,next.position(),project,next);
                var selected=body.getNavigation().getPath();queries.put("first_installed_path",path(selected));
                h.assertTrue(body.position().equals(initial)&&selected!=null&&selected.canReach()&&selected.getEndNode()!=null
                                &&selected.getTarget().equals(selected.getEndNode().asBlockPos())
                                &&selected.getTarget().getY()==target.groundY()+1
                                &&Math.abs(selected.getTarget().getX()-body.getBlockX())<=1&&Math.abs(selected.getTarget().getZ()-body.getBlockZ())<=1
                                &&(Boolean)supported.invoke(null,level,body,selected),
                        "The unchanged captured pose selects an actual supported adjacent floor route before any physical departure");
                probed=true;nextNavigationTick=level.getGameTime()+10;
            }
            var path=body.getNavigation().getPath();
            if(path!=null&&path.canReach()&&path.getEndNode()!=null&&path.getEndNode().asBlockPos().equals(path.getTarget())
                    &&path.getTarget().getY()==target.groundY()+1)sawFloorPath=true;
            if(body.onGround()&&Math.abs(body.getY()-(target.groundY()+1))<.01&&(Boolean)contact.invoke(null,level,body))landed=true;
            if(landed&&(Boolean)present.invoke(null,level,body,next.position())){
                h.assertTrue(sawFloorPath&&walked>1&&level.getGameTime()>started
                                &&next.cells().stream().noneMatch(cell->body.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(cell.position()))),
                        "An exact native floor route physically descends and reaches clear six-block line-of-sight attendance at the original next work cell");
                passed=true;observe("actual_work_attendance");close();h.succeed();return;
            }
            // This is the same cadence used by CityLifeService.tickPhysical.
            // No path nodes, body positions, AI memories or clocks are written.
            if(level.getGameTime()>=nextNavigationTick){navigate.invoke(null,level,body,target,next.position(),project,next);nextNavigationTick=level.getGameTime()+10;}
        }

        @SuppressWarnings("unchecked") void probe()throws ReflectiveOperationException{
            var position=body.position();var active=body.getNavigation().getPath();long tick=level.getGameTime();
            var stair=new BlockPos(target.footprint().minX()+9,target.groundY()+1,target.footprint().minZ()+9);
            h.assertTrue(level.getBlockState(stair).is(Blocks.SMOOTH_QUARTZ_STAIRS)&&active==null,
                    "The exact paid original stair and an unselected native route establish the recorded starting boundary");
            queries.put("tick",tick);queries.put("position",vector(position));queries.put("grounded",body.onGround());queries.put("actual_contact",contact.invoke(null,level,body));
            queries.put("floor_y",target.groundY()+1);queries.put("target",next.position().toShortString());queries.put("stair",Map.of("position",stair.toShortString(),"state",level.getBlockState(stair).toString()));
            queries.put("distance_squared",body.distanceToSqr(Vec3.atCenterOf(next.position())));queries.put("actual_attendance",present.invoke(null,level,body,next.position()));
            var direct=(BlockPos)stance.invoke(null,level,body,target,next.position(),next);queries.put("direct_stance",direct==null?null:direct.toShortString());
            var goals=(List<BlockPos>)candidates.invoke(null,level,body,target,next.position(),false,next);
            queries.put("work_stance_count",goals.size());queries.put("work_stance_samples_omitted",Math.max(0,goals.size()-8));
            var paths=new ArrayList<Map<String,Object>>();for(var goal:goals.stream().limit(8).toList())paths.add(query("direct_work_stance",goal));
            for(int z=-1;z<=1;z++)for(int x=-1;x<=1;x++)if(x!=0||z!=0)
                paths.add(query("adjacent_original_floor",new BlockPos(body.getBlockX()+x,target.groundY()+1,body.getBlockZ()+z)));
            queries.put("native_endpoint_queries",paths);queries.put("cached_target_after",String.valueOf(body.getNavigation().getTargetPos()));
            h.assertTrue(body.position().equals(position)&&level.getGameTime()==tick&&body.getNavigation().getPath()==active&&project.cursor()==PREFIX&&cargo()==2,
                    "Bounded native queries may update target caching but never install a route, move the body or settle retained work");
            h.assertTrue(direct==null,"The captured pose actually rejects direct work stances before the native floor-departure fallback is exercised");
        }
        Map<String,Object> query(String purpose,BlockPos destination)throws ReflectiveOperationException{
            var row=new LinkedHashMap<String,Object>();row.put("purpose",purpose);row.put("endpoint",destination.toShortString());row.put("endpoint_safe",safe.invoke(null,level,destination,body));
            var path=body.getNavigation().createPath(destination,0);row.put("path",path(path));
            if(path!=null){row.put("supported",supported.invoke(null,level,body,path));var admission=new ArrayList<Map<String,Object>>();
                for(int i=0;i<Math.min(16,path.getNodeCount());i++){var node=path.getNode(i).asBlockPos();admission.add(Map.of("index",i,"position",node.toShortString(),"safe",safe.invoke(null,level,node,body)));}
                row.put("native_node_admission",admission);}
            return row;
        }
        void observe(String stage){if(body==null)return;var move=body.getMoveControl();var row=new LinkedHashMap<String,Object>();
            row.put("stage",stage);row.put("tick",level.getGameTime());row.put("entity_tick",body.tickCount);row.put("position",vector(body.position()));row.put("velocity",vector(body.getDeltaMovement()));
            row.put("grounded",body.onGround());row.put("path",path(body.getNavigation().getPath()));row.put("move_wanted",move.hasWanted());row.put("move_target",List.of(move.getWantedX(),move.getWantedY(),move.getWantedZ()));
            if(early.size()<32)early.add(row);tail.addLast(row);while(tail.size()>64)tail.removeFirst();}
        ItemStack removeOne(Item item){for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(item))return stock.removeItem(i,1);return ItemStack.EMPTY;}
        int cargo()throws ReflectiveOperationException{return ((Number)value(project,"cargoCount")).intValue();}
        long stockValue(){return company.stock().entrySet().stream().mapToLong(e->e.getKey().supplierPrice()*e.getValue()).sum();}
        String diagnostic(){return NativeFixtureReadiness.describe(level,chunks,target==null?73:target.groundY()+1,setupStarted)+"/body="+(body==null?"none":body.position())+"/walked="+walked+"/landed="+landed+"/floor_path="+sawFloorPath;}
        @Override public void close(){
            if(closed)return;closed=true;var failures=new ArrayList<Throwable>();
            try{
                var receipt=new LinkedHashMap<String,Object>();receipt.put("schema",1);receipt.put("passed",passed);
                receipt.put("scope","Declared original347-step finite paid annex prefix and captured stair-edge pose. Native work-route descent and real attendance only; no new paid construction or full journey acceptance.");
                receipt.put("original_failure_sha256","fa6b839ec5349d92c980f4c09af755475f5ea028895a519dbada8e4b33200b53");
                receipt.put("budget",BUDGET);receipt.put("initial_queries",queries);receipt.put("early",early);receipt.put("last",List.copyOf(tail));receipt.put("walked",walked);receipt.put("largest_step",largestStep);receipt.put("diagnostic",diagnostic());
                var file=level.getServer().getWorldPath(LevelResource.ROOT).resolve("growth-journey-evidence/stair-edge-work-descent.json");
                Files.createDirectories(file.getParent());Files.writeString(file,new GsonBuilder().setPrettyPrinting().create().toJson(receipt));
            }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not retain the native growth stair-departure receipt",failure);if(passed)failures.add(failure);}
            var cleanup=new ArrayList<Runnable>();if(body!=null)cleanup.add(body::discard);if(observer!=null)cleanup.add(observer::close);cleanup.add(f::close);
            for(long key:forced){var chunk=new ChunkPos(key);cleanup.add(()->level.setChunkForced(chunk.x,chunk.z,false));}
            for(var action:cleanup)try{action.run();}catch(Exception|Error failure){failures.add(failure);}
            if(!failures.isEmpty()){var failure=new IllegalStateException("Native growth stair-departure evidence or cleanup failed");failures.forEach(failure::addSuppressed);throw failure;}
        }
    }
    private static Method method(String name,Class<?>...types)throws ReflectiveOperationException{var method=CityDevelopment.class.getDeclaredMethod(name,types);method.setAccessible(true);return method;}
    private static Object value(Object target,String name)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
    private static List<Double> vector(Vec3 position){return List.of(position.x,position.y,position.z);}
    private static Map<String,Object> path(Path path){if(path==null)return Map.of("present",false);var row=new LinkedHashMap<String,Object>();
        row.put("present",true);row.put("target",path.getTarget().toShortString());row.put("end",path.getEndNode()==null?null:path.getEndNode().asBlockPos().toShortString());row.put("reachable",path.canReach());row.put("done",path.isDone());row.put("index",path.getNextNodeIndex());row.put("count",path.getNodeCount());
        var nodes=new ArrayList<String>();for(int i=0;i<Math.min(16,path.getNodeCount());i++)nodes.add(path.getNode(i).asBlockPos().toShortString());row.put("nodes",nodes);row.put("omitted_nodes",Math.max(0,path.getNodeCount()-16));return row;}
}
