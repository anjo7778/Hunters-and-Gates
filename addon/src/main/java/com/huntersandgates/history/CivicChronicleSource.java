package com.huntersandgates.history;

import com.huntersandgates.society.civic.CivicState;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Public civic publication is evidence of a report, not of a second native raid or reward. */
public final class CivicChronicleSource {
    private CivicChronicleSource() {}

    /** Canonical country IDs are stable within the frozen country seed. Names never define identity. */
    public static UUID countryRegion(long countrySeed, int countryId) {
        if (countryId < 0 || countryId >= 32) throw new IllegalArgumentException("Invalid country");
        return named("huntersgates:history:country:v1:" + countrySeed + ":" + countryId);
    }

    public static UUID reportId(UUID nativeReport) {
        return named("huntersgates:history:civic-report:v1:" + Objects.requireNonNull(nativeReport));
    }

    private static UUID named(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));
    }

    /** Never promote a published report to an actual awakening, clear, discovery or tournament result. */
    public static Optional<WorldChronicle.Event> project(CivicState.News source, long countrySeed) {
        Objects.requireNonNull(source);
        WorldChronicle.Kind kind = switch (source.topic()) {
            case REGISTRATION -> WorldChronicle.Kind.REGISTRATION_REPORTED;
            case REASSESSMENT -> WorldChronicle.Kind.REASSESSMENT_REPORTED;
            case RAID_SUCCESS -> WorldChronicle.Kind.OPERATION_SUCCESS_REPORTED;
            case RAID_FAILURE -> WorldChronicle.Kind.OPERATION_FAILURE_REPORTED;
            case RESCUE -> WorldChronicle.Kind.RESCUE_REPORTED;
            case DISCOVERY -> WorldChronicle.Kind.DISCOVERY_REPORTED;
            case RETIREMENT -> WorldChronicle.Kind.RETIREMENT_REPORTED;
            case MEMORIAL -> WorldChronicle.Kind.MEMORIAL_RECORDED;
            case MIGRATION -> WorldChronicle.Kind.MIGRATION_REPORTED;
            case GUILD_LEADERSHIP -> WorldChronicle.Kind.GUILD_LEADERSHIP_REPORTED;
            case COMPETITION -> WorldChronicle.Kind.COMPETITION_REPORTED;
            default -> null; // Legal cases/warrants/council decisions require separate review.
        };
        if (kind == null) return Optional.empty();
        // Do not retain any subject ID, name, free-form detail or private source information
        // in this preliminary archive feed. Later actor linkage needs explicit disclosure rules.
        return Optional.of(new WorldChronicle.Event(reportId(source.id()), source.cycle(),
                countryRegion(countrySeed, source.country()), kind,
                source.verified() ? WorldChronicle.Origin.COMMITTED : WorldChronicle.Origin.RUMOR,
                WorldChronicle.Visibility.PUBLIC, List.of(), List.of()));
    }
}
