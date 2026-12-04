package com.huntersandgates.story;

import com.google.gson.Gson;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Bounded projection sent only to the player who owns this journal. */
public record StoryView(boolean healthy, boolean started, boolean enabled, long revision,
                        String era, String chapter, String objective, String route, String gate,
                        String offer, String approach, String sceneId, List<Line> dialogue,
                        List<String> journal, List<String> arcs, Quest quest, Stage stage,
                        boolean templeAction, String templeStatus) {
    private static final Gson GSON = new Gson();
    public static final int MAX_CHARS = 60_000;

    public StoryView(boolean healthy, boolean started, boolean enabled, long revision,
                     String era, String chapter, String objective, String route, String gate,
                     String offer, String approach, String sceneId, List<Line> dialogue,
                     List<String> journal, List<String> arcs) {
        this(healthy, started, enabled, revision, era, chapter, objective, route, gate,
                offer, approach, sceneId, dialogue, journal, arcs, Quest.empty(), Stage.empty(), false, "");
    }

    public record Option(String id, String label, String hint, boolean enabled) {
        public Option {
            check(id, 40); check(label, 80); check(hint, 300);
            if (!id.matches("[A-Z_]{1,40}") || label.isBlank())
                throw new IllegalArgumentException("Invalid story option");
        }
    }

    /** A projection of server-owned physical quest state, never a completion request. */
    public record Quest(boolean healthy, boolean started, long revision, String chapterId,
                        String title, String objective, String detail, List<String> goals,
                        List<Option> options, List<String> history, List<String> actors,
                        String sceneId, List<Line> dialogue, boolean active, String phase) {
        public Quest {
            check(chapterId, 96); check(title, 120); check(objective, 1_600); check(detail, 2_400); check(sceneId, 96);
            if (!List.of("NONE", "READY", "ACTIVE", "WITHDRAWN", "CLEARED", "ENDED", "UNAVAILABLE").contains(phase))
                throw new IllegalArgumentException("Invalid quest phase");
            if (revision < 0 || (!started && active)) throw new IllegalArgumentException("Invalid quest projection");
            goals = List.copyOf(goals); options = List.copyOf(options); history = List.copyOf(history);
            actors = List.copyOf(actors); dialogue = List.copyOf(dialogue);
            if (goals.size() > 16 || options.size() > 8 || history.size() > 32 || actors.size() > 8 || dialogue.size() > 12)
                throw new IllegalArgumentException("Quest projection is too large");
            goals.forEach(s -> check(s, 500)); history.forEach(s -> check(s, 500)); actors.forEach(s -> check(s, 300));
            if (options.stream().map(Option::id).distinct().count() != options.size())
                throw new IllegalArgumentException("Duplicate quest action");
        }
        public static Quest empty() {
            return new Quest(true, false, 0, "", "Your campaign", "Begin your own expedition.", "",
                    List.of(), List.of(), List.of(), List.of(), "", List.of(), false, "NONE");
        }
    }

    public record Actor(int entityId, UUID id, String name, double x, double y, double z) {
        public Actor {
            check(name, 80);
            if (id == null || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                    || Math.abs(x) > 30_000_000 || Math.abs(z) > 30_000_000 || Math.abs(y) > 4096)
                throw new IllegalArgumentException("Invalid story actor");
        }
    }

    /** Camera anchors are private observations of actual present entities. */
    public record Stage(boolean permitted, String reason, String dimension, List<Actor> actors) {
        public Stage {
            check(reason, 240); check(dimension, 160); actors = List.copyOf(actors);
            if (actors.size() > 4 || (permitted && dimension.isBlank()))
                throw new IllegalArgumentException("Invalid story stage");
            if (actors.stream().map(Actor::id).distinct().count() != actors.size()
                    || actors.stream().map(Actor::entityId).distinct().count() != actors.size())
                throw new IllegalArgumentException("Ambiguous story actor identity");
        }
        public static Stage empty() { return new Stage(false, "No scene is available.", "", List.of()); }
    }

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
        check(templeStatus, 240);
        if (quest == null || stage == null) throw new IllegalArgumentException("Missing story projection");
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
