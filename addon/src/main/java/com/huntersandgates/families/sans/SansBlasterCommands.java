package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Survival loadout settings; no command casts, refunds, changes clocks or mutates an active source. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansBlasterCommands {
    private SansBlasterCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var blasters=Commands.literal("blasters");var variant=Commands.literal("variant");
        for(var profile:SansBlasterProfiles.Profile.values())variant.then(Commands.literal(profile.id()).executes(context->{
            boolean changed=SansBlasterProfiles.preferred(context.getSource().getPlayerOrException(),profile);
            if(changed)context.getSource().sendSuccess(()->Component.literal("Future compatible blaster casts prefer "+profile.id()+". Committed casts keep their original composition and price."),false);
            else context.getSource().sendFailure(Component.literal(profile==SansBlasterProfiles.Profile.STANDARD?"Blaster loadouts require owned Sans.":profile==SansBlasterProfiles.Profile.JUDGMENT?"Judgment requires genuine native Sans Authority qualification.":profile==SansBlasterProfiles.Profile.TITAN?"Titan requires level 81 and earned Master mastery.":"Phantom requires level 48 and earned Advanced mastery."));
            return changed?1:0;
        }));
        blasters.then(variant);
        var positioning=Commands.literal("position");
        for(var mode:SansBlasterPlacement.Mode.values())positioning.then(Commands.literal(mode.id()).executes(context->{
            boolean changed=SansBlasterPlacement.mode(context.getSource().getPlayerOrException(),mode);
            if(changed)context.getSource().sendSuccess(()->Component.literal("Future compatible blaster casts use "+mode.id().replace('_',' ')+" placement. Committed shots keep their warned positions."),false);
            return changed?1:0;
        }));
        blasters.then(positioning);
        blasters.then(Commands.literal("mark").executes(context->{
            boolean marked=SansBlasterPlacement.mark(context.getSource().getPlayerOrException());
            if(marked)context.getSource().sendSuccess(()->Component.literal("Marked the loaded point under your view for Manual blaster placement. Each cast still checks its own range, target and clear mouth ray."),false);
            else context.getSource().sendFailure(Component.literal("Aim at a loaded clear point with enough room for a blaster."));
            return marked?1:0;
        }));
        var range=Commands.literal("range");for(boolean extended:new boolean[]{false,true})range.then(Commands.literal(extended?"extended":"local").executes(context->{
            boolean changed=SansBlasterProfiles.extended(context.getSource().getPlayerOrException(),extended);
            if(changed)context.getSource().sendSuccess(()->Component.literal("Future compatible blaster casts use "+(extended?"earned extended":"original local")+" targeting. Unloaded terrain still blocks every ray."),false);
            return changed?1:0;
        }));blasters.then(range);
        blasters.then(Commands.literal("mix").then(Commands.argument("ability",StringArgumentType.word()).then(Commands.argument("profiles",StringArgumentType.greedyString()).executes(context->{
            String ability=StringArgumentType.getString(context,"ability"),profiles=StringArgumentType.getString(context,"profiles");
            boolean changed=SansBlasterProfiles.mix(context.getSource().getPlayerOrException(),ability,SansBlasterProfiles.parseMix(profiles));
            if(changed)context.getSource().sendSuccess(()->Component.literal("Saved the exact future composition for "+ability+"."),false);
            else context.getSource().sendFailure(Component.literal("Use one comma-separated earned variant for every node of an owned blaster skill."));
            return changed?1:0;
        }))));
        blasters.then(Commands.literal("reset").then(Commands.argument("ability",StringArgumentType.word()).executes(context->
                SansBlasterProfiles.clearMix(context.getSource().getPlayerOrException(),StringArgumentType.getString(context,"ability"))?1:0)));
        event.getDispatcher().register(Commands.literal("huntersans").then(blasters));
    }
}
