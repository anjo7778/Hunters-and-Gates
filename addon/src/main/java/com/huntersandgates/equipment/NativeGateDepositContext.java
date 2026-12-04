package com.huntersandgates.equipment;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;

/**
 * Narrow adapter to the pinned SLR 1.3.3 public instance API. A native generation
 * owner must still supply the actual gate threat and explicitly authored cells.
 * Never derives a threat from effective mob level or player strength.
 */
public final class NativeGateDepositContext {
    public static boolean verify(ServerLevel level,UUID id,BlockPos anchor,List<BlockPos> cells){
        if(level==null||id==null||!level.getServer().isSameThread())return false;
        return DungeonInstanceSavedData.get(level).getInstance(id)
            .filter(instance->matches(instance,level.dimension(),level.getGameTime(),anchor,cells))
            .isPresent();
    }

    /** Validate an actual successful generation result against the saved native record. */
    public static boolean matchesGeneration(DungeonInstanceSavedData.Instance instance,
                                            DungeonRuntimeGenerator.GenerationResult result){
        if(instance==null||result==null||!result.success()||result.instanceId()==null
            ||result.playerStart()==null||result.exit()==null)return false;
        return instance.id().equals(result.instanceId())&&instance.seed()==result.seed()
            &&instance.effectiveLevel()==result.effectiveLevel()
            &&instance.rooms().size()==result.roomCount()
            &&instance.playerStart().filter(result.playerStart()::equals).isPresent()
            &&instance.exit().filter(result.exit()::equals).isPresent()
            &&!instance.completed();
    }

    /**
     * A conservative freshness boundary: only the native creation tick.
     * The caller must additionally prove that generation has completed and
     * the room/cells are explicitly approved by its author, before admission.
     */
    public static boolean matches(DungeonInstanceSavedData.Instance instance,ResourceKey<Level> dimension,
                                  long now,BlockPos anchor,List<BlockPos> cells){
        if(instance==null||dimension==null||anchor==null||cells==null||cells.isEmpty()
            ||cells.size()>GateDepositPlan.MAX_CANDIDATES||now<0
            ||instance.completed()||instance.createdGameTime()!=now
            ||!instance.dimension().equals(dimension)
            ||instance.playerStart().isEmpty()||instance.exit().isEmpty())return false;
        // Require one actual room containing the anchor and all explicitly approved cells.
        // Multiple overlapping matches are ambiguous and therefore rejected.
        int matchingRooms=0;
        for(var room:instance.rooms()){
            if(room.bounds().contains(anchor)
                &&cells.stream().allMatch(pos->pos!=null&&room.bounds().contains(pos))){
                if(++matchingRooms>1)return false;
            }
        }
        if(matchingRooms!=1)return false;
        for(var pos:cells){
            if(pos.equals(instance.playerStart().orElseThrow())||pos.equals(instance.exit().orElseThrow()))
                return false;
            for(var connection:instance.carvedConnections())
                if(connection.contains(pos))return false;
            for(var encounter:instance.encounters())
                for(var marker:encounter.markers())
                    if(marker.position().equals(pos))return false;
        }
        return true;
    }

    /** Intended native caller after its successful fresh generation transaction. */
    public static GateDepositService.Result afterGeneration(ServerLevel level,
            DungeonRuntimeGenerator.GenerationResult result,int actualNativeThreat,
            BlockPos anchor,List<BlockPos> authoredDepositCells){
        if(level==null||result==null||!result.success()||result.instanceId()==null
            ||!level.getServer().isSameThread())
            return new GateDepositService.Result(GateDepositService.Status.INVALID_CONTEXT,0,0);
        var instance=DungeonInstanceSavedData.get(level).getInstance(result.instanceId()).orElse(null);
        if(!matchesGeneration(instance,result))
            return new GateDepositService.Result(GateDepositService.Status.INVALID_CONTEXT,0,0);
        return GateDepositService.placeFresh(level,result.instanceId(),actualNativeThreat,anchor,authoredDepositCells);
    }
    /** Read-only finite survey of currently loaded ore at historically witnessed
     * cells in the exact native instance. Never authorizes a worker, mining,
     * player placement, ownership or a reward; no world scan or chunk load.
     * Identical later player replacement is not distinguishable by this view. */
    public static List<GateDepositPlan.Placement> observedOreCells(ServerLevel level,UUID id){
        if(level==null||id==null||!level.getServer().isSameThread())return List.of();
        var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        var ledger=GateDepositLedger.get(level.getServer());
        var receipt=ledger.receipt(id).orElse(null);
        if(instance==null||receipt==null||!ledger.healthy()||!instance.dimension().equals(level.dimension())
                ||!receipt.dimension().equals(level.dimension().location().toString()))return List.of();
        var confirmed=ledger.confirmedPlacements(id).orElse(List.of());
        var observed=new java.util.ArrayList<GateDepositPlan.Placement>(confirmed.size());
        for(var placement:confirmed){
            var cell=placement.cell();var pos=new BlockPos(cell.x(),cell.y(),cell.z());
            if(level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)
                    ||level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null
                    ||instance.rooms().stream().filter(room->room.bounds().contains(pos)).count()!=1
                    ||instance.playerStart().filter(pos::equals).isPresent()
                    ||instance.exit().filter(pos::equals).isPresent()
                    ||instance.carvedConnections().stream().anyMatch(bounds->bounds.contains(pos))
                    ||instance.encounters().stream().anyMatch(e->e.markers().stream().anyMatch(m->m.position().equals(pos))))continue;
            var key=net.minecraft.resources.ResourceLocation.parse(placement.metal().oreId());
            if(net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(key)
                    &&level.getBlockState(pos).is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(key))
                    &&level.getBlockEntity(pos)==null)observed.add(placement);
        }
        return List.copyOf(observed);
    }
    /** Stricter, bounded candidate view for future workforce admission.
     * Historical receipts and replaced ore cannot qualify. This is not an
     * extraction authorization or a crash-atomic inventory transfer. */
    public static List<GateDepositPlan.Placement> originalOreCandidates(ServerLevel level,UUID id){
        if(level==null||id==null||!level.getServer().isSameThread())return List.of();
        var observed=observedOreCells(level,id);
        if(observed.isEmpty())return List.of();
        var ledger=GateDepositLedger.get(level.getServer());
        return observed.stream().filter(p->ledger.originalCandidate(id,p.cell())).toList();
    }
    private NativeGateDepositContext(){}
}
