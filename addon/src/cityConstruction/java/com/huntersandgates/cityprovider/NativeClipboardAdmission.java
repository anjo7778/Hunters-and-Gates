package com.huntersandgates.cityprovider;

import com.huntersandgates.cityprovider.mixin.CityWorldConstructionMaskAccess;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.ExternalConstructionMask;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Exact-call native structure preflight. No writer, cache, completion receipt or world owner. */
public final class NativeClipboardAdmission {
    public static final String POLICY="complete_post_palette_rotated_shifted_neighbor_influence_single_city_decline_v5";
    private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
    private record Scope(StructureTemplate template,ExternalConstructionMask mask,BoundingBox bounds,int minY,int maxY,int shift){}
    private NativeClipboardAdmission(){}
    public static boolean place(StructureTemplate template,ServerLevelAccessor world,BlockPos origin,StructurePlaceSettings settings,BooleanSupplier original){
        var server=world.getLevel();
        if(!(server.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator city)||!city.externalConstruction())return original.getAsBoolean();
        var mask=((CityWorldConstructionMaskAccess)(Object)city.getContext(server)).hg$constructionMask();
        if(!(mask instanceof GeographicConstructionPolicy geographic)||!geographic.geographic()){
            boolean requires=com.huntersandgates.worldgen.WorldCityServer.terrainFor(server).map(t->t.countries().stream().anyMatch(c->c.geography()!=null)).orElse(false);
            if(requires)throw new IllegalStateException("Geographic native building lacks its original bound construction mask");
            return original.getAsBoolean();
        }
        var size=template.getSize();if(size.getX()<1||size.getY()<1||size.getZ()<1)return original.getAsBoolean();
        int shift=me.daddychurchill.CityWorld.worldgen.ShiftedRegion.shiftOf(world);
        var bounds=translatedBounds(template.getBoundingBox(settings,origin),shift);
        return placeAdmitted(template,mask,bounds,server.getMinBuildHeight(),server.getMaxBuildHeight(),shift,original);
    }
    /** Exact-template inner scope: structural rows keep their original bounds,
     * while vanilla's one-block edge updates receive their own checked influence.
     * The enclosing procedural lot scope is restored on every exit. */
    public static boolean placeAdmitted(StructureTemplate template,ExternalConstructionMask mask,BoundingBox bounds,int minY,int maxY,int shift,BooleanSupplier original){
        Objects.requireNonNull(template);Objects.requireNonNull(original);
        if(!allowsFootprint(mask,bounds,minY,maxY))return false;
        var influence=placementInfluenceBounds(bounds,minY,maxY);
        try(var admitted=NativeProceduralAdmission.enterFootprint(mask,influence,minY,maxY)){
            return admitted.result(()->{
                var previous=CURRENT.get();CURRENT.set(new Scope(template,mask,bounds,minY,maxY,shift));
                try{return original.getAsBoolean();}finally{if(previous==null)CURRENT.remove();else CURRENT.set(previous);}
            });
        }
    }
    /** Original StructureTemplate.updateShapeAtEdge writes face-adjacent states
     * with UPDATE_NEIGHBORS cleared. No structural row gains this extra space. */
    public static BoundingBox placementInfluenceBounds(BoundingBox bounds,int minY,int maxY){
        return new BoundingBox(Math.subtractExact(bounds.minX(),1),Math.max(minY,Math.subtractExact(bounds.minY(),1)),Math.subtractExact(bounds.minZ(),1),
                Math.addExact(bounds.maxX(),1),Math.min(maxY-1,Math.addExact(bounds.maxY(),1)),Math.addExact(bounds.maxZ(),1));
    }
    public static BoundingBox translatedBounds(BoundingBox logical,int nativeShift){
        Objects.requireNonNull(logical);
        return new BoundingBox(logical.minX(),Math.addExact(logical.minY(),nativeShift),logical.minZ(),
                logical.maxX(),Math.addExact(logical.maxY(),nativeShift),logical.maxZ());
    }
    /** A planning refusal is expected input, distinct from corrupt native call state. */
    private static final class FootprintDeclined extends IllegalStateException {
        private FootprintDeclined(String message){super(message);}
    }
    public static boolean allowsFootprint(ExternalConstructionMask mask,BoundingBox box,int minY,int maxY){
        try{requireFootprint(mask,box,minY,maxY);return true;}
        catch(FootprintDeclined declined){return false;}
    }
    public static void requireFootprint(ExternalConstructionMask mask,BoundingBox box,int minY,int maxY){
        Objects.requireNonNull(mask);Objects.requireNonNull(box);
        // Native placement bounds are Minecraft bounds. Actual geographic admission
        // remains the original mask/country owner, whose projection has its own stricter bound.
        if(box.getXSpan()<1||box.getXSpan()>512||box.getZSpan()<1||box.getZSpan()>512||box.getYSpan()<1||box.getYSpan()>384
                ||box.minY()<minY||box.maxY()>=maxY||Math.abs((long)box.minX())>net.minecraft.world.level.Level.MAX_LEVEL_SIZE||Math.abs((long)box.maxX())>net.minecraft.world.level.Level.MAX_LEVEL_SIZE
                ||Math.abs((long)box.minZ())>net.minecraft.world.level.Level.MAX_LEVEL_SIZE||Math.abs((long)box.maxZ())>net.minecraft.world.level.Level.MAX_LEVEL_SIZE)throw new FootprintDeclined("Native building exceeds its complete admitted envelope");
        int sameSite=-1;
        for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++){
            if(mask.blocksBuildings(x,z))throw new FootprintDeclined("Complete native building footprint overlaps a road, rail, facility or unadmitted city chunk");
            if(mask instanceof GeographicConstructionPolicy geographic&&geographic.geographic()){
                int site=geographic.siteKey(x,z);
                if(site<0||(sameSite>=0&&sameSite!=site))throw new FootprintDeclined("Complete native building footprint must stay within its one original admitted city/country");
                sameSite=site;
            }
        }
    }
    public static List<StructureTemplate.StructureBlockInfo> processed(StructureTemplate template,StructurePlaceSettings settings,List<StructureTemplate.StructureBlockInfo> rows){
        var scope=CURRENT.get();if(scope==null||scope.template()!=template)return rows;
        validateProcessed(scope.mask(),scope.bounds(),scope.minY(),scope.maxY(),settings,rows,scope.shift());return rows;
    }
    /** Read the final original processor result and actual native mirror/rotation before the first write. */
    public static int validateProcessed(ExternalConstructionMask mask,BoundingBox bounds,int minY,int maxY,StructurePlaceSettings settings,List<StructureTemplate.StructureBlockInfo> rows){
        return validateProcessed(mask,bounds,minY,maxY,settings,rows,0);
    }
    /** Final bounds and native rows use the exact vertical translation supplied by the original wrapper. */
    public static int validateProcessed(ExternalConstructionMask mask,BoundingBox bounds,int minY,int maxY,StructurePlaceSettings settings,List<StructureTemplate.StructureBlockInfo> rows,int nativeShift){
        requireFootprint(mask,bounds,minY,maxY);Objects.requireNonNull(settings);Objects.requireNonNull(rows);
        if(rows.size()>1_048_576)throw new IllegalStateException("Native building exceeds its bounded processed block count");
        // The complete envelope above has already checked every intersecting chunk.
        // Inspect each final native row without repeating the same reservation query per block.
        int structural=0;
        for(var row:rows){
            Objects.requireNonNull(row);var original=row.pos();
            var at=new BlockPos(original.getX(),Math.addExact(original.getY(),nativeShift),original.getZ());
            if(!bounds.isInside(at)||at.getY()<minY||at.getY()>=maxY)
                throw new IllegalStateException("Final native palette/rotation escaped the complete admitted building footprint");
            var state=row.state().mirror(settings.getMirror()).rotate(settings.getRotation());
            if(!state.isAir()&&!state.is(Blocks.STRUCTURE_VOID))structural++;
        }
        return structural;
    }
}
