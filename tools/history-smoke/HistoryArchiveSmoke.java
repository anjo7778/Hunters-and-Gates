import com.huntersandgates.history.HistoryArchiveView;
import static com.huntersandgates.history.HistoryArchiveView.*;
import java.util.*;
public final class HistoryArchiveSmoke {
    static void check(boolean b, String m) { if (!b) throw new AssertionError(m); }
    static Row row(int n, Group group, Provenance provenance) {
        return new Row(n, group, provenance, "Asterra", "Record " + n);
    }
    static void rejects(Runnable code) {
        try { code.run(); throw new AssertionError("Accepted invalid input"); }
        catch (IllegalArgumentException expected) { }
    }
    public static void main(String[] args) {
        var rows = new ArrayList<Row>();
        for (int n = 1; n <= 24; n++) rows.add(row(n, n % 2 == 0 ? Group.HUNTERS : Group.CRISES, Provenance.RECORDED));
        var first = HistoryArchiveView.select(rows, Query.initial(), false);
        check(first.total() == 24 && first.pages() == 3 && first.rows().getFirst().cycle() == 24, "Newest-first page");
        rows.add(row(25, Group.HUNTERS, Provenance.UNVERIFIED));
        var second = HistoryArchiveView.select(rows, new Query(Filter.ALL, 1, first.ceiling()), false);
        check(second.total() == 24 && second.rows().getFirst().cycle() == 16, "Frozen page after append");
        var latest = HistoryArchiveView.select(rows, Query.initial(), true);
        check(latest.total() == 25 && latest.rows().getFirst().cycle() == 25 && latest.incomplete(), "Refresh and warning");
        var filtered = HistoryArchiveView.select(rows, new Query(Filter.HUNTERS, 999, -1), false);
        check(filtered.total() == 13 && filtered.page() == 1 && filtered.rows().size() == 5, "Clamped filtered last page");
        check(HistoryArchiveView.select(rows, new Query(Filter.RUMORS, 0, -1), false).total() == 1, "Rumor filter");
        check(HistoryArchiveView.select(rows, new Query(Filter.DIPLOMACY, 0, -1), false).rows().isEmpty(), "Empty filter");
        rows.add(new Row(-365, Group.CONTEXT, Provenance.BACKSTORY, "Asterra", "Earlier context"));
        check(HistoryArchiveView.select(rows, new Query(Filter.CONTEXT, 0, -1), false).rows().getFirst().cycle() == -365, "Signed era dates");
        rejects(() -> row(-1, Group.HUNTERS, Provenance.RECORDED));
        rejects(() -> new Query(Filter.ALL, MAX_PAGE + 1, -1));
        rejects(() -> new Row(1, Group.HUNTERS, Provenance.RECORDED, "Asterra", "Invalid\ntext"));
        rejects(() -> new View(Status.READY, Filter.ALL, 0, 2, 2, false, List.of(row(1,Group.SOCIETY,Provenance.RECORDED))));
        var ties = List.of(new Row(1, Group.SOCIETY, Provenance.RECORDED, "Asterra", "First"),
                new Row(1, Group.SOCIETY, Provenance.RECORDED, "Asterra", "Second"));
        check(HistoryArchiveView.select(ties, Query.initial(), false).rows().getFirst().title().equals("Second"), "Stable ties");
        System.out.println("History archive Java 21 smoke passed: paging, filters, refresh, bounds, provenance and stable order");
    }
}
