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
                .then(Commands.literal("prepare").executes(c -> preparation(c.getSource())))
                .then(Commands.literal("roster").executes(c -> roster(c.getSource())))
                .then(Commands.literal("inspect").executes(c -> inspect(c.getSource())))
                .then(Commands.literal("development").executes(c -> development(c.getSource())))
                .then(Commands.literal("authority").executes(c -> authority(c.getSource()))
                        .then(Commands.literal("status").executes(c -> authority(c.getSource())))
                        .then(Commands.literal("expedition").executes(c -> beginAuthority(c.getSource(),com.huntersandgates.policy.MonarchAuthorityJourney.Kind.DISCOVERY)))
                        .then(Commands.literal("attune").executes(c -> beginAuthority(c.getSource(),com.huntersandgates.policy.MonarchAuthorityJourney.Kind.ATTUNEMENT)))
                        .then(Commands.literal("partial").executes(c -> beginAuthority(c.getSource(),com.huntersandgates.policy.MonarchAuthorityJourney.Kind.PARTIAL)))
                        .then(Commands.literal("complete").executes(c -> beginAuthority(c.getSource(),com.huntersandgates.policy.MonarchAuthorityJourney.Kind.COMPLETE)))
                        .then(Commands.literal("divine").executes(c -> beginAuthority(c.getSource(),com.huntersandgates.policy.MonarchAuthorityJourney.Kind.DIVINE)))
                        .then(Commands.literal("return").executes(c -> {
                            var result=MonarchAuthorityTrials.leave(c.getSource().getPlayerOrException());
                            c.getSource().sendSuccess(()->Component.literal(result),false);return 1;
                        })))
                .then(Commands.literal("routes").executes(c -> routes(c.getSource()))
                        .then(Commands.literal("select").then(Commands.argument("slot",IntegerArgumentType.integer(1,4))
                                .executes(c->{
                                    var player=c.getSource().getPlayerOrException();
                                    if(!VoidRoutes.select(player,IntegerArgumentType.getInteger(c,"slot")-1)){
                                        c.getSource().sendFailure(Component.literal("An earned Void identity and readable owned route record are required."));return 0;
                                    }
                                    return routes(c.getSource());
                                }))))
                .then(Commands.literal("path")
                        .requires(source->source.getEntity() instanceof ServerPlayer p&&NaturalMonarchChoice.enabled(p))
                        .executes(c->paths(c.getSource()))
                        .then(Commands.argument("identity",StringArgumentType.word())
                                .suggests((c,b)->SharedSuggestionProvider.suggest(NaturalMonarchChoice.PATHS,b))
                                .executes(c->path(c.getSource(),StringArgumentType.getString(c,"identity"),false))
                                .then(Commands.literal("confirm").executes(c->path(c.getSource(),StringArgumentType.getString(c,"identity"),true)))))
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

    private static int preparation(CommandSourceStack source) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        if(!player.isAlive() || player.isSpectator() || !MonarchWorldSettings.active(player.server)
                || player.serverLevel()!=player.server.overworld() || MonarchAuthorityTrials.ownsReturn(player)) {
            source.sendFailure(Component.literal("Check your supplies in the Overworld after completing your return."));
            return 0;
        }
        player.sendSystemMessage(Component.literal(MonarchTrialPreparation.describe(player)));
        return 1;
    }

    private static int authority(CommandSourceStack source) throws CommandSyntaxException {
        for(var line:MonarchAuthorityTrials.status(source.getPlayerOrException()))source.sendSuccess(()->Component.literal(line),false);
        return 1;
    }
    private static int beginAuthority(CommandSourceStack source,com.huntersandgates.policy.MonarchAuthorityJourney.Kind kind) throws CommandSyntaxException {
        var result=MonarchAuthorityTrials.begin(source.getPlayerOrException(),kind);source.sendSuccess(()->Component.literal(result),false);return 1;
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

    private static int paths(CommandSourceStack source)throws CommandSyntaxException{
        for(var id:NaturalMonarchChoice.PATHS)path(source,id,false);
        return 1;
    }
    private static int path(CommandSourceStack source,String id,boolean confirm)throws CommandSyntaxException{
        var player=source.getPlayerOrException();
        var denial=NaturalMonarchChoice.denial(player,id);
        if(!denial.isEmpty()){source.sendFailure(Component.literal(id+" — "+denial));return 0;}
        var name=MonarchRoster.byId(id).orElseThrow().name();
        if(!confirm){
            source.sendSuccess(()->Component.literal(name+" uses your only Vessel slot and closes the Shadow path. "
                    +"No Igris credit is awarded. Choose permanently with /huntermonarch path "+id+" confirm"),false);
            return 1;
        }
        if(!NaturalMonarchChoice.choose(player,id)){
            source.sendFailure(Component.literal("The native Vessel claim failed. Check /huntermonarch status."));return 0;
        }
        source.sendSuccess(()->Component.literal("You chose "+name+". Use /huntermonarch development to view your progress."),false);
        return 1;
    }
    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var monarch = MonarchNativeAccess.definition(player);
        source.sendSuccess(() -> Component.literal(monarch.map(d -> d.name() + " lineage. Native level: " + NativeHunterAccess.level(player)
                + ". Use /huntermonarch prepare to check your supplies and worn gear. Authority, trial stages and abilities retain their earned requirements.")
                .orElse(NaturalMonarchChoice.enabled(player)
                        ?"Use /huntermonarch path for independent lineages. Shadow requires the original Job Change. Judgment is an initial awakening."
                        :"No registered Monarch lineage. Complete the native Job Change requirements and your power's trial before selection.")), false);
        source.sendSuccess(() -> Component.literal("Use /huntermonarch authority, /huntermonarch development, /huntermonarch roster, /huntermonarch selection, /huntermonarch inspect or /huntermonarch world."), false);
        return 1;
    }

    private static int inspect(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var nearest = player.serverLevel().getEntitiesOfClass(net.solocraft.entity.HunterEntity.class,
                player.getBoundingBox().inflate(12), e -> e.isAlive() && player.distanceToSqr(e)<=144 && player.hasLineOfSight(e))
                .stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr));
        if (nearest.isEmpty()) {
            source.sendFailure(Component.literal("Stand within 12 blocks of a visible Hunter to inspect their Monarch candidacy."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(nearest.get().getName().getString() + ": "
                + MonarchNativeAccess.npcStatus(nearest.get())), false);
        if (MonarchNativeAccess.identity(nearest.get()).isPresent())
            for (var line : MonarchDevelopment.describe(nearest.get())) source.sendSuccess(() -> Component.literal(line), false);
        return 1;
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
