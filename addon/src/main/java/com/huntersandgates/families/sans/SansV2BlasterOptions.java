package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.*;
import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Independent reviewed formation, firing and targeting settings; all gates and native payments remain authoritative. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansV2BlasterOptions {
    private SansV2BlasterOptions(){}
    public static boolean formation(ServerPlayer p,String name){
        return SansV2BlasterMatrix.formation(p,name);
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        var root=Commands.literal("blasters");
        root.then(Commands.literal("quantity").then(Commands.argument("count",IntegerArgumentType.integer(0,24)).executes(c->{
            var p=c.getSource().getPlayerOrException();return result(p, SansBlasterProfiles.quantity(p,IntegerArgumentType.getInteger(c,"count")));
        })));
        root.then(Commands.literal("formation").then(Commands.argument("name",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(Arrays.stream(SansV2BlasterMatrix.Formation.values()).map(v->v.name().toLowerCase(Locale.ROOT)),b)).executes(c->{var p=c.getSource().getPlayerOrException();return result(p,formation(p,StringArgumentType.getString(c,"name")));})));
        root.then(Commands.literal("firing").then(Commands.argument("mode",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(Arrays.stream(SansV2BlasterMatrix.Firing.values()).map(v->v.name().toLowerCase(Locale.ROOT)),b)).executes(c->{var p=c.getSource().getPlayerOrException();
                    return result(p,SansV2BlasterMatrix.firing(p,StringArgumentType.getString(c,"mode")));})));
        root.then(Commands.literal("targeting").then(Commands.argument("mode",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(Arrays.stream(SansV2BlasterMatrix.Targeting.values()).map(v->v.name().toLowerCase(Locale.ROOT)),b))
                .executes(c->{var p=c.getSource().getPlayerOrException();return result(p,SansV2BlasterMatrix.targeting(p,StringArgumentType.getString(c,"mode")));})));
        root.then(Commands.literal("authored").executes(c->{var p=c.getSource().getPlayerOrException();return result(p,SansV2BlasterMatrix.reset(p));}));
        e.getDispatcher().register(Commands.literal("huntersans").then(root));
    }
    private static int result(ServerPlayer p,boolean ok){
        p.displayClientMessage(Component.literal(ok?"Blaster configuration selected. Cast through your native slot or Sans power binding.":"This configuration requires its own learned technique, earned qualification and finite formation capacity."),true);
        SansMenuNetwork.send(p,false);return ok?1:0;
    }
}
