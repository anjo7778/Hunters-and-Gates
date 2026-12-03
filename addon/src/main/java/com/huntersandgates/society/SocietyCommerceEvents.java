package com.huntersandgates.society;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.DutyArmamentService;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Optional native services receive actual equipment, movement and death events. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SocietyCommerceEvents {
    private SocietyCommerceEvents() {}
    @SubscribeEvent public static void registerUniqueAuction(net.neoforged.neoforge.event.RegisterCommandsEvent event){
        if(!ModList.get().isLoaded("hunter_society"))return;
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("hgartifact")
            .then(net.minecraft.commands.Commands.literal("auction")
                .then(net.minecraft.commands.Commands.argument("reserve",com.mojang.brigadier.arguments.LongArgumentType.longArg(1,
                    com.huntersandgates.society.commerce.CommerceState.MAX_PRICE))
                    .then(net.minecraft.commands.Commands.argument("days",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,7))
                        .executes(c->{
                            var player=c.getSource().getPlayerOrException();
                            var server=player.getServer();var services=SocietyServices.state(server);
                            if(services==null){c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("Commerce unavailable."));return 0;}
                            var result=CommerceService.openAegisAuction(player,SocietyServices.nativeData(server),services.commerce(),
                                com.mojang.brigadier.arguments.LongArgumentType.getLong(c,"reserve"),
                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"days"));
                            player.displayClientMessage(net.minecraft.network.chat.Component.literal(result.message()),false);
                            return result.ok()?1:0;
                        })))));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(EntityTickEvent.Post event) {
        if (!event.getEntity().level().isClientSide() && ModList.get().isLoaded("hunter_society")){
            CommerceService.entityTick(event.getEntity());
            if(event.getEntity() instanceof net.solocraft.entity.HunterEntity hunter)
                com.huntersandgates.society.commerce.WorkshopScheduler.offer(hunter);
            DutyArmamentService.tick(event.getEntity());
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void workshopPresentation(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        if(ModList.get().isLoaded("hunter_society")&&ModList.get().isLoaded("slrforge"))
            com.huntersandgates.society.commerce.WorkshopPresentation.tick(event.getServer());
    }
    @SubscribeEvent public static void stopWorkshopPresentation(net.neoforged.neoforge.event.server.ServerStoppingEvent event){
        if(ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.society.commerce.WorkshopPresentation.stopped(event.getServer());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide()&&ModList.get().isLoaded("hunter_society"))
            DutyArmamentService.discardStaleView(event.getEntity());
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void leaving(EntityLeaveLevelEvent event){
        if(!event.getLevel().isClientSide()&&ModList.get().isLoaded("hunter_society"))
            DutyArmamentService.release(event.getEntity());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide() && ModList.get().isLoaded("hunter_society")){
            DutyArmamentService.release(event.getEntity());
            CommerceService.recordDeath(event.getEntity());
        }
    }
}
