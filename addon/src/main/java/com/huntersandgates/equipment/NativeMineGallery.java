package com.huntersandgates.equipment;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonTemplatePlacer;

/**
 * Exact original authored mining gallery. Transforms approved template-local
 * deposit cells through SLR's native template geometry, never searches terrain.
 * Native generation callers must provide the actual gate threat.
 */
public final class NativeMineGallery {
    public static final ResourceLocation TEMPLATE=ResourceLocation.parse("huntersgates:gates/ore_gallery");
    public static final Vec3i SIZE=new Vec3i(15,7,13);
    public static final List<BlockPos> LOCAL_CELLS=localCells();
    public record ApprovedRoom(BlockPos anchor,List<BlockPos> cells){
        public ApprovedRoom {cells=List.copyOf(cells);}
    }
    private static List<BlockPos> localCells(){
        var result=new ArrayList<BlockPos>(32);
        for(int x:new int[]{2,12})for(int y=1;y<=4;y++)for(int z=3;z<=6;z++)
            result.add(new BlockPos(x,y,z));
        return List.copyOf(result);
    }
    public static Optional<ApprovedRoom> resolve(ServerLevel level,DungeonInstanceSavedData.PlacedRoom room){
        if(level==null||room==null||!level.getServer().isSameThread()||!TEMPLATE.equals(room.structureId()))
            return Optional.empty();
        var prep=DungeonTemplatePlacer.prepare(level,TEMPLATE,room.bounds().min(),room.rotation());
        if(!prep.success()||prep.template()==null)return Optional.empty();
        var template=prep.template();
        if(!SIZE.equals(template.sourceSize())
            ||!room.bounds().min().equals(template.worldBounds().min())
            ||!room.bounds().max().equals(template.worldBounds().max()))return Optional.empty();
        var cells=new ArrayList<BlockPos>(32);
        for(var local:LOCAL_CELLS){
            if(!template.containsRelative(local))return Optional.empty();
            var world=template.transformRelative(local);
            if(!room.bounds().contains(world))return Optional.empty();
            cells.add(world);
        }
        if(new HashSet<>(cells).size()!=LOCAL_CELLS.size())return Optional.empty();
        return Optional.of(new ApprovedRoom(room.bounds().min(),cells));
    }
    /** Only the explicitly authored gallery is eligible; zero or multiple matches cannot allocate. */
    public static GateDepositService.Result afterGeneration(ServerLevel level,
            DungeonRuntimeGenerator.GenerationResult result,int actualNativeThreat){
        var invalid=new GateDepositService.Result(GateDepositService.Status.INVALID_CONTEXT,0,0);
        if(level==null||result==null||result.instanceId()==null||!level.getServer().isSameThread()
            ||actualNativeThreat<1||actualNativeThreat>9)return invalid;
        var instance=DungeonInstanceSavedData.get(level).getInstance(result.instanceId()).orElse(null);
        if(!NativeGateDepositContext.matchesGeneration(instance,result)
            ||!level.dimension().equals(instance.dimension()))return invalid;
        var rooms=instance.rooms().stream().filter(room->TEMPLATE.equals(room.structureId())).toList();
        if(rooms.isEmpty())return new GateDepositService.Result(GateDepositService.Status.NO_DEPOSIT,0,0);
        if(rooms.size()!=1)return invalid;
        var approved=resolve(level,rooms.getFirst()).orElse(null);
        if(approved==null)return invalid;
        return NativeGateDepositContext.afterGeneration(level,result,actualNativeThreat,
            approved.anchor(),approved.cells());
    }
    private NativeMineGallery(){}
}
