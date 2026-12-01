package com.huntersandgates.command;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.RoadNetworkServer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Public, read-only queries over the already published Overworld road plan. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class RoadCommands {
    private RoadCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var target = Commands.argument("toCity", IntegerArgumentType.integer(0, 8))
                .executes(context -> route(context.getSource(),
                        new SiteKey(IntegerArgumentType.getInteger(context, "fromCountry"), IntegerArgumentType.getInteger(context, "fromCity")),
                        new SiteKey(IntegerArgumentType.getInteger(context, "toCountry"), IntegerArgumentType.getInteger(context, "toCity"))));
        var route = Commands.literal("route")
                .then(Commands.argument("fromCountry", IntegerArgumentType.integer(0, 31))
                        .then(Commands.argument("fromCity", IntegerArgumentType.integer(0, 8))
                                .then(Commands.argument("toCountry", IntegerArgumentType.integer(0, 31)).then(target))));
        event.getDispatcher().register(Commands.literal("hunterroads")
                .executes(context -> status(context.getSource()))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("help").executes(context -> help(context.getSource())))
                .then(Commands.literal("cities")
                        .then(Commands.argument("country", IntegerArgumentType.integer(0, 31))
                                .executes(context -> cities(context.getSource(), IntegerArgumentType.getInteger(context, "country")))))
                .then(route));
    }

    private static int status(CommandSourceStack source) {
        var level = source.getServer().overworld();
        success(source, RoadNetworkServer.statusNotice(level));
        var plan = RoadNetworkServer.planFor(level);
        if (plan.isEmpty()) return 0;
        long crossings = plan.get().snapshot().edges().stream()
                .filter(edge -> edge.kind() == RoadNetworkPlan.EdgeKind.BORDER_CROSSING).count();
        success(source, "Connections are planned. Road construction and vehicle travel are pending.");
        success(source, "National border crossings planned: " + crossings + ". Use /hunterroads help for route queries.");
        return 1;
    }

    private static int route(CommandSourceStack source, SiteKey from, SiteKey to) {
        var plan = RoadNetworkServer.planFor(source.getServer().overworld());
        if (plan.isEmpty()) return fail(source, RoadNetworkServer.statusNotice(source.getServer().overworld()));
        var route = plan.get().plannedRoute(from, to);
        if (route.isEmpty()) return fail(source, "No planned route joins those city IDs. Use /hunterroads cities <country> to list them.");
        success(source, "Planned route " + identity(from) + " -> " + identity(to) + ": "
                + route.get().distanceBlocks() + " blocks, " + route.get().edgeIds().size() + " sections.");
        success(source, "Terrain surveys, road construction and vehicle travel are pending.");
        return 1;
    }

    private static int cities(CommandSourceStack source, int countryId) {
        var plan = RoadNetworkServer.planFor(source.getServer().overworld());
        if (plan.isEmpty()) return fail(source, RoadNetworkServer.statusNotice(source.getServer().overworld()));
        var data = CountryServer.data(source.getServer());
        if (!data.healthy()) return fail(source, "Country names are currently unavailable.");
        var country = data.state().countries().stream().filter(item -> item.id() == countryId).findFirst();
        if (country.isEmpty()) return fail(source, "No country has that ID in this world.");
        success(source, country.get().name() + " (country " + countryId + "):");
        for (var city : country.get().cities()) {
            var node = plan.get().snapshot().nodes().stream()
                    .filter(item -> item.kind() == RoadNetworkPlan.NodeKind.CITY_JUNCTION
                            && item.countryId() == countryId && item.cityId() == city.id()).findFirst().orElseThrow();
            String state = switch (node.admission()) {
                case READY, RELOCATED -> "building site approved";
                case LEGACY_UNVERIFIED -> "legacy building site";
                default -> "building site unavailable";
            };
            success(source, countryId + ":" + city.id() + " " + city.name() + (city.capital() ? " (capital)" : "") + " — " + state + ".");
        }
        return country.get().cities().size();
    }

    private static int help(CommandSourceStack source) {
        success(source, "/hunterroads status shows the saved road plan. These queries do not build roads or move you.");
        success(source, "/hunterroads cities <country> lists city IDs; city 0 is that country's capital.");
        success(source, "/hunterroads route <fromCountry> <fromCity> <toCountry> <toCity> shows a planned connection.");
        success(source, "Example: /hunterroads route 0 0 0 1 connects country 0's capital and first regional city in the plan.");
        success(source, "Planned distances describe unsurveyed corridors. Construction, crossings and vehicle travel remain pending.");
        return 1;
    }

    private static String identity(SiteKey site) { return site.countryId() + ":" + site.cityId(); }
    private static void success(CommandSourceStack source, String message) { source.sendSuccess(() -> Component.literal(message), false); }
    private static int fail(CommandSourceStack source, String message) { source.sendFailure(Component.literal(message)); return 0; }
}
