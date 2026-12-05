package com.huntersandgates.evolution.time;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.network.SocietyDirectory;
import com.huntersandgates.society.network.SocietyView.Action;
import com.huntersandgates.society.network.SocietyView.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;

/** Ordinary Society phone rows and review actions, without a second clock or a new network payload. */
public final class CalendarPhone {
    private CalendarPhone() {}

    public static List<Row> overview(ServerPlayer viewer) {
        var server = viewer.getServer();
        var saved = CalendarPreferencesServer.status(server); var clock = LivingTimeServer.status(server);
        if (!saved.healthy() || !clock.healthy() || clock.paused() || clock.position() == null)
            return List.of(row("calendar", "Calendar unavailable", List.of(!saved.healthy() ? saved.notice() : clock.notice()), List.of()));
        int country = CalendarPreferencesServer.localCountry(viewer);
        var local = CalendarLocalTime.at(clock.position(), saved.preferences().offset(country));
        var rows = new ArrayList<Row>();
        rows.add(row("calendar", "Local calendar · " + countryName(viewer, country), List.of(local.dateText(),
                "World-clock offset " + local.offsetText() + " · northern season reference: " + local.seasonText(),
                (clock.enabled() ? "Living Time solar clock" : "Native solar clock · Living Time disabled") + " · 365-day years, no leap day"), List.of()));
        for (var event : local.upcoming(saved.preferences(), country).stream().limit(3).toList()) {
            var notice = event.notice();
            rows.add(row("calendar-notice-" + notice.country() + "-" + notice.id(), notice.title(), List.of(
                    event.daysAway() == 0 ? "Today" : "In " + event.daysAway() + " local calendar days",
                    String.format(Locale.ROOT, "Annual date %02d-%02d · %s", notice.month(), notice.day(),
                            notice.country() == CalendarPreferences.WORLD ? "worldwide notice" : countryName(viewer, notice.country())),
                    "Owner-authored " + (notice.closedServices() == 0 ? "calendar notice" : "holiday · " + CalendarInputs.closureText(notice))), List.of()));
        }
        return List.copyOf(rows);
    }

    public static void settings(ServerPlayer viewer, SocietyDirectory.Projection rows) {
        boolean edit = LivingTimeServer.canEdit(viewer);
        var clock = LivingTimeServer.status(viewer.getServer());
        rows.section(SocietyDirectory.Section.CLOCK);
        String clockTarget = "clock:" + Math.max(0, clock.settingsRevision());
        var clockActions = edit && clock.healthy() ? List.of(
                action(clock.enabled() ? "calendar_disable" : "calendar_enable", clock.enabled() ? "Disable Living Time" : "Enable Living Time",
                        clock.enabled() ? "Return solar progression to its original provider. Existing selected opening schedules will defer new admissions until Living Time is enabled again."
                                : "Activate the selected solar durations for this world. Native elapsed gameplay ticks retain their existing meaning."),
                action("calendar_durations", "Set phase durations", "Enter daylight, night, sunrise and sunset minutes, separated by spaces. This preserves the enable/disable state.")) : List.<Action>of();
        rows.add(row(clockTarget, "Living Time", List.of(
                clock.healthy() ? clock.paused() ? "Paused · " + clock.pauseReason() : clock.enabled() ? "Enabled" : "Disabled" : "Unavailable",
                "Selected phases: " + clock.settings().daylightMinutes() + "m daylight, " + clock.settings().nightMinutes() + "m night, "
                        + clock.settings().sunriseMinutes() + "m sunrise, " + clock.settings().sunsetMinutes() + "m sunset",
                "One solar day: " + clock.settings().cycleTicks() / LivingTimeSettings.TICKS_PER_MINUTE + " real-play minutes at 20 TPS",
                clock.notice()), clockActions));
        for (var preset : CalendarPresets.ALL) rows.add(row("preset:" + Math.max(0, clock.settingsRevision()) + ":" + preset.totalMinutes(),
                preset.totalMinutes() + " minute day preset", List.of(preset.description(),
                        "Applying retains the current solar position and " + (clock.enabled() ? "enabled" : "disabled") + " state."),
                edit && clock.healthy() ? List.of(action("calendar_preset", "Apply this preset", "Review these exact phase durations before applying them to this world.")) : List.of()));

        rows.section(SocietyDirectory.Section.CALENDAR_SETTINGS);
        var saved = CalendarPreferencesServer.status(viewer.getServer());
        if (!saved.healthy()) {
            rows.add(row("calendar-policy", "Calendar preferences unavailable", List.of(saved.notice()), List.of())); return;
        }
        var preferences = saved.preferences(); long revision = preferences.revision();
        rows.add(row("notices:" + revision + ":-1", "Annual notices", List.of(
                "365-day calendar · February 29 is unavailable.",
                "Worldwide notices recur on each region's local date; national notices keep their original country identity.",
                "National holidays can explicitly close selected new admissions. Worldwide notices remain announcements."),
                edit ? List.of(action("calendar_notice", "Add worldwide notice", "Enter notice-id MM-DD Title. Reusing an ID replaces that notice. Example: reunion 07-15 Summer Reunion")) : List.of()));
        var countries = CountryServer.data(viewer.getServer());
        if (countries.healthy()) for (var country : countries.state().countries()) {
            int id = country.id(); String target = "country:" + revision + ":" + id;
            var local = clock.position() == null ? null : CalendarLocalTime.at(clock.position(), preferences.offset(id));
            rows.add(row(target, country.name() + " · local time and hours", List.of(
                    "World-clock offset " + (local == null ? preferences.offset(id) + " minutes" : local.offsetText()),
                    "Shop purchases: " + CalendarInputs.hoursText(preferences.opening(id, CalendarPreferences.Service.SHOPS)),
                    "Restaurant purchases: " + CalendarInputs.hoursText(preferences.opening(id, CalendarPreferences.Service.RESTAURANTS)),
                    "Academy enrollment/exams: " + CalendarInputs.hoursText(preferences.opening(id, CalendarPreferences.Service.ACADEMY)),
                    "Hours apply to new admissions. Existing work, withdrawals, stock and payments keep their native rules."),
                    edit ? List.of(action("calendar_offset", "Set local offset", "Enter whole minutes from -840 to 840 relative to the world clock. Enter 0 to remove this offset."),
                            hoursAction("calendar_shops", "Set shop hours"), hoursAction("calendar_restaurants", "Set restaurant hours"),
                            hoursAction("calendar_academy", "Set academy hours")) : List.of()));
            rows.add(row("workshops:" + revision + ":" + id, country.name() + " · workshop shifts", List.of(
                    "New workshop operations: " + CalendarInputs.hoursText(preferences.opening(id, CalendarPreferences.Service.WORKSHOPS)),
                    "Selected hours govern new manufacturing and refueling. Accepted work and original custody continue through closing time."),
                    edit ? List.of(hoursAction("calendar_workshops", "Set workshop hours")) : List.of()));
            rows.add(row("transport:" + revision + ":" + id, country.name() + " · public ticket hours", List.of(
                    "Public passenger tickets: " + CalendarInputs.hoursText(preferences.opening(id, CalendarPreferences.Service.PUBLIC_TRANSPORT)),
                    "The departure country's local date governs new public bookings. Paid tickets and transfers remain valid after closing.",
                    "Native vehicle departures, boarding, motion and refunds retain their original rules."),
                    edit ? List.of(hoursAction("calendar_transport", "Set public ticket hours")) : List.of()));
            rows.add(row("notices:" + revision + ":" + id, country.name() + " · annual notices", List.of("Notices apply only to this original country's local calendar."),
                    edit ? List.of(action("calendar_notice", "Add national notice", "Enter notice-id MM-DD Title. Reusing an ID replaces that notice and removes its selected service closures."),
                            action("calendar_holiday", "Set national holiday", "Enter id MM-DD shops,restaurants,academy,workshops,public_transport Title. Select only services to close, or none. A healthy active Living Time clock is required for closures.")) : List.of()));
        }
        for (var notice : preferences.notices()) rows.add(row("notice:" + revision + ":" + notice.country() + ":" + notice.id(), notice.title(),
                List.of(String.format(Locale.ROOT, "%02d-%02d every local calendar year · %s", notice.month(), notice.day(),
                                notice.country() == CalendarPreferences.WORLD ? "worldwide" : countryName(viewer, notice.country())),
                        "Notice ID: " + notice.id(), "Owner-authored announcement · " + CalendarInputs.closureText(notice)),
                edit ? List.of(action("calendar_notice_remove", "Remove this notice", "Remove this annual announcement from the calendar. Original history records are separate.")) : List.of()));
    }

    /** Called only by the existing authenticated Settings page; target retains the exact displayed revision. */
    public static CalendarPreferencesServer.Result act(ServerPlayer viewer, String verb, String target, String value) {
        if (!LivingTimeServer.canEdit(viewer)) return new CalendarPreferencesServer.Result(false, "Only the world owner or level-four dedicated operator can edit the calendar.");
        if (target == null || target.length() > 80 || value == null || value.length() > 128)
            throw new IllegalArgumentException("Invalid calendar request");
        String[] key = target.split(":", -1);
        if (key.length < 2) throw new IllegalArgumentException("Refresh the calendar record before editing.");
        long revision = canonicalLong(key[1]); var source = viewer.createCommandSourceStack();
        if (verb.equals("calendar_preset") && key.length == 3 && key[0].equals("preset") && value.isEmpty())
            return CalendarPreferencesServer.preset(source, revision, Integer.parseInt(key[2]));
        if (key.length == 2 && key[0].equals("clock")) {
            if (verb.equals("calendar_enable") && value.isEmpty()) return CalendarPreferencesServer.clockEnabled(source, revision, true);
            if (verb.equals("calendar_disable") && value.isEmpty()) return CalendarPreferencesServer.clockEnabled(source, revision, false);
            if (verb.equals("calendar_durations")) {
                String[] minutes = value.strip().split("\\s+");
                if (minutes.length != 4) throw new IllegalArgumentException("Enter four whole minutes: daylight night sunrise sunset.");
                var clock = LivingTimeServer.status(viewer.getServer());
                var settings = new LivingTimeSettings(clock.enabled(), Integer.parseInt(minutes[0]), Integer.parseInt(minutes[1]),
                        Integer.parseInt(minutes[2]), Integer.parseInt(minutes[3]));
                var result = LivingTimeServer.apply(source, revision, settings);
                return new CalendarPreferencesServer.Result(result.code().equals("applied") || result.code().equals("unchanged"), result.message());
            }
        }
        if (key.length == 4 && key[0].equals("notice") && verb.equals("calendar_notice_remove") && value.isEmpty())
            return CalendarPreferencesServer.removeNotice(source, revision, Integer.parseInt(key[2]), key[3]);
        if (key.length == 3 && key[0].equals("notices") && verb.equals("calendar_notice"))
            return CalendarPreferencesServer.notice(source, revision, CalendarInputs.notice(Integer.parseInt(key[2]), value));
        if (key.length == 3 && key[0].equals("notices") && verb.equals("calendar_holiday"))
            return CalendarPreferencesServer.notice(source, revision, CalendarInputs.holiday(Integer.parseInt(key[2]), value));
        if (key.length == 3 && key[0].equals("workshops") && verb.equals("calendar_workshops"))
            return CalendarPreferencesServer.hours(source, revision, Integer.parseInt(key[2]), CalendarPreferences.Service.WORKSHOPS, CalendarInputs.hours(value));
        if (key.length == 3 && key[0].equals("transport") && verb.equals("calendar_transport"))
            return CalendarPreferencesServer.hours(source, revision, Integer.parseInt(key[2]), CalendarPreferences.Service.PUBLIC_TRANSPORT, CalendarInputs.hours(value));
        if (key.length != 3 || !key[0].equals("country")) throw new IllegalArgumentException("Refresh the calendar record before editing.");
        int country = Integer.parseInt(key[2]);
        return switch (verb) {
            case "calendar_offset" -> CalendarPreferencesServer.offset(source, revision, country, Integer.parseInt(value.strip()));
            case "calendar_shops" -> CalendarPreferencesServer.hours(source, revision, country, CalendarPreferences.Service.SHOPS, CalendarInputs.hours(value));
            case "calendar_restaurants" -> CalendarPreferencesServer.hours(source, revision, country, CalendarPreferences.Service.RESTAURANTS, CalendarInputs.hours(value));
            case "calendar_academy" -> CalendarPreferencesServer.hours(source, revision, country, CalendarPreferences.Service.ACADEMY, CalendarInputs.hours(value));
            default -> new CalendarPreferencesServer.Result(false, "Unknown calendar action.");
        };
    }
    private static long canonicalLong(String text) {
        long value = Long.parseLong(text);
        if (value < 0 || !Long.toString(value).equals(text)) throw new IllegalArgumentException("Invalid calendar revision");
        return value;
    }
    private static String countryName(ServerPlayer viewer, int id) {
        if (id < 0) return "World reference";
        var countries = CountryServer.data(viewer.getServer());
        return countries.healthy() && id < countries.state().config().countryCount() ? countries.state().country(id).name() : "Unavailable country";
    }
    private static Action hoursAction(String verb, String title) {
        return action(verb, title, "Enter HH:MM-HH:MM daily, weekdays, weekends or Mon,Tue,…; enter off to remove the restriction. Example: 09:00-17:00 weekdays");
    }
    private static Action action(String verb, String label, String hint) { return new Action(verb, label, hint); }
    private static Row row(String id, String title, List<String> lines, List<Action> actions) {
        return new Row(clean(id, 80), clean(title, 192), lines.stream().limit(5).map(s -> clean(s, 256)).toList(), actions);
    }
    private static String clean(String text, int maximum) {
        String value = text.replaceAll("[\\p{Cntrl}§]", " ").strip();
        return value.substring(0, Math.min(value.length(), maximum));
    }
}
