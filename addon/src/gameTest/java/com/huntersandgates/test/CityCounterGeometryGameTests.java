package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.ui.CityTerminalAccess;
import com.huntersandgates.citylife.CityCounterActivity;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Original checkpoint path and template controls under the real native registry.
 * No Hunter Society dependency, test world mutation, synthetic movement or release claim. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CityCounterGeometryGameTests {
    private static final String BATCH="huntersgates_city_counter_geometry";
    private CityCounterGeometryGameTests(){}

    private static Object call(String name,Class<?>[] types,Object... args)throws Exception{
        Method method=CityCounterActivity.class.getDeclaredMethod(name,types);
        method.setAccessible(true);
        return method.invoke(null,args);
    }
    @SuppressWarnings("unchecked")
    private static List<BlockPos> candidates(BlockPos counter,boolean staff,int seed)throws Exception{
        return (List<BlockPos>)call("candidates",new Class<?>[]{BlockPos.class,boolean.class,int.class},counter,staff,seed);
    }
    private static boolean cell(String name,InfrastructurePlan.Facility facility,BlockPos pos)throws Exception{
        return (boolean)call(name,new Class<?>[]{InfrastructurePlan.Facility.class,BlockPos.class},facility,pos);
    }
    private static boolean exact(Path path,BlockPos goal,Predicate<BlockPos> loaded)throws Exception{
        return (boolean)call("exactPath",new Class<?>[]{Path.class,BlockPos.class,Predicate.class},path,goal,loaded);
    }
    private static boolean local(Path path,BlockPos goal,InfrastructurePlan.Facility facility,boolean inside,
                                 Predicate<BlockPos> loaded,Predicate<BlockPos> openDoor)throws Exception{
        return (boolean)call("localRoute",new Class<?>[]{Path.class,BlockPos.class,InfrastructurePlan.Facility.class,boolean.class,Predicate.class,Predicate.class},
                path,goal,facility,inside,loaded,openDoor);
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,Direction facing){
        var footprint=new InfrastructurePlan.Footprint(-96,128,-96+kind.width()-1,128+kind.depth()-1);
        return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",
                new SiteKey(0,0),kind,footprint,71,facing,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,71));
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void allFourOriginalEntrancesAdmitOnlyTheBoundedGroundFloorApproach(GameTestHelper helper)throws Exception{
        for(var facing:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST)){
            var f=facility(FacilityKind.SHOP,facing);
            BlockPos e=f.entrance(),door=e.relative(facing.getOpposite(),2),interior=e.relative(facing.getOpposite(),3);
            helper.assertTrue(cell("groundFloorApproach",f,e.relative(facing,4)),"Four-block arrival approach "+facing);
            helper.assertTrue(!cell("groundFloorApproach",f,e.relative(facing,5)),"Reject beyond the approach "+facing);
            helper.assertTrue(!cell("groundFloorApproach",f,e.above(5)),"Reject the wrong floor "+facing);
            helper.assertTrue(cell("entranceCell",f,door),"Exact central entrance "+facing);
            helper.assertTrue(cell("entranceCell",f,door.relative(facing.getClockWise())),"Exact adjacent entrance "+facing);
            helper.assertTrue(!cell("entranceCell",f,door.relative(facing.getClockWise(),2)),"Reject outside entrance span "+facing);
            helper.assertTrue(!cell("insideGroundShell",f,door),"Door is on shell "+facing);
            helper.assertTrue(cell("insideGroundShell",f,interior),"Inside starts beyond the door "+facing);
            var lower=ModernFacilityTemplates.block(f,door.getX(),door.getY(),door.getZ());
            var upper=ModernFacilityTemplates.block(f,door.getX(),door.getY()+1,door.getZ());
            helper.assertTrue(lower.is(Blocks.IRON_DOOR)&&upper.is(Blocks.IRON_DOOR),"Original paired authored doorway "+facing);
            helper.assertTrue(lower.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&upper.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER
                    &&lower.getValue(DoorBlock.FACING)==facing&&upper.getValue(DoorBlock.FACING)==facing
                    &&lower.getValue(DoorBlock.OPEN)&&upper.getValue(DoorBlock.OPEN),"Original door halves, facing and open state "+facing);
            var nodes=new java.util.ArrayList<Node>();
            for(int i=-4;i<=3;i++){var pos=i<0?e.relative(facing,-i):e.relative(facing.getOpposite(),i);nodes.add(new Node(pos.getX(),pos.getY(),pos.getZ()));}
            var path=new Path(nodes,interior,true);
            helper.assertTrue(local(path,interior,f,false,p->true,door::equals),"Admit exact approach through open doorway "+facing);
            helper.assertTrue(!local(path,interior,f,false,p->true,p->false),"Reject closed or missing door "+facing);
            helper.assertTrue(!local(path,interior,f,false,p->!p.equals(door),door::equals),"Reject unloaded door node "+facing);
            helper.assertTrue(!local(path,interior,f,true,p->true,door::equals),"An indoor task cannot leave its shell "+facing);
            var bypass=new Path(List.of(nodes.getFirst(),nodes.getLast()),interior,true);
            helper.assertTrue(!local(bypass,interior,f,false,p->true,door::equals),"Reject bypassed doorway "+facing);
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void localPathsRejectWrongFloorAndExteriorDetoursAfterEntry(GameTestHelper helper)throws Exception{
        var f=facility(FacilityKind.HOSPITAL,Direction.NORTH);
        var start=f.entrance().south(3);var goal=start.south(3);
        var nodes=List.of(new Node(start.getX(),start.getY(),start.getZ()),
                new Node(start.getX(),start.getY()+5,start.getZ()+1),new Node(goal.getX(),goal.getY(),goal.getZ()));
        helper.assertTrue(!local(new Path(nodes,goal,true),goal,f,true,p->true,p->true),"Reject a path visiting another floor");
        var detour=List.of(nodes.getFirst(),new Node(f.entrance().getX(),f.entrance().getY(),f.entrance().getZ()),nodes.getLast());
        helper.assertTrue(!local(new Path(detour,goal,true),goal,f,true,p->true,p->true),"Reject an outside detour after entry");
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void stableRoleCandidatesStayOnSeparateSidesAndRemainBounded(GameTestHelper helper)throws Exception{
        BlockPos counter=new BlockPos(-37,71,110);
        for(int seed=-20;seed<=20;seed++){
            var staff=candidates(counter,true,seed);var customer=candidates(counter,false,seed);
            helper.assertTrue(staff.size()==4&&customer.size()==5,"Bounded original standing cell counts");
            helper.assertTrue(staff.size()==new HashSet<>(staff).size(),"No duplicate staff positions");
            helper.assertTrue(customer.size()==new HashSet<>(customer).size(),"No duplicate customer positions");
            helper.assertTrue(staff.stream().allMatch(p->p.getX()<counter.getX()&&p.getY()==counter.getY()),"Staff cells on their own side");
            helper.assertTrue(customer.stream().allMatch(p->p.getX()>counter.getX()&&p.getY()==counter.getY()),"Customer cells on their own side");
            helper.assertTrue(staff.equals(candidates(counter,true,seed)),"Stable seed ordering");
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void exactCompleteLoadedPathRequired(GameTestHelper helper)throws Exception{
        BlockPos goal=new BlockPos(7,80,9),start=new BlockPos(7,80,7);
        var nodes=List.of(new Node(7,80,7),new Node(7,80,8),new Node(7,80,9));
        helper.assertTrue(exact(new Path(nodes,goal,true),goal,p->true),"Complete exact loaded path");
        helper.assertTrue(!exact(null,goal,p->true),"Reject null path");
        helper.assertTrue(!exact(new Path(nodes,goal,false),goal,p->true),"Reject incomplete path");
        helper.assertTrue(!exact(new Path(nodes,start,true),goal,p->true),"Reject incorrect target");
        helper.assertTrue(!exact(new Path(nodes.subList(0,2),goal,true),goal,p->true),"Reject incorrect endpoint");
        helper.assertTrue(!exact(new Path(nodes,goal,true),goal,p->!p.equals(new BlockPos(7,80,8))),"Reject unloaded path node");
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void originalAuthoredFacilitiesHaveBothRolePositionsWithoutClearingFurniture(GameTestHelper helper)throws Exception{
        for(var kind:List.of(FacilityKind.SHOP,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT,FacilityKind.HOSPITAL,FacilityKind.CLINIC)){
            for(var facing:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST)){
                var f=facility(kind,facing);var counter=CityTerminalAccess.interiorPosition(f).orElseThrow();
                helper.assertTrue(ModernFacilityTemplates.block(f,counter.getX(),counter.getY(),counter.getZ()).is(Blocks.LECTERN),
                        "Original authored native counter "+kind+" "+facing);
                for(boolean staff:new boolean[]{false,true}){
                    helper.assertTrue(candidates(counter,staff,0).stream().anyMatch(pos->
                            ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ()).isAir()
                            &&ModernFacilityTemplates.block(f,pos.getX(),pos.getY()+1,pos.getZ()).isAir()
                            &&ModernFacilityTemplates.block(f,pos.getX(),pos.getY()-1,pos.getZ()).is(Blocks.SMOOTH_QUARTZ)),
                            "Unaltered authored supported role position "+kind+" "+facing+" "+staff);
                }
            }
        }
        helper.succeed();
    }
}
