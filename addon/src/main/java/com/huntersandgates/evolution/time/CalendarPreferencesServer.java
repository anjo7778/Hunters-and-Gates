package com.huntersandgates.evolution.time;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import java.nio.file.Files;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Authenticated owner edits and read-only calendar projections, using the existing saved clock and country registry. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class CalendarPreferencesServer {
    public record Snapshot(boolean healthy, CalendarPreferences preferences, String notice) {}
    public record Result(boolean accepted, String message) {}
    private static final Map<MinecraftServer, CalendarPreferencesSavedData> ACTIVE = new WeakHashMap<>();
    private CalendarPreferencesServer() {}

    public static Snapshot status(MinecraftServer server) {
        CountryServer.requireThread(server);
        var saved = data(server);
        if (saved == null) return new Snapshot(true, CalendarPreferences.defaults(server.overworld().getSeed()),
                "Local offsets, annual notices and opening schedules have not been configured.");
        if (!saved.healthy(server.overworld().getSeed())) return unavailable();
        var preferences = saved.state();
        var countries = CountryServer.data(server);
        if (!countries.healthy() || countries.state().seed() != server.overworld().getSeed()
                || !preferences.usesOnlyCountries(countries.state().countries().stream().map(c -> c.id()).collect(Collectors.toSet())))
            return new Snapshot(false, null, "Calendar preferences reference unavailable original country records; the saved policy is preserved read-only.");
        return new Snapshot(true, preferences, "Calendar preferences are current.");
    }

    public static int localCountry(ServerPlayer viewer) {
        CountryServer.requireThread(viewer.getServer());
        if (!viewer.level().dimension().equals(Level.OVERWORLD)) return CalendarPreferences.WORLD;
        var countries = CountryServer.data(viewer.getServer());
        return countries.healthy() && countries.state().seed() == viewer.getServer().overworld().getSeed()
                ? countries.state().countryAt(viewer.getX(), viewer.getZ()) : CalendarPreferences.WORLD;
    }

    public static CalendarOpening opening(MinecraftServer server, int country, CalendarPreferences.Service service) {
        CountryServer.requireThread(server); Objects.requireNonNull(service);
        // An untouched world keeps its original admission and does not create preferences or read a clock.
        var saved = data(server);
        if (saved == null) return CalendarOpening.unrestricted();
        if (!saved.healthy(server.overworld().getSeed())) return CalendarOpening.unavailable(unavailable().notice());
        if (!saved.state().restricts(country, service)) return CalendarOpening.unrestricted();
        var current = status(server);
        if (!current.healthy()) return CalendarOpening.unavailable(current.notice());
        return CalendarOpening.assess(current.preferences(), country, service, LivingTimeServer.status(server));
    }

    public static Result offset(CommandSourceStack source, long revision, int country, int minutes) {
        return edit(source, revision, country, false, p -> p.withOffset(revision, country, minutes),
                minutes == 0 ? "Country offset removed; this region uses the world clock." : "Country local-time offset saved. Native event order is unchanged.");
    }
    public static Result notice(CommandSourceStack source, long revision, CalendarPreferences.AnnualNotice notice) {
        Objects.requireNonNull(notice);
        return edit(source, revision, notice.country(), true, p -> {
            if (notice.closedServices() != 0) requireActiveClock(source.getServer());
            return p.withNotice(revision, notice);
        }, notice.closedServices() == 0 ? "Annual notice saved. It appears on its local date and creates no rewards or historical event."
                : "Owner-authored holiday saved. " + CalendarInputs.closureText(notice) + " on this country's local annual date; existing work continues.");
    }
    public static Result removeNotice(CommandSourceStack source, long revision, int country, String id) {
        return edit(source, revision, country, true, p -> p.withoutNotice(revision, country, id), "Annual notice removed.");
    }
    public static Result hours(CommandSourceStack source, long revision, int country, CalendarPreferences.Service service,
                               CalendarPreferences.OpeningWindow window) {
        return edit(source, revision, country, false, p -> {
            if (window != null) requireActiveClock(source.getServer());
            return p.withOpening(revision, country, service, window);
        }, window == null ? "Opening restriction removed; the original service controls availability."
                : "Opening hours saved for new " + service.label().toLowerCase(java.util.Locale.ROOT) + ". Ongoing native work continues.");
    }
    public static Result preset(CommandSourceStack source, long expectedClockRevision, int minutes) {
        CountryServer.requireThread(source.getServer());
        if (!LivingTimeServer.canEdit(source)) return denied();
        var clock = LivingTimeServer.status(source.getServer());
        if (!clock.healthy()) return new Result(false, clock.notice());
        if (clock.settingsRevision() != expectedClockRevision) return new Result(false, "Clock settings changed; reload and review again.");
        var preset = CalendarPresets.select(minutes);
        var result = LivingTimeServer.apply(source, expectedClockRevision, preset.settings(clock.enabled()));
        boolean accepted = result.code().equals("applied") || result.code().equals("unchanged");
        return new Result(accepted, accepted ? preset.description() + ". Living Time remains " + (clock.enabled() ? "enabled." : "disabled.") : result.message());
    }
    public static Result clockEnabled(CommandSourceStack source, long expectedClockRevision, boolean enabled) {
        CountryServer.requireThread(source.getServer());
        if (!LivingTimeServer.canEdit(source)) return denied();
        var clock = LivingTimeServer.status(source.getServer());
        if (!clock.healthy()) return new Result(false, clock.notice());
        var result = LivingTimeServer.apply(source, expectedClockRevision, clock.settings().withEnabled(enabled));
        return new Result(result.code().equals("applied") || result.code().equals("unchanged"), result.message());
    }

    private static Result edit(CommandSourceStack source, long revision, int country, boolean allowWorld,
                               UnaryOperator<CalendarPreferences> update, String message) {
        CountryServer.requireThread(source.getServer());
        if (!LivingTimeServer.canEdit(source)) return denied();
        var server = source.getServer(); var current = status(server);
        if (!current.healthy()) return new Result(false, current.notice());
        if (current.preferences().revision() != revision) return new Result(false, "Calendar preferences changed; reload and review again.");
        var countries = CountryServer.data(server);
        if (!(allowWorld && country == CalendarPreferences.WORLD)
                && (!countries.healthy() || countries.state().seed() != server.overworld().getSeed()
                || countries.state().countries().stream().noneMatch(c -> c.id() == country)))
            return new Result(false, "Choose a country from the original Countries registry.");
        try {
            var next = update.apply(current.preferences());
            if (next.equals(current.preferences())) return new Result(true, "Calendar preferences are already current.");
            var saved = data(server);
            if (saved == null) {
                saved = CalendarPreferencesSavedData.create(next);
                server.overworld().getDataStorage().set(CalendarPreferencesSavedData.NAME, saved); ACTIVE.put(server, saved);
            } else saved.replace(current.preferences(), next);
            return new Result(true, message);
        } catch (IllegalArgumentException | IllegalStateException | ArithmeticException invalid) {
            return new Result(false, invalid.getMessage() == null ? "Calendar preference could not be applied." : invalid.getMessage());
        }
    }

    private static Result denied() { return new Result(false, "Only the world owner or level-four dedicated operator can edit calendar preferences."); }
    private static void requireActiveClock(MinecraftServer server) {
        var clock = LivingTimeServer.status(server);
        if (!clock.healthy() || !clock.enabled() || clock.paused() || clock.position() == null)
            throw new IllegalStateException("Enable a healthy Living Time clock before selecting opening hours or holiday closures.");
    }
    private static Snapshot unavailable() {
        return new Snapshot(false, null, "Calendar preferences are unreadable, from another world or use an unsupported format; their original record is preserved read-only.");
    }
    private static CalendarPreferencesSavedData data(MinecraftServer server) {
        CountryServer.requireThread(server);
        if (ACTIVE.containsKey(server)) return ACTIVE.get(server);
        var factory = new SavedData.Factory<>(CalendarPreferencesSavedData::unreadableFile, CalendarPreferencesSavedData::load, null);
        var saved = server.overworld().getDataStorage().get(factory, CalendarPreferencesSavedData.NAME);
        if (saved == null && !Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(CalendarPreferencesSavedData.NAME + ".dat")))
            saved = CalendarPreferencesSavedData.unreadableFile();
        ACTIVE.put(server, saved); return saved;
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { ACTIVE.remove(event.getServer()); }
}
