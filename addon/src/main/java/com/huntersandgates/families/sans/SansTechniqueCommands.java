package com.huntersandgates.families.sans;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Public survival controls operate only on the caller's live, already-paid source. */
public final class SansTechniqueCommands {
    private SansTechniqueCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var root=Commands.literal("huntersans");
        root.then(Commands.literal("reversal").executes(context->{
            var owner=context.getSource().getPlayerOrException();boolean admitted=SansSpatialReversal.requestReversal(owner);
            if(!admitted)context.getSource().sendFailure(Component.literal("Soul Reversal needs earned qualification, enabled permission, 5% native mana and a ready safe action."));
            return admitted?1:0;
        }));
        root.then(Commands.literal("waypoint")
                .then(Commands.literal("list").executes(context->{
                    var owner=context.getSource().getPlayerOrException();
                    for(String route:SansDimensionalRoutes.list(owner))context.getSource().sendSuccess(()->Component.literal(route),false);
                    return 1;
                }))
                .then(Commands.literal("select").then(Commands.argument("slot",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,7)).executes(context->{
                    var owner=context.getSource().getPlayerOrException();int slot=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context,"slot");
                    boolean chosen=SansDimensionalRoutes.select(owner,slot);
                    if(chosen)context.getSource().sendSuccess(()->Component.literal("Selected native anchor "+slot+". Cast Dimensional Shortcut after ten seconds without hostile pressure; stay still throughout its three-second channel."),false);
                    else context.getSource().sendFailure(Component.literal(SansDimensionalRoutes.unavailableReason(owner)));
                    return chosen?1:0;
                }))));
        root.then(Commands.literal("reflex").executes(context->{
            var owner=context.getSource().getPlayerOrException();
            boolean admitted=SansNativeEvade.requestReflex(owner);
            if(!admitted)context.getSource().sendFailure(Component.literal("Reflex requires earned qualification, 5% native stamina, a ready native cooldown and a safe native action boundary."));
            return admitted?1:0;
        }));
        var reactions=Commands.literal("reactions");
        for(String option:SansReactionPreferences.OPTIONS) {
            var setting=Commands.literal(option);
            for(boolean enabled:new boolean[]{true,false})setting.then(Commands.literal(enabled?"on":"off").executes(context->{
                var owner=context.getSource().getPlayerOrException();
                boolean changed=SansReactionPreferences.set(owner,option,enabled);
                if(changed)context.getSource().sendSuccess(()->Component.literal(option+" permission "+(enabled?"enabled":"disabled")+". Earned qualifications and native costs still apply."),false);
                return changed?1:0;
            }));
            reactions.then(setting);
        }
        root.then(reactions);
        root.then(Commands.literal("stance").then(Commands.literal("off").executes(context->{
            var owner=context.getSource().getPlayerOrException();
            boolean queued=SansCombatStates.requestExit(owner);
            if(queued)context.getSource().sendSuccess(()->Component.literal("Combat stance will end at the next safe native action boundary."),false);
            else context.getSource().sendFailure(Component.literal("You have no active paid combat stance."));
            return queued?1:0;
        })));
        root.then(Commands.literal("anchor").then(Commands.literal("return").executes(context->{
            var owner=context.getSource().getPlayerOrException();
            boolean moved=owner.serverLevel().getEntitiesOfClass(SansSpatialController.class,owner.getBoundingBox().inflate(25),
                    controller->controller.ownedBy(owner)&&controller.mode()==SansSpatialController.Mode.ANCHOR)
                    .stream().anyMatch(controller->controller.returnToAnchor(owner));
            if(moved)context.getSource().sendSuccess(()->Component.literal("Returned to your Shortcut Anchor."),false);
            else context.getSource().sendFailure(Component.literal("Your anchor must be active, within 24 blocks and safe to occupy."));
            return moved?1:0;
        })));
        var marionette=Commands.literal("marionette");
        marionette.then(Commands.literal("view").executes(context->{
            var owner=context.getSource().getPlayerOrException();
            return owner.serverLevel().getEntitiesOfClass(SansSoulController.class,owner.getBoundingBox().inflate(24),
                    c->c.ownedBy(owner)&&c.mode()==SansSoulController.Mode.MARIONETTE)
                    .stream().anyMatch(c->c.captureView(owner))?1:0;
        }));
        marionette.then(Commands.literal("release").executes(context->{
            var owner=context.getSource().getPlayerOrException();int released=0;
            for(var channel:owner.serverLevel().getEntitiesOfClass(SansSoulController.class,owner.getBoundingBox().inflate(24),
                    c->c.ownedBy(owner)&&c.mode()==SansSoulController.Mode.MARIONETTE))if(channel.release(owner))released++;
            return released;
        }));
        for(var intent:SansSoulController.Impulse.values())marionette.then(Commands.literal(intent.name().toLowerCase(java.util.Locale.ROOT)).executes(context->{
            var owner=context.getSource().getPlayerOrException();
            boolean changed=owner.serverLevel().getEntitiesOfClass(SansSoulController.class,owner.getBoundingBox().inflate(24),
                    controller->controller.ownedBy(owner)&&controller.mode()==SansSoulController.Mode.MARIONETTE)
                    .stream().anyMatch(controller->controller.impulse(owner,intent));
            if(!changed)context.getSource().sendFailure(Component.literal("A paid Marionette link, valid target, response window and displacement budget are required."));
            return changed?1:0;
        }));
        root.then(marionette);
        root.then(Commands.literal("recall").executes(context->{
            var owner=context.getSource().getPlayerOrException();
            boolean committed=owner.serverLevel().getEntitiesOfClass(SansSpatialController.class,owner.getBoundingBox().inflate(256),
                    c->c.ownedBy(owner)&&c.mode()==SansSpatialController.Mode.CAUSALITY).stream().anyMatch(c->c.recall(owner));
            if(!committed)context.getSource().sendFailure(Component.literal("A qualified active Causality mark, safe destination, current link and recall mana are required."));
            return committed?1:0;
        }));
        root.then(Commands.literal("release").executes(context->{
            var owner=context.getSource().getPlayerOrException();int released=0;
            for(var channel:owner.serverLevel().getEntitiesOfClass(SansSoulController.class,owner.getBoundingBox().inflate(24),c->c.ownedBy(owner)))if(channel.release(owner))released++;
            if(released>0)context.getSource().sendSuccess(()->Component.literal("Released your soul channel."),false);
            return released;
        }));
        event.getDispatcher().register(root);
    }
}
