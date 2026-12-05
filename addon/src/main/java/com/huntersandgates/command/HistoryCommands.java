package com.huntersandgates.command;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.HistoricalLegacy;
import com.huntersandgates.history.HistoricalArcs;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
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
                .then(Commands.literal("artifact")
                        .requires(source -> source.getEntity() instanceof ServerPlayer player && CountryServer.canEdit(player))
                        .executes(context -> artifact(context.getSource(), 0))
                        .then(Commands.literal("status").executes(context -> artifact(context.getSource(), 0)))
                        .then(Commands.literal("enable").executes(context -> artifactEdit(context.getSource(), true)))
                        .then(Commands.literal("disable").executes(context -> artifactEdit(context.getSource(), false)))
                        .then(Commands.literal("page").then(Commands.argument("page", IntegerArgumentType.integer(1, 32))
                                .executes(context -> artifact(context.getSource(), IntegerArgumentType.getInteger(context, "page"))))))
                .then(Commands.literal("eras").executes(context -> eras(context.getSource())))
                .then(Commands.literal("open").executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    if (!com.huntersandgates.history.HistoryArchiveNetwork.open(player)) {
                        context.getSource().sendFailure(Component.literal("History screen is unavailable or busy. Use /hunterhistory archive or retry."));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("archive")
                        .executes(context -> archive(context.getSource(), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1,
                                (WorldChronicle.MAX_EVENTS + ROWS - 1) / ROWS))
                                .executes(context -> archive(context.getSource(), IntegerArgumentType.getInteger(context, "page")))))
                .then(Commands.literal("crises")
                        .then(Commands.argument("country", IntegerArgumentType.integer(0, 31))
                                .executes(context -> crises(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "country"), 1))
                                .then(Commands.argument("page", IntegerArgumentType.integer(1,
                                        (WorldChronicle.MAX_EVENTS + ROWS - 1) / ROWS))
                                        .executes(context -> crises(context.getSource(),
                                                IntegerArgumentType.getInteger(context, "country"),
                                                IntegerArgumentType.getInteger(context, "page"))))))
                .then(Commands.literal("legacy")
                        .executes(context -> legacy(context.getSource(), null))
                        .then(Commands.argument("hunter", StringArgumentType.greedyString())
                                .executes(context -> legacy(context.getSource(),
                                        StringArgumentType.getString(context, "hunter")))))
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

    private static int artifact(CommandSourceStack source, int page) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!CountryServer.canEdit(player)) return 0;
        var lines = page == 0 ? com.huntersandgates.equipment.NativeAegisHistory.status(player)
                : com.huntersandgates.equipment.NativeAegisHistory.page(player, page);
        for (var line : lines) say(source, line);
        return 1;
    }
    private static int artifactEdit(CommandSourceStack source, boolean enabled) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var result = com.huntersandgates.equipment.NativeAegisHistory.configure(source.getPlayerOrException(), enabled);
        if (result.ok()) say(source, result.message()); else source.sendFailure(Component.literal(result.message()));
        return result.ok() ? 1 : 0;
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
        var countries = CountryServer.data(source.getServer());
        if (countries.healthy() && countries.state().diplomaticHistoryOverflow() > 0)
            say(source, "WARNING: Country diplomatic journal reached capacity; " +
                    countries.state().diplomaticHistoryOverflow() + " policy changes were not retained in that journal.");
        if (NativeChronicleRuntime.monsterImportBlocked(history))
            say(source, "WARNING: Some public monster observations could not be retained this session.");
        say(source, "Open /hunterhistory open, read /hunterhistory archive [page], /hunterhistory crises <country index> [page], or /hunterhistory legacy [public Hunter name].");
        return 1;
    }

    private static int eras(CommandSourceStack source) {
        var found = NativeChronicleRuntime.configured(source.getServer());
        var countries = CountryServer.data(source.getServer());
        if (found.isEmpty() || !countries.healthy() || countries.state().seed() != found.get().seed()) {
            say(source, "No readable regional history is configured.");
            return 0;
        }
        var history = found.get();
        say(source, "Regional historical maturity | starting baseline " + history.initialEra());
        for (var country : countries.state().countries()) {
            var region = CivicChronicleSource.countryRegion(history.seed(), country.id());
            if (history.containsRegion(region))
                say(source, country.name() + " | " + history.recognizedEra(region));
        }
        say(source, "Recognition follows recorded evidence; it does not change rank, time or infrastructure.");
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

    private static int crises(CommandSourceStack source, int country, int page) {
        var found = NativeChronicleRuntime.configured(source.getServer());
        var countries = CountryServer.data(source.getServer());
        if (found.isEmpty() || !countries.healthy() || country >= countries.state().config().countryCount()) {
            say(source, "No readable public crisis archive for that country index.");
            return 0;
        }
        var history = found.get();
        var state = countries.state();
        var region = CivicChronicleSource.countryRegion(state.seed(), country);
        if (!history.containsRegion(region)) {
            say(source, "This country is outside the configured chronology.");
            return 0;
        }
        var arcs = HistoricalArcs.crises(history, region, (page - 1) * ROWS, ROWS, who -> false);
        say(source, state.country(country).name() + " | recorded public crisis episodes | page " + page);
        say(source, "Highest observed milestone, not current danger, exact occurrence date or proof of reconstruction.");
        if (arcs.isEmpty()) say(source, "No retained anonymous crisis episodes on this page.");
        for (var arc : arcs)
            say(source, "First recorded cycle " + arc.started() + " | " +
                    arc.cause().name().toLowerCase(Locale.ROOT).replace('_', ' ') + " | " +
                    arc.stage().name().toLowerCase(Locale.ROOT) + " | " + arc.chapterCount() + " chapter(s)");
        return 1;
    }

    private static int legacy(CommandSourceStack source, String name) {
        var found = NativeChronicleRuntime.configured(source.getServer());
        var services = SocietyServices.state(source.getServer());
        if (found.isEmpty() || services == null) {
            say(source, "No readable public history is available.");
            return 0;
        }
        var civic = services.civic();
        CivicState.Registration person;
        if (name == null && source.getEntity() instanceof ServerPlayer player) {
            person = civic.registration(player.getUUID());
        } else {
            if (name == null || name.length() > 80) return 0;
            var matches = civic.registrations().stream()
                    .filter(value -> !value.concealed() &&
                            value.status() != CivicState.LicenseStatus.UNREGISTERED &&
                            value.name().equalsIgnoreCase(name.strip()))
                    .limit(2).toList();
            if (matches.size() != 1) {
                say(source, "No unique disclosed Hunter matches that name.");
                return 0;
            }
            person = matches.getFirst();
        }
        if (person == null || person.concealed() || person.status() == CivicState.LicenseStatus.UNREGISTERED) {
            say(source, "No disclosed Hunter legacy is available.");
            return 0;
        }
        var view = HistoricalLegacy.view(found.get(), person.id(), id -> {
            var current = civic.registration(id);
            return current != null && !current.concealed() &&
                    current.status() != CivicState.LicenseStatus.UNREGISTERED;
        });
        if (view.isEmpty()) {
            say(source, "No retained public historical achievements or career transitions yet.");
            return 0;
        }
        var legacy = view.get();
        say(source, person.name() + " | " + (legacy.legendary() ? "Recognized historical legend" : "Recorded Hunter legacy"));
        say(source, "Retained public achievements: " + legacy.achievements() + " | Recorded career: " + legacy.career());
        say(source, "Historical recognition is not a rank, stat boost or additional native reward.");
        return 1;
    }

    private static void say(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }
}
