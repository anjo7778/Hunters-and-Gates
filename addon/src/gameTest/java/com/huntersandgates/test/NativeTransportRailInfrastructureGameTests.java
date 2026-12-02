package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.mtr.core.data.Position;
import org.mtr.core.data.TransportMode;
import org.mtr.core.tool.Vector;

/** Native collision acceptance for the composed building and railway writers. Full generated networks have separate planning/journey tests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportRailInfrastructureGameTests {
    @GameTest(template="empty",timeoutTicks=1200)
    public static void realStationMetroAirportAndDockAccessReachesNativeBoardingInEveryFacing(GameTestHelper helper)throws Exception{
        for(var kind:List.of(FacilityKind.RAIL_STATION,FacilityKind.METRO_STATION,FacilityKind.AIRPORT,FacilityKind.PORT))for(var facing:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
            var f=facility(kind,facing,kind==FacilityKind.PORT?63:71);var facilities=facilities(f);var rail=rail(f);var world=new World();
            int extra=kind==FacilityKind.PORT?1:0;
            for(int z=-extra;z<kind.depth()/16+extra;z++)for(int x=-extra;x<kind.width()/16+extra;x++){
                var chunk=chunk(helper,new ChunkPos(x,z),60);InfrastructureGeneration.build(chunk,facilities);RailInfrastructureGeneration.build(chunk,rail);world.chunks.put(chunk.getPos().toLong(),chunk);
            }
            var boarding=rail.stops().getFirst().boarding();
            helper.assertTrue(canStand(world,f.entrance()),"Combined station writer blocks the ground entrance: "+kind+" "+facing);
            helper.assertTrue(canStand(world,boarding),"Native boarding point has no usable floor or headroom: "+kind+" "+facing+" "+boarding);
            helper.assertTrue(world.getBlockState(boarding.below()).getBlock() instanceof org.mtr.block.PlatformHelper,
                    "The real native door detector requires platform material below boarding: "+kind+" "+facing);
            var reached=walk(world,f);
            helper.assertTrue(reached.contains(boarding),"Actual stairs fail to connect entrance to the native boarding point: "+kind+" "+facing+" reached="+reached.size());
            helper.assertTrue(world.getBlockState(f.terminal()).is(Blocks.LECTERN),"Combined construction lacks its operational terminal: "+kind+" "+facing+" "+f.terminal()+" = "+world.getBlockState(f.terminal()));
        }helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void elevatedRailHasBoundedDeepOceanSupportsAndExactNativeReservation(GameTestHelper helper)throws Exception{
        var f=facility(FacilityKind.RAIL_STATION,Direction.NORTH,192);var plan=rail(f);var pos=new ChunkPos(1,1);var chunk=chunk(helper,pos,-64);
        RailInfrastructureGeneration.build(chunk,plan);boolean pier=false;
        for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++)for(int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++){
            var column=plan.column(x,z).orElse(null);if(column==null)continue;
            helper.assertTrue(plan.reservesChunk(x>>4,z>>4),"A generated rail column has no chunk reservation");
            for(int y=-64;y<=column.y()+6;y++)if(!chunk.getBlockState(new BlockPos(x,y,z)).isAir())helper.assertTrue(plan.reserved(x,y,z),"Rail writes escape the frozen three-dimensional reservation at "+x+","+y+","+z);
            if(column.support()){pier=true;helper.assertTrue(chunk.getBlockState(new BlockPos(x,-63,z)).is(Blocks.SMOOTH_STONE),"Legal high bridge did not reach its real deep-ocean foundation");}
        }
        helper.assertTrue(pier,"Fixture must exercise an actual railway pier");
        boolean refused=false;try{RailInfrastructureGeneration.build(chunk,plan);}catch(IllegalStateException expected){refused=true;}
        helper.assertTrue(refused,"A receipt-marked native railway chunk cannot be rebuilt");
        var occupied=chunk(helper,pos,60);occupied.setBlockState(new BlockPos(23,205,17),Blocks.CHEST.defaultBlockState(),false);int before=occupied.getBlockState(new BlockPos(23,204,17)).hashCode();refused=false;
        try{RailInfrastructureGeneration.build(occupied,plan);}catch(IllegalStateException expected){refused=true;}
        helper.assertTrue(refused&&occupied.getBlockState(new BlockPos(23,204,17)).hashCode()==before,"Rail inventory conflict must fail before any physical write");helper.succeed();
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,Direction facing,int ground){var footprint=new InfrastructurePlan.Footprint(0,0,kind.width()-1,kind.depth()-1);return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,footprint,ground,facing,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,ground));}
    private static InfrastructurePlan facilities(InfrastructurePlan.Facility f)throws Exception{
        var c=InfrastructurePlan.class.getDeclaredConstructors()[0];c.setAccessible(true);return (InfrastructurePlan)c.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(f),List.of(),List.of());
    }
    private static RailInfrastructurePlan rail(InfrastructurePlan.Facility f)throws Exception{
        var e=f.entrance();var inward=f.facing().getOpposite();var entrance=new Position(e.getX(),f.groundY()+RailInfrastructurePlan.HEIGHT,e.getZ());var inside=entrance.offset(inward.getStepX()*28L,0,inward.getStepZ()*28L);TransportMode mode=TransportMode.TRAIN;
        if(f.kind()==FacilityKind.AIRPORT){mode=TransportMode.AIRPLANE;inside=new Position(f.footprint().minX()+36,f.groundY()+1,f.footprint().minZ()+64);entrance=inside.offset(32,0,0);}
        if(f.kind()==FacilityKind.PORT){mode=TransportMode.BOAT;var dock=WaterwayPlan.dock(f);inside=dock.platformStart();entrance=dock.platformEnd();}
        var track=MtrNativeAdapter.straight(inside,entrance,mode,true,false);var stop=new RailInfrastructurePlan.Stop(f.id(),f,inside,entrance,track,false);var samples=new ArrayList<Vector>();
        for(double at=0;at<=track.railMath.getLength();at++)samples.add(track.railMath.getPosition(at,false));
        var c=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);c.setAccessible(true);
        return (RailInfrastructurePlan)c.newInstance("a".repeat(64),List.of(stop),List.of(),List.of(),Map.of(track.getHexId(),new RailInfrastructurePlan.Track(track,List.copyOf(samples))));
    }
    private static ProtoChunk chunk(GameTestHelper helper,ChunkPos position,int top){
        var level=helper.getLevel();var chunk=new ProtoChunk(position,UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);chunk.setPersistedStatus(ChunkStatus.CARVERS);var pos=new BlockPos.MutableBlockPos();
        for(int y=-64;y<=top;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){pos.set(position.getMinBlockX()+x,y,position.getMinBlockZ()+z);chunk.setBlockState(pos,Blocks.STONE.defaultBlockState(),false);}return chunk;
    }
    private static Set<BlockPos> walk(World world,InfrastructurePlan.Facility f){
        Set<BlockPos> visited=new HashSet<>();Queue<BlockPos> pending=new ArrayDeque<>();visited.add(f.entrance());pending.add(f.entrance());
        while(!pending.isEmpty()){
            var here=pending.remove();for(var direction:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST))for(int rise:new int[]{0,1,-1}){
                var next=here.relative(direction).offset(0,rise,0);if(!inside(f,next)||next.getY()<f.groundY()+1||next.getY()>f.maximumY()||visited.contains(next))continue;
                if(rise!=0&&!(world.getBlockState(here.below()).getBlock() instanceof StairBlock)&&!(world.getBlockState(next.below()).getBlock() instanceof StairBlock))continue;
                if(canStand(world,next)){visited.add(next);pending.add(next);if(visited.size()>100000)throw new IllegalStateException("Station collision BFS budget exceeded");}
            }
        }return visited;
    }
    private static boolean inside(InfrastructurePlan.Facility f,BlockPos p){var b=f.footprint();int extra=f.kind()==FacilityKind.PORT?10:0;return p.getX()>=b.minX()-extra&&p.getX()<=b.maxX()+extra&&p.getZ()>=b.minZ()-extra&&p.getZ()<=b.maxZ()+extra;}
    private static boolean canStand(BlockGetter world,BlockPos feet){
        var support=world.getBlockState(feet.below()).getCollisionShape(world,feet.below());if(support.toAabbs().stream().noneMatch(b->b.maxY>=.999&&b.minX<.8&&b.maxX>.2&&b.minZ<.8&&b.maxZ>.2))return false;
        var body=new AABB(feet.getX()+.2,feet.getY()+.001,feet.getZ()+.2,feet.getX()+.8,feet.getY()+1.8,feet.getZ()+.8);
        for(int y=feet.getY();y<=feet.getY()+1;y++){var at=new BlockPos(feet.getX(),y,feet.getZ());for(var box:world.getBlockState(at).getCollisionShape(world,at).toAabbs())if(box.move(at).intersects(body))return false;}return true;
    }
    private static final class World implements BlockGetter{
        final Map<Long,ProtoChunk> chunks=new HashMap<>();public BlockState getBlockState(BlockPos pos){var chunk=chunks.get(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4));return chunk==null?Blocks.AIR.defaultBlockState():chunk.getBlockState(pos);}
        public FluidState getFluidState(BlockPos pos){return getBlockState(pos).getFluidState();}public BlockEntity getBlockEntity(BlockPos pos){var chunk=chunks.get(ChunkPos.asLong(pos.getX()>>4,pos.getZ()>>4));return chunk==null?null:chunk.getBlockEntity(pos);}
        public int getHeight(){return 384;}public int getMinBuildHeight(){return -64;}
    }
}
