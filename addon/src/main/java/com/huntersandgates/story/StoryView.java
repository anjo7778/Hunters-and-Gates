package com.huntersandgates.story;

import com.google.gson.Gson;
import java.util.List;
import java.util.Optional;

/** Bounded projection sent only to the player who owns this journal. */
public record StoryView(boolean healthy, boolean started, boolean enabled, long revision,
                        String era, String chapter, String objective, String route, String gate,
                        String offer, String approach, String sceneId, List<Line> dialogue,
                        List<String> journal, List<String> arcs) {
    private static final Gson GSON = new Gson();
    public static final int MAX_CHARS = 32_000;

    public record Line(String id, String speaker, String text, String profile, String sound) {
        public Line {
            check(id, 96); check(speaker, 80); check(text, 1_200); check(profile, 96); check(sound, 160);
            if (id.isBlank() || speaker.isBlank() || text.isBlank())
                throw new IllegalArgumentException("Empty dialogue line");
        }
    }

    public StoryView {
        check(era, 80); check(chapter, 120); check(objective, 1_600); check(route, 2_400);
        check(gate, 500); check(offer, 24); check(approach, 24); check(sceneId, 96);
        if (revision < 0 || (!started && enabled)) throw new IllegalArgumentException("Invalid journal view");
        if (!List.of("LOCKED", "AVAILABLE", "ACCEPTED", "DEFERRED", "RESOLVED").contains(offer)
                || !List.of("UNDECIDED", "CAUTIOUS", "BOLD").contains(approach))
            throw new IllegalArgumentException("Invalid journal action state");
        dialogue = List.copyOf(dialogue); journal = List.copyOf(journal); arcs = List.copyOf(arcs);
        if (dialogue.size() > 12 || journal.size() > 32 || arcs.size() > 7)
            throw new IllegalArgumentException("Journal view is too large");
        journal.forEach(s -> check(s, 500)); arcs.forEach(s -> check(s, 900));
    }

    public String write() {
        String json = GSON.toJson(this);
        if (json.length() > MAX_CHARS) throw new IllegalArgumentException("Journal packet is too large");
        return json;
    }

    public static Optional<StoryView> read(String json) {
        if (json == null || json.isBlank() || json.length() > MAX_CHARS) return Optional.empty();
        try { return Optional.ofNullable(GSON.fromJson(json, StoryView.class)); }
        catch (RuntimeException invalid) { return Optional.empty(); }
    }

    public static StoryView unavailable() {
        return new StoryView(false, false, false, 0, "Unavailable", "Story journal unavailable",
                "Your saved journal could not be read. Its original record has been retained.",
                "Normal Hunter and dungeon gameplay remains available.", "", "LOCKED", "UNDECIDED",
                "unavailable", List.of(), List.of(), List.of());
    }

    private static void check(String value, int limit) {
        if (value == null || value.length() > limit || value.indexOf('\u00a7') >= 0
                || value.codePoints().anyMatch(c -> Character.isISOControl(c)))
            throw new IllegalArgumentException("Invalid journal text");
    }
}
