package com.huntersandgates.transport.roads;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import static com.huntersandgates.transport.roads.NativeStreetStrip.*;

/** Request-local search over observed pavement, never a second persistent road graph.
 * The caller owns provider admission, endpoint permissions and subsequent live clearance. */
public final class NativeStreetRouteFinder {
    public static final int MAX_EXPANDED = 2048, MAX_COLUMNS = 8192;
    private static final int BORDER = 29_999_984;
    private static final int[][] DIRECTIONS = {{1,0},{0,1},{-1,0},{0,-1}};
    private NativeStreetRouteFinder() {}

    public enum Status { FOUND, NO_PATH, SEARCH_LIMIT }
    public record Result(Status status, int expanded, int inspected, List<Point> corners,
                         NativeStreetCorridor.Result evidence) {
        public Result {
            Objects.requireNonNull(status);
            corners = List.copyOf(corners);
            if (expanded < 0 || expanded > MAX_EXPANDED || inspected < 0 || inspected > MAX_COLUMNS)
                throw new IllegalArgumentException("Invalid street search diagnostics");
            if (status == Status.FOUND) {
                if (corners.size() < 2 || corners.size() > NativeStreetCorridor.MAX_SEGMENTS + 1
                        || evidence == null || !evidence.clear())
                    throw new IllegalArgumentException("A found street requires a complete corridor");
            } else if (!corners.isEmpty() || evidence != null) {
                throw new IllegalArgumentException("An incomplete street search cannot expose a path");
            }
        }
        public boolean found() { return status == Status.FOUND; }
    }

    // Direction, used segments and the current straight-run length affect future
    // admissibility. Keeping them in the key avoids discarding a viable label
    // merely because a shorter arrival used up the turning/segment budget.
    private record Key(Point point, int direction, int segments, int run) {}
    private record Node(Key key, int distance, int remaining, long order, Node previous) {}
    private static final class SearchLimit extends RuntimeException {
        private SearchLimit() { super(null, null, false, false); }
    }

    /** Finds one deterministic, fully measured corridor within fixed work limits.
     * The supplied reader must not load chunks. Each source column is read once,
     * including failed columns and the final independent corridor validation.
     * Exhaustion returns no partial path; callers must not interpret NO_PATH or
     * SEARCH_LIMIT as evidence that an unloaded area is free for construction. */
    public static Result find(Point start, Point end, int halfWidth, Reader source) {
        Objects.requireNonNull(start); Objects.requireNonNull(end); Objects.requireNonNull(source);
        validate(start, end, halfWidth);
        Map<Point,Column> columns = new HashMap<>();
        Reader reader = (x,z) -> {
            var point = new Point(x,z);
            var existing = columns.get(point);
            if (existing != null) return existing;
            if (columns.size() == MAX_COLUMNS) throw new SearchLimit();
            var column = Objects.requireNonNull(source.read(x,z));
            columns.put(point,column);
            return column;
        };
        Comparator<Node> order = Comparator.comparingInt((Node n) -> n.distance() + n.remaining())
                .thenComparingInt(n -> n.key().segments()).thenComparingInt(Node::remaining)
                .thenComparingLong(Node::order);
        var queue = new PriorityQueue<>(order);
        Map<Key,Integer> best = new HashMap<>();
        var origin = new Key(start,-1,0,0);
        queue.add(new Node(origin,0,distance(start,end),0,null)); best.put(origin,0);
        long sequence = 1; int expanded = 0;
        try {
            while (!queue.isEmpty()) {
                var current = queue.remove();
                if (current.distance() != best.getOrDefault(current.key(),Integer.MAX_VALUE)) continue;
                if (current.key().point().equals(end)) {
                    var corners = corners(current);
                    // Reuse the established strip/apron inspector, not the search
                    // frontier, as the sole returned physical evidence format.
                    var evidence = NativeStreetCorridor.inspect(corners,halfWidth,reader);
                    return evidence.clear()
                            ? new Result(Status.FOUND,expanded,columns.size(),corners,evidence)
                            : failed(Status.NO_PATH,expanded,columns.size());
                }
                if (expanded == MAX_EXPANDED) return failed(Status.SEARCH_LIMIT,expanded,columns.size());
                expanded++;
                for (int direction=0;direction<DIRECTIONS.length;direction++) {
                    int previous = current.key().direction();
                    if (previous >= 0 && direction == (previous + 2) % 4) continue;
                    var at = current.key().point();
                    var next = new Point(at.x()+DIRECTIONS[direction][0],at.z()+DIRECTIONS[direction][1]);
                    int travelled = current.distance()+1, remaining = distance(next,end);
                    if (travelled+remaining > NativeStreetCorridor.MAX_DISTANCE || !inside(next,halfWidth)) continue;
                    boolean turn = previous >= 0 && previous != direction;
                    boolean newSegment = previous < 0 || turn || current.key().run() == MAX_LENGTH;
                    int segments = current.key().segments() + (newSegment ? 1 : 0);
                    if (segments > NativeStreetCorridor.MAX_SEGMENTS) continue;
                    int run = newSegment ? 1 : current.key().run()+1;
                    var key = new Key(next,direction,segments,run);
                    if (best.getOrDefault(key,Integer.MAX_VALUE) <= travelled || revisits(current,next)) continue;
                    if (!NativeStreetStrip.inspect(at,next,halfWidth,reader).clear()
                            || turn && !apron(at,halfWidth,reader)) continue;
                    best.put(key,travelled);
                    queue.add(new Node(key,travelled,remaining,sequence++,current));
                }
            }
            return failed(Status.NO_PATH,expanded,columns.size());
        } catch (SearchLimit exhausted) {
            return failed(Status.SEARCH_LIMIT,expanded,columns.size());
        }
    }

    private static boolean apron(Point corner,int halfWidth,Reader reader) {
        int low=Integer.MAX_VALUE, high=Integer.MIN_VALUE;
        for(int z=corner.z()-halfWidth;z<=corner.z()+halfWidth;z++) {
            for(int x=corner.x()-halfWidth;x<=corner.x()+halfWidth;x++) {
                var column=reader.read(x,z);
                if(column.reason()!=Reason.CLEAR)return false;
                low=Math.min(low,column.surface16());high=Math.max(high,column.surface16());
                if(high-low>MAX_STEP16)return false;
            }
        }
        return true;
    }
    private static boolean revisits(Node current,Point candidate) {
        for(Node node=current;node!=null;node=node.previous())if(node.key().point().equals(candidate))return true;
        return false;
    }
    private static List<Point> corners(Node end) {
        var steps=new ArrayList<Node>();
        for(Node node=end;node!=null;node=node.previous())steps.add(node);
        java.util.Collections.reverse(steps);
        var result=new ArrayList<Point>();result.add(steps.getFirst().key().point());
        for(int i=1;i<steps.size()-1;i++) {
            var node=steps.get(i);var next=steps.get(i+1);
            if(node.key().direction()!=next.key().direction()||node.key().run()==MAX_LENGTH)
                result.add(node.key().point());
        }
        result.add(end.key().point());return List.copyOf(result);
    }
    private static Result failed(Status status,int expanded,int inspected) {
        return new Result(status,expanded,inspected,List.of(),null);
    }
    private static int distance(Point a,Point b) {
        // Valid search nodes remain within 512 blocks of validated endpoints.
        return Math.toIntExact(Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z()));
    }
    private static boolean inside(Point point,int halfWidth) {
        return Math.abs((long)point.x())<=BORDER-halfWidth && Math.abs((long)point.z())<=BORDER-halfWidth;
    }
    private static void validate(Point start,Point end,int halfWidth) {
        if(halfWidth<1||halfWidth>MAX_HALF_WIDTH||!inside(start,halfWidth)||!inside(end,halfWidth)
                ||start.equals(end)||distance(start,end)>NativeStreetCorridor.MAX_DISTANCE)
            throw new IllegalArgumentException("Invalid street search bounds");
    }
}
