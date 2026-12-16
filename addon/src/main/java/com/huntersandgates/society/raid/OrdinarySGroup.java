package com.huntersandgates.society.raid;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.GateRightsState.Ownership;
import com.huntersandgates.society.civic.GateRightsState.Rule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.huntersandgates.society.raid.GateRaidRoster.*;

/** Read-only ordinary S checks. Never grant site access, capacity, readiness or a solo exception. */
public final class OrdinarySGroup {
    private OrdinarySGroup() {}

    public enum Result { UNVERIFIED, INELIGIBLE_PARTY, NO_COORDINATION, NO_ASSOCIATION_APPROVAL, VERIFIED }

    /** The reservation owner supplies all current entrants before deduplication, including helpers. */
    public record Entrant(Hunter hunter, UUID guild) {}
    public record Party(GateKey gate, int assessedRank, UUID leader, List<Entrant> entrants, Ownership ownership) {
        public Party { entrants = List.copyOf(entrants); }
    }

    public record Identity(UUID guild, boolean player, int country, long registeredCycle, Rank rank) {}
    public record Binding(GateKey gate, UUID leader, Map<UUID, Identity> members, Ownership ownership, Rule restriction) {
        public Binding { members = Map.copyOf(members); }
    }

    /** The authority identity must change on reassignment, including reappointment of the same deputy. */
    public record Command(UUID guild, UUID principal, UUID operator, UUID mandate, long issued, long expires) {}
    public record Coordination(UUID id, Binding party, Command command, long issued, long expires) {}
    /** Only a dedicated Association S-group decision can endorse this specific coordinated party. */
    public record Approval(UUID id, Coordination endorsed, long issued, long expires) {}

    /**
     * Resolve from the same current world, on the server thread. No caller flags or client snapshots.
     * Return null for missing, revoked, ambiguous or unverified evidence. Party ownership may be null
     * only for a verified public Gate. Use the actual licensed roster and current destination checks.
     * command() requires live native operating authority, including a real mandate for any deputy.
     * approval() must never project a normal site grant, a solo decision or an ordinary guild order.
     */
    public interface Records {
        CivicState civic();
        long currentCycle();
        Party currentParty();
        Coordination coordination(UUID id);
        Command command(UUID guild, UUID operator);
        Approval approval(UUID id);
    }

    /** Snapshot for comparison at reservation and again immediately before occupation. */
    public static Binding bind(CivicState civic, Party party) {
        if (civic == null || party == null || party.gate() == null || party.assessedRank() != 6
                || party.leader() == null) return null;
        var hunters = party.entrants().stream().map(Entrant::hunter).toList();
        if (hunters.contains(null) || !inspect(Gate.S, hunters).rosterMet()) return null;
        var members = new HashMap<UUID, Identity>();
        for (var entrant : party.entrants()) {
            var hunter = entrant.hunter();
            var registration = civic.registration(hunter.id());
            if (registration == null || registration.status() != CivicState.LicenseStatus.ACTIVE
                    || civic.memorial(hunter.id()) != null || Rank.registered(registration.rank()) != hunter.rank())
                return null;
            members.put(hunter.id(), new Identity(entrant.guild(), registration.player(), registration.country(),
                    registration.registeredCycle(), hunter.rank()));
        }
        if (!members.containsKey(party.leader())) return null;
        return new Binding(party.gate(), party.leader(), members, party.ownership(), civic.gateRights().rule(party.gate()));
    }

    private static boolean active(long issued, long expires, long now) {
        return issued >= 0 && issued <= now && now < expires;
    }

    // An external coordinator is not necessarily an entrant. Never ignore a confirmed death
    // while the native operator or leadership projection is catching up.
    private static boolean deceased(CivicState civic, UUID id) {
        var person = civic.registration(id);
        return civic.memorial(id) != null || person != null && person.status() == CivicState.LicenseStatus.DECEASED;
    }

    /** Re-read both owner decisions by their original references. No decision is consumed here. */
    public static Result review(Records records, UUID coordinationId, UUID approvalId) {
        if (records == null) return Result.UNVERIFIED;
        var civic = records.civic();
        long now = records.currentCycle();
        var party = records.currentParty();
        if (civic == null || now < 0 || party == null) return Result.UNVERIFIED;
        var binding = bind(civic, party);
        if (binding == null) return Result.INELIGIBLE_PARTY;

        var order = coordinationId == null ? null : records.coordination(coordinationId);
        if (order == null || !coordinationId.equals(order.id()) || !binding.equals(order.party())
                || !active(order.issued(), order.expires(), now)
                || binding.members().values().stream().anyMatch(m -> m.registeredCycle() > order.issued())
                || binding.restriction() != null && binding.restriction().issuedCycle() > order.issued())
            return Result.NO_COORDINATION;
        var command = order.command();
        if (command == null || command.guild() == null || command.principal() == null || command.operator() == null
                || command.mandate() == null || command.issued() > order.issued()
                || !active(command.issued(), command.expires(), now)
                || deceased(civic, command.principal()) || deceased(civic, command.operator())
                || !command.equals(records.command(command.guild(), command.operator())))
            return Result.NO_COORDINATION;

        if (approvalId == null || approvalId.equals(coordinationId)) return Result.NO_ASSOCIATION_APPROVAL;
        var approval = records.approval(approvalId);
        if (approval == null || !approvalId.equals(approval.id()) || !order.equals(approval.endorsed())
                || approval.issued() < order.issued() || !active(approval.issued(), approval.expires(), now))
            return Result.NO_ASSOCIATION_APPROVAL;
        return Result.VERIFIED;
    }
}
