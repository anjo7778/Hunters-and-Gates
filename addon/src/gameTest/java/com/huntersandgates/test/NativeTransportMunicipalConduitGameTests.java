package com.huntersandgates.test;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.transport.service.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
/** Exact native road/conduit/facility/rail authoring order. No service operation,
 * rolling vehicle journey, natural generation or process restart is inferred. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeTransportMunicipalConduitGameTests {
    @GameTest(template="empty",batch="huntersgates_all_municipal_transport_writers",timeoutTicks=1200)
    public static void everyOriginalMunicipalChannelAndEndpointSurvivesTheCompleteNativeTransportWriterOrder(GameTestHelper h){
        var f=NativeMunicipalConduitGameTests.fixture();var infrastructure=f.infrastructure().withMunicipalDistribution();
        var layout=new MunicipalConduitNetworkLayout(infrastructure,f.roads(),f.graph(),f.cities());
        var rail=RailInfrastructurePlan.create(f.roads(),infrastructure);int cells=0,equipment=0,railChunks=0;
        for(var entry:layout.chunks().entrySet()){
            var coordinate=new ChunkPos((int)(entry.getKey()>>32),(int)(long)entry.getKey());var chunk=RoadFurnitureGameTests.chunk(h.getLevel(),coordinate);
            for(int x=coordinate.getMinBlockX();x<=coordinate.getMaxBlockX();x++)for(int z=coordinate.getMinBlockZ();z<=coordinate.getMaxBlockZ();z++)chunk.setBlockState(new BlockPos(x,0,z),Blocks.STONE.defaultBlockState(),false);
            RoadConstruction.build(chunk,f.roads());chunk.setData(RoadConstructionServer.CHUNK_PROOF,f.roads().fingerprint());
            MunicipalConduitConstruction.build(chunk,layout.geometry());InfrastructureGeneration.build(chunk,infrastructure);
            if(rail.reservesChunk(coordinate.x,coordinate.z)){RailInfrastructureGeneration.build(chunk,rail);railChunks++;}
            for(var fragment:entry.getValue()){
                h.assertTrue(MunicipalConduitInspection.read(chunk,layout,fragment)==fragment.mask(),"The complete original road/facility/rail order preserves every required channel at "+coordinate+" fragment="+fragment.key());cells+=fragment.cells().size();
            }
            for(var facility:infrastructure.atChunk(coordinate.x,coordinate.z))if(facility.municipalDistribution()&&!facility.municipalDevelopmentLot()){
                for(var cell:MunicipalPowerFixtures.cells(facility))if(new ChunkPos(cell.position()).equals(coordinate)){
                    h.assertTrue(MunicipalPowerFixtures.intact(chunk.getBlockState(cell.position()),cell.block()),"Original native transport construction preserves its exact plant/meter equipment: "+facility.id()+" "+cell.position());equipment++;
                }
                for(var cell:MunicipalWaterFixtures.cells(facility))if(new ChunkPos(cell.position()).equals(coordinate)){
                    h.assertTrue(chunk.getBlockState(cell.position()).is(cell.block()),"Original native transport construction preserves its exact cistern/valve equipment: "+facility.id()+" "+cell.position());
                    if(cell.block()==Blocks.WATER_CAULDRON)h.assertTrue(MunicipalWaterFixtures.waterLevel(chunk.getBlockState(cell.position()))==3,"Native transport cannot empty or refill the original commissioning cistern");equipment++;
                }
            }
        }
        h.assertTrue(cells>1000&&equipment>100&&railChunks>0,"The native composition observes both municipal channels, all original enrolled primary endpoints and actual rail reservation intersections");h.succeed();
    }
}
