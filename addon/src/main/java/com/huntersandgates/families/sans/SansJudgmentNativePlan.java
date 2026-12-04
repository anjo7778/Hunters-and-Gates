package com.huntersandgates.families.sans;

import java.util.List;
import java.util.Optional;

/** Native warning schedule and frozen-plane coordinates. No damage or movement authority. */
public final class SansJudgmentNativePlan {
    public static final int BONE_CHARGE = 12, BONE_FIRE = 8, VOLLEY_CHARGE = 20, VOLLEY_FIRE = 20;
    // Keep the verified 20-tick warning rather than shortening it to match the preview.
    public static final int VOLLEY_START = SansJudgmentTimeline.BLASTER_SUMMON, OVERHEAD_START = 200;
    public record Bone(int slot, SansJudgmentTimeline.Direction direction, int command, int start, int impact, int end) {}
    private static final List<Bone> BONES = SansJudgmentTimeline.strikes().stream()
            .map(s -> new Bone(s.index(), s.direction(), s.command(), s.impact()-BONE_CHARGE,
                    s.impact(), s.impact()+BONE_FIRE)).toList();
    private SansJudgmentNativePlan() {}
    public static List<Bone> bones() { return BONES; }
    public static Optional<Bone> spawn(int age) { return BONES.stream().filter(b -> b.start()==age).findFirst(); }
    public static Optional<SansJudgmentTimeline.Direction> command(int age) {
        if (age==SansJudgmentTimeline.finale().command()) return Optional.of(SansJudgmentTimeline.Direction.DOWN);
        return BONES.stream().filter(b -> b.command()==age).map(Bone::direction).findFirst();
    }
    /** Select the current caster-side hand without rotating the captured victim plane. */
    public static SansJudgmentTimeline.Direction relativeDirection(SansJudgmentTimeline.Plane plane,
            SansJudgmentTimeline.Direction direction,double bodyYawDegrees) {
        if(plane==null||direction==null||!Double.isFinite(bodyYawDegrees))throw new IllegalArgumentException("Invalid command facing");
        if(direction==SansJudgmentTimeline.Direction.UP||direction==SansJudgmentTimeline.Direction.DOWN)return direction;
        double yaw=Math.toRadians(bodyYawDegrees);
        var right=new SansJudgmentTimeline.Point(Math.cos(yaw),0,Math.sin(yaw));
        return plane.direction(direction).dot(right)<0?SansJudgmentTimeline.Direction.LEFT:SansJudgmentTimeline.Direction.RIGHT;
    }
    /** Server positions determine the original plane; a degenerate horizontal aim uses caster yaw. */
    public static SansJudgmentTimeline.Plane plane(SansJudgmentTimeline.Point owner, SansJudgmentTimeline.Point victim, double ownerYawDegrees) {
        if (owner==null||victim==null||!Double.isFinite(ownerYawDegrees)) throw new IllegalArgumentException("Invalid cast origin");
        double x=victim.x()-owner.x(), z=victim.z()-owner.z();
        double heading=Math.hypot(x,z)>1e-6?Math.atan2(x,z):-Math.toRadians(ownerYawDegrees);
        return new SansJudgmentTimeline.Plane(victim,heading);
    }
}
