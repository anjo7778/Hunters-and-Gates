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
    private NativeGateDepositContext(){}
}
