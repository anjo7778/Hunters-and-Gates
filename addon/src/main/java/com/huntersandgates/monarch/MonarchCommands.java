package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerPolicyServer;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Player-facing inspection and saved-world configuration. No XP or Vessel grants. */
public final class MonarchCommands {
    private MonarchCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntermonarch")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("status").executes(c -> status(c.getSource())))
                .then(Commands.literal("roster").executes(c -> roster(c.getSource())))
                .then(Commands.literal("inspect").executes(c -> inspect(c.getSource())))
                .then(identityCommands())
                .then(Commands.literal("development").executes(c -> development(c.getSource())))
                .then(Commands.literal("army").executes(c -> army(c.getSource()))
                        .then(Commands.literal("formation").then(Commands.argument("formation", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(MonarchArmyOrderState.Formation.values())
                                        .map(MonarchArmyOrderState.Formation::id), b))
                                .executes(c -> formation(c.getSource(), StringArgumentType.getString(c, "formation"))))))
                .then(Commands.literal("routes").executes(c -> routes(c.getSource()))
                        .then(Commands.literal("select").then(Commands.argument("slot",IntegerArgumentType.integer(1,4))
                                .executes(c->{
                                    var player=c.getSource().getPlayerOrException();
                                    if(!VoidRoutes.select(player,IntegerArgumentType.getInteger(c,"slot")-1)){
                                        c.getSource().sendFailure(Component.literal("An earned Void identity and readable owned route record are required."));return 0;
                                    }
                                    return routes(c.getSource());
                                }))))
                .then(Commands.literal("selection").executes(c -> {
                    var player = c.getSource().getPlayerOrException();
                    var denial = MonarchNativeAccess.requestSelection(player);
                    if (denial.isPresent()) { c.getSource().sendFailure(Component.literal(denial.get())); return 0; }
                    return 1;
                }))
                .then(Commands.literal("world").executes(c -> world(c.getSource()))
                        .then(Commands.literal("mode").requires(MonarchCommands::mayEdit)
                                .then(Commands.argument("mode", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(MonarchRules.Mode.values())
                                                .map(m -> m.name().toLowerCase(Locale.ROOT)), b))
                                        .executes(c -> change(c.getSource(), rules -> rules.withMode(
                                                MonarchRules.Mode.valueOf(StringArgumentType.getString(c, "mode").toUpperCase(Locale.ROOT)))))))
                        .then(Commands.literal("reawakening").requires(MonarchCommands::mayEdit)
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(c -> change(c.getSource(), r -> r.withExceptionalAwakenings(BoolArgumentType.getBool(c, "enabled"))))))
                        .then(Commands.literal("candidate_chance").requires(MonarchCommands::mayEdit)
                                .then(Commands.argument("per_million", IntegerArgumentType.integer(0, 1_000_000))
                                        .executes(c -> change(c.getSource(), r -> r.withCandidateChance(IntegerArgumentType.getInteger(c, "per_million"))))))));
    }

    private static boolean mayEdit(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player && PowerPolicyServer.canEdit(player);
    }

    private static int routes(CommandSourceStack source) throws CommandSyntaxException {
        for(var line:VoidRoutes.describe(source.getPlayerOrException()))source.sendSuccess(()->Component.literal(line),false);
        return 1;
    }

    private static int development(CommandSourceStack source) throws CommandSyntaxException {
        for (var line : MonarchDevelopment.describe(source.getPlayerOrException()))
            source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int army(CommandSourceStack source) throws CommandSyntaxException {
        for (var line : MonarchArmyOrders.describe(source.getPlayerOrException()))
            source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int formation(CommandSourceStack source, String requested) throws CommandSyntaxException {
        final MonarchArmyOrderState.Formation selected;
        try { selected = MonarchArmyOrderState.Formation.valueOf(requested.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException unknown) {
            source.sendFailure(Component.literal("Choose an army formation: auto, assault or guard."));
            return 0;
        }
        var denial = MonarchArmyOrders.select(source.getPlayerOrException(), selected);
        if (denial.isPresent()) { source.sendFailure(Component.literal(denial.get())); return 0; }
        return army(source);
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var monarch = MonarchNativeAccess.definition(player);
        source.sendSuccess(() -> Component.literal(monarch.map(d -> d.name() + " lineage. Native level: " + NativeHunterAccess.level(player)
                + ". Authority, trial stages and abilities retain their earned requirements.")
                .orElse("No registered Monarch lineage. Complete the native Job Change requirements and your power's trial before selection.")), false);
        source.sendSuccess(() -> Component.literal(MonarchDisclosure.ownStatus(player)),false);
        source.sendSuccess(() -> Component.literal("Use /huntermonarch identity conceal or reveal to control disclosure. Development, army, roster, selection, inspect and world are also available."), false);
        return 1;
    }

    private static int inspect(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var nearest = player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                player.getBoundingBox().inflate(12), e -> e!=player&&(e instanceof ServerPlayer||e instanceof net.solocraft.entity.HunterEntity)
                        &&e.isAlive()&&!e.isSpectator()&&!e.isInvisible()&&player.distanceToSqr(e)<=144&&player.hasLineOfSight(e))
                .stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr));
        if (nearest.isEmpty()) {
            source.sendFailure(Component.literal("Stand within 12 blocks of a visible Hunter to inspect their disclosed identity."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(nearest.get().getName().getString() + ": "
                + MonarchDisclosure.inspect(player,nearest.get())), false);
        return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> identityCommands(){
        var selected=Commands.argument("hunter",EntityArgument.entity());
        selected.then(Commands.literal("status").executes(c->npcIdentity(c.getSource(),EntityArgument.getEntity(c,"hunter"),null)));
        selected.then(Commands.literal("conceal").executes(c->npcIdentity(c.getSource(),EntityArgument.getEntity(c,"hunter"),false)));
        selected.then(Commands.literal("reveal").executes(c->npcIdentity(c.getSource(),EntityArgument.getEntity(c,"hunter"),true)));
        selected.then(Commands.literal("automatic").executes(c->npcAutomatic(c.getSource(),EntityArgument.getEntity(c,"hunter"))));
        return Commands.literal("identity").executes(c->identity(c.getSource(),null))
                .then(Commands.literal("status").executes(c->identity(c.getSource(),null)))
                .then(Commands.literal("conceal").executes(c->identity(c.getSource(),false)))
                .then(Commands.literal("reveal").executes(c->identity(c.getSource(),true)))
                .then(Commands.literal("npc").requires(source->source.hasPermission(2)).then(selected));
    }
    private static int identity(CommandSourceStack source,Boolean reveal)throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        if(reveal!=null){var denial=MonarchDisclosure.choose(player,reveal,true);
            if(denial.isPresent()){source.sendFailure(Component.literal(denial.get()));return 0;}}
        source.sendSuccess(()->Component.literal(MonarchDisclosure.ownStatus(player)),false);return 1;
    }
    private static int npcIdentity(CommandSourceStack source,net.minecraft.world.entity.Entity target,Boolean reveal){
        if(!(target instanceof net.solocraft.entity.HunterEntity hunter)||MonarchDisclosure.identity(hunter).isEmpty()){
            source.sendFailure(Component.literal("Select an authenticated NPC Monarch; this control never assigns an identity."));return 0;}
        if(reveal!=null){var denial=MonarchDisclosure.choose(hunter,reveal,true);
            if(denial.isPresent()){source.sendFailure(Component.literal(denial.get()));return 0;}}
        source.sendSuccess(()->Component.literal(MonarchDisclosure.ownStatus(hunter)),false);return 1;
    }
    private static int npcAutomatic(CommandSourceStack source,net.minecraft.world.entity.Entity target){
        if(!(target instanceof net.solocraft.entity.HunterEntity hunter)||MonarchDisclosure.identity(hunter).isEmpty())return 0;
        var id=MonarchDisclosure.identity(hunter).orElseThrow();
        var reveal=MonarchDisclosure.displayed(source.getServer(),id.holder(),id.monarch());
        var denial=MonarchDisclosure.choose(hunter,reveal,false);
        if(denial.isPresent()){source.sendFailure(Component.literal(denial.get()));return 0;}
        source.sendSuccess(()->Component.literal("NPC disclosure follows its personality and immediate combat circumstances."),false);return 1;
    }

    private static int roster(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("Monarch development roster. Entries describe the intended power; availability still requires a playable kit and its earned native selection."), false);
        for (var entry : MonarchRoster.definitions()) source.sendSuccess(() -> Component.literal(
                entry.name() + " — " + entry.authority() + ". " + entry.legacyProgression() + "."), false);
        return MonarchRoster.definitions().size();
    }

    private static int world(CommandSourceStack source) {
        var rules = MonarchWorldSettings.rules(source.getServer());
        source.sendSuccess(() -> Component.literal("Monarch mode: " + rules.mode().label() + "; rare ordinary reawakening: "
                + rules.exceptionalAwakenings() + "; NPC candidate eligibility: " + rules.candidateChancePerMillion() + " per million."), false);
        if (rules.active()) source.sendSuccess(() -> Component.literal(
                "Ordinary Hunters retain earned raw power and improve native mastery. Existing families remain saved; retired families are frozen for new acquisition."), false);
        return 1;
    }

    private static int change(CommandSourceStack source, UnaryOperator<MonarchRules> edit) throws CommandSyntaxException {
        var actor = source.getPlayerOrException();
        try {
            var snapshot = PowerPolicyServer.snapshot(actor);
            var proposed = MonarchPolicyPresets.adopt(snapshot.policy(), edit.apply(snapshot.policy().monarchs()),
                    com.huntersandgates.platform.PowerCatalog.get());
            var result = PowerPolicyServer.apply(actor, snapshot.revision(), proposed);
            if (!result.status().equals("applied")) { source.sendFailure(Component.literal(result.message())); return 0; }
            source.sendSuccess(() -> Component.literal(result.message()), false);
            return world(source);
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage()));
            return 0;
        }
    }
}
