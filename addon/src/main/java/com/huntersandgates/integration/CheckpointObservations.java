package com.huntersandgates.integration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;

/** Fixed owner paths only. Does not open, decode, restore or initialize a save. */
public final class CheckpointObservations {
    private CheckpointObservations() {}
    public enum Presence { ABSENT, REGULAR_FILE, UNEXPECTED_PATH, UNKNOWN }
    public record Checkpoint(String owner, String name, Presence primary, Presence recovery) {
        public boolean recoveryOnly() { return primary == Presence.ABSENT && recovery != Presence.ABSENT; }
        public boolean uncertain() {
            return primary == Presence.UNKNOWN || recovery == Presence.UNKNOWN
                    || primary == Presence.UNEXPECTED_PATH || recovery == Presence.UNEXPECTED_PATH;
        }
    }
    private static final List<List<String>> OWNERS = List.of(
            List.of("Countries", "huntersgates_countries"),
            List.of("Physical cities", "huntersgates_physical_cities"),
            List.of("Native city binding", "huntersgates_city_provider"),
            List.of("Infrastructure", "huntersgates_infrastructure"),
            List.of("Road graph", "huntersgates_road_network"),
            List.of("Road construction", "huntersgates_road_construction"),
            List.of("Rail infrastructure", "huntersgates_rail_infrastructure"),
            List.of("Waterway survey", "huntersgates_waterway_survey"),
            List.of("Modern world", "huntersgates_modern_world"),
            List.of("Modern generation quarantine", "huntersgates_modern_generation_quarantine"),
            List.of("City generation quarantine", "huntersgates_city_generation_quarantine"),
            List.of("City structure oracle", "huntersgates_city_structure_oracle"),
            List.of("Monster society", "huntersgates_monster_society"),
            List.of("Destruction", "huntersgates_destruction"),
            List.of("World powers", "huntersgates_world_powers"),
            List.of("Tournaments", "huntersgates_tournaments"),
            List.of("Living Time", "huntersgates_living_time"),
            List.of("Public currency", "huntersgates_world_credits"),
            List.of("Food economy", "huntersgates_food_economy"));

    public static List<Checkpoint> inspect(Path dataDirectory) {
        return OWNERS.stream().map(owner -> new Checkpoint(owner.get(0), owner.get(1),
                presence(dataDirectory.resolve(owner.get(1) + ".dat")),
                presence(dataDirectory.resolve(owner.get(1) + ".dat_old")))).toList();
    }
    private static Presence presence(Path path) {
        try {
            var attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            return attributes.isRegularFile() ? Presence.REGULAR_FILE : Presence.UNEXPECTED_PATH;
        } catch (NoSuchFileException absent) {
            return Presence.ABSENT;
        } catch (IOException | SecurityException unknown) {
            return Presence.UNKNOWN;
        }
    }
}
