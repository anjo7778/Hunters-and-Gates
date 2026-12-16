package com.huntersandgates.society.gate;

import com.huntersandgates.society.raid.GateRaidRoster;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.raid.OrdinarySGroup;
import com.huntersandgates.society.raid.GateRaidRoster.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Server-side material for one application. A saved digest can detect changes, never grant permission. */
final class GateClearance {
    private GateClearance() {}
    static String requirements(Gate gate) {
        if(gate==null)return "No approved roster for this assessment. Recheck at the Association.";
        String rank=gate.quotaRank+(gate.ordinal()<=Gate.C.ordinal()?"+":"");
        String quota=gate.quota+" "+rank;
        if(gate==Gate.S)return "S Gate · group entry needs at least "+quota+" Hunters, guild coordination and explicit Association approval.";
        return gate+" Gate · "+gate.minimum+" Hunters total, including "+quota+(gate==Gate.A?" or 1 S":"")+".";
    }
    enum Route { LOBBY, INDEPENDENT_HELP, GUILD_HELP, AUTONOMOUS, SOLO }
    enum Approval { SOLO, SPECIAL }
    record Member(Hunter hunter, boolean player, long registered, long evaluated, UUID guild) {
        Member { Objects.requireNonNull(hunter); }
    }

    record Plan(UUID gate, String dimension, Gate assessed, UUID leader, Route route, UUID coordinator,
                String authority, List<Member> members) {
        Plan {
            Objects.requireNonNull(gate);
            Objects.requireNonNull(leader);
            Objects.requireNonNull(assessed);
            Objects.requireNonNull(route);
            if (dimension.isBlank() || authority.isBlank()) throw new IllegalArgumentException("Missing jurisdiction");
            members = members.stream().sorted(Comparator.comparing(m -> m.hunter().id())).toList();
        }
        String identity() {
            try {
                var md = MessageDigest.getInstance("SHA-256");
                add(md,"alpha3/roster/1",gate,dimension,assessed,leader,route,coordinator,authority,members.size());
                for (Member m : members) {
                    var h = m.hunter();
                    add(md,h.id(),h.rank(),m.player,m.registered,m.evaluated,m.guild);
                }
                return HexFormat.of().formatHex(md.digest());
            } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
        }
        private static void add(MessageDigest md, Object... fields) {
            for (var f : fields) {
                var bytes = String.valueOf(f).getBytes(StandardCharsets.UTF_8);
                for (int i=24;i>=0;i-=8) md.update((byte)(bytes.length >>> i));
                md.update(bytes);
            }
        }
    }

    // Trusted, transient decisions from the Association. Never decode these from a client or a saved stamp.
    record Consent(Approval kind, Plan scope, GroupReview group) {
        Consent(Approval kind, Plan scope) { this(kind,scope,null); }
    }
    static String site(GateRightsState.Ownership ownership, GateRightsState.Rule restriction) {
        return "site/" + ownership + "/" + restriction;
    }

    /** Original, separately issued decisions. Re-read the application owner even when the digest matches. */
    record GroupReview(OrdinarySGroup.Records source, UUID order, UUID endorsement) {
        boolean verified(Plan plan) {
            if (source==null || plan.coordinator()==null || order==null || endorsement==null) return false;
            var party=source.currentParty();
            var state=source.civic();
            var command=source.coordination(order);
            if (party==null || state==null || command==null || command.command()==null
                    || !plan.coordinator().equals(command.command().guild())
                    || !plan.leader().equals(party.leader())
                    || !new GateRightsState.GateKey(plan.gate(),plan.dimension()).equals(party.gate())
                    || !site(party.ownership(),state.gateRights().rule(party.gate())).equals(plan.authority())
                    || party.entrants().size()!=plan.members().size()) return false;
            var entrants=new HashMap<UUID,OrdinarySGroup.Entrant>();
            for (var e:party.entrants()) {
                if(e.hunter()==null || entrants.put(e.hunter().id(),e)!=null) return false;
            }
            for (var m:plan.members()) {
                var e=entrants.remove(m.hunter().id());
                var license=state.registration(m.hunter().id());
                if(e==null || !m.hunter().equals(e.hunter()) || !Objects.equals(m.guild(),e.guild())
                        || license==null || license.player()!=m.player()
                        || license.registeredCycle()!=m.registered() || license.evaluatedCycle()!=m.evaluated())
                    return false;
            }
            return entrants.isEmpty() && OrdinarySGroup.review(source,order,endorsement)==OrdinarySGroup.Result.VERIFIED
                    && state==source.civic() && party.equals(source.currentParty()) && command.equals(source.coordination(order));
        }
    }
    record Review(Report roster, List<String> deficiencies, String risk) {
        Review {
            deficiencies = List.copyOf(deficiencies);
            if (risk == null) risk = "Combat readiness is unknown.";
        }
        boolean cleared() { return deficiencies.isEmpty() && risk.isBlank(); }
        String explanation() {
            var messages = new ArrayList<>(deficiencies);
            if (!risk.isBlank()) messages.add("Combat readiness — " + risk);
            return String.join(" ", messages);
        }
    }

    // The native reservation remains provider owned. The stamp only ties a future
    // application to this exact roster. It cannot authorize payment or entry.
    record PartyPreview(String stamp, String feedback) {}
    static PartyPreview preview(Plan plan, int capacity, String access, String risk) {
        if (plan == null || plan.route() != Route.INDEPENDENT_HELP)
            return new PartyPreview(null,"Recheck the Gate assessment and team at the Association.");
        var review = inspect(plan,capacity,access,risk,null,null);
        if (!review.cleared()) return new PartyPreview(null,review.explanation());
        return new PartyPreview(plan.identity(),
                "Party roster checked. Entry still requires current permissions and combat readiness.");
    }

    /** The caller rebuilds every member, access decision and combat check at each boundary.
     * Prior is null only on a new application. An absent stored digest on resume must be passed as "". */
    static Review inspect(Plan plan, int capacity, String accessDenial, String risk,
                          Consent consent, String prior) {
        var members = plan.members();
        var report = GateRaidRoster.inspect(plan.assessed, members.stream().map(Member::hunter).toList());
        var why = new ArrayList<String>();
        if (prior != null && !plan.identity().equals(prior))
            why.add(prior.isBlank() ? "No current roster review. Request fresh clearance."
                    : "The Gate or team changed. Request fresh clearance.");
        if (accessDenial == null || !accessDenial.isBlank())
            why.add(accessDenial == null ? "Gate rights are unavailable." : accessDenial);
        if (members.stream().noneMatch(m -> m.hunter.id().equals(plan.leader)))
            why.add("The applicant must be on this raid.");
        if (members.stream().anyMatch(m -> m.registered < 0 || m.evaluated < m.registered))
            why.add("Recheck the license history.");
        if (!report.issues().isEmpty()) {
            var flags = EnumSet.noneOf(Issue.class);
            report.issues().values().forEach(flags::addAll);
            why.add("Check the roster for " + String.join(", ",flags.stream()
                    .map(i -> i.name().toLowerCase(Locale.ROOT).replace('_',' ')).toList()) + ".");
        }
        boolean approved = consent != null && plan.equals(consent.scope());
        boolean solo = plan.route == Route.SOLO;
        if (solo) {
            if (members.size()!=1 || !approved || consent.kind()!=Approval.SOLO)
                why.add("Solo entry requires a specific Association exception.");
        } else {
            int missing = report.missingHunters();
            if (missing>0) why.add("Need " + missing + " more eligible Hunter" + (missing==1 ? "" : "s")
                    + (plan.assessed==Gate.E ? " (E+)." : "."));
            // Every eligible Hunter already meets the E quota. Do not count the same gap twice.
            if (report.missingRank()>0 && (plan.assessed!=Gate.E || missing!=report.missingRank()))
                why.add("Rank requirement within the team — " + report.missingRank()
                    + " more " + plan.assessed.quotaRank + (plan.assessed.ordinal() <= Gate.C.ordinal()?"+":"")
                    + (report.oneSInstead() ? " or one S." : "."));
        }
        int required = solo ? 1 : report.eligible() + report.minimumAdditions();
        if (capacity < Math.max(members.size(),required))
            why.add("This native route supports " + Math.max(0,capacity) + " places. Choose a larger party route.");
        if (!solo && plan.assessed()==Gate.S && !(approved && consent.kind()==Approval.SPECIAL
                && consent.group()!=null && consent.group().verified(plan)))
            why.add("Current guild coordination and special Association approval for this exact party are required.");
        return new Review(report,why,risk);
    }
}
