package com.huntersandgates.test.client;

import com.huntersandgates.equipment.*;
import com.huntersandgates.equipment.GateDepositPlan.Cell;
import com.huntersandgates.equipment.UpperOreFaceSurvey.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.data.DungeonDataTypes;

/**
 * Read existing native room templates in the disposable survey. Never copy
 * templates into the addon, prepare chunks, write blocks or approve deposits.
 */
final class ExpansionOreFaceTemplateProbe {
    private static final Set<String> SUBSTRATES=Set.of("minecraft:stone","minecraft:deepslate","minecraft:tuff","minecraft:andesite");
    private static final Set<String> FULL_SUPPORT=Set.of(
        "minecraft:stone_bricks","minecraft:mossy_stone_bricks","minecraft:cracked_stone_bricks",
        "minecraft:cobblestone","minecraft:mossy_cobblestone","minecraft:polished_andesite",
        "minecraft:polished_deepslate","minecraft:deepslate_bricks","minecraft:deepslate_tiles",
        "minecraft:blackstone","minecraft:polished_blackstone","minecraft:polished_blackstone_bricks",
        "minecraft:nether_bricks","minecraft:red_nether_bricks","minecraft:obsidian",
        "minecraft:sandstone","minecraft:smooth_sandstone","minecraft:chiseled_sandstone",
        "minecraft:quartz_block","minecraft:smooth_quartz","minecraft:quartz_bricks","minecraft:end_stone","minecraft:end_stone_bricks");
    private static final int MAX_PALETTES=16,MAX_STATES=4096;
    private static Kind classify(CompoundTag state){
        String name=state.getString("Name");
        if(name.equals("minecraft:air")||name.equals("minecraft:cave_air"))return Kind.AIR;
        if(SUBSTRATES.contains(name))return Kind.SUBSTRATE;
        return FULL_SUPPORT.contains(name)?Kind.FULL_SUPPORT:Kind.UNSAFE;
    }
    private static Cell cell(DungeonDataTypes.Int3 p){return new Cell(p.x(),p.y(),p.z());}
    private static Cell localPos(ListTag tag){
        if(tag.size()!=3||tag.getElementType()!=Tag.TAG_INT)throw new IllegalStateException("Invalid native template position");
        return new Cell(tag.getInt(0),tag.getInt(1),tag.getInt(2));
    }
    private static List<ListTag> palettes(CompoundTag tag){
        var result=new ArrayList<ListTag>();
        if(tag.contains("palettes",Tag.TAG_LIST)){
            var alternatives=tag.getList("palettes",Tag.TAG_LIST);
            if(alternatives.size()>MAX_PALETTES)throw new IllegalStateException("Too many native template palettes");
            for(Tag value:alternatives){
                if(!(value instanceof ListTag list))throw new IllegalStateException("Invalid native palette");
                result.add(list);
            }
        }else if(tag.contains("palette",Tag.TAG_LIST))result.add(tag.getList("palette",Tag.TAG_COMPOUND));
        if(result.isEmpty())throw new IllegalStateException("Native template has no block palette");
        for(var palette:result)if(palette.isEmpty()||palette.size()>MAX_STATES||palette.getElementType()!=Tag.TAG_COMPOUND)
            throw new IllegalStateException("Native template palette out of bounds");
        return result;
    }
    private static Map<String,Object> surveyOne(ServerLevel level,String definitionId,String templateId){
        var definition=DungeonDataManager.snapshot().room(ResourceLocation.parse(definitionId)).orElseThrow();
        var id=ResourceLocation.parse(templateId);
        if(!definition.structure().equals(id))throw new IllegalStateException("Preview and loaded room disagree: "+definitionId);
        var template=level.getServer().getStructureManager().get(id).orElseThrow(
            ()->new IllegalStateException("Actual native structure missing: "+id));
        var dim=template.getSize();
        var dims=List.of(dim.getX(),dim.getY(),dim.getZ());
        var base=new LinkedHashMap<String,Object>();
        base.put("definition",definitionId);base.put("template",templateId);base.put("size",dims);
        base.put("candidate_count",0);base.put("faces",List.of());
        base.put("placement_approved",false);
        Size size;
        try{size=new Size(dim.getX(),dim.getY(),dim.getZ());}
        catch(IllegalArgumentException e){base.put("status","unsupported_volume");return Map.copyOf(base);}
        if(!cell(definition.origin()).equals(new Cell(0,0,0))
            ||!cell(definition.size()).equals(new Cell(size.x(),size.y(),size.z()))){
            base.put("status","unsupported_origin_or_size");return Map.copyOf(base);
        }
        var protectedAreas=new ArrayList<Exclusion>();
        for(var marker:definition.markers()){
            var pos=cell(marker.position());protectedAreas.add(new Exclusion(pos,pos));
        }
        // Locate the native socket's actual bounds record, without guessing
        // field names or accepting unrecognized door geometry.
        for(var socket:definition.sockets()){
            try{
                DungeonDataTypes.Bounds3 bounds=null;
                for(var component:socket.getClass().getRecordComponents()){
                    if(component.getAccessor().invoke(socket) instanceof DungeonDataTypes.Bounds3 b){
                        if(bounds!=null)throw new IllegalStateException("Ambiguous native socket bounds");
                        bounds=b;
                    }
                }
                if(bounds==null){base.put("status","unsupported_socket");return Map.copyOf(base);}
                protectedAreas.add(new Exclusion(cell(bounds.min()),cell(bounds.max())));
            }catch(ReflectiveOperationException|RuntimeException failure){
                base.put("status","unsupported_socket");return Map.copyOf(base);
            }
        }
        var tag=template.save(new CompoundTag());
        var palettes=palettes(tag);
        var blocks=tag.getList("blocks",Tag.TAG_COMPOUND);
        if(blocks.size()>UpperOreFaceSurvey.MAX_VOLUME)throw new IllegalStateException("Native template block count exceeds survey bound");
        var cells=new HashMap<Cell,Kind>();
        for(Tag value:blocks){
            var block=(CompoundTag)value;
            var pos=localPos(block.getList("pos",Tag.TAG_INT));
            if(!size.contains(pos)||!block.contains("state",Tag.TAG_INT))throw new IllegalStateException("Invalid native block metadata");
            int state=block.getInt("state");
            Kind kind=null;
            for(var palette:palettes){
                if(state<0||state>=palette.size())throw new IllegalStateException("Invalid native block palette index");
                var variant=classify(palette.getCompound(state));
                if(kind==null)kind=variant;
                else if(kind!=variant)kind=Kind.UNSAFE;
            }
            if(block.contains("nbt")){
                protectedAreas.add(new Exclusion(pos,pos));kind=Kind.UNSAFE;
            }
            if(cells.putIfAbsent(pos,kind)!=null)throw new IllegalStateException("Duplicate native template block");
        }
        if(protectedAreas.size()>UpperOreFaceSurvey.MAX_PROTECTED){
            base.put("status","unsupported_protection_count");return Map.copyOf(base);
        }
        var faces=UpperOreFaceSurvey.survey(size,cells,protectedAreas);
        base.put("status","surveyed");
        base.put("palette_count",palettes.size());base.put("protected_count",protectedAreas.size());
        var anchor=size.anchor();base.put("anchor",List.of(anchor.x(),anchor.y(),anchor.z()));
        base.put("candidate_count",faces.size());
        base.put("faces",faces.stream().map(f->Map.<String,Object>of(
            "pos",List.of(f.ore().x(),f.ore().y(),f.ore().z()),"facing",f.facing().name())).toList());
        return Map.copyOf(base);
    }
    static List<Map<String,Object>> run(ServerLevel level,List<Map<String,String>> geometry){
        var reviewed=new LinkedHashMap<String,Map<String,Object>>();
        for(var room:geometry){
            if(!"normal".equals(room.get("role")))continue;
            String definition=Objects.requireNonNull(room.get("definitionId"),"Normal room definition");
            String template=Objects.requireNonNull(room.get("structureId"),"Normal room structure");
            if(!reviewed.containsKey(definition))reviewed.put(definition,surveyOne(level,definition,template));
            else if(!template.equals(reviewed.get(definition).get("template")))
                throw new IllegalStateException("Conflicting normal room structure identity: "+definition);
        }
        if(reviewed.isEmpty()||reviewed.size()>64)throw new IllegalStateException("No bounded normal room survey");
        return List.copyOf(reviewed.values());
    }
    private ExpansionOreFaceTemplateProbe(){}
}
