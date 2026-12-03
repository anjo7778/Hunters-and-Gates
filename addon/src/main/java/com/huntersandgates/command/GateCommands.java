package com.huntersandgates.command;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.gate.GateAccessService;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import java.util.function.BiFunction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Nearby gate permissions; native gate ownership and entry remain authoritative. */
public final class GateCommands {
    private static final String NO_GATE = "No nearby gate found. Stand within 16 blocks of a gate in the Overworld and try again.";

    private GateCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("huntergates")
                .executes(context -> status(context.getSource()))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("help").executes(context -> help(context.getSource())))
                .then(Commands.literal("raidintel").executes(context -> raidIntel(context.getSource())))
                .then(Commands.literal("raidroute").executes(context -> raidRoute(context.getSource())))
                .then(Commands.literal("raidretreat")
                        .then(Commands.literal("on").executes(context -> raidRetreat(context.getSource(),true)))
                        .then(Commands.literal("off").executes(context -> raidRetreat(context.getSource(),false))))
                .then(Commands.literal("raidplan")
                        .then(Commands.literal("nearby").executes(context -> nearbyRaidPlan(context.getSource())))
                        .then(Commands.argument("threat", IntegerArgumentType.integer(1,9))
                                .executes(context -> raidPlan(context.getSource(),IntegerArgumentType.getInteger(context,"threat")))));

        var permit = Commands.literal("permit");
        var grantTarget = Commands.argument("player", EntityArgument.player());
        for (GateRightsState.Mode mode : GateRightsState.Mode.values()) {
            String name = mode.name().toLowerCase(Locale.ROOT);
            permit.then(Commands.literal(name).executes(context -> mutate(context.getSource(),
                    (player, gate) -> GateAccessService.requestAssociationPermit(player, gate, mode))));
            grantTarget.then(Commands.literal(name)
                    .then(Commands.argument("days", IntegerArgumentType.integer(1, 30))
                            .executes(context -> {
                                var recipient = EntityArgument.getPlayer(context, "player").getUUID();
                                int days = IntegerArgumentType.getInteger(context, "days");
                                return mutate(context.getSource(), (player, gate) ->
                                        GateAccessService.grant(player, gate, recipient, mode, days));
                            })));
        }
        root.then(permit)
                .then(Commands.literal("grant").then(grantTarget))
                .then(Commands.literal("revoke")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> {
                                    var recipient = EntityArgument.getPlayer(context, "player").getUUID();
                                    return mutate(context.getSource(), (player, gate) ->
                                            GateAccessService.revoke(player, gate, recipient));
                                })))
                .then(Commands.literal("policy").requires(GateCommands::canChangePolicy)
                        .then(Commands.literal("public").executes(context -> mutate(context.getSource(),
                                (player, gate) -> GateAccessService.configure(player, gate, null))))
                        .then(Commands.literal("association").executes(context -> mutate(context.getSource(),
                                (player, gate) -> GateAccessService.configure(player, gate, GateRightsState.Restriction.ASSOCIATION))))
                        .then(Commands.literal("government").executes(context -> mutate(context.getSource(),
                                (player, gate) -> GateAccessService.configure(player, gate, GateRightsState.Restriction.GOVERNMENT)))));
        event.getDispatcher().register(root);
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Entity gate = GateAccessService.nearestGate(player);
        if (gate == null) return fail(source, NO_GATE);
        for (String line : GateAccessService.describe(player, gate)) success(source, line);
        return 1;
    }

    private static int raidPlan(CommandSourceStack source,int threat) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        try {
            for(String line:com.huntersandgates.society.raid.NativeTacticalRaidAdviser.describe(player,threat))
                success(source,line);
            return 1;
        } catch(IllegalArgumentException unavailable){return fail(source,unavailable.getMessage());}
    }

    private static int raidIntel(CommandSourceStack source) throws CommandSyntaxException {
        for(String line:com.huntersandgates.society.raid.NativeRaidRecon.describe(source.getPlayerOrException()))success(source,line);
        return 1;
    }

    private static int raidRoute(CommandSourceStack source) throws CommandSyntaxException {
        for(String line:com.huntersandgates.society.raid.NativeRaidTraversal.describe(source.getPlayerOrException()))success(source,line);
        return 1;
    }

    private static int raidRetreat(CommandSourceStack source,boolean withdraw) throws CommandSyntaxException {
        var result=com.huntersandgates.society.raid.NativeRaidRetreatOrder.set(source.getPlayerOrException(),withdraw);
        if(!result.ok())return fail(source,result.message());
        success(source,result.message());
        return 1;
    }

    private static int nearbyRaidPlan(CommandSourceStack source) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        var gate=GateAccessService.nearestGate(player);
        if(gate==null)return fail(source,NO_GATE);
        try{
            for(String line:com.huntersandgates.society.raid.NativeTacticalRaidAdviser.describeNearby(player,gate))
                success(source,line);
            return 1;
        }catch(IllegalArgumentException unavailable){return fail(source,unavailable.getMessage());}
    }

    private static int mutate(CommandSourceStack source,
                              BiFunction<ServerPlayer, Entity, GateAccessService.Result> action)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Entity gate = GateAccessService.nearestGate(player);
        if (gate == null) return fail(source, NO_GATE);
        // Command visibility is only a convenience. The service checks current
        // identity, ownership, location, eligibility and saved state on every call.
        GateAccessService.Result result = action.apply(player, gate);
        if (!result.ok()) return fail(source, result.message());
        success(source, result.message());
        return 1;
    }

    private static int help(CommandSourceStack source) {
        success(source, "Hunters & Gates gate access:");
        success(source, "Stand within 16 blocks of a gate in the Overworld. These commands use the nearest gate.");
        success(source, "/huntergates [status] shows the gate owner, restrictions and your entry permissions.");
        success(source, "/huntergates raidplan <1-9> gives the guild master a conservative NPC roster estimate, not raid authorization.");
        success(source, "/huntergates raidplan nearby assesses saved NPC squads against a visible nearby Gate's native rank and hypothetical threats.");
        success(source, "/huntergates raidintel shows actual hostile sightings made by your current confirmed raid helpers.");
        success(source, "/huntergates raidroute shows your recorded return waypoints in a verified generated instance; not exit permission.");
        success(source, "/huntergates raidretreat <on|off> requests or cancels regrouping during a confirmed raid; native danger, entry and exit rules remain.");
        success(source, "/huntergates permit <solo|party|both> requests Association permission for one world day, subject to eligibility.");
        success(source, "/huntergates grant <player> <solo|party|both> <days:1-30> grants temporary entry; /huntergates revoke <player> removes a grant you control. The recipient must be online.");
        success(source, "Guild masters manage permissions for their guild's gate. The world owner manages Association/government gate permissions.");
        success(source, "Permission duration uses world days, not real-world time. Solo permission and party permission are separate; both covers either entry mode.");
        success(source, "Standard solo requirements still apply. The gate screen's paid solo override is a separate action; these commands do not charge that fee or turn it into a party permit.");
        if (canChangePolicy(source)) {
            success(source, "/huntergates policy <public|association|government> changes the nearby gate's civic restriction. Public keeps its guild ownership and standard entry rules.");
        }
        return 1;
    }

    private static boolean canChangePolicy(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player && CountryServer.canEdit(player);
    }

    private static void success(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}
