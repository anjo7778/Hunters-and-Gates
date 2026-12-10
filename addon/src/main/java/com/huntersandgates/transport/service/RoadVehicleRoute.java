package com.huntersandgates.transport.service;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.NativeStreetCorridor;
import com.huntersandgates.transport.roads.NativeStreetStrip;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

/** Native vehicles and service planning consume the same frozen physical road graph. */
public final class RoadVehicleRoute {
    public record Sample(double x, double y, double z, double distance, int segment) {}
    private static final String NATIVE_PROVIDER = "native-road/v1/", NATIVE_SURFACE = "native-surface/v1/";
    private record NativeSource(String provider, int halfWidth, NativeStreetCorridor.Result evidence, String fingerprint) {}
    /** Only geometry identity, never an endpoint permission or saved commissioning token. */
    public record NativeReference(String providerFingerprint, int halfWidth, String fingerprint, List<Point> corners) {
        public NativeReference { corners = List.copyOf(corners); }
        /** The observer's bounded strip length may require collinear breakpoints. */
        public List<Point> observationCorners() { return observationPoints(corners); }
    }
    public static final class Path {
        private final List<Point> points;
        private final long[] distances;
        private final RoadLaneGeometry laneGeometry;
        private final RoadConstructionPlan plan;
        private final NativeSource nativeSource;
        Path(List<Point> points, RoadConstructionPlan plan) {
            this(points,plan,null);
        }
        private Path(List<Point> points, RoadConstructionPlan plan, NativeSource nativeSource) {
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
            this.points = List.copyOf(compact); this.plan = plan; this.nativeSource = nativeSource; distances = new long[this.points.size()];
            for (int i = 1; i < this.points.size(); i++) distances[i] = distances[i - 1] + length(this.points.get(i - 1), this.points.get(i));
            laneGeometry = new RoadLaneGeometry(this.points.stream().map(p -> new RoadLaneGeometry.Point(p.x(),p.z())).toList());
        }
        public List<Point> points() { return points; }
        /** Reuse the same surveyed geometry; do not plan a new return shortcut. */
        public Path reversed(){
            if (nativeSource != null) {
                var evidence=nativeSource.evidence();
                var reversed=new NativeStreetCorridor.Result(evidence.distance(),evidence.inspected(),
                        evidence.centerline().reversed(),evidence.footprint(),null);
                return observed(nativeSource.provider(),reversed,nativeSource.halfWidth()).orElseThrow();
            }
            var reverse=new ArrayList<>(points);Collections.reverse(reverse);return new Path(reverse,plan);
        }
        public long distance() { return distances[distances.length - 1]; }
        public boolean nativeObserved() { return nativeSource != null; }
        public String nativeProviderFingerprint() { return nativeSource == null ? null : nativeSource.provider(); }
        public int nativeHalfWidth() { return nativeSource == null ? 0 : nativeSource.halfWidth(); }
        public String sourceFingerprint() { return nativeSource == null ? plan.fingerprint() : nativeSource.fingerprint(); }
        public OptionalInt surface16(int x,int z) {
            if(nativeSource!=null) {
                Integer height=nativeSource.evidence().footprint().get(new NativeStreetStrip.Point(x,z));
                return height==null?OptionalInt.empty():OptionalInt.of(height);
            }
            var column=plan.surface(x,z);
            return column.isEmpty()?OptionalInt.empty():OptionalInt.of(column.get().halfY()*8);
        }
        public String fingerprint() { return nativeSource == null
                ? plan.fingerprint().substring(0,32) + "-" + UUID.nameUUIDFromBytes(points.toString().getBytes(StandardCharsets.UTF_8))
                : "native-" + nativeSource.fingerprint(); }
        public List<String> cells() {
            Set<String> cells = new TreeSet<>();
            if(nativeSource!=null)nativeSource.evidence().footprint().keySet().forEach(p->cells.add(cell(p.x(),p.z())));
            else for(int i=1;i<points.size();i++)cells.addAll(RoadVehicleRoute.cells(points.get(i-1),points.get(i)));
            return List.copyOf(cells);
        }
        public List<String> remainingCells(double along) {
            // A bounded native snapshot retains all observed lane/apron cells
            // until arrival. Dropping a centerline cell cannot drop an adjacent
            // lane or a shared turning square from closure enforcement.
            if(nativeSource!=null)return cells();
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
            if(nativeSource!=null) {
                result.add(NATIVE_PROVIDER+nativeSource.provider()+"/"+nativeSource.halfWidth());
                result.add(NATIVE_SURFACE+nativeSource.fingerprint());
            }
            return List.copyOf(result);
        }
        public Sample sample(double along, double laneOffset) {
            var at=laneGeometry.sample(along,laneOffset);
            if(nativeSource!=null) {
                // A finite lane such as 3.25 may still round to measured column 3.
                // Require that exact footprint cell, never extrapolate its height.
                double rx=Math.floor(at.x()+.5),rz=Math.floor(at.z()+.5);
                if(rx<Integer.MIN_VALUE||rx>Integer.MAX_VALUE||rz<Integer.MIN_VALUE||rz>Integer.MAX_VALUE)
                    throw new IllegalStateException("Native vehicle route escaped its observed surface");
                var height=surface16((int)rx,(int)rz);
                if(height.isEmpty())throw new IllegalStateException("Native vehicle route escaped its observed surface");
                return new Sample(at.x()+.5,height.getAsInt()/16.0,at.z()+.5,at.distance(),at.segment());
            }
            var surface=plan.surface((int)Math.round(at.x()),(int)Math.round(at.z())).orElseThrow(() -> new IllegalStateException("Vehicle route escaped its surveyed surface"));
            return new Sample(at.x()+0.5,surface.surfaceY(),at.z()+0.5,at.distance(),at.segment());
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
    /** Feed a bounded native observation to the existing route owner. No road
     * registry, ticket, facility, historical construction proof or live safety
     * state is created by this pure factory. */
    public static Optional<Path> observed(String providerFingerprint, NativeStreetCorridor.Result evidence,int halfWidth) {
        if(!digest(providerFingerprint)||evidence==null||RoadLaneGeometry.observed(evidence,halfWidth).isEmpty())return Optional.empty();
        try {
            var points=new ArrayList<Point>();
            for(var sample:evidence.centerline())points.add(new Point(sample.point().x(),sample.point().z()));
            // Path compaction follows exactly the same rules as legacy routes.
            var source=new NativeSource(providerFingerprint,halfWidth,evidence,nativeFingerprint(providerFingerprint,halfWidth,evidence));
            var path=new Path(points,null,source);
            var checked=NativeStreetCorridor.inspect(observationPoints(path.points()).stream()
                    .map(p->new NativeStreetStrip.Point(p.x(),p.z())).toList(),halfWidth,(x,z)->{
                Integer height=evidence.footprint().get(new NativeStreetStrip.Point(x,z));
                return height==null?NativeStreetStrip.Column.unavailable(NativeStreetStrip.Reason.NO_PAVEMENT)
                        :new NativeStreetStrip.Column(NativeStreetStrip.Reason.CLEAR,height);
            });
            // Extra unverified columns must not become an escape route for a
            // wider steering query or silently change the persisted identity.
            return checked.clear()&&checked.centerline().equals(evidence.centerline())&&checked.footprint().equals(evidence.footprint())
                    ?Optional.of(path):Optional.empty();
        } catch(IllegalArgumentException invalid) { return Optional.empty(); }
    }

    /** Read exact saved geometry before re-observing it; never searches a new
     * shortcut when restoring a ticket's original references. */
    public static Optional<NativeReference> nativeReference(List<String> references) {
        if(references==null||references.size()<5||references.size()>512)return Optional.empty();
        try {
            var providerEntry=references.get(references.size()-2);
            var surfaceEntry=references.getLast();
            if(providerEntry==null||surfaceEntry==null||!providerEntry.startsWith(NATIVE_PROVIDER)||!surfaceEntry.startsWith(NATIVE_SURFACE))return Optional.empty();
            var fields=providerEntry.substring(NATIVE_PROVIDER.length()).split("/",-1);
            if(fields.length!=2||!digest(fields[0])||!fields[1].matches("[1-3]"))return Optional.empty();
            String surface=surfaceEntry.substring(NATIVE_SURFACE.length());if(!digest(surface))return Optional.empty();
            var corners=new ArrayList<Point>();var savedCells=new ArrayList<String>();boolean foundPoint=false;
            for(int i=0;i<references.size()-2;i++) {
                String ref=references.get(i);if(ref==null||ref.length()>128)return Optional.empty();
                if(ref.startsWith("point/")) {
                    foundPoint=true;String[] at=ref.split("/",-1);
                    if(at.length!=4||!at[1].equals(Integer.toString(corners.size())))return Optional.empty();
                    var point=new Point(Integer.parseInt(at[2]),Integer.parseInt(at[3]));
                    if(!at[2].equals(Integer.toString(point.x()))||!at[3].equals(Integer.toString(point.z())))return Optional.empty();
                    corners.add(point);
                } else if(!foundPoint&&ref.startsWith("cell/"))savedCells.add(ref);
                else return Optional.empty();
            }
            if(corners.size()<2||corners.size()>NativeStreetCorridor.MAX_SEGMENTS+1)return Optional.empty();
            // Validate shape, bounds and repeated centerline without any
            // pavement claims or world reads.
            observationPoints(corners);
            if(!nativeCells(corners,Integer.parseInt(fields[1])).equals(savedCells))return Optional.empty();
            // Canonical references cannot smuggle redundant points into a save.
            for(int i=1;i<corners.size()-1;i++) {
                var a=corners.get(i-1);var b=corners.get(i);var c=corners.get(i+1);
                if(a.x()==b.x()&&b.x()==c.x()||a.z()==b.z()&&b.z()==c.z())return Optional.empty();
            }
            return Optional.of(new NativeReference(fields[0],Integer.parseInt(fields[1]),"native-"+surface,corners));
        } catch(IllegalArgumentException malformed) { return Optional.empty(); }
    }

    public static Optional<Path> restoreObserved(String providerFingerprint, NativeStreetCorridor.Result evidence,
                                                int halfWidth,List<String> references) {
        var descriptor=nativeReference(references);
        if(descriptor.isEmpty()||!descriptor.get().providerFingerprint().equals(providerFingerprint)
                ||descriptor.get().halfWidth()!=halfWidth)return Optional.empty();
        return observed(providerFingerprint,evidence,halfWidth).filter(path->path.references().equals(references));
    }

    private static List<Point> observationPoints(List<Point> corners) {
        if(corners.size()<2||corners.size()>NativeStreetCorridor.MAX_SEGMENTS+1)throw new IllegalArgumentException("Invalid native route corners");
        var result=new ArrayList<Point>();result.add(corners.getFirst());long total=0;
        var seen=new java.util.HashSet<Point>();seen.add(corners.getFirst());
        for(int i=1;i<corners.size();i++) {
            Point a=corners.get(i-1),b=corners.get(i);long length=length(a,b);
            if(a.equals(b)||a.x()!=b.x()&&a.z()!=b.z()||length>NativeStreetCorridor.MAX_DISTANCE
                    ||(total+=length)>NativeStreetCorridor.MAX_DISTANCE)throw new IllegalArgumentException("Invalid native route extent");
            int dx=Integer.compare(b.x(),a.x()),dz=Integer.compare(b.z(),a.z());
            for(int step=1;step<=length;step++)if(!seen.add(new Point(a.x()+dx*step,a.z()+dz*step)))
                throw new IllegalArgumentException("Native route repeats its centerline");
            for(int step=NativeStreetStrip.MAX_LENGTH;step<length;step+=NativeStreetStrip.MAX_LENGTH)
                result.add(new Point(a.x()+dx*step,a.z()+dz*step));
            result.add(b);
            if(result.size()>NativeStreetCorridor.MAX_SEGMENTS+1)throw new IllegalArgumentException("Native route exceeds segment budget");
        }
        return List.copyOf(result);
    }
    /** Derive only coarse closure identities from the bounded strip/apron
     * geometry. No height, physical proof or service admission is fabricated. */
    private static List<String> nativeCells(List<Point> corners,int halfWidth) {
        var cells=new TreeSet<String>();
        for(int i=1;i<corners.size();i++) {
            Point a=corners.get(i-1),b=corners.get(i);
            if(a.x()==b.x())addCells(cells,a.x()-halfWidth,Math.min(a.z(),b.z()),a.x()+halfWidth,Math.max(a.z(),b.z()));
            else addCells(cells,Math.min(a.x(),b.x()),a.z()-halfWidth,Math.max(a.x(),b.x()),a.z()+halfWidth);
        }
        for(int i=1;i<corners.size()-1;i++) {
            Point a=corners.get(i-1),b=corners.get(i),c=corners.get(i+1);
            if((a.x()==b.x())!=(b.x()==c.x()))
                addCells(cells,b.x()-halfWidth,b.z()-halfWidth,b.x()+halfWidth,b.z()+halfWidth);
        }
        return List.copyOf(cells);
    }
    private static void addCells(Set<String> cells,int minX,int minZ,int maxX,int maxZ) {
        for(int z=Math.floorDiv(minZ,256);z<=Math.floorDiv(maxZ,256);z++)
            for(int x=Math.floorDiv(minX,256);x<=Math.floorDiv(maxX,256);x++)cells.add("cell/"+x+"/"+z);
    }
    private static String nativeFingerprint(String provider,int halfWidth,NativeStreetCorridor.Result evidence) {
        var canonical=new StringBuilder("huntersgates:native_road:1\n").append(provider).append('\n').append(halfWidth).append('\n');
        for(var sample:evidence.centerline())canonical.append("c/").append(sample.point().x()).append('/').append(sample.point().z()).append('/').append(sample.surface16()).append('\n');
        evidence.footprint().entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.comparingInt(NativeStreetStrip.Point::x)
                .thenComparingInt(NativeStreetStrip.Point::z))).forEach(entry->canonical.append("s/").append(entry.getKey().x()).append('/')
                        .append(entry.getKey().z()).append('/').append(entry.getValue()).append('\n'));
        try {return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible) {throw new IllegalStateException(impossible);}
    }
    private static boolean digest(String value) { return value!=null&&value.matches("[0-9a-f]{64}"); }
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
        return route(origin,destination,closed,(a,b)->true);
    }
    /** A local physical obstruction excludes only its intersecting original
     * spans. Coarse incident cells and every saved path identity stay intact. */
    public Optional<Path> route(Point origin,Point destination,Set<String> closed,java.util.function.BiPredicate<Point,Point> permitted){
        java.util.Objects.requireNonNull(permitted);
        Integer start = indices.get(origin), finish = indices.get(destination);
        if (start == null || finish == null || start.equals(finish)) return Optional.empty();
        return route(origin, finish, List.of(new Visit(start, 0)), closed,permitted);
    }
    /** Rejoin only the paved span beneath the traveler, including a mid-span
     * start. The short lane-width projection cannot select a distant road or
     * cut across a closed part of the current span to reach its next vertex. */
    public Optional<Path> routeFromRoad(Point position, Point destination, Set<String> closed) {
        return fromPavedSpan(position,destination,closed,false);
    }
    /** Pedestrians may rejoin from an original surveyed sidewalk/shoulder;
     * the car API keeps its original refusal. No off-road connection exists. */
    public Optional<Path> walkingApproach(Point position,Point destination,Set<String> closed){
        return fromPavedSpan(position,destination,closed,true);
    }
    private Optional<Path> fromPavedSpan(Point position,Point destination,Set<String> closed,boolean pedestrian){
        Integer finish = indices.get(destination);
        if (finish == null || closed.contains(cell(position.x(), position.z()))
                || plan.surface(position.x(), position.z()).filter(column -> pedestrian||!column.shoulder()).isEmpty()) return Optional.empty();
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
        return route(origin,finish,starts,closed,(a,b)->true);
    }
    private Optional<Path> route(Point origin,int finish,List<Visit> starts,Set<String> closed,java.util.function.BiPredicate<Point,Point> permitted){
        long[] distance = new long[adjacent.size()]; Arrays.fill(distance, Long.MAX_VALUE);
        int[] previous = new int[adjacent.size()]; Arrays.fill(previous, -1);
        var pending = new PriorityQueue<Visit>(Comparator.comparingLong(Visit::distance).thenComparingInt(Visit::vertex));
        for (Visit start : starts) { distance[start.vertex] = start.distance; pending.add(start); }
        while (!pending.isEmpty()) {
            Visit current = pending.remove(); if (current.distance != distance[current.vertex]) continue;
            if (current.vertex == finish) break;
            for (Edge edge : adjacent.get(current.vertex)) {
                if(!permitted.test(plan.vertices().get(current.vertex).point(),plan.vertices().get(edge.to).point()))continue;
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
