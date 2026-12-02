package com.huntersandgates.command;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.history.WorldChronicle;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Initial read-only public archive and explicit owner-only migration; no history injection. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class HistoryCommands {
    private static final int ROWS = 8;
    private HistoryCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        if (!ModList.get().isLoaded("hunter_society")) return;
        event.getDispatcher().register(Commands.literal("hunterhistory")
                .requires(source -> source.getEntity() instanceof ServerPlayer)
                .executes(context -> status(context.getSource()))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("archive")
                        .executes(context -> archive(context.getSource(), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1,
                                (WorldChronicle.MAX_EVENTS + ROWS - 1) / ROWS))
                                .executes(context -> archive(context.getSource(), IntegerArgumentType.getInteger(context, "page")))))
                .then(Commands.literal("enable_existing")
                        .requires(source -> source.getEntity() instanceof ServerPlayer player && CountryServer.canEdit(player))
                        .then(Commands.argument("baseline", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        Arrays.stream(WorldChronicle.Era.values()).map(era -> era.name().toLowerCase(Locale.ROOT)), builder))
                                .executes(context -> {
                                    var player = context.getSource().getPlayerOrException();
                                    WorldChronicle.Era era;
                                    try {
                                        era = WorldChronicle.Era.valueOf(StringArgumentType.getString(context, "baseline").toUpperCase(Locale.ROOT));
                                    } catch (IllegalArgumentException invalid) {
                                        context.getSource().sendFailure(Component.literal("Select first_awakening, developing, established or veteran."));
                                        return 0;
                                    }
                                    var message = NativeChronicleRuntime.enableExisting(player, era);
                                    say(context.getSource(), message);
                                    return 1;
                                }))));
    }

    private static int status(CommandSourceStack source) {
        var snapshot = NativeChronicleRuntime.snapshot(source.getServer());
        if (snapshot.status() == ChronicleStorage.Status.ABSENT) {
            say(source, "World history is not configured. Existing native records are unchanged.");
            if (source.getEntity() instanceof ServerPlayer player && CountryServer.canEdit(player))
                say(source, "To opt in from the current cycle: /hunterhistory enable_existing <baseline>. The baseline is permanent, not a world reset.");
            return 1;
        }
        if (snapshot.status() == ChronicleStorage.Status.QUARANTINED) {
            say(source, "World history is preserved read-only because its saved data could not be decoded.");
            return 0;
        }
        var history = snapshot.chronicle();
        say(source, "World history | baseline " + history.initialEra() + " | starts at cycle " + history.startCycle());
        say(source, "Archived: " + history.archivedCount() + "/" + WorldChronicle.MAX_EVENTS +
                " | pending: " + history.pendingCount() + "/" + WorldChronicle.MAX_PENDING +
                " | regions: " + history.regions().size());
        if (history.captureGap().count() > 0)
            say(source, "WARNING: " + history.captureGap().count() +
                    " failed capture attempt(s); the chronology may be incomplete.");
        if (history.archivedCount() == WorldChronicle.MAX_EVENTS)
            say(source, "Archive capacity reached. Native simulation remains active; pending history is retained.");
        say(source, "Read disclosed records with /hunterhistory archive [page].");
        return 1;
    }

    private static int archive(CommandSourceStack source, int page) {
        var found = NativeChronicleRuntime.configured(source.getServer());
        if (found.isEmpty()) {
            say(source, "No readable world history is configured.");
            return 0;
        }
        var history = found.get();
        int offset = (page - 1) * ROWS;
        var records = history.publicPage(offset, ROWS);
        say(source, "World history | page " + page + " | public records only");
        if (records.isEmpty()) say(source, "No public records on this page.");
        for (var record : records) {
            String provenance = switch (record.origin()) {
                case BACKSTORY -> "Pre-world context";
                case COMMITTED -> "Recorded";
                case RUMOR -> "Unverified";
            };
            say(source, "Cycle " + record.cycle() + " | " + provenance + " | " +
                    record.kind().name().toLowerCase(Locale.ROOT).replace('_', ' '));
        }
        return 1;
    }

    private static void say(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }
}
