import com.huntersandgates.history.*;
import static com.huntersandgates.history.WorldChronicle.*;
import java.util.*;

public final class HistoryIntegrationSmoke {
    private static final UUID REGION = new UUID(317, 1), PLAYER = new UUID(317, 2), OTHER = new UUID(317, 3), GUILD = new UUID(317, 4);
    static void check(boolean pass, String description) { if (!pass) throw new AssertionError(description); }
    static void baseline(AwakeningHistorySource.Witness witness, int start, int count) {
        for (int i = 0; i < count; i++) check(!witness.sample(start + i, true, false), "Baseline is not an awakening");
    }
    public static void main(String[] args) {
        var adopted = new AwakeningHistorySource.Witness();
        check(!adopted.sample(0, true, true) && adopted.settled(), "Already awakened login is not a first observation");
        var shortBaseline = new AwakeningHistorySource.Witness(); baseline(shortBaseline, 0, 39);
        check(!shortBaseline.sample(39, true, true), "Unsettled load is not a transition");
        var interrupted = new AwakeningHistorySource.Witness(); baseline(interrupted, 0, 40);
        check(!interrupted.sample(40, false, false) && !interrupted.sample(41, true, true), "Missing native state resets baseline");
        var gap = new AwakeningHistorySource.Witness(); baseline(gap, 0, 40);
        check(!gap.sample(50, true, true), "Disconnected observation cannot prove awakening");
        var witness = new AwakeningHistorySource.Witness(); baseline(witness, 0, 40);
        check(witness.sample(40, true, true) && !witness.sample(41, true, true), "One continuous observed transition");
        var h = WorldChronicle.existingWorld(42, 10, Era.FIRST_AWAKENING, List.of(REGION));
        check(AwakeningHistorySource.disclose(h, PLAYER, 12, true).isEmpty(), "No evidence before witness");
        var observed = AwakeningHistorySource.witnessed(PLAYER, REGION, 11);
        check(h.enqueue(observed) == Offer.QUEUED, "Private witness retained");
        check(AwakeningHistorySource.disclose(h, PLAYER, 12, false).isEmpty(), "No disclosure without permission");
        check(AwakeningHistorySource.disclose(h, OTHER, 12, true).isEmpty(), "Other player cannot disclose witness");
        var publicRecord = AwakeningHistorySource.disclose(h, PLAYER, 12, true).orElseThrow();
        check(h.enqueue(publicRecord) == Offer.QUEUED, "Anonymous public record queued");
        h = ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(h.drain(8).recorded() == 2, "Witness and disclosure persisted causally");
        check(h.publicPage(0, 8).size() == 1 && h.publicPage(0, 8).getFirst().subjects().isEmpty() && h.publicPage(0, 8).getFirst().causes().isEmpty(), "No private identity or cause in public page");
        check(AwakeningHistorySource.disclose(h, PLAYER, 15, true).isEmpty(), "No duplicate awakening");
        check(h.milestone(REGION, Kind.AWAKENING).isPresent(), "Verified public milestone");
        check(GuildHistorySource.succession(GUILD, null, OTHER, REGION, 15, true, true).isEmpty(), "Initial appointment is not succession");
        check(GuildHistorySource.succession(GUILD, PLAYER, OTHER, REGION, 15, false, true).isEmpty(), "Owner replacement is not succession");
        check(GuildHistorySource.succession(GUILD, PLAYER, PLAYER, REGION, 15, true, true).isEmpty(), "Incumbent retained");
        var succession = GuildHistorySource.succession(GUILD, PLAYER, OTHER, REGION, 15, true, true).orElseThrow();
        check(succession.kind() == Kind.SUCCESSION && succession.subjects().equals(List.of(GUILD, PLAYER, OTHER)), "Actual ordered guild succession roles");
        var anonymous = GuildHistorySource.succession(GUILD, PLAYER, OTHER, REGION, 15, true, false).orElseThrow();
        check(anonymous.kind() == Kind.GUILD_LEADERSHIP_REPORTED && anonymous.subjects().isEmpty(), "Concealed leaders produce anonymous report");
        check(succession.id().equals(anonymous.id()), "Same source identity despite disclosure differences");
        check(h.observe(succession) == Result.ADDED && h.observe(succession) == Result.DUPLICATE, "Succession replay");
        for (var era : Era.values()) {
            var a = WorldChronicle.newWorld(42, 99, 0, era, List.of(REGION));
            var b = WorldChronicle.newWorld(42, 99, 0, era, List.of(REGION));
            var c = WorldChronicle.newWorld(42, 100, 0, era, List.of(REGION));
            check(a.snapshot().equals(b.snapshot()) && a.seed() == 42, "Deterministic geography and society seed " + era);
            check(a.archivedCount() == era.ordinal(), "Era context count");
            if (era != Era.FIRST_AWAKENING) check(!a.snapshot().events().equals(c.snapshot().events()), "Society seed changes context, not geography");
            check(a.snapshot().equals(ChronicleCodec.decode(ChronicleCodec.encode(a)).snapshot()), "Era context reload");
        }
        System.out.println("History integration smoke passed: witnessed awakenings, private disclosure, committed succession, founding seed isolation");
    }
}
