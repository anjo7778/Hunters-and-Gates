package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;

/** A deliberately narrow exception to public-property placement protection.
 * A player may donate one ordinary empty native barrel at the original lost
 * municipal stock cell. Native placement and NeoForge snapshot rollback
 * retain authority over the held item and world write. No saved inventory,
 * payment, repair cursor or automatic bootstrap is created by this helper. */
final class MunicipalStockRecovery {
    private MunicipalStockRecovery(){}

    private static InfrastructurePlan.Facility source(ServerPlayer player,String facility){
        var level=player.serverLevel();
        if(!player.server.isSameThread()||level!=player.server.overworld()
                ||!player.isAlive()||player.isRemoved()||player.isCreative()||player.isSpectator()
                ||TrainingService.active(player))return null;
        var state=CityLifeService.state(player.server);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan)||!MunicipalSupplyIntake.enabled(plan)||state.reconstructionCommit)return null;
        var source=plan.repairSupplier().orElse(null);
        if(source==null||!source.municipalWorkshopAssetRepair()
                ||(facility!=null&&!source.id().equals(facility))||!InfrastructureServer.isReady(level,source.id()))return null;
        var property=state.property(source.id());
        if(property==null||!property.owner().equals(CityLifeState.Owner.publicOwner(source.countryId()))
                ||property.country()!=source.countryId()||property.city()!=source.cityId()
                ||!property.kind().equals(source.kind().name())||property.locked()||property.renter()!=null)return null;
        return source;
    }

    static String instruction(ServerPlayer player,String facility){
        var source=source(player,facility);
        if(source==null)return "";
        var level=player.serverLevel();var pos=MunicipalRepairSupply.locker(source);
        if(player.distanceToSqr(Vec3.atCenterOf(source.terminal()))>8*8
                ||!level.hasChunkAt(pos)||!level.getBlockState(pos).isAir()||level.getBlockEntity(pos)!=null)return "";
        return "Stock barrel missing at "+pos.getX()+", "+pos.getY()+", "+pos.getZ()
                +". Crouch-place an ordinary empty barrel there with your off hand empty. No payment.";
    }

    static boolean permits(ServerPlayer player,BlockEvent.EntityPlaceEvent event){
        var level=player.serverLevel();var pos=event.getPos();
        if(event.isCanceled()||event instanceof BlockEvent.EntityMultiPlaceEvent
                ||event.getEntity()!=player||event.getLevel()!=level
                ||!player.isShiftKeyDown()||TrainingService.blocksAt(level,pos)
                ||!player.getOffhandItem().isEmpty()
                ||!MunicipalRepairSupply.matches(player.getMainHandItem(),Items.BARREL)
                ||player.getMainHandItem().getCount()>player.getMainHandItem().getMaxStackSize()
                ||!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos)
                ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,pos)
                ||player.distanceToSqr(Vec3.atCenterOf(pos))>5*5)return false;
        var snapshot=event.getBlockSnapshot();
        if(snapshot.getLevel()!=level||!snapshot.getPos().equals(pos)
                ||!snapshot.getState().isAir()||!snapshot.getState().getFluidState().isEmpty()
                ||snapshot.getTag()!=null||!event.getPlacedBlock().is(Blocks.BARREL))return false;

        var source=source(player,null);
        if(source==null||!MunicipalRepairSupply.locker(source).equals(pos)
                ||!source.usableBounds().contains(player.position()))return false;
        var expected=ModernFacilityTemplates.block(source,pos.getX(),pos.getY(),pos.getZ());
        if(expected==null||!expected.is(Blocks.BARREL))return false;
        // The ordinary stock lookup revalidates the exact public property,
        // plan, commissioning, lock/renter and actual native block entity.
        var barrel=MunicipalRepairSupply.storage(level,CityLifeService.state(player.server),source);
        if(barrel==null)return false;
        var tag=barrel.saveWithoutMetadata(level.registryAccess());
        if(tag.contains("LootTable")||tag.contains("CustomName")||!tag.getString("Lock").isEmpty()
                ||!barrel.isEmpty())return false;
        var hit=level.clip(new ClipContext(player.getEyePosition(),Vec3.atCenterOf(pos),
                ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos);
    }
}
