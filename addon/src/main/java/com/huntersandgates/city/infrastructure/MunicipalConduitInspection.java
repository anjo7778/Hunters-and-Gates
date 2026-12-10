package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.roads.RoadConstructionServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Read-only bounded native chunk component. A saved mask or historical
 * completion ledger alone cannot certify the actual loaded conduit cells. */
public final class MunicipalConduitInspection {
    private MunicipalConduitInspection(){}
    public static int read(ChunkAccess chunk,MunicipalConduitNetworkLayout layout,MunicipalConduitNetworkLayout.Fragment fragment){
        if(chunk==null||layout==null||fragment==null||fragment.index()<0||fragment.index()>=layout.fragments().size()
                ||layout.fragments().get(fragment.index())!=fragment
                ||MunicipalConduitNetworkLayout.chunkKey(chunk.getPos().x,chunk.getPos().z)!=fragment.chunk())return -1;
        int mask=fragment.mask();
        for(var cell:fragment.cells()){
            if((cell.authority()&MunicipalConduitNetworkLayout.ROAD)!=0&&(!chunk.hasData(RoadConstructionServer.CHUNK_PROOF)
                    ||!layout.roads().equals(chunk.getData(RoadConstructionServer.CHUNK_PROOF)))
                    ||(cell.authority()&MunicipalConduitNetworkLayout.FACILITY)!=0&&(!chunk.hasData(InfrastructureServer.CHUNK_PROOF)
                    ||!layout.infrastructure().equals(chunk.getData(InfrastructureServer.CHUNK_PROOF))))return -1;
            var expected=cell.channel()==MunicipalConduitGeometry.Channel.ELECTRICITY?Blocks.COPPER_BLOCK:Blocks.IRON_BLOCK;
            if(!MunicipalPowerFixtures.intact(chunk.getBlockState(cell.position()),expected))mask&=~MunicipalConduitNetworkLayout.bit(cell.channel());
        }
        return mask;
    }
}
