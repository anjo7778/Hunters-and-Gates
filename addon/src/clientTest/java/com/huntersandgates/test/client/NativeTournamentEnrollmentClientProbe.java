package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.entity.HunterEntity;

/** An existing native volunteer enters the existing UI-created event only through its real client review. */
public final class NativeTournamentEnrollmentClientProbe {
    private static WorldMoneyClientWitness money;
    public static final String ACTION = "tournament_enroll_selected", LABEL = "Review NPC entry";
    private static final Map<String, Object> evidence = new LinkedHashMap<>();
    private static UUID eventId, hunterId, actorId, playerId;
    private static String playerName;
    private static SocietyHunterProfile profile, savedProfile;
    private static TournamentState beforeState, savedState;
    private static TournamentState.Event beforeEvent, enrolledEvent, savedEvent;
    private static NativeFacts beforeNative;
    private static Presence previousPresence;
    private static long beforeRevision, beforeWallet;
    private static SocietyView.Row candidateRow, receiptRow;
    private static boolean candidateOwner, receiptOwner;

    private NativeTournamentEnrollmentClientProbe() {}
    public static String target() { return eventId + "/" + hunterId; }
    public static String eventId() { return eventId.toString(); }
    public static String hunterName() { return beforeNative.name(); }
    public static Map<String, Object> evidence() { return Map.copyOf(evidence); }

    public static void prepare(ServerPlayer player) {
        money = new WorldMoneyClientWitness(player, evidence);
        require(profile == null && CountryServer.canEdit(player), "NPC entry fixture requires the actual owner and one preparation");
        eventId = NativeTournamentClientProbe.eventId(); playerId = player.getUUID(); playerName = player.getGameProfile().getName();
        beforeState = TournamentService.data(player.server).state(); beforeEvent = beforeState.event(eventId);
        require(beforeEvent != null && beforeEvent.status() == TournamentState.Status.ENROLLMENT
                        && beforeEvent.entrants().size() == 1 && beforeEvent.entrant(playerId) != null,
                "NPC entry must extend the same actual event after the real player entry");
        var data = HunterSocietySavedData.get(player.server.overworld());
        var volunteers = data.allHunterProfiles().stream().filter(p -> volunteer(player, p))
                .sorted(Comparator.comparingInt((SocietyHunterProfile p) ->
                        ((NativeGrowthCarrier) (Object) p).hg$getGrowth().growth().currentRank().ordinal())
                        .thenComparing(p -> p.hunterId)).toList();
        require(!volunteers.isEmpty(), "The existing native population has no disclosed, willing local volunteer");
        // Use the pinned native materialization operation. Do not make a busy,
        // injured, unwilling or concealed person eligible for this walkthrough.
        for (var volunteer : volunteers) {
            var presence = Presence.of(volunteer);
            var nativeBefore = NativeFacts.of(player, volunteer);
            var result = HunterPresenceManager.materializeNearPlayer(player, volunteer);
            var entity = volunteer.presenceEntityId == null ? null : player.serverLevel().getEntity(volunteer.presenceEntityId);
            if (result.success() && entity instanceof HunterEntity hunter
                    && HunterPresenceManager.profileFor(data, hunter) == volunteer
                    && TournamentSuppression.equipmentIssue(hunter, beforeEvent.rules().cap()).isEmpty()) {
                require(nativeBefore.equals(NativeFacts.of(player, volunteer)), "Native materialization changed volunteer eligibility or progression");
                profile = volunteer; previousPresence = presence; beforeNative = nativeBefore;
                hunterId = volunteer.hunterId; actorId = hunter.getUUID();
                hunter.setNoAi(true); hunter.setTarget(null); hunter.getNavigation().stop();
                break;
            }
            HunterPresenceManager.clearProfile(player.server, volunteer); presence.restore(volunteer); data.setDirty();
            require(nativeBefore.equals(NativeFacts.of(player, volunteer)), "An unsuitable materialization changed the existing native profile");
        }
        require(profile != null, "No willing local volunteer has a native loadout admitted by this event");
        beforeRevision = beforeState.revision(); beforeWallet = money.balance(player);
        require(beforeState.event(eventId).equals(beforeEvent), "Preparing a physical volunteer must not enroll anyone");
        evidence.put("fixture", "An existing naturally willing and disclosed local native Hunter, materialized through the pinned native presence API without changing eligibility, enters the same UI-created event through its authenticated review.");
        evidence.put("event_uuid", eventId.toString()); evidence.put("hunter_uuid", hunterId.toString());
        evidence.put("actor_uuid", actorId.toString()); evidence.put("player_uuid", playerId.toString());
        evidence.put("selected_target", target()); evidence.put("selected_action", ACTION); evidence.put("selected_label", LABEL);
        evidence.put("native_name", beforeNative.name()); evidence.put("country", beforeNative.registration().country());
        evidence.put("registered_rank", beforeNative.registration().rank()); evidence.put("true_rank", beforeNative.trueRank());
        evidence.put("ambition", beforeNative.ambition()); evidence.put("discipline", beforeNative.discipline());
        evidence.put("revision_before", beforeRevision); evidence.put("entrants_before", beforeEvent.entrants().size());
        evidence.put("wallet_before", beforeWallet); evidence.put("native_gold_before", beforeNative.gold());
        evidence.put("native_xp_before", beforeNative.xp()); evidence.put("native_level_before", beforeNative.level());
        evidence.put("prize_before", beforeEvent.prizePool()); evidence.put("matches_before", beforeEvent.matches().size());
    }

    private static boolean volunteer(ServerPlayer player, SocietyHunterProfile person) {
        if (person == null || person.canonical || person.status != HunterLifeStatus.ACTIVE || person.retirementRequested
                || person.injuryDaysRemaining > 0 || !person.isAvailable() || !person.isOperationallyIdle()
                || person.ambition < 50 || person.discipline < 40 || person.presenceAnchored || person.presenceEntityId != null
                || !HunterPresenceManager.canMaterialize(person) || TournamentService.reserved(person.hunterId)) return false;
        var growth = (NativeGrowthCarrier) (Object) person;
        var registration = SocietyServices.state(player.server).civic().registration(person.hunterId);
        return growth.hg$getGrowth() != null && growth.hg$getQuarantinedGrowth() == null && registration != null
                && registration.status() == CivicState.LicenseStatus.ACTIVE && !registration.concealed()
                && registration.country() == beforeEvent.rules().country();
    }

    public static boolean ready(ServerPlayer player) {
        require(profile != null && NativeFacts.of(player, profile).equals(beforeNative), "Volunteer eligibility changed before the actual candidate reply");
        var actor = player.serverLevel().getEntity(actorId);
        require(actor instanceof HunterEntity hunter && hunter.isAlive()
                        && HunterPresenceManager.profileFor(HunterSocietySavedData.get(player.server.overworld()), hunter) == profile,
                "The selected candidate must remain the actual loaded native actor");
        return TournamentService.rows(player).stream().anyMatch(row -> row.id().equals(target())
                && row.actions().stream().anyMatch(action -> action.verb().equals(ACTION)));
    }

    public static void receivedCandidate(SocietyView.Snapshot snapshot) {
        require(snapshot.canEdit(), "Only the actual owner may receive the organizer candidate");
        var row = snapshot.rows().stream().filter(value -> value.id().equals(target())).findFirst().orElseThrow();
        require(row.title().equals("NPC entry · " + beforeNative.name()) && row.actions().size() == 1
                        && row.actions().getFirst().verb().equals(ACTION) && row.actions().getFirst().label().equals(LABEL)
                        && row.lines().contains("Registered rank: " + beforeNative.registration().rank()
                            + " · Event ceiling: " + beforeEvent.rules().cap()),
                "The actual candidate reply must identify the selected disclosed Hunter with its registered rank and review action");
        candidateRow = row; candidateOwner = snapshot.canEdit(); evidence.put("candidate_received", true);
    }

    public static void reviewed(ServerPlayer player) { unchanged(player); evidence.put("review_read_only", true); }
    public static void cancelled(ServerPlayer player) { unchanged(player); evidence.put("cancel_read_only", true); }
    private static void unchanged(ServerPlayer player) {
        require(beforeState == TournamentService.data(player.server).state() && beforeState.revision() == beforeRevision
                        && beforeState.event(eventId).equals(beforeEvent) && !TournamentService.reserved(hunterId)
                        && money.balance(player) == beforeWallet && NativeFacts.of(player, profile).equals(beforeNative),
                "Review and cancellation must leave native eligibility, progression, wallets, reservations and the exact event unchanged");
    }

    public static void applied(ServerPlayer player) {
        var state = TournamentService.data(player.server).state(); var event = state.event(eventId);
        var entrant = event == null ? null : event.entrant(hunterId);
        require(entrant != null && !entrant.player() && entrant.name().equals(beforeNative.name())
                        && entrant.country() == beforeNative.registration().country()
                        && entrant.trueRank().name().equals(beforeNative.trueRank())
                        && entrant.registeredRank().name().equals(beforeNative.registration().rank())
                        && java.util.Objects.equals(entrant.guild(), profile.slrGuildId) && entrant.registered(),
                "The authenticated client packet must enroll exactly the selected actual native identity and ranks");
        var expected = new ArrayList<>(beforeEvent.entrants()); expected.add(entrant);
        require(state == beforeState && state.revision() == beforeRevision + 1
                        && event.equals(withEntrants(beforeEvent, expected)) && TournamentService.reserved(hunterId)
                        && money.balance(player) == beforeWallet && NativeFacts.of(player, profile).equals(beforeNative),
                "NPC entry may add only one entrant; it must not draw bouts, award prizes, or change native power and money");
        enrolledEvent = event;
        evidence.put("enroll_packet", true); evidence.put("revision_after", state.revision());
        evidence.put("entrants_after", event.entrants().size()); evidence.put("wallet_after", money.balance(player));
        evidence.put("native_gold_after", profile.marketGold); evidence.put("native_xp_after", profile.xp);
        evidence.put("native_level_after", profile.level); evidence.put("prize_after", event.prizePool());
        evidence.put("matches_after", event.matches().size());
    }

    public static void receivedReceipt(SocietyView.Snapshot snapshot) {
        var row = snapshot.rows().stream().filter(value -> value.id().equals(eventId())).findFirst().orElseThrow();
        require(snapshot.canEdit() && row.card() instanceof SocietyView.Bracket bracket
                        && bracket.status() == SocietyView.BracketStatus.ENROLLMENT && bracket.rounds() == 0
                        && bracket.entrants().equals(List.of(playerName, beforeNative.name())),
                "The actual public receipt must show only the entered player and selected NPC, with no invented bracket");
        receiptRow = row; receiptOwner = snapshot.canEdit(); evidence.put("receipt_received", true);
    }

    public static Map<String, Object> candidateFrame() {
        require(candidateRow != null, "Candidate capture requires the actual received row");
        var frame = frame(candidateRow, candidateOwner); frame.put("registered_rank", beforeNative.registration().rank());
        frame.put("public_name", candidateRow.title().substring("NPC entry · ".length())); return frame;
    }
    public static Map<String, Object> receiptFrame() {
        require(receiptRow != null && receiptRow.card() instanceof SocietyView.Bracket, "Receipt capture requires the actual event card");
        var bracket = (SocietyView.Bracket) receiptRow.card(); var frame = frame(receiptRow, receiptOwner);
        frame.put("entrant_names", bracket.entrants()); frame.put("entrant_count", bracket.entrants().size());
        frame.put("rounds", bracket.rounds()); return frame;
    }
    private static LinkedHashMap<String, Object> frame(SocietyView.Row row, boolean owner) {
        var ids = candidateRow.id().split("/", -1);
        require(ids.length == 2 && ids[0].equals(eventId()) && ids[1].equals(hunterId.toString()), "Received candidate identities changed");
        var frame = new LinkedHashMap<String, Object>();
        frame.put("tournament_event", ids[0]); frame.put("tournament_hunter", ids[1]); frame.put("tournament_actor", actorId.toString());
        frame.put("selected_target", candidateRow.id()); frame.put("selected_action", candidateRow.actions().getFirst().verb());
        frame.put("selected_label", candidateRow.actions().getFirst().label()); frame.put("selected_record", row.id());
        frame.put("owner_authorized", owner); return frame;
    }

    public static void playerWithdrawn(ServerPlayer player) {
        var event = TournamentService.data(player.server).state().event(eventId);
        require(event != null && event.equals(withEntrants(enrolledEvent, List.of(enrolledEvent.entrant(hunterId))))
                        && event.entrant(playerId) == null && TournamentService.reserved(hunterId),
                "The original player withdrawal must preserve exactly the one selected native NPC entry");
        evidence.put("player_withdrawal_preserved_npc", true);
        HunterPresenceManager.clearProfile(player.server, profile); previousPresence.restore(profile);
        HunterSocietySavedData.get(player.server.overworld()).setDirty();
        require(previousPresence.equals(Presence.of(profile)) && NativeFacts.of(player, profile).equals(beforeNative),
                "The temporary physical presence must be restored without changing the enrolled native person");
        evidence.put("presence_restored", true);
    }

    public static void beforeSave(ServerPlayer player) {
        require(Boolean.TRUE.equals(evidence.get("player_withdrawal_preserved_npc"))
                        && Boolean.TRUE.equals(evidence.get("presence_restored")), "Complete the rendered enrollment and ordinary player withdrawal before save");
        savedState = TournamentService.data(player.server).state(); savedEvent = savedState.event(eventId);
        savedProfile = HunterSocietySavedData.get(player.server.overworld()).getHunterProfile(hunterId);
        require(savedEvent.equals(withEntrants(enrolledEvent, List.of(enrolledEvent.entrant(hunterId))))
                        && savedProfile == profile, "The real event must still retain only the selected NPC before disconnect");
    }

    public static void afterReconnect(ServerPlayer player) {
        money.afterRejoin(player);
        var state = TournamentService.data(player.server).state(); var event = state.event(eventId);
        var restored = HunterSocietySavedData.get(player.server.overworld()).getHunterProfile(hunterId);
        require(savedState != null && state != savedState && restored != null && restored != savedProfile
                        && event != null && event.equals(savedEvent) && event.entrants().size() == 1
                        && event.entrant(hunterId) != null && event.entrant(playerId) == null
                        && event.status() == TournamentState.Status.ENROLLMENT && TournamentService.reserved(hunterId),
                "Actual world reload must restore the same native entrant and untouched event from new saved-data objects");
        evidence.put("save_rejoin_verified", true); evidence.put("rejoined_entrant_count", event.entrants().size());
        evidence.put("rejoined_status", event.status().name());
    }

    private static TournamentState.Event withEntrants(TournamentState.Event event, List<TournamentState.Entrant> entrants) {
        return new TournamentState.Event(event.id(), event.name(), event.rules(), event.arena(), event.createdCycle(), event.season(),
                event.seed(), event.status(), entrants, event.matches(), event.champion(), event.prizePool(), event.sponsor(),
                event.prizeClaimed(), event.refundClaimed(), event.startedTick(), event.closedTick());
    }
    private record NativeFacts(String name, String nativeRank, String trueRank, int level, long xp, long gold,
                               int ambition, int discipline, UUID guild, HunterLifeStatus status, HunterOperationalState operation,
                               int injuryDays, boolean retirement, Object growth, CivicState.Registration registration) {
        static NativeFacts of(ServerPlayer player, SocietyHunterProfile profile) {
            var growth = ((NativeGrowthCarrier) (Object) profile).hg$getGrowth();
            return new NativeFacts(profile.name, profile.rank, growth.growth().currentRank().name(), profile.level, profile.xp,
                    profile.marketGold, profile.ambition, profile.discipline, profile.slrGuildId, profile.status, profile.operationalState,
                    profile.injuryDaysRemaining, profile.retirementRequested, growth,
                    SocietyServices.state(player.server).civic().registration(profile.hunterId));
        }
    }
    private record Presence(boolean anchored, UUID entity, double x, double y, double z, float yaw, long lastSeen,
                            boolean ambient, UUID group, long expires) {
        static Presence of(SocietyHunterProfile p) { return new Presence(p.presenceAnchored, p.presenceEntityId, p.presenceX,
                p.presenceY, p.presenceZ, p.presenceYaw, p.presenceLastSeenTick, p.presenceAmbient, p.presenceGroupId, p.presenceExpiresTick); }
        void restore(SocietyHunterProfile p) {
            p.presenceAnchored = anchored; p.presenceEntityId = entity; p.presenceX = x; p.presenceY = y; p.presenceZ = z;
            p.presenceYaw = yaw; p.presenceLastSeenTick = lastSeen; p.presenceAmbient = ambient;
            p.presenceGroupId = group; p.presenceExpiresTick = expires;
        }
    }
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalStateException(message); }
}
