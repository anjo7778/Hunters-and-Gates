package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Exact native room/connection block volumes. Shell reservations and enclosing hulls are not admission. */
public record DivineTransitGeometry(List<Volume> rooms, List<Volume> connections) {
    public static final int MAX_ROOMS = 512, MAX_CONNECTIONS = 1024;

    public record Volume(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public Volume {
            if (minX > maxX || minY > maxY || minZ > maxZ) throw new IllegalArgumentException("Inverted native volume");
        }
        public boolean contains(int x, int y, int z) {
            return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        }
        public boolean contains(double x, double y, double z) {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                    && x >= minX && x < (double) maxX + 1 && y >= minY && y < (double) maxY + 1
                    && z >= minZ && z < (double) maxZ + 1;
        }
        private double[] interval(double[] from, double[] to) {
            int[] low = {minX, minY, minZ}, high = {maxX, maxY, maxZ};
            double enter = 0, leave = 1;
            for (int axis = 0; axis < 3; axis++) {
                double delta = to[axis] - from[axis], upper = (double) high[axis] + 1;
                if (delta == 0) {
                    // A ray running on the excluded outer face is not inside this block volume.
                    if (from[axis] < low[axis] || from[axis] >= upper) return null;
                } else {
                    double a = (low[axis] - from[axis]) / delta, b = (upper - from[axis]) / delta;
                    enter = Math.max(enter, Math.min(a, b)); leave = Math.min(leave, Math.max(a, b));
                    if (enter >= leave) return null;
                }
            }
            return new double[]{enter, leave};
        }
    }

    public DivineTransitGeometry {
        if (rooms == null || connections == null || rooms.isEmpty() || rooms.size() > MAX_ROOMS
                || connections.size() > MAX_CONNECTIONS) throw new IllegalArgumentException("Native geometry limit");
        rooms = List.copyOf(rooms); connections = List.copyOf(connections);
    }

    public boolean inRoom(int x, int y, int z) { return rooms.stream().anyMatch(v -> v.contains(x, y, z)); }
    public boolean inRoom(double x, double y, double z) { return rooms.stream().anyMatch(v -> v.contains(x, y, z)); }
    public boolean contains(int x, int y, int z) {
        return inRoom(x, y, z) || connections.stream().anyMatch(v -> v.contains(x, y, z));
    }
    public boolean contains(double x, double y, double z) {
        return inRoom(x, y, z) || connections.stream().anyMatch(v -> v.contains(x, y, z));
    }

    /** Exact interval coverage, used by controlled navigation to reject a diagonal shortcut through exterior space. */
    public boolean containsSegment(double x0, double y0, double z0, double x1, double y1, double z1) {
        if (!contains(x0, y0, z0) || !contains(x1, y1, z1)) return false;
        if (x0 == x1 && y0 == y1 && z0 == z1) return true;
        double[] from = {x0, y0, z0}, to = {x1, y1, z1};
        var intervals = new ArrayList<double[]>(rooms.size() + connections.size());
        for (var volume : rooms) { var value = volume.interval(from, to); if (value != null) intervals.add(value); }
        for (var volume : connections) { var value = volume.interval(from, to); if (value != null) intervals.add(value); }
        intervals.sort(Comparator.comparingDouble(v -> v[0]));
        double through = 0;
        for (var value : intervals) {
            if (value[0] > through) return false;
            through = Math.max(through, value[1]); if (through >= 1) return true;
        }
        return false;
    }
}
