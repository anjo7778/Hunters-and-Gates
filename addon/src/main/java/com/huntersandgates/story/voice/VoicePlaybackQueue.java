package com.huntersandgates.story.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Bounded, single-client-thread scheduler. No background task may mutate it. */
public final class VoicePlaybackQueue {
    public enum Admission { ACCEPTED, INTERRUPTED, DUPLICATE, STALE, WRONG_AUDIENCE, EXPIRED, CAPACITY }
    public record Active(VoiceCue cue, long startedTick, long endsTick) {}
    private record Revision(long value, long expires) {}
    private static final int MAX_SEEN = 256, MAX_SCENES = 64;
    private static final int REMEMBER_TICKS = 1200;
    private final int capacity;
    private final ArrayList<VoiceCue> pending = new ArrayList<>();
    private final Map<VoiceCue.Identity, Long> seen = new LinkedHashMap<>();
    private final Map<String, Revision> revisions = new LinkedHashMap<>();
    private Active active;
    private long lastTick = -1;

    public VoicePlaybackQueue() { this(16); }
    public VoicePlaybackQueue(int capacity) {
        if (capacity < 1 || capacity > 64) throw new IllegalArgumentException("Invalid voice queue capacity");
        this.capacity = capacity;
    }

    public Admission offer(VoiceCue cue, UUID listener, long now) {
        Objects.requireNonNull(cue, "cue");
        if (!cue.permits(listener)) return Admission.WRONG_AUDIENCE;
        expire(now);
        if (cue.expiresAtTick() <= now) return Admission.EXPIRED;
        if (seen.containsKey(cue.identity())) return Admission.DUPLICATE;
        var revision = revisions.get(cue.identity().sceneId());
        if (revision != null && cue.identity().revision() < revision.value()) return Admission.STALE;
        if (seen.size() >= MAX_SEEN || revision == null && revisions.size() >= MAX_SCENES) return Admission.CAPACITY;
        boolean newer = revision != null && cue.identity().revision() > revision.value();
        int retained = (int) pending.stream().filter(value -> !newer || !sameScene(value, cue)).count();
        if (retained >= capacity) return Admission.CAPACITY;
        boolean interrupted = active != null && (newer && sameScene(active.cue(), cue)
                || active.cue().interruptible() && cue.priority() > active.cue().priority());
        if (newer) pending.removeIf(value -> sameScene(value, cue));
        if (interrupted) active = null;
        pending.add(cue);
        long rememberUntil = VoiceCue.addTicks(now, REMEMBER_TICKS);
        seen.put(cue.identity(), Math.max(rememberUntil, cue.expiresAtTick()));
        revisions.put(cue.identity().sceneId(), new Revision(cue.identity().revision(),
                Math.max(revision == null ? 0 : revision.expires(), Math.max(rememberUntil, cue.expiresAtTick()))));
        return interrupted ? Admission.INTERRUPTED : Admission.ACCEPTED;
    }

    public Optional<Active> active(long now) {
        expire(now);
        if (active == null && !pending.isEmpty()) {
            int next = 0;
            for (int i = 1; i < pending.size(); i++)
                if (pending.get(i).priority() > pending.get(next).priority()) next = i;
            var cue = pending.remove(next);
            active = new Active(cue, now, Math.min(cue.expiresAtTick(), VoiceCue.addTicks(now, cue.durationTicks())));
        }
        return Optional.ofNullable(active);
    }

    public void interruptScene(String sceneId) {
        VoiceProfile.identifier(sceneId);
        pending.removeIf(value -> value.identity().sceneId().equals(sceneId));
        if (active != null && active.cue().identity().sceneId().equals(sceneId)) active = null;
        // Retain cancelled identities so delayed packets cannot restart the same line.
    }

    /** Keep an actually playing owned clip alive, within the cue and hard playback bounds. */
    public boolean retainPlaying(VoiceCue.Identity identity, long now, int remainingTicks) {
        if (now < 0 || remainingTicks < 1 || remainingTicks > 40)
            throw new IllegalArgumentException("Invalid audio playback observation");
        if (active == null || !active.cue().identity().equals(identity) || now < active.startedTick()) return false;
        long hardEnd = Math.min(active.cue().expiresAtTick(), VoiceCue.addTicks(active.startedTick(), VoiceCue.MAX_DURATION_TICKS));
        long nextEnd = Math.min(hardEnd, VoiceCue.addTicks(now, remainingTicks));
        if (nextEnd > active.endsTick()) active = new Active(active.cue(), active.startedTick(), nextEnd);
        return nextEnd > now;
    }

    public void clear() {
        pending.clear(); seen.clear(); revisions.clear(); active = null; lastTick = -1;
    }

    public int pendingCount() { return pending.size(); }
    public int rememberedCount() { return seen.size(); }

    private void expire(long now) {
        if (now < 0) throw new IllegalArgumentException("Negative clock");
        if (now < lastTick) clear();
        lastTick = now;
        pending.removeIf(cue -> cue.expiresAtTick() <= now);
        seen.values().removeIf(until -> until <= now);
        revisions.values().removeIf(value -> value.expires() <= now);
        if (active != null && active.endsTick() <= now) active = null;
    }

    private static boolean sameScene(VoiceCue first, VoiceCue second) {
        return first.identity().sceneId().equals(second.identity().sceneId());
    }
}
