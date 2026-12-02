package com.huntersandgates.history;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import static com.huntersandgates.history.HistoryArchiveView.*;

/** Never transmits the internal chronicle, actor IDs, cause IDs or private source text. */
public final class HistoryArchiveProjection {
    private HistoryArchiveProjection() {}

    public static View page(WorldChronicle history, Map<UUID, String> countryNames,
                            Query query, boolean sourceIncomplete) {
        Objects.requireNonNull(history);
        Objects.requireNonNull(countryNames);
        var rows = new ArrayList<Row>();
        // Use the append order for a stable public-only page ceiling. Never count
        // private events in the client-facing ceiling, total, or page size.
        for (var event : history.snapshot().events()) {
            if (event.visibility() != WorldChronicle.Visibility.PUBLIC) continue;
            var provenance = switch (event.origin()) {
                case BACKSTORY -> Provenance.BACKSTORY;
                case RUMOR -> Provenance.UNVERIFIED;
                case COMMITTED -> isObservation(event.kind()) ? Provenance.OBSERVED : Provenance.RECORDED;
            };
            String title = event.kind().name().toLowerCase(Locale.ROOT).replace('_', ' ');
            title = Character.toUpperCase(title.charAt(0)) + title.substring(1);
            rows.add(new Row(event.cycle(), group(event), provenance,
                    countryNames.getOrDefault(event.region(), "Region unavailable"), title));
        }
        return HistoryArchiveView.select(rows, query, sourceIncomplete ||
                history.captureGap().count() > 0 || history.archivedCount() == WorldChronicle.MAX_EVENTS);
    }

    private static boolean isObservation(WorldChronicle.Kind kind) {
        return switch (kind) {
            case MONSTER_INCIDENT_OBSERVED, MONSTER_RESPONDERS_RECORDED,
                 MONSTER_INFESTATION_OBSERVED, MONSTER_EVACUATION_OBSERVED, MONSTER_DISASTER_OBSERVED,
                 MONSTER_CONTAINMENT_OBSERVED, MONSTER_RECLAMATION_OBSERVED,
                 MONSTER_RECOVERY_OBSERVED, MONSTER_RESOLUTION_OBSERVED,
                 GUILD_FUNCTIONAL_OBSERVED, ASSOCIATION_STAFFED_OBSERVED, ACADEMY_STAFFED_OBSERVED,
                 MARKET_TRADE_OBSERVED, GUILD_COOPERATION_OBSERVED, GUILD_CONTEST_OBSERVED,
                 CITY_EVACUATION_OBSERVED, CITY_RESPONSE_OBSERVED, CITY_RECOVERY_OBSERVED, CITY_CLOSED_OBSERVED,
                 CITY_REPAIR_NEEDED -> true;
            default -> false;
        };
    }

    private static Group group(WorldChronicle.Event event) {
        if (event.origin() == WorldChronicle.Origin.BACKSTORY) return Group.CONTEXT;
        if (isObservation(event.kind()) && event.kind().name().startsWith("MONSTER_")) return Group.CRISES;
        if (event.kind().name().startsWith("CITY_") && event.kind()!=WorldChronicle.Kind.CITY_MEMORIAL_INSTALLED)
            return Group.CRISES;
        return switch (event.kind()) {
            case AWAKENING, RANK_ASSESSMENT, LEGEND_RECOGNIZED, TOURNAMENT_RESULT,
                 HUNTER_ACHIEVEMENT, HUNTER_RETIRED, HUNTER_DECEASED,
                 HUNTER_RAID_CLEAR, HUNTER_RESCUE, HUNTER_DISCOVERY,
                 PROFESSIONAL_SUCCESSION, REASSESSMENT_REPORTED, RETIREMENT_REPORTED,
                 MEMORIAL_RECORDED, HUNTER_MEMORIAL_INSTALLED, COMPETITION_COMPLETED, COMPETITION_REPORTED -> Group.HUNTERS;
            case ALLIANCE, RIVALRY, RELATION_NEUTRAL, CONFLICT_STARTED, CONFLICT_ENDED,
                 DIPLOMACY_COOPERATIVE, DIPLOMACY_CLOSED, DIPLOMACY_NEUTRAL,
                 GUILD_COOPERATION_OBSERVED, GUILD_CONTEST_OBSERVED -> Group.DIPLOMACY;
            case RAID_FAILED, GATE_DISASTER, CRISIS_RECOVERED, MONSTER_THREAT,
                 MONSTER_CONFLICT, MONSTER_RECOVERY, INVESTIGATION_OPENED, RESPONSE_STARTED,
                 RECOVERY_STARTED, OPERATION_FAILURE_REPORTED, RESCUE_REPORTED -> Group.CRISES;
            default -> Group.SOCIETY;
        };
    }
}
