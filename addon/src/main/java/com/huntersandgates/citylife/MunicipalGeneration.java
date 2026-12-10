package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.MunicipalPlantFixtures;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.tournament.TournamentService;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Native furnace cogeneration. Minecraft owns fuel consumption, recipes,
 * output, remaining burn time and chunk persistence; this owner only observes
 * that real heat together with the authored conductors. No fuel or time credit
 * is retained in a second ledger, and an unloaded plant cannot sell old heat. */
public final class MunicipalGeneration {
    public static final int PUMP_UNITS=2;
    public record Reading(boolean loaded,int intactMask,int burningMask){
        public int activeMask(){return loaded?intactMask&burningMask:0;}
        public int burningBanks(){return Integer.bitCount(burningMask);}
        public int activeBanks(){return Integer.bitCount(activeMask());}
    }
    private MunicipalGeneration(){}

    /** A forged lit block state is insufficient. The native block entity must
     * still own actual, unexpired fuel burn time. This read never starts it. */
    public static boolean burning(ServerLevel level,BlockPos pos){
        if(!level.getServer().isSameThread()||!level.hasChunkAt(pos)||!level.isPositionEntityTicking(pos))return false;
        var actual=level.getBlockState(pos);
        if(!actual.is(Blocks.FURNACE)||!actual.getValue(AbstractFurnaceBlock.LIT)
                ||!(level.getBlockEntity(pos) instanceof FurnaceBlockEntity furnace)||furnace.isRemoved())return false;
        return furnace.saveWithoutMetadata(level.registryAccess()).getInt("BurnTime")>0;
    }

    public static Reading reading(ServerLevel level,InfrastructurePlan.Facility source){
        if(!source.municipalOperatingUtilities()||source.kind()!=FacilityKind.GOVERNMENT
                ||!level.getServer().isSameThread())return new Reading(false,0,0);
        var cells=MunicipalPowerFixtures.cells(source);
        if(cells.isEmpty()||cells.stream().anyMatch(c->!level.hasChunkAt(c.position())))return new Reading(false,0,0);
        // A cached but unticked chunk retains BurnTime. It must not supply that
        // same frozen fuel forever while a remote consumer keeps running.
        for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++)
            if(!level.isPositionEntityTicking(MunicipalPlantFixtures.furnace(source,bank)))return new Reading(false,0,0);
        int intact=(1<<MunicipalPowerFixtures.FEEDS)-1,burning=0;
        for(var c:cells)if(!MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block()))intact&=~(1<<c.bit());
        for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++)
            if(burning(level,MunicipalPlantFixtures.furnace(source,bank)))burning|=1<<bank;
        return new Reading(true,intact,burning);
    }

    /** Only the explicitly authored native lamp is switched. A replacement,
     * unloaded edge, protected site or foreign block is never repaired here.
     * Ordinary local redstone remains a legitimate independent lamp supply. */
    static void updateLights(ServerLevel level,InfrastructurePlan.Facility facility,Set<String> supplied){
        if(!facility.municipalOperatingUtilities()||!facility.kind().residential()
                ||!level.getServer().isSameThread())return;
        boolean grid=supplied.contains(facility.id());
        for(var pos:MunicipalPlantFixtures.residentialLamps(facility)){
            if(!level.getWorldBorder().isWithinBounds(pos)||level.isOutsideBuildHeight(pos)||!loadedNeighbors(level,pos)
                    ||TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos))continue;
            var actual=level.getBlockState(pos);
            if(!actual.is(Blocks.REDSTONE_LAMP))continue;
            boolean lit=grid||level.hasNeighborSignal(pos);
            if(actual.getValue(BlockStateProperties.LIT)!=lit)
                level.setBlock(pos,actual.setValue(BlockStateProperties.LIT,lit),Block.UPDATE_CLIENTS);
        }
    }
    private static boolean loadedNeighbors(ServerLevel level,BlockPos position){
        if(!level.hasChunkAt(position))return false;
        for(var direction:Direction.values())if(!level.hasChunkAt(position.relative(direction)))return false;
        return true;
    }
}
