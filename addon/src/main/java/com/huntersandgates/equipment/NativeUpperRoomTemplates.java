package com.huntersandgates.equipment;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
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
        "slrdungeons:demon_kingdoms_deep",Set.of("warren","vault","arena","bend","hall"),
        "slrdungeons:kamishs_ember",Set.of("bend","vault","gallery","hall","arena"),
        "slrdungeons:the_absolute_being",Set.of("gallery","causeway","bend","warren","hall"));
    private static final Map<String,String> PREFIX=Map.of(
        "slrdungeons:demon_kingdoms_deep","demon_kingdom",
        "slrdungeons:kamishs_ember","primordial_dragon_tomb",
        "slrdungeons:the_absolute_being","the_absolute_being");
    private static final Set<String> SUBSTRATE=Set.of("stone","deepslate","tuff","andesite");
    private static final Set<String> SUPPORT=Set.of(
        "stone_bricks","mossy_stone_bricks","cracked_stone_bricks","chiseled_stone_bricks",
        "smooth_stone","cobblestone","mossy_cobblestone","polished_andesite","granite","polished_granite","diorite","polished_diorite",
        "cobbled_deepslate","polished_deepslate","chiseled_deepslate","deepslate_bricks","cracked_deepslate_bricks",
        "deepslate_tiles","cracked_deepslate_tiles","blackstone","polished_blackstone","polished_blackstone_bricks",
        "cracked_polished_blackstone_bricks","chiseled_polished_blackstone","gilded_blackstone","basalt","polished_basalt","smooth_basalt",
        "nether_bricks","red_nether_bricks","cracked_nether_bricks","chiseled_nether_bricks","obsidian","crying_obsidian",
        "sandstone","smooth_sandstone","chiseled_sandstone","cut_sandstone","red_sandstone","smooth_red_sandstone","cut_red_sandstone",
        "quartz_block","smooth_quartz","quartz_bricks","quartz_pillar","chiseled_quartz_block","end_stone","end_stone_bricks",
        "purpur_block","purpur_pillar","polished_tuff","tuff_bricks","chiseled_tuff","chiseled_tuff_bricks");
    public record Snapshot(Size size,Map<Cell,Kind> blocks,List<Exclusion> exclusions){
        public Snapshot{blocks=Map.copyOf(blocks);exclusions=List.copyOf(exclusions);}
    }
    public static Optional<ResourceLocation> approvedDefinition(ResourceLocation dungeon,ResourceLocation structure){
        if(dungeon==null||structure==null||!"slrdungeons".equals(structure.getNamespace()))return Optional.empty();
        var prefix=PREFIX.get(dungeon.toString());var rooms=NORMAL.get(dungeon.toString());
        if(prefix==null||rooms==null||!structure.getPath().startsWith(prefix+"_"))return Optional.empty();
        var suffix=structure.getPath().substring(prefix.length()+1);
        return rooms.contains(suffix)?Optional.of(ResourceLocation.fromNamespaceAndPath("slrdungeons",dungeon.getPath()+"_"+suffix)):Optional.empty();
    }
    private static Kind classify(ResourceLocation id){
        if(id==null||!"minecraft".equals(id.getNamespace()))return Kind.UNSAFE;
        if(id.getPath().equals("air")||id.getPath().equals("cave_air"))return Kind.AIR;
        if(SUBSTRATE.contains(id.getPath()))return Kind.SUBSTRATE;
        return SUPPORT.contains(id.getPath())?Kind.FULL_SUPPORT:Kind.UNSAFE;
    }
    public static Kind classify(BlockState state){
        return state.hasBlockEntity()||!state.getFluidState().isEmpty()?Kind.UNSAFE:classify(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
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
                    var variant=classify(ResourceLocation.tryParse(palette.getCompound(state).getString("Name")));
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
