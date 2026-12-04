package com.huntersandgates.transport.service;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Physical elevated track decks, piers and accessible platforms matching the registered native rail curves. */
public final class RailInfrastructureGeneration {
    private RailInfrastructureGeneration(){}
    private record Write(BlockPos position,BlockState state){}
    public static void generate(WorldGenRegion region,ChunkAccess chunk){
        if(!chunk.getPos().equals(region.getCenter())||chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES))return;
        var plan=RailInfrastructureServer.planFor(region.getLevel()).orElse(null);
        if(plan==null||!plan.reservesChunk(chunk.getPos().x,chunk.getPos().z))return;
        build(chunk,plan);
    }
    /** The same bounded transaction used by native world generation and collision acceptance. */
    public static void build(ChunkAccess chunk,RailInfrastructurePlan plan){
        if(chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES))throw new IllegalStateException("Existing player chunks cannot receive new railway construction");
        if(!plan.reservesChunk(chunk.getPos().x,chunk.getPos().z))return;
        if(chunk.hasData(RailInfrastructureServer.CHUNK_PROOF))throw new IllegalStateException("A partial rail chunk cannot be rebuilt from changed terrain");
        List<Write> writes=new ArrayList<>();BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int z=chunk.getPos().getMinBlockZ();z<=chunk.getPos().getMaxBlockZ();z++)for(int x=chunk.getPos().getMinBlockX();x<=chunk.getPos().getMaxBlockX();x++){
            var air=plan.airColumn(x,z);
            if(air.isPresent())for(int y=Math.max(chunk.getMinBuildHeight(),air.get().minY());y<=Math.min(chunk.getMaxBuildHeight()-1,air.get().maxY());y++)writes.add(new Write(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState()));
            var water=plan.waterColumn(x,z);
            if(water.isPresent()){
                int surface=water.getAsInt();
                for(int y=surface-4;y<surface;y++)writes.add(new Write(new BlockPos(x,y,z),Blocks.WATER.defaultBlockState()));
                for(int y=surface;y<=surface+6;y++)writes.add(new Write(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState()));
            }
            var column=plan.column(x,z).orElse(null);if(column==null)continue;
            if(column.y()-2<chunk.getMinBuildHeight()||column.y()+8>=chunk.getMaxBuildHeight())throw new IllegalStateException("Native railway has no bounded construction height");
            int low=column.y()-2;
            // The frozen plan excludes pier legs from every reserved road
            // column; its crossbeam remains above the full driving clearance.
            if(column.support()){
                low=column.y()-3;
                int floor=Math.max(chunk.getMinBuildHeight(),column.y()-RailInfrastructurePlan.SUPPORT_DEPTH);
                for(;low>=floor;low--){pos.set(x,low,z);var state=chunk.getBlockState(pos);if(state.isSolidRender(chunk,pos)&&state.getFluidState().isEmpty())break;}
                if(low<floor)throw new IllegalStateException("Rail pier has no bounded foundation anchor");
                for(int y=low+1;y<=column.y()-2;y++)writes.add(new Write(new BlockPos(x,y,z),Blocks.SMOOTH_STONE.defaultBlockState()));
            }else if(column.beam()){
                writes.add(new Write(new BlockPos(x,column.y()-2,z),Blocks.SMOOTH_STONE.defaultBlockState()));
            }else{
                writes.add(new Write(new BlockPos(x,column.y()-2,z),Blocks.GRAY_CONCRETE.defaultBlockState()));
                writes.add(new Write(new BlockPos(x,column.y()-1,z),Blocks.SMOOTH_STONE.defaultBlockState()));
                for(int y=column.y();y<=column.y()+6;y++)writes.add(new Write(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState()));
                if(column.distance()>=3)writes.add(new Write(new BlockPos(x,column.y(),z),Blocks.IRON_BARS.defaultBlockState()));
            }
        }
        for(var stop:plan.stops())if(!stop.depot()&&stop.track().getTransportMode()==org.mtr.core.data.TransportMode.BOAT){
            var f=stop.facility();var dock=WaterwayPlan.dock(f);Direction outward=f.facing().getOpposite();
            int centerX=(int)((dock.platformStart().getX()+dock.platformEnd().getX())/2)-outward.getStepX()*8;
            int centerZ=(int)((dock.platformStart().getZ()+dock.platformEnd().getZ())/2)-outward.getStepZ()*8;
            int sideX=outward.getAxis()==Direction.Axis.Z?1:0,sideZ=outward.getAxis()==Direction.Axis.X?1:0;
            // MTR stops the front of the original five-metre ferry at either
            // end of the sixteen-metre platform. A narrow center pier cannot
            // reach its real side doors there. The last two rows therefore
            // form a public quay head along the whole native platform, without
            // extending farther into the boat's water/air corridor.
            for(int along=0;along<=WaterwayPlan.PIER_LENGTH;along++)for(int side=-WaterwayPlan.PLATFORM_HALF_LENGTH;side<=WaterwayPlan.PLATFORM_HALF_LENGTH;side++){
                if(along<WaterwayPlan.PIER_LENGTH-1&&Math.abs(side)>WaterwayPlan.PIER_HALF_WIDTH)continue;
                int x=centerX+outward.getStepX()*along+sideX*side,z=centerZ+outward.getStepZ()*along+sideZ*side;
                if((x>>4)!=chunk.getPos().x||(z>>4)!=chunk.getPos().z)continue;
                int dockY=WaterwayPlan.waterLevel(f);
                writes.add(new Write(new BlockPos(x,dockY,z),org.mtr.registry.Blocks.PLATFORM.get().defaultBlockState()));
                for(int up=1;up<=4;up++)writes.add(new Write(new BlockPos(x,dockY+up,z),Blocks.AIR.defaultBlockState()));
                if(Math.abs(side)==WaterwayPlan.PIER_HALF_WIDTH&&along<WaterwayPlan.PIER_LENGTH-1)writes.add(new Write(new BlockPos(x,dockY+1,z),Blocks.IRON_BARS.defaultBlockState()));
            }
        }
        // The native A320 front doorway is three blocks above its rail, near
        // fourteen blocks in front of the vehicle center. These are real stairs.
        for(var stop:plan.stops())if(!stop.depot()&&stop.track().getTransportMode()==org.mtr.core.data.TransportMode.AIRPLANE){
            var f=stop.facility();var b=f.footprint();
            int direction=Long.signum(stop.entrance().getX()-stop.inside().getX());
            for(int door:new int[]{38,66})for(int localZ=33;localZ<=61;localZ++)for(int side=-1;side<=1;side++){
                int localX=direction>0?door+side:b.width()-1-door+side;
                int x=b.minX()+localX,z=b.minZ()+localZ;if((x>>4)!=chunk.getPos().x||(z>>4)!=chunk.getPos().z)continue;
                int rise=Math.clamp(localZ-39,0,3),y=f.groundY()+rise;
                BlockState surface=rise>0&&localZ<=42?Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH):localZ>=43?org.mtr.registry.Blocks.PLATFORM.get().defaultBlockState():Blocks.SMOOTH_STONE.defaultBlockState();
                writes.add(new Write(new BlockPos(x,y,z),surface));for(int up=1;up<=4;up++)writes.add(new Write(new BlockPos(x,y+up,z),Blocks.AIR.defaultBlockState()));
            }
        }
        // The original light_rail_3r_rht has doors on one local side. Native
        // reversing changes which world side that is; both sides therefore
        // need physical platforms and their own ground-access stairs. Keep
        // the running corridor open and retain the existing boarding point.
        for(var stop:plan.stops())if(stop.track().getTransportMode()==org.mtr.core.data.TransportMode.TRAIN&&!stop.depot()&&stop.facility().footprint().intersectsChunk(chunk.getPos().x,chunk.getPos().z)){
            var f=stop.facility();Direction inward=f.facing().getOpposite();int sideX=inward.getAxis()==Direction.Axis.Z?1:0,sideZ=inward.getAxis()==Direction.Axis.X?1:0;
            var entry=f.entrance();int railY=(int)stop.entrance().getY();
            for(int flank:new int[]{-1,1}){
            for(int along=1;along<=27;along++)for(int side=2;side<=5;side++){
                int x=entry.getX()+inward.getStepX()*along+sideX*side*flank,z=entry.getZ()+inward.getStepZ()*along+sideZ*side*flank;
                if((x>>4)!=chunk.getPos().x||(z>>4)!=chunk.getPos().z||!f.footprint().contains(x,z))continue;
                writes.add(new Write(new BlockPos(x,railY,z),org.mtr.registry.Blocks.PLATFORM.get().defaultBlockState()));
                for(int y=railY+1;y<=railY+4;y++)writes.add(new Write(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState()));
                if(side==5)writes.add(new Write(new BlockPos(x,railY+1,z),Blocks.IRON_BARS.defaultBlockState()));
            }
            for(int along=0;along<=12;along++)for(int side=7;side<=8;side++){
                int x=entry.getX()+inward.getStepX()*along+sideX*side*flank,z=entry.getZ()+inward.getStepZ()*along+sideZ*side*flank,y=f.groundY()+along+1;
                if((x>>4)!=chunk.getPos().x||(z>>4)!=chunk.getPos().z||!f.footprint().contains(x,z))continue;
                writes.add(new Write(new BlockPos(x,y-1,z),Blocks.SMOOTH_STONE.defaultBlockState()));
                writes.add(new Write(new BlockPos(x,y,z),Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,inward)));
                for(int clear=1;clear<=4;clear++)writes.add(new Write(new BlockPos(x,y+clear,z),Blocks.AIR.defaultBlockState()));
            }
            for(int along=12;along<=14;along++)for(int side=3;side<=8;side++){
                int x=entry.getX()+inward.getStepX()*along+sideX*side*flank,z=entry.getZ()+inward.getStepZ()*along+sideZ*side*flank;
                if((x>>4)!=chunk.getPos().x||(z>>4)!=chunk.getPos().z||!f.footprint().contains(x,z))continue;
                writes.add(new Write(new BlockPos(x,railY,z),org.mtr.registry.Blocks.PLATFORM.get().defaultBlockState()));
                for(int clear=1;clear<=4;clear++)writes.add(new Write(new BlockPos(x,railY+clear,z),Blocks.AIR.defaultBlockState()));
            }
            }
        }
        // The complete transaction is checked before the first write. A conflict quarantines this chunk.
        for(Write write:writes)if(chunk.getBlockState(write.position).hasBlockEntity())throw new IllegalStateException("Rail corridor intersects a saved block entity");
        for(Write write:writes)chunk.setBlockState(write.position,write.state,false);
        chunk.setData(RailInfrastructureServer.CHUNK_PROOF,plan.fingerprint());chunk.setUnsaved(true);
    }
    public static boolean prevents(WorldGenRegion region,BlockPos position){return RailInfrastructureServer.reserved(region.getLevel(),position.getX(),position.getY(),position.getZ());}
}
