import com.huntersandgates.history.*;
import java.util.List;
import java.util.UUID;
import static com.huntersandgates.history.WorldChronicle.*;

/** Lightweight Java 21 smoke, independent of Minecraft and third-party binaries. */
public final class HistoryRulesSmoke {
    private static final UUID REGION = new UUID(317, 1);
    private static final UUID OTHER = new UUID(317, 2);
    private static final UUID HUNTER = new UUID(317, 3);
    private static final UUID RIVAL = new UUID(317, 4);
    private static UUID id(long n) { return new UUID(322, n); }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static Event event(long id, long cycle, Kind kind, List<UUID> subjects, List<UUID> causes) {
        return new Event(id(id), cycle, REGION, kind, Origin.COMMITTED, Visibility.PUBLIC, subjects, causes);
    }

    public static void main(String[] args) {
        for (Era era : Era.values()) {
            var first = WorldChronicle.newWorld(123, 10, era, List.of(REGION, OTHER));
            var reordered = WorldChronicle.newWorld(123, 10, era, List.of(OTHER, REGION));
            check(first.snapshot().equals(reordered.snapshot()), "Seeded era reproducibility " + era);
            check(first.snapshot().equals(ChronicleCodec.decode(ChronicleCodec.encode(first)).snapshot()), "Roundtrip " + era);
        }
        var h = WorldChronicle.existingWorld(123, 10, Era.FIRST_AWAKENING, List.of(REGION, OTHER));
        var achievement = event(1, 11, Kind.HUNTER_DISCOVERY, List.of(HUNTER), List.of());
        var legend = event(2, 11, Kind.LEGEND_RECOGNIZED, List.of(HUNTER), List.of(id(1)));
        check(h.enqueue(legend) == Offer.QUEUED && h.enqueue(achievement) == Offer.QUEUED, "Inbox admission");
        check(h.drain(1).waiting() == 1, "Causal retry");
        h = ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(h.drain(2).recorded() == 2 && h.pendingCount() == 0, "Inbox save and fair drain");
        check(h.enqueue(achievement) == Offer.ALREADY_RECORDED, "Replay rejection");
        check(HistoricalLegacy.view(h, HUNTER, who -> true).orElseThrow().legendary(), "Typed achievement recognition");
        check(HistoricalLegacy.view(h, HUNTER, who -> false).isEmpty(), "Concealment");
        check(h.publicPage(0, 8).stream().allMatch(e -> e.subjects().isEmpty()), "Default archive anonymity");
        h.observe(event(3, 12, Kind.HUNTER_DECEASED, List.of(HUNTER), List.of()));
        check(HistoricalLegacy.view(h, HUNTER, who -> true).orElseThrow().career() == HistoricalLegacy.Career.DECEASED,
                "Recorded death");
        h.observe(event(4, 13, Kind.COMPETITION_COMPLETED, List.of(HUNTER, RIVAL), List.of()));
        check(HistoricalRelations.between(h, REGION, HUNTER, RIVAL, who -> true).orElseThrow().status() ==
                HistoricalRelations.Status.UNKNOWN, "Competition does not create rivalry");
        h.observe(event(5, 14, Kind.GATE_DISASTER, List.of(), List.of()));
        h.observe(event(6, 15, Kind.RESPONSE_STARTED, List.of(), List.of(id(5))));
        h.observe(event(7, 16, Kind.RECOVERY_STARTED, List.of(), List.of(id(6))));
        h.observe(event(8, 17, Kind.CRISIS_RECOVERED, List.of(), List.of(id(7))));
        check(HistoricalArcs.crises(h, REGION, 0, 8, who -> true).getFirst().stage() == HistoricalArcs.Stage.RESOLVED,
                "Causally resolved story");
        h.noteCaptureFailure(id(9), 18);
        var bytes = ChronicleCodec.encode(h);
        var restored = ChronicleCodec.decode(bytes);
        check(restored.snapshot().equals(h.snapshot()), "Complete history and diagnostic roundtrip");
        check(restored.captureGap().count() == 1 && restored.captureGap().firstSource().equals(id(9)), "Capture failure retained");
        bytes[7] = (byte)(ChronicleCodec.SCHEMA + 1);
        try {
            ChronicleCodec.decode(bytes);
            throw new AssertionError("Unknown schema accepted");
        } catch (IllegalArgumentException expected) { }
        System.out.println("Phase 3.17 standalone chronology smoke passed");
    }
}
