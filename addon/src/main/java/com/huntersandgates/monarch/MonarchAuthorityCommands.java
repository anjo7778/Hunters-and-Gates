package com.huntersandgates.monarch;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.JudgmentAuthorityAttunement;
import com.huntersandgates.families.sans.JudgmentAuthorityProgress;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.AuthoritySettings;
import com.huntersandgates.policy.PowerPolicyServer;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Original-holder progression and the existing world owner's independent Authority settings. No grant command. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MonarchAuthorityCommands {
    private static final List<String> WORLD_SWITCHES = List.of("npc_fragments", "npc_trading", "npc_partial", "npc_complete");
    private static final List<String> FAMILY_SWITCHES = List.of("fragments", "trading", "partial", "complete");
    private static final List<String> ACTIONS = List.of("winter_hold", "winter_follow", "winter_reform", "creation_sentinel", "void_recall");
    private MonarchAuthorityCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntermonarch").then(Commands.literal("authority")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("status").executes(c -> status(c.getSource())))
                .then(Commands.literal("research").executes(c -> research(c.getSource()))
                        .then(Commands.literal("disclose").then(Commands.argument("discovery", UuidArgument.uuid())
                                .executes(c -> disclose(c.getSource(), UuidArgument.getUuid(c, "discovery"))))))
                .then(Commands.literal("attune").executes(c -> attune(c.getSource())))
                .then(Commands.literal("begin").then(Commands.argument("stage", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("partial", "complete"), b))
                        .executes(c -> begin(c.getSource(), StringArgumentType.getString(c, "stage")))))
                .then(Commands.literal("abandon").executes(c -> {
                    tell(c.getSource(), MonarchAuthorityTrials.abandon(c.getSource().getPlayerOrException())); return 1;
                }))
                .then(Commands.literal("donate").executes(c -> donate(c.getSource())))
                .then(Commands.literal("action").then(Commands.argument("action", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ACTIONS, b))
                        .executes(c -> action(c.getSource(), StringArgumentType.getString(c, "action")))))
                .then(Commands.literal("settings").executes(c -> settings(c.getSource()))
                        .then(Commands.literal("set").requires(MonarchAuthorityCommands::mayEdit)
                                .then(Commands.argument("setting", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(WORLD_SWITCHES, b))
                                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                                .executes(c -> setting(c.getSource(), StringArgumentType.getString(c, "setting"),
                                                        BoolArgumentType.getBool(c, "enabled"))))))
                        .then(Commands.literal("rarity").requires(MonarchAuthorityCommands::mayEdit)
                                .then(Commands.argument("per_million", IntegerArgumentType.integer(0, 1_000_000))
                                        .executes(c -> change(c.getSource(), old -> new AuthoritySettings(old.npcFragmentOwnership(),
                                                old.npcTrading(), old.npcPartial(), old.npcComplete(),
                                                IntegerArgumentType.getInteger(c, "per_million"), old.npcAccess())))))
                        .then(Commands.literal("family").requires(MonarchAuthorityCommands::mayEdit)
                                .then(Commands.argument("monarch", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(AuthoritySettings.IDENTITIES.stream().sorted(), b))
                                        .then(Commands.argument("access", StringArgumentType.word())
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(FAMILY_SWITCHES, b))
                                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                                        .executes(c -> family(c.getSource(), StringArgumentType.getString(c, "monarch"),
                                                                StringArgumentType.getString(c, "access"), BoolArgumentType.getBool(c, "enabled"))))))))));
    }

    private static boolean mayEdit(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player && PowerPolicyServer.canEdit(player);
    }

    private static int research(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var holder = AuthorityFragmentCustody.holder(player);
        if (holder == null || !PowerPolicyServer.authorityHealthy(source.getServer())) {
            source.sendFailure(Component.literal("Your original Authority research records are unavailable."));
            return 0;
        }
        var known = PowerPolicyServer.authorityLedger(source.getServer()).knownDiscoveries(holder);
        tell(source, "Private Authority research: " + known.size() + " verified original fragment discoveries.");
        if (known.isEmpty()) {
            tell(source, "A committed discovery in an actual exceptional dungeon is required. Failed rolls and purchased fragments are not personal discoveries.");
            return 1;
        }
        for (var discovery : known.stream().limit(16).toList()) {
            var name = MonarchRoster.byId(discovery.monarch()).map(MonarchRoster.Definition::name)
                    .orElse(discovery.monarch());
            tell(source, name + " fragment — discovered at world tick " + discovery.discoveredAt() + " | Discovery " + discovery.event() + ".");
        }
        if (known.size() > 16) tell(source, "Showing the 16 latest original discoveries.");
        tell(source, "This is historical research only. It grants no item, ownership, mastery or Authority stage.");
        tell(source, "To voluntarily publish a generic discovery report: /huntermonarch authority research disclose <discovery UUID>. Your public Hunter name will appear in the report.");
        return 1;
    }

    private static int disclose(CommandSourceStack source, java.util.UUID discovery) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!ModList.get().isLoaded("hunter_society")) {
            source.sendFailure(Component.literal("Native Hunter Society public research is unavailable."));
            return 0;
        }
        var result = com.huntersandgates.society.civic.CivicService.discloseAuthorityDiscovery(player, discovery);
        if (result.ok()) tell(source, result.message()); else source.sendFailure(Component.literal(result.message()));
        return result.ok() ? 1 : 0;
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var actor = source.getPlayerOrException();
        if (MonarchNativeAccess.identity(actor).filter("judgment"::equals).isPresent())
            tell(source, JudgmentAuthorityProgress.describe(actor));
        else for (String line : MonarchAuthorityTrials.describe(actor)) tell(source, line);
        tell(source, "Use /huntermonarch authority attune with your original compatible fragment; begin partial or complete from safe Overworld ground to enter your personal trial. Judgment uses /hunterjudgment enter partial or authority.");
        tell(source, "Use /huntermonarch authority research to review your own verified fragment discoveries privately.");
        return 1;
    }

    private static int attune(CommandSourceStack source) throws CommandSyntaxException {
        var actor = source.getPlayerOrException();
        tell(source, MonarchNativeAccess.identity(actor).filter("judgment"::equals).isPresent()
                ? JudgmentAuthorityAttunement.attune(actor) : MonarchAuthorityTrials.attune(actor));
        return 1;
    }

    private static int begin(CommandSourceStack source, String requested) throws CommandSyntaxException {
        var stage = switch (requested.toLowerCase(Locale.ROOT)) {
            case "partial" -> AuthorityLedger.Stage.PARTIAL;
            case "complete" -> AuthorityLedger.Stage.COMPLETE;
            default -> null;
        };
        if (stage == null) { source.sendFailure(Component.literal("Choose the separate partial or complete trial.")); return 0; }
        tell(source, MonarchAuthorityTrials.begin(source.getPlayerOrException(), stage));
        return 1;
    }

    private static int donate(CommandSourceStack source) throws CommandSyntaxException {
        if (!ModList.get().isLoaded("hunter_society")) {
            source.sendFailure(Component.literal("Native Hunter Society guild storage is unavailable.")); return 0;
        }
        var result = com.huntersandgates.society.commerce.AuthorityFragmentCommerce.donatePlayerToGuild(source.getPlayerOrException());
        if (result.ok()) tell(source, result.message()); else source.sendFailure(Component.literal(result.message()));
        return result.ok() ? 1 : 0;
    }
    private static int action(CommandSourceStack source, String action) throws CommandSyntaxException {
        if (!ACTIONS.contains(action) || !com.huntersandgates.platform.PowerRuntime.authorityCommand(source.getPlayerOrException(), action)) {
            source.sendFailure(Component.literal("This order needs its earned Authority stage and a ready, paid source: a Winter Guardian, Cold Bastion, Creation Guardian or Void field. The original cost, health and remaining lifetime apply."));
            return 0;
        }
        tell(source, "Authority order accepted: " + action.replace('_', ' ') + ".");
        return 1;
    }

    private static int settings(CommandSourceStack source) {
        if (!PowerPolicyServer.authorityHealthy(source.getServer())) {
            source.sendFailure(Component.literal("Authority records are unavailable; the original save is preserved.")); return 0;
        }
        var settings = PowerPolicyServer.authorityLedger(source.getServer()).settings();
        tell(source, "Authority settings: NPC fragments=" + settings.npcFragmentOwnership() + ", NPC trading=" + settings.npcTrading()
                + ", NPC Partial=" + settings.npcPartial() + ", NPC Complete=" + settings.npcComplete()
                + "; discovery=" + settings.discoveryChancePerMillion() + " per million authenticated exceptional instances.");
        for (var monarch : MonarchRoster.definitions()) {
            var rule = settings.npcAccess().get(monarch.id());
            tell(source, monarch.name() + ": fragments=" + rule.fragments() + ", trading=" + rule.trading()
                    + ", partial=" + rule.partial() + ", complete=" + rule.complete() + ".");
        }
        tell(source, "These switches retain each family's native availability, earned mastery, trials, System ownership and NPC rank ceiling. Previously decided dungeon discoveries are never rerolled.");
        return 1;
    }

    private static int setting(CommandSourceStack source, String key, boolean enabled) throws CommandSyntaxException {
        if (!WORLD_SWITCHES.contains(key)) {
            source.sendFailure(Component.literal("Choose npc_fragments, npc_trading, npc_partial or npc_complete.")); return 0;
        }
        return change(source, old -> new AuthoritySettings(key.equals("npc_fragments") ? enabled : old.npcFragmentOwnership(),
                key.equals("npc_trading") ? enabled : old.npcTrading(), key.equals("npc_partial") ? enabled : old.npcPartial(),
                key.equals("npc_complete") ? enabled : old.npcComplete(), old.discoveryChancePerMillion(), old.npcAccess()));
    }

    private static int family(CommandSourceStack source, String monarch, String access, boolean enabled) throws CommandSyntaxException {
        if (!AuthoritySettings.IDENTITIES.contains(monarch) || !FAMILY_SWITCHES.contains(access)) {
            source.sendFailure(Component.literal("Choose a registered Monarch and fragments, trading, partial or complete.")); return 0;
        }
        return change(source, old -> {
            var previous = old.npcAccess().get(monarch);
            var rules = new LinkedHashMap<>(old.npcAccess());
            rules.put(monarch, new AuthoritySettings.NpcRule(access.equals("fragments") ? enabled : previous.fragments(),
                    access.equals("trading") ? enabled : previous.trading(), access.equals("partial") ? enabled : previous.partial(),
                    access.equals("complete") ? enabled : previous.complete()));
            return new AuthoritySettings(old.npcFragmentOwnership(), old.npcTrading(), old.npcPartial(), old.npcComplete(),
                    old.discoveryChancePerMillion(), rules);
        });
    }

    private static int change(CommandSourceStack source, UnaryOperator<AuthoritySettings> edit) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!PowerPolicyServer.canEdit(player)) {
            source.sendFailure(Component.literal("Only this world's existing settings owner may change Authority access.")); return 0;
        }
        if (!PowerPolicyServer.authorityHealthy(player.server)) {
            source.sendFailure(Component.literal("Authority records are awaiting save recovery.")); return 0;
        }
        try {
            long revision = PowerPolicyServer.revision(player.server);
            var current = PowerPolicyServer.authorityLedger(player.server);
            var next = current.withSettings(edit.apply(current.settings()));
            if (!PowerPolicyServer.updateAuthorityLedger(player.server, revision, current, next)) {
                source.sendFailure(Component.literal("The original Authority settings could not be saved. Reload their current state before retrying.")); return 0;
            }
            return settings(source);
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal("Authority settings were rejected: " + invalid.getMessage())); return 0;
        }
    }

    private static void tell(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }
}
