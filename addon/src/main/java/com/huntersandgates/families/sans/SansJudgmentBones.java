package com.huntersandgates.families.sans;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One shared two-block oriented bone for native collision and both presentation paths.
 * The licensed local +Y mesh is one block tall; Final Judgment renders it at scale two.
 * These cross-section bounds include its rotated end caps and narrow depth. */
public final class SansJudgmentBones {
    public static final double LENGTH = 2, HALF_WIDTH = .35, HALF_DEPTH = .15;
    public static final float MODEL_SCALE = 2;
    public record Bone(Vec3 origin, Vec3 direction) {}
    private record Frame(Vec3 right, Vec3 axis, Vec3 forward) {}
    private SansJudgmentBones() {}

    /** Put the base on the leading side of the forecast body; the tip points into the victim.
     * Retreat a diagonal base enough to keep its actual cross section behind that body's leading faces. */
    public static Bone at(AABB destinationBody, Vec3 throwDirection) {
        Vec3 travel = unit(throwDirection), axis = travel.scale(-1);
        Frame frame = frame(axis);
        Vec3 half = new Vec3(destinationBody.getXsize(), destinationBody.getYsize(), destinationBody.getZsize()).scale(.5);
        Vec3 cross = extent(frame.right, HALF_WIDTH).add(extent(frame.forward, HALF_DEPTH));
        double distance = Double.POSITIVE_INFINITY;
        if (Math.abs(travel.x) > 1e-8) distance = Math.min(distance, (half.x - cross.x) / Math.abs(travel.x));
        if (Math.abs(travel.y) > 1e-8) distance = Math.min(distance, (half.y - cross.y) / Math.abs(travel.y));
        if (Math.abs(travel.z) > 1e-8) distance = Math.min(distance, (half.z - cross.z) / Math.abs(travel.z));
        return new Bone(destinationBody.getCenter().add(travel.scale(distance)), axis);
    }

    /** Exact broad bounds of the oriented conservative mesh box, with no extension beyond either tip. */
    public static AABB bounds(Vec3 origin, Vec3 direction) {
        Frame frame = frame(direction);
        Vec3 center = origin.add(frame.axis.scale(LENGTH / 2));
        Vec3 radius = extent(frame.right, HALF_WIDTH).add(extent(frame.axis, LENGTH / 2)).add(extent(frame.forward, HALF_DEPTH));
        return new AABB(center.subtract(radius), center.add(radius));
    }

    /** Separating-axis intersection avoids hitting the empty corners of a diagonal broad bounding box. */
    public static boolean touches(Vec3 origin, Vec3 direction, AABB victim) {
        Frame frame = frame(direction);
        if (!bounds(origin, direction).intersects(victim)) return false;
        Vec3 delta = origin.add(frame.axis.scale(LENGTH / 2)).subtract(victim.getCenter());
        Vec3 half = new Vec3(victim.getXsize(), victim.getYsize(), victim.getZsize()).scale(.5);
        Vec3[] world = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};
        Vec3[] bone = {frame.right, frame.axis, frame.forward};
        for (Vec3 axis : world) if (separated(delta, half, frame, axis)) return false;
        for (Vec3 axis : bone) if (separated(delta, half, frame, axis)) return false;
        for (Vec3 a : world) for (Vec3 b : bone) if (separated(delta, half, frame, a.cross(b))) return false;
        return true;
    }

    /** The same shortest-arc +Y rotation is used by ordinary and remote renderers. */
    public static Quaternionf rotation(Vec3 direction) {
        Vec3 axis = unit(direction);
        return new Quaternionf().rotationTo(0, 1, 0, (float)axis.x, (float)axis.y, (float)axis.z).normalize();
    }
    private static Frame frame(Vec3 direction) {
        Quaternionf q = rotation(direction);
        return new Frame(rotated(q, 1, 0, 0), rotated(q, 0, 1, 0), rotated(q, 0, 0, 1));
    }
    private static Vec3 rotated(Quaternionf q, float x, float y, float z) {
        Vector3f value = q.transform(new Vector3f(x, y, z));
        return new Vec3(value.x, value.y, value.z).normalize();
    }
    private static Vec3 extent(Vec3 axis, double radius) {
        return new Vec3(Math.abs(axis.x) * radius, Math.abs(axis.y) * radius, Math.abs(axis.z) * radius);
    }
    private static boolean separated(Vec3 delta, Vec3 half, Frame frame, Vec3 axis) {
        if (axis.lengthSqr() < 1e-12) return false;
        double victim = Math.abs(axis.x) * half.x + Math.abs(axis.y) * half.y + Math.abs(axis.z) * half.z;
        double bone = Math.abs(axis.dot(frame.right)) * HALF_WIDTH + Math.abs(axis.dot(frame.axis)) * LENGTH / 2
                + Math.abs(axis.dot(frame.forward)) * HALF_DEPTH;
        return Math.abs(delta.dot(axis)) >= victim + bone - 1e-8;
    }
    private static Vec3 unit(Vec3 vector) {
        if (vector == null || !Double.isFinite(vector.lengthSqr()) || vector.lengthSqr() < 1e-8)
            throw new IllegalArgumentException("Invalid Final Judgment bone axis");
        return vector.normalize();
    }
}
