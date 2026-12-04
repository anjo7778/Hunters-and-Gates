package com.huntersandgates.transport.roads;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import static com.huntersandgates.transport.roads.NativeStreetStrip.*;

/** A bounded connected physical observation. It owns no graph, route, ticket or saved receipt. */
public final class NativeStreetCorridor {
    public static final int MAX_SEGMENTS = 16, MAX_DISTANCE = 512, MAX_COLUMNS = 4600;
    private static final int BORDER = 29_999_984;
    private NativeStreetCorridor() {}

    public enum Stage { SEGMENT, JUNCTION }
    public record Failure(Stage stage, int index, Reason reason, Point point) {}
    public record Sample(Point point, int surface16) {}
    public record Result(int distance, int inspected, List<Sample> centerline,
                         Map<Point,Integer> footprint, Failure failure) {
        public Result {
            centerline = List.copyOf(centerline);
            footprint = Map.copyOf(footprint);
        }
        public boolean clear() { return failure == null; }
    }

    /** Caller supplies ordered street corners. Every segment and turning square
     * is measured in one bounded observation. No partial path escapes on failure. */
    public static Result inspect(List<Point> corners, int halfWidth, Reader source) {
        Objects.requireNonNull(source);
        corners = List.copyOf(corners);
        var center = centerline(corners, halfWidth);
        var measured = new LinkedHashMap<Point,Column>();
        Reader read = (x,z) -> measured.computeIfAbsent(new Point(x,z), at -> {
            if (measured.size() >= MAX_COLUMNS) throw new IllegalStateException("Street observation budget exceeded");
            return Objects.requireNonNull(source.read(at.x(),at.z()));
        });
        int distance = center.size() - 1;
        for (int i=1; i<corners.size(); i++) {
            var evidence = NativeStreetStrip.inspect(corners.get(i-1),corners.get(i),halfWidth,read);
            if (!evidence.clear()) return failed(distance,measured.size(),Stage.SEGMENT,i-1,evidence.reason(),evidence.failure());
        }
        for (int i=1; i<corners.size()-1; i++) {
            Point a=corners.get(i-1), b=corners.get(i), c=corners.get(i+1);
            if ((a.x()==b.x()) == (b.x()==c.x())) continue;
            // Both strips may be clear while the outer corner of a turning
            // apron is missing or steep. Require the full square, not merely
            // the shared center point. This is intentionally conservative.
            int low=Integer.MAX_VALUE, high=Integer.MIN_VALUE;
            for(int z=b.z()-halfWidth; z<=b.z()+halfWidth; z++)for(int x=b.x()-halfWidth; x<=b.x()+halfWidth; x++) {
                Column column=read.read(x,z); Point at=new Point(x,z);
                if(column.reason()!=Reason.CLEAR)return failed(distance,measured.size(),Stage.JUNCTION,i,column.reason(),at);
                low=Math.min(low,column.surface16()); high=Math.max(high,column.surface16());
                if(high-low>MAX_STEP16)return failed(distance,measured.size(),Stage.JUNCTION,i,Reason.CROSS_SLOPE,at);
            }
        }
        var samples=new ArrayList<Sample>(center.size());
        for(Point at:center)samples.add(new Sample(at,measured.get(at).surface16()));
        var heights=new LinkedHashMap<Point,Integer>();
        measured.forEach((at,column)->heights.put(at,column.surface16()));
        return new Result(distance,measured.size(),samples,heights,null);
    }

    private static List<Point> centerline(List<Point> corners,int halfWidth) {
        if(corners.size()<2||corners.size()>MAX_SEGMENTS+1||halfWidth<1||halfWidth>MAX_HALF_WIDTH)
            throw new IllegalArgumentException("Invalid street corridor bounds");
        for(Point p:corners)if(Math.abs((long)p.x())>BORDER-halfWidth||Math.abs((long)p.z())>BORDER-halfWidth)
            throw new IllegalArgumentException("Street corridor crosses world bounds");
        var result=new ArrayList<Point>();var visited=new HashSet<Point>();
        Point first=corners.getFirst();result.add(first);visited.add(first);
        for(int i=1;i<corners.size();i++) {
            Point a=corners.get(i-1),b=corners.get(i);
            long dx=(long)b.x()-a.x(),dz=(long)b.z()-a.z(),length=Math.abs(dx)+Math.abs(dz);
            if(dx!=0&&dz!=0||length<1||length>MAX_LENGTH||result.size()-1L+length>MAX_DISTANCE)
                throw new IllegalArgumentException("Invalid street segment or corridor distance");
            int sx=Long.signum(dx),sz=Long.signum(dz);
            for(int step=1;step<=length;step++) {
                var at=new Point(a.x()+sx*step,a.z()+sz*step);
                if(!visited.add(at))throw new IllegalArgumentException("Street corridor repeats its centerline");
                result.add(at);
            }
        }
        return result;
    }
    private static Result failed(int distance,int inspected,Stage stage,int index,Reason reason,Point at) {
        return new Result(distance,inspected,List.of(),Map.of(),new Failure(stage,index,reason,at));
    }
}
