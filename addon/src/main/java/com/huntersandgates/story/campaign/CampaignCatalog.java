package com.huntersandgates.story.campaign;

import java.util.List;
import java.util.Objects;
import static com.huntersandgates.story.campaign.CampaignState.*;

/** Original dialogue and arc specifications. A catalogue entry is not a completed gameplay integration. */
public final class CampaignCatalog {
    public enum Delivery { NATIVE_OBSERVATION, AUTHORED_PENDING_INTEGRATION }
    public record Arc(String id, String title, String premise, List<String> entryConditions,
                      List<String> decisions, List<String> consequences, List<String> nativeEvidence,
                      Delivery delivery) {
        public Arc {
            Objects.requireNonNull(id); Objects.requireNonNull(title); Objects.requireNonNull(premise);
            Objects.requireNonNull(delivery);
            entryConditions = List.copyOf(entryConditions); decisions = List.copyOf(decisions);
            consequences = List.copyOf(consequences); nativeEvidence = List.copyOf(nativeEvidence);
        }
    }
    public record Line(String id, String speaker, String voiceProfileId, String text) {
        public Line {
            Objects.requireNonNull(id); Objects.requireNonNull(speaker);
            Objects.requireNonNull(voiceProfileId); Objects.requireNonNull(text);
            if (id.length() > 80 || speaker.length() > 80 || voiceProfileId.length() > 80 || text.length() > 320)
                throw new IllegalArgumentException("Campaign line exceeds its presentation budget");
        }
    }
    public record Scene(String id, String title, List<Line> lines) {
        public Scene {
            Objects.requireNonNull(id); Objects.requireNonNull(title); lines = List.copyOf(lines);
            if (lines.isEmpty() || lines.size() > 8 || lines.stream().map(Line::id).distinct().count() != lines.size())
                throw new IllegalArgumentException("Invalid campaign scene");
        }
    }
    private CampaignCatalog() {}

    public static List<Arc> arcs() { return ARCS; }

    public static Scene introduction(String eraId) {
        if (eraId == null || (!eraId.isEmpty() && !knownEra(eraId)))
            throw new IllegalArgumentException("Unknown starting era");
        return switch (eraId) {
            case "FIRST_AWAKENING" -> scene("first_awakening_intro", "When the Gates first opened",
                    "The streets still carry the morning traffic. Beyond them, something has opened that no map can explain.",
                    "There are no veteran raid teams to follow. The first awakened people must learn how to survive together.",
                    "Your own awakening is a beginning. What waits beyond an ordinary Gate may change the course you choose.");
            case "DEVELOPING" -> scene("developing_intro", "A profession without a past",
                    "Small Hunter groups are becoming guilds. Their rules are new, and their promises are still being tested.",
                    "Some seek safety in numbers. Others chase the discoveries that will give their name a future.",
                    "You enter this changing world with your own power and your own decisions to make.");
            case "ESTABLISHED" -> scene("established_intro", "Another name on the roster",
                    "The city knows how to live beside the Gates. Hunters register, teams assemble, and another raid leaves at dawn.",
                    "Experience has brought order. It has not answered every question about what lies beyond.",
                    "For now, you are one Hunter among many. Your story begins with the next choice you make.");
            case "VETERAN" -> scene("veteran_intro", "In the shadow of old victories",
                    "The city remembers Hunters you never met. Their names survive in records, stories, and the places they protected.",
                    "A long history can teach you where to look. It cannot tell you what an unopened Gate contains.",
                    "You inherit no one's victories. The life you build here will leave a record of its own.");
            default -> scene("unrecorded_intro", "Your own record",
                    "Every Hunter arrives with a different past. Your journal begins with the path in front of you.",
                    "Learn your power, prepare for real expeditions, and pay attention when the familiar changes.",
                    "An invitation can wait. The choice you make inside a trial may carry a lasting consequence.");
        };
    }

    public static Scene currentScene(CampaignState state) {
        Objects.requireNonNull(state);
        if (!state.started()) return introduction(state.eraId());
        if (!state.enabled()) return scene("journal_paused", "A quiet page",
                "Your journal is paused. Resume it whenever you want to follow this thread again.");
        if (state.has(Milestone.RETURN_TEMPLE_CLEARED)) return scene("return_confirmed", "What remains after the Architect",
                "The return trial is recorded as cleared. The answer you sought has opened another question.",
                "Your power still belongs to the path you have actually earned. The world beyond this temple has not stopped moving.");
        if (state.has(Milestone.RETURN_TEMPLE_ENTERED)) return scene("return_entered", "The return",
                "Your journal records the later temple trial. It is separate from the choice that first gave you the System.",
                "Check your current route status before continuing. This record keeps the places you have reached, even after you leave.");
        if (state.has(Milestone.NATIVE_SYSTEM_OBSERVED)) return new Scene("system_confirmed", "A private horizon", List.of(
                new Line("system_confirmed_presence", "System", "system", "System access recorded."),
                line("system_confirmed_path", "Your awakened power remains your own. The System has opened another path beside it."),
                line("system_confirmed_return", "The Architect's return trial has its own requirements. Prepare through the strength and experience you actually earn.")));
        if (state.has(Milestone.NATIVE_SYSTEM_DECLINED)) return scene("selection_declined", "The path you kept",
                "The temple records that you declined its offer. That decision is final under the current trial's rules.",
                "Your Hunter career continues. Reopening a journal entry does not reopen the temple's decision.");
        if (state.offer() == Offer.DEFERRED) return scene("lead_deferred", "The investigation can wait",
                "You have set this investigation aside. You can reopen the lead in your journal.",
                "This postpones the investigation only. It does not undo a decision already made inside a trial.");
        if (state.has(Milestone.CARTENON_TEMPLE_ENTERED)) return scene("initial_temple_entered", "Beyond the second threshold",
                "Your journal records the first temple encounter. The instructions and choices there belong to the trial itself.",
                "Read the choice before answering. Declining the System inside the encounter is different from postponing an investigation.");
        if (state.has(Milestone.CARTENON_GATE_DISCOVERED)) return scene("cartenon_gate_sighted", "An invitation with no sender",
                "Your journal records a permitted initial temple Gate sighting.",
                approachLine(state),
                "Check the current route when you are ready. A remembered sighting does not prove that a Gate is still present.");
        if (state.has(Milestone.AWAKENED)) return scene("hunter_preparation", "A Hunter's first questions",
                "Your awakening is confirmed. Learn how your abilities behave before you trust them with your life.",
                "Eligible ordinary dungeon victories can lead to a personal temple encounter. The first temple and the later Architect return are different trials.",
                approachLine(state));
        return introduction(state.eraId());
    }

    public static String nextObjective(CampaignState state) {
        Objects.requireNonNull(state);
        if (!state.started()) return "Begin your private story journal.";
        if (!state.enabled()) return "Resume your journal when you want to follow the story.";
        if (state.has(Milestone.RETURN_TEMPLE_CLEARED)) return "Continue your Hunter career; this journal has no further playable chapter yet.";
        if (state.has(Milestone.RETURN_TEMPLE_ENTERED)) return "Use the current route status to check the return trial and its outcome.";
        if (state.has(Milestone.NATIVE_SYSTEM_OBSERVED)) return "Check the return trial's requirements. It is separate from initial System selection.";
        if (state.has(Milestone.NATIVE_SYSTEM_DECLINED)) return "Continue as a Hunter. The System offer was declined and cannot be reopened here.";
        if (state.offer() == Offer.DEFERRED) return "Reopen the investigation in your journal whenever you are ready.";
        if (state.has(Milestone.CARTENON_TEMPLE_ENTERED)) return "Check the current temple status, follow its instructions, and read its final choice carefully.";
        if (state.has(Milestone.CARTENON_GATE_DISCOVERED)) return "Check the current route for the permitted temple Gate. A past sighting does not prove it is still present.";
        if (!state.has(Milestone.AWAKENED)) return "Complete your Hunter awakening.";
        return "Prepare and clear eligible ordinary dungeons. Watch for your personal temple Gate afterward.";
    }

    public static String journalText(CampaignState state, JournalEntry entry) {
        Objects.requireNonNull(state); Objects.requireNonNull(entry);
        return switch (entry.kind()) {
            case STARTED -> "Began a private story journal.";
            case ERA_BOUND -> "Confirmed the world's recorded starting era.";
            case RESUMED -> "Resumed the story journal.";
            case PAUSED -> "Paused the story journal.";
            case LEAD_ACCEPTED -> "Chose to follow the investigation lead. This is not a System decision.";
            case LEAD_DEFERRED -> "Postponed the investigation lead.";
            case LEAD_REOPENED -> "Reopened the investigation lead.";
            case CAUTIOUS_APPROACH -> "Chose a cautious approach to the investigation.";
            case BOLD_APPROACH -> "Chose a direct approach to the investigation.";
            default -> {
                Milestone milestone = Milestone.valueOf(entry.kind().name());
                String prefix = state.receipt(milestone).map(r -> r.provenance() == Provenance.NATIVE_SNAPSHOT
                        ? "Confirmed from current native records: " : "Observed: ").orElse("Recorded: ");
                yield prefix + switch (milestone) {
                    case AWAKENED -> "Hunter awakening.";
                    case ORDINARY_GATE_ENTERED -> "entry into an ordinary dungeon.";
                    case ORDINARY_GATE_CLEARED -> "an ordinary dungeon victory.";
                    case CARTENON_GATE_DISCOVERED -> "a permitted initial temple Gate sighting.";
                    case CARTENON_TEMPLE_ENTERED -> "presence inside the initial temple encounter.";
                    case NATIVE_SYSTEM_OBSERVED -> "existing System access; no earlier victory is inferred.";
                    case NATIVE_SYSTEM_DECLINED -> "the initial temple's System offer was declined.";
                    case RETURN_TEMPLE_ENTERED -> "presence inside the later return trial.";
                    case RETURN_TEMPLE_CLEARED -> "completion of the later return trial.";
                };
            }
        };
    }

    private static String approachLine(CampaignState state) {
        return switch (state.approach()) {
            case CAUTIOUS -> "Your plan is to observe, prepare, and keep a route back. A mystery does not need to be rushed.";
            case BOLD -> "Your plan is to investigate directly. Resolve can carry you forward; preparation keeps you there.";
            case UNDECIDED -> "You can investigate carefully, move directly toward the unknown, or set the lead aside for now.";
        };
    }

    private static Line line(String id, String text) { return new Line(id, "Journal", "narrator", text); }
    private static Scene scene(String id, String title, String... texts) {
        var lines = new java.util.ArrayList<Line>();
        for (int i = 0; i < texts.length; i++) lines.add(line(id + "_" + (i + 1), texts[i]));
        return new Scene(id, title, lines);
    }

    private static final List<Arc> ARCS = List.of(
            new Arc("first_gates", "The First Gates",
                    "An ordinary modern life becomes a Hunter career as the player learns what their own awakening means.",
                    List.of("A real player exists in a persisted world; the recorded starting era supplies context only."),
                    List.of("Follow the lead now or postpone it.", "Investigate cautiously or directly."),
                    List.of("A private journal and different briefing lines; no reputation, money, rank, or combat reward is granted."),
                    List.of("Native awakening state.", "Actual ordinary dungeon observations when a supported hook exists."), Delivery.NATIVE_OBSERVATION),
            new Arc("architect", "The Architect",
                    "A personal Gate leads to the initial temple selection; much later, a separate return trial reveals a different threat.",
                    List.of("Initial invitation is owned by native Cartenon progression.", "The later return trial uses its own native level and completion rules."),
                    List.of("The journal lead may be deferred.", "The initial temple's real System choice is handled only by its native interaction."),
                    List.of("Record accepted access or terminal native decline truthfully.", "Record later return-trial completion independently of initial System ownership."),
                    List.of("Permitted Cartenon Gate, actual temple presence, resolved/accepted native records and Player flag.",
                            "Later Statue Trial and Authority state; these are not interchangeable with Player."), Delivery.NATIVE_OBSERVATION),
            new Arc("abnormal_gates", "Abnormal Gates",
                    "Reports of vanished teams and incompatible dungeon ecology connect several real expeditions.",
                    List.of("Verified native Red Gate or anomalous dungeon observations.", "Available original NPCs with actual raid records."),
                    List.of("Prioritize a missing team or a material survey.", "Publish a verified warning or keep an investigation private."),
                    List.of("Future rescue, news and relationship integrations record actual outcomes; the journal does not resolve them."),
                    List.of("Native raid participation, survival, rescue and publication receipts."), Delivery.AUTHORED_PENDING_INTEGRATION),
            new Arc("forgotten_realms", "The Forgotten Realms",
                    "Scattered findings point toward an older civilization and competing interpretations of its surviving technology.",
                    List.of("Real discoveries from supported dimensions and artifacts.", "Physical exploration routes and original locations."),
                    List.of("Share findings with researchers or an expedition partner.", "Protect a site or recover an authorized artifact."),
                    List.of("Branching research and faction responses require real ownership, discovery and access records."),
                    List.of("Verified dimensions, artifacts and research transactions."), Delivery.AUTHORED_PENDING_INTEGRATION),
            new Arc("national_catastrophes", "National Catastrophes",
                    "A genuine large-scale threat tests the organizations and relationships already present in the world.",
                    List.of("An actual crisis declared by the owning world simulation.", "Available emergency, raid and reconstruction systems."),
                    List.of("Join a raid, escort an evacuation, support relief, or stay outside the operation."),
                    List.of("Civilian survival, losses, reconstruction and public memory follow authoritative outcomes, including failure without the player."),
                    List.of("Native crisis, evacuation, casualty, construction and verified public-history records."), Delivery.AUTHORED_PENDING_INTEGRATION),
            new Arc("dimensional_war", "The Dimensional War",
                    "Independent factions contest the consequences of inter-world contact, with the player choosing how to respond.",
                    List.of("Supported faction identities and genuine inter-world conflict events.", "A verified reason for each faction to act."),
                    List.of("Support a faction, negotiate an eligible ceasefire, defend a region, or remain independent."),
                    List.of("Multiple outcomes depend on actual diplomacy and combat; no mandatory war or predetermined human victory."),
                    List.of("Committed diplomacy, territory and battle outcomes from their owning systems."), Delivery.AUTHORED_PENDING_INTEGRATION),
            new Arc("beyond_divinity", "Beyond Divinity",
                    "Exceptional achievements raise questions about responsibility and the limits of power after the major conflicts.",
                    List.of("Real earned qualification from the designated Authority/God progression owner.", "Supported trials and post-conflict world state."),
                    List.of("Pursue an available trial, preserve a hard-won peace, or return to ordinary commitments."),
                    List.of("Endings summarize actual decisions and consequences. Post-story simulation continues; no automatic God rank or cap removal."),
                    List.of("Native qualification and trial-completion records; no grant from story dialogue."), Delivery.AUTHORED_PENDING_INTEGRATION)
    );
}
