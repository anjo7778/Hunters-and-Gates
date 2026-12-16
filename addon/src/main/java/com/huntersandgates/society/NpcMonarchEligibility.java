package com.huntersandgates.society;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import java.util.UUID;

/** Additional vetoes on autonomous candidacy. This never authenticates an owner or grants a title. */
final class NpcMonarchEligibility {
    private NpcMonarchEligibility() {}

    static boolean permitsCareer(UUID id, LifeState life, CivicState civic) {
        if (id == null || id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0
                || life == null || civic == null) return false;
        var person = life.person(id);
        if (person != null && person.dead()) return false;
        var registration = civic.registration(id);
        return civic.memorial(id) == null && (registration == null || !registration.player()
                && registration.status() != CivicState.LicenseStatus.DECEASED);
    }

    /** Veto only. An immutable earned track cannot nominate a replacement or authenticate a title. */
    static boolean conflictsWithGrowth(UUID hunter, NativeGrowthState growth, NativeMonarchState title) {
        if (growth == null) return false;
        if (!growth.hunterId().equals(hunter)) return true;
        if (!growth.bounded()) return false;
        var earned = growth.boundedProgress().monarch();
        return earned.bound() && (title == null || !title.hunterId().equals(hunter)
                || !earned.authenticates(title.monarchId()));
    }

    /** A permissive family policy cannot turn the player-only Judgment into an NPC advancement. */
    static boolean permitsTitle(String rosterId) {
        return rosterId != null && !rosterId.isBlank() && !"judgment".equals(rosterId);
    }
}
