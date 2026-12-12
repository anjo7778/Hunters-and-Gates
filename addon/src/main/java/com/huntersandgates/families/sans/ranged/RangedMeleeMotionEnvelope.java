package com.huntersandgates.families.sans.ranged;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Read-only bounds for the separate native animation root-motion channel.
 * Native target tracking can turn a swing after an escape is chosen, and
 * ActionAnimation.move does not publish that displacement as deltaMovement. */
final class RangedMeleeMotionEnvelope {
    record RootFrame(float time, Vec3 position) {
        RootFrame {
            if (!Float.isFinite(time) || time < 0 || position == null
                    || !Double.isFinite(position.lengthSqr()) || position.lengthSqr() > 64)
                throw new IllegalArgumentException("Bounded native root keyframe required");
        }
    }
    private RangedMeleeMotionEnvelope() {}

    /** The original native root sheet is piecewise linear. Sum every crossed
     * piece: endpoint distance alone loses an outward-and-returning lunge.
     * TRACE_TARGET_DISTANCE scales X and negative Z by a factor in [0, 1],
     * so this full raw path also bounds each of its shortened native steps. */
    static double rootPath(List<RootFrame> frames, float from, float to) {
        if (frames == null || frames.size() < 2 || frames.size() > 32
                || !Float.isFinite(from) || !Float.isFinite(to) || from < 0 || to < from)
            throw new IllegalArgumentException("Bounded native root interval required");
        double length = 0;
        for (int i = 1; i < frames.size(); i++) {
            var a = frames.get(i - 1); var b = frames.get(i);
            if (a == null || b == null || b.time() <= a.time())
                throw new IllegalArgumentException("Ordered native root keyframes required");
            double overlap = Math.max(0, Math.min(to, b.time()) - Math.max(from, a.time()));
            length += a.position().distanceTo(b.position()) * overlap / (b.time() - a.time());
        }
        if (!Double.isFinite(length) || length > 8)
            throw new IllegalArgumentException("Native root path exceeds the observation bound");
        return length;
    }

    /** A native mob may retarget yaw before contact. Enclose every yaw of the
     * sampled original collider, and every intermediate root displacement,
     * instead of moving a frozen-facing collider by final velocity alone. */
    // Contact can start inside the four-tick reaction window yet finish
    // on ticks 5..8. Rejecting those later samples discarded the *entire*
    // perceived swing until the actor had already taken the first hit.
    static AABB cover(AABB sampled, Vec3 origin, Vec3 velocity, double rootPath, int afterTicks) {
        if (sampled == null || origin == null || velocity == null || !Double.isFinite(origin.lengthSqr())
                || !Double.isFinite(velocity.lengthSqr()) || !Double.isFinite(rootPath) || rootPath < 0
                || rootPath > 8 || afterTicks < 1 || afterTicks > 8)
            throw new IllegalArgumentException("Bounded native melee motion required");
        double x = Math.max(Math.abs(sampled.minX - origin.x), Math.abs(sampled.maxX - origin.x));
        double z = Math.max(Math.abs(sampled.minZ - origin.z), Math.abs(sampled.maxZ - origin.z));
        double radius = Math.hypot(x, z) + rootPath + velocity.horizontalDistance() * afterTicks;
        double dy = velocity.y * afterTicks;
        var result = new AABB(origin.x - radius, sampled.minY + Math.min(0, dy), origin.z - radius,
                origin.x + radius, sampled.maxY + Math.max(0, dy), origin.z + radius);
        if (!Double.isFinite(radius) || result.getXsize() > 8 || result.getYsize() > 8
                || result.getZsize() > 8 || result.getXsize() <= 0 || result.getYsize() <= 0)
            throw new IllegalArgumentException("Native melee envelope exceeds the original observation bound");
        return result;
    }
}
