package com.huntersandgates.citylife;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.commerce.TimberService;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.entity.HunterEntity;

/** Optional-Society guarded boundary; world-owner commissioning is deliberate. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class TimberEvents {
    private TimberEvents(){}
    private static boolean available(){return ModList.get().isLoaded("hunter_society");}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        if(!available())return;
        event.getDispatcher().register(Commands.literal("huntertimber")
            .requires(source->source.getEntity() instanceof ServerPlayer player&&CountryServer.canEdit(player))
            .executes(context->{context.getSource().sendSuccess(()->Component.literal(
                "/huntertimber commission <collector> <root position> authorizes only an inspected original oak trunk; cancel <job UUID> revokes its remaining cells."),false);return 1;})
            .then(Commands.literal("commission").then(Commands.argument("collector",EntityArgument.entity())
                .then(Commands.argument("root",BlockPosArgument.blockPos()).executes(context->{
                    var selected=EntityArgument.getEntity(context,"collector");
                    if(!(selected instanceof HunterEntity worker)){
                        context.getSource().sendFailure(Component.literal("Select an actual native material collector."));return 0;
                    }
                    var result=TimberService.commission(context.getSource().getPlayerOrException(),worker,BlockPosArgument.getBlockPos(context,"root"));
                    if(!result.ok())context.getSource().sendFailure(Component.literal(result.message()));
                    else context.getSource().sendSuccess(()->Component.literal(result.message()+" Job: "+result.job()),false);
                    return result.ok()?1:0;
                }))))
            .then(Commands.literal("cancel").then(Commands.argument("job",UuidArgument.uuid()).executes(context->{
                var result=TimberService.cancel(context.getSource().getPlayerOrException(),UuidArgument.getUuid(context,"job"));
                if(!result.ok())context.getSource().sendFailure(Component.literal(result.message()));
                else context.getSource().sendSuccess(()->Component.literal(result.message()),false);
                return result.ok()?1:0;
            }))));
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(available()&&!event.getEntity().level().isClientSide&&event.getEntity() instanceof HunterEntity body)TimberService.tick(body);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        if(available()&&!event.getLevel().isClientSide&&event.getEntity() instanceof HunterEntity body)TimberService.stop(body);
    }
    @SubscribeEvent public static void stopped(ServerStoppingEvent event){if(available())TimberService.stopped(event.getServer());}
}
