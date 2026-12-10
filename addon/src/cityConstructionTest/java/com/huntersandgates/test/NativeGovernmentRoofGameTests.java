package com.huntersandgates.test;

import com.huntersandgates.cityprovider.NativeClipboardAdmission;
import com.huntersandgates.cityprovider.NativeProceduralAdmission;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.Urban.GovernmentBuildingLot;
import me.daddychurchill.CityWorld.Support.*;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.ExternalConstructionMask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.*;

/** Original native government roof calls on detached chunks, including the
 * actual failed ridge style. Full geographic construction remains mandatory. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeGovernmentRoofGameTests {
    private static final class DeclaredGovernmentRoof extends GovernmentBuildingLot {
        DeclaredGovernmentRoof(PlatMap map,int x,int z,String style){
            super(map,x,z);roofStyle=RoofStyle.valueOf(style);roofFeature=RoofFeature.PLAIN;
        }
        static String[] styles(){return java.util.Arrays.stream(RoofStyle.values()).map(Enum::name).toArray(String[]::new);}
        void originalRoof(CityWorldGenerator context,InitialBlocks blocks,PlatMap map){
            var neighbors=new SurroundingFloors();neighbors.floors[1][1]=1;neighbors.floors[1][2]=1;neighbors.update();
            // Native GovernmentBuildingLot itself applies its original higher/deeper offsets.
            super.drawRoof(context,blocks,map.context,80,insetWallNS,insetWallWE,0,false,Material.WHITE_WOOL,neighbors);
        }
    }
    private record Fixture(CityWorldGenerator context,PlatMap map,DeclaredGovernmentRoof lot,ChunkPos position,ProtoChunk chunk,InitialBlocks blocks){
        BoundingBox complete(){return NativeProceduralAdmission.completeBounds(lot,map,-64,320);}
        BoundingBox oldBounds(){return new BoundingBox(position.getMinBlockX(),-64,position.getMinBlockZ(),position.getMaxBlockX(),319,position.getMaxBlockZ());}
        int structuralBlocks(){int n=0;for(int y=80;y<112;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++)if(!chunk.getBlockState(new BlockPos(position.getMinBlockX()+x,y,position.getMinBlockZ()+z)).isAir())n++;return n;}
        void draw(){lot.originalRoof(context,blocks,map);}
    }
    private static Fixture fixture(GameTestHelper h,String style){
        var context=new CityWorldGenerator(9L,256,63,CityWorldGenerator.WorldStyle.MODERN,-64,319);
        var map=context.getPlatMap(29734,-9070);var position=new ChunkPos(map.originX+1024,map.originZ+1024);
        var lot=new DeclaredGovernmentRoof(map,position.x,position.z,style);
        var chunk=new ProtoChunk(position,UpgradeData.EMPTY,h.getLevel(),h.getLevel().registryAccess().registryOrThrow(Registries.BIOME),null);
        return new Fixture(context,map,lot,position,chunk,new InitialBlocks(context,chunk,position.x,position.z));
    }
    private static ExternalConstructionMask mask(int deniedX,int deniedZ){return new ExternalConstructionMask(){
        public String fingerprint(){return "0".repeat(64);}public boolean blocksBuildings(int x,int z){return x==deniedX&&z==deniedZ;}
        public boolean blocksRoads(int x,int z){return false;}public boolean forcedRoad(int x,int z){return false;}
    };}
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingGovernmentRoofInsetReproducesOldEscapeAndPreservesOriginal(GameTestHelper h){
        var old=fixture(h,"INSET_RIDGEBOX");boolean rejected=false;
        try(var scope=NativeProceduralAdmission.enterFootprint(mask(100,100),old.oldBounds(),-64,320)){
            scope.call(old::draw);
        }catch(IllegalStateException expected){rejected=expected.getMessage().contains("Final native procedural building block escaped");}
        h.assertTrue(rejected,"The actual original government ridge roof must reproduce its old chunk-only escape");
        var f=fixture(h,"INSET_RIDGEBOX");var cp=f.position();var box=f.complete();
        h.assertTrue(f.lot().hgProceduralOverhangX()==1&&f.lot().hgProceduralOverhangZ()==1
                &&box.minX()==cp.getMinBlockX()-1&&box.maxX()==cp.getMaxBlockX()+1
                &&box.minZ()==cp.getMinBlockZ()-1&&box.maxZ()==cp.getMaxBlockZ()+1,"Original native government roof inset and its trim must be checked before drawing");
        try(var scope=NativeProceduralAdmission.enterFootprint(mask(100,100),box,-64,320)){scope.call(f::draw);}
        h.assertTrue(f.structuralBlocks()>0,"The same original government roof writes real structural blocks under its complete checked envelope");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingGovernmentRoofReservationDeclinesBeforeOriginalWrites(GameTestHelper h){
        var f=fixture(h,"INSET_RIDGEBOX");var rejected=mask(f.position().x-1,f.position().z);
        h.assertTrue(NativeClipboardAdmission.allowsFootprint(rejected,f.oldBounds(),-64,320)
                &&!NativeClipboardAdmission.allowsFootprint(rejected,f.complete(),-64,320),"Government roof trim must see an actual neighboring reservation that the old bounds missed");
        int[] calls={0};try(var scope=NativeProceduralAdmission.enterFootprint(rejected,f.complete(),-64,320)){scope.call(()->{calls[0]++;f.draw();});}
        h.assertTrue(calls[0]==0&&f.structuralBlocks()==0,"Decline the complete original government roof before any native write");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingGovernmentRoofStylesRetainFinalEscapeGuard(GameTestHelper h){
        int styles=0;
        for(String style:DeclaredGovernmentRoof.styles()){
            var f=fixture(h,style);var box=f.complete();boolean rejected=false;
            h.assertTrue(f.lot().hgProceduralOverhangX()==(style.equals("OUTSET_BOX")?2:1)
                    &&f.lot().hgProceduralOverhangZ()==(style.equals("OUTSET_BOX")?2:1),"Original native roof offset has a finite style-derived bound: "+style);
            try(var scope=NativeProceduralAdmission.enterFootprint(mask(100,100),box,-64,320)){
                scope.call(f::draw);
                try{NativeProceduralAdmission.beforeWrite(new BlockPos(box.minX()-1,83,box.minZ()),Blocks.STONE.defaultBlockState());}
                catch(IllegalStateException expected){rejected=true;}
            }
            h.assertTrue(rejected,"Every original native style must retain final structural escape rejection: "+style);
            // Original plain FLATTOP deliberately adds no roof block: the native
            // generator draws its structural ceiling in the preceding phase.
            int blocks=f.structuralBlocks();
            h.assertTrue(style.equals("FLATTOP")?blocks==0:blocks>0,
                    "Preserve original plain roof behavior: "+style+" actual blocks="+blocks);styles++;
        }
        h.assertTrue(styles==16,"Every original native roof style must execute");h.succeed();
    }
}
