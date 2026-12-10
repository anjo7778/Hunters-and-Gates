package com.huntersandgates.test.city;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Shared finite initial-bed fixture from the original population proof.
 * Only empty supported cells inside a real loaded HouseLot may be furnished.
 * Native observation still proves its beds, doorway, roof and connector.
 * This owns no property, household, worker, inventory, money or runtime state. */
public final class NativeHomeFurniture {
    private static final List<Direction> HORIZONTAL=List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST);
    public record Result(NativeStorefrontEndpoint endpoint,Map<BlockPos,BlockState> before,Map<BlockPos,BlockState> placed){}
    private final ServerLevel level;
    private final CityGenerationProvider.Lot lot;
    private final Predicate<NativeStorefrontEndpoint> eligible;
    private final Supplier<Optional<NativeStorefrontEndpoint>> observer;
    private NativeHomeFurniture(ServerLevel level,CityGenerationProvider.Lot lot,Predicate<NativeStorefrontEndpoint> eligible,
            Supplier<Optional<NativeStorefrontEndpoint>> observer){this.level=level;this.lot=lot;this.eligible=eligible;this.observer=observer;}
    public static Result furnish(ServerLevel level,CityGenerationProvider.Lot lot,Predicate<NativeStorefrontEndpoint> eligible,
            Supplier<Optional<NativeStorefrontEndpoint>> observer){
        if(!level.getServer().isSameThread()||level.getChunkSource().getChunkNow(lot.chunk().x,lot.chunk().z)==null)
            throw new IllegalStateException("Initial native home furniture requires its already loaded server-thread lot");
        return new NativeHomeFurniture(level,lot,eligible,observer).furnish();
    }
    private Result furnish(){
        var existing=observer.get().orElse(null);
        if(existing!=null&&eligible.test(existing))return new Result(existing,Map.of(),Map.of());
        int base=lot.streetLevel()+1;
        for(int y=base;y<=base+7;y++)for(int z=lot.chunk().getMinBlockZ();z<=lot.chunk().getMaxBlockZ();z++)
            for(int x=lot.chunk().getMinBlockX();x<=lot.chunk().getMaxBlockX();x++){
                var door=new BlockPos(x,y,z);var state=level.getBlockState(door);
                if(!(state.getBlock() instanceof DoorBlock)||state.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
                for(var direction:HORIZONTAL){
                    if(direction.getAxis()!=state.getValue(DoorBlock.FACING).getAxis())continue;
                    var cells=interior(door.relative(direction),door);if(cells.size()<6)continue;
                    var selected=place(door,cells);if(selected!=null)return selected;
                }
            }
        return null;
    }
    private List<BlockPos> interior(BlockPos first,BlockPos door){
        var queue=new ArrayDeque<BlockPos>();var seen=new HashSet<BlockPos>();var cells=new ArrayList<BlockPos>();
        if(!inside(first)||!emptyRoom(first))return cells;queue.add(first);seen.add(first);
        while(!queue.isEmpty()&&seen.size()<=256){
            var at=queue.removeFirst();if(at.distManhattan(door)>=3)cells.add(at);
            for(var direction:HORIZONTAL){var next=at.relative(direction);if(inside(next)&&seen.add(next)&&emptyRoom(next))queue.addLast(next);}
        }
        return cells;
    }
    private Result place(BlockPos door,List<BlockPos> cells){
        var arrangements=new ArrayList<Map<BlockPos,BlockState>>();var pairs=new ArrayList<Map<BlockPos,BlockState>>();
        for(var foot:cells)for(var direction:List.of(Direction.NORTH,Direction.EAST)){
            var head=foot.relative(direction);if(!cells.contains(head)||head.distManhattan(door)<3)continue;
            pairs.add(Map.of(foot,Blocks.RED_BED.defaultBlockState().setValue(BedBlock.PART,BedPart.FOOT).setValue(BedBlock.FACING,direction),
                    head,Blocks.RED_BED.defaultBlockState().setValue(BedBlock.PART,BedPart.HEAD).setValue(BedBlock.FACING,direction)));
        }
        pairs.stream().limit(16).forEach(arrangements::add);
        outer:for(int a=0;a<pairs.size();a++)for(int b=a+1;b<pairs.size();b++){
            var second=pairs.get(b);
            if(pairs.get(a).keySet().stream().anyMatch(p->second.keySet().stream().anyMatch(q->p.distManhattan(q)<2)))continue;
            var blocks=new LinkedHashMap<>(pairs.get(a));blocks.putAll(pairs.get(b));arrangements.add(blocks);if(arrangements.size()==32)break outer;
        }
        for(var blocks:arrangements){
            var before=new LinkedHashMap<BlockPos,BlockState>();boolean accepted=false;
            try{
                for(var entry:blocks.entrySet()){
                    if(!level.getBlockState(entry.getKey()).isAir()||level.getBlockEntity(entry.getKey())!=null)
                        throw new IllegalStateException("Initial home beds may replace only empty original native cells");
                    before.put(entry.getKey(),level.getBlockState(entry.getKey()));level.setBlock(entry.getKey(),entry.getValue(),2);
                }
                var endpoint=observer.get().orElse(null);
                if(endpoint!=null&&eligible.test(endpoint)){
                    var qualified=new HashSet<BlockPos>();endpoint.use().fixtures().forEach(f->qualified.add(f.position()));
                    if(qualified.containsAll(blocks.keySet())){accepted=true;return new Result(endpoint,Map.copyOf(before),Map.copyOf(blocks));}
                }
            }finally{if(!accepted)before.forEach((at,state)->level.setBlock(at,state,2));}
        }
        return null;
    }
    private boolean inside(BlockPos at){return at.getX()>>4==lot.chunk().x&&at.getZ()>>4==lot.chunk().z;}
    private boolean emptyRoom(BlockPos at){
        var floor=level.getBlockState(at.below());
        if(!level.getBlockState(at).isAir()||!level.getBlockState(at.above()).isAir()||floor.hasBlockEntity()
                ||!floor.getFluidState().isEmpty()||!floor.isCollisionShapeFullBlock(level,at.below()))return false;
        for(int dy=2;dy<=8;dy++){var roof=level.getBlockState(at.above(dy));
            if(!roof.hasBlockEntity()&&roof.getFluidState().isEmpty()&&roof.isCollisionShapeFullBlock(level,at.above(dy)))return true;}
        return false;
    }
}
