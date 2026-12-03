package com.huntersandgates.equipment;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Integration endpoint for the native fresh-instance generator. Not subscribed to
 * world ticks, commands, player entry or raid completion. Its future native caller
 * must prove a fresh instance, its UUID, dimension, threat and reviewed ore cells.
 */
public final class GateDepositService {
    public enum Status { PLACED, PARTIAL, NO_DEPOSIT, INVALID_CONTEXT, DEFERRED, REPLAY, LEDGER_UNAVAILABLE }
    public record Result(Status status,int planned,int placed){}
    public static Result placeFresh(ServerLevel level,UUID nativeInstance,int nativeThreat,
                                    BlockPos anchor,List<BlockPos> approvedCells) {
        Objects.requireNonNull(level);
        if(!level.getServer().isSameThread()||level.dimension().equals(Level.OVERWORLD)
            ||level.dimension().equals(Level.NETHER)||level.dimension().equals(Level.END)
            ||nativeInstance==null||anchor==null||approvedCells==null
            ||approvedCells.size()>GateDepositPlan.MAX_CANDIDATES||nativeThreat<1||nativeThreat>9)
            return new Result(Status.INVALID_CONTEXT,0,0);
        int count=GateDepositPlan.count(nativeThreat);
        if(count==0)return new Result(Status.NO_DEPOSIT,0,0);
        var ledger=GateDepositLedger.get(level.getServer());
        if(!ledger.healthy())return new Result(Status.LEDGER_UNAVAILABLE,count,0);
        if(ledger.contains(nativeInstance))return new Result(Status.REPLAY,count,0);

        // A UUID supplied by a caller is insufficient: require the actual native room record.
        if(!NativeGateDepositContext.verify(level,nativeInstance,anchor,approvedCells))
            return new Result(Status.INVALID_CONTEXT,count,0);

        // Fail before reserving if the generator has not finished preparing its cells.
        // Never use getChunk(), force-load chunks, scan a volume, or replace built structures.
        var origin=cell(anchor);
        var usable=new ArrayList<GateDepositPlan.Cell>();
        for(var pos:approvedCells){
            if(pos==null||!cell(pos).within(origin)||level.isOutsideBuildHeight(pos)
                ||!level.getWorldBorder().isWithinBounds(pos))
                return new Result(Status.INVALID_CONTEXT,count,0);
            if(!cellChunkLoaded(level,pos))return new Result(Status.DEFERRED,count,0);
            if(replaceable(level.getBlockState(pos)))usable.add(cell(pos));
        }
        var planned=GateDepositPlan.plan(level.getSeed(),nativeInstance,nativeThreat,origin,usable);
        if(planned.isEmpty())return new Result(Status.DEFERRED,count,0);
        var plan=planned.orElseThrow();
        var states=new EnumMap<GateDepositPlan.Metal,BlockState>(GateDepositPlan.Metal.class);
        for(var p:plan){
            var id=ResourceLocation.parse(p.metal().oreId());
            if(!BuiltInRegistries.BLOCK.containsKey(id))return new Result(Status.INVALID_CONTEXT,count,0);
            states.putIfAbsent(p.metal(),BuiltInRegistries.BLOCK.get(id).defaultBlockState());
        }

        // Reserve before any world mutation. A partial placement is never retried/refilled.
        // The native owner must finish generation before opening the instance to players.
        var receipt=new GateDepositLedger.Receipt(level.dimension().location().toString(),nativeThreat,count);
        var claim=ledger.reserve(nativeInstance,receipt);
        if(claim==GateDepositLedger.Claim.ALREADY_RESERVED)return new Result(Status.REPLAY,count,0);
        if(claim!=GateDepositLedger.Claim.RESERVED)return new Result(Status.LEDGER_UNAVAILABLE,count,0);
        var written=new ArrayList<GateDepositPlan.Placement>(count);
        for(var p:plan){
            var pos=new BlockPos(p.cell().x(),p.cell().y(),p.cell().z());
            if(cellChunkLoaded(level,pos)&&replaceable(level.getBlockState(pos))
                &&level.setBlock(pos,states.get(p.metal()),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE)
                &&level.getBlockState(pos).equals(states.get(p.metal())))
                written.add(p);
        }
        if(!ledger.confirmPlaced(nativeInstance,receipt,written))
            throw new IllegalStateException("Fresh native deposit placement witness rejected");
        int placed=written.size();
        return new Result(placed==count?Status.PLACED:Status.PARTIAL,count,placed);
    }
    private static GateDepositPlan.Cell cell(BlockPos p){
        return new GateDepositPlan.Cell(p.getX(),p.getY(),p.getZ());
    }
    private static boolean replaceable(BlockState state){
        return state.is(Blocks.STONE)||state.is(Blocks.DEEPSLATE)||state.is(Blocks.TUFF)
            ||state.is(Blocks.ANDESITE);
    }
    private static boolean cellChunkLoaded(ServerLevel level,BlockPos p){
        // Native generation prepares the authored room, not a 3x3 FULL-chunk
        // neighborhood. Inspect only its already-loaded target chunk. Placement
        // uses UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE, so it sends the block change
        // without running neighbor or shape propagation that needs an outer ring.
        // The entire allocation runs on the server thread and never requests a chunk.
        return level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;
    }
    private GateDepositService(){}
}
