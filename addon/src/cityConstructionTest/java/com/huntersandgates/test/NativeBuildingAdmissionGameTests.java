package com.huntersandgates.test;

import com.huntersandgates.cityprovider.NativeClipboardAdmission;
import java.util.List;
import me.daddychurchill.CityWorld.worldgen.ExternalConstructionMask;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native block-state/rotation policy controls; physical original-building proof is separate. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeBuildingAdmissionGameTests {
    private static ExternalConstructionMask mask(int rejectedX,int rejectedZ){return new ExternalConstructionMask(){
        public String fingerprint(){return "0".repeat(64);}public boolean blocksBuildings(int x,int z){return x==rejectedX&&z==rejectedZ;}
        public boolean blocksRoads(int x,int z){return false;}public boolean forcedRoad(int x,int z){return false;}
    };}
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingPreflightReadsActualNativePaletteAndRotation(GameTestHelper h){
        h.assertTrue(me.daddychurchill.CityWorld.Clipboard.Clipboard.class.getName().equals("me.daddychurchill.CityWorld.Clipboard.Clipboard"),"The actual native clipboard class and its required placement mixin must link");
        var settings=new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90).setMirror(Mirror.LEFT_RIGHT)
                .addProcessor(new RuleProcessor(List.of(new ProcessorRule(new BlockMatchTest(Blocks.STONE),AlwaysTrueTest.INSTANCE,Blocks.DIAMOND_BLOCK.defaultBlockState()))));
        var origin=h.absolutePos(new BlockPos(4,8,4));
        var raw=List.of(new StructureTemplate.StructureBlockInfo(new BlockPos(1,0,2),Blocks.STONE.defaultBlockState(),null),
                new StructureTemplate.StructureBlockInfo(new BlockPos(2,0,3),Blocks.OAK_STAIRS.defaultBlockState(),null));
        var processed=StructureTemplate.processBlockInfos(h.getLevel(),origin,origin,settings,raw,new StructureTemplate());
        h.assertTrue(processed.size()==2&&processed.getFirst().state().is(Blocks.DIAMOND_BLOCK),"Use actual original native processor substitution");
        for(int i=0;i<raw.size();i++)h.assertTrue(processed.get(i).pos().equals(StructureTemplate.calculateRelativePosition(settings,raw.get(i).pos()).offset(origin)),"Actual native transformed world coordinates");
        var box=new BoundingBox(origin.getX()-8,origin.getY()-1,origin.getZ()-8,origin.getX()+8,origin.getY()+4,origin.getZ()+8);
        h.assertTrue(NativeClipboardAdmission.validateProcessed(mask(100,100),box,-64,320,settings,processed)==2,"Every actual substituted/rotated structural block is inspected");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingWholeFootprintRejectsAReservationBetweenItsCorners(GameTestHelper h){
        var box=new BoundingBox(0,70,0,47,90,47);boolean denied=false;
        try{NativeClipboardAdmission.requireFootprint(mask(1,1),box,-64,320);}catch(IllegalStateException expected){denied=true;}
        h.assertTrue(denied,"A reserved middle road/rail/facility chunk cannot hide between four unreserved corners");
        NativeClipboardAdmission.requireFootprint(mask(100,100),box,-64,320);h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingRejectsALateProcessedBlockOutsideItsNativeEnvelope(GameTestHelper h){
        var box=new BoundingBox(0,70,0,15,90,15);var first=new StructureTemplate.StructureBlockInfo(new BlockPos(1,80,1),Blocks.STONE.defaultBlockState(),null);
        var escaped=new StructureTemplate.StructureBlockInfo(new BlockPos(16,80,1),Blocks.OAK_STAIRS.defaultBlockState(),null);boolean denied=false;
        try{NativeClipboardAdmission.validateProcessed(mask(100,100),box,-64,320,new StructurePlaceSettings(),List.of(first,escaped));}catch(IllegalStateException expected){denied=true;}
        h.assertTrue(denied,"Complete final processor output is checked before any native placement write");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingVerticalTranslationKeepsNativeRowsAndRejectsTheCeiling(GameTestHelper h){
        var logical=new BoundingBox(0,70,0,15,90,15);
        var row=new StructureTemplate.StructureBlockInfo(new BlockPos(1,80,1),Blocks.OAK_STAIRS.defaultBlockState(),null);
        var rows=List.of(row);var settings=new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90);
        var shifted=NativeClipboardAdmission.translatedBounds(logical,200);
        h.assertTrue(NativeClipboardAdmission.validateProcessed(mask(100,100),shifted,-64,320,settings,rows,200)==1,
                "Native logical rows are checked at their final translated world height");
        h.assertTrue(row.pos().getY()==80&&rows.getFirst()==row,"Validation must preserve the original native processor output");
        boolean denied=false;
        try{NativeClipboardAdmission.requireFootprint(mask(100,100),NativeClipboardAdmission.translatedBounds(logical,230),-64,320);}
        catch(IllegalStateException expected){denied=true;}
        h.assertTrue(denied,"A logical template that fits must still be denied when the native city shift crosses the actual world ceiling");
        h.assertTrue(me.daddychurchill.CityWorld.worldgen.ShiftedRegion.shiftOf(h.getLevel())==0,
                "An ordinary actual level has no native shift; translated-world integration remains a full-world check");
        h.succeed();
    }
    private static final class AdjacentCities implements ExternalConstructionMask,com.huntersandgates.cityprovider.GeographicConstructionPolicy {
        public String fingerprint(){return "0".repeat(64);}public boolean geographic(){return true;}
        public boolean blocksBuildings(int x,int z){return false;}public boolean blocksRoads(int x,int z){return false;}
        public boolean forcedRoad(int x,int z){return false;}public int siteKey(int x,int z){return x==0?0:1;}
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingCannotBridgeTwoIndependentlyAdmittedCities(GameTestHelper h){
        var mask=new AdjacentCities();boolean denied=false;
        try{NativeClipboardAdmission.requireFootprint(mask,new BoundingBox(0,70,0,31,90,15),-64,320);}
        catch(IllegalStateException expected){denied=true;}
        h.assertTrue(denied,"Two separately admitted chunks are not permission for one building to cross a city/country boundary");
        NativeClipboardAdmission.requireFootprint(mask,new BoundingBox(0,70,0,15,90,15),-64,320);h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingProceduralSinkChecksFinalStateAndWorldPosition(GameTestHelper h){
        h.assertTrue(me.daddychurchill.CityWorld.Support.PlatMap.class.getName().endsWith("PlatMap")
                &&me.daddychurchill.CityWorld.Support.InitialBlocks.class.getName().endsWith("InitialBlocks")
                &&net.minecraft.server.level.WorldGenRegion.class.getName().endsWith("WorldGenRegion"),
                "All original dispatch and final-write sink classes must link their required mixins");
        var box=new BoundingBox(0,-64,0,15,319,15);var state=Blocks.OAK_STAIRS.defaultBlockState().rotate(Rotation.CLOCKWISE_90);
        com.huntersandgates.cityprovider.NativeProceduralAdmission.validateFinalBlock(box,-64,320,new BlockPos(15,319,15),state);
        int denied=0;
        for(var at:List.of(new BlockPos(16,80,1),new BlockPos(1,320,1))){
            try{com.huntersandgates.cityprovider.NativeProceduralAdmission.validateFinalBlock(box,-64,320,at,state);}
            catch(IllegalStateException expected){denied++;}
        }
        try{com.huntersandgates.cityprovider.NativeProceduralAdmission.validateFinalBlock(box,-64,320,new BlockPos(16,80,1),Blocks.AIR.defaultBlockState());}
        catch(IllegalStateException expected){denied++;}
        h.assertTrue(denied==3,"Final procedural blocks and adjacent air clears must respect the complete admitted building, including translated height");
        com.huntersandgates.cityprovider.NativeProceduralAdmission.validateFinalBlock(box,-64,320,new BlockPos(1,320,1),Blocks.AIR.defaultBlockState());
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingDeclinedFootprintSkipsOriginalWritesAndPreservesOuterScope(GameTestHelper h){
        var outer=new BoundingBox(0,-64,0,47,319,47);int[] writes={0};
        try(var accepted=com.huntersandgates.cityprovider.NativeProceduralAdmission.enterFootprint(mask(100,100),outer,-64,320)){
            try(var declined=com.huntersandgates.cityprovider.NativeProceduralAdmission.enterFootprint(mask(1,1),outer,-64,320)){
                declined.call(()->{writes[0]++;throw new AssertionError("A declined native operation must never write");});
                declined.close(); // Exact declined cleanup is idempotent and leaves the outer scope intact.
            }
            boolean escaped=false;
            try{com.huntersandgates.cityprovider.NativeProceduralAdmission.beforeWrite(new BlockPos(48,70,0),Blocks.STONE.defaultBlockState());}
            catch(IllegalStateException expected){escaped=true;}
            h.assertTrue(escaped,"A declined inner building cannot retire its accepted caller's final-write guard");
            accepted.call(()->writes[0]++);
        }
        h.assertTrue(writes[0]==1,"Reservation denial must return normally, invoke no original native writes, and preserve an independent admitted operation");
        com.huntersandgates.cityprovider.NativeProceduralAdmission.beforeWrite(new BlockPos(48,70,0),Blocks.STONE.defaultBlockState());
        h.assertTrue(!NativeClipboardAdmission.allowsFootprint(new AdjacentCities(),new BoundingBox(0,70,0,31,90,15),-64,320),
                "A separate-city refusal follows the same nonwriting native admission result");
        boolean corrupt=false;try{NativeClipboardAdmission.allowsFootprint(null,outer,-64,320);}catch(NullPointerException expected){corrupt=true;}
        h.assertTrue(corrupt,"Expected geometry refusal must not swallow unrelated broken native call state");h.succeed();
    }

}
