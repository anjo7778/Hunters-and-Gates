package com.huntersandgates.transport.roads;

import java.util.Objects;

/** Bounded, read-only observation of a straight street strip. Not a route or commissioning receipt. */
public final class NativeStreetStrip {
    public static final int MAX_LENGTH = 128, MAX_HALF_WIDTH = 3, MAX_STEP16 = 8;
    private static final int BORDER = 29_999_984;
    private NativeStreetStrip() {}
    public enum Reason { CLEAR, UNLOADED, UNPLANNED, NOT_ROAD, NO_PAVEMENT, UNSUPPORTED, OBSTRUCTED, GRADE, CROSS_SLOPE }
    public record Point(int x, int z) {}
    public record Column(Reason reason, int surface16) {
        public Column {
            Objects.requireNonNull(reason);
            if (reason == Reason.GRADE || reason == Reason.CROSS_SLOPE
                    || (reason == Reason.CLEAR ? surface16 < -1024 || surface16 > 5120 : surface16 != 0))
                throw new IllegalArgumentException("Invalid street column observation");
        }
        public static Column unavailable(Reason reason) {
            if (reason == Reason.CLEAR) throw new IllegalArgumentException("Clear column needs measured height");
            return new Column(reason, 0);
        }
    }
    public record Result(Reason reason, int inspected, int minSurface16, int maxSurface16, Point failure) {
        public boolean clear() { return reason == Reason.CLEAR; }
    }
    @FunctionalInterface public interface Reader { Column read(int x, int z); }

    public static Result inspect(Point start, Point end, int halfWidth, Reader reader) {
        Objects.requireNonNull(start); Objects.requireNonNull(end); Objects.requireNonNull(reader);
        long dx = (long) end.x - start.x, dz = (long) end.z - start.z;
        long length = Math.abs(dx) + Math.abs(dz);
        if (dx != 0 && dz != 0 || length < 1 || length > MAX_LENGTH || halfWidth < 1 || halfWidth > MAX_HALF_WIDTH
                || !inside(start, halfWidth) || !inside(end, halfWidth))
            throw new IllegalArgumentException("Street observation exceeds the straight-strip bounds");
        int sx = Long.signum(dx), sz = Long.signum(dz), width = 2 * halfWidth + 1;
        int[] previous = new int[width];
        int inspected = 0, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int step = 0; step <= length; step++) {
            int rowLow = Integer.MAX_VALUE, rowHigh = Integer.MIN_VALUE;
            for (int lane = 0; lane < width; lane++) {
                int offset = lane - halfWidth;
                var at = new Point(start.x + sx * step - sz * offset, start.z + sz * step + sx * offset);
                var column = Objects.requireNonNull(reader.read(at.x, at.z));
                inspected++;
                if (column.reason != Reason.CLEAR) return failed(column.reason, inspected, low, high, at);
                int y = column.surface16;
                if (step > 0 && Math.abs(y - previous[lane]) > MAX_STEP16)
                    return failed(Reason.GRADE, inspected, low, high, at);
                rowLow = Math.min(rowLow, y); rowHigh = Math.max(rowHigh, y);
                if (rowHigh - rowLow > MAX_STEP16) return failed(Reason.CROSS_SLOPE, inspected, low, high, at);
                low = Math.min(low, y); high = Math.max(high, y); previous[lane] = y;
            }
        }
        return new Result(Reason.CLEAR, inspected, low, high, null);
    }
    private static boolean inside(Point p, int padding) {
        return Math.abs((long) p.x) <= BORDER - padding && Math.abs((long) p.z) <= BORDER - padding;
    }
    private static Result failed(Reason reason, int count, int low, int high, Point at) {
        return new Result(reason, count, low == Integer.MAX_VALUE ? 0 : low,
                high == Integer.MIN_VALUE ? 0 : high, at);
    }
}
