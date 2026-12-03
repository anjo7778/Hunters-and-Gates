package com.huntersandgates.society.recognition;

import com.huntersandgates.society.civic.CivicState;
import java.util.Optional;

/** Recognition consumes only the civic ledger's current public projection. It does not calculate fame or strength. */
public final class PublicRecognitionRules {
    public enum Reason { RESCUE, COMPETITION, EXPLORATION, RAIDS }

    private PublicRecognitionRules() {}

    /**
     * The caller obtains this value through CivicState.publicProfile, whose disclosure gate excludes
     * concealed and unregistered identities. Counts are published accomplishments, never private counters.
     * The civic title already supplies its own priority when several accomplishments qualify.
     */
    public static Optional<Reason> reason(CivicState.PublicProfile profile) {
        if (profile == null || profile.id() == null || profile.license() != CivicState.LicenseStatus.ACTIVE
                || profile.title() == null || profile.raids() < 0 || profile.rescues() < 0 || profile.discoveries() < 0)
            return Optional.empty();
        return switch (profile.title()) {
            case "Rescue Vanguard" -> profile.rescues() >= 10 ? Optional.of(Reason.RESCUE) : Optional.empty();
            case "Raid Circuit Champion", "Raid Circuit Winner" -> Optional.of(Reason.COMPETITION);
            case "Verified Explorer" -> profile.discoveries() >= 3 ? Optional.of(Reason.EXPLORATION) : Optional.empty();
            case "Veteran Hunter" -> profile.raids() >= 25 ? Optional.of(Reason.RAIDS) : Optional.empty();
            default -> Optional.empty();
        };
    }
}
