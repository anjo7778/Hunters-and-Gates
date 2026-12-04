package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import java.util.UUID;
import static com.huntersandgates.evolution.time.OfflineIntervalJournal.*;

/** Strict bounded canonical payload for a future world-owned persistent journal. */
public final class OfflineIntervalCodec {
    private OfflineIntervalCodec() {}
    public static String encode(OfflineIntervalJournal journal) {
        var c = journal.claim();
        return "1|" + journal.world() + "|" + journal.accountedThroughMillis() + "\n"
                + (journal.departure() == null ? "-" : departure(journal.departure())) + "\n"
                + (c == null ? "-" : departure(c.source()) + "|" + c.openedAtMillis() + "|"
                    + c.admittedTicks() + "|" + c.committedTicks() + "|" + c.status());
    }
    public static OfflineIntervalJournal decode(String payload) {
        if (payload == null || payload.length() > 2_048) throw new IllegalArgumentException("Invalid offline payload size");
        String[] rows = payload.split("\n", -1);
        if (rows.length != 3) throw new IllegalArgumentException("Invalid offline payload rows");
        String[] header = fields(rows[0], 3);
        if (!header[0].equals("1")) throw new IllegalArgumentException("Unknown offline schema");
        Departure d = rows[1].equals("-") ? null : parseDeparture(fields(rows[1], 12));
        Claim c = null;
        if (!rows[2].equals("-")) {
            String[] f = fields(rows[2], 16);
            c = new Claim(parseDeparture(f), number(f[12]), number(f[13]), number(f[14]), Status.valueOf(f[15]));
        }
        var result = new OfflineIntervalJournal(UUID.fromString(header[1]), number(header[2]), d, c);
        if (!encode(result).equals(payload)) throw new IllegalArgumentException("Noncanonical offline payload");
        return result;
    }
    private static String departure(Departure d) {
        var s = d.clock(); var t = s.settings(); var p = d.policy();
        return d.id() + "|" + d.closedAtMillis() + "|" + s.epoch() + "|" + s.revision() + "|" + s.gameTime()
                + "|" + (t.enabled() ? "1" : "0") + "|" + t.daylightMinutes() + "|" + t.nightMinutes()
                + "|" + t.sunriseMinutes() + "|" + t.sunsetMinutes() + "|" + p.mode() + "|"
                + (p.maximumCalendarDays() == null ? "-" : p.maximumCalendarDays().toString());
    }
    private static Departure parseDeparture(String[] f) {
        if (!f[5].equals("0") && !f[5].equals("1")) throw new IllegalArgumentException("Invalid clock flag");
        var settings = new LivingTimeSettings(f[5].equals("1"), Integer.parseInt(f[6]), Integer.parseInt(f[7]),
                Integer.parseInt(f[8]), Integer.parseInt(f[9]));
        // Permit only bounded decimal/exponent syntax before BigDecimal parsing.
        if (!f[11].equals("-") && (!f[11].matches("[0-9]+(?:\\.[0-9]+)?(?:E[+-]?[0-9]{1,2})?") || f[11].length() > 64))
            throw new IllegalArgumentException("Invalid offline cap");
        var policy = new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.valueOf(f[10]),
                f[11].equals("-") ? null : new BigDecimal(f[11]));
        return new Departure(UUID.fromString(f[0]), number(f[1]),
                new Stamp(UUID.fromString(f[2]), number(f[3]), number(f[4]), settings), policy);
    }
    private static String[] fields(String row, int expected) {
        String[] result = row.split("\\|", -1);
        if (result.length != expected) throw new IllegalArgumentException("Invalid offline field count");
        return result;
    }
    private static long number(String field) { return Long.parseLong(field); }
}
