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
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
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
        final Method navigate,stance,candidates,supported,present,contact,safe,startDeparture,retireStart;
        final Set<Long> chunks=new LinkedHashSet<>(),forced=new LinkedHashSet<>();
        final Map<String,Object> queries=new LinkedHashMap<>();
        final List<Map<String,Object>> early=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        final long setupStarted=System.nanoTime(),money,inflow,outflow,escrow,supplierValue;
        TestHunters observer;
        MovementControls movementControls;
        Villager body;
        Path firstSupportedProbe;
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
                startDeparture=method("roundedStartDepartureClear",ServerLevel.class,Villager.class,Path.class);
                retireStart=method("retireOccupiedRoundedStart",ServerLevel.class,Villager.class,Path.class);
                present=method("present",ServerLevel.class,Villager.class,BlockPos.class);contact=method("actualFootContact",ServerLevel.class,Villager.class);
                safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
                for(var at:f.blocks.keySet())retain(at.getX()>>4,at.getZ()>>4);
                for(int x=(box.minX()>>4)-1;x<=(box.maxX()>>4)+1;x++)for(int z=(box.minZ()>>4)-1;z<=(box.maxZ()>>4)+1;z++)retain(x,z);
                observer=TestHunters.unawakened(h);observer.player.setPos(Vec3.atBottomCenterOf(target.entrance().relative(target.facing(),4).below()));level.addNewPlayer(observer.player);
                money=f.state.totalGold();inflow=f.state.externalInflow();outflow=f.state.externalOutflow();escrow=project.escrow();supplierValue=company.cash()+company.totalWages()+stockValue();
                movementControls=new MovementControls(this);
            }catch(Exception|Error failure){close();throw failure;}
        }
        void retain(int x,int z){long key=ChunkPos.asLong(x,z);if(!chunks.add(key))return;level.getChunk(x,z);
            if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}}
        void start(){NativeFixtureReadiness.run(h,"growth_stair_departure",()->NativeFixtureReadiness.ready(level,chunks,target.groundY()+1)&&movementControls.ready(),BUDGET,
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
                queries.put("occupied_start_retirement",Map.of(
                        "scope","Explicit construction-owner retirement of the already occupied rounded anchor; not automatic native retirement or floor arrival",
                        "native_query_index",firstSupportedProbe.getNextNodeIndex(),"installed_index",selected==null?-1:selected.getNextNodeIndex(),
                        "original_anchor_preserved",selected!=null&&selected.getNodeCount()>0
                                &&selected.getNode(0).asBlockPos().equals(firstSupportedProbe.getNode(0).asBlockPos())));
                h.assertTrue(body.position().equals(initial)&&selected!=null&&selected.canReach()&&selected.getEndNode()!=null
                                &&selected.getTarget().equals(selected.getEndNode().asBlockPos())
                                &&selected.getTarget().getY()==target.groundY()+1
                                &&selected.getNodeCount()>=2&&selected.getNextNodeIndex()==1&&!selected.isDone()
                                &&selected.getNode(0).asBlockPos().equals(firstSupportedProbe.getNode(0).asBlockPos())
                                &&selected.getNode(0).y==(int)Math.ceil(body.getY())
                                &&selected.getNode(1).y==target.groundY()+1
                                &&!(Boolean)safe.invoke(null,level,selected.getNode(0).asBlockPos(),body)
                                &&(Boolean)supported.invoke(null,level,body,selected),
                        "The unchanged captured pose retains the exact native route and rounded anchor while its owner selects the unfinished lower node for physical departure");
                h.assertTrue(!(Boolean)retireStart.invoke(null,level,body,selected)&&selected.getNextNodeIndex()==1&&!selected.isDone(),
                        "Replaying occupied-anchor preparation cannot retire the next native floor node or fabricate arrival");
                queries.put("already_retired_anchor_replay_rejected",true);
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
            // No node coordinates, body positions, AI memories or clocks are written.
            if(level.getGameTime()>=nextNavigationTick){navigate.invoke(null,level,body,target,next.position(),project,next);nextNavigationTick=level.getGameTime()+10;}
        }

        @SuppressWarnings("unchecked") void probe()throws ReflectiveOperationException{
            var position=body.position();var active=body.getNavigation().getPath();long tick=level.getGameTime();
            var stair=new BlockPos(target.footprint().minX()+9,target.groundY()+1,target.footprint().minZ()+9);
            h.assertTrue(level.getBlockState(stair).is(Blocks.SMOOTH_QUARTZ_STAIRS)&&active==null,
                    "The exact paid original stair and an unselected native route establish the recorded starting boundary");
            queries.put("tick",tick);queries.put("position",vector(position));queries.put("grounded",body.onGround());queries.put("actual_contact",contact.invoke(null,level,body));
            queries.put("body_width",body.getBbWidth());queries.put("max_up_step",body.maxUpStep());
            queries.put("floor_y",target.groundY()+1);queries.put("target",next.position().toShortString());queries.put("stair",Map.of("position",stair.toShortString(),"state",level.getBlockState(stair).toString()));
            queries.put("distance_squared",body.distanceToSqr(Vec3.atCenterOf(next.position())));queries.put("actual_attendance",present.invoke(null,level,body,next.position()));
            var direct=(BlockPos)stance.invoke(null,level,body,target,next.position(),next);queries.put("direct_stance",direct==null?null:direct.toShortString());
            var goals=(List<BlockPos>)candidates.invoke(null,level,body,target,next.position(),false,next);
            queries.put("work_stance_count",goals.size());queries.put("work_stance_samples_omitted",Math.max(0,goals.size()-8));
            var paths=new ArrayList<Map<String,Object>>();for(var goal:goals.stream().limit(8).toList())paths.add(query("direct_work_stance",goal));
            for(int z=-1;z<=1;z++)for(int x=-1;x<=1;x++)if(x!=0||z!=0)
                paths.add(query("adjacent_original_floor",new BlockPos(body.getBlockX()+x,target.groundY()+1,body.getBlockZ()+z)));
            queries.put("native_endpoint_queries",paths);queries.put("cached_target_after",String.valueOf(body.getNavigation().getTargetPos()));
            h.assertTrue(firstSupportedProbe!=null,
                    "The captured stair contact has an exact native floor route with a supported rounded origin");
            // Direct work stances may become valid once the shared occupied
            // stair origin is admitted. The physical regression does not
            // require the production owner to choose an intermediate landing.
            rejectUnsafeDepartures(firstSupportedProbe);
            h.assertTrue((Boolean)startDeparture.invoke(null,level,body,firstSupportedProbe)
                            &&!(Boolean)retireStart.invoke(null,level,body,firstSupportedProbe)&&firstSupportedProbe.getNextNodeIndex()==0,
                    "An independently clear queried route cannot retire its start until the original travel owner actually installs that same path");
            queries.put("uninstalled_native_path_retirement_rejected",true);
            h.assertTrue(body.position().equals(position)&&level.getGameTime()==tick&&body.getNavigation().getPath()==active&&project.cursor()==PREFIX&&cargo()==2,
                    "Bounded native queries may update target caching but never install a route, move the body or settle retained work");
        }
        Map<String,Object> query(String purpose,BlockPos destination)throws ReflectiveOperationException{
            var row=new LinkedHashMap<String,Object>();row.put("purpose",purpose);row.put("endpoint",destination.toShortString());row.put("endpoint_safe",safe.invoke(null,level,destination,body));
            var path=body.getNavigation().createPath(destination,0);row.put("path",path(path));
            if(path!=null){boolean admitted=(Boolean)supported.invoke(null,level,body,path);row.put("supported",admitted);
                if(firstSupportedProbe==null&&admitted&&path.canReach()&&path.getEndNode()!=null&&path.getTarget().equals(destination)
                        &&path.getEndNode().asBlockPos().equals(destination)&&destination.getY()==target.groundY()+1
                        &&path.getNodeCount()>=2&&path.getNode(0).y==(int)Math.ceil(body.getY())
                        &&!(Boolean)safe.invoke(null,level,path.getNode(0).asBlockPos(),body))firstSupportedProbe=path;
                var admission=new ArrayList<Map<String,Object>>();
                for(int i=0;i<Math.min(16,path.getNodeCount());i++){var node=path.getNode(i).asBlockPos();admission.add(Map.of("index",i,"position",node.toShortString(),"safe",safe.invoke(null,level,node,body)));}
                row.put("native_node_admission",admission);}
            return row;
        }
        void rejectUnsafeDepartures(Path path)throws ReflectiveOperationException{
            var controls=new ArrayList<String>();var first=path.getNode(0).asBlockPos();var stair=first.below();
            var original=level.getBlockState(stair);
            var actual=body.getBoundingBox();
            var currentCentered=actual.move(first.getX()+.5-body.getX(),0,first.getZ()+.5-body.getZ());
            var nativeCentered=actual.move(Vec3.atBottomCenterOf(first).subtract(body.position()));
            queries.put("origin_current_height_clear",level.noCollision(body,currentCentered));
            queries.put("origin_native_height_clear",level.noCollision(body,nativeCentered));
            h.assertTrue(original.is(Blocks.SMOOTH_QUARTZ_STAIRS)&&!level.noCollision(body,currentCentered)
                            &&level.noCollision(body,nativeCentered)&&first.getY()-body.getY()<=body.maxUpStep(),
                    "The real original stair obstructs fractional-height centering while its native rounded node is clear within the ordinary step height");
            try{
                level.setBlock(stair,Blocks.AIR.defaultBlockState(),2);
                h.assertTrue(body.onGround()&&!(Boolean)contact.invoke(null,level,body)&&!(Boolean)supported.invoke(null,level,body,path)
                                &&!(Boolean)startDeparture.invoke(null,level,body,path),
                        "A stale grounded flag cannot admit the rounded origin after its actual supporting stair is absent");
                controls.add("missing_actual_stair_contact_rejected");
            }finally{level.setBlock(stair,original,2);}
            h.assertTrue((Boolean)contact.invoke(null,level,body)&&(Boolean)supported.invoke(null,level,body,path),
                    "Restoring the exact original stair restores the same native route's contact admission");
            Villager blocker=EntityType.VILLAGER.create(level);
            h.assertTrue(blocker!=null,"One component-owned native body tests the rounded origin's real occupancy");
            try{
                blocker.setPos(Vec3.atBottomCenterOf(first));
                h.assertTrue(!blocker.getBoundingBox().intersects(body.getBoundingBox())&&level.addFreshEntity(blocker),
                        "The owned blocker occupies the nominal native origin without overlapping the actual worker");
                var centered=body.getBoundingBox().move(Vec3.atBottomCenterOf(first).subtract(body.position()));
                h.assertTrue(level.getEntities(body,centered,e->e==blocker).contains(blocker)&&!(Boolean)supported.invoke(null,level,body,path)
                                &&!(Boolean)startDeparture.invoke(null,level,body,path),
                        "An actual living body at the native-height origin rejects the departure despite unchanged actual foot contact");
                controls.add("occupied_native_height_origin_rejected");
            }finally{blocker.discard();}
            var lowerBlocker=EntityType.CHICKEN.create(level);
            h.assertTrue(lowerBlocker!=null,"One component-owned small native body tests the lower first-waypoint approach");
            try{
                lowerBlocker.setAge(-24000);lowerBlocker.setPos(first.getX()+.35,body.getY(),first.getZ()+.88);
                var obstruction=lowerBlocker.getBoundingBox();var delta=Vec3.atBottomCenterOf(path.getNode(1).asBlockPos()).subtract(body.position());
                var horizontal=actual.expandTowards(delta.x,0,delta.z);
                var descent=actual.move(delta.x,0,delta.z).expandTowards(0,delta.y,0);
                var approach=actual.expandTowards(first.getX()+.5-body.getX(),0,first.getZ()+.5-body.getZ());
                h.assertTrue(obstruction.maxY<first.getY()&&!obstruction.intersects(actual)&&!obstruction.intersects(nativeCentered)
                                &&!obstruction.intersects(horizontal)&&!obstruction.intersects(descent)&&obstruction.intersects(approach)
                                &&level.noCollision(lowerBlocker,obstruction)&&level.addFreshEntity(lowerBlocker),
                        "The small native blocker occupies only the lower approach toward the first node outside the other checked body volumes");
                h.assertTrue(level.getEntities(body,approach,e->e==lowerBlocker).contains(lowerBlocker)
                                &&!(Boolean)supported.invoke(null,level,body,path)&&!(Boolean)startDeparture.invoke(null,level,body,path),
                        "A living obstruction below the raised nominal center rejects the real first-waypoint approach");
                controls.add("occupied_lower_first_approach_rejected");
            }finally{lowerBlocker.discard();}
            var cornerBlocker=EntityType.CHICKEN.create(level);
            h.assertTrue(cornerBlocker!=null,"One component-owned native body tests the turn from the first waypoint toward the next");
            try{
                cornerBlocker.setPos(first.getX()-.3,target.groundY()+1,first.getZ()+.78);
                var obstruction=cornerBlocker.getBoundingBox();var delta=Vec3.atBottomCenterOf(path.getNode(1).asBlockPos()).subtract(body.position());
                var footing=cornerBlocker.blockPosition().below();
                var horizontal=actual.expandTowards(delta.x,0,delta.z);
                var descent=actual.move(delta.x,0,delta.z).expandTowards(0,delta.y,0);
                var approach=actual.expandTowards(first.getX()+.5-body.getX(),0,first.getZ()+.5-body.getZ());
                h.assertTrue(obstruction.minY==target.groundY()+1&&obstruction.maxY>body.getY()&&obstruction.maxY<first.getY()
                                &&!obstruction.intersects(actual)&&!obstruction.intersects(nativeCentered)&&!obstruction.intersects(approach)
                                &&!obstruction.intersects(horizontal)&&!obstruction.intersects(descent)&&obstruction.intersects(approach.minmax(horizontal))
                                &&level.getBlockState(footing).isFaceSturdy(level,footing,net.minecraft.core.Direction.UP)
                                &&level.noCollision(cornerBlocker,obstruction)&&level.addFreshEntity(cornerBlocker),
                        "The native blocker occupies the lower turn corner over the original sturdy floor outside both straight approaches and other checked volumes");
                h.assertTrue(level.getEntities(body,approach.minmax(horizontal),e->e==cornerBlocker).contains(cornerBlocker)
                                &&!(Boolean)supported.invoke(null,level,body,path)&&!(Boolean)startDeparture.invoke(null,level,body,path),
                        "A living obstruction in the first-to-next turn corner rejects the rounded stair route");
                controls.add("occupied_lower_turn_corner_rejected");
            }finally{cornerBlocker.discard();}
            var floor=path.getNode(1).asBlockPos().below();var foundation=level.getBlockState(floor);
            try{
                level.setBlock(floor,Blocks.IRON_BARS.defaultBlockState(),2);
                h.assertTrue((Boolean)contact.invoke(null,level,body)&&!(Boolean)safe.invoke(null,level,path.getNode(1).asBlockPos(),body)
                                &&!(Boolean)supported.invoke(null,level,body,path)&&!(Boolean)startDeparture.invoke(null,level,body,path),
                        "The occupied stair exception never admits a later native node on an unsupported narrow top");
                controls.add("unsafe_next_floor_support_rejected");
            }finally{level.setBlock(floor,foundation,2);}
            h.assertTrue(level.getBlockState(stair).equals(original)&&level.getBlockState(floor).equals(foundation)
                            &&InfrastructureGeneration.developmentClear(level,target,steps,PREFIX)&&(Boolean)supported.invoke(null,level,body,path)
                            &&(Boolean)startDeparture.invoke(null,level,body,path)&&path.getNextNodeIndex()==0,
                    "Every negative control restores the exact paid prefix before any native movement begins");
            queries.put("negative_controls",List.copyOf(controls));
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
            var cleanup=new ArrayList<Runnable>();if(movementControls!=null)cleanup.add(movementControls::close);
            if(body!=null)cleanup.add(body::discard);if(observer!=null)cleanup.add(observer::close);cleanup.add(f::close);
            for(long key:forced){var chunk=new ChunkPos(key);cleanup.add(()->level.setChunkForced(chunk.x,chunk.z,false));}
            for(var action:cleanup)try{action.run();}catch(Exception|Error failure){failures.add(failure);}
            if(!failures.isEmpty()){var failure=new IllegalStateException("Native growth stair-departure evidence or cleanup failed");failures.forEach(failure::addSuppressed);throw failure;}
        }
    }

    /** A distinct, temporary component body exercises native sink lifecycle
     * before the captured trajectory body exists. Its authored memories and
     * behavior state are discarded, and original logical custody is restored
     * before the independent 600-tick descent component begins. */
    private static final class MovementControls implements AutoCloseable {
        final Departure f;
        final Method physical,pre,release;
        final Object routine,position;
        final Map<String,Object> evidence=new LinkedHashMap<>();
        final List<String> checks=new ArrayList<>();
        Villager component;
        MoveToTargetSink sink;
        BlockPos foreignGoal;
        boolean complete,closed;
        MovementControls(Departure fixture)throws ReflectiveOperationException{
            f=fixture;
            physical=method("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);
            pre=method("beforeNativeTick",Entity.class);release=method("releaseNativeMovement",Entity.class);
            routine=value(f.worker,"routine");position=value(f.worker,"position");
            evidence.put("scope","Separate temporary native body and original sink lifecycle before the captured trajectory body is published; no paid work or natural journey departure claim.");
            evidence.put("checks",checks);f.queries.put("native_movement_owner_controls",evidence);
        }
        boolean ready(){
            if(complete)return true;
            try{
                if(component==null){
                    component=EntityType.VILLAGER.create(f.level);f.h.assertTrue(component!=null,"One separate component body supplies the native behavior controls");
                    component.setUUID(f.worker.id());component.setPersistenceRequired();
                    var box=f.target.footprint();BlockPos start=null;
                    for(int z=box.minZ()+2;z<box.maxZ()-1&&start==null;z++)for(int x=box.minX()+2;x<box.maxX()-1;x++){
                        var at=new BlockPos(x,f.target.groundY()+1,z);
                        if(Vec3.atBottomCenterOf(at).distanceToSqr(Vec3.atCenterOf(f.next.position()))>64
                                &&(Boolean)f.safe.invoke(null,f.level,at,component)){start=at;break;}
                    }
                    f.h.assertTrue(start!=null&&f.level.getEntity(f.worker.id())==null,
                            "The component starts once on the existing clear paid floor, outside actual work attendance and before the trajectory body exists");
                    component.setPos(Vec3.atBottomCenterOf(start));
                    f.h.assertTrue(f.level.addFreshEntity(component),"The separate component body is actually registered for native grounding");
                    evidence.put("initial_position",vector(component.position()));return false;
                }
                if(!component.onGround()||!(Boolean)f.contact.invoke(null,f.level,component))return false;
                try{run();complete=true;}finally{close();}
                f.h.assertTrue(f.level.getEntity(f.worker.id())==null,
                        "The component body and claim are removed before the independently initialized trajectory body is published");
                return true;
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        }
        void run()throws ReflectiveOperationException{
            var initial=component.position();var velocity=component.getDeltaMovement();boolean grounded=component.onGround();long tick=f.level.getGameTime();
            var brain=component.getBrain();var home=brain.getMemory(MemoryModuleType.HOME);
            var job=brain.getMemory(MemoryModuleType.JOB_SITE);var meeting=brain.getMemory(MemoryModuleType.MEETING_POINT);
            f.h.assertTrue(f.body==null&&!component.isNoAi()&&!component.isNoGravity()
                            &&f.level.getEntity(f.worker.id())==component&&!(Boolean)f.present.invoke(null,f.level,component,f.next.position()),
                    "Native lifecycle controls use their own grounded body outside work attendance, with ordinary AI and gravity");
            for(var running:brain.getRunningBehaviors())if(running instanceof MoveToTargetSink movement)movement.doStop(f.level,component,tick);
            sink=originalSink(component);
            foreignGoal=foreignEndpoint();
            brain.setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(foreignGoal,.5f,0));
            f.h.assertTrue(sink.tryStart(f.level,component,tick)&&sink.getStatus()==Behavior.Status.RUNNING
                            &&brain.getRunningBehaviors().contains(sink)&&component.getNavigation().getPath()!=null
                            &&component.getNavigation().getPath()==brain.getMemory(MemoryModuleType.PATH).orElse(null),
                    "The original native movement sink really starts and installs its declared ordinary walking path before construction admission");
            var foreign=component.getNavigation().getPath();
            field(f.worker,"routine",CityLifeState.Routine.WORKING);component.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            var approved=acquire();int index=approved.getNextNodeIndex();
            f.h.assertTrue(approved!=foreign&&!approved.sameAs(foreign),
                    "The actual construction owner independently installs a different exact supported work route");
            pre.invoke(null,component);
            f.h.assertTrue(sink.getStatus()==Behavior.Status.STOPPED&&value(sink,"path")==null
                            &&!brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)&&!brain.hasMemoryValue(MemoryModuleType.PATH)
                            &&component.getNavigation().getPath()==approved&&approved.getNextNodeIndex()==index,
                    "Pre-navigation acquisition runs original sink cleanup while retaining only the independently approved construction path and cursor");
            checks.add("running_native_sink_retired_before_navigation_with_exact_work_path_preserved");
            brain.setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(foreignGoal,.5f,0));
            f.h.assertTrue(!sink.tryStart(f.level,component,tick)&&sink.getStatus()==Behavior.Status.STOPPED
                            &&component.getNavigation().getPath()==approved&&brain.hasMemoryValue(MemoryModuleType.WALK_TARGET),
                    "An ordinary native sink cannot replace the live original construction route while its paid duty remains valid");
            checks.add("new_sink_start_yields_to_live_original_paid_duty");
            f.h.assertTrue(!CityDevelopment.ownsNativeMovement(null,component)
                            &&!CityDevelopment.preservesNativePath(null,component,component.getNavigation())
                            &&CityDevelopment.ownsNativeMovement(f.level,component),
                    "An invalid public-hook context cannot remove the legitimate server-thread construction claim");
            Villager wrong=EntityType.VILLAGER.create(f.level);
            f.h.assertTrue(wrong!=null,"A distinct unregistered native body supplies the exact-identity denial control");
            try{
                wrong.setUUID(f.worker.id());wrong.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                f.h.assertTrue(!CityDevelopment.ownsNativeMovement(f.level,wrong)
                                &&!CityDevelopment.preservesNativePath(f.level,wrong,wrong.getNavigation())
                                &&component.getNavigation().getPath()==approved,
                        "Matching UUID and tag on a different unregistered object confer no original construction ownership");
            }finally{wrong.getPersistentData().remove(CityLifeService.CIVILIAN_TAG);wrong.discard();}
            checks.add("wrong_body_and_invalid_context_cannot_inherit_or_clear_original_claim");
            denyProject("commissioned",true,"commissioned_project_releases_exact_path");
            denyProject("worker",null,"removed_assignment_releases_exact_path");
            denyProject("escrow",0L,"invalid_original_escrow_releases_exact_path");
            approved=acquire();
            brain.setMemory(MemoryModuleType.HURT_BY,f.level.damageSources().generic());
            try{
                pre.invoke(null,component);
                f.h.assertTrue(f.worker.health()>=16&&component.getHealth()>=16
                                &&!CityDevelopment.ownsNativeMovement(f.level,component)&&component.getNavigation().getPath()==null
                                &&!(Boolean)physical.invoke(null,f.level,f.f.state,f.worker,component)
                                &&component.getNavigation().getPath()==null,
                        "Native hurt memory takes priority even at healthy logical and physical health, including the construction physical owner itself");
            }finally{brain.eraseMemory(MemoryModuleType.HURT_BY);}
            checks.add("native_emergency_preempts_claim_and_physical_construction");
            approved=acquire();
            var replacement=component.getNavigation().createPath(foreignGoal,0);
            f.h.assertTrue(replacement!=null&&replacement.canReach()&&replacement.getEndNode()!=null
                            &&replacement.getTarget().equals(foreignGoal)&&replacement.getEndNode().asBlockPos().equals(foreignGoal)
                            &&!replacement.sameAs(approved)&&component.getNavigation().moveTo(replacement,.5)
                            &&component.getNavigation().getPath()==replacement,
                    "The release control installs a genuine distinct native replacement path, without changing path nodes or body position");
            field(f.project,"worker",null);
            try{
                pre.invoke(null,component);
                f.h.assertTrue(!CityDevelopment.ownsNativeMovement(f.level,component)&&component.getNavigation().getPath()==replacement,
                        "Invalidating the old paid duty removes its claim but does not stop a different owner's replacement path");
                brain.setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(foreignGoal,.5f,0));
                f.h.assertTrue(sink.tryStart(f.level,component,tick)&&sink.getStatus()==Behavior.Status.RUNNING,
                        "After release the original native sink can start again with its ordinary memory and reachability rules");
                sink.doStop(f.level,component,tick);
                f.h.assertTrue(component.getNavigation().getPath()==null&&value(sink,"path")==null
                                &&!brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)&&!brain.hasMemoryValue(MemoryModuleType.PATH),
                        "Unowned native sink retirement retains its original navigation and memory cleanup");
            }finally{field(f.project,"worker",f.worker.id());}
            checks.add("foreign_replacement_survives_release_and_normal_native_sink_cleanup_resumes");
            acquire();release.invoke(null,component);
            f.h.assertTrue(!((Map<?,?>)staticValue(CityDevelopment.class,"NATIVE_MOVEMENT")).containsKey(component)
                            &&component.getNavigation().getPath()==null,
                    "Explicit entity release removes the transient weak claim and its exact recorded route");
            checks.add("entity_release_removes_exact_transient_claim");
            f.h.assertTrue(f.level.getGameTime()==tick&&component.position().equals(initial)&&component.getDeltaMovement().equals(velocity)
                            &&component.onGround()==grounded&&!component.isNoAi()&&!component.isNoGravity()
                            &&brain.getMemory(MemoryModuleType.HOME).equals(home)&&brain.getMemory(MemoryModuleType.JOB_SITE).equals(job)
                            &&brain.getMemory(MemoryModuleType.MEETING_POINT).equals(meeting)
                            &&f.project.cursor()==Departure.PREFIX&&f.project.escrow()==f.escrow&&f.cargo()==2
                            &&f.stock.isEmpty()&&f.company.cash()+f.company.totalWages()+f.stockValue()==f.supplierValue
                            &&f.f.state.totalGold()-f.f.state.externalInflow()+f.f.state.externalOutflow()==f.money-f.inflow+f.outflow
                            &&InfrastructureGeneration.developmentClear(f.level,f.target,f.steps,Departure.PREFIX),
                    "Synchronous lifecycle controls preserve native pose, motion, gravity, HOME/POIs, original paid cells and finite economic custody");
            evidence.put("completed_tick",tick);evidence.put("passed",true);
        }
        Path acquire()throws ReflectiveOperationException{
            f.h.assertTrue((Boolean)physical.invoke(null,f.level,f.f.state,f.worker,component)
                            &&CityDevelopment.ownsNativeMovement(f.level,component)
                            &&CityDevelopment.preservesNativePath(f.level,component,component.getNavigation()),
                    "The original physical construction owner admits the exact live project and independently supported native path");
            var path=component.getNavigation().getPath();
            f.h.assertTrue(path!=null&&!path.isDone()&&path.canReach()&&f.project.cursor()==Departure.PREFIX&&f.cargo()==2,
                    "Lifecycle admission selects real travel without paying or consuming the next original work step");
            return path;
        }
        void denyProject(String name,Object denied,String label)throws ReflectiveOperationException{
            acquire();var original=value(f.project,name);field(f.project,name,denied);
            try{
                pre.invoke(null,component);
                f.h.assertTrue(!CityDevelopment.ownsNativeMovement(f.level,component)&&component.getNavigation().getPath()==null,
                        "Changed original project authority releases the recorded route before the next native navigation tick: "+label);
            }finally{field(f.project,name,original);}
            checks.add(label);
        }
        BlockPos foreignEndpoint()throws ReflectiveOperationException{
            var box=f.target.footprint();
            for(int z=box.minZ()+1;z<box.maxZ();z++)for(int x=box.minX()+1;x<box.maxX();x++){
                var at=new BlockPos(x,f.target.groundY()+1,z);double distance=component.distanceToSqr(Vec3.atBottomCenterOf(at));
                if(distance<4||distance>25||Vec3.atBottomCenterOf(at).distanceToSqr(Vec3.atCenterOf(f.next.position()))<=36
                        ||!(Boolean)f.safe.invoke(null,f.level,at,component))continue;
                var path=component.getNavigation().createPath(at,0);
                if(path!=null&&path.canReach()&&path.getEndNode()!=null&&path.getTarget().equals(at)
                        &&path.getEndNode().asBlockPos().equals(at)&&(Boolean)f.supported.invoke(null,f.level,component,path))return at;
            }
            throw new IllegalStateException("The existing paid floor supplied no separate exact native walking endpoint for lifecycle calibration");
        }
        static MoveToTargetSink originalSink(Villager body)throws ReflectiveOperationException{
            var available=(Map<?,?>)value(body.getBrain(),"availableBehaviorsByPriority");
            for(var priority:available.values())for(var activity:((Map<?,?>)priority).values())for(var behavior:(Set<?>)activity)
                if(behavior instanceof MoveToTargetSink sink)return sink;
            throw new IllegalStateException("The ordinary native villager Brain has no original MoveToTargetSink");
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                if(component!=null){
                    component.getPersistentData().remove(CityLifeService.CIVILIAN_TAG);
                    try{
                        // Ordinary AI may acquire one of its own native POI
                        // tickets during grounding. Discard alone does not
                        // run Villager.die's releaseAllPois lifecycle.
                        component.releasePoi(MemoryModuleType.HOME);component.releasePoi(MemoryModuleType.JOB_SITE);
                        component.releasePoi(MemoryModuleType.POTENTIAL_JOB_SITE);component.releasePoi(MemoryModuleType.MEETING_POINT);
                    }finally{try{release.invoke(null,component);}finally{component.discard();}}
                }
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            finally{
                try{field(f.worker,"routine",routine);field(f.worker,"position",position);}
                catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            }
        }
        static Object staticValue(Class<?> type,String name)throws ReflectiveOperationException{var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(null);}
    }
    private static Method method(String name,Class<?>...types)throws ReflectiveOperationException{var method=CityDevelopment.class.getDeclaredMethod(name,types);method.setAccessible(true);return method;}
    private static Object value(Object target,String name)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
    private static List<Double> vector(Vec3 position){return List.of(position.x,position.y,position.z);}
    private static Map<String,Object> path(Path path){if(path==null)return Map.of("present",false);var row=new LinkedHashMap<String,Object>();
        row.put("present",true);row.put("target",path.getTarget().toShortString());row.put("end",path.getEndNode()==null?null:path.getEndNode().asBlockPos().toShortString());row.put("reachable",path.canReach());row.put("done",path.isDone());row.put("index",path.getNextNodeIndex());row.put("count",path.getNodeCount());
        var nodes=new ArrayList<String>();for(int i=0;i<Math.min(16,path.getNodeCount());i++)nodes.add(path.getNode(i).asBlockPos().toShortString());row.put("nodes",nodes);row.put("omitted_nodes",Math.max(0,path.getNodeCount()-16));return row;}
}
