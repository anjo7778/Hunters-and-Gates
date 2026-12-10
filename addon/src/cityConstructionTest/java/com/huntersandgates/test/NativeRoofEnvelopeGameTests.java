package com.huntersandgates.test;

import com.huntersandgates.cityprovider.NativeClipboardAdmission;
import com.huntersandgates.cityprovider.NativeProceduralAdmission;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.Urban.OfficeBuildingLot;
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

/** Original native geometry API controls on detached chunks. The declared roof
 * fixture cannot substitute for the separate original-class/full-world proof. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeRoofEnvelopeGameTests {
    private static final class DeclaredRoof extends OfficeBuildingLot {
        DeclaredRoof(PlatMap map,int x,int z,boolean outset){
            super(map,x,z);roofStyle=outset?RoofStyle.OUTSET_BOX:RoofStyle.EDGED;
            roofFeature=RoofFeature.PLAIN;insetWallWE=1;insetWallNS=1;
        }
        void originalRoof(CityWorldGenerator context,InitialBlocks blocks,PlatMap map){
            var neighbors=new SurroundingFloors();neighbors.floors[1][1]=1;neighbors.floors[1][2]=1;neighbors.update();
            super.drawRoof(context,blocks,map.context,80,1,1,0,false,Material.STONE,neighbors);
        }
    }
    private record Fixture(CityWorldGenerator context,PlatMap map,DeclaredRoof lot,ChunkPos position,ProtoChunk chunk,InitialBlocks blocks){
        BoundingBox complete(){return NativeProceduralAdmission.completeBounds(lot,map,-64,320);}
        BoundingBox unextended(){return new BoundingBox(position.getMinBlockX(),-64,position.getMinBlockZ(),position.getMaxBlockX(),319,position.getMaxBlockZ());}
        int structuralBlocks(){int n=0;for(int y=80;y<=83;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++)if(!chunk.getBlockState(new BlockPos(position.getMinBlockX()+x,y,position.getMinBlockZ()+z)).isAir())n++;return n;}
        void draw(){lot.originalRoof(context,blocks,map);}
    }
    private static Fixture fixture(GameTestHelper h,boolean outset){
        var context=new CityWorldGenerator(9L,256,63,CityWorldGenerator.WorldStyle.MODERN,-64,319);
        var map=context.getPlatMap(29734,-9070);
        // Prospective native geometry only; not a world-published lot/identity.
        var position=new ChunkPos(map.originX+1024,map.originZ+1024);
        var lot=new DeclaredRoof(map,position.x,position.z,outset);
        var chunk=new ProtoChunk(position,UpgradeData.EMPTY,h.getLevel(),h.getLevel().registryAccess().registryOrThrow(Registries.BIOME),null);
        return new Fixture(context,map,lot,position,chunk,new InitialBlocks(context,chunk,position.x,position.z));
    }
    private static ExternalConstructionMask mask(int deniedX,int deniedZ){return new ExternalConstructionMask(){
        public String fingerprint(){return "0".repeat(64);}public boolean blocksBuildings(int x,int z){return x==deniedX&&z==deniedZ;}
        public boolean blocksRoads(int x,int z){return false;}public boolean forcedRoad(int x,int z){return false;}
    };}
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingNativeRoofEnvelopePreservesOriginalOutsetGeometry(GameTestHelper h){
        var f=fixture(h,true);var box=f.complete();var cp=f.position();
        h.assertTrue(f.lot().hgProceduralOverhangX()==1&&f.lot().hgProceduralOverhangZ()==1
                &&box.minX()==cp.getMinBlockX()-1&&box.maxX()==cp.getMaxBlockX()+1
                &&box.minZ()==cp.getMinBlockZ()-1&&box.maxZ()==cp.getMaxBlockZ()+1,"Original native OUTSET_BOX trim must be included before dispatch");
        try(var admission=NativeProceduralAdmission.enterFootprint(mask(100,100),box,-64,320)){admission.call(f::draw);}
        h.assertTrue(f.structuralBlocks()>=16&&f.lot().hgProceduralOverhangX()==1&&f.lot().hgProceduralOverhangZ()==1,"Original native roof actually writes structural blocks without changing its style/insets");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingNativeRoofEnvelopeReservedOverhangDeclinesBeforeOriginalWrites(GameTestHelper h){
        var f=fixture(h,true);var rejected=mask(f.position().x-1,f.position().z);
        h.assertTrue(NativeClipboardAdmission.allowsFootprint(rejected,f.unextended(),-64,320),"The old chunk-only envelope would incorrectly admit this actual native overhang");
        h.assertTrue(!NativeClipboardAdmission.allowsFootprint(rejected,f.complete(),-64,320),"The complete native envelope must see the neighboring reservation");
        int[] calls={0};try(var admission=NativeProceduralAdmission.enterFootprint(rejected,f.complete(),-64,320)){admission.call(()->{calls[0]++;f.draw();});}
        h.assertTrue(calls[0]==0&&f.structuralBlocks()==0,"Reservation denial must omit the whole original native roof before any structural write");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void geographicBuildingNativeRoofEnvelopeNormalRoofAndFinalEscapeGuardRemain(GameTestHelper h){
        h.assertTrue(com.huntersandgates.city.infrastructure.CoastalSurvey.class.getName().endsWith("CoastalSurvey"),"Required optional test-only coastal hooks must link with the actual existing planner");
        var f=fixture(h,false);var box=f.complete();var cp=f.position();
        h.assertTrue(f.lot().hgProceduralOverhangX()==0&&f.lot().hgProceduralOverhangZ()==0
                &&box.minX()==cp.getMinBlockX()&&box.maxX()==cp.getMaxBlockX()
                &&box.minZ()==cp.getMinBlockZ()&&box.maxZ()==cp.getMaxBlockZ(),"A native edged roof retains its original chunk-only extent");
        boolean denied=false;
        try(var admission=NativeProceduralAdmission.enterFootprint(mask(cp.x-1,cp.z),box,-64,320)){
            admission.call(f::draw);
            try{NativeProceduralAdmission.beforeWrite(new BlockPos(cp.getMinBlockX()-1,80,cp.getMinBlockZ()),Blocks.STONE.defaultBlockState());}
            catch(IllegalStateException expected){denied=true;}
        }
        h.assertTrue(f.structuralBlocks()>=16&&denied,"A normal original roof remains usable and a late unexpected final-world escape still fails");h.succeed();
    }
}
