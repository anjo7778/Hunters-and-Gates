package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalPlantFixtures;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only versioned public utility machines are reconstructible containers.
 * A repair record retains their authored shell, never an inventory, recipe,
 * burn timer, name, lock, loot table or another block entity's attachments. */
final class MunicipalEquipmentRepair {
    private MunicipalEquipmentRepair(){}

    static BlockState authored(InfrastructurePlan.Facility f,BlockPos pos){
        if(!(f.municipalOperatingUtilities()||f.municipalOperatingSupplier())
                ||CityLifeState.RESIDENTIAL.contains(f.kind().name()))return null;
        boolean barrel=MunicipalRepairSupply.locker(f).equals(pos),furnace=false;
        if(f.kind()==FacilityKind.GOVERNMENT){
            barrel|=MunicipalWaterFixtures.filterStorage(f).equals(pos);
            for(int bank=0;bank<MunicipalPowerFixtures.FEEDS;bank++)
                furnace|=MunicipalPlantFixtures.furnace(f,bank).equals(pos);
        }
        if(!barrel&&!furnace)return null;
        var state=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
        return state!=null&&state.is(barrel?Blocks.BARREL:Blocks.FURNACE)?state:null;
    }

    /** Native activity may have changed lit/open, but an altered orientation
     * or different machine at the reserved position is not this asset. */
    static BlockState canonical(InfrastructurePlan.Facility f,BlockPos pos,BlockState original){
        var authored=authored(f,pos);
        if(authored==null||original==null||!original.is(authored.getBlock()))return null;
        for(var property:authored.getProperties()){
            if(property.getName().equals("lit")||property.getName().equals("open"))continue;
            if(!original.getValue(property).equals(authored.getValue(property)))return null;
        }
        return authored;
    }

    static boolean publicSite(ServerLevel level,InfrastructurePlan.Facility f){
        var state=CityLifeService.state(level.getServer());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var property=state==null?null:state.property(f.id());
        return level.getServer().isSameThread()&&MunicipalPowerService.bound(state,plan)
                &&plan.facility(f.id()).filter(f::equals).isPresent()&&InfrastructureServer.isReady(level,f.id())
                &&property!=null&&property.owner().equals(CityLifeState.Owner.publicOwner(f.countryId()))
                &&property.country()==f.countryId()&&property.city()==f.cityId()&&property.kind().equals(f.kind().name())
                &&!property.locked()&&property.renter()==null&&!CityLifeState.RESIDENTIAL.contains(f.kind().name());
    }

    /** Compare to a newly constructed native entity, including its components
     * and persisted metadata. Empty slots alone do not prove empty fuel/progress
     * or permission to discard an intervening actor's named/locked container. */
    static boolean pristine(ServerLevel level,BlockPos pos,BlockState expected,BlockEntity entity){
        if(entity==null||entity.isRemoved()||!level.hasChunkAt(pos)||level.getBlockEntity(pos)!=entity
                ||!level.getBlockState(pos).equals(expected))return false;
        BlockEntity empty;
        if(expected.is(Blocks.FURNACE)&&entity instanceof FurnaceBlockEntity)
            empty=new FurnaceBlockEntity(pos,expected);
        else if(expected.is(Blocks.BARREL)&&entity instanceof BarrelBlockEntity)
            empty=new BarrelBlockEntity(pos,expected);
        else return false;
        return entity.saveWithoutMetadata(level.registryAccess()).equals(empty.saveWithoutMetadata(level.registryAccess()));
    }
}
