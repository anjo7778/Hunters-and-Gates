package com.huntersandgates.evolution.time;

import java.time.Month;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** Optional presentation and admission policy. This record never advances a clock or settles work. */
public record CalendarPreferences(long worldSeed, long revision, int calendarVersion,
                                  Map<Integer, Integer> countryOffsets,
                                  List<AnnualNotice> notices,
                                  Map<ScheduleKey, OpeningWindow> openings) {
    public static final int WORLD = -1;
    public static final int MAX_COUNTRIES = 32;
    public static final int MAX_OFFSET_MINUTES = 840;
    public static final int MAX_NOTICES = 64;
    public static final int MAX_NOTICE_TITLE = 80;
    private static final Comparator<AnnualNotice> NOTICE_ORDER = Comparator.comparingInt(AnnualNotice::country)
            .thenComparing(AnnualNotice::id);

    public CalendarPreferences {
        if (revision < 0 || calendarVersion != CivilCalendar.VERSION)
            throw new IllegalArgumentException("Unsupported calendar preferences version or revision");
        Objects.requireNonNull(countryOffsets); Objects.requireNonNull(notices); Objects.requireNonNull(openings);
        if (countryOffsets.size() > MAX_COUNTRIES || notices.size() > MAX_NOTICES
                || openings.size() > MAX_COUNTRIES * Service.values().length)
            throw new IllegalArgumentException("Calendar preferences exceed capacity");
        var offsets = new TreeMap<Integer, Integer>();
        countryOffsets.forEach((country, minutes) -> {
            country(country, false);
            if (minutes == null || minutes == 0 || minutes < -MAX_OFFSET_MINUTES || minutes > MAX_OFFSET_MINUTES)
                throw new IllegalArgumentException("A saved offset must be nonzero and between -840 and 840 minutes");
            offsets.put(country, minutes);
        });
        countryOffsets = Collections.unmodifiableMap(offsets);
        notices = notices.stream().map(Objects::requireNonNull).sorted(NOTICE_ORDER).toList();
        for (int i = 1; i < notices.size(); i++)
            if (NOTICE_ORDER.compare(notices.get(i - 1), notices.get(i)) == 0)
                throw new IllegalArgumentException("Duplicate annual notice identity");
        var hours = new TreeMap<ScheduleKey, OpeningWindow>();
        openings.forEach((key, window) -> hours.put(Objects.requireNonNull(key), Objects.requireNonNull(window)));
        openings = Collections.unmodifiableMap(hours);
    }

    public static CalendarPreferences defaults(long seed) {
        return new CalendarPreferences(seed, 0, CivilCalendar.VERSION, Map.of(), List.of(), Map.of());
    }

    public int offset(int country) { return countryOffsets.getOrDefault(country, 0); }
    public OpeningWindow opening(int country, Service service) {
        return country < 0 ? null : openings.get(new ScheduleKey(country, service));
    }
    public boolean restricts(int country, Service service) {
        return opening(country, service) != null || notices.stream().anyMatch(n -> n.country() == country && n.closes(service));
    }

    /** Country identities are owned by the existing persisted geography. */
    public boolean usesOnlyCountries(Set<Integer> actual) {
        return actual.containsAll(countryOffsets.keySet())
                && notices.stream().allMatch(n -> n.country() == WORLD || actual.contains(n.country()))
                && openings.keySet().stream().allMatch(k -> actual.contains(k.country()));
    }

    public CalendarPreferences withOffset(long expectedRevision, int country, int minutes) {
        expect(expectedRevision); country(country, false);
        if (minutes < -MAX_OFFSET_MINUTES || minutes > MAX_OFFSET_MINUTES)
            throw new IllegalArgumentException("Choose an offset from -840 through 840 minutes");
        var next = new TreeMap<>(countryOffsets);
        if (minutes == 0) next.remove(country); else next.put(country, minutes);
        return changed(next, notices, openings);
    }

    public CalendarPreferences withNotice(long expectedRevision, AnnualNotice notice) {
        expect(expectedRevision); Objects.requireNonNull(notice);
        var next = new java.util.ArrayList<>(notices);
        next.removeIf(n -> n.country() == notice.country() && n.id().equals(notice.id()));
        next.add(notice);
        return changed(countryOffsets, next, openings);
    }

    public CalendarPreferences withoutNotice(long expectedRevision, int country, String id) {
        expect(expectedRevision); country(country, true); noticeId(id);
        return changed(countryOffsets, notices.stream()
                .filter(n -> n.country() != country || !n.id().equals(id)).toList(), openings);
    }

    /** Null removes an opt-in restriction and restores the original service's admission rules. */
    public CalendarPreferences withOpening(long expectedRevision, int country, Service service, OpeningWindow window) {
        expect(expectedRevision);
        var next = new TreeMap<>(openings); var key = new ScheduleKey(country, service);
        if (window == null) next.remove(key); else next.put(key, window);
        return changed(countryOffsets, notices, next);
    }

    private CalendarPreferences changed(Map<Integer, Integer> offsets, List<AnnualNotice> events,
                                        Map<ScheduleKey, OpeningWindow> hours) {
        var candidate = new CalendarPreferences(worldSeed, revision, calendarVersion, offsets, events, hours);
        return candidate.equals(this) ? this : new CalendarPreferences(worldSeed, Math.incrementExact(revision),
                calendarVersion, candidate.countryOffsets, candidate.notices, candidate.openings);
    }

    private void expect(long expected) {
        if (expected != revision) throw new IllegalStateException("Calendar preferences changed; reload and review again");
    }

    private static void country(Integer country, boolean worldAllowed) {
        if (country == null || country < (worldAllowed ? WORLD : 0) || country >= MAX_COUNTRIES)
            throw new IllegalArgumentException("Invalid original country identity");
    }

    private static void noticeId(String id) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9_-]{0,31}"))
            throw new IllegalArgumentException("Use a notice ID of 1–32 lowercase letters, digits, underscores or hyphens");
    }

    /** Owner-authored annual date; explicit country closures only gate selected prospective services. */
    public record AnnualNotice(String id, int country, int month, int day, String title, int closedServices) {
        public AnnualNotice(String id, int country, int month, int day, String title) { this(id, country, month, day, title, 0); }
        public AnnualNotice {
            noticeId(id); CalendarPreferences.country(country, true);
            if (month < 1 || month > 12 || day < 1 || day > Month.of(month).length(false))
                throw new IllegalArgumentException("Choose a valid month and day; calendar v1 has no February 29");
            if (title == null || title.isBlank() || !title.equals(title.strip()) || title.length() > MAX_NOTICE_TITLE
                    || title.indexOf('§') >= 0 || title.chars().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("Use a plain notice title of 1–80 characters");
            if (closedServices < 0 || closedServices >= (1 << Service.values().length) || country == WORLD && closedServices != 0)
                throw new IllegalArgumentException("Holiday closures must select supported services in one original country");
        }

        public boolean closes(Service service) { return (closedServices & (1 << Objects.requireNonNull(service).ordinal())) != 0; }

        public int dayOfYear() {
            int dayOfYear = day - 1;
            for (int m = 1; m < month; m++) dayOfYear += Month.of(m).length(false);
            return dayOfYear;
        }
    }

    public enum Service {
        SHOPS("Shop purchases"), RESTAURANTS("Restaurant purchases"), ACADEMY("Academy enrollment and examinations"),
        WORKSHOPS("New workshop operations"), PUBLIC_TRANSPORT("Public passenger tickets");
        private final String label;
        Service(String label) { this.label = label; }
        public String label() { return label; }
    }

    public record ScheduleKey(int country, Service service) implements Comparable<ScheduleKey> {
        public ScheduleKey { CalendarPreferences.country(country, false); Objects.requireNonNull(service); }
        @Override public int compareTo(ScheduleKey other) {
            int value = Integer.compare(country, other.country);
            return value != 0 ? value : service.compareTo(other.service);
        }
    }

    /** Opening is inclusive, closing exclusive. Overnight hours belong to their opening weekday. */
    public record OpeningWindow(int weekdays, int opensMinute, int closesMinute) {
        public OpeningWindow {
            if (weekdays < 1 || weekdays > 127 || opensMinute < 0 || opensMinute >= 1440
                    || closesMinute < 0 || closesMinute >= 1440 || opensMinute == closesMinute)
                throw new IllegalArgumentException("Choose distinct opening/closing times and at least one weekday");
        }

        public boolean open(CalendarLocalTime local) {
            Objects.requireNonNull(local);
            if (!local.hasDate()) return false;
            long openingDay = local.civilDay();
            int minute = local.minute();
            if (opensMinute < closesMinute) {
                if (minute < opensMinute || minute >= closesMinute) return false;
            } else if (minute < closesMinute) openingDay--;
            else if (minute < opensMinute) return false;
            return openingDay >= 0 && (weekdays & (1 << (int) (openingDay % 7))) != 0;
        }
    }
}
