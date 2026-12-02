package com.huntersandgates.equipment;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.data.DungeonDataTypes;
import static com.huntersandgates.equipment.GateDepositPlan.Cell;
import static com.huntersandgates.equipment.UpperOreFaceSurvey.*;

/** Exact loaded native normal-room template survey. Does not ship or modify donor structures. */
public final class NativeUpperRoomTemplates {
    private static final Map<String,Set<String>> NORMAL=Map.of(
        "slrdungeons:demon_kingdoms_deep",Set.of("warren","vault","arena","bend","hall","gallery","causeway"),
        "slrdungeons:kamishs_ember",Set.of("bend","vault","gallery","hall","arena","warren","causeway"),
        "slrdungeons:the_absolute_being",Set.of("gallery","causeway","bend","warren","hall","vault","arena"));
    private static final Map<String,String> PREFIX=Map.of(
        "slrdungeons:demon_kingdoms_deep","demon_kingdom",
        "slrdungeons:kamishs_ember","primordial_dragon_tomb",
        "slrdungeons:the_absolute_being","the_absolute_being");
    private static final Set<String> SUBSTRATE=Set.of("stone","deepslate","tuff","andesite");
    // Only static full, non-hazardous vanilla blocks are retained as floor
    // support. Do not replace them, and never infer support from a name alone.
    private static final Set<String> UNSAFE_FLOORS=Set.of(
        "magma_block","tnt","slime_block","honey_block","ice","packed_ice","blue_ice","frosted_ice",
        "soul_sand","soul_soil","dried_kelp_block","sponge","wet_sponge","redstone_block",
        "sculk","sculk_catalyst","sculk_shrieker","sculk_sensor","calibrated_sculk_sensor",
        "cactus","powder_snow","respawn_anchor","nether_portal","end_portal","end_gateway");
    public record Snapshot(Size size,Map<Cell,Kind> blocks,List<Exclusion> exclusions){
        public Snapshot{blocks=Map.copyOf(blocks);exclusions=List.copyOf(exclusions);}
    }
    public static Optional<ResourceLocation> approvedDefinition(ResourceLocation dungeon,ResourceLocation structure){
        if(dungeon==null||structure==null||!"slrdungeons".equals(structure.getNamespace()))return Optional.empty();
        var prefix=PREFIX.get(dungeon.toString());var rooms=NORMAL.get(dungeon.toString());
        if(prefix==null||rooms==null||!structure.getPath().startsWith(prefix+"_"))return Optional.empty();
        var suffix=structure.getPath().substring(prefix.length()+1);
        if(!rooms.contains(suffix))return Optional.empty();
        // These are candidate names, not placement permission. Additional
        // normal templates seen in other native layout seeds must resolve
        // to the exact loaded pilot definition and retain its real NORMAL role.
        var id=ResourceLocation.fromNamespaceAndPath("slrdungeons",dungeon.getPath()+"_"+suffix);
        var definition=DungeonDataManager.snapshot().room(id).orElse(null);
        return definition!=null&&definition.structure().equals(structure)&&definition.role().name().equalsIgnoreCase("normal")
            ?Optional.of(id):Optional.empty();
    }
    public static Kind classify(BlockState state){
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if(id==null||!"minecraft".equals(id.getNamespace())||state.hasBlockEntity()||!state.getFluidState().isEmpty())
            return Kind.UNSAFE;
        String path=id.getPath();
        if(state.is(Blocks.AIR)||state.is(Blocks.CAVE_AIR))return Kind.AIR;
        if(UNSAFE_FLOORS.contains(path)||state.getBlock() instanceof FallingBlock
            ||path.endsWith("_ore")||path.endsWith("_leaves")||path.endsWith("_wool")||path.endsWith("_coral_block")
            ||path.endsWith("_infested")||path.startsWith("infested_"))return Kind.UNSAFE;
        // Actual collision and top-face support, including palette properties.
        if(!Block.isShapeFullBlock(state.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO))
            ||!state.isFaceSturdy(EmptyBlockGetter.INSTANCE,BlockPos.ZERO,Direction.UP))return Kind.UNSAFE;
        return SUBSTRATE.contains(path)?Kind.SUBSTRATE:Kind.FULL_SUPPORT;
    }
    private static Kind classifyPalette(CompoundTag tag){
        var id=ResourceLocation.tryParse(tag.getString("Name"));
        if(id==null||!BuiltInRegistries.BLOCK.containsKey(id))return Kind.UNSAFE;
        var state=NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),tag);
        // Native read can silently substitute a default or ignore an unknown
        // property. Require the exact canonical round trip, otherwise unsafe.
        if(!NbtUtils.writeBlockState(state).equals(tag))return Kind.UNSAFE;
        return classify(state);
    }
    private static Cell cell(DungeonDataTypes.Int3 p){return new Cell(p.x(),p.y(),p.z());}
    private static Cell pos(ListTag p){
        if(p.size()!=3||p.getElementType()!=Tag.TAG_INT)throw new IllegalArgumentException("Invalid native block position");
        return new Cell(p.getInt(0),p.getInt(1),p.getInt(2));
    }
    private static Exclusion protect(Cell a,Cell b){
        return new Exclusion(new Cell(a.x()-1,a.y()-1,a.z()-1),new Cell(b.x()+1,b.y()+1,b.z()+1));
    }
    public static Optional<Snapshot> read(ServerLevel level,ResourceLocation dungeon,ResourceLocation structure){
        var approved=approvedDefinition(dungeon,structure).orElse(null);
        if(approved==null)return Optional.empty();
        var definition=DungeonDataManager.snapshot().room(approved).orElse(null);
        if(definition==null||!definition.structure().equals(structure)||!definition.role().name().equalsIgnoreCase("normal"))return Optional.empty();
        try{
            var template=level.getServer().getStructureManager().get(structure).orElse(null);
            if(template==null)return Optional.empty();
            var dim=template.getSize();var size=new Size(dim.getX(),dim.getY(),dim.getZ());
            if(size.x()>32||size.y()>16||size.z()>32||!cell(definition.origin()).equals(new Cell(0,0,0))
                ||!cell(definition.size()).equals(new Cell(size.x(),size.y(),size.z())))return Optional.empty();
            var exclusions=new ArrayList<Exclusion>();
            for(var marker:definition.markers()){var p=cell(marker.position());exclusions.add(protect(p,p));}
            for(var socket:definition.sockets()){
                DungeonDataTypes.Bounds3 bounds=null;
                for(var component:socket.getClass().getRecordComponents())
                    if(component.getAccessor().invoke(socket) instanceof DungeonDataTypes.Bounds3 b){
                        if(bounds!=null)return Optional.empty();bounds=b;
                    }
                if(bounds==null)return Optional.empty();
                exclusions.add(protect(cell(bounds.min()),cell(bounds.max())));
            }
            var tag=template.save(new CompoundTag());var palettes=new ArrayList<ListTag>();
            if(tag.contains("palettes",Tag.TAG_LIST)){
                var alternatives=tag.getList("palettes",Tag.TAG_LIST);
                if(alternatives.size()>16)return Optional.empty();
                for(Tag p:alternatives){if(!(p instanceof ListTag list))return Optional.empty();palettes.add(list);}
            }else if(tag.contains("palette",Tag.TAG_LIST))palettes.add(tag.getList("palette",Tag.TAG_COMPOUND));
            if(palettes.isEmpty())return Optional.empty();
            for(var palette:palettes)if(palette.isEmpty()||palette.size()>4096||palette.getElementType()!=Tag.TAG_COMPOUND)return Optional.empty();
            var entries=tag.getList("blocks",Tag.TAG_COMPOUND);
            if(entries.size()>MAX_VOLUME)return Optional.empty();
            var blocks=new HashMap<Cell,Kind>();
            for(Tag value:entries){
                var block=(CompoundTag)value;var p=pos(block.getList("pos",Tag.TAG_INT));
                if(!size.contains(p)||!block.contains("state",Tag.TAG_INT))return Optional.empty();
                int state=block.getInt("state");Kind kind=null;
                for(var palette:palettes){
                    if(state<0||state>=palette.size())return Optional.empty();
                    var variant=classifyPalette(palette.getCompound(state));
                    if(kind==null)kind=variant;else if(kind!=variant)kind=Kind.UNSAFE;
                }
                if(block.contains("nbt")){exclusions.add(protect(p,p));kind=Kind.UNSAFE;}
                if(blocks.putIfAbsent(p,kind)!=null)return Optional.empty();
            }
            if(exclusions.size()>MAX_PROTECTED)return Optional.empty();
            return Optional.of(new Snapshot(size,blocks,exclusions));
        }catch(ReflectiveOperationException|RuntimeException invalid){return Optional.empty();}
    }
    private NativeUpperRoomTemplates(){}
}
