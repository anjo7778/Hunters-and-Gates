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

/** Only explicitly authored, reviewed local ore cells are transformed into world positions. */
public final class NativeMineGallery {
    public static final ResourceLocation TEMPLATE=ResourceLocation.parse("huntersgates:gates/ore_gallery");
    public static final Vec3i SIZE=new Vec3i(15,7,13);
    public record Layout(ResourceLocation template,Vec3i size,List<BlockPos> cells){
        public Layout {
            cells=List.copyOf(cells);
            if(size.getX()>33||size.getY()>33||size.getZ()>33||cells.size()!=32
                ||new HashSet<>(cells).size()!=32||cells.stream().anyMatch(p->p.getX()<=0||p.getY()<=0||p.getZ()<=0
                ||p.getX()>=size.getX()-1||p.getY()>=size.getY()-1||p.getZ()>=size.getZ()-1))
                throw new IllegalArgumentException("Invalid approved gallery layout "+template);
        }
    }
    private static Layout layout(String path,int x,int y,int z,int firstZ){
        var cells=new ArrayList<BlockPos>(32);
        for(int px:new int[]{2,x-3})for(int py=1;py<=4;py++)for(int pz=firstZ;pz<firstZ+4;pz++)
            cells.add(new BlockPos(px,py,pz));
        return new Layout(ResourceLocation.fromNamespaceAndPath("huntersgates","gates/"+path),new Vec3i(x,y,z),cells);
    }
    private static final List<Layout> LAYOUTS=List.of(
        layout("ore_gallery",15,7,13,3),
        layout("mithril_crypt",19,9,19,4),
        layout("adamantite_vault",23,11,21,4),
        layout("orichalcum_den",27,15,25,4),
        layout("aetherium_vault",29,13,27,4)
    );
    public static final List<BlockPos> LOCAL_CELLS=LAYOUTS.getFirst().cells();
    public static Optional<Layout> findLayout(ResourceLocation id){return LAYOUTS.stream().filter(l->l.template().equals(id)).findFirst();}
    public static List<Layout> layouts(){return LAYOUTS;}
    public record ApprovedRoom(BlockPos anchor,List<BlockPos> cells){
        public ApprovedRoom {cells=List.copyOf(cells);}
    }
    public static Optional<ApprovedRoom> resolve(ServerLevel level,DungeonInstanceSavedData.PlacedRoom room){
        if(level==null||room==null||!level.getServer().isSameThread())return Optional.empty();
        var layout=findLayout(room.structureId()).orElse(null);
        if(layout==null)return Optional.empty();
        var prep=DungeonTemplatePlacer.prepare(level,layout.template(),room.bounds().min(),room.rotation());
        if(!prep.success()||prep.template()==null)return Optional.empty();
        var template=prep.template();
        if(!layout.size().equals(template.sourceSize())
            ||!room.bounds().min().equals(template.worldBounds().min())
            ||!room.bounds().max().equals(template.worldBounds().max()))return Optional.empty();
        var cells=new ArrayList<BlockPos>(32);
        for(var local:layout.cells()){
            if(!template.containsRelative(local))return Optional.empty();
            var world=template.transformRelative(local);
            if(!room.bounds().contains(world))return Optional.empty();
            cells.add(world);
        }
        if(new HashSet<>(cells).size()!=layout.cells().size())return Optional.empty();
        return Optional.of(new ApprovedRoom(room.bounds().min(),cells));
    }
    /** Preserve the verified D-only fixture API. */
    public static GateDepositService.Result afterGeneration(ServerLevel level,
            DungeonRuntimeGenerator.GenerationResult result,int actualNativeThreat){
        return afterGeneration(level,result,actualNativeThreat,TEMPLATE);
    }
    /** Require the exact reviewed template for the caller's native rank definition. */
    public static GateDepositService.Result afterGeneration(ServerLevel level,
            DungeonRuntimeGenerator.GenerationResult result,int actualNativeThreat,ResourceLocation expectedTemplate){
        var invalid=new GateDepositService.Result(GateDepositService.Status.INVALID_CONTEXT,0,0);
        if(level==null||result==null||result.instanceId()==null||!level.getServer().isSameThread()
            ||actualNativeThreat<1||actualNativeThreat>9||findLayout(expectedTemplate).isEmpty())return invalid;
        var instance=DungeonInstanceSavedData.get(level).getInstance(result.instanceId()).orElse(null);
        if(!NativeGateDepositContext.matchesGeneration(instance,result)
            ||!level.dimension().equals(instance.dimension()))return invalid;
        var rooms=instance.rooms().stream().filter(room->expectedTemplate.equals(room.structureId())).toList();
        if(rooms.isEmpty())return new GateDepositService.Result(GateDepositService.Status.NO_DEPOSIT,0,0);
        if(rooms.size()!=1)return invalid;
        var approved=resolve(level,rooms.getFirst()).orElse(null);
        if(approved==null)return invalid;
        return NativeGateDepositContext.afterGeneration(level,result,actualNativeThreat,approved.anchor(),approved.cells());
    }
    private NativeMineGallery(){}
}
