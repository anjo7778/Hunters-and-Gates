package com.huntersandgates.history;

import com.huntersandgates.society.civic.CivicCompetitionState;
import com.huntersandgates.society.civic.CivicState;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** A voluntary competition is historical evidence, not an automatic rivalry or victory reward. */
public final class CompetitionChronicleSource {
    private CompetitionChronicleSource() {}

    public static UUID eventId(UUID challengeId) {
        return UUID.nameUUIDFromBytes(("huntersgates:history:completed-civic-challenge:v1:" +
                Objects.requireNonNull(challengeId)).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Match the exact closed native-owned challenge and its verified disclosed
     * civic publication. Open, cancelled, unsupported and concealed challenges
     * never enter this actor-linked public projection.
     */
    public static Optional<WorldChronicle.Event> project(CivicState state, UUID challengeId, long countrySeed) {
        Objects.requireNonNull(state);
        Objects.requireNonNull(challengeId);
        var challenge = state.competitions().challenges().stream()
                .filter(value -> value.id().equals(challengeId)).findFirst().orElse(null);
        if (challenge == null || (challenge.status() != CivicCompetitionState.Status.FINISHED &&
                challenge.status() != CivicCompetitionState.Status.DRAW)) return Optional.empty();
        var first = state.registration(challenge.first());
        var second = state.registration(challenge.second());
        if (first == null || second == null || first.concealed() || second.concealed() ||
                first.status() == CivicState.LicenseStatus.UNREGISTERED ||
                second.status() == CivicState.LicenseStatus.UNREGISTERED) return Optional.empty();

        UUID expectedPublication = CivicState.derived(challenge.id(), "competition_result", challenge.closedCycle());
        UUID expectedSubject = challenge.winner() == null ? challenge.first() : challenge.winner();
        var news = state.news().stream().filter(value -> value.id().equals(expectedPublication))
                .findFirst().orElse(null);
        if (news == null || news.topic() != CivicState.Topic.COMPETITION || !news.verified() ||
                news.anonymous() || news.cycle() != challenge.closedCycle() ||
                news.country() != challenge.country() || !news.subject().equals(expectedSubject))
            return Optional.empty();

        // Keep only the verified fact that these two publicly identified Hunters
        // completed a challenge. Never duplicate the existing competition prize,
        // standings, winner counter, rank or private personal relationship.
        var participants = List.of(challenge.first(), challenge.second()).stream().sorted().toList();
        return Optional.of(new WorldChronicle.Event(eventId(challenge.id()), challenge.closedCycle(),
                CivicChronicleSource.countryRegion(countrySeed, challenge.country()),
                WorldChronicle.Kind.COMPETITION_COMPLETED, WorldChronicle.Origin.COMMITTED,
                WorldChronicle.Visibility.PUBLIC, participants, List.of()));
    }
}
