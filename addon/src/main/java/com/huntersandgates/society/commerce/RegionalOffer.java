package com.huntersandgates.society.commerce;

import com.huntersandgates.society.commerce.OrganizationsState.Branch;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/** Read-only projection of one native offer. The office stores only its existing reference and issue date. */
record RegionalOffer(UUID id, UUID guild, UUID hunter, long created, long expires, boolean open, boolean deceased) {
    RegionalOffer(UUID id, UUID guild, UUID hunter, long created, long expires, boolean open) {
        this(id, guild, hunter, created, expires, open, false);
    }

    record Competition(boolean blockedByAlly, List<UUID> rivals) {}
    private static final Competition UNCONTESTED = new Competition(false, List.of());
    private static final int MAX_RIVALS = 4;

    // The saved funded bit describes the last office day. Only quotes still permitted
    // at bid time can block an ally or occupy one of the four contest slots.
    static Competition competition(List<RegionalOffer> quotes, Predicate<RegionalOffer> permitted, Predicate<UUID> allied) {
        if (quotes.isEmpty()) return UNCONTESTED;
        var rivals = new ArrayList<UUID>(MAX_RIVALS);
        for (var quote : quotes) {
            if (rivals.contains(quote.guild) || !permitted.test(quote)) continue;
            if (allied.test(quote.guild)) return new Competition(true, List.of());
            rivals.add(quote.guild);
            if (rivals.size() == MAX_RIVALS) break;
        }
        return new Competition(false, List.copyOf(rivals));
    }

    boolean belongsTo(UUID issuer, Branch office) {
        return id != null && id.equals(office.offerId()) && guild != null && guild.equals(issuer)
                && created == office.lastOfferCycle && created >= office.openedCycle;
    }

    boolean canConsider(UUID issuer, Branch office, UUID candidate, UUID allegiance,
                        boolean onRoster, long cycle, long current) {
        return open && !deceased && office.funded() && belongsTo(issuer, office) && hunter != null && hunter.equals(candidate)
                && allegiance == null && !onRoster && current >= 0 && cycle >= created && cycle >= current && cycle <= expires;
    }

    // The native contract manager can sign a recruit after both offices have run for the day.
    // A budget read must release the losing quote even before the office next withdraws it.
    GuildFiscalRecovery.OpenOffer commitment(UUID issuer, Branch office, UUID candidate, UUID allegiance,
                                             boolean onRoster, long cycle, long signingBonus, long salary) {
        if (!open || !belongsTo(issuer, office) || shouldWithdraw(issuer, office, candidate, allegiance, onRoster, cycle))
            return null;
        return new GuildFiscalRecovery.OpenOffer(id, expires, signingBonus, salary);
    }

    // Losing availability temporarily is not a change of allegiance. Leave those decisions to the native manager.
    boolean shouldWithdraw(UUID issuer, Branch office, UUID candidate, UUID allegiance,
                           boolean onRoster, long cycle) {
        if (!open || !belongsTo(issuer, office) || cycle < created) return false;
        return deceased || cycle > expires || hunter != null && hunter.equals(candidate) && (allegiance != null || onRoster);
    }
}
