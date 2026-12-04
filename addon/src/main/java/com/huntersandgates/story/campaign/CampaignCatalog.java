package com.huntersandgates.story.campaign;

import java.util.List;
import java.util.Objects;
import static com.huntersandgates.story.campaign.CampaignState.*;

/** Original journal dialogue and the delivered campaign scope. Physical objectives live in story.quest. */
public final class CampaignCatalog {
    public enum Delivery { NATIVE_AND_OWNED_EXPEDITION, OWNED_EXPEDITION, AUTHORED_PENDING_INTEGRATION }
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
        if (state.has(Milestone.CARTENON_GATE_DISCOVERED)) return approachScene("cartenon_gate_sighted", "An invitation with no sender", state, 1,
                "Your journal records a permitted initial temple Gate sighting.",
                approachLine(state),
                "Check the current route when you are ready. A remembered sighting does not prove that a Gate is still present.");
        if (state.has(Milestone.AWAKENED)) return approachScene("hunter_preparation", "A Hunter's first questions", state, 2,
                "Your awakening is confirmed. Learn how your abilities behave before you trust them with your life.",
                "Eligible ordinary dungeon victories can lead to a personal temple encounter. The first temple and the later Architect return are different trials.",
                approachLine(state));
        return introduction(state.eraId());
    }

    public static String nextObjective(CampaignState state) {
        Objects.requireNonNull(state);
        if (!state.started()) return "Begin your private story journal.";
        if (!state.enabled()) return "Resume your journal when you want to follow the story.";
        if (state.has(Milestone.RETURN_TEMPLE_CLEARED)) return "The native return is recorded. Continue your own expedition through the Campaign tab.";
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
    private static Scene approachScene(String id, String title, CampaignState state, int index, String... texts) {
        var base = scene(id, title, texts);
        var lines = new java.util.ArrayList<>(base.lines());
        var variant = lines.get(index);
        lines.set(index, new Line(variant.id() + "_" + state.approach().name().toLowerCase(java.util.Locale.ROOT),
                variant.speaker(), variant.voiceProfileId(), variant.text()));
        return new Scene(id, title, lines);
    }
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
                    List.of("A private journal and an original physical landing expedition; no reputation, money, rank, or combat reward is granted."),
                    List.of("Native awakening state.", "Actual owned hostile deaths and interaction with a physical landing relay."), Delivery.NATIVE_AND_OWNED_EXPEDITION),
            new Arc("architect", "The Architect",
                    "A personal Gate leads to the initial temple selection; much later, a separate return trial reveals a different threat.",
                    List.of("Initial invitation is owned by native Cartenon progression. Current System ownership or a recorded decline opens the original record-recovery expedition.", "The later return trial has its own native rules and is an optional separate follow-up; it does not block the early campaign."),
                    List.of("The journal lead may be deferred.", "The initial temple's real System choice is handled only by its native interaction."),
                    List.of("Record existing access or terminal native decline truthfully, then recover two physical record relays.", "Record later return-trial completion independently of initial System ownership."),
                    List.of("Permitted Cartenon Gate, actual temple presence, resolved/accepted native records and Player flag.",
                            "Later Statue Trial and Authority state; these are not interchangeable with Player."), Delivery.NATIVE_AND_OWNED_EXPEDITION),
            new Arc("abnormal_gates", "Abnormal Gates",
                    "A displaced-creature expedition leads to Mara Vale, an original Hunter companion who must survive a real extraction.",
                    List.of("The boundary-record expedition is completed.", "Choose rescue or research before entering the overgrown landing."),
                    List.of("Prioritize Mara's extraction or complete an additional, more dangerous material survey."),
                    List.of("Different hostile and relay requirements, early or delayed escort access, persistent survival/loss and trust after a completed rescue."),
                    List.of("Actual UUID-bound native Hunter actor, witnessed hostile deaths, physical relays and living navigation to extraction."), Delivery.OWNED_EXPEDITION),
            new Arc("forgotten_realms", "The Forgotten Realms",
                    "Three original archaeological pavilions preserve the next part of the crossing's record, while archivist Ivo Ren needs a route home.",
                    List.of("Complete the abnormal landing's actual objectives."),
                    List.of("Explore and defend the relays while deciding how to protect the living archivist."),
                    List.of("Three discovered physical sites and Ivo's survival, loss or missing state remain in the expedition record."),
                    List.of("Physical lodestone interactions, actual opposition and a persistent Villager actor escorted to extraction."), Delivery.OWNED_EXPEDITION),
            new Arc("national_catastrophes", "National Catastrophes",
                    "Contain a real local breach before it can threaten the populated world; this expedition does not invent a national disaster outside its room.",
                    List.of("Recover the forgotten-realm record."),
                    List.of("Defend Sera Holt and any surviving earlier companions through three hostile waves and an evacuation."),
                    List.of("Real expedition survivors and losses carry forward. No invented city casualties, rebuilding, political crisis or public history is published."),
                    List.of("Live native Hunter/Villager actors, staged hostile deaths, two shut-down relays and witnessed extraction positions."), Delivery.OWNED_EXPEDITION),
            new Arc("dimensional_war", "The Dimensional War",
                    "The expedition's Wardens and Seekers disagree over the contested crossing: defensible isolation or a more exposed investigation.",
                    List.of("Complete breach containment and choose an expedition allegiance."),
                    List.of("Stand with the Wardens or the Seekers."),
                    List.of("The actual room fortifications, hostile force and required relay sites change. This does not rewrite native national diplomacy or declare a global war."),
                    List.of("Owned terrain built for the selected branch, registered hostile deaths and actual relay interactions."), Delivery.OWNED_EXPEDITION),
            new Arc("beyond_divinity", "Beyond Divinity",
                    "The Threshold Sentinel guards the expedition's last crossing. A real final operation determines what remains of it.",
                    List.of("Complete the contested crossing and choose its final purpose. No unavailable God qualification is required for this narrative ending."),
                    List.of("Seal a Guardian sanctuary, preserve a Seeker outpost, or destroy the crossing as a Vanguard."),
                    List.of("Different objective requirements and three persistent physical aftermaths summarize the actual companions and choices. Native God qualification, ranks, caps and System remain separate."),
                    List.of("Real final hostiles, inspected physical relays, archived seven-chapter evidence and the resulting owned-world structure."), Delivery.OWNED_EXPEDITION)
    );
}
