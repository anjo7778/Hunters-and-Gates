import com.huntersandgates.history.*;
import static com.huntersandgates.history.WorldChronicle.*;
import java.util.*;

public final class RegionalEraSmoke {
    static final UUID A = new UUID(317,1), B = new UUID(317,2), HUNTER = new UUID(317,3);
    static UUID id(int n) { return new UUID(325,n); }
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    static Event event(int n, Kind kind, List<UUID> subjects, List<UUID> causes) {
        return new Event(id(n), 10+n, A, kind, Origin.COMMITTED, Visibility.PUBLIC, subjects, causes);
    }
    public static void main(String[] args) {
        var h = WorldChronicle.newWorld(42, 10, Era.FIRST_AWAKENING, List.of(A,B));
        h.observe(event(1, Kind.AWAKENING, List.of(), List.of()));
        h.observe(event(2, Kind.GUILD_FUNCTIONAL_OBSERVED, List.of(), List.of()));
        check(h.recognizedEra(A)==Era.FIRST_AWAKENING,"Incomplete institutions cannot advance era");
        h.observe(new Event(id(3),13,A,Kind.ASSOCIATION_STAFFED_OBSERVED,Origin.RUMOR,Visibility.PUBLIC,List.of(),List.of()));
        check(h.recognizedEra(A)==Era.FIRST_AWAKENING,"Rumor does not advance era");
        h.observe(event(4, Kind.ASSOCIATION_STAFFED_OBSERVED, List.of(), List.of()));
        check(h.recognizedEra(A)==Era.DEVELOPING,"Observed staffing supports developing era");
        h.observe(event(5, Kind.ACADEMY_STAFFED_OBSERVED, List.of(), List.of()));
        h.observe(event(6, Kind.MARKET_TRADE_OBSERVED, List.of(), List.of()));
        check(h.recognizedEra(A)==Era.ESTABLISHED,"Real academy and funded market evidence");
        h.observe(event(7, Kind.SUCCESSION,List.of(new UUID(317,4),HUNTER,new UUID(317,5)),List.of()));
        h.observe(event(8, Kind.HUNTER_DISCOVERY,List.of(HUNTER),List.of()));
        h.observe(event(9, Kind.LEGEND_RECOGNIZED,List.of(HUNTER),List.of(id(8))));
        h.observe(event(10,Kind.MONSTER_RESOLUTION_OBSERVED,List.of(),List.of()));
        check(h.recognizedEra(A)==Era.ESTABLISHED,"Unsupported resolution cannot create veteran era");
        h.observe(event(11,Kind.MONSTER_INCIDENT_OBSERVED,List.of(),List.of()));
        h.observe(event(12,Kind.MONSTER_RESOLUTION_OBSERVED,List.of(),List.of(id(11))));
        check(h.recognizedEra(A)==Era.VETERAN && h.recognizedEra(B)==Era.FIRST_AWAKENING,"Independent regional maturity");
        var after=ChronicleCodec.decode(ChronicleCodec.encode(h));
        check(after.recognizedEra(A)==Era.VETERAN && after.recognizedEra(B)==Era.FIRST_AWAKENING,"Regional milestone persistence");
        System.out.println("Regional era smoke passed: institutional evidence, causal recovery, independent regions and reload");
    }
}
