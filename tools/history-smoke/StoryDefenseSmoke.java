import com.huntersandgates.history.*;
import static com.huntersandgates.history.WorldChronicle.*;
import static com.huntersandgates.history.StoryDefense.*;
import java.util.*;

public final class StoryDefenseSmoke {
    private static final UUID REGION = new UUID(317, 1), PLAYER = new UUID(317, 2), OTHER = new UUID(317, 3);
    private static final UUID ROOT = new UUID(317, 4), NEXT = new UUID(317, 5), CREATURE = new UUID(317, 6);
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static Event root(UUID id, long cycle) { return new Event(id, cycle, REGION, Kind.MONSTER_INCIDENT_OBSERVED,
            Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of()); }
    public static void main(String[] args) {
        var h = WorldChronicle.existingWorld(317, 10, Era.ESTABLISHED, List.of(REGION));
        try {
            new Event(new UUID(317, 8), 11, REGION, Kind.STORY_DEFENSE_ACCEPTED,
                    Origin.COMMITTED, Visibility.PUBLIC, List.of(PLAYER), List.of(ROOT));
            throw new AssertionError("Private participation accepted as public record");
        } catch (IllegalArgumentException expected) { }
        check(StoryDefense.accept(h, PLAYER, ROOT, 11) == Action.WAITING, "Missing public incident");
        check(h.enqueue(root(ROOT, 11)) == Offer.QUEUED, "Queue incident");
        check(StoryDefense.accept(h, PLAYER, ROOT, 11) == Action.WAITING, "No quest before root is archived");
        h.drain(1);
        check(StoryDefense.prepare(h, PLAYER, ROOT, CREATURE).isEmpty(), "Cannot retroactively credit before acceptance");
        check(StoryDefense.accept(h, PLAYER, ROOT, 12) == Action.RECORDED, "Accept optional objective");
        check(StoryDefense.accept(h, PLAYER, ROOT, 12) == Action.ALREADY_STARTED, "Duplicate acceptance");
        check(StoryDefense.prepare(h, OTHER, ROOT, CREATURE).isEmpty(), "Different player cannot claim objective");
        var claim = StoryDefense.prepare(h, PLAYER, ROOT, CREATURE).orElseThrow();
        check(StoryDefense.complete(h, claim, 11) == Action.INVALID, "No earlier-cycle credit");
        check(StoryDefense.status(h, PLAYER, ROOT) == Status.ACCEPTED, "Preparation does not complete objective");
        check(StoryDefense.complete(h, claim, 13) == Action.QUEUED, "Confirmed native death queues personal evidence");
        check(StoryDefense.complete(h, claim, 13) == Action.NOT_ACTIVE, "Repeated casualty cannot award twice");
        h = ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(StoryDefense.status(h, PLAYER, ROOT) == Status.COMPLETED, "Queued completion persisted");
        h.drain(1);
        check(h.publicPage(0, 8).size() == 1, "Private quest records excluded from archive");
        check(StoryDefense.journal(h, OTHER, 8).isEmpty(), "Other player cannot read journal");
        check(StoryDefense.journal(h, PLAYER, 8).getFirst().status() == Status.COMPLETED, "Personal journal");
        h.observe(root(NEXT, 14));
        check(StoryDefense.accept(h, PLAYER, NEXT, 15) == Action.RECORDED, "Reopened episode is separate");
        var second = StoryDefense.prepare(h, PLAYER, NEXT, new UUID(317,7)).orElseThrow();
        check(StoryDefense.abandon(h, PLAYER, NEXT, 15) == Action.RECORDED, "Voluntary abandonment");
        check(StoryDefense.complete(h, second, 16) == Action.NOT_ACTIVE, "Late death after abandonment cannot complete");
        check(StoryDefense.accept(h, PLAYER, NEXT, 16) == Action.ALREADY_STARTED, "Once per episode");
        h = ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(StoryDefense.status(h, PLAYER, NEXT) == Status.ABANDONED, "Abandonment persists");
        check(StoryDefense.journal(h, PLAYER, 8).size() == 2, "Both episode records retained");
        check(StoryDefense.status(h, OTHER, ROOT) == Status.NOT_STARTED, "Player isolation");
        System.out.println("Story defense smoke passed: eligibility boundary, private participation, replay, abandonment, reload and episode isolation");
    }
}
