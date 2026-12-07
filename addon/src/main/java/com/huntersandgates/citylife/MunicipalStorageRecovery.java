package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.tournament.TournamentService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Narrow public-supplier bootstrap. Admission only: the original native
 * block-item placement transaction owns the real item, rollback, notifications
 * and fresh empty inventory. Never create a container or award work credit here. */
final class MunicipalStorageRecovery {
    private MunicipalStorageRecovery(){}

    private static boolean originalOwner(ServerLevel level,CityLifeState state,
                                         InfrastructurePlan plan,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||level!=level.getServer().overworld()
                ||!MunicipalPowerService.bound(state,plan)||state.reconstructionCommit
                ||!source.municipalWorkshopAssetRepair()||!MunicipalSupplyIntake.enabled(plan)
                ||plan.repairSupplier().filter(source::equals).isEmpty()
                ||!InfrastructureServer.isReady(level,source.id()))return false;
        var property=state.property(source.id());
        return property!=null&&property.owner().equals(CityLifeState.Owner.publicOwner(source.countryId()))
                &&property.country()==source.countryId()&&property.city()==source.cityId()
                &&property.kind().equals(source.kind().name())&&!property.locked()&&property.renter()==null;
    }
    private static boolean originalCell(ServerLevel level,InfrastructurePlan.Facility source,BlockPos pos){
        if(!MunicipalRepairSupply.locker(source).equals(pos)||!source.footprint().contains(pos.getX(),pos.getZ())
                ||pos.getY()<source.minimumY()||pos.getY()>source.maximumY()
                ||!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)
                ||TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos))return false;
        var expected=ModernFacilityTemplates.block(source,pos.getX(),pos.getY(),pos.getZ());
        return expected!=null&&expected.is(Blocks.BARREL);
    }
    static boolean missing(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var plan=InfrastructureServer.planFor(level).orElse(null);var pos=MunicipalRepairSupply.locker(source);
        return originalOwner(level,state,plan,source)&&originalCell(level,source,pos)
                &&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null;
    }
    static boolean permits(ServerPlayer player,BlockEvent.EntityPlaceEvent event){
        var level=player.serverLevel();var pos=event.getPos();var held=player.getMainHandItem();
        // EntityPlaceEvent has no hand argument. Admit only a real ordinary
        // main-hand barrel with an empty offhand, never a modified offhand item.
        // Native CommonHooks restores the pre-placement stack for this event.
        if(event.isCanceled()||event instanceof BlockEvent.EntityMultiPlaceEvent||event.getEntity()!=player
                ||event.getLevel()!=level||!player.isAlive()||player.isRemoved()||player.isCreative()
                ||player.isSpectator()||!player.isShiftKeyDown()||!player.getOffhandItem().isEmpty()
                ||!MunicipalRepairSupply.matches(held,Items.BARREL)||held.getCount()>held.getMaxStackSize()
                ||TrainingService.active(player)||player.distanceToSqr(Vec3.atCenterOf(pos))>8*8)return false;
        var state=CityLifeService.state(level.getServer());var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return false;
        var source=plan.repairSupplier().orElse(null);
        if(source==null||!originalOwner(level,state,plan,source)||!originalCell(level,source,pos)
                ||!CityLifeService.mayUse(player,pos,false))return false;
        var snapshot=event.getBlockSnapshot();
        if(!snapshot.getPos().equals(pos)||!snapshot.getDimension().equals(level.dimension())
                ||!snapshot.getState().isAir()||snapshot.getTag()!=null)return false;
        var placed=event.getPlacedBlock();
        // Facing is ordinary native player placement, not storage authority.
        // The native barrel must be closed and truly empty at the original cell.
        if(!placed.is(Blocks.BARREL)||placed.getValue(BarrelBlock.OPEN)||!level.getBlockState(pos).equals(placed)
                ||!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)
                ||barrel.isRemoved()||barrel.getType()!=BlockEntityType.BARREL)return false;
        var tag=barrel.saveWithoutMetadata(level.registryAccess());
        if(tag.contains("LootTable")||tag.contains("LootTableSeed")||tag.contains("CustomName")
                ||!tag.getString("Lock").isEmpty()||!barrel.isEmpty())return false;
        return level.getEntities((Entity)null,new AABB(pos),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty();
    }
}
