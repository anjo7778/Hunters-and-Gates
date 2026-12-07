package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.MunicipalReserveIntake;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

/** Read-only finite intake admission. Every extraction is subsequently owned
 * by the existing bucket transaction and physical repair-worker attendance. */
final class MunicipalReserveWater {
    private MunicipalReserveWater(){}
    private static boolean loaded(ServerLevel level,BlockPos p){
        return level.hasChunkAt(p)&&level.getWorldBorder().isWithinBounds(p);
    }
    private static boolean unprotected(ServerLevel level,BlockPos p){
        return loaded(level,p)&&!TrainingService.blocksAt(level,p)
                &&!com.huntersandgates.tournament.TournamentService.protectedBlock(level,p);
    }
    static BlockPos availableCell(ServerLevel level,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||source==null||!source.municipalReserveSupplier())return null;
        var pump=MunicipalReserveIntake.pump(source);var power=MunicipalReserveIntake.power(source);
        if(!unprotected(level,pump)||!unprotected(level,power))return null;
        // Native signal queries can consult a conductor's adjacent blocks.
        // Do not let that observation pull an uncommissioned neighbor chunk.
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
            if(!loaded(level,pump.offset(dx,0,dz)))return null;
        for(var side:Direction.values())if(!loaded(level,pump.relative(side)))return null;
        if(!level.getBlockState(pump).is(Blocks.REDSTONE_LAMP)||!level.getBlockState(power).is(Blocks.REDSTONE_BLOCK)
                ||!level.hasNeighborSignal(pump))return null;
        for(var cell:MunicipalReserveIntake.waterCells(source))if(intactSource(level,cell))return cell;
        return null;
    }
    private static boolean intactSource(ServerLevel level,BlockPos cell){
        if(!unprotected(level,cell)||level.getBlockEntity(cell)!=null)return false;
        var actual=level.getBlockState(cell);
        if(!actual.is(Blocks.WATER)||!actual.getFluidState().is(Fluids.WATER)||!actual.getFluidState().isSource())return false;
        // Each source is enclosed on all six sides. Neither a flowing or
        // waterlogged block nor a breached/open cell may stand in for stock.
        for(var side:Direction.values()){
            var p=cell.relative(side);
            if(!loaded(level,p)||!level.getBlockState(p).is(side==Direction.UP?Blocks.GLASS:Blocks.SMOOTH_STONE))return false;
        }
        return true;
    }
}
