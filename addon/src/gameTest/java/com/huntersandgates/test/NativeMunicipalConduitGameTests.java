package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.country.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.*;

/** Original native ProtoChunk construction components, not commissioned
 * source/meter connections, generated network operation or restart acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMunicipalConduitGameTests {
    private record Fixture(RoadConstructionPlan roads,MunicipalConduitGeometry geometry,ChunkPos chunk){}
    @GameTest(template="empty",batch="huntersgates_municipal_conduit",timeoutTicks=240)
    public static void nativeConduitsWriteOnlyOriginalOwnChunkRoadCellsAndNeverRetrofit(GameTestHelper h){
        var f=fixture();var chunk=RoadFurnitureGameTests.chunk(h.getLevel(),f.chunk());
        RoadConstruction.build(chunk,f.roads());chunk.setData(RoadConstructionServer.CHUNK_PROOF,f.roads().fingerprint());
        var expected=f.geometry().cellsInChunk(f.chunk().x,f.chunk().z);long before=hash(chunk);
        var built=MunicipalConduitConstruction.build(chunk,f.geometry());
        h.assertTrue(built.electricityCells()>0&&built.waterCells()>0&&built.writes()>0&&built.writes()<=MunicipalConduitConstruction.MAX_WRITES,"Both actual finite native conduit channels were authored");
        for(var cell:expected)h.assertTrue(chunk.getBlockState(cell.position()).equals(MunicipalConduitConstruction.block(cell.channel())),"Every native cell matches its exact saved route/channel coordinate");
        var mask=new HashSet<BlockPos>();for(var cell:expected)mask.add(cell.position());
        var original=RoadFurnitureGameTests.chunk(h.getLevel(),f.chunk());RoadConstruction.build(original,f.roads());
        for(int x=f.chunk().getMinBlockX();x<=f.chunk().getMaxBlockX();x++)for(int z=f.chunk().getMinBlockZ();z<=f.chunk().getMaxBlockZ();z++)for(int y=-64;y<128;y++){
            var pos=new BlockPos(x,y,z);if(!mask.contains(pos))h.assertTrue(chunk.getBlockState(pos).equals(original.getBlockState(pos)),"The native conduit writer changes no other road or terrain block");
        }
        h.assertTrue(before!=hash(chunk)&&MunicipalConduitConstruction.build(chunk,f.geometry()).writes()==0,"Repeated same-feature input is content-idempotent without inventing a second construction");
        long saved=hash(chunk);chunk.setPersistedStatus(ChunkStatus.FEATURES);
        refuse(h,()->MunicipalConduitConstruction.build(chunk,f.geometry()));h.assertTrue(hash(chunk)==saved,"Already generated chunks cannot acquire utility pipes by retrofit");
        var noRoadProof=RoadFurnitureGameTests.chunk(h.getLevel(),f.chunk());long untouched=hash(noRoadProof);
        refuse(h,()->MunicipalConduitConstruction.build(noRoadProof,f.geometry()));h.assertTrue(hash(noRoadProof)==untouched,"Missing original road construction proof denies every write");
        h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_conduit",timeoutTicks=240)
    public static void nativeConduitPreflightPreservesActualChestBeforeAnyWrite(GameTestHelper h){
        var f=fixture();var chunk=RoadFurnitureGameTests.chunk(h.getLevel(),f.chunk());
        RoadConstruction.build(chunk,f.roads());chunk.setData(RoadConstructionServer.CHUNK_PROOF,f.roads().fingerprint());
        var pos=f.geometry().cellsInChunk(f.chunk().x,f.chunk().z).getLast().position();
        var state=Blocks.CHEST.defaultBlockState();chunk.setBlockState(pos,state,false);var chest=new ChestBlockEntity(pos,state);
        chest.setItem(0,new ItemStack(Items.DIAMOND,3));chunk.setBlockEntity(chest);long before=hash(chunk);
        refuse(h,()->MunicipalConduitConstruction.build(chunk,f.geometry()));
        h.assertTrue(hash(chunk)==before&&chunk.getBlockEntity(pos)==chest&&chest.getItem(0).is(Items.DIAMOND)&&chest.getItem(0).getCount()==3,
                "The original native container, exact inventory and all other own-chunk cells survive complete preflight denial");
        h.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_municipal_conduit",timeoutTicks=240)
    public static void nativeConduitExceptionalWriteRestoresOriginalUnpublishedChunk(GameTestHelper h){
        var f=fixture();var level=h.getLevel();var chunk=new FaultChunk(f.chunk(),level);
        chunk.setPersistedStatus(ChunkStatus.CARVERS);
        for(int x=f.chunk().getMinBlockX();x<=f.chunk().getMaxBlockX();x++)for(int z=f.chunk().getMinBlockZ();z<=f.chunk().getMaxBlockZ();z++)chunk.setBlockState(new BlockPos(x,70,z),Blocks.STONE.defaultBlockState(),false);
        RoadConstruction.build(chunk,f.roads());chunk.setData(RoadConstructionServer.CHUNK_PROOF,f.roads().fingerprint());
        var cells=f.geometry().cellsInChunk(f.chunk().x,f.chunk().z);chunk.fail=cells.get(cells.size()/2).position();long before=hash(chunk);
        refuse(h,()->MunicipalConduitConstruction.build(chunk,f.geometry()));
        h.assertTrue(chunk.injected&&hash(chunk)==before,"An exception after an actual native block mutation restores every attempted conduit cell before the failed own chunk is published");
        h.succeed();
    }
    private static final class FaultChunk extends ProtoChunk{
        BlockPos fail;boolean injected;
        FaultChunk(ChunkPos pos,net.minecraft.server.level.ServerLevel level){super(pos,UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);}
        @Override public BlockState setBlockState(BlockPos pos,BlockState state,boolean moved){
            var previous=super.setBlockState(pos,state,moved);
            if(fail!=null&&fail.equals(pos)&&(state.is(Blocks.COPPER_BLOCK)||state.is(Blocks.IRON_BLOCK))){fail=null;injected=true;throw new IllegalStateException("Declared component-only exception after native mutation");}
            return previous;
        }
    }
    private static Fixture fixture(){
        long seed=223;var countries=new CountryState(seed,new CountryConfig(2,1024,0,1_300_000,1_300_000));
        var terrain=CityTerrainSurvey.survey(seed,countries.countries(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var cities=CitySitePlan.of(seed,terrain.countries());var graph=RoadNetworkPlan.create(seed,terrain.countries(),cities,terrain);
        var infrastructure=InfrastructurePlan.create(seed,terrain.countries(),cities,terrain,graph,List.of(),true,true,true).withMunicipalServices();
        var access=RoadAccessPlanner.create(graph,List.of(),infrastructure,terrain.countries(),terrain);
        var roads=RoadConstructionPlan.create(graph,cities,terrain,access,List.of(),(x,z)->new CityTerrainSurvey.Heights(72,72));
        var routes=MunicipalDistributionRoutes.create(infrastructure,roads,graph,cities);var geometry=new MunicipalConduitGeometry(routes,roads);
        var start=geometry.corridor(routes.routes().getFirst().destination(),MunicipalConduitGeometry.Channel.ELECTRICITY).orElseThrow().getFirst();
        return new Fixture(roads,geometry,new ChunkPos(start));
    }
    private static void refuse(GameTestHelper h,Runnable action){boolean denied=false;try{action.run();}catch(IllegalStateException expected){denied=true;}h.assertTrue(denied,"The native unsafe construction must fail explicitly");}
    private static long hash(ProtoChunk chunk){
        long hash=0xcbf29ce484222325L;var pos=new BlockPos.MutableBlockPos();
        for(int y=-64;y<128;y++)for(int z=chunk.getPos().getMinBlockZ();z<=chunk.getPos().getMaxBlockZ();z++)for(int x=chunk.getPos().getMinBlockX();x<=chunk.getPos().getMaxBlockX();x++){
            pos.set(x,y,z);hash^=Block.getId(chunk.getBlockState(pos));hash*=0x100000001b3L;
        }
        return hash;
    }
}
