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

/** Named configuration presets choose reviewed techniques; their earned gates and native payments remain unchanged. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansV2BlasterOptions {
    private record Formation(String technique,SansBlasterPlacement.Mode placement){}
    private static final Map<String,Formation> FORMATIONS=Map.ofEntries(
        Map.entry("single",new Formation("gaster_blaster",SansBlasterPlacement.Mode.PERSONAL)),
        Map.entry("twin",new Formation("sans_twin_blasters",SansBlasterPlacement.Mode.PERSONAL)),
        Map.entry("quad",new Formation("sans_quad_blasters",SansBlasterPlacement.Mode.PERSONAL)),
        Map.entry("wall",new Formation("sans_blaster_wall",SansBlasterPlacement.Mode.PERSONAL)),
        Map.entry("crossfire",new Formation("sans_crossfire",SansBlasterPlacement.Mode.PERSONAL)),
        Map.entry("circle",new Formation("sans_orbital_blasters",SansBlasterPlacement.Mode.PERSONAL)),
        Map.entry("orbital",new Formation("sans_orbital_blasters",SansBlasterPlacement.Mode.ADAPTIVE)),
        Map.entry("tunnel",new Formation("sans_blaster_tunnel",SansBlasterPlacement.Mode.PERSONAL)),
        Map.entry("dome",new Formation("sans_blaster_dome",SansBlasterPlacement.Mode.PERSONAL)),
        Map.entry("aerial",new Formation("sans_gaster_constellation",SansBlasterPlacement.Mode.AERIAL)),
        Map.entry("surround",new Formation("sans_crossfire",SansBlasterPlacement.Mode.SURROUND)),
        Map.entry("converging",new Formation("sans_concentrated_judgment",SansBlasterPlacement.Mode.PREDICTIVE)));
    private static final Map<String,String> FIRING=Map.of("continuous","gaster_blaster","sweeping","sans_blastermination",
            "rapid_fire","sans_blaster_barrage","charged","sans_concentrated_judgment","delayed","sans_blaster_wall",
            "converging","sans_concentrated_judgment","pursuit","sans_tracking_blasters","manual","sans_gaster_constellation");
    private SansV2BlasterOptions(){}
    public static boolean formation(ServerPlayer p,String name){
        var value=FORMATIONS.get(name);return value!=null&&SansV2Loadouts.select(p, SansV2Powers.GASTER_BLASTER_MANIPULATION,value.technique())
                &&SansBlasterProfiles.quantity(p,0)&&SansBlasterPlacement.mode(p,value.placement());
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        var root=Commands.literal("blasters");
        root.then(Commands.literal("quantity").then(Commands.argument("count",IntegerArgumentType.integer(0,24)).executes(c->{
            var p=c.getSource().getPlayerOrException();return result(p, SansBlasterProfiles.quantity(p,IntegerArgumentType.getInteger(c,"count")));
        })));
        root.then(Commands.literal("formation").then(Commands.argument("name",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(FORMATIONS.keySet(),b)).executes(c->{var p=c.getSource().getPlayerOrException();return result(p,formation(p,StringArgumentType.getString(c,"name")));})));
        root.then(Commands.literal("firing").then(Commands.argument("mode",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(FIRING.keySet(),b)).executes(c->{var p=c.getSource().getPlayerOrException();String id=FIRING.get(StringArgumentType.getString(c,"mode"));
                    return result(p,id!=null&&SansV2Loadouts.select(p,SansV2Powers.GASTER_BLASTER_MANIPULATION,id)&&SansBlasterProfiles.quantity(p,0));})));
        e.getDispatcher().register(Commands.literal("huntersans").then(root));
    }
    private static int result(ServerPlayer p,boolean ok){
        p.displayClientMessage(Component.literal(ok?"Blaster preset selected. Cast through your native slot or Sans power binding.":"This configuration requires its own learned technique, earned qualification and finite formation capacity."),true);
        SansMenuNetwork.send(p,false);return ok?1:0;
    }
}
