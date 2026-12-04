import com.huntersandgates.history.*;
import static com.huntersandgates.history.WorldChronicle.*;
import java.util.*;

public final class ChronicleCapacitySmoke {
    private static final UUID REGION = new UUID(317, 1);
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        var history = WorldChronicle.existingWorld(317, 0, Era.ESTABLISHED, List.of(REGION), 2);
        var random = new Random(317);
        var events = new ArrayList<Event>();
        // Exercise the full valid subject/cause limits, including references
        // across block boundaries, and data that does not compress particularly well.
        for (int n = 0; n < MAX_EVENTS; n++) {
            var subjects = new ArrayList<UUID>();
            for (int k = 0; k < MAX_LINKS; k++) subjects.add(new UUID(random.nextLong(), random.nextLong()));
            var causes = new ArrayList<UUID>();
            for (int k = 1; k <= MAX_LINKS && k <= n; k++) causes.add(events.get(n - k).id());
            var event = new Event(new UUID(random.nextLong(), random.nextLong()), n, REGION,
                    Kind.MONSTER_CONTAINMENT_OBSERVED, Origin.COMMITTED, Visibility.PUBLIC, subjects, causes);
            check(history.observe(event) == Result.ADDED, "Archive admission " + n);
            events.add(event);
            if (n == ChronicleCodec.BLOCK_EVENTS - 1 || n == ChronicleCodec.BLOCK_EVENTS ||
                    n == 2 * ChronicleCodec.BLOCK_EVENTS - 1) {
                byte[] checkpoint = ChronicleCodec.encode(history);
                check(history.snapshot().equals(ChronicleCodec.decode(checkpoint).snapshot()), "Append boundary checkpoint");
                check(Arrays.equals(checkpoint, ChronicleCodec.encode(history)), "Sealed block cache replay");
            }
        }
        for (int n = 0; n < MAX_PENDING; n++) {
            var event = new Event(new UUID(318, n), MAX_EVENTS + n, REGION, Kind.RAID_CLEARED,
                    Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of(events.getLast().id()));
            check(history.enqueue(event) == Offer.QUEUED, "Pending admission " + n);
        }
        check(history.archivedCount() == 32768, "Expanded archive capacity");
        check(history.drain(1).archiveFull(), "Full archive retains pending");
        var before = history.snapshot();
        byte[] bytes = ChronicleCodec.encode(history);
        check(bytes.length <= ChronicleCodec.MAX_BYTES, "Bounded save size");
        check(Arrays.equals(bytes, ChronicleCodec.encode(history)), "Full cached checkpoint stays byte-identical");
        var after = ChronicleCodec.decode(bytes);
        check(before.equals(after.snapshot()), "Full capacity roundtrip preserves all facts and pending order");
        check(after.observe(events.get(0)) == Result.DUPLICATE, "First block replay");
        check(after.observe(events.get(1024)) == Result.DUPLICATE, "Second block replay");
        check(after.observe(events.getLast()) == Result.DUPLICATE, "Last block replay");
        check(Arrays.equals(bytes, ChronicleCodec.encode(after)), "Deterministic block save");
        check(HistoryArchiveView.MAX_RECORDS == MAX_EVENTS, "Graphical archive capacity matches storage");
        var page = after.publicPage(MAX_EVENTS - 1, 1);
        check(page.size() == 1 && page.getFirst().id().equals(events.getLast().id()), "Final retained record readable");
        System.out.println("Expanded history smoke passed: " + MAX_EVENTS + " archived, " +
                MAX_PENDING + " pending, " + bytes.length + " encoded bytes");
    }
}
