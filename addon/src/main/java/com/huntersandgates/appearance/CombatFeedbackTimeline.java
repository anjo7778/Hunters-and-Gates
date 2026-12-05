package com.huntersandgates.appearance;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.UUID;

/** Finite cosmetic envelopes, measured in local client ticks and monotonic elapsed time. */
public final class CombatFeedbackTimeline {
    public static final int MAX_PULSES = 4, MAX_SEEN = 64, SHAKE_TICKS = 8;
    public static final long MAX_SHAKE_NANOS = 500_000_000L, MAX_FRAME_NANOS = 150_000_000L;
    public record Camera(float yaw, float pitch, float roll) {
        public static final Camera STILL = new Camera(0, 0, 0);
    }
    private record Pulse(long tick, long nanos, double dx, double dz, double gain) {}
    private final ArrayDeque<Pulse> pulses = new ArrayDeque<>();
    private final LinkedHashMap<UUID, Long> seen = new LinkedHashMap<>();
    private long nextShake, nextFrame, frameAt;
    private int frameCount, frameAlpha;
    private boolean admittedFrame;

    public boolean offer(UUID id, long tick, long nanos, double dx, double dz, double distance,
                         int strength, CombatFeedbackSettings settings) {
        if (id == null || tick < 0 || tick > Long.MAX_VALUE - 100 || settings == null
                || !Double.isFinite(dx) || !Double.isFinite(dz) || !Double.isFinite(distance)
                || distance < 0 || distance >= 32 || Math.hypot(dx, dz) > distance + .000001
                || strength < 1 || strength > 100) return false;
        expire(tick, nanos);
        if (seen.containsKey(id)) return false;
        if (seen.size() >= MAX_SEEN) seen.remove(seen.keySet().iterator().next());
        seen.put(id, tick);
        double gain = (1 - distance / 32) * strength / 100.0;
        boolean accepted = false;
        if (settings.shakePercent() > 0 && tick >= nextShake && pulses.size() < MAX_PULSES) {
            pulses.addLast(new Pulse(tick, nanos, dx, dz, gain * settings.shakePercent() / 100));
            nextShake = tick + 4; accepted = true;
        }
        // One perimeter impact per second at normal client rate, at most two rendered frames.
        if (settings.impactPercent() > 0 && tick >= nextFrame
                && (!admittedFrame || nanos - frameAt >= 1_000_000_000L)) {
            frameAlpha = (int) Math.round(32 * gain * settings.impactPercent() / 100);
            frameCount = frameAlpha > 0 ? 2 : 0; frameAt = nanos; nextFrame = tick + 20; admittedFrame = true;
            accepted |= frameCount > 0;
        }
        return accepted;
    }
    public void expire(long tick, long nanos) {
        pulses.removeIf(p -> tick < p.tick() || tick - p.tick() >= SHAKE_TICKS
                || nanos - p.nanos() < 0 || nanos - p.nanos() > MAX_SHAKE_NANOS);
        seen.entrySet().removeIf(e -> tick < e.getValue() || tick - e.getValue() >= 100);
        if (nanos - frameAt < 0 || nanos - frameAt > MAX_FRAME_NANOS) frameCount = 0;
    }
    public Camera camera(long tick, double partialTick, long nanos, double yawDegrees) {
        expire(tick, nanos);
        if (!Double.isFinite(partialTick) || partialTick < 0 || partialTick > 1 || !Double.isFinite(yawDegrees)) return Camera.STILL;
        double yaw = 0, pitch = 0, roll = 0, angle = Math.toRadians(yawDegrees % 360);
        for (var pulse : pulses) {
            double age = tick - pulse.tick() + partialTick;
            if (age < 0 || age >= SHAKE_TICKS) continue;
            double length = Math.hypot(pulse.dx(), pulse.dz());
            double side = length < .001 ? 0 : (-pulse.dx() * Math.cos(angle) - pulse.dz() * Math.sin(angle)) / length;
            double front = length < .001 ? 1 : (pulse.dz() * Math.cos(angle) - pulse.dx() * Math.sin(angle)) / length;
            double envelope = Math.pow(1 - age / SHAKE_TICKS, 2) * Math.cos(age * Math.PI * .75) * pulse.gain();
            yaw += side * envelope * 1.25; pitch -= front * envelope * .6; roll += side * envelope * .8;
        }
        return new Camera(clamp(yaw, 1.5), clamp(pitch, .8), clamp(roll, 1.2));
    }
    public int takeFrame(long tick, long nanos) {
        expire(tick, nanos);
        if (frameCount <= 0) return 0;
        return frameAlpha * frameCount-- / 2;
    }
    public void cancelEffects() { pulses.clear(); frameCount = 0; }
    public void clear() { cancelEffects(); seen.clear(); nextShake = 0; nextFrame = 0; admittedFrame = false; }
    public int activePulses() { return pulses.size(); }
    public int rememberedEvents() { return seen.size(); }
    private static float clamp(double value, double maximum) { return (float) Math.max(-maximum, Math.min(maximum, value)); }
}
