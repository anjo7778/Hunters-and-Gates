package com.huntersandgates.city.ui;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityTerminalEvents {
    private CityTerminalEvents(){}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interactEmployee(PlayerInteractEvent.EntityInteract event){
        if(!(event.getEntity() instanceof ServerPlayer player)||!ModernWorldServer.enabled(player.serverLevel())
                ||!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))return;
        var facility=com.huntersandgates.citylife.CityCounterActivity.staffAtCounter(player,event.getTarget()).orElse(null);
        if(facility==null)return;
        event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
        CityTerminalNetwork.open(player,facility,CityTerminalNetwork.Section.SERVICES);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getEntity() instanceof ServerPlayer player)||!ModernWorldServer.enabled(player.serverLevel())||!event.getLevel().getBlockState(event.getPos()).is(Blocks.LECTERN))return;
        var facility=InfrastructureServer.planFor(player.serverLevel()).flatMap(p->p.at(event.getPos().getX(),event.getPos().getY(),event.getPos().getZ())).orElse(null);
        if(facility==null)return;
        boolean exterior=facility.terminal().equals(event.getPos());
        boolean interior=!exterior&&CityTerminalAccess.permittedInterior(player,facility.id(),event.getPos());
        boolean passenger=!exterior&&!interior&&CityTerminalAccess.permittedTravelInterior(player,facility.id(),event.getPos());
        boolean training=!exterior&&!interior&&!passenger&&CityTerminalAccess.permittedTrainingInterior(player,facility.id(),event.getPos());
        if((!exterior&&!interior&&!passenger&&!training)||!CityTerminalAccess.permitted(player,facility.id()))return;
        event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
        CityTerminalNetwork.open(player,facility.id(),passenger?CityTerminalNetwork.Section.TRAVEL:
                training?CityTerminalNetwork.Section.TRAINING:
                interior?CityTerminalNetwork.Section.SERVICES:CityTerminalNetwork.Section.OVERVIEW);
    }
}
