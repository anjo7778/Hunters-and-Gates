package com.huntersandgates.test;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual block/collision and native pedestrian components. These constructed
 * controls do not qualify a provider lot, household, employer or city journey. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativePedestrianStairGameTests {
    private static final String LOT="native-pedestrian-control";
    private static final String ORIGINAL_FLAT_HASH="17f8afa9dee49e6bdbedd9d938dbedcd826999b50268d1b4451f50f29bf99087";
    // Tellus may place the GameTest structure outside the original endpoint
    // coordinate bounds. These separate constructed scenes use actual bounded
    // world cells, with the same owned chunk/readiness and restoration rules.
    private static final BlockPos COLUMN_ORIGIN=new BlockPos(1_496_068,200,1_496_068);
    private static final BlockPos WALK_ORIGIN=COLUMN_ORIGIN.east(32);

    @GameTest(template="empty",batch="huntersgates_native_pedestrian_columns",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+8)
    public static void nativeColumnsPreserveFlatReceiptsAndRefuseUnsupportedStairs(GameTestHelper h) {
        var scene=new Scene(h,COLUMN_ORIGIN);boolean[] finished={false};
        NativeFixtureReadiness.run(h,"native_pedestrian_columns",scene::ready,8,()->{
            if(finished[0])return;
            var at=scene.origin.offset(4,0,0);scene.clearColumn(at);
            scene.set(at,Blocks.STONE.defaultBlockState());
            var old=NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->true);
            h.assertTrue(old!=null&&old.surface16()==(at.getY()+1)*16&&old.physicalFingerprint().equals(ORIGINAL_FLAT_HASH),
                    "Original flat physical bytes match their independently fixed pre-stair receipt");
            // Both choices are individually valid: the old lower room has two
            // air cells, and a new stair stands three blocks above its floor.
            scene.set(at.above(3),straight(Direction.WEST));
            h.assertTrue(NativePedestrianColumnTestAccess.stair(scene.level,at.above(3)).isPresent(),"Upper native stair is itself valid");
            h.assertTrue(old.equals(NativePedestrianColumnTestAccess.column(scene.level,at.above(4),LOT,s->true)),
                    "An original valid lower flat column wins before every new stair candidate");
            var hashes=new HashSet<String>();
            for(var facing:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
                scene.clearColumn(at);scene.set(at,straight(facing));
                var column=NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->true);
                h.assertTrue(column!=null&&column.surface16()==(at.getY()+1)*16
                        &&WalkNodeEvaluator.getFloorLevel(scene.level,at.above())==column.y(),
                        "Canonical native stair agrees with the original pedestrian floor evaluator: "+facing);
                h.assertTrue(hashes.add(column.physicalFingerprint()),"A physical stair receipt binds its actual facing");
                h.assertTrue(column.equals(NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->true)),
                        "An unchanged native stair keeps its exact physical receipt");
                h.assertTrue(NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->false)==null,
                        "The original material gate still rejects a canonical native stair");
            }
            int refusals=0;
            for(var state:List.of(straight(Direction.WEST).setValue(StairBlock.WATERLOGGED,true),
                    straight(Direction.WEST).setValue(StairBlock.HALF,Half.TOP),
                    straight(Direction.WEST).setValue(StairBlock.SHAPE,StairsShape.INNER_LEFT),
                    straight(Direction.WEST).setValue(StairBlock.SHAPE,StairsShape.INNER_RIGHT),
                    straight(Direction.WEST).setValue(StairBlock.SHAPE,StairsShape.OUTER_LEFT),
                    straight(Direction.WEST).setValue(StairBlock.SHAPE,StairsShape.OUTER_RIGHT),
                    Blocks.CHEST.defaultBlockState(),Blocks.OAK_FENCE.defaultBlockState())){
                scene.clearColumn(at);scene.set(at,state);
                h.assertTrue(NativePedestrianColumnTestAccess.stair(scene.level,at).isEmpty()
                        &&NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->true)==null,
                        "Wet, inverted, corner, container and arbitrary partial shapes remain refused: "+state);
                refusals++;
            }
            scene.clearColumn(at);scene.set(at,Blocks.OAK_TRAPDOOR.defaultBlockState());
            h.assertTrue(NativePedestrianColumnTestAccess.stair(scene.level,at).isEmpty(),
                    "A native trapdoor never obtains the new stair classification; its original flat policy is unchanged");
            for(int obstruction:new int[]{1,2}){
                scene.clearColumn(at);scene.set(at,straight(Direction.WEST));scene.set(at.above(obstruction),Blocks.STONE.defaultBlockState());
                h.assertTrue(NativePedestrianColumnTestAccess.stair(scene.level,at).isEmpty(),"Both original air headroom cells are mandatory");
                refusals++;
            }
            scene.clearColumn(at);scene.set(at,Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.BOTTOM));
            var half=NativePedestrianColumnTestAccess.column(scene.level,at,LOT,s->true);
            h.assertTrue(half!=null&&half.surface16()==at.getY()*16+8,"The existing dry half-step fallback remains measured");
            scene.set(at,Blocks.STONE.defaultBlockState());var full=NativePedestrianColumnTestAccess.column(scene.level,at,LOT,s->true);
            h.assertTrue(full!=null&&full.surface16()==(at.getY()+1)*16,"The existing full-step fallback remains measured");
            scene.set(at,Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED,true));
            h.assertTrue(NativePedestrianColumnTestAccess.column(scene.level,at,LOT,s->true)==null,"Waterlogged flat support still refuses");
            scene.clearColumn(at);scene.set(at,Blocks.STONE.defaultBlockState());
            var clear=NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->s.is(Blocks.STONE));
            h.assertTrue(clear!=null&&clear.physicalFingerprint().equals(ORIGINAL_FLAT_HASH),
                    "Clear original full-height support retains its fixed receipt");
            scene.set(at.above(),Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,1));
            h.assertTrue(scene.level.getBlockState(at.above()).getCollisionShape(scene.level,at.above()).isEmpty()
                    &&clear.equals(NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->s.is(Blocks.STONE))),
                    "One actual collision-free snow layer preserves the same floor, height and receipt");
            h.assertTrue(NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->false)==null,
                    "Snow clearance cannot bypass the original support material predicate");
            scene.set(at.above(2),Blocks.STONE.defaultBlockState());
            h.assertTrue(NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->s.is(Blocks.STONE))==null,
                    "A solid overhead obstruction remains refused above a single snow layer");
            scene.set(at.above(2),Blocks.AIR.defaultBlockState());
            scene.set(at.above(),Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,2));
            h.assertTrue(NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->s.is(Blocks.STONE))==null,
                    "A colliding snow layer is not accepted as clear original floor space");
            scene.set(at.above(),Blocks.WATER.defaultBlockState());
            h.assertTrue(NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->s.is(Blocks.STONE))==null,
                    "Fluid above the original floor remains refused");
            scene.set(at.above(),Blocks.AIR.defaultBlockState());
            h.assertTrue(clear.equals(NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,s->s.is(Blocks.STONE))),
                    "Melting restores the original exact physical receipt");
            int standingControls=standingControls(h,scene,at);
            report(scene.level,"columns",Map.of("native_orientations",4,"unsupported_stair_cases",refusals,
                    "original_flat_fingerprint",ORIGINAL_FLAT_HASH,"original_lower_flat_choice_retained",true,
                    "half_and_full_flat_up_steps_measured",true,"waterlogged_flat_refused",true,
                    "actual_citylife_standing_controls",standingControls,
                    "collision_free_single_snow_layer_controls",true));
            finished[0]=true;h.succeed();
        },scene::close,scene::diagnostic);
    }

    @GameTest(template="empty",batch="huntersgates_native_pedestrian_walk",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+600)
    public static void sameNativeVillagerClimbsAndDescendsStairsAroundAPillar(GameTestHelper h) {
        var scene=new Scene(h,WALK_ORIGIN);scene.course();int[] leg={0},ticks={0};Vec3[] last={null};double[] distance={0},maximumStep={0};
        var ascending=new HashSet<Integer>();var descending=new HashSet<Integer>();boolean[] around={false,false},finished={false};
        var positions=new ArrayList<Map<String,Object>>();
        NativeFixtureReadiness.run(h,"native_pedestrian_stair_walk",scene::ready,600,()->{
            if(finished[0])return;
            if(scene.body==null){
                scene.publish();last[0]=scene.body.position();
                var upper=scene.origin.offset(2,3,0);
                h.assertTrue(!NativePedestrianColumnTestAccess.originalCell(scene.level,upper,scene.body)
                        &&NativePedestrianColumnTestAccess.nativeCell(scene.level,upper,scene.body),
                        "The actual CityLife target predicate accepts the canonical upper stair in this native walking course");
                return;
            }
            var body=scene.body;var p=body.position();int x=body.getBlockX()-scene.origin.getX(),z=body.getBlockZ()-scene.origin.getZ();
            h.assertTrue(body.isAlive()&&scene.level.getEntity(body.getUUID())==body&&!body.isNoAi()&&!body.isNoGravity()
                    &&!body.noPhysics&&!body.isPassenger(),"One original native villager retains ordinary identity, gravity, collision and AI");
            h.assertTrue(x>=0&&x<=7&&z>=-1&&z<=1,"The actual body cannot bypass the bounded stair corridor");
            double moved=p.distanceTo(last[0]);h.assertTrue(moved<1.5,"Native walking cannot be replaced by a relocation");
            distance[0]+=moved;maximumStep[0]=Math.max(maximumStep[0],moved);last[0]=p;
            if(x==2&&body.getY()>=scene.origin.getY()+2.5)(leg[0]==0?ascending:descending).add(2);
            if(x==3&&z!=0&&body.getY()>=scene.origin.getY()+1.5){(leg[0]==0?ascending:descending).add(3);around[leg[0]]=true;}
            if(ticks[0]++%10==0){
                var target=leg[0]==0?scene.high():scene.low();
                body.getBrain().setActiveActivityIfPossible(Activity.IDLE);
                body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(target,.65f,0));
                body.getNavigation().moveTo(target.x,target.y,target.z,.65);
                positions.add(Map.of("tick",scene.level.getGameTime(),"leg",leg[0],"position",List.of(p.x,p.y,p.z),"navigation_done",body.getNavigation().isDone()));
            }
            if(leg[0]==0&&p.distanceTo(scene.high())<.65&&body.onGround()){
                h.assertTrue(ascending.equals(Set.of(2,3))&&around[0],"The same body physically climbed both stairs around the pillar");
                leg[0]=1;body.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);body.getNavigation().stop();
            }else if(leg[0]==1&&p.distanceTo(scene.low())<.65&&body.onGround()){
                h.assertTrue(descending.equals(Set.of(2,3))&&around[1]&&distance[0]>10,
                        "The same body physically descended both stairs around the pillar without a side bypass");
                report(scene.level,"walk",Map.ofEntries(Map.entry("body",body.getUUID().toString()),Map.entry("ticks",ticks[0]),
                        Map.entry("actual_distance",distance[0]),Map.entry("maximum_step",maximumStep[0]),
                        Map.entry("ascending_stair_rows",ascending),Map.entry("descending_stair_rows",descending),
                        Map.entry("pillar_bypassed_in_both_directions",around[0]&&around[1]),Map.entry("positions",positions),
                        Map.entry("no_ai",body.isNoAi()),Map.entry("no_gravity",body.isNoGravity()),Map.entry("no_physics",body.noPhysics)));
                finished[0]=true;h.succeed();
            }
        },scene::close,()->scene.diagnostic()+" leg="+leg[0]+" ticks="+ticks[0]+" body="+(scene.body==null?"absent":scene.body.position()));
    }

    /** Authored clearance/egress component, never a generated mining receipt. */
    @GameTest(template="empty",batch="huntersgates_native_quarry_return",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+600)
    public static void sameNativeVillagerReturnsThroughSixOriginalFullBlockQuarrySteps(GameTestHelper h){
        var scene=new Scene(h,WALK_ORIGIN.offset(0,0,96));
        for(int x=-1;x<=6;x++)for(int z=-1;z<=1;z++)for(int y=-1;y<=9;y++)
            scene.set(scene.origin.offset(x,y,z),Blocks.STONE.defaultBlockState());
        for(int x=0;x<6;x++)for(int rise=0;rise<3;rise++)scene.set(scene.origin.offset(x,5-x+rise,0),Blocks.AIR.defaultBlockState());
        var mouth=Vec3.atBottomCenterOf(scene.origin.above(5));var bottom=Vec3.atBottomCenterOf(scene.origin.east(5));
        int[] leg={0},ticks={0};boolean[] finished={false};Vec3[] previous={null};double[] distance={0},maximumStep={0};
        var descending=new HashSet<Integer>();var ascending=new HashSet<Integer>();var positions=new ArrayList<Map<String,Object>>();
        NativeFixtureReadiness.run(h,"native_original_quarry_return",scene::ready,600,()->{
            if(finished[0])return;
            if(scene.body==null){scene.publish(mouth);previous[0]=scene.body.position();return;}
            var body=scene.body;var point=body.position();int x=body.getBlockX()-scene.origin.getX(),z=body.getBlockZ()-scene.origin.getZ();
            h.assertTrue(scene.level.getEntity(body.getUUID())==body&&body.isAlive()&&!body.isNoAi()&&!body.isNoGravity()
                    &&!body.noPhysics&&!body.isPassenger(),"One original native body retains identity, AI, gravity and collision in both directions");
            h.assertTrue(x>=0&&x<6&&z==0,"The actual body cannot bypass the one-column original-block cut");
            double moved=point.distanceTo(previous[0]);h.assertTrue(moved<1.5,"Native quarry walking cannot be replaced by relocation");
            distance[0]+=moved;maximumStep[0]=Math.max(maximumStep[0],moved);previous[0]=point;
            (leg[0]==0?descending:ascending).add(x);
            for(int column=0;column<6;column++)h.assertTrue(scene.level.getBlockState(scene.origin.offset(column,4-column,0)).is(Blocks.STONE),
                    "All six original full support floors remain physical and unmined");
            if(ticks[0]++%10==0){
                var target=leg[0]==0?bottom:mouth;body.getBrain().setActiveActivityIfPossible(Activity.IDLE);
                body.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(target,.65f,0));
                body.getNavigation().moveTo(target.x,target.y,target.z,.65);
                positions.add(Map.of("tick",scene.level.getGameTime(),"leg",leg[0],"position",List.of(point.x,point.y,point.z),"navigation_done",body.getNavigation().isDone()));
            }
            if(leg[0]==0&&point.distanceTo(bottom)<.65&&body.onGround()){
                h.assertTrue(descending.equals(Set.of(0,1,2,3,4,5)),"The original body physically visits every descending full-block step");
                leg[0]=1;body.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);body.getNavigation().stop();
            }else if(leg[0]==1&&point.distanceTo(mouth)<.65&&body.onGround()){
                h.assertTrue(ascending.equals(Set.of(0,1,2,3,4,5))&&distance[0]>12,"The same native body returns through every retained full support step");
                report(scene.level,"quarry-return",Map.of("body",body.getUUID().toString(),"ticks",ticks[0],"actual_distance",distance[0],
                        "maximum_step",maximumStep[0],"descending_columns",descending,"ascending_columns",ascending,"positions",positions,
                        "scope","Authored three-high original full-block cut and native return only; generated mining, employment, wages and freight remain unqualified"));
                finished[0]=true;h.succeed();
            }
        },scene::close,()->scene.diagnostic()+" leg="+leg[0]+" ticks="+ticks[0]+" body="+(scene.body==null?"absent":scene.body.position()));
    }

    /** Negative geometry component: a vertical face is not return access. */
    @GameTest(template="empty",batch="huntersgates_native_quarry_pit_refusal",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+100)
    public static void nativeVerticalQuarryPitCannotAuthorizeACompleteReturnRoute(GameTestHelper h){
        var scene=new Scene(h,WALK_ORIGIN.offset(0,0,128));boolean[] finished={false};
        for(int x=-1;x<=8;x++)for(int z=-2;z<=2;z++)for(int y=-1;y<=7;y++)
            scene.set(scene.origin.offset(x,y,z),(y<=3?Blocks.STONE:Blocks.AIR).defaultBlockState());
        for(int x=2;x<=3;x++)for(int z=0;z<=1;z++)for(int y=0;y<=3;y++)scene.set(scene.origin.offset(x,y,z),Blocks.AIR.defaultBlockState());
        var target=scene.origin.offset(6,4,0);
        NativeFixtureReadiness.run(h,"native_vertical_quarry_pit_refusal",scene::ready,100,()->{
            if(finished[0])return;
            if(scene.body==null){scene.publish(Vec3.atBottomCenterOf(scene.origin.offset(2,0,0)));return;}
            var body=scene.body;if(!body.onGround())return;
            h.assertTrue(body.isAlive()&&scene.level.getEntity(body.getUUID())==body&&!body.isNoAi()&&!body.isNoGravity()
                            &&!body.noPhysics&&!body.isPassenger()&&scene.level.getBlockState(body.blockPosition().below()).is(Blocks.STONE),
                    "The original ordinary native villager really stands on full support with normal gravity, collision and AI");
            var path=body.getNavigation().createPath(target,0);
            h.assertTrue(path==null||!path.canReach(),"A four-block vertical original pit has no complete native return path; original witness availability cannot substitute one");
            report(scene.level,"quarry-pit-refusal",Map.of("body",body.getUUID().toString(),"position",List.of(body.getX(),body.getY(),body.getZ()),
                    "target",List.of(target.getX(),target.getY(),target.getZ()),"native_path_absent",path==null,
                    "native_path_can_reach",path!=null&&path.canReach(),"ordinary_native_body_supported",true));
            finished[0]=true;h.succeed();
        },scene::close,scene::diagnostic);
    }

    /** Component only: the actual profession-bearing original villager
     * keeps vanilla locomotion while its ledger owns destination selection. */
    @GameTest(template="empty",batch="huntersgates_managed_workforce_walk",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+400)
    public static void ownedNativeWorkerWalksWithoutCompetingVanillaJobSite(GameTestHelper h){
        var scene=new Scene(h,WALK_ORIGIN.offset(0,0,32));scene.course();
        int[] ticks={0};Vec3[] previous={null};double[] distance={0},maximumStep={0};
        NativeFixtureReadiness.run(h,"managed_native_workforce_walk",scene::ready,400,()->{
            if(scene.body==null){
                scene.publish();var body=scene.body;boolean refused=false;
                try{com.huntersandgates.integration.ManagedWorkforceBrain.configure(scene.level,body);}
                catch(IllegalArgumentException expected){refused=true;}
                h.assertTrue(refused,"An ordinary unowned native villager cannot have its scheduler replaced");
                body.getPersistentData().putBoolean(com.huntersandgates.citylife.CityLifeService.CIVILIAN_TAG,true);
                body.setVillagerData(body.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.TOOLSMITH));
                body.getBrain().setMemory(MemoryModuleType.POTENTIAL_JOB_SITE,
                        net.minecraft.core.GlobalPos.of(scene.level.dimension(),BlockPos.containing(scene.low())));
                com.huntersandgates.integration.ManagedWorkforceBrain.configure(scene.level,body);
                h.assertTrue(body.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isEmpty()
                        &&body.getBrain().getMemory(MemoryModuleType.JOB_SITE).isEmpty(),
                        "The original native job seeker releases its competing POI memories");
                previous[0]=body.position();return;
            }
            var body=scene.body;var point=body.position();double moved=point.distanceTo(previous[0]);
            h.assertTrue(scene.level.getEntity(body.getUUID())==body&&body.isAlive()&&!body.isNoAi()
                    &&!body.isNoGravity()&&!body.noPhysics&&!body.isPassenger()&&moved<1.5,
                    "The same original worker retains actual AI, gravity, collision and bounded physical movement");
            distance[0]+=moved;maximumStep[0]=Math.max(maximumStep[0],moved);previous[0]=point;
            if(ticks[0]++%10==0){
                var brain=body.getBrain();com.huntersandgates.integration.ManagedWorkforceBrain.configure(scene.level,body);
                h.assertTrue(body.getBrain()==brain,"Repeated service observations preserve the same configured native Brain");
                brain.setActiveActivityIfPossible(Activity.IDLE);
                brain.setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(scene.high(),.65f,0));
                body.getNavigation().moveTo(scene.high().x,scene.high().y,scene.high().z,.65);
            }
            if(point.distanceTo(scene.high())<.65&&body.onGround()){
                h.assertTrue(distance[0]>5&&body.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isEmpty(),
                        "The profession-bearing worker actually climbs the original stair course without a competing job destination");
                report(scene.level,"managed-workforce",Map.of("body",body.getUUID().toString(),"ticks",ticks[0],
                        "actual_distance",distance[0],"maximum_step",maximumStep[0],"scope","owned native locomotion component only"));
                h.succeed();
            }
        },scene::close,scene::diagnostic);
    }

    /** The unchanged native slab stays physical support while Minecraft
     * itself turns its covered grass substrate into dirt. Component only. */
    @GameTest(template="empty",batch="huntersgates_native_plaza_ground",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+8)
    public static void nativePlazaPavingRetainsReceiptAcrossCoveredGrassDecay(GameTestHelper h){
        var scene=new Scene(h,COLUMN_ORIGIN.offset(0,0,64));boolean[] finished={false};
        NativeFixtureReadiness.run(h,"native_plaza_covered_grass",scene::ready,8,()->{
            if(finished[0])return;
            var at=scene.origin.offset(4,0,0);scene.clearColumn(at);
            scene.set(at.below(),Blocks.GRASS_BLOCK.defaultBlockState());
            var paving=Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.BOTTOM);
            scene.set(at,paving);
            java.util.function.Predicate<BlockState> material=state->state.is(Blocks.STONE_SLAB);
            var legacy=NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,material);
            var stable=NativePedestrianColumnTestAccess.coveredColumn(scene.level,at.above(),LOT,material);
            h.assertTrue(legacy!=null&&stable!=null&&legacy.surface16()==stable.surface16()
                    &&stable.surface16()==at.getY()*16+8,"Both receipt versions observe the same actual original dry half-slab geometry");
            scene.level.getBlockState(at.below()).randomTick(scene.level,at.below(),scene.level.random);
            h.assertTrue(scene.level.getBlockState(at.below()).is(Blocks.DIRT)&&scene.level.getBlockState(at).equals(paving),
                    "The actual native grass random tick turns only the covered substrate into dirt");
            var raw=NativePedestrianColumnTestAccess.column(scene.level,at.above(),LOT,material);
            h.assertTrue(!legacy.equals(raw)&&stable.equals(NativePedestrianColumnTestAccess.coveredColumn(scene.level,at.above(),LOT,material)),
                    "The original strict receipt still notices its substrate bytes; explicit version two retains exactly the same paved column");
            scene.set(at.below(),Blocks.GRAVEL.defaultBlockState());
            h.assertTrue(!stable.equals(NativePedestrianColumnTestAccess.coveredColumn(scene.level,at.above(),LOT,material)),
                    "Another physically solid substrate is not included in the declared grass/dirt equivalence");
            scene.set(at.below(),Blocks.DIRT.defaultBlockState());scene.set(at,paving.setValue(SlabBlock.WATERLOGGED,true));
            h.assertTrue(NativePedestrianColumnTestAccess.coveredColumn(scene.level,at.above(),LOT,material)==null,
                    "Wet paving remains physically refused");
            scene.set(at,paving);scene.set(at.above(),Blocks.STONE.defaultBlockState());
            h.assertTrue(NativePedestrianColumnTestAccess.coveredColumn(scene.level,at.above(),LOT,material)==null,
                    "Actual standing obstruction remains physically refused");
            scene.set(at.above(),Blocks.AIR.defaultBlockState());scene.set(at,Blocks.AIR.defaultBlockState());
            h.assertTrue(NativePedestrianColumnTestAccess.coveredColumn(scene.level,at.above(),LOT,material)==null,
                    "Removing the exact approved native paving cannot retain a receipt");
            scene.set(at,paving);
            h.assertTrue(stable.equals(NativePedestrianColumnTestAccess.coveredColumn(scene.level,at.above(),LOT,material))
                    &&NativePedestrianColumnTestAccess.coveredColumn(scene.level,at.above(),LOT,state->false)==null,
                    "Exact dry paving restoration succeeds and the original material refusal remains mandatory");
            report(scene.level,"covered-soil",Map.of("substrate_before","minecraft:grass_block","substrate_after","minecraft:dirt",
                    "paving_unchanged",true,"legacy_before",legacy.physicalFingerprint(),"legacy_after",raw.physicalFingerprint(),
                    "version_two_physical",stable.physicalFingerprint(),"negative_controls",5));
            finished[0]=true;h.succeed();
        },scene::close,scene::diagnostic);
    }

    private static int standingControls(GameTestHelper h,Scene scene,BlockPos at){
        int checks=0;var feet=at.above();
        scene.clearColumn(at);scene.set(at,Blocks.STONE.defaultBlockState());
        h.assertTrue(NativePedestrianColumnTestAccess.originalCell(scene.level,feet,null)
                &&NativePedestrianColumnTestAccess.nativeCell(scene.level,feet,null)
                &&NativePedestrianColumnTestAccess.savedCell(scene.level,feet),
                "Original full support keeps both target and exact-saved-cell behavior");checks++;
        for(var facing:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
            scene.clearColumn(at);scene.set(at.below(),Blocks.STONE.defaultBlockState());scene.set(at,straight(facing));
            h.assertTrue(!NativePedestrianColumnTestAccess.originalCell(scene.level,feet,null)
                    &&NativePedestrianColumnTestAccess.nativeCell(scene.level,feet,null)
                    &&NativePedestrianColumnTestAccess.savedCell(scene.level,feet),
                    "Actual CityLife predicates accept only the exact upper stair cell: "+facing);checks++;
            h.assertTrue(!NativePedestrianColumnTestAccess.originalCell(scene.level,at,null)
                    &&!NativePedestrianColumnTestAccess.nativeCell(scene.level,at,null)
                    &&!NativePedestrianColumnTestAccess.savedCell(scene.level,at),
                    "A lower-half saved cell collides and is never lifted to the upper tread: "+facing);checks++;
        }
        // Some unsupported stair shapes already have a full UP face. Their
        // old positive standing result must survive, without a new fallback.
        for(var state:List.of(straight(Direction.WEST).setValue(StairBlock.HALF,Half.TOP),
                straight(Direction.WEST).setValue(StairBlock.SHAPE,StairsShape.INNER_LEFT),
                straight(Direction.WEST).setValue(StairBlock.SHAPE,StairsShape.INNER_RIGHT),
                straight(Direction.WEST).setValue(StairBlock.SHAPE,StairsShape.OUTER_LEFT),
                straight(Direction.WEST).setValue(StairBlock.SHAPE,StairsShape.OUTER_RIGHT))){
            scene.clearColumn(at);scene.set(at,state);
            boolean old=NativePedestrianColumnTestAccess.originalCell(scene.level,feet,null);
            h.assertTrue(NativePedestrianColumnTestAccess.stair(scene.level,at).isEmpty()
                    &&NativePedestrianColumnTestAccess.nativeCell(scene.level,feet,null)==old
                    &&NativePedestrianColumnTestAccess.savedCell(scene.level,feet)==old,
                    "Unsupported canonical fallback never changes the old standing result: "+state);checks++;
        }
        scene.clearColumn(at);scene.set(at,straight(Direction.WEST).setValue(StairBlock.WATERLOGGED,true));
        h.assertTrue(!NativePedestrianColumnTestAccess.nativeCell(scene.level,feet,null)
                &&!NativePedestrianColumnTestAccess.savedCell(scene.level,feet),"Wet stairs cannot obtain native standing support");checks++;
        for(int obstruction:new int[]{1,2}){
            scene.clearColumn(at);scene.set(at,straight(Direction.WEST));scene.set(at.above(obstruction),Blocks.STONE.defaultBlockState());
            h.assertTrue(!NativePedestrianColumnTestAccess.nativeCell(scene.level,feet,null)
                    &&!NativePedestrianColumnTestAccess.savedCell(scene.level,feet),"Both original headroom cells remain required");checks++;
        }
        scene.clearColumn(at);scene.set(at,Blocks.STONE.defaultBlockState());scene.set(feet,Blocks.WATER.defaultBlockState());
        h.assertTrue(!NativePedestrianColumnTestAccess.originalCell(scene.level,feet,null)
                &&!NativePedestrianColumnTestAccess.nativeCell(scene.level,feet,null)
                &&!NativePedestrianColumnTestAccess.savedCell(scene.level,feet),"Original body liquid refusal remains effective");checks++;
        scene.clearColumn(at);scene.set(at,straight(Direction.WEST));
        var blocker=EntityType.VILLAGER.create(scene.level);if(blocker==null)throw new IllegalStateException("Original native blocker unavailable");
        blocker.setPos(Vec3.atBottomCenterOf(feet));
        if(!scene.level.addFreshEntity(blocker))throw new IllegalStateException("Original native blocker could not join");
        try{
            h.assertTrue(!NativePedestrianColumnTestAccess.nativeCell(scene.level,feet,null)
                    &&!NativePedestrianColumnTestAccess.savedCell(scene.level,feet)
                    &&NativePedestrianColumnTestAccess.nativeCell(scene.level,feet,blocker),
                    "A different living body prevents standing or republication; the actual walker alone may be ignored");checks++;
        }finally{blocker.discard();}
        var unloaded=at.offset(1_000_000,1,1_000_000);
        h.assertTrue(!scene.level.hasChunkAt(unloaded)
                &&!NativePedestrianColumnTestAccess.nativeCell(scene.level,unloaded,null)
                &&!NativePedestrianColumnTestAccess.savedCell(scene.level,unloaded)
                &&!scene.level.hasChunkAt(unloaded),"Unavailable native terrain is neither loaded nor admitted by standing checks");checks++;
        for(int y:new int[]{scene.level.getMinBuildHeight(),scene.level.getMaxBuildHeight()-2}){
            var support=new BlockPos(at.getX(),y,at.getZ());scene.set(support,straight(Direction.WEST));
            h.assertTrue(NativePedestrianColumnTestAccess.stair(scene.level,support).isEmpty()
                    &&!NativePedestrianColumnTestAccess.nativeCell(scene.level,support.above(),null),
                    "Direct callers retain the reader's original build-height bounds");checks++;
        }
        return checks;
    }

    private static BlockState straight(Direction facing){return Blocks.DARK_OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING,facing).setValue(StairBlock.HALF,Half.BOTTOM).setValue(StairBlock.SHAPE,StairsShape.STRAIGHT).setValue(StairBlock.WATERLOGGED,false);}
    private static void report(ServerLevel level,String name,Map<String,?> facts){
        try{
            var file=level.getServer().getServerDirectory().resolve("pedestrian-evidence/native-stair-"+name+".json");Files.createDirectories(file.getParent());
            var result=new LinkedHashMap<String,Object>(facts);result.put("status","passed");result.put("schema",1);
            result.put("source",System.getenv().getOrDefault("GITHUB_SHA","local"));result.put("process_id",ProcessHandle.current().pid());
            result.put("scope","Constructed original-block/native-navigation component; no native lot, population, employment, delivery or recovery qualification");
            Files.writeString(file,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(result));
        }catch(java.io.IOException failure){throw new IllegalStateException(failure);}
    }

    private static final class Scene {
        final ServerLevel level;final BlockPos origin;final Set<Long> chunks=new LinkedHashSet<>(),forced=new LinkedHashSet<>();
        final Map<BlockPos,BlockState> before=new LinkedHashMap<>();Villager body;boolean closed;
        Scene(GameTestHelper h,BlockPos physicalOrigin){
            level=h.getLevel();origin=physicalOrigin;
            for(int x=(origin.getX()-1)>>4;x<=(origin.getX()+8)>>4;x++)for(int z=(origin.getZ()-2)>>4;z<=(origin.getZ()+2)>>4;z++){
                long key=ChunkPos.asLong(x,z);chunks.add(key);if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}level.getChunk(x,z);
            }
        }
        void set(BlockPos at,BlockState state){var p=at.immutable();before.putIfAbsent(p,level.getBlockState(p));level.setBlock(p,state,2);}
        void clearColumn(BlockPos at){for(int y=-4;y<=6;y++)set(at.above(y),Blocks.AIR.defaultBlockState());}
        boolean ready(){return NativeFixtureReadiness.ready(level,chunks,origin.getY());}
        String diagnostic(){return "chunks="+chunks.size()+" ready="+ready()+" origin="+origin;}
        void course(){
            for(int x=-1;x<=8;x++)for(int z=-2;z<=2;z++)for(int y=-1;y<=5;y++)
                set(origin.offset(x,y,z),x==-1||x==8||Math.abs(z)==2||y==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
            for(int x=0;x<=7;x++)for(int z=-1;z<=1;z++){
                int full=x<=1?2:x==2?1:x==3?0:x==4?0:-1;
                for(int y=0;y<=full;y++)set(origin.offset(x,y,z),Blocks.WHITE_WOOL.defaultBlockState());
                if(x==2||x==3)set(origin.offset(x,x==2?2:1,z),straight(Direction.WEST));
                if(x>=5)set(origin.offset(x,0,z),Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.BOTTOM));
            }
            for(int y=1;y<=5;y++)set(origin.offset(3,y,0),Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        }
        Vec3 low(){return new Vec3(origin.getX()+6.5,origin.getY()+.5,origin.getZ()+.5);}
        Vec3 high(){return new Vec3(origin.getX()+.5,origin.getY()+3,origin.getZ()+.5);}
        void publish(){publish(low());}
        void publish(Vec3 initial){
            var actor=EntityType.VILLAGER.create(level);if(actor==null)throw new IllegalStateException("Original native villager unavailable");
            actor.setPos(initial);actor.finalizeSpawn(level,level.getCurrentDifficultyAt(actor.blockPosition()),MobSpawnType.COMMAND,null);actor.setPersistenceRequired();
            if(!level.addFreshEntity(actor))throw new IllegalStateException("Original native walker could not join the prepared component course");body=actor;
        }
        void close(){
            if(closed)return;closed=true;if(body!=null)body.discard();before.forEach((at,state)->level.setBlock(at,state,2));
            for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);
        }
    }
}
