package com.huntersandgates.evolution.time;

import com.huntersandgates.history.StoryDefense;
import com.huntersandgates.history.StoryObjectives;
import com.huntersandgates.history.WorldChronicle;
import java.util.Map;
import java.util.WeakHashMap;

/** Reads all private story records, including offline players. Never returns identities to a client. */
public final class StoryTimeProtection {
    public record Check(boolean safe, String reason) {}
    private record Cached(int archivedCount, Check result) {}
    private static final Map<WorldChronicle, Cached> CACHE = new WeakHashMap<>();
    private StoryTimeProtection() {}
    public static Check inspect(WorldChronicle history) {
        if (history.pendingCount() != 0) return blocked("History has queued outcomes awaiting their native owners.");
        if (history.archivedCount() >= WorldChronicle.MAX_EVENTS || history.captureGap().count() != 0)
            return blocked("History capacity or missing evidence prevents protected time advancement.");
        Cached cached = CACHE.get(history);
        if (cached != null && cached.archivedCount() == history.archivedCount()) return cached.result();
        Check result = scan(history); CACHE.put(history, new Cached(history.archivedCount(), result)); return result;
    }
    private static Check scan(WorldChronicle history) {
        for (var event : history.snapshot().events()) {
            String kind = event.kind().name();
            if (!kind.startsWith("STORY_") || event.kind() == WorldChronicle.Kind.STORY_CASE_AVAILABLE) continue;
            if (event.subjects().isEmpty() || !hasParentShape(event))
                return blocked("A private story record cannot be verified.");
            var player = event.subjects().getFirst();
            var parent = history.archivedEvent(event.causes().getFirst()).orElse(null);
            for (int depth = 0; parent != null && parent.kind().name().startsWith("STORY_")
                    && parent.kind() != WorldChronicle.Kind.STORY_CASE_AVAILABLE && depth < 4; depth++) {
                if (!hasParentShape(parent)) { parent = null; break; }
                parent = history.archivedEvent(parent.causes().getFirst()).orElse(null);
            }
            if (parent == null) return blocked("A private story dependency is unavailable.");
            if (kind.startsWith("STORY_DEFENSE_")) {
                var status = StoryDefense.status(history, player, parent.id());
                if (status == StoryDefense.Status.ACCEPTED) return blocked("A saved player has an accepted defense objective.");
                if (status != StoryDefense.Status.COMPLETED && status != StoryDefense.Status.ABANDONED)
                    return blocked("A saved defense objective cannot be verified.");
            } else {
                StoryObjectives.Type type;
                if (kind.startsWith("STORY_SCOUT_")) type = StoryObjectives.Type.SCOUT;
                else if (kind.startsWith("STORY_RECOVERY_")) type = StoryObjectives.Type.RECOVERY;
                else if (kind.startsWith("STORY_CASE_")) type = StoryObjectives.Type.INVESTIGATION;
                else if (kind.startsWith("STORY_CITY_AID_")) type = StoryObjectives.Type.CIVILIAN_AID;
                else if (kind.startsWith("STORY_CITY_REPAIR_")) type = StoryObjectives.Type.RECONSTRUCTION;
                else if (kind.startsWith("STORY_CITY_RESCUE_")) type = StoryObjectives.Type.CIVILIAN_RESCUE;
                else return blocked("A story objective has no protected-time adapter.");
                var status = StoryObjectives.status(history, player, parent.id(), type);
                if (status == StoryObjectives.Status.ACCEPTED || status == StoryObjectives.Status.FUNDED || status == StoryObjectives.Status.DISPATCHED)
                    return blocked("A saved player has an active story objective or reserved contribution.");
                if (status != StoryObjectives.Status.COMPLETED && status != StoryObjectives.Status.ABANDONED)
                    return blocked("A saved story objective cannot be verified.");
            }
        }
        return new Check(true, "No accepted or queued story objective is being advanced.");
    }
    private static boolean hasParentShape(WorldChronicle.Event event) {
        // Native recovery completion has two distinct original causes: the
        // player's acceptance and the real public recovery/resolution evidence.
        // Follow the acceptance to its root; StoryObjectives.status below still
        // verifies both causes, proof identity, source kind and exact episode.
        return event.causes().size() == (event.kind() == WorldChronicle.Kind.STORY_RECOVERY_COMPLETED ? 2 : 1);
    }
    private static Check blocked(String reason) { return new Check(false, reason); }
}
