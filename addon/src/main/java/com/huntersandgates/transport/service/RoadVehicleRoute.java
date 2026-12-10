package com.huntersandgates.transport.service;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

/** Native vehicles and service planning consume the same frozen physical road graph. */
public final class RoadVehicleRoute {
    public record Sample(double x, double y, double z, double distance, int segment) {}
    public static final class Path {
        private final List<Point> points;
        private final long[] distances;
        private final boolean[] laneJoins;
        private final RoadConstructionPlan plan;
        Path(List<Point> points, RoadConstructionPlan plan) {
            List<Point> compact = new ArrayList<>();
            for (Point point : points) {
                if (!compact.isEmpty() && compact.getLast().equals(point)) continue;
                while (compact.size() >= 2) {
                    Point a = compact.get(compact.size() - 2), b = compact.getLast();
                    boolean between = a.x() == b.x() && b.x() == point.x() && Math.signum(b.z()-a.z()) == Math.signum(point.z()-b.z())
                            || a.z() == b.z() && b.z() == point.z() && Math.signum(b.x()-a.x()) == Math.signum(point.x()-b.x());
                    if (!between) break; compact.removeLast();
                }
                compact.add(point);
            }
            this.points = List.copyOf(compact); this.plan = plan; distances = new long[this.points.size()];
            for (int i = 1; i < this.points.size(); i++) distances[i] = distances[i - 1] + length(this.points.get(i - 1), this.points.get(i));
            laneJoins = laneJoins();
        }
        public List<Point> points() { return points; }
        /** Reuse the same surveyed geometry; do not plan a new return shortcut. */
        public Path reversed(){
            var reverse=new ArrayList<>(points);Collections.reverse(reverse);return new Path(reverse,plan);
        }
        public long distance() { return distances[distances.length - 1]; }
        // At the center of an endpoint the two native lanes taper to a
        // single position over eight blocks. Reserve that taper and one
        // ordinary braking sweep for each direction before spawning a taxi.
        public static final int TERMINAL_APPROACH = 24;

        /** The vehicle must be near the end both along its own route and
         * in the world. A nearby parallel road or a much earlier pass
         * through this neighborhood cannot reserve the departure. */
        public boolean approachesDeparture(Path outbound, double progress, double x, double y, double z) {
            if (!(progress > 0 && progress <= distance() && distance() - progress <= TERMINAL_APPROACH)
                    || !points.getLast().equals(outbound.points.getFirst())) return false;
            var end = sample(distance(), 0);
            var start = outbound.sample(0, 0);
            if (end.y() != start.y()) return false;
            double dx = x - end.x(), dy = y - end.y(), dz = z - end.z();
            return dx * dx + dy * dy + dz * dz <= TERMINAL_APPROACH * TERMINAL_APPROACH;
        }

        public String fingerprint() { return plan.fingerprint().substring(0,32) + "-" + UUID.nameUUIDFromBytes(points.toString().getBytes(StandardCharsets.UTF_8)); }
        public List<String> cells() { Set<String> cells = new TreeSet<>(); for(int i=1;i<points.size();i++)cells.addAll(RoadVehicleRoute.cells(points.get(i-1),points.get(i))); return List.copyOf(cells); }
        public List<String> remainingCells(double along) {
            along = Math.clamp(along, 0, distance()); int segment = 1;
            while (segment < distances.length - 1 && distances[segment] < along) segment++;
            Point a = points.get(segment - 1), b = points.get(segment);
            double fraction = (along - distances[segment - 1]) / Math.max(1, distances[segment] - distances[segment - 1]);
            Point first = new Point((int) Math.floor(a.x() + (b.x() - a.x()) * fraction + .5),
                    (int) Math.floor(a.z() + (b.z() - a.z()) * fraction + .5));
            Set<String> result = new TreeSet<>();
            for (int i = segment; i < points.size(); i++) result.addAll(RoadVehicleRoute.cells(i == segment ? first : points.get(i - 1), points.get(i)));
            return List.copyOf(result);
        }
        /** Frozen corners travel with the ticket, so a detour survives save/reload after the closure is removed. */
        public List<String> references() {
            List<String> result = new ArrayList<>(cells());
            for (int i=0;i<points.size();i++) result.add("point/"+i+"/"+points.get(i).x()+"/"+points.get(i).z());
            return List.copyOf(result);
        }
        public Sample sample(double along, double laneOffset) {
            along = Math.clamp(along, 0, distance()); int segment = 1;
            while (segment < distances.length - 1 && distances[segment] < along) segment++;
            Point a = points.get(segment - 1), b = points.get(segment);
            double t = (along - distances[segment - 1]) / Math.max(1, distances[segment] - distances[segment - 1]);
            double x = a.x() + (b.x() - a.x()) * t, z = a.z() + (b.z() - a.z()) * t;
            double dx = Math.signum(b.x() - a.x()), dz = Math.signum(b.z() - a.z());
            // Join opposite lanes at separate miter points on the existing
            // turning apron. Short U-turn and terminal clusters retain the
            // original center approach; a reversed inner lane is not safe.
            double fromStart = along - distances[segment - 1], toEnd = distances[segment] - along;
            boolean joinedStart = laneJoins[segment - 1], joinedEnd = laneJoins[segment];
            double offset = laneOffset * Math.min(joinedStart ? 1 : Math.clamp(fromStart / 8, 0, 1),
                    joinedEnd ? 1 : Math.clamp(toEnd / 8, 0, 1));
            x -= dz * offset; z += dx * offset;
            double startWeight = joinedStart ? Math.clamp(1 - fromStart / 8, 0, 1) : 0;
            double endWeight = joinedEnd ? Math.clamp(1 - toEnd / 8, 0, 1) : 0;
            // Overlapping transitions are admitted only on short S links.
            // Their two adjacent normals agree, so retain one full miter
            // contribution instead of adding the same lane offset twice.
            double weightTotal = Math.max(1, startWeight + endWeight);
            if (startWeight > 0) {
                Point previous = points.get(segment - 2);
                double weight = startWeight / weightTotal;
                x -= Math.signum(a.z() - previous.z()) * offset * weight;
                z += Math.signum(a.x() - previous.x()) * offset * weight;
            }
            if (endWeight > 0) {
                Point next = points.get(segment + 1);
                double weight = endWeight / weightTotal;
                x -= Math.signum(next.z() - b.z()) * offset * weight;
                z += Math.signum(next.x() - b.x()) * offset * weight;
            }
            var surface = plan.surface((int) Math.round(x), (int) Math.round(z)).orElseThrow(() -> new IllegalStateException("Vehicle route escaped its surveyed surface"));
            return new Sample(x + 0.5, surface.surfaceY(), z + 0.5, along, segment);
        }
        private boolean[] laneJoins() {
            boolean[] joined = new boolean[points.size()];
            for (int at = 1; at < points.size() - 1; at++)
                joined[at] = (points.get(at - 1).x() == points.get(at).x()) != (points.get(at).x() == points.get(at + 1).x());
            for (int edge = 0; edge < points.size() - 1; edge++) {
                if (distances[edge + 1] - distances[edge] >= 8) continue;
                boolean sameOuterDirection = edge > 0 && edge + 2 < points.size()
                        && Math.signum(points.get(edge).x() - points.get(edge - 1).x()) == Math.signum(points.get(edge + 2).x() - points.get(edge + 1).x())
                        && Math.signum(points.get(edge).z() - points.get(edge - 1).z()) == Math.signum(points.get(edge + 2).z() - points.get(edge + 1).z());
                if (!sameOuterDirection) joined[edge] = joined[edge + 1] = false;
            }
            // A short connected cluster uses one policy on both sides of each
            // shared vertex. Two linear passes propagate an unsafe U/terminal
            // boundary, preserving the old continuous taper for that cluster.
            for (int at = 1; at < points.size(); at++)
                if (distances[at] - distances[at - 1] < 8 && !joined[at - 1]) joined[at] = false;
            for (int at = points.size() - 2; at >= 0; at--)
                if (distances[at + 1] - distances[at] < 8 && !joined[at + 1]) joined[at] = false;
            return joined;
        }
        public double project(double x, double z, double previous) {
            double best = Math.clamp(previous, 0, distance()), squared = Double.POSITIVE_INFINITY;
            for (int i = 1; i < points.size(); i++) {
                if (distances[i] < previous - 16 || distances[i - 1] > previous + 96) continue;
                Point a = points.get(i - 1), b = points.get(i);
                double dx = b.x() - a.x(), dz = b.z() - a.z();
                double t = Math.clamp(((x - a.x() - 0.5) * dx + (z - a.z() - 0.5) * dz) / (dx * dx + dz * dz), 0, 1);
                double px = a.x() + 0.5 + t * dx, pz = a.z() + 0.5 + t * dz;
                double d = (px - x) * (px - x) + (pz - z) * (pz - z);
                if (d < squared) { squared = d; best = distances[i - 1] + t * (distances[i] - distances[i - 1]); }
            }
            return Math.max(previous - 4, best);
        }
    }
    private record Edge(int to, long distance) {}
    private record Visit(int vertex, long distance) {}
    private final RoadConstructionPlan plan;
    private final List<List<Edge>> adjacent;
    private final Map<Point, Integer> indices;

    public RoadVehicleRoute(RoadConstructionPlan plan) {
        this.plan = plan; var vertices = plan.vertices(); indices = new HashMap<>(); adjacent = new ArrayList<>();
        for (int i = 0; i < vertices.size(); i++) { indices.put(vertices.get(i).point(), i); adjacent.add(new ArrayList<>()); }
        for (var span : plan.spans()) {
            long distance = length(vertices.get(span.from()).point(), vertices.get(span.to()).point());
            adjacent.get(span.from()).add(new Edge(span.to(), distance)); adjacent.get(span.to()).add(new Edge(span.from(), distance));
        }
        adjacent.forEach(edges -> edges.sort(Comparator.comparingInt(Edge::to)));
    }
    public Optional<Path> route(Point origin, Point destination) { return route(origin,destination,Set.of()); }
    public Optional<Path> route(Point origin, Point destination, Set<String> closed) {
        Integer start = indices.get(origin), finish = indices.get(destination);
        if (start == null || finish == null || start.equals(finish)) return Optional.empty();
        return route(origin, finish, List.of(new Visit(start, 0)), closed);
    }
    /** Rejoin only the paved span beneath the traveler, including a mid-span
     * start. The short lane-width projection cannot select a distant road or
     * cut across a closed part of the current span to reach its next vertex. */
    public Optional<Path> routeFromRoad(Point position, Point destination, Set<String> closed) {
        Integer finish = indices.get(destination);
        if (finish == null || closed.contains(cell(position.x(), position.z()))
                || plan.surface(position.x(), position.z()).filter(column -> !column.shoulder()).isEmpty()) return Optional.empty();
        RoadConstructionPlan.Span selected = null; Point origin = null; long nearest = Long.MAX_VALUE;
        for (var span : plan.spans()) {
            Point a = plan.vertices().get(span.from()).point(), b = plan.vertices().get(span.to()).point();
            Point projected = new Point(Math.clamp(position.x(), Math.min(a.x(), b.x()), Math.max(a.x(), b.x())),
                    Math.clamp(position.z(), Math.min(a.z(), b.z()), Math.max(a.z(), b.z())));
            long dx = (long) position.x() - projected.x(), dz = (long) position.z() - projected.z(), squared = dx * dx + dz * dz;
            if (squared < nearest) { nearest = squared; selected = span; origin = projected; }
        }
        if (selected == null || nearest > 2L * RoadConstructionPlan.HALF_WIDTH * RoadConstructionPlan.HALF_WIDTH
                || origin.equals(destination) || cells(position, origin).stream().anyMatch(closed::contains)) return Optional.empty();
        if (indices.containsKey(origin)) return route(origin, destination, closed);
        List<Visit> starts = new ArrayList<>(2);
        for (int vertex : new int[] {selected.from(), selected.to()}) {
            Point endpoint = plan.vertices().get(vertex).point();
            if (cells(origin, endpoint).stream().noneMatch(closed::contains)) starts.add(new Visit(vertex, length(origin, endpoint)));
        }
        return route(origin, finish, starts, closed);
    }
    private Optional<Path> route(Point origin, int finish, List<Visit> starts, Set<String> closed) {
        long[] distance = new long[adjacent.size()]; Arrays.fill(distance, Long.MAX_VALUE);
        int[] previous = new int[adjacent.size()]; Arrays.fill(previous, -1);
        var pending = new PriorityQueue<Visit>(Comparator.comparingLong(Visit::distance).thenComparingInt(Visit::vertex));
        for (Visit start : starts) { distance[start.vertex] = start.distance; pending.add(start); }
        while (!pending.isEmpty()) {
            Visit current = pending.remove(); if (current.distance != distance[current.vertex]) continue;
            if (current.vertex == finish) break;
            for (Edge edge : adjacent.get(current.vertex)) {
                if (!closed.isEmpty() && cells(plan.vertices().get(current.vertex).point(),plan.vertices().get(edge.to).point()).stream().anyMatch(closed::contains)) continue;
                long next = current.distance + edge.distance;
                if (next < distance[edge.to]) { distance[edge.to] = next; previous[edge.to] = current.vertex; pending.add(new Visit(edge.to, next)); }
            }
        }
        if (distance[finish] == Long.MAX_VALUE) return Optional.empty();
        List<Point> result = new ArrayList<>();
        for (int at = finish; at >= 0; at = previous[at]) result.add(plan.vertices().get(at).point());
        Collections.reverse(result); if (!result.getFirst().equals(origin)) result.addFirst(origin);
        return Optional.of(new Path(result, plan));
    }
    /** Only the separately authenticated medical endpoint may be a non-vertex
     * corner. Every segment must still follow the saved surveyed centerline.
     * The ordinary saved-route decoder stays strict. */
    public Optional<Path> restoreMedicalPickup(List<String> references,Point origin,Point destination,Point pickup){
        if(origin==null||destination==null||pickup==null||origin.equals(destination)
                ||origin.equals(pickup)==destination.equals(pickup)
                ||!indices.containsKey(origin.equals(pickup)?destination:origin))return Optional.empty();
        try{
            var corners=new ArrayList<Point>();
            for(String ref:references)if(ref.startsWith("point/")){
                String[] fields=ref.split("/",-1);
                if(fields.length!=4||Integer.parseInt(fields[1])!=corners.size())return Optional.empty();
                var p=new Point(Integer.parseInt(fields[2]),Integer.parseInt(fields[3]));
                if(!indices.containsKey(p)&&!p.equals(pickup))return Optional.empty();
                corners.add(p);
            }
            if(corners.size()<2||corners.size()>512||!corners.getFirst().equals(origin)||!corners.getLast().equals(destination)
                    ||new java.util.HashSet<>(corners).size()!=corners.size())return Optional.empty();
            for(int i=1;i<corners.size();i++){
                var a=corners.get(i-1);var b=corners.get(i);
                if(a.equals(b)||a.x()!=b.x()&&a.z()!=b.z()||!plan.coversCenterline(a,b))return Optional.empty();
            }
            var path=new Path(corners,plan);
            return path.distance()>0&&path.distance()<=512&&path.references().equals(references)?Optional.of(path):Optional.empty();
        }catch(IllegalArgumentException malformed){return Optional.empty();}
    }
    public Optional<Path> restore(List<String> references) {
        List<Point> corners = new ArrayList<>();
        try {
            for (String reference : references) if (reference.startsWith("point/")) {
                String[] fields=reference.split("/",-1);
                if(fields.length!=4||Integer.parseInt(fields[1])!=corners.size())return Optional.empty();
                Point point=new Point(Integer.parseInt(fields[2]),Integer.parseInt(fields[3]));
                if(!indices.containsKey(point))return Optional.empty();corners.add(point);
            }
            if(corners.size()<2||corners.size()>512)return Optional.empty();
            for(int i=1;i<corners.size();i++) {
                Point a=corners.get(i-1), b=corners.get(i);
                if(a.equals(b)||a.x()!=b.x()&&a.z()!=b.z())return Optional.empty();
                int at=indices.get(a), finish=indices.get(b), steps=0;
                while(at!=finish) {
                    int best=-1;long remaining=length(plan.vertices().get(at).point(),b);
                    for(Edge edge:adjacent.get(at)) {
                        Point next=plan.vertices().get(edge.to).point();
                        if((a.x()==b.x()?next.x()==a.x():next.z()==a.z())&&length(next,b)+edge.distance==remaining) {
                            best=edge.to;break;
                        }
                    }
                    if(best<0||++steps>plan.vertices().size())return Optional.empty();at=best;
                }
            }
            Path path=new Path(corners,plan);
            return references.containsAll(path.cells())?Optional.of(path):Optional.empty();
        } catch(IllegalArgumentException malformed) { return Optional.empty(); }
    }
    public static String cell(int x,int z) { return "cell/"+Math.floorDiv(x,256)+"/"+Math.floorDiv(z,256); }
    private static Set<String> cells(Point a,Point b) {
        Set<String> result=new TreeSet<>();
        for(int z=Math.floorDiv(Math.min(a.z(),b.z()),256);z<=Math.floorDiv(Math.max(a.z(),b.z()),256);z++)
            for(int x=Math.floorDiv(Math.min(a.x(),b.x()),256);x<=Math.floorDiv(Math.max(a.x(),b.x()),256);x++)result.add("cell/"+x+"/"+z);
        return result;
    }
    private static long length(Point a, Point b) { return Math.abs((long) b.x() - a.x()) + Math.abs((long) b.z() - a.z()); }
}
