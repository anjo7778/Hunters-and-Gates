package com.huntersandgates.evolution.system;

import java.util.UUID;
import static com.huntersandgates.evolution.system.NpcSystemState.*;

/** Strict, bounded, canonical actor payload. Caller must quarantine invalid/foreign input. */
public final class NpcSystemCodec {
    private NpcSystemCodec() {}
    public static String encode(NpcSystemState state) {
        var c = state.observed(); var q = state.quest();
        return "1|" + state.hunter() + "|" + state.awakening() + "|" + state.selection() + "|" + state.sequence()
                + "|" + c.training() + "|" + c.raidWins() + "|" + c.support() + "|"
                + (q == null ? "-" : q.serial() + "|" + q.startTotal() + "|" + q.target() + "|" + q.earned() + "|" + q.status());
    }
    public static NpcSystemState decode(String payload, UUID expectedHunter) {
        if (payload == null || payload.length() > 512 || expectedHunter == null)
            throw new IllegalArgumentException("Invalid System payload");
        String[] fields = payload.split("\\|", -1);
        if (fields.length != 9 && fields.length != 13 || !fields[0].equals("1"))
            throw new IllegalArgumentException("Unknown System schema");
        UUID hunter = UUID.fromString(fields[1]);
        if (!hunter.equals(expectedHunter)) throw new IllegalArgumentException("Foreign System owner");
        Quest quest = fields.length == 9 ? null : new Quest(Long.parseLong(fields[8]), Long.parseLong(fields[9]),
                Integer.parseInt(fields[10]), Integer.parseInt(fields[11]), Status.valueOf(fields[12]));
        var result = new NpcSystemState(hunter, UUID.fromString(fields[2]), Selection.valueOf(fields[3]), Long.parseLong(fields[4]),
                new Counters(Long.parseLong(fields[5]), Long.parseLong(fields[6]), Long.parseLong(fields[7])), quest);
        if (!encode(result).equals(payload)) throw new IllegalArgumentException("Noncanonical System payload");
        return result;
    }
}
