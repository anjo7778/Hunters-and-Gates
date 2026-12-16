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
                .then(Commands.literal("readiness").executes(context -> readiness(context.getSource())))
                .then(Commands.literal("help").executes(context -> help(context.getSource())))
                .then(Commands.literal("raidplan").then(Commands.argument("threat", IntegerArgumentType.integer(1,9))
                        .executes(context -> raidPlan(context.getSource(),IntegerArgumentType.getInteger(context,"threat")))));

        if(!com.huntersandgates.society.gate.NativeGateClearance.enabled() && com.huntersandgates.society.gate.ContextualSolo.enabled()){
            root.then(Commands.literal("challenge").then(Commands.literal("confirm").executes(context->{
                var p=context.getSource().getPlayerOrException();
                if(!com.huntersandgates.society.gate.ContextualSolo.request(p,GateAccessService.nearestGate(p)))
                    return fail(context.getSource(),"Contextual entry unavailable. Check the Gate, solo rights, earned Divine counter, health, mana and food.");
                p.sendSystemMessage(Component.literal("Solo request sent. Wait for native Gate confirmation."));
                return 1;
            })));
        }
        if(com.huntersandgates.society.gate.NativeGateClearance.enabled()) {
            root.then(Commands.literal("trespass").executes(context->{
                var p=context.getSource().getPlayerOrException();
                var gate=GateAccessService.nearestGate(p);
                if(gate==null)return fail(context.getSource(),NO_GATE);
                return com.huntersandgates.society.gate.NativeGateClearance.trespass(p,gate,null);
            }).then(Commands.literal("confirm").then(Commands.argument("gate",net.minecraft.commands.arguments.UuidArgument.uuid())
                    .executes(context->{
                        var p=context.getSource().getPlayerOrException();
                        var gate=GateAccessService.nearestGate(p);
                        if(gate==null)return fail(context.getSource(),NO_GATE);
                        return com.huntersandgates.society.gate.NativeGateClearance.trespass(p,gate,
                                net.minecraft.commands.arguments.UuidArgument.getUuid(context,"gate"));
                    }))));
            var solo=Commands.literal("solo");
            for(String action:java.util.List.of("review","cancel"))
                solo.then(Commands.literal(action).executes(c ->
                        com.huntersandgates.city.ui.ImportedDeskRouting.review(c.getSource().getPlayerOrException(),action,null)));
            for(String action:java.util.List.of("accept","decline"))
                solo.then(Commands.literal(action)
                        .then(Commands.argument("offer",net.minecraft.commands.arguments.UuidArgument.uuid())
                                .executes(c -> com.huntersandgates.city.ui.ImportedDeskRouting.review(
                                        c.getSource().getPlayerOrException(),action,
                                        net.minecraft.commands.arguments.UuidArgument.getUuid(c,"offer")))));
            root.then(solo.then(Commands.literal("apply").executes(context -> {
                var p=context.getSource().getPlayerOrException();
                var gate=GateAccessService.nearestGate(p);
                if(gate==null)return fail(context.getSource(),NO_GATE);
                return com.huntersandgates.society.gate.NativeGateClearance.apply(p,gate);
            })));
        }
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

    /** Never return private combat, mana or progression details to a command
     * block, log recipient or administrator executing on somebody else's behalf. */
    private static int readiness(CommandSourceStack source) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        var gate=GateAccessService.nearestGate(player);
        if(gate==null)return fail(source,NO_GATE);
        if(!player.isAlive() || player.isRemoved() || player.isSpectator()
                || player.server.getPlayerList().getPlayer(player.getUUID())!=player
                || player.serverLevel()!=gate.level() || !player.hasLineOfSight(gate)) {
            player.sendSystemMessage(Component.literal("Stand in view of the nearest Gate to assess your readiness."));
            return 0;
        }
        var rights=GateAccessService.authorize(player,gate,GateRightsState.Mode.SOLO);
        var party=GateAccessService.authorize(player,gate,GateRightsState.Mode.PARTY);
        if(!rights.allowed()){
            player.sendSystemMessage(Component.literal(rights.reason()));
            if(party.allowed()) player.sendSystemMessage(Component.literal(
                    "Your party permission is separate. Check the Gate menu for group requirements."));
            return 0;
        }
        var snapshot=com.nexshey.huntersociety.gate.GateEntryManager.buildSnapshot(player,gate,"");
        boolean alpha3=com.huntersandgates.society.gate.NativeGateClearance.enabled();
        if(alpha3)player.sendSystemMessage(Component.literal(com.huntersandgates.society.gate.NativeGateClearance.advice(player,gate)));
        var lines=com.huntersandgates.assessment.GateReadiness.describe(snapshot,
                player.getHealth(),player.getMaxHealth(),
                com.huntersandgates.integration.NativeHunterAccess.mana(player),
                com.huntersandgates.integration.NativeHunterAccess.maxMana(player),
                com.huntersandgates.monarch.god.NativeGodQualification.earned(player),party.allowed(),alpha3);
        for(var line:lines)player.sendSystemMessage(Component.literal(line));
        if(snapshot!=null&&snapshot.getByte("valid")==1&&gate.getStringUUID().equals(snapshot.getString("gateKey"))){
            var timers=com.huntersandgates.families.sans.ranged.RangedHudTelemetry.gateCooldowns(player);
            if(!timers.isEmpty())player.sendSystemMessage(Component.literal(timers));
        }
        var advice=alpha3?"":com.huntersandgates.society.gate.ContextualSolo.advice(player,gate,snapshot);
        if(!advice.isEmpty()) player.sendSystemMessage(Component.literal(advice));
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
        if(com.huntersandgates.society.gate.NativeGateClearance.enabled())
            success(source,"/huntergates solo apply requests exceptional clearance and attempts immediate entry at the nearest eligible Gate.");
        if(com.huntersandgates.society.gate.NativeGateClearance.enabled())
            success(source,"/huntergates trespass shows the consequences of illegal entry. Separate confirmation required.");
        success(source, "/huntergates readiness privately compares your current condition and the native solo decision.");
        success(source, "/huntergates raidplan <1-9> gives the guild master a conservative NPC roster estimate, not raid authorization.");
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
