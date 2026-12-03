package com.huntersandgates.families.sans;

import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.ChallengeProgress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.progression.MasteryEvidence.Kind.*;
import static com.huntersandgates.progression.MasteryEvidence.Tactic.*;

/** Dependency-free checks for post-start, replay, encounter and durable-claim boundaries. */
public final class SansGodQualificationQuestChecks {
    private static final UUID OWNER = id("owner");
    private static int serial;
    private static long tick;
    private SansGodQualificationQuestChecks() {}
    public static void main(String[] ignored) {
        serial = 0; tick = 100;
        var initial = SansGodQualificationQuest.initial(OWNER);
        check(initial.encode().isEmpty(), "empty journal means unstarted");
        var early = event("bone_barrage", HIT, 101, id("first encounter"), Set.of(UNDER_PRESSURE));
        check(initial.observe(early) == initial, "ordinary pre-quest outcomes cannot grant progress");
        check(initial.claim(101).isEmpty(), "unstarted quest cannot grant qualification");
        check(initial.start(OWNER, 100).isEmpty(), "owner cannot impersonate quest attempt");
        var started = initial.start(id("attempt"), 100).orElseThrow();
        check(SansGodQualificationQuest.validTransition(OWNER, initial.encode(), started.encode()), "real start is valid");
        check(started.start(id("different attempt"), 101).isEmpty(), "restarting cannot reset or duplicate active quest");
        check(started.observe(event("bone_barrage", HIT, 100, id("old encounter"), Set.of(UNDER_PRESSURE))) == started, "same-tick and old outcomes are not fresh");
        check(started.observe(event("bone_barrage", HIT, 101, id("no pressure"), Set.of())) == started, "idle damage is ineligible");
        check(started.observe(new MasteryEvidence(id("neutral"), id("neutral encounter"), id("neutral mob"), "bone_barrage", HIT, 101, 4, false, false, false, Set.of(UNDER_PRESSURE))) == started, "neutral targets are ineligible");
        check(started.observe(new MasteryEvidence(id("temporary"), id("temporary encounter"), id("temporary mob"), "bone_barrage", HIT, 101, 4, true, true, false, Set.of(UNDER_PRESSURE))) == started, "temporary sources are ineligible");
        check(started.observe(new MasteryEvidence(id("training"), id("training encounter"), id("training mob"), "bone_barrage", HIT, 101, 4, true, false, true, Set.of(UNDER_PRESSURE))) == started, "training cannot substitute for real encounters");
        check(started.observe(new MasteryEvidence(id("self"), id("self encounter"), OWNER, "bone_barrage", HIT, 101, 4, true, false, false, Set.of(UNDER_PRESSURE))) == started, "self-hits cannot grant progress");
        check(started.observe(event("sans_authority", HIT, 101, id("legacy authority"), Set.of(UNDER_PRESSURE))) == started, "legacy Authority is not a qualification event");

        var first = started.observe(early);
        check(first.evidence().get("sans_god_quest_bone").outcomes() == 1, "fresh native outcome counts once");
        check(SansGodQualificationQuest.validTransition(OWNER, started.encode(), first.encode()), "single observed transition is accepted");
        check(first.observe(event("bone_barrage", HIT, 301, early.encounterId(), Set.of(UNDER_PRESSURE))) == first, "new target in same encounter cannot farm branch credits");
        var duplicate = new MasteryEvidence(early.eventId(), id("replay encounter"), id("replay target"), "gaster_blaster", BEAM, 401, 4, true, false, false, Set.of(UNDER_PRESSURE));
        check(first.observe(duplicate) == first, "same event cannot replay under a different branch");
        check(first.observe(event("bone_barrage", HIT, 120, id("too soon"), Set.of(UNDER_PRESSURE))) == first, "cadence is retained across encounter IDs");
        check(first.claim(500).isEmpty(), "partial evidence is not a grant");
        var second = first.observe(event("bone_barrage", HIT, 201, id("second encounter"), Set.of(UNDER_PRESSURE)));
        var secondGoal = second.evidence().get("sans_god_quest_bone");
        var prematureGoal = new ChallengeProgress(secondGoal.outcomes(), 102, secondGoal.events(), secondGoal.targets(), secondGoal.encounters(), secondGoal.pairs());
        var premature = new SansGodQualificationQuest(OWNER, first.attempt(), first.startedAt(), -1, Map.of("sans_god_quest_bone", prematureGoal));
        check(!SansGodQualificationQuest.validTransition(OWNER, first.encode(), premature.encode()), "CAS cannot forge faster per-goal cadence");
        var conflated = new SansGodQualificationQuest(OWNER, first.attempt(), first.startedAt(), -1,
                Map.of("sans_god_quest_bone", first.evidence().get("sans_god_quest_bone"),
                        "sans_god_quest_soul", first.evidence().get("sans_god_quest_bone")));
        check(!SansGodQualificationQuest.validTransition(OWNER, started.encode(), conflated.encode()), "CAS cannot credit unrelated branches from one event");

        var progress = started;
        for (int encounter = 0; encounter < 3; encounter++) {
            UUID encounterId = id("full encounter " + encounter);
            progress = advance(progress, event("bone_barrage", HIT, nextTick(), encounterId, Set.of(UNDER_PRESSURE)));
            progress = advance(progress, event("gaster_blaster", BEAM, nextTick(), encounterId, Set.of(UNDER_PRESSURE)));
            progress = advance(progress, event("sans_blue_soul", CONTROL, nextTick(), encounterId, Set.of(UNDER_PRESSURE)));
            progress = advance(progress, event("shortcut", TELEPORT, nextTick(), encounterId, Set.of(UNDER_PRESSURE)));
            var form = List.of(OSTEOFORGE_SPEAR, OSTEOFORGE_STAFF, OSTEOFORGE_ECLIPSE).get(encounter);
            progress = advance(progress, event("sans_osteoforge", HIT, nextTick(), encounterId, Set.of(UNDER_PRESSURE, PAID_NATIVE_WEAPON, form)));
            // Heal evidence is admitted only by the upstream actual-hostile-wound
            // observer, so its patient need not be a hostile target.
            var heal = new MasteryEvidence(id("heal " + encounter), encounterId, OWNER, "sans_soul_restoration", HEAL, nextTick(), 4, false, false, false, Set.of(UNDER_PRESSURE));
            progress = advance(progress, heal);
        }
        check(!progress.complete(), "all branches and forms still need an actual defense");
        progress = advance(progress, event("sans_osteoforge", GUARD, nextTick(), id("defense encounter"), Set.of(UNDER_PRESSURE, PAID_NATIVE_WEAPON)));
        check(progress.complete() && progress.completedGoals() == 10, "all ten fresh goals complete");
        check(progress.evidence().values().stream().mapToInt(p -> p.outcomes()).sum() == 22, "retains all 22 bounded goal receipts");
        check(progress.encode().length() < SansGodQualificationQuest.MAX_ENCODED_LENGTH, "full evidence fits durable journal");
        check(!SansGodQualificationQuest.validTransition(OWNER, started.encode(), progress.encode()), "bulk fabricated completion rejected by CAS contract");
        check(progress.claim(progress.lastTick() - 1).isEmpty(), "claim cannot predate its final witness");
        var claimed = progress.claim(nextTick()).orElseThrow();
        check(SansGodQualificationQuest.validTransition(OWNER, progress.encode(), claimed.encode()), "completed new quest can be claimed once");
        check(!SansGodQualificationQuest.validTransition(OWNER, claimed.encode(), ""), "claimed qualification cannot reset");
        check(claimed.claim(nextTick()).isEmpty(), "duplicate claim has no effect");
        check(claimed.observe(event("bone_barrage", HIT, nextTick(), id("after claim"), Set.of(UNDER_PRESSURE))) == claimed, "claimed evidence is immutable");
        check(SansGodQualificationQuest.decode(OWNER, claimed.encode()).orElseThrow().equals(claimed), "claimed journal reopens exactly");
        check(SansGodQualificationQuest.decode(id("other owner"), claimed.encode()).isEmpty(), "journal cannot transfer between owners");
        check(SansGodQualificationQuest.decode(OWNER, claimed.encode().replaceFirst("1\\n", "2\n")).isEmpty(), "unknown schema preserved as unavailable");
        check(SansGodQualificationQuest.decode(OWNER, started.encode().replace("\n100\n", "\n0100\n")).isEmpty(), "noncanonical numbers rejected");
        check(SansGodQualificationQuest.decode(OWNER, claimed.encode() + "\n").isEmpty(), "trailing records rejected");
        check(SansGodQualificationQuest.decode(OWNER, "x".repeat(SansGodQualificationQuest.MAX_ENCODED_LENGTH + 1)).isEmpty(), "oversized journal rejected");
        check(!SansGodQualificationQuest.validTransition(OWNER, first.encode(), started.encode()), "progress cannot roll back");
        check(!SansGodQualificationQuest.validTransition(OWNER, started.encode(), claimed.encode()), "a completed claim cannot leap over quest evidence");
        System.out.println("Sans God qualification quest checks passed");
    }
    private static SansGodQualificationQuest advance(SansGodQualificationQuest before, MasteryEvidence event) {
        var after = before.observe(event);
        check(after != before, "expected useful outcome: " + event.abilityId());
        check(SansGodQualificationQuest.validTransition(OWNER, before.encode(), after.encode()), "valid observed journal transition");
        return SansGodQualificationQuest.decode(OWNER, after.encode()).orElseThrow();
    }
    private static MasteryEvidence event(String ability, MasteryEvidence.Kind kind, long tick, UUID encounter, Set<MasteryEvidence.Tactic> tactics) {
        int number = ++serial;
        return new MasteryEvidence(id("event " + number), encounter, id("target " + number), ability, kind, tick, 4, true, false, false, tactics);
    }
    private static UUID id(String text) { return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8)); }
    private static long nextTick() { return tick += 120; }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
