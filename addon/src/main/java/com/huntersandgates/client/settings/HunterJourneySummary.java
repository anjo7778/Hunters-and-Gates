package com.huntersandgates.client.settings;

import com.huntersandgates.navigation.GateNavigation;

/** Player-facing next steps derived from the existing server-owned assignment projection. */
final class HunterJourneySummary {
    enum Continuation { OPERATIONS, WORLD, CAREER }
    record Summary(String title, String detail, Continuation continuation) {}

    private HunterJourneySummary() {}

    static Summary of(boolean fresh, GateNavigation.View view) {
        if (!fresh) return new Summary("Waiting for assignment update",
                "Your current registration will appear when the connection updates. You can still open Operations or your career records.",
                Continuation.OPERATIONS);
        return switch (view.status()) {
            case NONE -> new Summary("No Gate registered",
                    "Open Operations / Raids, review the available Gates and register the one you intend to clear.",
                    Continuation.OPERATIONS);
            case REGISTERED -> new Summary("Registered · travel to the Gate",
                    "Reach the entrance and interact with the Gate to check your entry requirements, team readiness and available entry options.",
                    Continuation.WORLD);
            case LAST_KNOWN -> new Summary("Last known Gate location",
                    "This Gate cannot currently be confirmed. Check its last known entrance or review your selection in Operations / Raids.",
                    Continuation.WORLD);
            case PREPARING -> new Summary("Preparing for entry",
                    "Your accepted entry is being prepared. Return to the world and wait for the Gate to admit you.",
                    Continuation.WORLD);
            case ENTERED -> new Summary("Inside the dungeon",
                    "Complete the dungeon objective and use its return route. Entrance directions stay hidden during the raid.",
                    Continuation.WORLD);
            case CLEARED -> new Summary("Gate cleared",
                    "Open Career record to review your recorded progress, then Operations / Raids to choose another Gate.",
                    Continuation.CAREER);
            case UNAVAILABLE -> new Summary("Gate location unavailable",
                    "The registered entrance is no longer confirmed. Open Operations / Raids to review the selection or register another Gate.",
                    Continuation.OPERATIONS);
        };
    }

    static String dimensionName(String dimension) {
        return switch (dimension) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "The End";
            default -> dimension;
        };
    }
}
